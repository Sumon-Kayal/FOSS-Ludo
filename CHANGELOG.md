# Changelog

All notable changes to FOSS Ludo are documented here. Entries follow the Android version declared when the changes were committed, rather than retroactively assigning earlier development work to a newer version. Development entries are not published release tags.

## [1.3-alpha] — 2026-12-13 (development)

Android version code: 2.

### Changed

- Bumped the Android version name from `0.1.0-dev` to `1.3-alpha` and incremented the version code from 1 to 2 ([ce64c11](https://github.com/Sumon-Kayal/FOSS-Ludo/commit/ce64c11e4fcd0c783ba0a316f9df8bf2a2813fc2)).
- Updated the README development status and version badge; synchronized design, rendering, assets, testing, distribution and dependency attribution documentation.
- Created and reconstructed this changelog from the repository history, including the detailed previous-version record below.

### Verification and distribution

- Inherits all earlier gameplay and hybrid rendering work. No new rendering or gameplay feature was introduced by the version-bump commit itself.
- Android 9+ (API 28), compile/target SDK 35, JDK 17, GPLv3 and the corrected application ID remain unchanged.
- CI and physical-device GPU/fallback, accessibility, performance and dependency-license verification remain required.
- Manual debug-signed APK distribution only; no production signing, F-Droid publication or release tag.

## [0.1.0-dev] — Initial development through 2026-12-13

Android version code: 1. Covers initial repository creation, Updates 00–07, intermediate audit/UI pull requests and the Update08 hybrid rendering commits preceding the version bump. Some early PR titles referred to an alpha, but the declared version remained `0.1.0-dev`.

### Foundation and native game port — Update00

- Established the GPLv3 project, native Kotlin Android application, secure six-sided dice engine, design document and original SVG artwork catalog.
- Ported Chogan Ludo rules, track, safe squares, home lanes and AI to Kotlin; preserved upstream MIT copyright and permission notice. An experimental unrelated Carrom port was added and subsequently removed, leaving a Ludo-only project.
- Added 2–4-player offline pass-and-play, computer and mixed matches, quick/two-token and full/four-token matches, three rule presets (Chogan, FOSS Classic and FOSS Traditional), configurable blockades and bonus rolls, legal move validation, captures and exact finish.
- Added easy, medium and hard AI, custom names and colours, themed boards, native home/setup/game/pause/settings/results screens, animated pawn steps and captures, and local progress.
- Added ranked matches, 2-vs-2 teams, optional per-action countdowns, active plus seven archived match slots, achievements and completed-match history/statistics.
- Introduced an outcome-constrained projected 3D dice with gravity, spin, bounce, friction, swipe and optional motion input; secure RNG remains independent of presentation.
- Added seven interactive practice lessons, localized settings, shareable results, adaptive layout, colour-independent token indicators and reduced-motion controls.
- Integrated SVG artwork, launcher icons and Kenney CC0 source-only board/UI vectors and packaged sound effects, with provenance and license notices.
- Added English, Bengali and Hindi resources, native insets, accessibility and lifecycle improvements, atomic match storage and committed-roll restoration.
- Added debug APK build automation and regression checks for offline policy, rules, simulation, SVG/XML consistency, translations and dice range; addressed initial review findings and documented build/contribution instructions.

Source: [PR #1](https://github.com/Sumon-Kayal/FOSS-Ludo/pull/1), [game design](docs/game-design.md), [Chogan port](docs/chogan-ludo-port.md).

### Startup, profiles, progression and dice refinement — Update01

- Added skippable cold-start animation, 12 original selectable avatar presets with live previews and snapshot v5 backward compatibility for existing in-namespace saves.
- Added reusable named local profiles, personal and mode/difficulty records, fastest human wins, richer match history, statistics reset and JSON progress export/import.
- Split progress dialogs, match setup and monotonic turn clock from the activity; reused board/dice geometry buffers and reduced rendering allocations.
- Improved dice rotation continuity from the previous face, projected floor contact and shadows, fixed-step angular physics, velocity-sensitive flicks, holds and directional shake/tilt controls.
- Hardened backup IO, timer phase handling, roll count saturation, profile capacity reservation and avatar accessibility; added regression tests for these cases.
- At this stage distribution was restricted to verified debug-signed test prereleases; signature pipeline errors became blocking and CI action versions/concurrency were tightened. This historical policy was superseded by the manual artifact-only workflow below.

Source: [PR #2](https://github.com/Sumon-Kayal/FOSS-Ludo/pull/2), [advanced gameplay](docs/advanced-gameplay.md), [technical optimization](docs/technical-optimization.md).

### ABI selection and security automation — Update02

- Added validated Gradle target ABI selection and manual GitHub branch selection for universal, armeabi-v7a, arm64-v8a, x86 and x86_64 builds.
- Matched test artifact names/downloads to the selected ABI and pinned builds to the dispatched commit.
- Added CodeQL scanning for Java/Kotlin, Python and GitHub Actions; retained automated regression checks.

Source: [PR #3](https://github.com/Sumon-Kayal/FOSS-Ludo/pull/3).

### Direct pawn interaction and match HUD — Update03

- Allowed any two distinct player colours in two-seat local and AI games, preserving selection across rematches and saves.
- Replaced visible numbered pawn selectors in ordinary matches and practice with direct legal-pawn interaction, while preserving keyboard and accessibility actions.
- Added shared-square stack badges, pulsing legal halos, pawn hops, player-avatar countdown rings, token progress dots, AI difficulty labels and per-player results.
- Added coverage for all 12 ordered colour pairs, bot legality, save compatibility and stack hit testing; hardened focus and accessible move handling.
- Corrected development-stage wording and ABI concurrency/documentation; separated the standard project README from the Developer's Confession documenting the phone-only AI-assisted engineering workflow.

Source: [PR #4](https://github.com/Sumon-Kayal/FOSS-Ludo/pull/4).

### Security, persistence and UI consolidation — Update05

- Corrected application ID to `com.sumon.fossludo`. Earlier application-ID backups are intentionally unsupported; this is an installation/data migration boundary.
- Serialized staged persistence on a background disk worker, verified export readback and staged saves, bounded reads/writes and strict UTF-8/JSON decoding, validated schema and board invariants, and synced the directory before acknowledging writes.
- Preserved committed records on failed saves; handled pending document-picker results, recreation, unexpected/duplicate callbacks, cancellation and startup loading safely.
- Replaced invalid launcher resource alias with a legacy mipmap vector; retained adaptive/themed icons, bounded license reads, safe theme and locale handling, and sanitized diagnostics.
- Added Android 10 (API 29) instrumentation, Android Lint, Detekt, focused Semgrep, and consolidated/guarded CI; corrected coroutine, directory-sync, replacement-event and Kotlin compilation issues.
- Raised minimum supported OS to Android 9 (API 28) with compile/target SDK 35.
- Introduced illustrated home/navigation, full-screen match lobby, remembered setup and three house-rule presets; appearance studio with 13 geometry-identical board themes, eight pawn styles, eight dice materials, independent table backgrounds, live preview, three cosmetic presets, random and reset.
- Added immersive display, manual board rotation with inverse touch mapping, rotated HUD, active-player tray, optional precision controls and magnifier, inactive-yard dimming, trails and capture highlights, bounded event feed, ranked podium and detailed results.
- Added independent UI light/dark/system settings, quality modes, 2D dice, classic/wooden/silent sound packs, volume and movement effects; retained localization parity, existing game rules and save schema.

Sources: [PR #5 code audit](https://github.com/Sumon-Kayal/FOSS-Ludo/pull/5), [PR #6 consolidation](https://github.com/Sumon-Kayal/FOSS-Ludo/pull/6), [PR #7 UI overhaul](https://github.com/Sumon-Kayal/FOSS-Ludo/pull/7), [stability notes](docs/stability-pass.md).

### PDF-guided native UI and build policy — Update06

- Refined home with colour-coded mode cards and green resume/start actions, native gradients/ripples and icon navigation; added visual lobby seat occupancy and compact choice groups.
- Redesigned the appearance gallery using real board/background previews, shared native pawn geometry and dice swatches; added shaded non-classic pawns, bounded shader cache, board edge and single pause control.
- Grouped actual result totals in statistic cards while retaining ranked-only podium; corrected startup window initialization and gallery keyboard focus.
- Separated automatic validation from manual debug APK distribution. Manual APK workflow uses branch/ABI selection and packages a verified debug-signed APK with checksum and build/signing metadata in a tar.gz artifact after required checks.
- Removed production signing, F-Droid and GitHub release publication from the active distribution scope; automatic validation retains regression evidence without APK publication.

Source: [PR #8](https://github.com/Sumon-Kayal/FOSS-Ludo/pull/8), [debug build policy](docs/test-release.md).

### Traditional board-first layout and native UI audit — Update07

- Reorganized gameplay around traditional corner HUDs and a single dice tray that follows the active row without resizing the board; stable timer/HUD sizing, scroll fallback, wide layouts and compact accessible controls.
- Aligned Home, Records, Settings, Appearance, lobby, statistics, pause and About with native Android formatting; added dedicated destinations, restored navigation, explicit Save/Cancel, pinned live preview on suitable windows, installed version and separate license actions.
- Added saved-match board thumbnails, mode-filtered history, dice frequency charts, milestone progress, finite native victory particles and cached procedural wood, marble and felt material textures.
- Added Android 13+ modern back callback with legacy fallback and Android 12+ root back behavior; full predictive gesture animations were not implemented.
- Added JVM layout checks and Android UI smoke tests for all 13 board themes, normal/200% font rows, navigation recreation, PNG evidence and a manual API 28/30/33/35/36 compatibility matrix; retained automatic API 29 instrumentation.
- Repaired heading/chart syntax, preview touch handling, localized totals, evidence handling and compact control review findings; synchronized documentation. Real-device and additional compatibility-matrix execution remained outstanding.

Source: [PR #9](https://github.com/Sumon-Kayal/FOSS-Ludo/pull/9), [UI overhaul](docs/ui-overhaul.md).

### Hybrid GPU rendering — Update08, before the version bump

- Added Apache-2.0 libGDX 1.14.2 core and AndroidGL20 binding to the native Kotlin application; quaternion-to-matrix conversion feeds the existing committed-face dice projection.
- Added High-quality hardware Canvas triangle-mesh face lighting on supported Android 10+ hardware canvases; retained path fallback on Android 9/software canvases and the existing 2D mode.
- Added optional OpenGL ES 2 rendering for static board/table SVG textures and batched victory confetti through independent EGL TextureViews. Dynamic pawns, legal indicators, magnifier, touch, accessibility, native menus and dice presentation stay native.
- Added shared reference-counted EGL display lifetime, render-thread frame coalescing, stale output hiding and Canvas fallback. The stock libGDX AndroidApplication runtime is not used.
- Added pure regression tests for quaternion projection, GPU board texture rotation parity and deterministic particle geometry, along with libGDX attribution and technical integration notes.
- Excluded the unused AndroidX Core 1.17 transitive dependency from the GL-only backend after AAR metadata failures with compile SDK 35 / AGP 8.8.2. The correction was committed before the version bump; subsequent CI still needed to pass.
- Preserved game logic, RNG, AI, offline policy, saved record schema and Android 9 minimum. Full GPU pawn/overlay/dice migration, device performance and fallback validation were not completed.

Sources: [2089dbd](https://github.com/Sumon-Kayal/FOSS-Ludo/commit/2089dbdf72f47cba2a7b47ee1e5a5b3c1a5b7fa8), [c1f4a4c](https://github.com/Sumon-Kayal/FOSS-Ludo/commit/c1f4a4c4dc97b766c8290a99faf82a6bf6ea4b02), [a1dae2e](https://github.com/Sumon-Kayal/FOSS-Ludo/commit/a1dae2eceeea6a5e095549ba4678b9b655a1a470), [4746630](https://github.com/Sumon-Kayal/FOSS-Ludo/commit/4746630ac1ea09108ccaf4dcb2bf77b9cebd6c95), [PR #10](https://github.com/Sumon-Kayal/FOSS-Ludo/pull/10), [integration notes](docs/libgdx-integration.md).

### Previous-version verification and boundaries

- Historical features above are grouped by development milestone; temporary features and superseded policies are identified rather than represented as current functionality.
- Earlier revisions produced debug builds and automated test evidence, but the last pre-bump hybrid revision's complete CI and physical-device verification are not asserted here.
- No production-signed APK or F-Droid release is claimed. Network multiplayer remains outside the offline project scope.
- Exact commits and individual review-fix details remain in the [repository history](https://github.com/Sumon-Kayal/FOSS-Ludo/commits/4746630ac1ea09108ccaf4dcb2bf77b9cebd6c95/) and linked PRs.
