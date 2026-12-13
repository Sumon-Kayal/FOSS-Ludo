# Third-party asset provenance

Project code and original artwork remain GPLv3. Imported Kenney artwork and sounds retain CC0 1.0. The original SVG source sheets are kept outside the APK until individual sprites are exported and visually validated. Existing gameplay artwork remains unchanged.

## Kenney Board Game Pack

- Author: Kenney (https://kenney.nl/)
- Original: https://kenney.nl/assets/boardgame-pack
- Mirror: https://github.com/OmniTender-Systems/game-visual-assets/tree/main/vendor/kenney/boardgame-pack
- License: CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/)
- Original license: third-party/assets/kenney/boardgame-pack/license.txt
- Imported files are byte-identical to the mirror (Git blob SHA verified).

- `third-party/assets/kenney/boardgame-pack/Vector/diceWhite.svg` — `15ef01f611fb34b63f60e4d18d057fbea6c2d991`
- `third-party/assets/kenney/boardgame-pack/Vector/piecesRed.svg` — `55976a96a43df4e35fac950f746ba41c2893557e`
- `third-party/assets/kenney/boardgame-pack/Vector/piecesGreen.svg` — `696350464377c668dfbe4d0f30497f334a5fd7e1`
- `third-party/assets/kenney/boardgame-pack/Vector/piecesBlue.svg` — `046833fb092c5bc6507cb28bcd299021e7be0138`
- `third-party/assets/kenney/boardgame-pack/Vector/piecesYellow.svg` — `aca8c4eb67ac79d53cca291a21aaf6da42b5ea1c`
- `app/src/main/assets/audio/kenney/boardgame-pack/dieShuffle1.ogg` — `fea3c79af815a5255f4a5834abc4c76db15bab86`
- `app/src/main/assets/audio/kenney/boardgame-pack/dieThrow1.ogg` — `70d632cf946edf7bd4e2a0beb46a6a904e29cfe7`
- `third-party/assets/kenney/boardgame-pack/license.txt` — `e496beaaba8daaea0171582e3a90792663bfe741`

The OGG files are packaged assets. The current GameAudio implementation loads selected clips through Android SoundPool and uses best-effort playback; actual device playback remains to be tested.

## Kenney UI Pack and additional board-game sounds

- Author: Kenney
- Original UI pack: https://kenney.nl/assets/ui-pack
- Mirror: https://github.com/OmniTender-Systems/game-visual-assets/tree/main/vendor/kenney/ui-pack
- License: CC0 1.0; original UI notice in third-party/assets/kenney/ui-pack/License.txt

- `third-party/assets/kenney/ui-pack/Vector/Blue/button_rectangle_depth_flat.svg` — `0a3a7c95de98f16743229f91345104f88fdad84f`
- `third-party/assets/kenney/ui-pack/Vector/Blue/check_square_color_checkmark.svg` — `fc64cee49333cba516805a3977223d5840e98e76`
- `third-party/assets/kenney/ui-pack/Vector/Blue/slide_horizontal_color.svg` — `2559469dd20b853862a272c5e42a55622b779014`
- `third-party/assets/kenney/ui-pack/Vector/Blue/star.svg` — `3cc98d8277dbda4920b9f40fd7a95abe3f3a36ad`
- `third-party/assets/kenney/ui-pack/License.txt` — `a8334da095dea694756ae286fdb3d70a50dbdc83`
- `app/src/main/assets/audio/kenney/boardgame-pack/chipsCollide1.ogg` — `9eea3d6f07e0ef1c75bbc227c0b86eba6f438053`
- `app/src/main/assets/audio/kenney/boardgame-pack/dieThrow2.ogg` — `4e876b222986a2c0557d26460db49589e6c35b10`

## Kenney Impact Sounds and Interface Sounds

Author: Kenney. License: CC0 1.0 (https://creativecommons.org/publicdomain/zero/1.0/).
Original sources: https://kenney.nl/assets/impact-sounds and https://kenney.nl/assets/interface-sounds.
Mirror: https://github.com/Mcamento8/open-game-sfx-index/tree/main/audio

- `app/src/main/assets/audio/kenney/impact-sounds/impactGeneric_light_000.ogg` — `d0a32de2dfbe38e19e0297a047c7dfc77a7ab487`
- `app/src/main/assets/audio/kenney/impact-sounds/impactPlank_medium_000.ogg` — `70d13ee308b5df8d330bf427bd23e9e1da778683`
- `app/src/main/assets/audio/kenney/interface-sounds/click_001.ogg` — `7ca77c7186126ce177640aad0c7ccc4c59bf4446`
- `app/src/main/assets/audio/kenney/interface-sounds/confirmation_001.ogg` — `78f119c626bd8e9c18a19c0c9175d3e37d3a7a22`
- `app/src/main/assets/audio/kenney/interface-sounds/error_001.ogg` — `c146db9a36b6809c5d05e02df34039d52627a72f`
- `app/src/main/assets/audio/kenney/interface-sounds/switch_001.ogg` — `8a0985174584fee1e0292985b3ac009ddc51ae18`

Audio playback is implemented for selected clips; audio suitability and device testing remain provisional. No other third-party assets are claimed as imported.

## Pending external sources

- Ludo by khurs10101: https://opengameart.org/content/ludo (CC BY 4.0). The download was inaccessible; do not add without attribution and file inspection.
- Kenney Board Game Info: https://opengameart.org/content/board-game-info (CC0). Download not retrieved.
- Keep the original FOSS Ludo board and its logical coordinates unchanged until alternative board artwork is validated.

## UI overhaul artwork

The nine additional board SVGs are original recolorings of the existing project artwork; their geometry is unchanged. Additional pawn shapes and dice materials are rendered in native Kotlin. The wooden audio option reuses already-attributed Kenney clips, with no new third-party imports.

## Rendering dependencies

libGDX core and Android backend 1.14.2 are Apache-2.0 software dependencies rather than imported artwork. No new artwork is required for the hybrid renderer. See [libGDX notices](app/src/main/assets/licenses/LibGDX.txt), [Apache-2.0](app/src/main/assets/licenses/Apache-2.0.txt) and [integration scope](docs/libgdx-integration.md). A complete resolved-dependency audit is still pending.
