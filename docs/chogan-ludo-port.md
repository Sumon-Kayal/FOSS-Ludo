# Native Chogan Ludo port

Source: https://github.com/Sumon-Kayal/chogan/tree/main/www/games/ludo (uploaded Chogan snapshot, 2026-12-10). Original copyright and MIT notice: [third-party/chogan-MIT.txt](../third-party/chogan-MIT.txt). FOSS Ludo retains GPLv3 as its project license. No Carrom code or browser game is included in this working tree.

| Upstream component | Native counterpart |
| --- | --- |
| Board track, safe cells, home lanes, legal moves | LudoEngine.kt |
| Quick/full, 2–4 seats, sixes, captures and exact finish | LudoEngine.kt |
| Easy/medium/hard AI | LudoEngine.think |
| Turn state and committed rolls | LudoSession.kt |
| Save/restore | LudoSave.kt and MatchStore.kt (atomic `filesDir/match-state.json`; SharedPreferences is legacy fallback only) |
| Board and token rendering | BoardGeometry.kt, LudoBoardView.kt and existing FOSS SVGs |
| Native home/setup/game controls | MainActivity.kt |

The Chogan rule variant preserves extra rolls after captures and reaching home, and a turn passes if no move exists. FOSS classic preserves the previously documented no-bonus capture/finish rules and unusable-six behavior. Chogan starts at seat 0 (chosen colour; red by default); FOSS classic chooses the first seat uniformly. Both use the existing SecureRandom-based DiceEngine; AI tie-breaking and cosmetic faces do not determine dice outcomes.

The original web extraction passed 32 upstream assertions before porting. The Kotlin project includes separate JVM tests; Android assembly and JVM tests have passed on CI. Each new change is built again. Build with JDK 17, Gradle 8.10.2 and Android SDK 35 (the Gradle wrapper is committed): ./gradlew :app:testDebugUnitTest :app:assembleDebug.

Implemented: native home/setup/pause/settings/results, board themes, audio/haptics, token and capture animation, constrained 3D dice presentation, illustrated tutorial, player names, mixed AI and match statistics, English/Bengali/Hindi localization. Pending: additional languages, device accessibility, motion calibration, full dependency-license audit and release readiness. The deterministic daily challenge remains disabled to preserve unpredictable normal-game dice.

Earlier revisions have CI-built debug APKs; the current 1.3-alpha development revision requires passing checks before a manual debug artifact can be treated as usable. It is not a production-signed or device-certified release.

The full GPLv3, Apache-2.0 and upstream MIT notices are also bundled in Android assets and available in the About dialog. The new text-free Ludo illustrations are original FOSS Ludo SVG artwork. Other dependency notices still require audit before release.

The [hybrid libGDX rendering layer](libgdx-integration.md) is separate from Chogan-derived rules, AI and persistence. libGDX retains Apache-2.0 licensing, and its attribution is bundled alongside the existing license notices.
