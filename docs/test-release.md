# Manual debug APK policy

Android 9.0 (API 28) or newer is required. Production signing, F-Droid packaging and GitHub release publication are not part of this phase.

## Automatic validation

`build-test.yml` runs on every branch push and pull request and supports manual dispatch using GitHub's branch selector. It assembles the universal debug variant for tests, runs static checks, JVM tests, Android Lint, Detekt, focused Semgrep and Android 10 emulator instrumentation. Regression evidence is retained for 14 days; no APK download is uploaded in automatic or direct manual test runs.

## Manual APK download

1. Open Actions > Android debug APK > Run workflow.
2. Choose the source branch and requested ABI (universal, arm64-v8a, armeabi-v7a, x86 or x86_64).
3. The workflow calls the same validation workflow, with APK packaging enabled. After every blocking check passes, it assembles the requested ABI and verifies the debug signature and checksum.
4. Download the raw `FOSS-Ludo-debug-<abi>.tar.gz` artifact at the bottom of the successful workflow. Extract `FOSS-Ludo.apk`, `SHA256SUMS`, `signing-info.txt` and `build-info.txt`. Verify using `sha256sum -c SHA256SUMS`.

Starting a manual workflow requires repository write access. Readers without write access can download an existing successful artifact, ask a maintainer to start a build, or run the workflow in their own fork. Artifact downloads require GitHub sign-in. Artifacts expire after seven days. No tag, prerelease, release publication or write-scoped workflow token is required. The workflow checks out the exact dispatched commit; architecture filtering affects native libraries only. Separate manual requests are independent.

## Migration precautions

Debug keys on fresh runners may differ. If the next APK cannot update the installed app, do not uninstall until a supported and verified progress migration method is available. Update00 and older builds without progress export disable Android backup, so uninstalling can permanently erase progress. Keep the installed app if no supported migration exists; a compatible signing key is needed for an in-place update. Builds that have progress export can export and verify a backup before uninstalling, then import it after installation. The backup includes match progress and statistics, not app preferences. No stable update signature or production distribution is promised.

The application ID changed in update05 to `com.sumon.fossludo`. Android treats earlier development builds as separate apps, and their backups are intentionally unsupported. Start fresh in update05. Backups exported by the corrected application ID include game progress and statistics, not app preferences. Export success requires reading back the exact bytes written; if an operation is interrupted or the provider cannot verify the file, export again.

Physical-device testing, review of informational Detekt findings and CodeQL security findings, and dependency-license verification remain separate tasks.

## Alpha versioning and GPU verification

The 1.3-alpha development build uses version code 2; this does not create a signed production release, Git tag or change the debug-signature migration policy. Test High quality on a physical Android 9+ device and verify Canvas fallback, pause/resume, board rotation and repeated result dialogs. Record the exact commit and device when reporting issues. See [hybrid rendering](libgdx-integration.md).
