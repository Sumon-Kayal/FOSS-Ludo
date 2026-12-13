# SVG asset catalog

166 runtime SVGs (including nine original palette variants) under `app/src/main/assets/svg/`, plus nine source-only Kenney SVGs outside the APK. The [machine-readable manifest](../app/src/main/assets/svg/manifest.json) lists every runtime SVG.

## Runtime integration

- The game renders thirteen boards with identical geometry, theme backgrounds, flat and finished tokens, default colour avatars and 12 selectable original player avatars, legal-move and capture previews, turn rings, blockade indicators, dice tray and shadow.
- The home screen uses the app icon, local/AI match illustrations and saved-match artwork. The setup dialog displays the selected quick/full match illustration. The appearance studio previews boards, native-drawn pawn styles and dice materials; independent backgrounds reuse existing textures.
- Existing monochrome SVG icons are cached and tinted for native buttons and achievement rows, retaining native labels and touch targets.
- The rules guide includes the gesture illustration and seven rule illustrations; a separate interactive practice view uses real board artwork and rules. The result dialog uses the trophy, winner medal and confetti; the brief confetti entrance respects reduced motion and system animation settings.
- Adaptive foreground/background and monochrome source artwork have native launcher resource equivalents (API 26+ and API 33+ respectively). Android 12+ uses the system splash screen with the launcher artwork. The legacy icon resource is retained as fallback artwork; Android 9+ devices support adaptive icons. A skippable animated entrance using the original icon and localized app name runs on cold home-screen starts on supported Android versions, unless reduced motion or system animations are disabled.
- All movement and hit coordinates remain controlled by the Kotlin rules and geometry, not by artwork.

## Reserved artwork

The timer icon and ranking medals are in use; the separate timer ring is reserved. The existing labelled roll-button artwork, wordmark and full splash illustration contain baked text; native localized labels and the system splash are used instead. Alternative token styles, player-panel backgrounds, direction markers, generic UI panels, controls and dice face textures/cube net remain source alternatives or design references: do not replace accessible native widgets or the live 3D renderer merely to consume unused files. The wooden sound pack reuses existing licensed clips; no new third-party audio was imported.

Visual appearance on physical devices still requires verification. See [third-party provenance](../THIRD_PARTY_ASSETS.md).

## GPU artwork reuse

The optional High-quality board layer rasterizes the existing selected SVG board/table artwork into bounded textures; no new artwork files are introduced. The native overlay retains pawns, hints and other dynamic drawings. The original SVG sources and asset inventory remain authoritative. See [hybrid renderer](libgdx-integration.md).
