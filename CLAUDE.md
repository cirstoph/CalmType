# CalmType agent guide

## Product scope

CalmType is a simple HeliBoard-based keyboard with continuous local dictation. The active branch is `vibe/calmtype-10e5d1` on `cirstoph/CalmType`.

Included: local Parakeet Ultra, continuous segment commits, live provisional text, tap/hold mic, green ready/red listening/amber transcribing/neutral missing indicators, German defaults, spoken punctuation, filler removal, and word replacements.

Excluded deliberately: cloud transcription, Gemini actions, send/cancel voice orders, voice-IME handoff to other keyboards, background model keep-alive, and the in-app updater. Do not reintroduce these without a product decision.

## Architecture

- `latin/whisper/WhisperManager.kt`: local session lifecycle, generation checks, model readiness, callbacks.
- `latin/whisper/StreamingTranscriber.kt`: Silero VAD, ordered decoding, committed segments, 750 ms provisional updates.
- `latin/whisper/DictationTextAccumulator.kt`: separates committed deltas from provisional tails; unit-tested.
- `latin/whisper/PendingAudioBuffer.kt`: growable PCM buffer between VAD segment consumption and partial decodes; unit-tested.
- `latin/whisper/ParakeetModel.kt`: Android-free model file names, exact sizes and install validation; unit-tested with sparse files.
- `latin/LatinIME.java`: commits deltas, preserves user edits, updates the indicator.
- `latin/RichInputConnection.java`: exposes current composing text for the edit guard.
- `latin/suggestions/SuggestionStripView.kt`: mic indicator and accessibility labels.
- `settings/screens/WhisperScreen.kt`: single dictation settings screen.

The model is cached only in the CalmType process. `INTERNET` remains for the Hugging Face model download. The vendored sherpa-onnx AAR blocks F-Droid main.

## Verification

```bash
./gradlew testDebugUnitTest assembleDebug
./gradlew :app:testDebugUnitTest --tests "helium314.keyboard.latin.whisper.*"
```

CI (`.github/workflows/build.yml`) runs tests and `assembleDebug` on every push/PR and uploads `CalmType-debug`.

Static checks completed locally: all 544 Android XML files parsed; workflow YAML and `scripts/release.sh` syntax valid; `git diff HEAD --check` clean; every `R.string`, layout and drawable reference resolves (remaining hits are `android.R`, library resources or comments); stale cloud/AI/updater/keep-alive/voice-shortcut references removed. 31 pure tests pass with Kotlin 2.2.21/JUnit 4.13.2: mic behavior, punctuation/fillers, German capitalization, segment joins, dictation accumulator, pending audio buffer, and exact/incomplete/missing model validation. Model downloads use exact sizes and resumable `.tmp` files. A full Gradle build and on-device microphone/cursor validation are still required; do not claim they passed until evidence exists.

## Rules

- Never log dictated text or secrets.
- Preserve GPL-3.0 and upstream attribution.
- Stage exact task paths only; review the diff before committing.
- The sandbox commit signer must authorize `cirstoph/CalmType`; do not bypass a signing rejection.
- Device feedback should be appended here with the APK/commit, phone/Android version, exact behavior, and remaining issues.
