# Native UI and gameplay polish

Original GPLv3 Kotlin, no new runtime libraries. The prior UI overhaul passed Android CI. This revision adds:
- Three geometry-identical board SVG variants, plus existing wood/felt surroundings.
- Player names, mixed AI seats (seat one remains human), per-seat counters, v1-to-v2 save migration, atomic completed-match statistics, rematch configuration and milestones.
- Software-projected 3D dice with opposite faces summing to seven, damped spin, ballistic bounce arcs, perspective, shading and an existing SVG tray. Tap, swipe or optional accelerometer shake changes presentation strength only. The secure result is persisted before animation. This is a constrained visual physics model, not an unconstrained rigid-body collision solver.
- Compact-height and large-text scroll fallback, numbered legal tokens, improved stacking, finished-token artwork, system reduced-motion handling.

Statistics cover completed matches recorded by the upgraded version. Earlier v1 saves have no per-seat counts; those begin at zero. Match IDs prevent duplicate counting when the same completed match is saved again. The board geometry and game rules are unchanged. No network permission, external physics dependency or telemetry.

English, Bengali and Hindi translations are provided in Android resources, with Android 13+ per-app language selection available through system settings. Other upstream languages remain untranslated. Remaining work: device accessibility and motion calibration, detailed match history, physical-device testing and additional languages. Visual changes must be tested on phones/tablets before a stable release.
