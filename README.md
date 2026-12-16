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
