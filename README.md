# FOSS Ludo

A free and open-source native Android Ludo game project focused on fair dice rolls and a physical board-game experience.

- App name: FOSS Ludo
- Application ID (planned): `com.sumon.fofssludo`
- APK name (planned): `FOSS-Ludo.apk`
- License: [GNU GPL v3](LICENSE)

## Current development snapshot

The Update00 branch contains a Kotlin dice engine and 15 original SVG assets: a board, six dice faces, four player tokens, an icon, wordmark, splash graphic and roll button. The engine uses SecureRandom.nextInt(6) + 1 and commits the result before its 1.2-second cosmetic animation. It requires kotlinx-coroutines-core (or kotlinx-coroutines-android).

This is not yet a buildable Android application. No Gradle configuration, activity, manifest, game rules or APK are included. SVGs are source assets; Android needs SVG rendering or conversion to suitable drawables. Text in branding is a draft and may require font-independent paths for production.

See [design notes](docs/realistic-dice-engine.md) for planned gameplay and rendering features.
