# Firebase setup for J.A.R.V.I.S

The current v0.5.0 app uses local-only accounts. Cross-device account and routine sync requires a Firebase project. Do not put service-account credentials or private server keys in the Android app.

## Create the Firebase project

1. Open https://console.firebase.google.com/ and create a project.
2. Add an Android app using this exact package name: `com.balraj.jarvis`.
3. Enable **Authentication → Sign-in method → Email/Password**.
4. Create a **Cloud Firestore** database.
5. In Firestore Rules, publish the contents of `firebase/firestore.rules` from this repository.
6. Keep the Firebase Web API key and project ID available for the app's client configuration. A Firebase client API key is not a password; access must be protected by Authentication and Firestore Security Rules.

## Data model

J.A.R.V.I.S should store each user's profile and routines under:

```
users/{FirebaseAuthUID}
  profile:
    displayName
    email
    updatedAt
  routines:
    YYYY-MM-DD:
      tasks: [ ... ]
      updatedAt
```

The authenticated Firebase UID—not an email address or a locally supplied user ID—must determine the document path. Firestore rules must remain enabled.

## Important migration note

Existing v0.5.0 accounts and routines are stored only on the original phone. They cannot automatically appear in Firebase. After cloud sign-in is added, the app should offer an explicit one-time import of local routines after the user signs in. Do not silently overwrite newer cloud data with older local data.

## Status

This file and the security rules are setup preparation, not a claim that cloud sync is already active. The Android client still needs Firebase project configuration and Firebase Authentication/Firestore integration, followed by a successful multi-device test.
