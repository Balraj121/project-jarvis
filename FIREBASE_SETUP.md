# Firebase cloud sync setup for J.A.R.V.I.S v0.6.0

The Android app now includes Firebase email/password account creation and sign-in plus Firestore routine synchronization. You must create/configure the Firebase project once before using cloud sync. J.A.R.V.I.S cannot create a project inside your Google account for you.

## 1. Create and configure Firebase

1. Open https://console.firebase.google.com/ and create a Firebase project.
2. In **Project settings → General → Your apps**, register an Android app with package name `com.balraj.jarvis`.
3. In **Project settings → General → Your project → Web API Key**, copy the Web API key.
4. Copy the **Project ID** shown in Project settings.
5. Open **Authentication → Sign-in method** and enable **Email/Password**.
6. Open **Firestore Database** and create a database.
7. Open Firestore **Rules**, replace the rules with the contents of `firebase/firestore.rules`, and publish them.
8. In Google Cloud Console for the same project, make sure the **Identity Toolkit API** and **Cloud Firestore API** are enabled if Firebase has not enabled them automatically.

Do not create or download a service-account key. Do not put private server credentials in the Android app or GitHub.

## 2. Connect from J.A.R.V.I.S

1. Install J.A.R.V.I.S v0.6.0.
2. Sign in to the existing on-device J.A.R.V.I.S profile.
3. Tap **CLOUD ACCOUNT / SYNC**.
4. Enter the Firebase Web API key, Project ID, email, and password.
5. Tap **CREATE ACCOUNT** for the first cloud account, or **SIGN IN** on another device using the same Firebase account.

The password is sent to Firebase Authentication over HTTPS and is not stored by J.A.R.V.I.S. The Firebase API key and Project ID are saved on the device as client configuration; they are not service-account secrets.

## 3. What synchronizes

- Today's and tomorrow's routine task lists are stored as separate documents at `users/{FirebaseAuthUID}/routines/{YYYY-MM-DD}`.
- Firestore security rules restrict each account to its own UID path.
- When both devices have changes, the app compares the saved update timestamps and keeps the newer routine.
- On a device with no local copy, the cloud routine is downloaded.

## Important limitations

- The existing J.A.R.V.I.S local profile login is still device-local. Firebase cloud sign-in is a separate account used for routine sync; this release does not convert or migrate old local passwords into Firebase accounts.
- Routine sync runs when you connect/sign in. It is not a continuous background sync service.
- The Firebase sign-in session is held in memory for the current app process; sign in again after restarting the app.
- Only today and tomorrow are synchronized by this initial implementation.
- A successful build does not prove your Firebase project is configured correctly. Test account creation on one device and sign-in on a second device after publishing the rules.

If the Firebase project belongs to a family-managed Google account, have a parent/guardian help with account and project setup where required by Google's age and account policies.
