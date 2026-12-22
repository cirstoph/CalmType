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

## 2026-12-21: Material 3 onboarding and dictation icon

### Context

The old wizard used custom colors and clickable rows, had no language/layout or microphone step, and could not distinguish a new install from an existing installation. The mic indicator was a semantic-colored background circle around the existing icon. The user selected three options: mic with left waves and right squares, an optional Secondary Locale rather than a second independent keyboard, and a slim HeliBoard fork.

### Decision

- Render the mic as an image drawable, not a background circle. The mic, two left arc segments, and four right squares use `ColorType.TOOL_BAR_KEY`, which follows the active HeliBoard/dynamic system theme. Only the small top-right dot uses semantic yellow/green/red colors. Accessibility descriptions remain state-specific.
- Use a scrollable Material 3 onboarding with six steps: enable, select, language/layout, microphone, model, done. Reuse HeliBoard's subtype APIs, lazy list pickers, and shared model-download controls rather than creating a parallel settings system.
- Build the primary subtype from the matching resource subtype or HeliBoard's default fallback. Add at most one optional Secondary Locale for multilingual suggestions, limited to the same script with an available dictionary. Do not change the separate dictation-language preference. Further languages and layouts remain available in Settings.
- Track language configuration and completed onboarding version separately. Closing does not falsely mark language as configured. Choosing “later” for microphone or model must not cause repeated prompts after the flow is completed.
- During upgrade from versionCode 1 through 10004, mark language and onboarding as configured so existing users are not asked to repeat setup. A new install has `oldVersion == 0` and receives the flow. Version 1.0.5 / versionCode 10005 introduces this migration.
- Keep legacy upstream wizard resources even where the new Compose flow no longer references them. Removing them would require changes across 84 locale files and unnecessarily increase fork divergence; their remaining unused-resource warnings are accepted rather than hiding them with a broad baseline.

### Consequences

Unit tests cover new-install versus upgrade state, close versus language confirmation, subtype fallback, and Secondary Locale removal/deduplication. A Robolectric Native Graphics test covers mic pixels, status-dot color, and the removed background circle. The final local `testRunTestsUnitTest lintDebug assembleDebug assembleRelease` run passed with 0 lint errors; the new onboarding and icon files have no lint warnings. Actual onboarding navigation, subtype switching, dictionary behavior, permission dialogs, dynamic colors, and icon appearance still require physical-device verification. Screenshots and store presentation remain deferred.

## 2026-12-21: Icon correction, onboarding layout, and signed CI releases

### Context

Device screenshots showed that the previous icon change affected the keyboard instead of the launcher. The keyboard should return to the original simple mic, while the launcher should carry the waves/squares design with a larger dot. Onboarding content was top-aligned, and the model actions were stacked. The user also asked why “Later” and “Close” differ and whether APK updates can work.

CI debug APKs 1.0.4 and 1.0.5 were verified to have different signing-certificate SHA-256 digests. Android therefore rejects them as updates even though their version codes increase. Debug also uses the `.debug` application-id suffix, while CI release APKs were unsigned. A device screenshot then showed “App not installed” after opening the CI unsigned release; direct inspection confirmed that it had neither a v1 signature nor an APK Signature Scheme v2+ block.

### Decision

- Restore the original `ic_mic_action_bar` vector in the keyboard and overlay only a larger semantic status dot. Keep the waves/squares design exclusively in `ic_launcher_foreground.xml`, with a larger decorative launcher dot.
- Regenerate every legacy launcher PNG using `scripts/GenerateLauncherIcons.java` and the existing JDK requirement. This avoids new image-library dependencies and keeps adaptive and legacy icons reproducible.
- Center onboarding vertically while retaining scrolling for small screens. Add an optional trailing action to the shared download controls so “Cancel download” and “Later” share one row in onboarding; “Close” remains below.
- Preserve the distinct button behavior: “Cancel download” stops the active download and stays on the model step. “Later” advances to the final onboarding step without cancelling the download. “Close” marks onboarding completed and exits without cancelling the download.
- Use signed CI release artifacts for update-compatible distribution. Gradle accepts four `CALMTYPE_*` environment values in addition to local `keystore.properties`. Complete Actions secrets produce `CalmType-release-signed`; absent secrets produce no CI release artifact; partial configuration fails instead of silently producing an ambiguous artifact.
- Require the same release `applicationId`, the same upload certificate, and increasing `versionCode` for updates. Do not add an automatic update checker in this change. Switching between `.debug` and release or changing signing keys can require a one-time uninstall and data loss.

