# FOSS Ludo

Free, open-source native Android Ludo, with fair dice and the classic physical-board experience.

- App name: FOSS Ludo
- Package: `com.sumon.fofssludo`
- Project license: [GNU GPL v3](LICENSE)
- Original Chogan Ludo attribution: [MIT notice](third-party/chogan-MIT.txt)

## Update00 development snapshot

Native Kotlin Android game with three rule variants (including traditional blockades), 2–4 seats, quick/full games, mixed human/AI play, local saves, custom names, four board themes, sound/haptics, animated tokens, software 3D dice and optional shake/swipe. English, Bengali and Hindi UI resources. Original 145 SVG runtime assets plus separately licensed Kenney artwork and sounds. No Carrom, WebView or embedded web game is used.

## Build

JDK 17, Gradle 8.10.2 and Android SDK 35. Minimum Android API 24. Gradle wrapper and GitHub Actions debug build are included.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Android debug CI has compiled and tested the native game, including the themed-board and 3D-dice commits. The current commit has its own CI run. Physical-device testing and production signing remain pending.

See [game design](docs/game-design.md), [native port](docs/chogan-ludo-port.md), [assets](docs/assets.md) and [dice design](docs/realistic-dice-engine.md).

The Android debug build workflow runs on pushes to Update00 and main, and pull requests. On success, download the FOSS-Ludo-debug artifact from the Actions run; it contains FOSS-Ludo.apk and SHA256SUMS. The APK is debug-signed, not a production release.
