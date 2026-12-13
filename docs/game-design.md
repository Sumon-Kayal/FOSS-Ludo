# FOSS Ludo — Game Design Document

| Field | Value |
| --- | --- |
| Status | Draft design, Update00 |
| App name | FOSS Ludo |
| Application ID | `com.sumon.fossludo` |
| APK filename | `FOSS-Ludo.apk` (proposed release filename) |
| Platform | Native Android |
| License | GNU GPL v3 |
| Minimum OS | Android 9.0 (API 28) |
| Implementation | Kotlin, native Android Views, AndroidSVG and optional libGDX/OpenGL ES 2 layers |

## 1. Vision

Bring the experience of playing traditional Ludo on a physical board to Android. The game must feel tactile, familiar and fair: dice tumble naturally, pieces move visibly across the board, and players make meaningful decisions without hidden adjustments to luck.

The initial release prioritizes offline play, responsiveness, privacy, accessibility and a small maintainable codebase. No ads, purchases, forced sign-in, artificial luck, or telemetry are proposed for the core experience.

### Design pillars

- **Authenticity:** four colored homes, traditional paths and a tangible dice throw.
- **Fairness:** equal face probabilities for humans and computer opponents.
- **Clarity:** always show whose turn it is, the committed dice value and legal moves.
- **Freedom:** offline operation and publicly available source under GPLv3.
- **Performance:** usable on older Android phones without requiring a high-end GPU.

## 2. Game modes

| Mode | Players | Priority |
| --- | --- | --- |
| Local pass-and-play | 2–4 human players, one device | MVP |
| Solo against computer | 1 human, 1–3 computer opponents | After local rules are stable |
| Mixed local | 2–4 total, human and computer | After AI |
| Local network | Not supported (offline-only scope) | Excluded |
| Online multiplayer | Not supported (offline-only scope) | Excluded |

A two-player default match uses opposite colors. Three- and four-player matches use the selected seats in clockwise order. Every active color starts with four tokens. Unused colors remain visible but inactive. No network permissions are needed for the initial offline game.

## 3. Board and coordinate system

Use the existing 15 × 15 SVG board (`app/src/main/assets/svg/board/ludo_board.svg`, 600 × 600 viewBox). Board coordinates are zero-based `(column, row)`, independent of screen orientation and density.

| Color | Home quadrant | Entry square | Home lane (five squares, in travel order) |
| --- | --- | --- | --- |
| Red | Top left | (1,6) | (1,7) → (5,7) |
| Green | Top right | (8,1) | (7,1) → (7,5) |
| Yellow | Bottom right | (13,8) | (13,7) → (9,7) |
| Blue | Bottom left | (6,13) | (7,13) → (7,9) |

Each token has a logical position: yard, shared track (relative progress 0–50), private home lane (51–55), or finished (56). The canonical track comprises 52 squares. A token enters its private lane after traversing 51 shared positions, rather than returning to the square immediately preceding its entry. All positions and lane transitions must be unit-tested for each color.

The canonical clockwise path starts at red entry:

```text
(1,6) (2,6) (3,6) (4,6) (5,6)
(6,5) (6,4) (6,3) (6,2) (6,1) (6,0) (7,0)
(8,0) (8,1) (8,2) (8,3) (8,4) (8,5)
(9,6) (10,6) (11,6) (12,6) (13,6) (14,6)
(14,7) (14,8) (13,8) (12,8) (11,8) (10,8) (9,8)
(8,9) (8,10) (8,11) (8,12) (8,13) (8,14) (7,14)
(6,14) (6,13) (6,12) (6,11) (6,10) (6,9)
(5,8) (4,8) (3,8) (2,8) (1,8) (0,8) (0,7) (0,6)
```

Entry offsets: red 0, green 13, yellow 26, blue 39. For shared-track progress p, global index = (entryOffset + p) mod 52. At progress 51 enter the first home-lane cell; at 56 enter the matching central finish triangle. Private lanes and finished tokens never participate in captures.

Safe cells match the current board artwork: (1,6), (8,1), (13,8), (6,13), (6,2), (12,6), (8,12), (2,8). The rules engine owns this data; the SVG is not the source of truth.

## 4. Classic rules (FOSS classic variant)

Ludo has regional rule differences. These rules describe the original FOSS classic variant, now selectable alongside the Chogan classic variant. Chogan classic is the default in the native prototype; it starts with the chosen seat-0 colour (red by default), grants an extra roll on capture or reaching home, and passes a turn when no move is possible (including an unusable six). Both variants support two-token quick matches and four-token full matches. Dice probabilities remain independent of the rules.

