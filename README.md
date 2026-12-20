# CalmType

CalmType is a focused HeliBoard keyboard with private, on-device dictation. Nemotron 3.5 Streaming runs locally through sherpa-onnx—no cloud transcription, accounts, ads, or telemetry.

## Setup

1. Install the debug APK from the latest successful **CalmType CI** run (`CalmType-debug` artifact).
2. Enable **CalmType** in Android’s keyboard settings and select it as the current keyboard.
3. Open **CalmType Settings → Dictation** and download **Nemotron 3.5 Streaming** (about 682 MB, once; Wi-Fi recommended).
4. Tap the mic to start or stop dictation, or hold it while speaking.

Provisional text appears at the cursor while speaking. You can type between phrases; CalmType protects your edits and resumes at the cursor. Interrupted model downloads resume automatically. Recording stops after three minutes.

**Mic indicator:** green = ready, red = listening, amber = finishing the current stream, neutral = model unavailable.

## Privacy

Audio and transcription stay on the device. `INTERNET` is used only for the pinned Hugging Face model download. Diagnostic logs contain durations and sizes, never dictated text. Manual backups and exported logs can contain personal data; review them before sharing.

## Build and test

Requirements: JDK 21, Android SDK 35, NDK `28.0.13004108`.

```bash
./gradlew testRunTestsUnitTest assembleDebug --stacktrace
```

The APK is written to `app/build/outputs/apk/debug/`. CI runs the same command and uploads the `CalmType-debug` artifact.

## License and credits

CalmType is **GPL-3.0** and based on [WhisperBoard](https://github.com/david-digitis/WhisperBoard) and [HeliBoard](https://github.com/Helium314/HeliBoard). See [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md) for upstream, sherpa-onnx, and Nemotron notices. Nemotron 3.5 ASR Streaming is provided by NVIDIA under **OpenMDW-1.1**.
