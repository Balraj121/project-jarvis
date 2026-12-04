# J.A.R.V.I.S — Android rebuild

This branch contains an Android-first rebuild of J.A.R.V.I.S for Balraj's phone.

## Reference project

Feature reference: [AnubhavChaturvedi-GitHub/jarvis-ai-assistant](https://github.com/AnubhavChaturvedi-GitHub/jarvis-ai-assistant).

That upstream project is a Python desktop assistant. Its documented feature areas include speech recognition, text-to-speech, conversational memory, live web search, image generation, camera vision, desktop automation, WhatsApp automation, weather, and alarms/reminders. Its PyQt5 desktop interface and several Windows-oriented modules cannot run unchanged as an Android APK. This branch adapts the mobile-suitable experience instead of copying desktop-only code or claiming the desktop source was converted automatically.

The upstream repository's README displays an MIT badge while its checked-in LICENSE file contains GNU GPL v3 text. That discrepancy should be resolved with the upstream maintainer before redistributing any upstream source. No upstream Python source files are copied into this Android implementation.

## Android prototype features in this branch

- Dark, responsive Android interface with a continuously rotating blue globe/orb.
- Android default-assistant role request and ACTION_ASSIST handling; when Android invokes J.A.R.V.I.S as the assistant, it opens and starts voice input.
- Tap-to-speak speech input using the Android speech-recognition service available on the device.
- Android text-to-speech replies.
- Daily routine list and spoken day summary.
- Device-local routine storage plus optional Firebase Email/Password cloud accounts and Firestore sync for today and tomorrow.
- Timestamp-based routine conflict handling when multiple devices have different saved versions.
- An in-app incoming-call-style briefing when the user says or taps “Jarvis, call me”. This is not a real SIM/PSTN phone call.

## Current limitations

- The microphone is activated by tapping the control or when Android launches the app through its assistant action. Always-on wake-word listening is not enabled.
- The user must approve J.A.R.V.I.S in Android's default assistant role prompt; availability and invocation gestures depend on the phone manufacturer and Android version.
- A genuine incoming phone call requires a telephony/calling provider and is not simulated by the in-app briefing.
- The local J.A.R.V.I.S profile login remains device-local. Firebase cloud sign-in is a separate account used to synchronize routines.
- Firebase sync requires the user to create a Firebase project, enable Email/Password Authentication, create Firestore, and publish `firebase/firestore.rules`. See [FIREBASE_SETUP.md](FIREBASE_SETUP.md).
- Sync runs when the user signs in/connects; this release does not run continuous background sync. The cloud session is not persisted between app launches. Only today and tomorrow are synchronized.
- Desktop-only controls, WhatsApp automation, camera vision, web search, weather APIs, and image generation from the reference project are not yet ported into this Android prototype.
- Speech recognition availability and language depend on Android's installed speech services.
- This is an early prototype. Test it on the target Android phone before relying on it.

## Build

The GitHub Actions workflow builds a debug APK on pushes to `native-rebuild` and when manually dispatched. The artifact is named `JARVIS-Android-debug`.

For a local Android Studio build, open this repository and run the Gradle task:

```bash
gradle assembleDebug
```

The APK output is `app/build/outputs/apk/debug/app-debug.apk`.
