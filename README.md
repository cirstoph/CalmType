# CalmType

CalmType is a focused HeliBoard keyboard with private, on-device dictation. Nemotron 3.5 Streaming runs locally through sherpa-onnx—no cloud transcription, accounts, ads, or telemetry.

## Setup

1. Install the debug APK from the latest successful **CalmType CI** run (`CalmType-debug` artifact).
2. Enable **CalmType** in Android’s keyboard settings and select it as the current keyboard.
3. Follow the onboarding to choose language and layout, an optional second language for multilingual suggestions, microphone access, and the **Nemotron 3.5 Streaming** download (about 682 MB, once; Wi-Fi recommended). You can skip the download and use **Settings → Dictation** later. Dictation language is configured separately.
4. Tap the mic to start or stop dictation, or hold it while speaking.

Provisional text appears at the cursor while speaking. You can type between phrases; CalmType protects your edits and resumes at the cursor. Interrupted model downloads resume automatically. Recording stops after three minutes.

**Mic indicator:** yellow = model unavailable or loading, green = ready, red = listening or finishing the current stream.

## Privacy

Audio and transcription stay on the device. `INTERNET` is used only for the pinned Hugging Face model download; downloaded files are SHA-256 verified. Android cloud backups and device transfers exclude model files and legacy debug logs, but include settings. CalmType does not intentionally log dictated text. Manual backups and exported logs can contain personal data; review them before sharing.

## Build and test

Requirements: JDK 21, Android SDK 35, NDK `28.0.13004108`.

```bash
./gradlew testRunTestsUnitTest lintDebug assembleDebug assembleRelease --stacktrace
```

APKs are written to `app/build/outputs/apk/debug/` and `app/build/outputs/apk/release/`. CI runs the same command and uploads the `CalmType-debug` artifact.

## License and credits

CalmType is **GPL-3.0** and based on [WhisperBoard](https://github.com/david-digitis/WhisperBoard) and [HeliBoard](https://github.com/Helium314/HeliBoard). See [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md) for upstream, sherpa-onnx, and Nemotron notices. Nemotron 3.5 ASR Streaming is provided by NVIDIA under **OpenMDW-1.1**.