1. Each active player begins with four tokens in the yard. Choose the first player uniformly among active seats using secure randomness; play clockwise.
2. A six allows one token to enter its starting square, or one existing token to advance six steps. Entering uses the whole roll.
3. A roll of 1–5 moves an eligible token exactly that number of steps. A player must select a legal move when one exists.
4. Land on an opponent on a non-safe shared square to capture it and return it to its yard. Passing an opponent does not capture it.
5. Safe squares allow different colors to coexist without capture.
6. Own tokens may share a square. For the initial variant, no blockades are formed; on a non-safe square, landing on stacked opponents captures all opponent tokens there. Render stacked pieces with offsets or a count.
7. A six grants another roll, including when no legal move exists. On a third consecutive six in the same turn, discard only that third roll and end the turn; prior legal moves remain committed.
8. Captures and finishing do not grant additional rolls in the initial variant. A later configurable ruleset may support those bonuses or blockades.
9. Enter the central finish only with the exact required value; overshooting is illegal.
10. If there is no legal move, explain why and advance to the next player, unless a valid six grants another roll.
11. The first player to finish all four tokens wins; the initial mode ends the match immediately. Continued ranking can be added later.

Freeze the chosen ruleset at match start; include its version in saved matches. Rule changes must never affect dice probabilities.

## 5. Turn lifecycle

```mermaid
stateDiagram-v2
    [*] --> AwaitRoll
    AwaitRoll --> Rolling: valid input / commit dice
    Rolling --> ResolveRoll: animation complete or skipped
    ResolveRoll --> NextTurn: third consecutive six
    ResolveRoll --> AwaitMove: legal moves exist
    ResolveRoll --> TurnEnd: no legal moves
    AwaitMove --> ApplyMove: valid token selected
    ApplyMove --> TurnEnd: move committed
    ApplyMove --> MatchEnd: fourth token finished
    TurnEnd --> AwaitRoll: extra roll
    TurnEnd --> NextTurn: no extra roll
    NextTurn --> AwaitRoll
    MatchEnd --> [*]
```

Maintain a single authoritative game state and serialize actions. Duplicate taps, sensor events and AI callbacks must not create extra turns. Illegal selections leave the committed result intact. Rendering and animation never decide legal moves. A unique roll ID binds each outcome to its turn.

Persist the result and phase together before showing the dice animation. On resume after interruption, display the committed face and continue resolving that same roll, rather than generating another one. Moves and captures likewise commit atomically before cosmetic playback. Never restore a stale animation callback into a new match.

## 6. Realistic dice experience

### Fair outcome

Use the native Kotlin `DiceEngine` and `SecureRandom.nextInt(6) + 1`. Each face has probability 1/6. Natural streaks and repeating sequences are valid. No player-specific seeds, pity rolls, balancing, difficulty-based manipulation or post-generation rerolls are permitted.

The current renderer uses a nominal 1,500 ms outcome-constrained 3D animation with adjustable speed and optional 2D presentation. The result is persisted before playback; see [dice engine](realistic-dice-engine.md) and [stability](stability-pass.md).

### Input and animation

| Input | Proposed visual effect |
| --- | --- |
| Tap | Standard throw |
| Press and hold, then release | Build visual throwing force |
| Swipe | Throw direction and visual momentum |
| Shake phone | Optional dice-cup gesture |
| Tilt | Optional simulated tray tilt |

Accept only one throw per eligible roll phase. Shake and tilt are disabled by default until enabled in settings; use a cooldown and sensor availability detection. Touch remains available on all devices. Gestures influence the presentation, never the probability or committed value.

| Throw strength | Target duration |
| --- | --- |
| Gentle | 0.6–0.9 s |
| Standard | 0.9–1.5 s |
| Strong | 1.5–2.2 s |
| Maximum | Up to 3 s |
| Reduced motion | Instant or brief fade |

The 3D renderer models spin, gravity, bounce, friction and a bounded dice tray. The simulation is outcome-aware: it must settle on the previously committed face without visibly snapping or secretly rerolling. Opposite faces total seven (1/6, 2/5, 3/4). The existing SVG cube net and face textures support renderer development, but are not a 3D mesh.

The current hybrid renderer retains native Canvas dice geometry and uses libGDX rotation mathematics. High quality adds hardware Canvas dice lighting where supported and optional OpenGL ES 2 rendering for board/table artwork and victory particles. The original Canvas path remains available; performance gains must be measured. Offer animation skip/reduced-motion settings. Audio and haptics accompany visual impacts but must not block gameplay.

