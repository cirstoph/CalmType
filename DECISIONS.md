# CalmType decision log

This log records product and engineering decisions that are not obvious from the code. User-facing instructions stay in `README.md`; contributor and agent rules stay in `CONTRIBUTING.md` and `AGENTS.md`.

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

Legacy preference literals remain only in `DictationPreferenceMigration` and its tests. State, migration, transcript, and fake-engine decoder tests pass locally. Upgrade and restore behavior still needs a physical-device check with a pre-rename CalmType backup.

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

Keep `app.calmtype.keyboard` as a separate application and intentionally do not provide an upgrade path from `helium314.keyboard` / WhisperBoard. Existing WhisperBoard users install a second app with separate settings and a fresh model download. `DictationPreferenceMigration` and `deleteObsoleteModels()` only migrate or clean data in CalmType's own app storage from earlier CalmType releases; they do not read or migrate WhisperBoard data.

### Consequences

A unit test covers the runtime authority and CI checks the packaged release and debug APK manifests for the expected package-specific values and the absence of the legacy collision. This removes the demonstrated installation conflict without changing the signing key or requiring another Base64 setup. Actual installation alongside WhisperBoard and gesture-data sharing still require physical-device verification.

## 2026-12-22: Dictation language menu and launcher cleanup

### Context

The dictation settings offered only Auto, DE, EN, FR, and NL even though the model documentation lists 40 locales. Only 32 are transcription-ready or broad-coverage out of the box; 8 are adaptation-ready and require fine-tuning. Users also asked for a keyboard-language option, clarification of system-language behavior and live text, and removal of the decorative launcher dot.

### Decision

Replace the segmented language buttons with a dropdown containing Auto, the current keyboard language, and all 40 locales. Show the 8 adaptation-ready locales but disable them rather than presenting them as ready. Resolve the actual keyboard subtype at recording start, preserve legacy DE/EN/FR/NL preferences, use region-aware defaults, and fall back to Auto for unavailable languages. Normalize full locales to their base language for cleanup and spoken-punctuation rules. UI text continues to follow the Android system locale; German QWERTZ and German dictation remain independent defaults. Live text remains the provisional-display option for the complete Nemotron speech-to-text engine, not a separate recognition mode. Remove the decorative dot only from launcher vectors and generated PNGs; retain the functional keyboard status dot.

### Consequences

Unit tests cover catalog size and support tiers, legacy preferences, region matching, fallback behavior, and full-locale cleanup rules. CI checks launcher reproducibility and package-specific provider authorities. Dropdown behavior, keyboard-language switching, live text, and installation alongside WhisperBoard still require physical-device verification.

## 2026-12-22: Code review responses

Version 1.0.8 / versionCode 10008 contains these review fixes. Version 1.0.7 was already distributed as a signed CI artifact, so the new build increases `versionCode` to preserve the Android update path.

### Issue #3.2: model load monitor

The review correctly found that `@Synchronized loadEngineInternal()` held the manager monitor during the native model load, allowing main-thread release/cancellation paths to block. `loadModelAsync()` now synchronizes only the shared deferred check/set, and the provider load runs outside that monitor. `NemotronEngineHolder.get()` remains the serialization point for native engine creation. `DictationManagerTest.releaseDoesNotWaitForModelLoadMonitor` holds a fake load open, verifies prompt release, and waits for the engine-use lease to be released; it passes.

### Issue #3.5: rejected recording transition cleanup

The `beginRecording()` failure branch discarded the transcriber but returned without resetting the session or releasing its lease. It now calls `resetState()`, matching the recorder-start failure path. `DictationManagerTest.rejectedRecordingTransitionResetsStateAndLease` forces an invalid transition and verifies both `IDLE` restoration and lease release; it passes.

### Issue #3.3: vertical swipe during space selection

