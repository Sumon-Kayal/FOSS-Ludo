# Technical optimization

- MainActivity delegates read-only statistics, history, profiles and achievements to ProgressDialogs. MatchSetupDialog owns setup controls, profile selection, validation and candidate construction. The activity remains responsible for dialog lifecycle, acknowledged atomic writes and gameplay scheduling. TurnClock isolates the monotonic countdown and its pause/restore semantics; the Handler continues to enforce session identity and generation checks.
- DiceProjection uses libGDX quaternion-to-matrix conversion and composes the committed face orientation and fixed camera into a reusable nine-float matrix. DiceMotionView reuses depth/order arrays, pip coordinates, ring offsets, Path and RectF. It no longer constructs per-vertex vectors, pairs, polygon lists, filtered/sorted face lists or per-pip trigonometric samples inside onDraw. The idle view no longer solves an unused throw trajectory. Physics uses a direct minimum-contact loop instead of a temporary rotated-corner list, preserving first-minimum selection.
- BoardView caches derived blockade cells and unchanged state/legal/preview geometry, reuses draw rectangles and precomputes token labels. Touch cancellation semantics remain unchanged.
- Tests compare the new transform and perspective against the previous equations for all six targets over sampled rotations, and verify countdown pause, restoration, expiration and phase reset.
- No save format, statistics semantics, audio, network policy or game rule changes. Lower allocation pressure is expected from code inspection; FPS, memory use, frame timing, battery use and visual equivalence still need physical-device profiling. Some allocations remain in animation interpolation and physics trajectory generation.

The dice realism pass retains buffer reuse and the same fixed camera, but now culls faces against the actual perspective camera plane and calculates the projected lowest corner once per frame. Gesture velocity tracking is released on cancellation, disable and detach. The trajectory starts at the previous displayed face and the final 48 steps are a continuous cosmetic settle. See the advanced gameplay notes for remaining device calibration limitations.

## UI overhaul

The 2D dice path avoids projecting cube geometry per frame; Automatic selects it on low-RAM devices. Board rotation shares pure coordinate transforms for drawing, touch and HUD corner order. The magnifier redraws the board only while a precision touch is active; movement trails and bounded event history are presentation state. Device profiling remains pending.

High rendering mode uses hardware Canvas triangle meshes for dice face lighting on API 29+ when the actual Canvas is hardware accelerated. API 28, software canvases and other quality settings keep the original path fill. This is a staged libGDX core integration, not the libGDX OpenGL backend. See [integration notes](libgdx-integration.md).
