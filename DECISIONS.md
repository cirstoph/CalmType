# CalmType decision log

This log records product and engineering decisions that are not obvious from the code. User-facing instructions stay in `README.md`; contributor and agent rules stay in `CONTRIBUTING.md` and `CLAUDE.md`.

## 2026-12-21: Dictation lifecycle and indicator states

### Context

The dictation manager combined session activity, recording, transcription, and generation checks in several independent flags. Model loading and audio-thread joins could run on the main thread. The decoder executor had an unbounded queue, and the custom file logger wrote on its caller's thread.

### Decision

- Use one ordered session state machine: `IDLE → LOADING → RECORDING → FINALIZING → IDLE`. Cancellation resets the state and increments the generation so stale callbacks cannot emit text.
- Share model-loading work through one `CompletableDeferred`; perform model loading and audio-thread waiting on `Dispatchers.IO`.
- Stop `AudioRecord` without joining on the main thread. Wait for recorder and decoder completion before reporting a normally finished session.
- Bound the decoder queue to 32 pending audio buffers. Report overload and decode failures instead of silently losing audio or continuing after errors.
- Remove the always-on custom file logger. It recorded only session counts and character lengths, while creating privacy, external-storage, and main-thread I/O costs. Warning/error logs remain available for diagnostics.
- Use yellow for model unavailable/loading, green for ready, and red for recording/finalizing. Keep separate accessibility descriptions for loading and finalizing; do not use orange.

### Consequences

State transitions and fake-engine decoder behavior have unit tests. Microphone, cursor, timing, and lifecycle behavior still require physical-device verification; no such verification is claimed by this change.

## 2026-12-21: Fork and repository governance baseline

CalmType remains a focused HeliBoard fork. Dictation-specific code should stay isolated, and upstream files should only be changed when reuse or integration requires it. This keeps upstream merges readable and avoids a broad settings redesign.

At the time of review, `cirstoph/CalmType` was public, so anyone could read and clone it. The only listed collaborator was `cirstoph` with admin, maintain, push, triage, and pull permissions. `main` reported `protected: false`, and no repository rulesets were returned. Branch-protection details and Actions permissions could not be read by the integration because those endpoints returned HTTP 403.

No repository settings were changed. The recommended follow-up is to require a pull request and successful CI before merging to `main`, then confirm Actions permissions in GitHub Settings. Applying those settings requires separate owner approval.

## 2026-12-21: Model-neutral dictation boundary and naming

### Context

The dictation manager and transcriber referenced Nemotron directly, while the package, manager, settings screen, resources, and preference names still used Whisper terminology. A model change would therefore have required another broad rename and made generic decoder tests difficult.

### Decision

- Move generic code to `latin/dictation/` and Nemotron adapters to `latin/dictation/nemotron/`.
- Introduce only two generic boundaries: `DictationEngine` for streams and `DictationModelProvider` for installation/loading. `LatinIME` supplies `NemotronModelProvider`; the manager and transcriber have no Nemotron dependency.
- Rename the manager, settings destination, resources, and drawables to Dictation terminology. Rename voice-order-era vocabulary to `DictationTextRules` and `spokenPunctuation`.
- Centralize preference reads and writes in `DictationPrefs` so Compose screens and the manager do not maintain separate key access.
- Migrate `whisper_language` to `dictation_language` and `dictation_voice_commands` to `dictation_spoken_punctuation` idempotently before the version early-return in `AppUpgrade`. Existing new values win, legacy keys are removed, and manual backups are covered.
- Delete the two legacy custom-log files during the same migration. Keep WhisperBoard attribution and historical changelogs unchanged.

### Consequences

Legacy preference literals remain only in `DictationPreferenceMigration` and its tests. State, migration, transcript, and fake-engine decoder tests pass locally. Upgrade and restore behavior still needs a physical-device check with a pre-rename backup.

## 2026-12-21: Download integrity, privacy, deletion safety, and CI

### Context

The model downloader accepted partial files by size alone, cancellation used blocking sleeps, and deletion could race an active decoder. Log export included the separate HeliBoard log, haptics bypassed the keyboard settings, and CI did not run lint or the release build. Lint also exposed an old transitive Fragment 1.1.0 dependency and missing translations confined to the upstream TalkBack description file.

### Decision

- Pin the Nemotron revision and record exact sizes plus SHA-256 hashes for all four files. Hash sources are the pinned Hugging Face revision's LFS OIDs for ONNX files and a direct hash of `tokens.txt`. Download and resume validation use the full hash; ordinary startup checks only names and sizes so preload does not reread roughly 682 MB.
- Require HTTPS, limit redirects and attempts, check available space, support resume, and use cooperative cancellation without `Thread.sleep`. Cancel and delete wait for the previous download job before touching the same files.
- Coordinate engine loading, dictation sessions, finalization, and deletion through `DictationEngineUse`. Deletion is rejected while the engine is in use and new engine use is rejected while deletion is running. A rapid restart after cancellation waits for the previous decoder cleanup instead of inheriting its engine lease. Decoder completion follows actual worker termination rather than a three-second timeout, preventing engine release during a late native call.
- Centralize CalmType log tags and haptics. Remove the duplicated dictation `DeviceUtils`; dictation vibration now respects the existing keyboard vibration and do-not-disturb settings. Manual log export contains only CalmType tags at warning level with `*:S`, followed by a privacy confirmation; it does not include the separate HeliBoard log.
- Keep settings in Android cloud backup and device transfer, but exclude current and legacy model directories and legacy debug logs. Rules cover both external app storage and the internal fallback directory. Update both XML files whenever the model directory changes.
- Run unit tests, `lintDebug`, `assembleDebug`, and `assembleRelease` in CI and the release script. Declare Fragment KTX 1.6.2 directly to replace the transitive 1.1.0 selected by upstream and satisfy Activity Result requirements without a broader AndroidX upgrade.
- Suppress `MissingTranslation` only in `values/strings-talkback-descriptions.xml`, whose upstream strings intentionally fall back to English across many locales. Do not add a global lint baseline or suppress new CalmType string checks.
- Keep the Parakeet legacy-directory migration through 1.0.4 because existing installations may still need cleanup. Remove that compatibility code only after device feedback confirms the Nemotron transition, not merely because the rename is complete.

### Consequences

The new pure JVM tests cover hash metadata, log-tag filtering, and engine-use/deletion exclusion. The final local `testRunTestsUnitTest lintDebug assembleDebug assembleRelease` run passed; lint reports 0 errors, with remaining warnings predominantly in unchanged upstream code. Download resume, backup restore, deletion during dictation, rapid restart, haptics, and microphone behavior still require physical-device verification. Version 1.0.4 / versionCode 10004 collects these maintenance changes; UI onboarding and icon redesign remain separate later changes.
