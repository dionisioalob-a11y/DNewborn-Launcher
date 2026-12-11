# D'Newborn Launcher (Android)

A home-screen launcher for D'Newborn DBC members, built with Kotlin and Jetpack Compose.

## Get the APK

### Option A — Android Studio (on your computer)
1. Install Android Studio (Ladybug or newer).
2. **File › Open** and pick this `DNewbornLauncher` folder. Let Gradle sync finish. The first sync downloads tools and libraries, which takes a few minutes.
3. **Build › Build App Bundle(s) / APK(s) › Build APK(s)**.
4. Click **locate** in the popup. The file is `app/build/outputs/apk/debug/app-debug.apk`.

### Option B — GitHub builds it for you (no Android Studio needed)
1. Create a new GitHub repository and upload this folder's contents, including the hidden `.github` folder.
2. Open the **Actions** tab. The **Build APK** workflow runs on every push. You can also start it with **Run workflow**.
3. When it finishes, download **DNewborn-Launcher-apk** from the run's **Artifacts** section and unzip it.

## Install on a phone
1. Copy `app-debug.apk` to the phone, or download it there.
2. Open it. Allow **Install unknown apps** for your file manager or browser if Android asks.
3. Open **D'Newborn Launcher**. Go through the welcome steps, then tap **Open home app settings** and pick **D'Newborn Launcher**.
4. Press the Home button. To go back to the old home screen, change the default home app in **Settings › Apps › Default apps › Home app**.

## What's in it
- **Home screen**: live clock and date, the weekly practice widget with RSVP, next gig and roster widgets, corps apps, Corps folder, dock (Phone, Messages, Camera, Browser), notifications and launcher settings. The settings cover corps colors, icon shape, 4 or 5 columns, dark widgets, officer tools and the default home app.
- **App drawer**: the corps apps plus every app installed on the phone, with search. Tap an app to open it.
- **Screens**: Members, Practice, Gigs & parades, Booking, Music, Drill, Check-in, Metronome (with beeps), News, Trips, Calendar, the officer Post screen and Welcome / join.

## Placeholders and next steps
- Text in `[brackets]` marks a placeholder for your real details. Names in `Data.kt` are sample data.
- The data in `Data.kt` is fixed for now, and RSVPs are kept only on the phone. The next step is to move it to Firebase (Firestore and Cloud Messaging) so officers can post once and every member's launcher updates.
- The launcher settings are saved on the phone.
- `app-debug.apk` is fine for members to install directly. To publish it on Google Play, build a signed release under **Build › Generate Signed App Bundle / APK**.

## Main files
- `MainActivity.kt`: navigation, installed-apps list, opening apps
- `Launcher.kt`: home screen, app drawer, folder, settings, notifications
- `CorpsScreens.kt`: Members, Practice, Gigs, Booking
- `ToolScreens.kt`: Music, Drill, Check-in, Metronome, News, Trips, Calendar
- `SetupScreens.kt`: officer Post screen and Welcome / join
- `Data.kt`: sample data, sections, color presets, saved settings
- `Common.kt`: colors, racing type, checkered pattern and shared pieces
