# CycleApp 🌸

A private, offline period tracker for Android, built with Kotlin and Jetpack Compose.
No account, no ads, no internet access. Your data never leaves your phone.

## Features

- **Cycle ring** showing your current cycle day and a countdown to your next period
- **Predictions** for upcoming periods and the fertile window, based on your own average cycle
- **Calendar** with tap-to-log; heavier flow shows as darker days
- **Flow levels** (light, medium, heavy), **symptoms** and **notes** for each day
- **Symptom history** chart for the last 30, 90 or 365 days
- **Reminders** a set number of days before your predicted period
- **Home-screen widget** with the current cycle day and days until your next period
- **PIN lock** (4 digits) that also hides the app in screenshots and the recent-apps view
- **CSV export** of everything you've logged

## Install

### Download the APK
1. Open the [Releases](../../releases) page of this repository.
2. Download the latest `Cycle-v1.0.apk` on your Android phone.
3. Tap the file to install. If asked, allow installs from your browser or Files app.
   Play Protect may warn that the app is unrecognized, since it isn't from the Play Store.

Requires Android 8.0 (API 26) or newer.

### Build from source
1. Install [Android Studio](https://developer.android.com/studio) (JDK 17 or newer).
2. Clone this repository and open the folder in Android Studio.
3. Wait for Gradle to sync.
4. Press **Run** to start it on an emulator or a connected phone, or choose
   **Build → Build APK(s)** to create an installable file.

## Project structure

```
app/src/main/java/com/example/cycle/
├── MainActivity.kt   UI (Compose): ring, calendar, day editor, chart, settings, PIN screen
├── Data.kt           data model, storage, prediction logic, CSV export, PIN hashing
├── Reminder.kt       daily background check and notification (WorkManager)
└── Widget.kt         home-screen widget
```

## Privacy

- All data is stored locally on the device. The app has no internet permission.
- Android backup is turned off for this app.
- The PIN is stored as a salted hash. It is a privacy lock, not strong security.
- The home-screen widget shows your cycle day and countdown to anyone who can see your home screen.

## Disclaimer

Predictions are estimates based on the cycles you log. This app is not medical advice
and must not be used as a method of birth control.

## License

Add a license of your choice (for example MIT) as a `LICENSE` file.
