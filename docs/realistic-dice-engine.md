# Realistic dice engine

## Implemented
- Independent six-sided rolls with SecureRandom bounded integer sampling.
- Natural repeats are permitted; patterns are never artificially suppressed.
- Atomic guard against concurrent rolls on one engine instance.
- Final result delivered before visual animation; cancellation releases the guard. The game state must preserve a committed roll if animation is cancelled.
- Cosmetic roll animation: 800 ms rapid faces, 200 ms slow faces, 200 ms settle (nominal).

## Planned, not implemented
- Tap, hold, swipe and optional shake/tilt inputs.
- 3D rigid-body style animation with gravity, spin, bounce and friction; visual outcome must agree with the committed RNG result.
- Adaptive frame rate and optional OpenGL ES renderer. Android 9.0+ (API 28) is the current minimum.
- Variable animation duration based on throw force, not outcome probabilities.
- SoundPool plays bundled CC0 Kenney effects with optional haptics, volume and classic/wooden/silent selection.
- Ludo rules, local multiplayer, computer opponent and accessible controls.
- Server-authoritative rolls if competitive online play is added.

## Asset notes
The board is a 15-by-15 layout with four colored homes, paths and marked safe squares. It is a visual asset, not a rules engine. The six dice faces are 2D SVGs suitable as artwork or textures, not a 3D mesh. The SVG pack uses a provisional classic red, green, yellow and blue palette.

## Current presentation options

Eight independent dice materials and a lightweight 2D renderer share the same committed face. Automatic rendering selects 2D on low-RAM devices; Economy always uses 2D, while Balanced and High retain 3D. High adds face lighting. None of these options changes the random outcome. See [UI overhaul](ui-overhaul.md).