The long-press space-selection branch consumed vertical movement without calling `onVerticalSpaceSwipe`, so the new `move_cursor` default had no effect after a long press. Vertical movement now dispatches the configured vertical action, including the existing one-shot behavior, and updates the gesture origin when consumed. The initial direction is locked for the rest of the gesture so vertical cursor movement cannot later reuse a stale horizontal-selection anchor. `PointerTrackerTest` covers vertical dispatch and direction locking; both tests pass. Actual touch behavior still requires physical-device verification.

### Issue #2.3: model-ready state after view recreation

A model-ready callback received while no suggestion strip existed was dropped, leaving a recreated strip at its default `false` value. `DictationManager` now exposes the provider's current engine state as `isModelReady`, and `LatinIME.updateSuggestionStripView()` pushes that value whenever it attaches a strip. This does not start an extra model load. `DictationManagerTest.modelReadyTracksCurrentProviderEngine` covers loaded, unloaded, and reloaded provider states; it and the focused gesture tests pass. Rotation and theme-change behavior still require physical-device verification.

### Issue #2.4: per-chunk download progress coroutines

Every 64 KiB download buffer previously launched a main-dispatcher coroutine even though the UI displays only integer percentages. `DownloadProgressTracker` now suppresses callbacks within the same displayed percent, reducing a large download to at most 101 progress publications while retaining main-thread Compose updates and the final 100% callback. `DownloadProgressTrackerTest` covers duplicate suppression and final completion; both tests and the previous focused tests pass. Network download and cancellation behavior still require device verification.

### Issue #3.9: packaged provider-authority verification

The CI check depended on AGP-specific merged-manifest task paths and could fail with a missing-file error after a plugin upgrade. It now runs `aapt2 dump xmltree` on the actual release and debug APKs, asserts both package-specific gesture provider authorities, and rejects the legacy shared authority in either package. CI explicitly installs build-tools 35.0.0. The extracted workflow step passes against both locally built APKs, and the workflow YAML parses successfully.

### Issue #3.7: partial signing secrets — intentional behavior, not changed

The reviewer suggested downgrading partial signing configuration to a warning so branch builds continue. That conflicts with the explicit product decision that signing configuration is all four secrets or none and partial configuration fails rather than silently producing an ambiguous artifact. The gate remains unchanged. Local checks with dummy values confirm exit 0 with signing disabled for no secrets, exit 1 for partial configuration, and exit 0 with signing enabled for all four; no real credentials were used.

### Issue #3.8: signed artifacts on branch runs — intended distribution, not changed

The reviewer recommended tag-only signed artifacts because the repository is public. The explicit product decision is instead to distribute update-compatible signed APKs from trusted CI branch runs, so tag-only publication would remove the requested delivery path. A signed APK contains the public certificate, not the private signing key, and downloading it does not enable others to sign different APKs. The accepted risk is that anyone able to access a public run can install its unreleased branch code. The workflow still uploads a release artifact only with all four signing secrets; no private key or unsigned release artifact is published. Changing to tag-only distribution requires a separate product decision.

### Issue #2.1: hidden-view selection updates — false positive, not changed

The review stated that `InputLogic.onUpdateSelection()` had become unconditional. The reviewed head and current source both retain `isInputViewShown() && mInputLogic.onUpdateSelection(...)`; Java short-circuit evaluation therefore preserves the upstream hidden-view gate for input-state side effects and the subsequent shift update. `super.onUpdateSelection()` and the separate dictation edit-guard notification still run while hidden, but the reported InputLogic behavior does not. No code change is needed.

### Issue #2.2: asynchronous selection updates false-latch the edit guard

A selection callback whose new position differed from the expected position latched `DictationEditGuard` even when it was a belated framework echo, and idle callbacks could latch state with no dictation text to protect. The callback now also requires `RichInputConnection.isBelatedExpectedUpdate()` to reject the update as external, and only latches while recording or when a provisional partial exists. Manual typing callbacks are unchanged. Four `InputLogicTest` cases cover belated updates, external movement with a partial, recording without a partial, and idle movement; all 64 tests in the class pass. Cursor-moving apps such as browsers and WhatsApp still require physical-device verification.

### Issue #3.1: legacy WhisperBoard upgrade path — documentation completed

