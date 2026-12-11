# GitHub regression bot

The built-in GitHub Actions bot checks pushes to main and Update00, pull requests, and manual runs. It needs no secret, external app or repository write access. It reports failures as check-run annotations and publishes a run summary and JUnit evidence. The existing Android build workflow remains separate.

Checks:
- Offline-only manifest permission policy (no networking/Bluetooth permissions).
- Packaged SVG catalog completeness, XML parseability and identical board geometry across palettes.
- Locale string-key parity and source string references.
- All existing JVM regression tests, plus 180 deterministic full games covering all rules, player counts and token counts, with periodic save/restore checks.
- Secure dice range checks (not a probabilistic fairness proof).

Audio is deliberately outside the static checks. The bot does not execute an Android emulator, render SVGs or prove real-device behavior. It cannot enforce required merge checks until the repository owner configures branch protection or a ruleset. Failed tests block this workflow; no source is automatically changed.

Run locally: `python3 .github/scripts/regression_bot.py static` and `./gradlew :app:testDebugUnitTest`, then `python3 .github/scripts/regression_bot.py report`.
