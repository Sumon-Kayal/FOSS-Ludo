# Stability pass

Offline only. No sound files, sound code, rule variants or visual assets were changed.

- Stage rolls, moves, passes and match creation on a separate session. Publish only after the private same-directory staged atomic replacement record has been written and read back. The match and lifetime stats are in one record. The corrected application ID intentionally starts fresh relative to earlier development builds; do not treat an unreadable existing record as absent or silently reset progress.
- A failed write blocks advancement; retry uses the exact candidate. A configuration change retains the outstanding candidate using non-configuration state. If staging or rename fails before replacement, the previous durable record remains recoverable (or no record exists on a first save). Read-back verification occurs before rename. After rename, the parent directory must sync successfully before acknowledgement; if directory sync fails, the replacement may already be visible and the same pending record is retried without publishing it. While the app is running, an unconfirmed roll is not displayed and a failed move leaves the previously committed roll pending until the exact candidate is successfully retried. The first write also uses a synced staging file and rename; a partial staging file is never treated as committed. Legacy .bak files are recovered before access. No guarantee is made against storage hardware failure or sudden power loss.
- Reject ambiguous token hits and taps on an immovable token, require matching touch-down/up, cancel on multi-touch, scroll or lifecycle changes. Dice gestures cancel on multi-touch/cancellation.
- Generation checks prevent old delayed callbacks from acting after pause/navigation. Version-one match IDs are deterministic for migration.
- Added six JVM regression tests including actual JSON round trips (test-only org.json dependency).

Android lifecycle and atomic replacement behavior on physical devices still need instrumentation and storage-failure testing. CI results are reported by the workflow.

## Update05 safeguards

Private I/O is serialized on a background worker. Save handoff retains the intended completion screen across configuration recreation. Strict backup parsing rejects duplicate keys, non-integral numbers, excessive nesting and more than 32,768 JSON values; record input is bounded to 1 MiB. SAF results wait until startup loading finishes. Appearance and lobby settings remain separate local preferences, outside progress backups.

## Update08 rendering isolation

The optional GPU layers do not own authoritative match state or dice results. They retain native Canvas fallbacks; real-device EGL lifecycle and failure testing are still required. See [hybrid rendering](libgdx-integration.md).
