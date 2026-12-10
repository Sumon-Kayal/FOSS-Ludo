# SVG asset catalog

130 original SVG files in `app/src/main/assets/svg/`.

| Group | Newly added |
| --- | ---: |
| dice | 15 |
| tokens | 12 |
| board | 15 |
| players | 8 |
| ui | 52 |
| backgrounds | 4 |
| results | 6 |
| branding | 3 |

See [machine-readable manifest](../app/src/main/assets/svg/manifest.json) for paths and dimensions. The original 15 SVGs remain unchanged.

## Android integration

- Keep SVG source files editable; render with an SVG-capable renderer or convert to supported Android vector drawables or raster textures.
- Use the dice texture files as square face images. The cube net uses opposite faces totaling seven (1/6, 2/5, 3/4); a future 3D renderer must map the faces consistently.
- Use separate transparent move indicators and turn rings; the game engine decides when and where to show them.
- Draw localized text, accessibility labels, player names and timer values in native UI rather than baking them into generic panels.
- Adaptive and monochrome graphics are source designs, not installed launcher resources. Convert them and configure adaptive-icon XML when building the app.
- This pack is visual artwork only: no physics mesh, audio recordings, haptics implementation or interactive screens are included. Theme backgrounds do not change the board's coordinate system.