The package split intentionally abandons upgrades from `helium314.keyboard` / WhisperBoard rather than preserving that application ID for another release. The WhisperBoard coexistence section now states that users receive a second app with separate settings and a fresh model download. It also clarifies that preference migration and obsolete-model cleanup are forward-only insurance for CalmType's own app storage and earlier CalmType releases, not a WhisperBoard data migration. No code change is needed for this documentation finding.

### Issue #3.4: IME picker timing during long-press space — intentional behavior documented

The selection commit deliberately added the release-time picker path. A long press now starts a selection session: dragging performs the configured selection/cursor action, while releasing without movement opens the IME picker when `mSpaceForLangChange` is enabled. This keeps selection available despite that setting defaulting to true; restoring the picker during the hold would make selection unreachable unless users disabled it. The behavior is therefore retained and documented here and must be included in the PR description. No code change is needed, but the combined gesture still requires physical-device verification.

### Issue #3.6: vibration default — reverted to opt-in

The change to `PREF_VIBRATE_ON = true` and the versionCode-10000 upgrade write had no recorded product decision and were unrelated to dictation duplication. The default is restored to `false`, and the upgrade no longer forces vibration on; its subtype and mic-pin migrations remain. Existing saved choices are not retroactively rewritten. `DefaultsTest.vibrationIsOptIn`, all 64 `InputLogicTest` tests, and `DictationEditGuardTest` pass.

### Issue #3.10: integrated PR scope — acknowledged without rewriting history

The branch contains several product and engineering topics, so the PR's previously checked one-topic box was inaccurate. The box is now unchecked and the PR explicitly identifies the integrated CalmType scope. The branch and pushed history remain intact because splitting or rewriting them requires an explicit user request; this is a review-scope limitation, not a reason to silently rewrite the branch.

### Issue #3.11: decoder overload cancels the utterance — intentional integrity trade-off

The reviewer suggested dropping the oldest buffered audio or applying back-pressure instead of cancelling. The recorded decision is explicitly to report overload rather than silently lose audio or continue after errors. Dropping buffers would introduce discontinuities into a continuous streaming decoder, and blocking the audio-record callback risks lower-level recorder overruns. The bounded queue therefore remains fail-fast with a user-visible error and stream cleanup. `StreamingTranscriberTest.overloadIsReportedAndDiscardReleasesStream` passes. Whole-utterance cancellation is an accepted UX limitation; changing to lossy degradation requires a separate product decision.

### Issue #3.12: German defaults on non-German installs — intentional, clarified

The reviewer asked for confirmation rather than reporting a defect. German QWERTZ and German dictation are deliberate initial product defaults independent of the Android UI locale; UI text continues to follow the system language. The README now states this explicitly and explains that keyboard language/layout is chosen during onboarding and both keyboard and dictation languages can be changed in Settings. No code change is needed.

### Issue #2.5: editing a provisional partial can duplicate text — accepted limitation

The duplication scenario remains possible: if provisional `hal` is composing and the user types `lo`, the next full segment `hallo welt` can first commit the user's `hallo` and then append `hallo welt`. The guard cannot determine whether the manual edit built on the provisional text or was intended to replace it, so automatically choosing either commit or replacement could destroy user text. This is distinct from the belated-selection fix in issue #2.2 and is accepted as a current limitation rather than hidden by a speculative heuristic. It requires focused physical-device testing and an explicit product decision before changing the commit policy.

### Issue #2.6: hung native decode can retain the engine lease — risk accepted, no unsafe watchdog

A permanently wedged native call can indeed leave the session `FINALIZING` and retain `DictationEngineUse`, blocking deletion and subsequent use. The suggested watchdog must not simply complete `completionSignal` and release the lease: the model-neutral engine interface does not guarantee that concurrent release is safe while native code is still executing. The existing design intentionally completes ownership cleanup only after actual worker termination. `StreamingTranscriberTest.discardDuringBlockedDecodeCompletesAfterCleanup` verifies that behavior and passes. The indefinite-hang risk is documented as accepted for now; rapid cancel/restart/delete and any future watchdog require physical-device and native-safety analysis.

