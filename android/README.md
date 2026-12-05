# Jarvis Android

Native Android starter app for the Jarvis assistant.

## Build
Open this folder in Android Studio, or run:
`gradle :app:assembleDebug`

APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Voice
Tap the microphone button and say "Hey Jarvis" followed by a command. Android's speech recognizer is opened visibly by the user. This first version does not record continuously or listen while the phone is locked.

## Current commands
- Open YouTube
- Open Google / Search …
- Open WhatsApp
- Tell me the time or date
- Introduce yourself

This is a native Android adaptation; it does not execute macOS-only Python or system-control features from the original Maya repository.


Voice activation: open Jarvis, enable the Voice activation switch, grant microphone permission, then say “Hey Jarvis”. Listening remains active only while the app is in the foreground; it stops when you leave the app.

## Background wake phrase

Enable the “Listen for Hey Jarvis” switch while Jarvis is open and grant microphone permission. Android starts a microphone foreground service with an ongoing notification. The service is designed to continue while the screen is locked and when the activity is swiped away from Recents.

This is not guaranteed on every device: Android speech-recognition providers may stop long-running sessions, and battery management can terminate services. Do not force-stop Jarvis. On Vivo/Funtouch OS, allow background activity and set battery use for Jarvis to unrestricted / don't optimize if those settings are available. The persistent notification is intentional so the microphone use is visible.

The service cannot automatically start microphone listening after a reboot or after the user force-stops the app. Android restricts microphone foreground-service starts from the background. The app must be opened and voice activation enabled again. The current implementation uses Android's speech-recognition provider, so it may need network connectivity and is not a dedicated offline wake-word engine.
