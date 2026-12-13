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

### Update07 audit remediation

- Repaired Kotlin heading calls and history/chart syntax. Fixed-size board planning depends on window dimensions and font scale, not the active turn, timer or precision-action visibility. HUD rows use stable heights, ellipsized names and complete accessibility descriptions. Short windows can scroll.
- Home, Records, Appearance and Settings retain bottom navigation and restore the selected destination after activity recreation. Appearance and Settings are dedicated pages outside a match; in-match editors remain dialogs, preserving pause and resume. Save/Cancel semantics remain explicit; navigation away discards unsaved edits. Android 13+ uses OnBackInvokedCallback, older releases use the legacy callback. Full predictive gesture animations are not claimed.
- Saved matches have read-only mini-board previews, history is filterable by game mode, statistics include native dice-frequency bars, and milestones display measured progress. Victory presentation has bounded code-generated particles; subtle wood, marble and felt overlays are deterministic cached tiles. Low-memory gameplay can disable overlays through the existing economy/automatic quality modes. Existing game rules and save schema remain unchanged.
- The Android 10 automatic smoke test now renders all 13 board themes to a PNG contact sheet, checks list-row minimum touch size at normal and 200% fonts, and checks destination restoration. Evidence is collected with regression reports. The optional manual UI compatibility workflow tests additional API levels; it must be executed before claiming compatibility results.

Remaining verification: review actual screenshots, physical-device and TalkBack sessions, real foldable posture/hinge behavior, rendering benchmarks, and full screenshot-baseline comparison. These cannot be inferred from a successful compile or a contact sheet. Advanced animation and navigation polish remains iterative.

The pause menu uses native icon action rows, About displays the installed version and separate licence actions, and the appearance preview stays pinned above the gallery on tall normal-font windows. Short or large-font windows retain the scrollable preview to avoid crowding. Root Back behavior on Android 12+ returns the task to the background, while older versions finish the activity.

## Update08 — Hybrid rendering (1.3-alpha)

High quality can use libGDX AndroidGL20 for static board/table artwork and batched victory confetti, while native views retain pawn drawing, gestures, magnification, accessibility and game controls. Dice projection uses libGDX quaternion mathematics and High quality can use hardware Canvas face meshes on Android 10+. Canvas remains available for unsupported or failed GPU initialization. The board still uses its original SVG assets, and the dice outcome and save format are unchanged. See [integration notes](libgdx-integration.md).
