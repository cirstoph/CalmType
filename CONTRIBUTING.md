# Contributing to CalmType

CalmType is a focused HeliBoard fork with local, continuous dictation. Keyboard behavior comes from HeliBoard; generic dictation code belongs in `app/src/main/java/helium314/keyboard/latin/dictation/`, and model-specific adapters belong in its `nemotron/` subpackage.

## Build and test

Use JDK 21, Android SDK 35, and NDK `28.0.13004108`:

```bash
./gradlew testRunTestsUnitTest lintDebug assembleDebug assembleRelease --stacktrace
./gradlew :app:testRunTestsUnitTest --tests "helium314.keyboard.latin.dictation.*"
```

CI runs the full command and uploads the debug APK. Test microphone, cursor, download, migration, and IME lifecycle behavior on a physical device before calling them verified.

## Dictation code

```
app/src/main/java/helium314/keyboard/latin/dictation/
├── DictationManager.kt           # sessions, shared model loading, callbacks
├── DictationEngine.kt            # model-neutral stream boundary
├── DictationModelProvider.kt     # model-neutral loading boundary
├── StreamingTranscriber.kt       # bounded decoding, partials, endpoints, shutdown
├── StreamingTranscriptState.kt   # pure partial/segment text state
├── DictationTextAccumulator.kt   # emitted deltas versus provisional tails
├── DictationSessionState.kt      # ordered session transitions
├── DictationEngineUse.kt         # excludes model deletion during engine use
├── DictationLogExporter.kt       # tag-limited manual warning/error export
├── DictationLogTags.kt           # central CalmType logcat tags
├── RecordingState.kt             # idle, loading, recording, finalizing
├── DictationLanguage.kt          # shared language options for both settings UIs
├── DictationPrefs.kt             # centralized preference reads and writes
├── DictationPreferenceMigration.kt # idempotent legacy-key and log migration
├── AudioRecorder.kt              # 16 kHz mono capture without audio accumulation
├── TranscriptPostProcessor.kt    # cleanup, punctuation, spacing, capitalization
├── DictationTextRules.kt         # spoken punctuation and filler vocabulary
├── MicPressTracker.kt            # tap/hold semantics
└── nemotron/
    ├── NemotronEngine.kt         # sherpa-onnx OnlineRecognizer adapter
    ├── NemotronModelProvider.kt  # provider implementation used by LatinIME
    ├── NemotronModel.kt          # pinned revision, file sizes, and SHA-256 hashes
    ├── NemotronModelManager.kt   # resumable download and validation
    ├── NemotronEngineHolder.kt   # process-local engine cache
    └── NemotronDownloadManager.kt # Compose download state
```

`LatinIME.java` supplies the Nemotron provider and inserts segment deltas and provisional text. `DictationEditGuard.kt` protects manual edits. `DictationManager.kt` uses one session generation for manual and automatic stop/start: manual input invalidates the active session before editing, pauses for 500 ms without further input, and then uses the normal mic start path. `NemotronEngine.kt` sets `language` and `keep_leading_punct` per stream; `TranscriptPostProcessor.kt` attaches leading punctuation to the previous segment. `SuggestionStripView.kt` and `DictationIndicatorDrawable.kt` render the system-colored mic and semantic status dot. `settings/preferences/RestorePath.kt` confines restored ZIP entries to the intended directory and has traversal tests.

Onboarding lives in `settings/WelcomeWizard.kt`, with subtype construction in `OnboardingSubtype.kt` and versioned state in `OnboardingPrefs.kt`. Existing installs through versionCode 10004 are marked as configured during upgrade; new installs receive the Material 3 flow. Secondary Locale reuses HeliBoard subtype extra values and does not change the separate dictation-language preference.

## Repository rules

- Keep commits focused and add tests for pure dictation logic and engine-boundary behavior.
- Never log dictated text, API keys, or secrets.
- Keep the local-only feature set: no cloud engines, AI actions, voice orders, background keep-alive, or in-app updater.
- Preserve GPL, upstream attribution, and third-party model licenses.
- Update README, this guide, and NOTICE when architecture or models change; delete obsolete files and avoid committing build outputs or scratch documents.
- `./scripts/release.sh` is the local release entry point and requires a clean tree, non-empty signing properties, authenticated `gh`, and `apksigner`; CI is defined in `.github/workflows/build.yml`.
- After changing `drawable/ic_launcher_foreground.xml`, run `java scripts/GenerateLauncherIcons.java` from the repository root to regenerate all legacy launcher PNGs with the JDK. Keep the vector and generator shapes in sync; CI reruns the generator and rejects stale PNGs.
- CI release signing uses four repository Actions secrets: `CALMTYPE_KEYSTORE_BASE64`, `CALMTYPE_KEYSTORE_PASSWORD`, `CALMTYPE_KEY_ALIAS`, and `CALMTYPE_KEY_PASSWORD`. The repository owner must create and maintain them; never commit the keystore or passwords. Complete secrets produce `CalmType-release-signed`; without secrets CI uploads no release artifact because Android cannot install unsigned APKs; partial configuration fails the workflow.
- Keep legacy preference literals inside the idempotent migration and its tests; legacy log names may also appear in backup exclusions. New code uses `dictation` and `spoken punctuation` terminology.
- When the model directory changes, update both backup-rule files as well as the model specification and migration.
- Record architectural and product rationale in [DECISIONS.md](DECISIONS.md); keep README focused on user instructions.

## Community contributions

- Open an issue before significant features or upstream upgrades so scope and product fit can be discussed first.
- Keep pull requests focused, include tests for logic changes, and run the full build/test/lint command. Mark microphone, cursor, download, migration, and IME lifecycle behavior as unverified until tested on a physical device.
- Preserve privacy, license notices, and the local-only feature set. Never include credentials, private keys, dictated text, or personal test data.

## Keeping the fork minimal

- Treat HeliBoard and WhisperBoard as upstream projects. Prefer adopting relevant upstream fixes over maintaining local reimplementations, and review CalmType's diff against both when updating.
- Keep CalmType-specific dictation, onboarding, and product behavior isolated. Change shared upstream files only when integration requires it.
- Avoid unrelated reformatting, dependency upgrades, settings redesigns, and feature additions. Record exceptions and product rationale in [DECISIONS.md](DECISIONS.md).
- Require pull requests, successful CI, and owner review through GitHub branch protection. Documentation and CODEOWNERS alone do not enforce review.

## F-Droid readiness

The main F-Droid repository is currently blocked by `app/libs/sherpa-onnx-2.0.4.aar`. F-Droid requires FOSS dependencies and binary dependencies such as JAR/AAR files to be built from source or obtained from Debian. Replace the vendored AAR with a compliant source build or provide a compliant build flavor before submitting a Request for Packaging or an `fdroiddata` merge request.

The public source, GPL license, versioned fastlane changelogs, and command-line build instructions are already present. Create a version tag for each release and keep those changelogs current. Reproducible builds are optional for inclusion but strongly recommended.

Decide the signing strategy before submission. APKs signed by F-Droid cannot update APKs signed with CalmType's current upload key. Reproducible builds with `Binaries` and `AllowedAPKSigningKeys` can preserve the existing signature when F-Droid reproduces the APK exactly; otherwise plan and communicate a one-time reinstall.
