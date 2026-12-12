# Debug-signed test release policy

The current distribution phase uses the Android debug variant only. APKs require Android 9.0 (API 28) or newer. Production-signed release builds, release keystore secrets and F-Droid metadata/packaging are deferred. No existing production signing or F-Droid workflow was present to remove.

## Automated builds

The combined Android debug build and regression workflow runs on pushes to `main`, `Update*` and `update*` branches, pull requests and manual dispatch. Duplicate development-branch pushes skip expensive checks only when a mergeable PR and a replacement workflow run for the exact commit are confirmed; otherwise push checks run. Debug APK artifacts are uploaded after successful emulator instrumentation. Ordinary builds upload short-lived CI artifacts and do not publish releases. Automatic builds use `FOSS-Ludo-debug-universal`; manual debug builds use `FOSS-Ludo-debug-<abi>` and run independently of other manual requests. Use GitHub's native branch selector and the architecture input (`universal`, `arm64-v8a`, `armeabi-v7a`, `x86` or `x86_64`). The ABI filter applies only to native libraries when present; Kotlin-only APKs remain ABI-neutral.

## Manual GitHub test prerelease

Use the manual `test-release.yml` workflow:

1. Open Actions > Debug-signed test release > Run workflow.
2. Select the source branch using GitHub's branch selector and choose the target ABI (universal by default).
3. Enter a unique tag starting with `test-` (for example `test-0.1.0-01`). The suffix must be 1–64 ASCII characters, begin with a letter or digit, and contain only letters, digits, dots, underscores or hyphens. The complete tag must also pass Git ref-name validation (no consecutive dots, trailing dot or `.lock` suffix).
4. Run the workflow. Static checks, JVM tests and Android Lint must pass before publication. The workflow verifies the APK signature and checksum and creates a new tag at the exact dispatch commit; existing tags are rejected.
5. The intermediate workflow artifact is `FOSS-Ludo-test-release-<abi>`; the release notes identify the requested ABI. Download FOSS-Ludo.apk, SHA256SUMS and signing-info.txt from the resulting GitHub prerelease. GitHub also supplies source archives for the tag.

Only the publication job receives contents: write. The build job uses the standard Android Gradle debug signing configuration; no production keys or signing secrets are requested. Prereleases are never marked as latest stable releases. If publication fails after tag creation, inspect the tag and release state before retrying with a new tag; the workflow intentionally does not delete refs.

Debug keys on fresh runners may differ. If the next APK cannot update the installed app, do not uninstall until a supported and verified progress migration method is available. Update00 and older builds without progress export disable Android backup, so uninstalling can permanently erase progress. Keep the installed app if no supported migration exists; a compatible signing key is needed for an in-place update. Builds that have progress export can export and verify a backup before uninstalling, then import it after installation. The backup includes match progress and statistics, not app preferences. No stable update signature or production distribution is promised.

The application ID changed in update05 to `com.sumon.fossludo`. Android treats earlier development builds as separate apps, and their backups are intentionally unsupported. Start fresh in update05. Backups exported by the corrected application ID include game progress and statistics, not app preferences. Export success requires reading back the exact bytes written; if an operation is interrupted or the provider cannot verify the file, export again.

The debug CI workflow additionally runs emulator instrumentation, Detekt and Semgrep; physical-device testing, distribution diagnostics, review of CodeQL security findings and complete dependency-license verification remain separate validation tasks. Test release publication remains manual.
