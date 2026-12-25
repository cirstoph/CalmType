# CalmType

![CalmType logo](art/calmtype_logo.svg)

CalmType is a focused HeliBoard keyboard with private, on-device dictation. Nemotron 3.5 Streaming runs locally through sherpa-onnx—no cloud transcription, accounts, ads, or telemetry.

## Setup

1. For normal use, download the latest signed APK and its SHA-256 file from **[GitHub Releases](https://github.com/cirstoph/CalmType/releases/latest)**, then open the APK to install it. CI artifacts are for testing; `CalmType-debug` is not update-compatible with public releases.
2. Enable **CalmType** in Android’s keyboard settings and select it as the current keyboard.
3. Follow the onboarding to choose language and layout, an optional second language for multilingual suggestions, microphone access, and the **Nemotron 3.5 Streaming** download (about 682 MB, once; Wi-Fi recommended). You can skip the download and use **Settings → Dictation** later. Dictation language is configured separately.
4. Tap the mic to start or stop dictation, or hold it while speaking.

Provisional text appears at the cursor while speaking. Manual input immediately pauses dictation and blocks late partial and final results, so typing never gets dictated text appended. The visible provisional text remains. After 500 ms without further input, a new recording starts at the cursor. Selection changes also pause dictation. Partial results never replace a selection; a completed segment in the active session can replace it, while cancelling preserves the original selected text. Interrupted model downloads resume automatically. Recording stops after three minutes.

**Mic indicator:** yellow = model unavailable/loading or typing pause, green = ready, red = listening or finishing the current stream.

**Punctuation:** Nemotron provides punctuation and capitalization natively. CalmType preserves sentence-final marks across endpoint resets and attaches them to the previous segment. Recognition quality depends on audio and model; spoken commands must be recognized as the exact command words.

**Dictation language:** choose Auto, the current keyboard language, or a fixed locale. 32 locales are ready to use; 8 adaptation-ready locales are shown but disabled because they require model fine-tuning. If the keyboard locale is unavailable, Auto is used.

UI text follows the Android system language. The initial German QWERTZ keyboard and German dictation defaults are independent of that UI language; keyboard language/layout is chosen during onboarding, and both can be changed in Settings.

## Updates

Public releases are published on **[GitHub Releases](https://github.com/cirstoph/CalmType/releases)**. Watch the repository for new releases; automatic update checks are not included. CI artifacts are temporary build outputs, not the public release channel, and CalmType is not currently distributed through F-Droid.

Android updates require the same `applicationId`, the same signing certificate, and a higher `versionCode`. Always install a public release APK signed with the same upload key as your existing installation. Android cannot install unsigned APKs. Switching between `.debug` and release or changing keys requires a one-time uninstall, so back up first. Opening a newer signed APK offers the update.

## Privacy

Audio and transcription stay on the device. `INTERNET` is used only for the pinned Hugging Face model download; downloaded files are SHA-256 verified. Android cloud backups and device transfers exclude model files and legacy debug logs, but include settings. CalmType does not intentionally log dictated text. Manual backups and exported logs can contain personal data; review them before sharing.

## Build and test

Requirements: JDK 21, Android SDK 35, NDK `28.0.13004108`.

```bash
./gradlew testRunTestsUnitTest lintDebug assembleDebug assembleRelease --stacktrace
```

APKs are written to `app/build/outputs/apk/debug/` and `app/build/outputs/apk/release/`. CI runs the same command and uploads `CalmType-debug` for testing; it uploads `CalmType-release-signed` only when all signing secrets are configured. These workflow artifacts are temporary and are not the public release channel. An unsigned local release APK is a build output only and cannot be installed.

## Contributing

CalmType intentionally remains a small, local-only HeliBoard fork. See [CONTRIBUTING.md](CONTRIBUTING.md) for build and test requirements, community guidelines, upstream-scope rules, and the current F-Droid dependency blocker.

## License and credits

CalmType is **GPL-3.0** and based on [WhisperBoard](https://github.com/david-digitis/WhisperBoard) and [HeliBoard](https://github.com/Helium314/HeliBoard). See [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md) for upstream, sherpa-onnx, and Nemotron notices. Nemotron 3.5 ASR Streaming is provided by NVIDIA under **OpenMDW-1.1**.
