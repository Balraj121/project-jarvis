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
