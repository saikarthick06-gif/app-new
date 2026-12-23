# Hey Jarvis for Android

A small Android app prototype with on-device “Hey Jarvis” wake-word detection.

## What it currently does

- Uses the openWakeWord Android library and its built-in `HEY_JARVIS` model.
- Listens locally on the phone; wake-word inference does not require a cloud API key.
- Shows a notification when the phrase is detected.
- Lets you tap **Speak to Jarvis** to use Android's available speech-recognition service.

This is a starter prototype, not a full conversational assistant yet. It does not execute phone commands or connect to Gemini/ChatGPT/VisionSynth.

## Build

The GitHub Actions workflow builds a debug APK. Open the repository's **Actions** tab, select **Build Hey Jarvis APK**, open the successful run, and download the `hey-jarvis-debug-apk` artifact.

For a local build, use JDK 17, Android SDK platform 35, and Gradle 8.9:

```sh
gradle assembleDebug
```

The APK is created at `app/build/outputs/apk/debug/app-debug.apk`.

## Install and start

1. Install the downloaded debug APK on your Android phone. Android may ask you to allow installation from the browser or file manager you used.
2. Open **Hey Jarvis** and grant microphone permission. Allow notifications too, so the listener status is visible.
3. Tap **Start listening** while the app is open.
4. Keep the ongoing listener notification visible. Say **Hey Jarvis**.
5. When detected, tap the notification, then tap **Speak to Jarvis** to dictate a request.

## Android background limits

Android requires microphone foreground-service permissions and user-visible operation. The listener is started from the open app and displays an ongoing notification. Android and Samsung battery/background policies may still stop it; this prototype does not promise uninterrupted always-on listening or launch speech recognition automatically from the background.

## Wake-word model licensing

The library source is Apache-2.0. Its bundled pre-trained wake-word models are licensed CC BY-NC-SA 4.0, which restricts commercial use. Review the upstream license before distributing or using the bundled model commercially.

Upstream project: https://github.com/msnilsen/openwakeword-android
