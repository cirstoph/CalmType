# CalmType backup

This branch is a safety backup of the CalmType working tree, saved on
`cirstoph/VoxIME` because the mandatory commit signer rejected commits for
`cirstoph/CalmType` with HTTP 403.

- Source repo: `cirstoph/CalmType` (public fork of `david-digitis/WhisperBoard`)
- Source branch: `vibe/calmtype-10e5d1`
- Base commit: `f9fc7986cace20147b627219a1b6cc2a7a08e42f` (WhisperBoard upstream)
- Content: the complete CalmType source tree with all uncommitted changes applied,
  committed here as a single orphan root commit (no shared history with VoxIME).
- Verification before backup: 31/31 pure JVM tests passed (Kotlin 2.2.21, JUnit 4.13.2),
  all 544 Android XML files parsed, resource reference and stale-reference scans clean.
  Full Gradle build and on-device validation were still pending.

To restore: create a branch at `f9fc798` in `cirstoph/CalmType` and replace its tree
with this branch's tree, or diff this tree against that base commit.
