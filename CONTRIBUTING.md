# Contributing to CalmType

CalmType is a focused HeliBoard fork with local, continuous dictation. Keyboard behavior comes from HeliBoard; dictation-specific changes belong in the dictation package.

## Build and test

Use JDK 21 and Android SDK 35:

```bash
./gradlew testRunTestsUnitTest assembleDebug --stacktrace
./gradlew :app:testRunTestsUnitTest --tests "helium314.keyboard.latin.whisper.*"
```

CI runs both tasks and uploads the debug APK. Device testing is still required for microphone, cursor, and IME lifecycle behavior.

## Dictation code

```
app/src/main/java/helium314/keyboard/latin/whisper/
├── WhisperManager.kt          # local sessions, model state, callbacks
├── StreamingTranscriber.kt    # VAD segments and continuous partial decoding
├── DictationTextAccumulator.kt # committed deltas versus provisional tails
├── AudioRecorder.kt           # 16 kHz mono capture
├── SherpaClient.kt            # Parakeet Ultra via sherpa-onnx
├── SherpaModelManager.kt      # model download and validation
├── TranscriptPostProcessor.kt # cleanup, punctuation, spacing, capitalization
├── MicPressTracker.kt         # tap/hold semantics
└── DictationPrefs.kt          # dictation preferences
```

`LatinIME.java` commits segment deltas and provisional text. `SuggestionStripView.kt` renders the green/red/amber/neutral mic indicator. `RichInputConnection.java` exposes the current composing text so user edits are not overwritten.

## Rules

- One topic per pull request.
- Add or update unit tests for pure dictation logic.
- Never log dictated text, API keys, or secrets.
- Keep the local-only feature set: no cloud engines, AI actions, voice orders, background keep-alive service, or in-app updater.
- Preserve GPL and upstream attribution.
- Test on a physical device before calling microphone or cursor behavior verified.
