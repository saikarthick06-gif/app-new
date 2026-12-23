# JARVIS Hybrid AI — DeVA-inspired architecture

This project uses public DeVA documentation as an architectural reference only. No DeVA source code or assets are copied. The DeVA repository has a Personal Use License; review its terms before using any of its code or assets.

## Architecture

- **Ears:** existing Hey Jarvis wake detector and Android speech recognition.
- **Brain:** existing Gemini primary and Groq fallback, with bounded network timeouts.
- **Memory:** existing private on-device conversation history.
- **Eyes:** native Android AccessibilityService, enabled explicitly by the user.
- **Hands:** future allow-listed actions with visible progress and confirmation gates for sensitive operations.

## Implemented in this branch — phase 1

- Registers a JARVIS AccessibilityService.
- Adds a button that opens Android Accessibility settings.
- Adds read-only current-screen text inspection.
- Skips password fields and does not persist screen contents.
- Supports the spoken request "what is on my screen".
- Does not yet perform taps, swipes, typing, message sending, or background wake-word listening.

## Build and test

GitHub Actions workflow: `.github/workflows/build-jarvis-v1.yml`.
Build success proves compilation only. Install and test on the target Samsung device before enabling broader automation.

## Privacy and safety

Accessibility access is powerful. Enable it only if you accept that JARVIS can inspect visible app content when explicitly requested. The current implementation does not store screen text and deliberately exposes no tap, typing, or gesture operations.

## Existing limitations

- Hey Jarvis listening currently requires the app to remain in the foreground.
- Gemini and Groq free tiers have quotas and outages.
- The optional local LLM must be separately imported and has not yet been device-validated.
- Structured AI action planning, confirmation UI, foreground wake-word service, and safe UI action execution are future phases.
