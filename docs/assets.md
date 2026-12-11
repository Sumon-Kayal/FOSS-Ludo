# SVG asset catalog

145 original runtime SVGs under `app/src/main/assets/svg/`, plus nine source-only Kenney SVGs outside the APK. The [machine-readable manifest](../app/src/main/assets/svg/manifest.json) lists every runtime SVG.

## Runtime integration

- The game renders the four boards, theme backgrounds, flat and finished tokens, player avatars, legal-move and capture previews, turn rings, blockade indicators, dice tray and shadow.
- The home screen uses the app icon, local/AI match illustrations and saved-match artwork. The setup dialog displays the selected quick/full match illustration. Settings show the selected board artwork before saving.
- Existing monochrome SVG icons are cached and tinted for native buttons and achievement rows, retaining native labels and touch targets.
- The rules guide includes the gesture illustration and seven rule illustrations; a separate interactive practice view uses real board artwork and rules. The result dialog uses the trophy, winner medal and confetti; the brief confetti entrance respects reduced motion and system animation settings.
- Adaptive foreground/background and monochrome source artwork have native launcher resource equivalents (API 26+ and API 33+ respectively). Android 12+ uses the system splash screen with the launcher artwork. The legacy icon remains available on API 24–25.
- All movement and hit coordinates remain controlled by the Kotlin rules and geometry, not by artwork.

## Reserved artwork

Timer graphics and second/third medals are reserved for the actual timer/ranking features. The existing labelled roll-button artwork, wordmark and full splash illustration contain baked text; native localized labels and the system splash are used instead. Alternative token styles, player-panel backgrounds, direction markers, generic UI panels, controls and dice face textures/cube net remain source alternatives or design references: do not replace accessible native widgets or the live 3D renderer merely to consume unused files. No sound assets changed.

Visual appearance on physical devices still requires verification. See [third-party provenance](../THIRD_PARTY_ASSETS.md).
