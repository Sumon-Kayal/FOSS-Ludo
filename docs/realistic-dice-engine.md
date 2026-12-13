# Realistic dice engine

## Implemented

- Independent six-sided SecureRandom rolls; natural repeats are allowed.
- The game commits the outcome before visual playback; cancellation does not produce a new roll.
- Nominal 1,500 ms outcome-constrained 3D animation, adjustable through the existing animation-speed setting.
- Fixed-step cosmetic simulation with gravity, angular impulses, bounce, friction, tray contacts and continuous settling onto the committed face.
- Tap, hold, velocity-sensitive flick, optional directional shake and tilt. Input changes presentation, not probabilities.
- Eight dice materials, optional 2D mode, floor shadow, perspective face culling and native gesture/accessibility handling.
- libGDX 1.14.2 quaternion-to-matrix conversion; hardware Canvas triangle-mesh face lighting in High quality on hardware-accelerated Android 10+ canvases. Android 9 and software Canvas retain path rendering.
- SoundPool plays selected bundled CC0 Kenney clips; separate volume, sound-pack and haptic settings.

## Quality and scope

Economy uses 2D dice; Automatic selects 2D on low-RAM devices, while Balanced and High retain 3D unless the user selects 2D. Board/table and victory particles may use optional OpenGL ES in High mode; the dice itself is not a libGDX OpenGL 3D model. See [hybrid renderer](libgdx-integration.md).

The original six dice-face SVGs are 2D artwork, not a 3D mesh. Adaptive frame-rate tuning, variable duration driven by throw force, and a full GPU dice renderer are not implemented. Network multiplayer is not planned. Physical-device motion calibration, visual parity, performance and accessibility remain to be verified.
