# Native Chogan Ludo port

Source: https://github.com/Sumon-Kayal/chogan/tree/main/www/games/ludo (uploaded Chogan snapshot, 2026-12-10). Original copyright and MIT notice: [third-party/chogan-MIT.txt](../third-party/chogan-MIT.txt). FOSS Ludo retains GPLv3 as its project license. No Carrom code or browser game is included in this working tree.

| Upstream component | Native counterpart |
| --- | --- |
| Board track, safe cells, home lanes, legal moves | LudoEngine.kt |
| Quick/full, 2–4 seats, sixes, captures and exact finish | LudoEngine.kt |
| Easy/medium/hard AI | LudoEngine.think |
| Turn state and committed rolls | LudoSession.kt |
| Save/restore | LudoSave.kt and SharedPreferences |
| Board and token rendering | BoardGeometry.kt, LudoBoardView.kt and existing FOSS SVGs |
| Native home/setup/game controls | MainActivity.kt |

The Chogan rule variant preserves extra rolls after captures and reaching home, and a turn passes if no move exists. FOSS classic preserves the previously documented no-bonus capture/finish rules and unusable-six behavior. Chogan starts at red; FOSS classic chooses the first seat uniformly. Both use the existing SecureRandom-based DiceEngine; AI tie-breaking and cosmetic faces do not determine dice outcomes.

The original web extraction passed 32 upstream assertions before porting. The Kotlin project includes separate JVM tests; Android assembly and these new tests still need a real Gradle/Android SDK run. Build with JDK 17, Gradle 8.10.2 and Android SDK 35 (a Gradle wrapper is not committed): gradle :app:testDebugUnitTest :app:assembleDebug.

Pending: full production navigation and settings, native translations, sound, haptics, animated token travel/capture, 3D dice physics, tutorial graphics, achievements, theme integration, screen-size/accessibility testing, dependency license packaging and CI. The deterministic daily challenge is not enabled because FOSS Ludo requires unpredictable dice in normal gameplay; it would need an explicitly separate ruleset and UI.

The app is a native development prototype, not a verified release APK.

The full GPLv3 and upstream MIT notices are also bundled in Android assets and available in the About dialog. The new text-free Ludo illustrations are original FOSS Ludo SVG artwork. Other dependency notices still require audit before release.
