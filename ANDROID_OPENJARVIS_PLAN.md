# OpenJarvis-inspired Android adaptation

This branch adapts selected OpenJarvis design principles to the existing Android app. It does not embed or claim to run the desktop OpenJarvis Python framework on Android.

## Current first step

- Route ordinary chat to the imported on-device LiteRT-LM model first.
- Use Gemini/Groq only when the local model is missing or returns an error.
- Keep conversation memory in app-private local storage.
- Keep Android actions in the native command layer, with explicit platform permissions.

## Important platform boundary

The upstream OpenJarvis installer targets macOS, Linux, WSL2, and Windows; its desktop/browser UI is not an Android APK. Android needs native Kotlin components and Android APIs.

## Remaining engineering work

- Move wake-word listening into a properly declared foreground microphone service with a persistent notification and user-controlled start/stop.
- Replace the current single-screen UI with a clear voice-assistant state and settings screen.
- Add a capability/permission registry for phone actions; confirm sensitive actions before execution.
- Add model compatibility checks, load/unload controls, and device-memory safeguards.
- Build and test on a physical Samsung Android 17 device. CI compilation alone does not prove microphone, wake-word, or background-service behavior.
