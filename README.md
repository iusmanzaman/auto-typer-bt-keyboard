# Auto Typer — Bluetooth Keyboard

An Android app that turns your phone into a **Bluetooth keyboard** for your PC. The
main screen shows big configurable buttons; tapping one "types" a saved phrase onto
the connected computer — exactly as if you'd typed it on a real keyboard.

Handy for phrases you type over and over (emails, snippets, commands) without
touching the PC keyboard.

## How it works

The app registers the phone as a **Bluetooth HID Device** using Android's
[`BluetoothHidDevice`](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice)
API (HID Device profile, Android 9 / API 28+). It advertises a standard boot-keyboard
HID report descriptor and sends key reports to the paired host, so the PC sees a
genuine Bluetooth keyboard — no companion software required on the computer.

> This capability is native to Android and has no Flutter equivalent, so the app is
> written in **pure Kotlin** using framework Views (no Compose, no third-party
> dependencies).

## Features

- 2–6 **configurable phrase buttons** (label + phrase, editable in-app, persisted)
- Optional **press Enter** after each phrase (per button)
- **Auto-reconnect** to the last paired computer
- Connection screen: register/reconnect, make discoverable, pick a paired device
- Clean dark UI, no external UI libraries

## Requirements

- Android **9.0 (API 28)** or newer
- A phone whose Bluetooth stack supports the HID Device profile (most modern phones do)
- JDK **17+** to build (e.g. the JBR bundled with Android Studio)
- Android SDK with platform **android-34**

## Build & run

```bash
# From the project root
./gradlew assembleDebug          # macOS/Linux
.\gradlew.bat assembleDebug      # Windows
```

Install the APK from `app/build/outputs/apk/debug/app-debug.apk`, or open the project
in Android Studio and Run.

A helper script is included for wireless/USB deploy (needs `JAVA_HOME` and `adb`):

```powershell
.\deploy.ps1                                # only connected device
.\deploy.ps1 -Device 192.168.1.50:40123     # a specific wireless device
```

### Release build

The release build is signed from a keystore referenced by a **`keystore.properties`**
file in the project root (git-ignored, so it's never published). Create one:

```properties
storeFile=autotyper-release.keystore
storePassword=your-store-password
keyAlias=your-alias
keyPassword=your-key-password
```

Generate a keystore with:

```bash
keytool -genkeypair -v -keystore autotyper-release.keystore \
  -alias autotyper -keyalg RSA -keysize 2048 -validity 10000
```

Then build the signed APK (output: `app/build/outputs/apk/release/app-release.apk`):

```bash
./gradlew assembleRelease
```

If `keystore.properties` is absent, the release build simply produces an unsigned APK.

## Pairing with a computer

The phone acts as the **keyboard**, so pairing should be **initiated from the computer**.

1. Open the app and make sure the status pill shows **Ready** (HID registered).
2. Tap **Connection → Make phone discoverable**.
3. On the computer, open Bluetooth settings → **Add device → Bluetooth**, and select
   your phone (shown by its Bluetooth name). Confirm the passkey on both sides.
4. The computer lists the phone under **input / keyboard** devices, and the app's
   status pill turns green (**Connected**).
5. Focus any text field on the computer and tap a phrase button.

### Troubleshooting: "can't connect"

If the phone was **already paired** to the computer for something else (audio, file
transfer), that old bond does **not** include the keyboard service, and connecting
fails. Fix it by re-pairing cleanly:

1. **Remove the pairing on both sides** (computer Bluetooth settings *and* phone
   Bluetooth settings).
2. In the app, tap **Register / reconnect HID**, then **Make phone discoverable**.
3. **Add the phone again from the computer** (step 3 above).

Also note: toggling Bluetooth or unpairing resets the HID registration — the app
recovers automatically on resume, and there's a **Register / reconnect HID** button.

## Project structure

```
app/src/main/java/com/autotyper/btkeyboard/
  App.kt                # Application holding the process-wide HidKeyboard
  HidKeyboard.kt        # HID Device registration, connection, key sending + keymap
  MainActivity.kt       # Home screen — phrase tiles + status
  ConnectionActivity.kt # Bluetooth controls
  EditActivity.kt       # Configure buttons (count, label, phrase, Enter)
  Prefs.kt              # SharedPreferences-backed persistence
  Ui.kt                 # Small design toolkit (drawables, tiles, pills)
```

## Notes & limitations

- Character map targets a **US keyboard layout**; other layouts may map some symbols
  differently.
- The connection lives while the app process is alive; for always-on typing a
  foreground service would be a natural extension.

## License

MIT — see [LICENSE](LICENSE).
