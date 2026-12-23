# Jarvis v1
Say "Hey Jarvis" while the app is open, then speak.

Commands: "turn on the torch", "set a timer for 5 minutes", "set an alarm for 7 am",
"call 9876543210" (you press call), "open YouTube". Anything else goes to Gemini.

## Build
1. Create a **private** GitHub repository and upload these files, keeping the folders
   (including `.github`).
2. Open the Actions tab, run "Build APK", and download the `jarvis-apk` artifact.
3. Unzip it, open `app-debug.apk` on the phone and allow installing from that source.
4. Get a free key at https://aistudio.google.com/apikey and paste it into the app.
   Never put the key in the code.

Each cloud build is signed with a new debug key, so uninstall the old app before updating.

## Not in v1
Background listening, voice matching, sending messages.

## Licence
The wake-word models come from openWakeWord and are CC BY-NC-SA 4.0: non-commercial use only.
