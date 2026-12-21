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

Legacy literals remain only in `DictationPreferenceMigration` and its tests. State, migration, transcript, and fake-engine decoder tests pass locally. Upgrade and restore behavior still needs a physical-device check with a pre-rename backup.