### Consequences

Version 1.0.6 / versionCode 10006 contains these corrections. A throwaway local keystore verified the signed Gradle path with `apksigner` v1/v2 and was deleted; a normal build without secrets produced an unsigned APK as a local build check only. CI no longer publishes that non-installable artifact: without secrets it uploads only the debug APK, and with complete secrets it uploads the signed release. Launcher generation is deterministic, CI rejects stale PNGs, and rounded legacy silhouettes avoid filled-square lint warnings. The repository owner must create and maintain `CALMTYPE_KEYSTORE_BASE64`, `CALMTYPE_KEYSTORE_PASSWORD`, `CALMTYPE_KEY_ALIAS`, and `CALMTYPE_KEY_PASSWORD` as Actions secrets; no private key is requested or stored in the repository. Actual launcher appearance, onboarding layout, and installation of a newer signed release over an older one still require device verification.

## 2026-12-22: WhisperBoard installation coexistence

### Context

The signed 1.0.6 release still showed “App not installed” when WhisperBoard was installed. Although the applications now have different package names, both declared the gesture file provider authority `helium314.keyboard.provider`. Android provider authorities are global across installed packages, so this shared authority can make package installation fail with a conflicting provider.

### Decision

Declare the gesture provider as `${applicationId}.provider` and use `BuildConfig.APPLICATION_ID + ".provider"` when creating share URIs. Remove the shared authority string resource. Release therefore uses `app.calmtype.keyboard.provider`, while debug uses `app.calmtype.keyboard.debug.provider`; WhisperBoard retains its own authority. Version 1.0.7 / versionCode 10007 provides the fix as an update with the same release signing key.

### Consequences

A unit test covers the runtime authority and CI checks the merged release and debug manifests for the expected package-specific values and the absence of the legacy collision. This removes the demonstrated installation conflict without changing the signing key or requiring another Base64 setup. Actual installation alongside WhisperBoard and gesture-data sharing still require physical-device verification.

## 2026-12-22: Dictation language menu and launcher cleanup

### Context

The dictation settings offered only Auto, DE, EN, FR, and NL even though the model documentation lists 40 locales. Only 32 are transcription-ready or broad-coverage out of the box; 8 are adaptation-ready and require fine-tuning. Users also asked for a keyboard-language option, clarification of system-language behavior and live text, and removal of the decorative launcher dot.

### Decision

Replace the segmented language buttons with a dropdown containing Auto, the current keyboard language, and all 40 locales. Show the 8 adaptation-ready locales but disable them rather than presenting them as ready. Resolve the actual keyboard subtype at recording start, preserve legacy DE/EN/FR/NL preferences, use region-aware defaults, and fall back to Auto for unavailable languages. Normalize full locales to their base language for cleanup and spoken-punctuation rules. UI text continues to follow the Android system locale; German QWERTZ and German dictation remain independent defaults. Live text remains the provisional-display option for the complete Nemotron speech-to-text engine, not a separate recognition mode. Remove the decorative dot only from launcher vectors and generated PNGs; retain the functional keyboard status dot.

### Consequences

Unit tests cover catalog size and support tiers, legacy preferences, region matching, fallback behavior, and full-locale cleanup rules. CI checks launcher reproducibility and package-specific provider authorities. Dropdown behavior, keyboard-language switching, live text, and installation alongside WhisperBoard still require physical-device verification.
