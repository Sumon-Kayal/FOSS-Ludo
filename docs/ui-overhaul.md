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

## Update06 — PDF visual refinement

Page 4's blue/purple mode cards and green resume/start actions are implemented using native gradient drawables, with an icon-based bottom bar. The lobby displays the four colour seats and their actual occupancy alongside the existing setup controls. Page 8's appearance categories are presented as selectable visual cards with a shared live board/dice preview and retained preset storage. Native pawn samples use the same mathematical renderer as gameplay; non-classic pawns have shaded depth, shadows and distinct shapes. The victory view groups real totals in statistic cards and retains the ranked-only podium. The duplicate gameplay header controls are replaced by a single pause action; board geometry and touch coordinates remain unchanged.

This is a focused implementation of the PDF's visual concepts, not a pixel-identical reproduction. Advanced animated backgrounds, procedural board material textures, active-seat dice relocation, individual haptics and device-specific foldable APIs are deferred. Existing SVG and audio assets remain in use. Physical-device visual and accessibility verification is required.

## Update07 — Traditional board-first layout

The portrait match places the turn banner and timer above the board, with two corner-aligned player cards above and two below. A single interactive dice tray follows the active player's rotated home row, with equal reserved slots so the board does not resize between turns. The tray is not recreated when player cards refresh. A full-width roll button remains available for accessibility and keyboard use; precision actions wrap on narrow or large-font displays. Landscape and wide layouts retain the separate control column. Rotation and event history are available from the pause menu. Home help and about actions share a row when space permits.

Board geometry, dice outcome generation, game rules, animation timing, save records, and existing appearance options remain unchanged. Verify actual board sizing, text wrapping and active-row dice movement on physical devices.

### Android-style supporting screens

The home screen uses a fixed native app header, primary game-mode cards and compact icon/list actions. Records use consistent navigation rows. Settings use native switches, labelled selections and accessible section headings, with the existing explicit Save/Cancel behavior. The lobby groups each player's name, avatar, AI switch and difficulty together; the appearance editor places board and dice previews side by side. Statistics and history are separated into readable cards. All screens retain existing translations and data flows. The gameplay layout is unchanged in this pass. Device inspection is still needed to confirm spacing and focus at large font scales.
