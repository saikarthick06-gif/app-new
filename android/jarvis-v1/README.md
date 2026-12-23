# JARVIS Hybrid AI (Android)

Hybrid voice assistant for personal Android use. Current branch: `jarvis-v1`.

## Current features in this development build

- On-device wake-word detector ("Hey Jarvis") while the app is open.
- Android speech recognition and text-to-speech.
- Gemini and Groq cloud-provider integration with bounded retry on transient errors.
- Local command handlers for torch, alarms, timers, dialing (opens the dialer for confirmation), and launching apps.
- Private conversation history stored locally in app preferences.
- Optional on-device LLM via Google's LiteRT-LM runtime.

## Install an offline model

1. Open the Jarvis app and tap **Get free offline model**.
2. On Hugging Face, download `Qwen3-0.6B.litertlm` from the `litert-community/Qwen3-0.6B` repository (about 586 MB). This model is Apache-2.0.
3. Return to Jarvis and tap **Import downloaded .litertlm model**.
4. Select the downloaded `.litertlm` file and wait for the import and initialization to finish.
5. The local model is stored privately inside the app. It can answer without internet once installed.

The model page documents the LiteRT-LM format, compatibility, and alternatives. The app currently uses the CPU backend for broad device compatibility. Performance varies by device and thermal state.

## Cloud providers

- Gemini: optional primary cloud provider (free-tier limits apply).
- Groq: optional independent backup provider (free-tier limits apply).
- Do not share API keys. Keys are stored in the app's private preferences.

## Privacy and safety

- Recent conversation context is stored locally on the phone. Use **Clear Jarvis memory** to erase it.
- Cloud questions are sent to whichever cloud provider is configured when local AI is not installed or unavailable.
- Phone actions are limited to explicit app-side handlers. Sensitive actions such as placing a call require user confirmation in the Android dialer.
- This is not yet unrestricted device control.

## Current limitations / next development steps

- Wake phrase listening currently requires Jarvis to remain open in the foreground.
- The offline model must be downloaded separately by the user; it is not bundled in the APK.
- General UI automation via AccessibilityService, foreground-service wake listening, more Android intents, robust structured tool planning, and per-action confirmation are still to be implemented and tested.
- Free AI services have quotas and can be unavailable; no design can guarantee uninterrupted cloud availability.

## Build

GitHub Actions workflow: `.github/workflows/build-jarvis-v1.yml`.
The artifact name is `jarvis-hybrid-apk`.

## Licence

The Qwen3-0.6B LiteRT model is Apache-2.0. The existing openWakeWord model assets have their own CC BY-NC-SA 4.0 terms; review these before any commercial distribution.
