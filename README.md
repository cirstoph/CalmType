# CalmType

CalmType is a simple Android keyboard with continuous, private, on-device dictation. It combines a HeliBoard keyboard with a local Parakeet Ultra speech model—no cloud transcription, accounts, ads, or telemetry.

## Dictation

- Tap the mic to start and tap again to stop, or hold it while speaking.
- Speech segments are transcribed and committed continuously; the current phrase appears as provisional text at the cursor.
- You can keep typing between phrases. CalmType preserves your edits and resumes dictation at the cursor.
- Spoken punctuation, filler removal, and optional word replacements are available in the dictation settings.
- Interrupted model downloads resume from the existing partial file; incomplete models are rejected.
- German is the default dictation language. Auto-detect supports 25 languages.

### Mic indicator

| Color | Meaning |
|---|---|
| Green | Model loaded and ready |
| Red | Listening and continuously transcribing |
| Amber | Finishing already queued transcription after you stop |
| Neutral | Model not loaded; download it in Settings → Dictation |

## First setup

1. Install the debug APK from the latest successful **CalmType CI** run: open the run, download the `CalmType-debug` artifact, and install the APK.
2. Enable **CalmType** under Android’s keyboard settings and select it as the current keyboard.
3. Open **CalmType Settings → Dictation** and download **Parakeet Ultra** (about 670 MB, once; Wi-Fi recommended).
4. Return to any text field and tap the mic. The indicator turns green when the model is loaded and red while listening.

The model is cached while the CalmType process is alive. There is no permanent notification or background keep-alive service. Recording stops automatically after three minutes.

## Privacy

- Dictation audio and transcription run on-device.
- `INTERNET` is used only to download the speech model from Hugging Face. There are no cloud engines, API keys, analytics, or crash telemetry.
- Diagnostic logs record durations and sizes, never dictated text.
- CalmType does not register as another keyboard’s voice IME; dictation happens inside CalmType only.

## Build and test

Requirements: JDK 21, Android SDK 35, NDK `28.0.13004108`.

```bash
./gradlew testRunTestsUnitTest assembleDebug --stacktrace
```

The debug APK is written to `app/build/outputs/apk/debug/`. CI runs the same tests and build on every push and pull request and uploads the `CalmType-debug` artifact.

## Distribution

Use GitHub Releases, the CI artifacts, or Obtainium. IzzyOnDroid can distribute developer-built releases. F-Droid main is not currently possible because `app/libs/sherpa-onnx-2.0.4.aar` is a prebuilt binary; a reproducible sherpa-onnx source build is required first. The in-app updater has intentionally been removed.

## License and credits

CalmType is distributed under **GPL-3.0**. It is a focused fork of [WhisperBoard](https://github.com/david-digitis/WhisperBoard), which is based on [HeliBoard](https://github.com/Helium314/HeliBoard). Upstream history and license files are preserved.

- Keyboard: HeliBoard / AOSP LatinIME
- Dictation integration: WhisperBoard
- Speech model: NVIDIA Parakeet TDT 0.6B v3, post-trained by Moondream (CC-BY-4.0)
- Runtime: sherpa-onnx (Apache-2.0)
- Voice activity detection: Silero VAD (MIT)

Project repository: <https://github.com/cirstoph/CalmType>
