# Debug-signed test release policy

The current distribution phase uses the Android debug variant only. Production-signed release builds, release keystore secrets and F-Droid metadata/packaging are deferred. No existing production signing or F-Droid workflow was present to remove.

## Automated builds

The Android debug build and regression workflows run on pushes to main and Update* branches, pull requests and manual dispatch. Ordinary builds upload short-lived CI artifacts and do not publish releases.

## Manual GitHub test prerelease

Once test-release.yml is present on the default branch:

1. Open Actions > Debug-signed test release > Run workflow.
2. Select the source branch using GitHub's branch selector.
3. Enter a unique tag starting with `test-` (for example `test-0.1.0-01`). The suffix must be 1–64 ASCII characters, begin with a letter or digit, and contain only letters, digits, dots, underscores or hyphens. The complete tag must also pass Git ref-name validation (no consecutive dots, trailing dot or `.lock` suffix).
4. Run the workflow. Static checks and JVM tests must pass before publication. The workflow verifies the APK signature and checksum and creates a new tag at the exact dispatch commit; existing tags are rejected.
5. Download FOSS-Ludo.apk, SHA256SUMS and signing-info.txt from the resulting GitHub prerelease. GitHub also supplies source archives for the tag.

Only the publication job receives contents: write. The build job uses the standard Android Gradle debug signing configuration; no production keys or signing secrets are requested. Prereleases are never marked as latest stable releases. If publication fails after tag creation, inspect the tag and release state before retrying with a new tag; the workflow intentionally does not delete refs.

Debug keys on fresh runners may differ. If the next APK cannot update the installed app, do not uninstall until a supported and verified progress migration method is available. Update00 and older builds without progress export disable Android backup, so uninstalling can permanently erase progress. Keep the installed app if no supported migration exists; a compatible signing key is needed for an in-place update. Builds that have progress export can export and verify a backup before uninstalling, then import it after installation. The backup includes match progress and statistics, not app preferences. No stable update signature or production distribution is promised.

Physical-device testing, instrumentation, distribution diagnostics, lint, security analysis and complete dependency-license verification are separate validation tasks. Test release publication remains manual.
