# Offline feature expansion

This revision expands four previously partial areas, without editing sound files or introducing networking:
- Visual 3D dice: fixed-step translational gravity, floor/wall restitution and friction, directional swipe, hold strength, optional sampled tilt and animation speed. The result remains securely generated and committed before presentation. Rotation is outcome-constrained, not a full six-degree-of-freedom rigid-body collision solver.
- Match setup: first player colour (opposite seat for two players, otherwise clockwise), four configurable house-rule switches, optional sole legal token auto-move, per-computer difficulty, destination/capture indicators, bounded next-opponent expected capture loss for hard AI. Presets retain their previous behaviour. New snapshot v3 reads versions 1 and 2.
- Progress: per-face totals for completed matches, persistent milestones even when abandoning a match, latest 50 completed matches with winner, date and elapsed wall-clock time including pauses, captures, human/AI streaks. Old saves cannot reconstruct unrecorded historic rolls, dates or captures. All additions persist in the existing atomic record.
- Accessibility: optional colour-independent token markers, descriptive move buttons, announced committed dice value, animation speed/reduced motion, compact layout and optional destination indicators. All new labels are provided in English, Bengali and Hindi.

Subsequent development implemented rankings, teams, timers, multiple save slots, profile records, history/reset/export, and the [UI overhaul](ui-overhaul.md). Remaining work includes physical-device/TalkBack calibration, performance profiling and further localization. The dice simulation remains outcome-constrained, and no network features are planned. CI must pass before declaring a revision buildable.

The 1.3-alpha development version adds optional High-quality GPU rendering of static board artwork and victory particles; see [integration notes](libgdx-integration.md). No online gameplay, remote service or new asset download is required at runtime.
