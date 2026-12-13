# GitHub regression bot

The built-in regression bot runs in `build-test.yml` on every branch push, pull request and manual dispatch. Manual debug APK builds call the same workflow. Each run reports failures and publishes JUnit evidence and analysis reports for 14 days; automatic runs do not publish APKs. The manual APK workflow uploads a raw tar.gz only after all blocking checks pass.

Checks:
- Offline-only manifest permission policy (no networking/Bluetooth permissions).
- Packaged SVG catalog completeness, XML parseability and identical board geometry across palettes.
- Locale string-key parity and source string references.
- All existing JVM regression tests, plus 180 deterministic full games covering all rules, player counts and token counts, with periodic save/restore checks.
- Secure dice range checks (not a probabilistic fairness proof).

Audio is deliberately outside the static checks. The workflow additionally runs Android Lint, Detekt (informational findings), focused Semgrep rules (blocking), and Android 10 emulator instrumentation. Instrumentation exercises Android's actual JSON runtime, atomic storage and activity recreation; it does not replace physical-device verification. It cannot enforce required merge checks until the repository owner configures branch protection or a ruleset. Failed tests block this workflow; a manual APK artifact is uploaded only after instrumentation passes. Regression evidence is retained even after failure; no source is automatically changed.

Run locally: `python3 .github/scripts/regression_bot.py static` and `./gradlew :app:testDebugUnitTest :app:lintDebug`, then `python3 .github/scripts/regression_bot.py report`.

UI regression coverage checks all 13 board geometries and translation parity, appearance preset round trips, legacy theme IDs, rendering-quality selection, rotated touch coordinates and HUD corner order. The current asset inventory is 166 SVGs.

The hybrid rendering pass adds JVM coverage for quaternion projection, texture-corner rotation parity and shared deterministic particle geometry. These tests do not initialize real EGL surfaces or prove GPU output, fallback behavior, visual parity or performance on devices.
