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
- Adaptive frame rate and optional OpenGL ES renderer. Proposed Android 7.0+.
- Variable animation duration based on throw force, not outcome probabilities.
- SoundPool dice audio and optional haptics; no audio files yet.
- Ludo rules, local multiplayer, computer opponent and accessible controls.
- Server-authoritative rolls if competitive online play is added.

## Asset notes
The board is a 15-by-15 layout with four colored homes, paths and marked safe squares. It is a visual asset, not a rules engine. The six dice faces are 2D SVGs suitable as artwork or textures, not a 3D mesh. The SVG pack uses a provisional classic red, green, yellow and blue palette.