### Issue #2.7: forced recorder cleanup could release during read — fixed

`AudioRecorder.forceCleanup()` could call `stop()` and `release()` from another thread while the record loop was blocked in `read()`, followed by a second release in the loop's `finally`. Cleanup is now named `interruptRecordingThread()` and only interrupts a live thread or clears an already-finished thread reference. `stop()` requests loop termination, and the record thread's `finally` is the sole `AudioRecord.release()` path. `AudioRecorderTest` verifies that timeout cleanup never stops/releases the recorder and that the loop releases exactly once; both tests pass. The vendor-HAL timeout path still requires physical-device verification.

### Minor review: mic indicator colors and drawable allocation — accepted style, not changed

`SuggestionStripView` uses inline semantic status colors and creates a new indicator drawable for each of at most two mic keys when toolbar or dictation state changes. This is not on the audio-buffer or partial-result path, and fresh drawables avoid stale icon/status tint state. The allocation and color style are therefore retained rather than adding cache-invalidation complexity for no demonstrated user benefit.

### Minor review: revised partial could blank the composing text — fixed

When a revised full string no longer started with the committed prefix, `DictationTextAccumulator.partial()` returned an empty string and briefly erased the provisional composing text. It now retains the last valid provisional tail on a mismatch and clears that saved tail when a segment completes or the session resets, without duplicating committed text. `DictationTextAccumulatorTest.revisedContextKeepsLastPartialUntilTheNextSegment` covers the revision and subsequent segment; the accumulator and transcript-state tests pass.

### Minor review: model lookup created directories on read paths — fixed

`NemotronModelManager.getModelDir()` previously called `mkdirs()`, so lookup and deletion could create a directory only to delete it. The getter is now pure, directory creation occurs only in `downloadModel()`, and deletion explicitly treats an already-absent model as success. `NemotronModelManagerTest` covers missing and existing directories; both new tests and the existing model tests pass.

### Minor review: decimal MB display — consistent, not changed

All model-size displays use `NemotronDownloadManager.sizeMB()`, which divides bytes by 1,000,000, and all corresponding labels and README text use decimal MB. The pinned 682,215,356-byte model therefore appears consistently as approximately 682 MB; no MiB value is mixed into the UI. No code change is needed.

### Minor review: `auto` engine language — supported by the pinned model documentation

The exact pinned model revision's [README](https://huggingface.co/csukuangfj2/sherpa-onnx-nemotron-3.5-asr-streaming-0.6b-560ms-int8-2026-06-11/raw/ab43d895f5985b1bbab8b6eac8607fcdc05343f3/README.md) explicitly documents per-stream language strings including `auto`. `DictationLanguages.resolve()` preserves that value and `NemotronEngine` passes it to `OnlineStream.setOption("language", ...)`; the existing language tests cover the mapping. No code change is needed, but actual auto-detection accuracy and endpoint behavior still require physical-device verification and are not claimed as tested.

### Minor review: onboarding permission handling — correct, not changed

The step-4 `LaunchedEffect` handles microphone permission already granted when entering the step, while `microphoneLauncher` handles a newly granted activity result; the step-5 effect does not duplicate that permission branch. The step-2 250 ms polling loop is cancelled when its `LaunchedEffect` leaves the step. The current onboarding permission and polling flow is therefore retained without redundant cleanup.

### Minor review: synchronous log export — correct, not changed

`DictationLogExporter.export()` blocks while reading `logcat`, but its only caller runs inside `Dispatchers.IO` in `AboutScreen`. The command is limited to CalmType warning/error tags followed by `*:S`, and `DictationLogExporterTest` verifies that filtering. No dictated-text logging or main-thread regression was found, so no code change is needed.

### Shared review observation: edit-guard query mutated state — API clarified

