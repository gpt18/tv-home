package local.tvhome;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** App order: the user's saved order first, then anything new by default rank, then by name. */
final class Order {
    static List<String> sort(Collection<String> installed, List<String> saved, List<String> defaults) {
        List<String> out = new ArrayList<>();
        for (String k : saved) if (installed.contains(k) && !out.contains(k)) out.add(k);
        List<String> rest = new ArrayList<>(installed);
        rest.removeAll(out);
        rest.sort(Comparator.comparingInt((String k) -> rank(k, defaults)).thenComparing(Comparator.naturalOrder()));
        out.addAll(rest);
        return out;
    }

    private static int rank(String key, List<String> defaults) {
        int i = defaults.indexOf(key.substring(0, key.indexOf('/')));
        return i < 0 ? Integer.MAX_VALUE : i;
    }
}