## 7. Token movement

- Highlight only legally movable pieces after the roll.
- Show the intended route with an optional preview; a tap on a legal token commits the move.
- Animate each step, with a proposed 90–140 ms per cell, capped to keep turns responsive.
- On capture, animate captured tokens returning to their yards after the logical capture commits.
- Show finished tokens with a clear marker and update each player's finished count.
- Provide an instant-move/reduced-motion option. Automatic movement of a sole legal token is optional and off by default.

## 8. Screen and navigation design

```text
Splash → Home
          ├─ Local setup → Match → Results → Rematch / Home
          ├─ Solo setup  → Match (AI opponents)
          ├─ Continue saved game → Match
          ├─ How to play
          ├─ Settings
          └─ About / licenses
```

### Home

Display FOSS Ludo branding, Play Local, Continue (only if a valid saved match exists), Settings, How to Play, and About. Do not expose unimplemented modes as working features.

### Setup

Select player count, colors, local names and proposed human/AI assignment where supported. Preview the chosen board palette. Validate that every active seat has a unique color. Show a concise rule summary before starting.

### Match — portrait wireframe

```text
┌─────────────────────────────────┐
│ Back        FOSS Ludo     Pause │
│ [RED / 0 of 4]   [GREEN / 0 of 4]│
│                                 │
│    ┌───────────────────────┐    │
│    │  RED       │ GREEN    │    │
│    │       LUDO BOARD      │    │
│    │  BLUE      │ YELLOW   │    │
│    └───────────────────────┘    │
│ [BLUE / 0 of 4] [YELLOW / 0 of 4]│
│                                 │
│       Red's turn     [Dice]     │
│          [ Roll dice ]          │
└─────────────────────────────────┘
```

Scale the square board to available width and height without cropping. For landscape, place the board alongside player panels and controls. Respect system bars and insets. The roll button remains disabled while rolling, selecting a token or applying a move. Pause/back must preserve the match and confirm abandonment when appropriate.

### Results

Show winner, finished token counts, optional match statistics, rematch and return to home. Use the trophy and medal assets. Statistics describe past play only; they never change the RNG.

### Settings and About

Provide sound, music (if implemented), vibration, optional motion gestures, animation speed, reduced motion, theme, language and accessibility preferences. Show app version, GPLv3 license, source repository and third-party notices. Store preferences locally.

## 9. Visual identity and assets

Use the existing 166 runtime SVG files. See [asset catalog](assets.md) and [manifest](../app/src/main/assets/svg/manifest.json).

| Role | Color |
| --- | --- |
| Red | #DC393E |
| Green | #24985B |
| Yellow | #E8B523 |
| Blue | #2876CB |
| Main ink | #172338 |
| Light surface | #FAF8EF |
| Primary action | #2859A7 |

Use a classic board layout, subtle shadows and readable native typography. Keep text localized in Android string resources; do not rely on baked SVG text for functional buttons. Add non-color player symbols or labels as part of the accessibility implementation. The existing SVG files are editable artwork; AndroidSVG renders them, and adaptive launcher resources are implemented.

The current appearance studio provides 13 board palettes, eight pawn styles, eight dice materials, independent table backgrounds, and system/light/dark UI options. Selected and finished tokens, safe-square stars, turn rings and legal-move overlays remain visible. Board coordinates must remain identical across themes. Check contrast, particularly yellow and green states.

## 10. Sound and haptics

Create or record original, license-compatible audio: dice shake, initial impact, bounce, settle, token step, capture, finish and victory. Add attribution and license notices for any external media. The app already bundles Kenney CC0 OGG clips, with playback through GameAudio.kt. See [third-party asset notices](../THIRD_PARTY_ASSETS.md). Original maintainer recordings are deferred.

Use Android SoundPool for short effects and platform haptic feedback for key events. Respect system settings and separate sound/haptic toggles. No audio or sensor feature should be required to play.

## 11. Computer opponents

AI uses exactly the same legal-move interface and dice engine as humans. No access to future outcomes or control over dice. Proposed difficulty levels differ only in move selection:

- Easy: choose a random legal move.
- Normal: score finishing, capture, safety, advancement and exposure.
- Hard: evaluate likely opponent responses using simulated dice probabilities, never the actual future random stream.

Keep the AI computation bounded and cancel it when leaving a game. Test it against deterministic injected dice sequences in tests only; production must use secure randomness.

## 12. Technical architecture and storage

