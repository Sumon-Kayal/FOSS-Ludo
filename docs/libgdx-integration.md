# Staged libGDX integration

The GPLv3 application uses Apache-2.0-licensed libGDX core 1.14.2 for quaternion rotation matrices in the native dice renderer. The original outcome-constrained trajectory, face mapping, camera, touch handling, accessibility, board SVGs, game rules, AI, local saves, and menus remain in place. The library does not require its native loader for the Java-only math operation used here.

High quality mode on Android 10+ (API 29+) uses hardware-accelerated Android Canvas triangle meshes with per-vertex face lighting. Android 9, software canvases and other quality settings retain the original face drawing path; economy and 2D dice remain unchanged. The view stays in the Android hierarchy so moving it between player rows does not create a second GL surface or change gesture and accessibility ownership.

This is an incremental integration, not a migration to the libGDX Android/OpenGL backend. Board drawing and particle effects continue through native Canvas. No native ABI packages, internet permissions, assets, game-state changes or replacement physics were introduced. The new library does increase the APK's Java dependency footprint; measure the actual size before production distribution.

## Verification

- Existing projection equivalence and committed-face tests must pass with libGDX; a component-order regression test covers a general unit quaternion.
- Existing build, lint, JVM and Android instrumentation workflows run unchanged.
- On Android 9 test high-quality fallback; on Android 10+ compare high-quality hardware rendering and the original balanced rendering, including all dice materials, flat mode, taps, throws, rotation, row changes, pause/resume and reduced motion.
- Profile frame timing, memory, battery, GPU appearance and APK size on physical hardware before claiming a speedup.
- Audit resolved dependencies and upstream notices before production distribution.

A future OpenGL backend would require a separately reviewed rendering surface/lifecycle and input strategy; do not replace the native board or dice view until parity and device tests are complete.