`DictationEditGuard.isUserEdit()` previously latched `userEdit` despite its query-like name, and `shouldClearProvisionalText()` inherited that side effect. The query is now pure; transcription and partial callbacks explicitly call `checkAndLatchUserEdit()`, while cancellation retains its existing behavior and immediate reset. `DictationEditGuardTest.queryDoesNotLatchUserEdit` covers the distinction, and the guard, manager, and all 64 `InputLogicTest` tests pass.

### Reviews' checked-correct items — revalidated, no further changes

The dummy keyboard subtype remains in `method_dummy.xml`; legacy Whisper literals remain confined to preference/log migration and backup exclusions. Engine-use acquisition and deferred/direct release remain balanced across preload, session, cancellation, and release paths. Backup and device-transfer rules cover current and legacy model directories plus legacy logs on both external and internal roots. `RestorePath` rejects absolute paths, canonical traversal, and sibling-prefix escapes. Space selection retains its no-popup/cursor-swipe precondition, successful-step origin updates, and non-moved release picker. Onboarding migration still skips intro only through versionCode 10004 and leaves new installs in the flow. Focused restore, onboarding, log-export, manager, and pointer-tracker tests pass, and all three related XML files parse with the required exclusions.

### Final verification

All 239 unit tests pass. An initial combined run exposed order-dependent `DictationEngineUse` failures, so the engine-use and manager tests now reset that process-wide singleton before and after each test while retaining their acquire/release assertions. A later combined run passed all tests but the Gradle daemon was killed during lint; the kernel confirmed a cgroup OOM, and the leftover Kotlin daemon was stopped. `lintDebug` then passed separately with 0 errors, 107 existing warnings, 1 hint, and no `IconLauncherShape` entries. `assembleDebug` and `assembleRelease` passed separately with a 1536 MB Gradle heap and in-process Kotlin. The extracted provider workflow step passes against both 1.0.8 APKs; workflow YAML, `scripts/release.sh` syntax, and `git diff --check` also pass. The local 1.0.8 release is unsigned because no signing secrets are configured; no signed 1.0.8 artifact is claimed.

## 2026-12-22: System-color identity and community guardrails

### Context

CalmType needs a consistent identity in onboarding, About, store presentation, and launcher icons without giving up Material dynamic colors. Community growth also must not turn the focused HeliBoard fork into an unrelated general-purpose keyboard.

### Decision

- Use the supplied waveform-and-squares design as the CalmType logo. Compose presentation uses `MaterialTheme.colorScheme.primaryContainer` and `onPrimaryContainer`.
- Adaptive launcher resources have light/dark fallbacks and Android 12+ system-accent overrides. Android 13+ launchers can use the existing monochrome adaptive-icon layer for system-themed icons. Legacy PNGs remain static fallbacks because bitmaps cannot follow system colors.
- Significant contributions require prior scope discussion, focused pull requests, tests, and device verification where applicable. Upstream files change only for integration, unrelated upgrades and redesigns are rejected, and exceptions belong in this log. GitHub branch protection must enforce pull requests, successful CI, and owner review.
- Main F-Droid inclusion remains blocked until the vendored sherpa-onnx AAR is replaced by a source-built/Debian dependency or a compliant build flavor. Signing must be planned before submission so existing users are not silently forced into an incompatible update path.

### Consequences

Version 1.0.9 / versionCode 10009 carries the new identity. The new SVG source is separate from retained upstream artwork and license notices. No F-Droid submission is claimed.

### Verification

All 239 unit tests pass. `lintDebug` reports 0 errors, 107 existing warnings, and 1 hint; `assembleDebug` and `assembleRelease` pass separately. Launcher generation is byte-for-byte idempotent, both generated shapes were image-inspected, and `aapt2` verified version 10009 plus the adaptive/monochrome layers and all color configurations in the packaged APKs. Actual Material and launcher appearance still requires physical-device verification.

## 2026-12-24: Dictation audio continuity and explicit edit/selection behavior

### Context

Public 1.0.9 could lose the beginning of a phrase after a pause. Typing or deleting while the microphone stayed active could suppress the next partial or replace the manually edited composing word. The previous Issue #2.5 decision accepted edit-during-partial duplication as a limitation; the user has now explicitly chosen fresh-section behavior and safe selection replacement instead.

