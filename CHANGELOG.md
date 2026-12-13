# Changelog

## [1.3-alpha] — Development

Android version code: 2. This records the development version, not a published GitHub release.

### Added

- libGDX 1.14.2 core and AndroidGL20 binding with optional OpenGL ES 2 board/table rendering and batched victory particles in High quality.
- Shared EGL display lifetime, independent surfaces, frame coalescing and Canvas fallback.
- Quaternion-based dice projection and hardware Canvas triangle-mesh lighting where supported.
- Regression coverage for projection, board texture rotation and deterministic particle geometry.
- libGDX attribution and synchronized architecture, assets, testing and debug distribution documentation.

### Compatibility

- Android 9+ (API 28), compile/target SDK 35, JDK 17 and existing build infrastructure retained.
- Native Android UI, game rules, RNG, AI, saves and offline-only policy remain unchanged by the renderer.
- Unused AndroidX Core dependency excluded to avoid the SDK 36 metadata requirement.

### Verification

CI, device GPU/fallback validation, performance and dependency-license auditing remain required. No production signing, F-Droid package or release tag is included.

## Earlier development

The previous internal version was `0.1.0-dev`. See [game design](docs/game-design.md), [UI overhaul](docs/ui-overhaul.md) and [project history](https://github.com/Sumon-Kayal/FOSS-Ludo/commits/main/) for earlier work.
