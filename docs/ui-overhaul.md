# UI overhaul

Implementation follows the December 12, 2026 research brief. It retains the existing game rules, secure dice results, native Kotlin views, API 28 (Android 9) minimum, offline policy and saved record schema.

- Home: illustrated modes, resume, navigation to appearance, records and settings; small and large-font layouts.
- Match lobby: full-screen, colour and seat preview, remembered local/AI setup and three custom house-rule presets.
- Appearance: the four original board IDs plus nine new palettes; eight pawn styles and dice materials, independently selectable table textures, live preview, three appearance presets, random and restore defaults. All 13 board SVGs have identical geometry.
- Gameplay: optional immersive bars, manual rotation with inverse touch mapping, synchronized HUD corners, legal-pawn buttons and a touch magnifier, active-player tray outline, inactive yards, movement trail and capture highlight; capped recent events derived from committed state. The 3D presentation remains the default except on low-RAM devices when Automatic is selected. 2D presentation does not generate outcomes.
- Results: actual match duration, sixes, captures, existing player totals, ranked podium only when ranks are determined, session-earned milestones, rematch/share/home.
- Settings: separate board and app UI modes, classic/wooden/silent audio, volume, haptics, motion/accessibility toggles, immersive and rendering presets.
- Existing profile, avatar, saved-game, backup, achievement and statistics workflows remain available.

The event feed and new-achievement summary are session/UI state, not an added persistent save format. Device-specific foldable posture APIs, animated backgrounds, independent haptic toggles for every action and a music soundtrack are not included. Artwork and sound reuse existing offline assets or original native drawings; no network dependency or permission was added.

Verification: run static asset/translation checks, JVM regressions, lint, Detekt, Semgrep, Android emulator instrumentation and CodeQL. Physical-device visual review (including rotated touch, font scaling, compact devices and low-RAM rendering) remains necessary.