### Decision

- Split each recorder buffer into 40 ms / 640-sample decode chunks. An endpoint resets the decoder for the next chunk instead of discarding the unprocessed remainder of the current recorder buffer.
- Tag decoder callbacks with a text generation. Resetting text increments the generation; the decoder applies transcript and native-stream resets at the next chunk boundary, with a queued reset when idle. Remaining audio in the current buffer continues in the fresh generation, and stale callbacks cannot contaminate it.
- After typing, deletion, a batch edit, or an external cursor/selection change during recording, finish the visible provisional text and start a fresh dictation section at the cursor. The first fresh output finishes the manual composing region so the edited word is preserved.
- This supersedes the former Issue #2.5 accepted limitation. Selection partials are intentionally suppressed. Only a completed non-blank segment replaces the selection; cancelling before that segment preserves the original selected text. Selection made after recording starts follows the same rule.
- Keep the existing German language, 560 ms chunk, greedy decoding, endpoint, and two-thread defaults. Their accuracy/latency/CPU trade-offs require device benchmarks before change; no beam-search or larger-chunk default is claimed.

### Consequences

Version 1.0.10 / versionCode 10010 is a test candidate, not a published release. Selection replacement is intentionally destructive only for a completed segment. Actual recognition quality, latency, recorder behavior, and cancellation on a physical device remain unverified.

### Verification

The endpoint regression failed before the chunking fix and passes afterward. A mid-buffer reset regression also verifies that the remaining 640 samples are decoded after a native-stream/transcript reset and that only the fresh generation emits text. The complete suite passes: 248 tests, 0 failures, 0 errors, 0 skipped. `lintDebug` passes with 0 errors, 107 existing warnings, and 1 hint, with no issues in the changed review files. `assembleDebug` and `assembleRelease` pass separately with a 1536 MB Gradle heap and in-process Kotlin; `aapt2` verifies versionCode 10010 and versionName 1.0.10 in both APKs. The local release APK is unsigned, so no signed 1.0.10 artifact is claimed. Physical-device recognition, latency, selection/cancellation, and recorder behavior remain required.

## 2026-12-24: Typing uses a mic-style session pause

### Context

The 1.0.10 test candidate still repeated dictated fragments after backspace, space, and digit input. A code-level regression demonstrated that the previous `resetText()` path could finish and emit old buffered text. Independently resetting text on every key also created a second interaction model beside the microphone session lifecycle. The user chose a mic-style automatic stop/start and clarified that manual typing must not be followed by late dictated text.

### Decision

- Manual input during `RECORDING` synchronously invalidates the session generation, stops the recorder, and discards the transcriber without emitting a final segment. Only the already visible provisional text is committed. The manager enters `PAUSED`, and LatinIME rejects partial callbacks unless recording and final callbacks unless the session can emit text.
- Further input resets a 500 ms timer. Automatic resume uses the normal `startSession()` path. Manual mic start/cancel cancels the timer. Input during manual `FINALIZING` suppresses late output without automatic resume; input during loading cancels the pending start, and input during an automatic loading resume schedules a fresh pause.
- Selection changes count as manual input. The original selection remains unchanged during the pause; only a completed segment in a fresh active session may replace it, never a partial result.
- Remove the separate text generation, `resetText()`, and transcript reset. Session generation is the single stale-callback mechanism. Retain the independent 40 ms endpoint chunking fix.
- `PAUSED` is yellow; the existing green ready and red recording/finishing indicator semantics remain unchanged. The 500 ms interaction debounce is independent of the acoustic model chunk size. Chunk size is fixed in each ONNX export and is not a runtime slider variable.
- If the previous engine lease is still busy during automatic resume, retry while auto-paused. Actual model and microphone failures remain visible errors.

### Consequences

Version 1.0.11 / versionCode 10011 supersedes the distributed 1.0.10 test candidate; it is not a public release. Real `AudioRecord` stop/start behavior, rapid typing, selection handling, and vendor-HAL behavior still require physical-device verification.

