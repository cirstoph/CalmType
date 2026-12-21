# Contributing to CalmType

CalmType is a focused HeliBoard fork with local, continuous dictation. Keyboard behavior comes from HeliBoard; dictation-specific changes belong in `app/src/main/java/helium314/keyboard/latin/whisper/`.

## Build and test

Use JDK 21, Android SDK 35, and NDK `28.0.13004108`:

```bash
./gradlew testRunTestsUnitTest assembleDebug --stacktrace
./gradlew :app:testRunTestsUnitTest --tests "helium314.keyboard.latin.whisper.*"
```

CI runs the full command and uploads the debug APK. Test microphone, cursor, download, and IME lifecycle behavior on a physical device before calling them verified.

## Dictation code

```
app/src/main/java/helium314/keyboard/latin/whisper/
├── WhisperManager.kt           # sessions, model state, callbacks
├── NemotronClient.kt           # OnlineRecognizer and stream configuration
├── StreamingTranscriber.kt     # native partials, endpoints, stream shutdown
├── StreamingTranscriptState.kt # pure partial/segment text state
├── DictationTextAccumulator.kt # emitted deltas versus provisional tails
├── DictationSessionState.kt    # ordered session transitions
├── RecordingState.kt           # idle, loading, recording, finalizing
├── DictationLanguage.kt        # shared language options for both settings UIs
├── NemotronModel.kt            # pinned revision, file sizes, migration
├── NemotronModelManager.kt     # resumable download and validation
├── AudioRecorder.kt            # 16 kHz mono capture without audio accumulation
├── TranscriptPostProcessor.kt  # cleanup, punctuation, spacing, capitalization
├── MicPressTracker.kt          # tap/hold semantics
└── DictationPrefs.kt           # dictation preferences
```

`LatinIME.java` inserts segment deltas and provisional text. `DictationEditGuard.kt` protects manual edits. `SuggestionStripView.kt` renders the mic indicator. `settings/preferences/RestorePath.kt` confines restored ZIP entries to the intended directory and has traversal tests.

## Repository rules

- Keep one topic per pull request and add tests for pure dictation logic.
- Never log dictated text, API keys, or secrets.
- Keep the local-only feature set: no cloud engines, AI actions, voice orders, background keep-alive, or in-app updater.
- Preserve GPL, upstream attribution, and third-party model licenses.
- Update README, this guide, and NOTICE when architecture or models change; delete obsolete files and avoid committing build outputs or scratch documents.
- `./scripts/release.sh` is the release entry point and requires a clean tree, non-empty signing properties, authenticated `gh`, and `apksigner`; CI is defined in `.github/workflows/build.yml`.
- The historical `whisper` package and preference keys remain for compatibility during the current migration step. Use CalmType/Dictation terminology in new user-visible text rather than renaming stored keys casually.
- Record architectural and product rationale in [DECISIONS.md](DECISIONS.md); keep README focused on user instructions.
