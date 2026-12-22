# CalmType repository guide

## Product scope

CalmType is a focused HeliBoard keyboard with continuous local dictation using Nemotron 3.5 ASR Streaming through sherpa-onnx.

Included: native streaming partials and endpoint commits, live text at the cursor, user-edit protection, tap/hold mic, yellow/green/red indicator, German defaults, spoken punctuation, filler removal, word replacements, and Gboard-style editing gestures.

Excluded deliberately: cloud transcription, Gemini actions, send/cancel voice orders, voice-IME handoff, background keep-alive, and the in-app updater. Do not reintroduce these without a product decision.

## Architecture

- `latin/dictation/DictationManager.kt`: recording sessions, shared model loading, and callbacks; depends only on the generic provider.
- `latin/dictation/DictationEngine.kt` and `DictationModelProvider.kt`: model-neutral stream and loading boundaries.
- `latin/dictation/nemotron/`: Nemotron engine, model provider, holder, model specification, and download implementation.
- `latin/dictation/StreamingTranscriber.kt`: bounded single-thread decoding, partials, endpoint commits, and orderly shutdown.
- `latin/dictation/StreamingTranscriptState.kt` and `DictationTextAccumulator.kt`: pure transcript and emitted-delta state.
- `latin/dictation/DictationSessionState.kt` and `RecordingState.kt`: ordered session transitions and stale-callback protection.
- `latin/dictation/DictationEngineUse.kt`: coordinates engine loading/sessions with model deletion; decoder completion follows actual worker termination.
- `latin/dictation/DictationLogExporter.kt` and `DictationLogTags.kt`: manual export limited to CalmType warning/error tags, never the separate HeliBoard log.
- `latin/dictation/DictationPrefs.kt`: centralized preference access; `DictationPreferenceMigration.kt` handles legacy keys and logs idempotently.
- `latin/dictation/nemotron/NemotronModel.kt`: pinned model revision, display name, exact file sizes, SHA-256 hashes, and legacy-model migration.
- `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml`: exclude current/legacy models and old debug logs from cloud backup and device transfer while retaining settings.
- `settings/preferences/RestorePath.kt`: canonical restore-path confinement with traversal tests.
- `latin/LatinIME.java` and `DictationEditGuard.kt`: provider wiring, cursor insertion, and manual-edit protection.
- `settings/screens/DictationScreen.kt`: dictation settings and model download.
- `settings/WelcomeWizard.kt`, `OnboardingSubtype.kt`, and `OnboardingPrefs.kt`: Material 3 onboarding, testable subtype construction, and versioned completion/migration state. Existing installs through versionCode 10004 skip the introductory flow; new installs receive it.
- `latin/suggestions/DictationIndicatorDrawable.kt`: original system-colored mic with a semantic status dot; launcher-only waves/squares have no decorative dot.

The model is cached only while the CalmType process is alive. `INTERNET` remains for the pinned Hugging Face download. The vendored sherpa-onnx AAR blocks F-Droid main.

## Build and test

Use JDK 21, Android SDK 35, and NDK `28.0.13004108`:

```bash
./gradlew testRunTestsUnitTest lintDebug assembleDebug assembleRelease --stacktrace
./gradlew :app:testRunTestsUnitTest --tests "helium314.keyboard.latin.dictation.*"
```

CI (`.github/workflows/build.yml`) runs the full command and uploads `CalmType-debug`. It uploads `CalmType-release-signed` only when all four signing secrets are configured.

## Repository guidelines

- Never log dictated text or secrets.
- Preserve GPL, upstream attribution, and model licenses.
- Update README, CONTRIBUTING, and NOTICE when the model or architecture changes; remove obsolete code and status documents instead of leaving stale duplicates.
- Keep generic dictation code model-neutral. Put engine-specific code in `dictation/nemotron/` and test the generic boundary with fake engines.
- Keep legacy preference literals only in the idempotent migration and its tests; legacy log names may also appear in backup exclusions. Update both backup-rule files when the model directory changes.
- Stage exact task paths only and review the diff before committing.
- Record device verification in the PR with APK/commit, phone/Android version, observed behavior, and remaining issues. Never claim untested device behavior passed.
- Record architectural and product rationale in `DECISIONS.md`; do not move reasoning or status narratives into README.
- Regenerate legacy launcher PNGs with `java scripts/GenerateLauncherIcons.java` after editing the launcher vector. Keep the in-app logo on MaterialTheme colors, launcher colors in their light/dark and v31 resource qualifiers, and the adaptive monochrome layer in sync. Legacy PNGs are static fallbacks and cannot follow system colors. CI signs releases only with all four `CALMTYPE_*` secrets; never request or print their values.

## AI assistance

- Mistral 5 Flash: implementation and repository changes.
- DeepSeek 4.1: code reviews.
- GLM 5.3: code reviews.
