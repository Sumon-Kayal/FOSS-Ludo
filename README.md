<p align="center">
  <img src="app/src/main/assets/svg/branding/app_icon.svg" width="112" alt="FOSS Ludo logo">
</p>

<h1 align="center">FOSS Ludo</h1>

<p align="center">A free, open-source, entirely offline Ludo game for Android, built with native Kotlin.</p>

<p align="center">
  <a href="https://github.com/Sumon-Kayal/FOSS-Ludo/actions/workflows/build-test.yml?query=branch%3Amain"><img alt="Android build and regression tests" src="https://github.com/Sumon-Kayal/FOSS-Ludo/actions/workflows/build-test.yml/badge.svg?branch=main"></a>
  <a href="https://github.com/Sumon-Kayal/FOSS-Ludo/actions/workflows/codeql.yml?query=branch%3Amain"><img alt="CodeQL" src="https://github.com/Sumon-Kayal/FOSS-Ludo/actions/workflows/codeql.yml/badge.svg?branch=main"></a>
  <a href="LICENSE"><img alt="GPL v3" src="https://img.shields.io/badge/license-GPLv3-blue.svg"></a>
  <img alt="Android 9.0+" src="https://img.shields.io/badge/Android-9.0%2B-3DDC84">
  <img alt="Development (alpha)" src="https://img.shields.io/badge/version-1.3--alpha-orange">
</p>

