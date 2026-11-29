package local.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {
    // First-run seeds only: every tile can be moved, hidden or shown again from its hold-OK menu.
    static final List<String> DEFAULT_ORDER = Arrays.asList(
            "com.google.android.youtube.tv", "app.netmirror.newtv", "com.phlox.tvwebbrowser",
            "com.homwee.multiscreenshare", "com.homwee.mmp.fileexplorer", "com.android.vending",
            "com.stremio.one", "com.mediatek.wwtv.tvcenter");
    static final List<String> DEFAULT_HIDDEN = Arrays.asList(
            "com.homwee.aipont", "me.efesser.flauncher", "com.luncher.launcher",
            "com.furnaghan.android.photoscreensaver");

    static final int MATCH = -1, WRAP = -2;

    SharedPreferences prefs;
    PackageManager pm;
    LinearLayout row;
    HorizontalScrollView scroller;
    ImageView wifi, bluetooth;
    List<String> keys = new ArrayList<>();            // visible tiles, in order
    Map<String, ResolveInfo> apps = new LinkedHashMap<>(); // every launchable app
    Set<String> phone = new HashSet<>();                   // the ones in apps that are not TV apps

    final ConnectivityManager.NetworkCallback netWatch = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(Network n) { runOnUiThread(MainActivity.this::status); }
        @Override public void onLost(Network n) { runOnUiThread(MainActivity.this::status); }
    };
    final BroadcastReceiver btWatch = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { status(); }
    };

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("home", MODE_PRIVATE);
        pm = getPackageManager();

        FrameLayout root = new FrameLayout(this);
        ImageView wall = new ImageView(this);
        wall.setScaleType(ImageView.ScaleType.CENTER_CROP);
        // A wallpaper.jpg dropped in Android/media/local.tvhome/ replaces the built-in picture.
        File[] media = getExternalMediaDirs();
        File custom = media.length > 0 && media[0] != null ? new File(media[0], "wallpaper.jpg") : null;
        if (custom != null && custom.exists()) wall.setImageBitmap(BitmapFactory.decodeFile(custom.getPath()));
        else wall.setImageResource(R.drawable.wallpaper);
        root.addView(wall, MATCH, MATCH);

        View scrim = new View(this); // darkens the top so the status icons stay readable
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x66000000, 0x00000000, 0x00000000}));
        root.addView(scrim, MATCH, MATCH);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, dp(24), 0, 0);

        // Clock, date and app row share one dark shade that fades in from just above the time
        // down to the bottom edge, so unselected tiles read clearly over any wallpaper.
        LinearLayout low = new LinearLayout(this);
        low.setOrientation(LinearLayout.VERTICAL);
        low.setPadding(0, dp(28), 0, dp(24));
        low.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0xB8000000, 0xF5000000}));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(48), 0, dp(40), 0);
        wifi = icon(bar, R.drawable.ic_wifi, Settings.ACTION_WIFI_SETTINGS);
        // Android TV has no ACTION_BLUETOOTH_SETTINGS screen; this opens its "add accessory" pairing screen.
        bluetooth = icon(bar, R.drawable.ic_bluetooth, "com.google.android.intent.action.CONNECT_INPUT");
        ImageView gear = icon(bar, R.drawable.ic_settings, Settings.ACTION_SETTINGS);
        gear.setOnLongClickListener(v -> { showHidden(); return true; });
        col.addView(bar, MATCH, WRAP);

        col.addView(new View(this), new LinearLayout.LayoutParams(MATCH, 0, 1));

        TextClock time = new TextClock(this);
        time.setFormat12Hour("h:mm a");
        time.setFormat24Hour("HH:mm");
        text(time, 84, Typeface.create("sans-serif-light", Typeface.NORMAL));
        low.addView(time, MATCH, WRAP);

        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, d MMMM");
        date.setFormat24Hour("EEEE, d MMMM");
        text(date, 24, Typeface.DEFAULT);
        date.setAlpha(0.9f);
        low.addView(date, MATCH, WRAP);

        row = new LinearLayout(this);
        row.setPadding(dp(48), dp(24), dp(48), dp(24)); // room for the focused tile to grow
        row.setClipChildren(false);
        row.setClipToPadding(false);
        scroller = new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setClipChildren(false);
        scroller.addView(row, WRAP, WRAP);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.topMargin = dp(14);
        low.addView(scroller, lp);
        col.addView(low, MATCH, WRAP);

        root.addView(col, MATCH, MATCH);
        setContentView(root);
    }

    void text(TextView t, int sp, Typeface face) {
        t.setTextSize(sp);
        t.setTypeface(face);
        t.setTextColor(Color.WHITE);
        t.setShadowLayer(dp(6), 0, dp(2), 0x99000000);
        t.setPadding(dp(48), 0, dp(48), 0);
        t.setIncludeFontPadding(false);
    }

    ImageView icon(LinearLayout bar, int res, String action) {
        ImageView v = new ImageView(this);
        v.setImageResource(res);
        v.setPadding(dp(9), dp(9), dp(9), dp(9));
        v.setFocusable(true);
        GradientDrawable halo = new GradientDrawable();
        halo.setShape(GradientDrawable.OVAL);
        halo.setColor(0x55FFFFFF);
        v.setOnFocusChangeListener((x, f) -> x.setBackground(f ? halo : null));
        v.setOnClickListener(x -> open(new Intent(action)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(42), dp(42));
        lp.leftMargin = dp(8);
        bar.addView(v, lp);
        return v;
    }

    void open(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) { // this TV has no screen for that action: fall back to main settings
            startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    @Override protected void onStart() {
        super.onStart();
        getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(netWatch);
        IntentFilter f = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);
        registerReceiver(btWatch, f);
    }

    @Override protected void onStop() {
        super.onStop();
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(netWatch);
        unregisterReceiver(btWatch);
    }

    @Override protected void onResume() {
        super.onResume();
        status();
        loadApps(); // picks up installs and uninstalls made while we were away
    }

    @Override protected void onNewIntent(Intent i) { // Home pressed while already home
        super.onNewIntent(i);
        if (row.getChildCount() > 0) row.getChildAt(0).requestFocus();
    }

    @Override public void onBackPressed() { /* home is the bottom of the stack */ }

    /** Bright = connected / on, dim = not; Bluetooth turns blue while an audio device is connected. */
    void status() {
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
        boolean online = nc != null && (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                || nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
        wifi.setImageAlpha(online ? 255 : 80);

        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        boolean on = a != null && a.isEnabled();
        boolean audio = on && (a.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothProfile.STATE_CONNECTED
                || a.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothProfile.STATE_CONNECTED);
        bluetooth.setImageAlpha(on ? 255 : 80);
        bluetooth.setColorFilter(audio ? 0xFF4DA3FF : Color.WHITE);
    }

    static String key(ResolveInfo ri) {
        return new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name).flattenToShortString();
    }

    Set<String> hidden() {
        Set<String> h = prefs.getStringSet("hidden", null);
        if (h != null) return new HashSet<>(h);
        h = new HashSet<>();
        for (String k : apps.keySet()) if (DEFAULT_HIDDEN.contains(k.substring(0, k.indexOf('/')))) h.add(k);
        prefs.edit().putStringSet("hidden", h).apply();
        return h;
    }

    /** TV apps show unless hidden; non-TV apps (Files, sideloaded phone apps) stay off the row until shown. */
    boolean isHidden(String k) {
        return phone.contains(k) ? !prefs.getStringSet("shown", new HashSet<>()).contains(k) : hidden().contains(k);
    }

    void setHidden(String k, boolean hide) {
        if (phone.contains(k)) {
            Set<String> shown = new HashSet<>(prefs.getStringSet("shown", new HashSet<>()));
            if (hide) shown.remove(k); else shown.add(k);
            prefs.edit().putStringSet("shown", shown).apply();
        } else {
            Set<String> h = hidden();
            if (hide) h.add(k); else h.remove(k);
            prefs.edit().putStringSet("hidden", h).apply();
        }
    }

    void loadApps() {
        apps.clear();
        phone.clear();
        Set<String> tvPackages = new HashSet<>();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            if (ri.activityInfo.packageName.equals(getPackageName())) continue;
            apps.put(key(ri), ri);
            tvPackages.add(ri.activityInfo.packageName);
        }
        q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            String p = ri.activityInfo.packageName;
            if (p.equals(getPackageName()) || tvPackages.contains(p)) continue; // already listed as a TV app
            apps.put(key(ri), ri);
            phone.add(key(ri));
        }
        List<String> visible = new ArrayList<>();
        for (String k : apps.keySet()) if (!isHidden(k)) visible.add(k);
        String saved = prefs.getString("order", "");
        List<String> next = Order.sort(visible, saved.isEmpty() ? new ArrayList<>() : Arrays.asList(saved.split("\n")), DEFAULT_ORDER);
        if (!next.equals(keys) || row.getChildCount() != next.size()) show(next, null);
    }

    void show(List<String> next, String focus) {
        keys = new ArrayList<>(next);
        row.removeAllViews();
        for (String k : keys) {
            View t = tile(k);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(150), dp(84));
            lp.leftMargin = lp.rightMargin = dp(8);
            row.addView(t, lp);
            if (k.equals(focus)) t.requestFocus();
        }
        if (row.getChildCount() > 0) { // Left on the first tile and Right on the last stay put
            View first = row.getChildAt(0), last = row.getChildAt(row.getChildCount() - 1);
            first.setNextFocusLeftId(first.getId());
            last.setNextFocusRightId(last.getId());
            if (focus == null) first.requestFocus();
        }
    }

    /** Slides the tiles either side of the selected one outward, so its larger size never covers them. */
    void spread(View selected) {
        int at = row.indexOfChild(selected); // -1 when nothing in the row is selected
        for (int j = 0; j < row.getChildCount(); j++)
            row.getChildAt(j).setTranslationX(at < 0 || j == at ? 0 : j < at ? -dp(34) : dp(34));
    }

    void save(List<String> next, String focus) {
        prefs.edit().putString("order", String.join("\n", next)).apply();
        show(next, focus);
    }

    View tile(String k) {
        ResolveInfo ri = apps.get(k);
        FrameLayout t = new FrameLayout(this);
        t.setFocusable(true);
        t.setId(View.generateViewId());
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1F2430);
        bg.setCornerRadius(dp(10));
        t.setBackground(bg);
        t.setClipToOutline(true);

        Drawable banner = ri.activityInfo.loadBanner(pm);
        if (banner != null) {
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(banner);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            t.addView(iv, MATCH, MATCH);
        } else { // app ships no TV banner: icon plus name
            LinearLayout h = new LinearLayout(this);
            h.setGravity(Gravity.CENTER);
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(ri.loadIcon(pm));
            h.addView(iv, dp(36), dp(36));
            TextView name = new TextView(this);
            name.setText(ri.loadLabel(pm));
            name.setTextColor(Color.WHITE);
            name.setTextSize(13);
            name.setMaxLines(2);
            name.setPadding(dp(8), 0, 0, 0);
            h.addView(name, WRAP, WRAP);
            t.addView(h, MATCH, MATCH);
        }
        t.setContentDescription(ri.loadLabel(pm));

        GradientDrawable ring = new GradientDrawable();
        ring.setCornerRadius(dp(10));
        ring.setStroke(dp(3), Color.WHITE);
        GradientDrawable shade = new GradientDrawable(); // darkens a tile that is not selected
        shade.setColor(0x99000000);
        t.setForeground(shade);
        t.setOnFocusChangeListener((v, f) -> { // the selected tile is large and bright, the rest sit back
            v.setScaleX(f ? 1.45f : 1f);
            v.setScaleY(f ? 1.45f : 1f);
            v.setElevation(f ? dp(12) : 0);
            v.setForeground(f ? ring : shade);
            // keep the selected tile centred so its enlarged edges never get cut off at the screen edge
            if (f) v.post(() -> scroller.smoothScrollTo(v.getLeft() - (scroller.getWidth() - v.getWidth()) / 2, 0));
            if (f) spread(v);
            else v.post(() -> { if (row.getFocusedChild() == null) spread(null); }); // focus left the row
        });
        t.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_MAIN)
                        .addCategory(phone.contains(k) ? Intent.CATEGORY_LAUNCHER : Intent.CATEGORY_LEANBACK_LAUNCHER)
                        .setComponent(ComponentName.unflattenFromString(k))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            } catch (Exception e) { // uninstalled or disabled since the row was drawn
                loadApps();
            }
        });
        t.setOnLongClickListener(v -> { menu(k); return true; });
        return t;
    }

    void menu(String k) {
        int i = keys.indexOf(k);
        Uri pkg = Uri.parse("package:" + k.substring(0, k.indexOf('/')));
        String[] items = {"Move left", "Move right", "Hide", "Uninstall", "App info", "Show a hidden app"};
        new AlertDialog.Builder(this).setTitle(apps.get(k).loadLabel(pm)).setItems(items, (d, w) -> {
            List<String> next = new ArrayList<>(keys);
            if (w == 0 && i > 0) { next.set(i, next.get(i - 1)); next.set(i - 1, k); save(next, k); }
            else if (w == 1 && i < next.size() - 1) { next.set(i, next.get(i + 1)); next.set(i + 1, k); save(next, k); }
            else if (w == 2) {
                setHidden(k, true);
                next.remove(k);
                save(next, null);
            } else if (w == 3) open(new Intent(Intent.ACTION_DELETE, pkg)); // system asks to confirm; row refreshes on return
            else if (w == 4) open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg));
            else if (w == 5) showHidden();
        }).show();
    }

    /** Lists hidden apps; picking one puts it back at the end of the row. Also on hold-OK of the gear. */
    void showHidden() {
        List<String> h = new ArrayList<>();
        for (String k : apps.keySet()) if (isHidden(k)) h.add(k);
        if (h.isEmpty()) {
            new AlertDialog.Builder(this).setMessage("No hidden apps").setPositiveButton("OK", null).show();
            return;
        }
        h.sort(Comparator.comparing(k -> apps.get(k).loadLabel(pm).toString().toLowerCase()));
        String[] names = new String[h.size()];
        for (int n = 0; n < names.length; n++) names[n] = apps.get(h.get(n)).loadLabel(pm).toString();
        ArrayAdapter<String> rows = new ArrayAdapter<String>(this, android.R.layout.select_dialog_item, names) {
            @Override public View getView(int pos, View v, ViewGroup parent) { // name with the app's icon beside it
                TextView t = (TextView) super.getView(pos, v, parent);
                Drawable icon = apps.get(h.get(pos)).loadIcon(pm);
                icon.setBounds(0, 0, dp(32), dp(32));
                t.setCompoundDrawables(icon, null, null, null);
                t.setCompoundDrawablePadding(dp(14));
                return t;
            }
        };
        new AlertDialog.Builder(this).setTitle("Show a hidden app").setAdapter(rows, (d, w) -> {
            setHidden(h.get(w), false);
            List<String> next = new ArrayList<>(keys);
            next.add(h.get(w));
            save(next, h.get(w));
        }).show();
    }
}
