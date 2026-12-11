# FOSS Ludo

Free, open-source native Android Ludo, with fair dice and the classic physical-board experience.

- App name: FOSS Ludo
- Package: `com.sumon.fofssludo`
- Project license: [GNU GPL v3](LICENSE)
- Original Chogan Ludo attribution: [MIT notice](third-party/chogan-MIT.txt)

## Update00 development snapshot

Native Kotlin port of Chogan Ludo's rules, AI, quick/full matches and board geometry. FOSS Ludo's secure dice engine remains authoritative. Includes native match/setup prototype, local save/restore and the existing 142 SVG assets. No Carrom, WebView or embedded web game is used.

## Build

JDK 17, Gradle 8.10.2 and Android SDK 35. Minimum Android API 24. Gradle wrapper and GitHub Actions debug build are included.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

The Android build and device testing have not yet been verified.

See [game design](docs/game-design.md), [native port](docs/chogan-ludo-port.md), [assets](docs/assets.md) and [dice design](docs/realistic-dice-engine.md).

The Android debug build workflow runs on pushes to Update00 and main, and pull requests. On success, download the FOSS-Ludo-debug artifact from the Actions run; it contains FOSS-Ludo.apk and SHA256SUMS. The APK is debug-signed, not a production release.