```text
Native Android UI / board renderer
        ↓ user intents / ↑ state
Game controller (serialized state machine)
        ├─ Rules and legal-move engine (pure Kotlin)
        ├─ DiceEngine (secure RNG)
        ├─ Computer opponent (pure Kotlin)
        ├─ Save repository (local persistence)
        └─ Presentation events → animation / sound / haptics
```

Keep game rules independent of Android views. Suggested models: MatchState, PlayerState, TokenState, Ruleset, TurnPhase, DiceResult and Move. Use immutable snapshots and explicit actions; keep random sampling isolated behind a small interface for tests. Persist versioned snapshots using atomic file replacement or a transactional local database. Store the ruleset version, seats, tokens, active player, phase, committed roll ID/value and consecutive-six count. Validate saves before loading; handle corrupt saves without silently resetting an in-progress match.

Use no internet access for offline modes. If remote modes are added, a host/server must validate commands and own the authoritative outcome; a modified client must not be able to choose the rolled value.

## 13. Accessibility, performance and privacy

- Touch controls target at least 48 dp where practical; provide an accessible token selection list when board cells are smaller.
- TalkBack announces player, dice value, legal moves, captures and winner; allow operation without motion, sound or color discrimination.
- Respect text scaling, screen density, rotation and reduced-motion preferences.
- Aim for stable 60 FPS on capable devices with graceful 30 FPS fallback; measure before adding high refresh rates or expensive effects.
- Stop sensor listeners and animations when the game is inactive. Minimize allocations during frame rendering.
- No accounts or analytics in the proposed initial offline release. Store player names and preferences locally; provide a clear reset/delete option.
- Test on Android 9.0+ (API 28), the current minimum supported OS. Test low-end ARM devices as well as modern devices.

## 14. Development milestones

| Milestone | Deliverable | Exit criteria |
| --- | --- | --- |
| Update00 | Design, assets, initial RNG | Documented inventory and consistent board/rules specification |
| Update01 (proposed) | Buildable Android skeleton | Installable debug APK, home screen, GPL notices |
| Update02 | Pure Kotlin rules and local game | Full 2–4 player game, correct captures, turns and victory |
| Update03 | Playable board and save/resume | Responsive token selection, reliable lifecycle restoration |
| Update04 | Realistic dice and token presentation | Outcome-consistent animation, gestures, accessibility controls |
| Update05 | AI, settings and audio | Fair computer moves, original sound, tested preferences |
| First stable release | Polished offline game | Passing tests, APK/reproducible build instructions and source availability |

The table above records the original proposed milestones; it is not a release history. Subsequent UI and rendering work is documented in the [changelog](../CHANGELOG.md). Network multiplayer is outside the current offline project scope.

## 15. Verification and release acceptance

- Test the 52-cell path, four entry offsets, safe squares, private lanes and exact finish for all colors.
- Test six entry, ordinary movement, blocked-by-overshoot cases, captures, stacked tokens, no legal moves, third consecutive six and victory.
- Verify RNG range and distribution over a large sample, while accepting ordinary random variation. Statistical checks are diagnostics, not proof of perfect randomness.
- Test concurrent taps, shake/touch collision, cancellation, rotation, pause, process death and recovery with a committed roll.
- Verify all SVGs parse and render; check launcher and board on different screen densities. Check board artwork matches the logical coordinate map.
- Test accessibility with TalkBack, large text, reduced motion and color-independent controls.
- Build and test the debug variant in CI; verify the test APK signature, application identity, GPL notices, dependency licenses and corresponding source instructions. Production signing and F-Droid packaging are deferred.
- No unresolved turn-state corruption, crashes in normal play or known dice manipulation in the stable release.

## 16. Current status and non-goals

The current 1.3-alpha development version includes the optional hybrid libGDX rendering layer described in [integration notes](libgdx-integration.md). It remains debug-distribution only; CI and physical-device verification are required.

Update00 includes the secure Kotlin dice engine, three rules variants, AI, local saves, themed SVG boards, home/setup/gameplay/pause/settings/results screens, sound/haptics, animated token movement and captures, mixed human/AI seats, names, persistent completed-match statistics, English/Bengali/Hindi UI resources and a constrained software 3D dice presentation. Android debug CI has passed for the themed-board and 3D-dice revisions. Further device performance, accessibility, motion calibration, translations and debug-signed test-release verification are required.

Do not add gambling, paid random outcomes, competitive ranking infrastructure or proprietary services to the initial offline scope. Keep each implementation change focused on the agreed game design.

## Related documents

- [Realistic dice engine notes](realistic-dice-engine.md)
- [SVG asset catalog](assets.md)
- [Project README](../README.md)
- [GNU GPL v3 license](../LICENSE)
