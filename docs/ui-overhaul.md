# Native UI overhaul

GPLv3 Kotlin / Android Views, no new runtime libraries. Home, local/AI setup, pause, settings, results, current-match statistics and milestones, illustrated rules, theme palette, responsive landscape board/controls, insets, cached SVG controls, SoundPool feedback and step/capture animations. The secure dice result and final move are committed before presentation. Backgrounding or opening a modal cancels presentation and retains committed state. Rules and save format are unchanged.

Limits: themes currently change UI surfaces and dice artwork, not board texture; statistics/milestones are current-match only; 3D physics, player renaming, full translation and device accessibility testing remain pending. Portrait prioritizes a fixed board but very small windows/large text need device verification. Imported Kenney SVG sheets remain source-only. Audio is best effort. CI compilation and physical device testing are required before claiming release readiness.
