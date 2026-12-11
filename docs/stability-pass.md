# Stability pass

Offline only. No sound files, sound code, rule variants or visual assets were changed.

- Stage rolls, moves, passes and match creation on a separate session. Publish only after the private same-directory staged atomic replacement record has been written and read back. The match and lifetime stats are in one record. Read existing SharedPreferences saves when no new record exists; do not fall back to stale legacy data when an existing record is unreadable.
- A failed write blocks advancement; retry uses the exact candidate. A configuration change retains the outstanding candidate using non-configuration state. A process death during an unsuccessful write can recover only the previous durable record; an uncommitted roll is not displayed, and a previously committed roll remains pending if a move failed to save. The first write also uses a synced staging file and rename; a partial staging file is never treated as committed. Legacy .bak files are recovered before access. No guarantee is made against storage hardware failure or sudden power loss.
- Reject ambiguous token hits and taps on an immovable token, require matching touch-down/up, cancel on multi-touch, scroll or lifecycle changes. Dice gestures cancel on multi-touch/cancellation.
- Generation checks prevent old delayed callbacks from acting after pause/navigation. Version-one match IDs are deterministic for migration.
- Added six JVM regression tests including actual JSON round trips (test-only org.json dependency).

Android lifecycle and atomic replacement behavior on physical devices still need instrumentation and storage-failure testing. CI results are reported by the workflow.
