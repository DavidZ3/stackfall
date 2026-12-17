# Stackfall

[![CI](https://github.com/DavidZ3/stackfall/actions/workflows/ci.yml/badge.svg)](https://github.com/DavidZ3/stackfall/actions/workflows/ci.yml)

A falling-block puzzle game for Android, written in Kotlin with Jetpack Compose.

Planning: see [PLAN.md](PLAN.md) for the design and architecture.
Work is tracked in [GitHub milestones](https://github.com/DavidZ3/stackfall/milestones)
and [issues](https://github.com/DavidZ3/stackfall/issues).

## Building

Requirements: Android Studio (for its bundled JDK 21 and the Android SDK).

Command-line builds must use Android Studio's JDK, not the `java` on PATH:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
```

Git Bash: `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"` then `./gradlew assembleDebug`.

The first build downloads Gradle 9.6.0 and Android SDK platform 37.2 automatically.
The debug APK ends up in `app/build/outputs/apk/debug/app-debug.apk`.

Useful tasks: `:engine:test`, `:app:testDebugUnitTest`, `test`, `lint`, `assembleDebug`.

### Running on the emulator

The instrumented tests and the UI checks need an emulator (AVD) named exactly `Pixel_8_API_36`. Create it in Android Studio's Device Manager: device **Pixel 8**, system image **API 36** (the Google Play x86_64 image).

The Git Bash and PowerShell blocks run the same steps in the same order.

Git Bash:

```bash
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
SDK="$LOCALAPPDATA/Android/Sdk"
"$SDK/emulator/emulator" -avd Pixel_8_API_36 -no-snapshot-save -no-boot-anim &
"$SDK/platform-tools/adb" wait-for-device
until [ "$("$SDK/platform-tools/adb" shell getprop sys.boot_completed | tr -d '\r')" = "1" ]; do sleep 2; done
./gradlew :app:connectedDebugAndroidTest
./gradlew installDebug
"$SDK/platform-tools/adb" shell am start -n dev.stackfall/.MainActivity
"$SDK/platform-tools/adb" emu kill
```

PowerShell:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
Start-Process "$sdk\emulator\emulator.exe" -ArgumentList "-avd Pixel_8_API_36 -no-snapshot-save -no-boot-anim"
& "$sdk\platform-tools\adb.exe" wait-for-device
while ((& "$sdk\platform-tools\adb.exe" shell getprop sys.boot_completed).Trim() -ne "1") { Start-Sleep -Seconds 2 }
.\gradlew.bat :app:connectedDebugAndroidTest
.\gradlew.bat installDebug
& "$sdk\platform-tools\adb.exe" shell am start -n dev.stackfall/.MainActivity
& "$sdk\platform-tools\adb.exe" emu kill
```

Wait for the boot to finish before running Gradle (a cold boot takes a few minutes). Run `adb emu kill` when you are done, because only one emulator should run at a time.

### Release builds

`assembleRelease` (APK) and `bundleRelease` (AAB, the format Play uploads) sign with your upload
key when one is configured. When no signing input is configured they fall back to the debug key,
so a release build can always be installed for testing. A debug-signed release is not suitable for
publishing.

The signing inputs come from `keystore.properties` in the repo root or from environment variables
(`SIGNING_*`, see the table). Precedence is per key: a value in `keystore.properties` wins over the
environment variable for that same key, and the two sources can be mixed. A blank value (empty or
only spaces) counts as not set, so an undefined CI secret falls back to the debug key.

| Property in `keystore.properties` | Environment variable | Meaning |
|---|---|---|
| `storeFile` | `SIGNING_STORE_FILE` | Path to the keystore. Repo-relative or absolute |
| `storePassword` | `SIGNING_STORE_PASSWORD` | Keystore password |
| `keyAlias` | `SIGNING_KEY_ALIAS` | Alias of the upload key |
| `keyPassword` | `SIGNING_KEY_PASSWORD` | Password of the upload key |

Once `storeFile` is set, all four values are required. If one is missing or wrong, the build fails
instead of silently falling back to the debug key.

In a `.properties` file a backslash is an escape character, so write paths with forward slashes
(`storeFile=C:/keys/stackfall-upload.jks`), or double the backslashes (`C:\\keys\\...`).

Example `keystore.properties` (keep it out of git; it is gitignored, and so are `*.jks` and `*.keystore`):

```properties
storeFile=../stackfall-upload.jks
storePassword=...
keyAlias=upload
keyPassword=...
```

To create the upload key (run once, and choose the passwords yourself):

```bash
keytool -genkeypair -v -keystore ../stackfall-upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
```

Back up the keystore and its passwords somewhere outside the repo, for example a password manager
and an encrypted backup. Losing the upload key means you can no longer publish updates under the
same app identity.

Never commit the keystore or the passwords.

## Install on your phone

Every green CI run on `main` replaces the rolling prerelease `latest` on the
[Releases page](https://github.com/DavidZ3/stackfall/releases/tag/latest), which holds the debug APK as `stackfall.apk`.

The easiest route is the phone itself:

1. On the phone, open the Releases page above in the browser, signed in to GitHub (the repo is private), and tap **Latest build**.
2. Tap `stackfall.apk`. The first time, Android asks you to allow installs from that browser or file manager; allow it.
3. Install. If an older build signed with a different key is installed (the first install after #124), uninstall it first. This erases saved games once.

Other routes:

- Without a phone: open the latest green CI run on `main` in the [Actions tab](https://github.com/DavidZ3/stackfall/actions/workflows/ci.yml?query=branch%3Amain) (a GitHub login is needed) and download the `stackfall-debug-apk` artifact (kept for 30 days). Unzip it to get `app-debug.apk`.
- With USB: `adb install -r stackfall.apk` (or `app-debug.apk` from the artifact), with adb on the PATH, USB debugging on, and the phone connected.
