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
