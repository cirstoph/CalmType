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

State transitions have unit tests. Decoder behavior needs fake-engine tests after the model-neutral engine boundary is introduced. Microphone, cursor, timing, and lifecycle behavior still require physical-device verification; no such verification is claimed by this change.

## 2026-12-21: Fork and repository governance baseline

CalmType remains a focused HeliBoard fork. Dictation-specific code should stay isolated, and upstream files should only be changed when reuse or integration requires it. This keeps upstream merges readable and avoids a broad settings redesign.

At the time of review, `cirstoph/CalmType` was public, so anyone could read and clone it. The only listed collaborator was `cirstoph` with admin, maintain, push, triage, and pull permissions. `main` reported `protected: false`, and no repository rulesets were returned. Branch-protection details and Actions permissions could not be read by the integration because those endpoints returned HTTP 403.

No repository settings were changed. The recommended follow-up is to require a pull request and successful CI before merging to `main`, then confirm Actions permissions in GitHub Settings. Applying those settings requires separate owner approval.
