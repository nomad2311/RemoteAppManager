# Remote App Manager (Android)

Kotlin + Jetpack Compose Android app that connects directly to another Android phone over Wi-Fi via ADB (using `dev.mobile:dadb`, no external ADB server required) and lets you inspect, filter, and uninstall user or system apps individually or in batches.

## Requirements

- **Controller phone**: Android 8.0+ (API 26+) running this app.
- **Target phone**: Android device with **Developer Options** and **USB Debugging** enabled. (iOS does not allow third-party remote app removal.)
- **Network**: Both phones on the same Wi-Fi network.

## One-time setup on the target Android phone

1. Open **Settings → About phone** and tap **Build number** 7 times to enable Developer Options.
2. Open **Settings → Developer options** and turn on **USB debugging**.
3. Enable ADB over TCP/IP port `5555` by connecting the target phone briefly to a computer and running:
   ```bash
   adb tcpip 5555
   ```
4. Find the target phone's Wi-Fi IP address under **Settings → About phone → Status → IP address**.
5. In **Remote App Manager**, enter that IP and port `5555`, tap **Connect to Phone**, and approve the RSA debugging prompt on the target phone.

## Build locally in Android Studio

1. Open this folder in Android Studio (JDK 17, Android SDK 35).
2. Let Gradle sync.
3. Click **Run** or build a debug APK with:
   ```bash
   ./gradlew assembleDebug
   ```

## Build via GitHub Actions

Push this directory to a GitHub repository. The included `.github/workflows/android-build.yml` workflow builds `app-debug.apk` on every push to `main` and uploads it as an artifact.

## Safety note on system apps

- User apps run `pm uninstall <package>`.
- System apps run `pm uninstall --user 0 <package>` (removes only for the primary user, leaving the system image intact).
- Toggle **Keep data** to pass `-k` and preserve app data/cache.
- To restore a removed system app later from a computer:
  ```bash
  adb shell cmd package install-existing <package>
  ```
