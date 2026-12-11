# Offline feature expansion

This revision expands four previously partial areas, without editing sound files or introducing networking:
- Visual 3D dice: fixed-step translational gravity, floor/wall restitution and friction, directional swipe, hold strength, optional sampled tilt and animation speed. The result remains securely generated and committed before presentation. Rotation is outcome-constrained, not a full six-degree-of-freedom rigid-body collision solver.
- Match setup: first player colour (opposite seat for two players, otherwise clockwise), four configurable house-rule switches, optional sole legal token auto-move, per-computer difficulty, destination/capture indicators, bounded next-opponent expected capture loss for hard AI. Presets retain their previous behaviour. New snapshot v3 reads versions 1 and 2.
- Progress: per-face totals for completed matches, persistent milestones even when abandoning a match, latest 50 completed matches with winner, date and elapsed wall-clock time including pauses, captures, human/AI streaks. Old saves cannot reconstruct unrecorded historic rolls, dates or captures. All additions persist in the existing atomic record.
- Accessibility: optional colour-independent token markers, descriptive move buttons, announced committed dice value, animation speed/reduced motion, compact layout and optional destination indicators. All new labels are provided in English, Bengali and Hindi.

Pending: physical-device/TalkBack calibration, independent rigid-body angular collision response, continued ranking/team rules, timers, multiple save slots, per-person identity-based records, full history/reset/export tools and further localization. No network features are planned. CI must pass before declaring the new revision buildable.
