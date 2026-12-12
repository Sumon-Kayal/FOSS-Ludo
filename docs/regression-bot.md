# GitHub regression bot

The built-in GitHub Actions regression bot runs within `android-build.yml` on pushes to `main`, `Update*` and `update*` branches, pull requests, and manual runs. It uses only the built-in read-only GitHub token; a push to a development branch skips expensive duplicate checks only when a mergeable open PR and a replacement workflow run for the exact head SHA are confirmed. PR merge-ref checks, main pushes and manual runs still execute. Conflicts, unknown eligibility and API lookup failures fall back to running checks. It reports failures as check-run annotations and publishes a run summary and JUnit evidence. The same job assembles and verifies the debug APK, so JVM tests are not repeated in a separate regression workflow. Regression reports are retained for 14 days.

Checks:
- Offline-only manifest permission policy (no networking/Bluetooth permissions).
- Packaged SVG catalog completeness, XML parseability and identical board geometry across palettes.
- Locale string-key parity and source string references.
- All existing JVM regression tests, plus 180 deterministic full games covering all rules, player counts and token counts, with periodic save/restore checks.
- Secure dice range checks (not a probabilistic fairness proof).

Audio is deliberately outside the static checks. The workflow additionally runs Android Lint, Detekt (informational findings), focused Semgrep rules (blocking), and Android 10 emulator instrumentation. Instrumentation exercises Android's actual JSON runtime, atomic storage and activity recreation; it does not replace physical-device verification. It cannot enforce required merge checks until the repository owner configures branch protection or a ruleset. Failed tests block this workflow; the debug APK is uploaded only after instrumentation passes. Regression evidence is retained even after failure; no source is automatically changed.

Run locally: `python3 .github/scripts/regression_bot.py static` and `./gradlew :app:testDebugUnitTest :app:lintDebug`, then `python3 .github/scripts/regression_bot.py report`.

UI regression coverage checks all 13 board geometries and translation parity, appearance preset round trips, legacy theme IDs, rendering-quality selection, rotated touch coordinates and HUD corner order. The current asset inventory is 166 SVGs.
