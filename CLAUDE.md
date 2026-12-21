# CalmType agent guide

## Product scope

CalmType is a focused HeliBoard keyboard with continuous local dictation using Nemotron 3.5 ASR Streaming through sherpa-onnx.

Included: native streaming partials and endpoint commits, live text at the cursor, user-edit protection, tap/hold mic, yellow/green/red indicator, German defaults, spoken punctuation, filler removal, word replacements, and Gboard-style editing gestures.

Excluded deliberately: cloud transcription, Gemini actions, send/cancel voice orders, voice-IME handoff, background keep-alive, and the in-app updater. Do not reintroduce these without a product decision.

## Architecture

- `latin/whisper/NemotronClient.kt`: `OnlineRecognizer`, stream creation, language option, endpoint configuration.
- `latin/whisper/StreamingTranscriber.kt`: single-thread audio processing, partials, endpoint commits, and `inputFinished()` shutdown.
- `latin/whisper/StreamingTranscriptState.kt`: pure partial/segment text state.
- `latin/whisper/DictationTextAccumulator.kt`: committed deltas versus provisional tails.
- `latin/whisper/NemotronModel.kt`: pinned model revision, exact file sizes, and legacy-model migration.
- `latin/whisper/NemotronModelManager.kt`: resumable model downloads and validation.
- `latin/whisper/WhisperManager.kt`: recording sessions, shared model loading, and callbacks.
- `latin/whisper/DictationSessionState.kt` and `RecordingState.kt`: ordered session transitions and stale-callback protection.
- `settings/preferences/RestorePath.kt`: canonical restore-path confinement with traversal tests.
- `latin/LatinIME.java` and `DictationEditGuard.kt`: cursor insertion and manual-edit protection.
- `settings/screens/WhisperScreen.kt`: dictation settings and model download.

The model is cached only while the CalmType process is alive. `INTERNET` remains for the pinned Hugging Face download. The vendored sherpa-onnx AAR blocks F-Droid main.

## Build and test

Use JDK 21, Android SDK 35, and NDK `28.0.13004108`:

```bash
./gradlew testRunTestsUnitTest assembleDebug --stacktrace
./gradlew :app:testRunTestsUnitTest --tests "helium314.keyboard.latin.whisper.*"
```

CI (`.github/workflows/build.yml`) runs the full command and uploads `CalmType-debug`.

## Rules

- Never log dictated text or secrets.
- Preserve GPL, upstream attribution, and model licenses.
- Update README, CONTRIBUTING, and NOTICE when the model or architecture changes; remove obsolete code and status documents instead of leaving stale duplicates.
- Keep historical `whisper` package and preference keys for compatibility; use CalmType/Dictation terminology in new user-visible text.
- Stage exact task paths only and review the diff before committing.
- The sandbox commit signer must authorize `cirstoph/CalmType`; do not bypass a signing rejection.
- Record device verification in the PR with APK/commit, phone/Android version, observed behavior, and remaining issues. Never claim untested device behavior passed.
- Record architectural and product rationale in `DECISIONS.md`; do not move reasoning or status narratives into README.