[Download](#download) · [Features](#features) · [Build from source](#build-from-source) · [Documentation](#documentation) · [Changelog](CHANGELOG.md) · [Contributing](#contributing) · [License](#license-and-acknowledgements)

## Overview

FOSS Ludo brings the traditional physical-board experience to Android without requiring an internet connection. Play with friends on one device or challenge computer opponents, customize the rules, and resume a saved match at any time.

The application is written in Kotlin with native Android views, editable SVG artwork and a native projected 3D die with libGDX rotation math, plus an optional OpenGL ES board background and victory-particle renderer. It does not use a WebView or an embedded browser game.

**Development status:** Alpha (`1.3-alpha`, Android version code 2). Automated tests and manual debug APK workflows are available; a build is usable only after its required checks pass. The current distribution scope is manual debug-signed APK artifacts only; production signing and F-Droid distribution are deferred. Physical-device verification is pending.

## Features

- **Offline gameplay:** 2–4 local players, pass-and-play, computer opponents, optional complete rankings and four-seat 2-vs-2 teams.
- **Customizable rules:** Chogan, FOSS Classic and FOSS Traditional presets; configurable blockades and bonus-roll rules, two- or four-token games, selectable starting colour (any two distinct colours in two-player local or AI matches), player names and 12 built-in avatar choices with live previews.
- **Computer opponents:** Easy, medium and hard difficulty, configurable per AI seat.
- **Dice:** Secure random outcomes, 3D presentation with simulated gravity, bounce, tray-wall collisions and friction; tap, velocity-sensitive flick, hold-to-throw and optional directional shake/tilt controls; continuous previous-face startup, damped settling and floor-aligned shadows. Motion affects presentation only, not the result.
- **Appearance studio:** 13 board themes, eight pawn styles, eight dice materials, independent table backgrounds, live previews, three appearance presets, random combinations and defaults. The original four board theme IDs remain supported.
- **Home and match lobby:** Illustrated play cards, resume, navigation, full-screen setup, visual seat preview, remembered configurations and three house-rule presets.
- **Board and controls:** Direct pawn touch, legal halos, destination and capture previews, shared-square stack badges, optional auto-move, rotation-aware touch and corner player panels, an active-row dice tray, immersive mode, inactive-yard dimming, movement trails, capture highlights, precision magnifier and legal-pawn buttons.
- **Display and audio:** Independent system/light/dark UI, automatic/economy/balanced/high rendering modes, optional 2D dice, classic/wooden/silent sound packs, volume and haptics. High quality enables optional OpenGL ES 2 board/table artwork and batched victory confetti when 2D dice are not selected; native Canvas remains the fallback.
- **Local progress:** Up to eight local match slots (active plus seven archived), optional per-action countdowns, atomic match saves, resume, persistent achievements, dice-frequency statistics, winning streaks, the latest 50 completed matches, reusable named local profiles and cumulative personal, game-mode and opponent-difficulty records, fastest human victories, statistics reset and JSON progress export/import.
- **Practice and results:** Seven interactive scripted exercises, corner-aligned player panels with countdown rings and token progress dots, session event feed, detailed per-player results, ranked podium, match duration, sixes, captures and session-earned achievements, adaptive wide-screen layout and optional result sharing through the Android share sheet.
- **Accessibility:** Colour-independent token symbols, descriptive board accessibility actions, keyboard/D-pad pawn selection (focus the board, use Left/Right to select a legal pawn, then Enter/Space/D-pad Center to move), reduced motion and adjustable animation speed.
- **Languages:** English, Bengali and Hindi, selectable in the app (or through Android 13+ system per-app language settings).

The game intentionally has no online, LAN or Bluetooth multiplayer. All gameplay and progress stay on the device; no account is required, and the application declares no network permissions.

## Download

Use the manual [Android debug APK workflow](https://github.com/Sumon-Kayal/FOSS-Ludo/actions/workflows/android-build.yml).

1. Choose **Run workflow**, select the source branch using GitHub's native branch selector and choose an ABI (`universal`, `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`). Starting a run requires repository write access. Without it, use an existing successful run, ask a maintainer to start one, or run the workflow in your own fork.
2. Open the successful run and download `FOSS-Ludo-debug-<abi>.tar.gz` (GitHub sign-in may be required).
3. Extract the archive to obtain `FOSS-Ludo.apk`, `SHA256SUMS`, `signing-info.txt` and `build-info.txt`.
4. Verify and install the APK on Android 9.0 or later.

```sh
tar -xzf FOSS-Ludo-debug-universal.tar.gz
sha256sum -c SHA256SUMS
```

APK artifacts expire after seven days. No tag, GitHub release or production signing credentials are created. Automatic Build and test runs publish regression evidence only. The app uses the Java libGDX GL binding without requesting native engine libraries; verify resolved APK contents before assuming ABI neutrality.

Debug keys generated on fresh CI runners may differ. If Android rejects an update because the certificates differ, **do not uninstall until you have a supported and verified progress migration method**. Update00 and older builds without progress export also disable Android backup; uninstalling those builds can permanently erase progress. Keep the installed app and seek a compatible signing key or another supported migration method. For builds with progress export, export and verify the backup before uninstalling, then import it after installation. Do not use these APKs for production distribution. See [manual debug build instructions](docs/test-release.md).

> The application ID changed in update05 to `com.sumon.fossludo`. Android treats earlier development builds as separate apps, and their backups are intentionally unsupported. Start fresh in update05. Backups exported by the corrected application ID include game progress and statistics, not app preferences. Export success requires reading back the exact bytes written; if an operation is interrupted or the provider cannot verify the file, export again.

## Build from source

### Requirements

| Component | Version |
| --- | --- |
| Android OS | 9.0+ (API 28) |
| Compile / target SDK | 35 |
| Android SDK Build Tools | 35.0.0 |
| JDK | 17 |
| Gradle | 8.10.2 (included wrapper) |

Install Android Studio or configure the Android SDK, JDK and `ANDROID_HOME` locally. No separately installed Gradle is required.

```sh
git clone --branch main https://github.com/Sumon-Kayal/FOSS-Ludo.git
cd FOSS-Ludo
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

On Windows, use:

```bat
gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

The local debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions packages it as `FOSS-Ludo.apk`. To request a specific native-library ABI locally, run `./gradlew -PtargetAbi=arm64-v8a :app:assembleDebug`; omit the property for a universal build.

## Testing

The Build and test workflow runs on every branch push and pull request, or manually on the selected branch. It runs static checks, JVM tests, Android Lint, Detekt reporting, focused Semgrep and Android 10 instrumentation, and uploads regression evidence. The manual Android debug APK workflow reuses the same checks and uploads a signed, checksummed tar.gz only after success. The repository includes JVM tests for game rules, AI play, save migration, interrupted writes, statistics, dice motion and gameplay regressions. The regression bot checks 180 simulated matches, 12,000 dice rolls for valid face range, SVG inventory and XML integrity, translation parity and offline permission policy.

```sh
python3 .github/scripts/regression_bot.py static
./gradlew :app:testDebugUnitTest
python3 .github/scripts/regression_bot.py report
```

[CodeQL](https://github.com/Sumon-Kayal/FOSS-Ludo/actions/workflows/codeql.yml) scans Java/Kotlin, Python and GitHub Actions on pushes to `main`, `Update*` and `update*` branches, pull requests, and manual runs. For other branches, run the workflow manually.

The renderer reuses geometry buffers, and countdown/progress presentation are separated from the activity; see [technical optimization](docs/technical-optimization.md). Automated tests do not replace physical-device, accessibility or performance testing. Dice range tests are not a statistical proof of uniformity.

## Project structure

```text
app/src/main/java/com/sumon/fossludo/
├── ludo/       # Rules, session, board, persistence and statistics
├── ui/         # Native UI, SVG, dice and optional OpenGL rendering
├── DiceEngine.kt
└── MainActivity.kt
app/src/main/assets/  # Artwork, audio and license notices
app/src/main/res/     # Android resources and translations
app/src/test/         # JVM regression tests
app/src/androidTest/  # Android runtime smoke and backup tests
.github/workflows/    # Build and regression automation
docs/                 # Technical documentation
third-party/          # Attribution and source assets
```

## Documentation

### Gameplay and design

| Document | Description |
| --- | --- |
| [Game design](docs/game-design.md) | Architecture and design goals |
| [Ludo rules](docs/ludo-rules-research.md) | Rule presets and gameplay research |
| [Advanced gameplay](docs/advanced-gameplay.md) | Rankings, teams, timers, save slots and AI |
| [Offline feature expansion](docs/offline-feature-expansion.md) | Customization, motion and progression |
| [Native UI overhaul](docs/ui-overhaul.md) | PDF-derived game presentation, stable board layout and Android-style supporting screens |
| [UI completion](docs/ui-completion.md) | Practice, layouts, startup and avatars |

### Engineering and distribution

| Document | Description |
| --- | --- |
| [Native port](docs/chogan-ludo-port.md) | Chogan-derived implementation and attribution |
| [Dice engine](docs/realistic-dice-engine.md) | Outcome-constrained 3D dice design |
| [Stability](docs/stability-pass.md) | Atomic persistence and lifecycle handling |
| [Technical optimization](docs/technical-optimization.md) | Rendering and performance engineering |
| [Hybrid libGDX renderer](docs/libgdx-integration.md) | GPU/Canvas responsibilities, quality modes and validation |
| [Regression bot](docs/regression-bot.md) | Automated verification |
| [Manual debug builds](docs/test-release.md) | Debug signing, artifact download and migration precautions |
| [Asset catalog](docs/assets.md) | Runtime SVG integration and inventory |
| [Third-party assets](THIRD_PARTY_ASSETS.md) | Asset provenance and licensing |

### Project background

| Document | Description |
| --- | --- |
| [Developer's confession](docs/developer-confession.md) | The project's origins, AI-Driven UI Engineering and Android-only development workflow |

Some engineering documents describe earlier development phases; the README summarizes the current branch's features and distribution policy.

## Roadmap

- Verify the new ranking, team, timer and multi-save modes on physical devices.
- Verify player profiles, history, reset and backup/restore on physical devices.
- Verify all 13 board themes, rotated touch, magnifier, large fonts, low-RAM rendering and the full-screen lobby on physical devices.
- Validate GPU initialization, context recreation, Canvas fallback, rendering parity, frame timing, battery use and APK size across devices before claiming performance gains.
- Consider foldable posture awareness, animated backgrounds, music and individual haptic settings; these are not implemented.
- Add original recorded sound effects.
- Validate debug-signed APK artifacts, instrumentation coverage, lint, dependency notices and device compatibility. Production signing and F-Droid packaging are out of scope for this phase.

Network multiplayer is outside the project scope.

## Contributing

Bug reports, translations, accessibility improvements and code contributions are welcome through [GitHub Issues](https://github.com/Sumon-Kayal/FOSS-Ludo/issues) and [pull requests](https://github.com/Sumon-Kayal/FOSS-Ludo/pulls).

Use the active development branch, preserve the offline-only design, keep changes focused, add regression tests for behavior changes, and document the provenance and license of any imported assets. When reporting a bug, include the Android version, device model, build or commit, reproduction steps and relevant logs without personal information.

## License and acknowledgements

FOSS Ludo is licensed under the [GNU General Public License, version 3](LICENSE). Third-party components and assets retain their respective licenses.

- Chogan-derived Ludo code: [MIT notice](third-party/chogan-MIT.txt).
- Kenney artwork and sound assets: CC0 1.0; see [asset provenance](THIRD_PARTY_ASSETS.md).
- Kotlin coroutines, AndroidSVG, libGDX core and Android backend 1.14.2 and Gradle wrapper: applicable Apache-2.0 licensing; see the [bundled license text](app/src/main/assets/licenses/Apache-2.0.txt) and upstream notices.
- [libGDX integration and limitations](docs/libgdx-integration.md); [bundled libGDX attribution](app/src/main/assets/licenses/LibGDX.txt).

Application ID: `com.sumon.fossludo`.
