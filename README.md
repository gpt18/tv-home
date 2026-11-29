# tv-home

A small Android TV home screen: a large clock with day and date on a wallpaper banner, Wi-Fi, Bluetooth and settings icons, and one row of apps in an order you choose. No ads, no recommendation rows.

Built for a 32" Realme Android TV (Android 11, 1 GB RAM), in plain Java with no dependencies.

![Home screen: clock and date over the wallpaper, status icons top right, app row with the selected tile enlarged](docs/home.jpg)

![Hidden apps list, opened by holding OK on the gear](docs/hidden-apps.jpg)

## Using it

- **Open an app:** OK on its tile. The selected tile is enlarged; the rest are dimmed.
- **Hold OK on a tile:** Move left, Move right, Hide, Uninstall, App info, Show a hidden app.
- **Hold OK on the gear:** list of hidden apps. Non-TV apps such as Files live here until you show them.
- **Icons:** Wi-Fi is bright when connected. Bluetooth is bright when on and blue while an audio device is connected.
- **Wallpaper:** put a `wallpaper.jpg` in `Android/media/local.tvhome/` on the TV and restart the launcher. Without one, the built-in picture is used.

## Building

Needs JDK 17 and the Android SDK command-line tools with `build-tools;34.0.0` and `platforms;android-34`. Paths and the TV's ADB address are set at the top of `build.sh`.

```
./build.sh            # builds build/tv-home.apk
./build.sh install    # builds and installs over ADB
```

The first build creates `signing.keystore`. It is not in the repository; keep your copy, because the TV only accepts updates signed with the same key.

To make it the home screen:

```
adb shell cmd package set-home-activity local.tvhome/.MainActivity
```

## Credits

- Built-in wallpaper: "The Milky Way over Paranal" by Gerd Hüdepohl/ESO, CC BY 4.0, cropped and resized.
- Icons: Material Icons, Apache License 2.0.