### Verification

The complete suite passes: 252 tests, 0 failures, 0 errors, 0 skipped. Regressions cover backspace, space, digit input, late partial/final callbacks, selection before and during recording, manual finalizing, manual mic start/cancel, the 500 ms debounce, and retry while the engine lease is busy. `lintDebug` passes with 0 errors, 107 existing warnings, and 1 hint, with no issues in the changed review files. `assembleDebug` and `assembleRelease` pass separately with a 1536 MB Gradle heap and in-process Kotlin; `aapt2` verifies versionCode 10011 and versionName 1.0.11 in both APKs. The local release APK is unsigned, so no signed 1.0.11 artifact is claimed. Physical-device recognition, latency, and recorder restart behavior remain unverified.

## 2026-12-25: Reset the keyboard word composer at dictation session start

### Context

The 1.0.11 test candidate duplicated manually typed words after automatic resume. Typing `abcd`, waiting for resume, and pressing space produced `abcdabcd `. Typing individual letters with a resume between them repeatedly inserted the accumulated word prefix. The 500 ms session logic was not the direct cause: starting a recording finished the editor's composing region but left HeliBoard's internal `WordComposer` populated. The next key or separator therefore committed the whole internal word after the already committed visible copy.

### Decision

Call `InputLogic.finishInput()` when entering `RECORDING`, before the existing `RichInputConnection.finishComposingText()` call. This resets the internal word composer, last-composed-word state, pending input handler, and space state. The existing connection call remains as a second boundary for composing regions not owned by the word composer. The 500 ms debounce, recorder lifecycle, session generation, and selection rules are unchanged.

### Consequences

Version 1.0.12 / versionCode 10012 supersedes the distributed 1.0.11 test candidate; it is not a public release. Automatic capitalization and real editor/IME behavior still require physical-device verification.

### Verification

Both new regressions failed before the fix: the space case produced `abcdabcd ` instead of `abcd `, and the repeated-resume case produced the accumulated duplicate prefixes instead of `abcd`. Both pass afterward, including input-connection consistency checks. The complete suite passes: 254 tests, 0 failures, 0 errors, 0 skipped. `lintDebug` passes with 0 errors, 107 existing warnings, and 1 hint, with no issues in the changed review files. `assembleDebug` and `assembleRelease` pass separately; `aapt2` verifies versionCode 10012 and versionName 1.0.12 in both APKs. The local release APK is unsigned, so no signed 1.0.12 artifact is claimed here. Physical-device behavior remains unverified.

## 2026-12-25: Preserve native Nemotron punctuation across endpoints

### Context

Nemotron 3.5 provides punctuation and capitalization natively, including German, so a second punctuation model would add unnecessary complexity. Since sherpa-onnx 2.0.0, `OnlineRecognizer::GetResult` removes leading punctuation by default. Nemotron often emits a sentence-final mark only after the next sentence starts; an endpoint reset then turns that mark into leading punctuation in the next result, where it is discarded. Upstream issue #4361 and PR #4454 added the per-stream `keep_leading_punct` option in v2.0.4. CalmType uses that AAR version and its binary contains the option name, but the app did not enable it.

### Decision

Configure every Nemotron stream with `language` and `keep_leading_punct=1`. The option survives decoder resets and requires no additional model, download, or setting. When joining segments, attach leading sentence punctuation directly to the previous text instead of inserting a space before it. Misrecognized spoken-command variants remain a separate recognition issue and are not fuzzy-matched by this change.

### Consequences

Version 1.0.13 / versionCode 10013 is a test candidate, not a public release. Native punctuation quality and the exact behavior on the user's device still require physical verification.

### Verification

Three regressions failed before the fix: the stream option was absent and both segment tests produced `Satz .` instead of `Satz.`. All three pass afterward. The complete suite passes: 257 tests, 0 failures, 0 errors, 0 skipped. Signed CI verification is recorded in PR #6. Physical-device behavior remains unverified.
