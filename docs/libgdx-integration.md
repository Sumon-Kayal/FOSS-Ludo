# Hybrid libGDX integration

FOSS Ludo remains GPLv3, with the Apache-2.0 libGDX core and Android backend 1.14.2. The native Android activity and Chogan-derived gameplay are unchanged.

## Rendering

- libGDX Quaternion supplies dice rotation matrices; the native dice view retains its outcome-constrained trajectory, gestures and camera. High quality mode uses hardware Canvas triangle meshes for dice lighting on Android 10+.
- High quality mode uses the official libGDX AndroidGL20 binding with an application-owned OpenGL ES 2 EGL context in a TextureView. This is not the libGDX AndroidApplication runtime; no global Gdx state, native loader or second activity is required.
- Board rendering uploads the selected original board and table SVGs as bounded textures once per surface, then draws them using a GPU shader with the same rotation and square placement as the native board. Dynamic pawns, material details, legal hints, magnifier, capture previews, trail, accessibility and touch stay native. Board thumbnails remain Canvas.
- Victory particles use one batched GL triangle draw with transparent output. The same deterministic particle field and Android animator drive both paths; native trophy and result UI stay unchanged.
- Each surface owns a render thread, coalesces frame requests, and releases its EGL context when detached. Canvas stays available before the first successful frame and after a rendering error. Non-High quality modes and High quality with 2D dice selected use Canvas. OpenGL ES 2 is an optional manifest feature.
- The unused AndroidApplication/keyboard/insets dependency on AndroidX Core 1.17 is excluded to preserve compile SDK 35 and AGP 8.8.2; only AndroidGL20 is used. No new application native binaries, assets, permissions or game-state changes are intended; check the merged manifest and APK contents in CI.

## Validation

Existing CI must pass. Test all 13 themes, 4 rotations, different aspect ratios, pawn styles, touch, magnifier, legal hints, moves, scroll, pause/resume, repeated results dialogs, reduced motion, Activity recreation and Android 9 fallback. GPU startup/failure and visual parity need physical device validation. Static SVG texture upload is a tradeoff: GPU use does not guarantee faster rendering or lower battery use. Full GPU pawn/overlay and dice rendering are not implemented. Audit the resolved licenses and APK size before release.

## Version and verification status

Introduced in development version 1.3-alpha (Android version code 2). Prior integration builds encountered an AndroidX Core 1.17 AAR metadata mismatch; the branch excludes that unused transitive dependency. Check the current commit's CI before treating it as buildable. The two rendering layers share a reference-counted EGL display, and pure JVM tests check texture rotation against board geometry and deterministic particle coordinates. Existing Android instrumentation does not establish end-to-end GPU parity.
