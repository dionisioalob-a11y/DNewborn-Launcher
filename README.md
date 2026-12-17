# D'Newborn Launcher (Android)

A home-screen launcher for D'Newborn DBC members, built with Kotlin and Jetpack Compose. Corps data (members, practices, gigs, RSVPs, news, booking requests) lives online in Firebase (Firestore), so officers post once and every member's launcher updates.

The first time, do the three parts below in order: create the signing key, set up Firebase, then build the members' APK. After that, only "Build the members' APK" is needed for each new version.

You need: Android Studio (Ladybug or newer, with its JDK 17), Node.js 24 (for the Firebase command line), and a Google account that will own the corps' Firebase project.

## Create the signing key (once)

Every members' APK must be signed with the same key. Google sign-in only works for APKs whose key is registered in Firebase, and Android only installs an update over an app signed with the same key.

1. Open a terminal in this `DNewbornLauncher` folder. `keytool` comes with Android Studio: on Windows it is `"C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe"` if it is not on your PATH.
2. Run:
   ```
   keytool -genkeypair -v -keystore dnewborn-release.jks -alias dnewborn -keyalg RSA -keysize 2048 -validity 10000
   ```
   Pick a strong password and answer the questions (your name and the corps name are fine). This makes `dnewborn-release.jks` in this folder.
3. Create a file named `keystore.properties` in this same folder (next to `settings.gradle.kts`) with exactly these four lines, using your own passwords:
   ```
   storeFile=dnewborn-release.jks
   storePassword=your-keystore-password
   keyAlias=dnewborn
   keyPassword=your-key-password
   ```
   `storeFile` is read relative to this folder. If you used the same password for both questions in step 2, both password lines are the same.
4. Read the key's SHA-1 for Firebase:
   ```
   keytool -list -v -keystore dnewborn-release.jks -alias dnewborn
   ```
   Copy the line that starts with `SHA1:` (for example `SHA1: 12:AB:...`).
5. **Back up the key now.** Copy `dnewborn-release.jks` and `keystore.properties` (or the passwords) to a safe place off this computer, such as a USB drive kept by an officer and a password manager. If the key is lost, you can't build updates for the app members already have: every member would have to uninstall and install a new app signed with a new key, and you would have to register the new SHA-1 in Firebase.

**Never commit or share** `dnewborn-release.jks`, `keystore.properties` or `app/google-services.json`. They are listed in `.gitignore` so git skips them; keep it that way.

## One-time Firebase setup

Everything here fits Firebase's free Spark plan. Nothing needs the paid Blaze plan.

1. Go to https://console.firebase.google.com and **Create a project** (for example "dnewborn-launcher"). Google Analytics is not needed. The project stays on the free Spark plan. Note the **Project ID** shown under the project name (Project settings › General); you need it in step 4.
2. In the project, **Add app › Android**. Package name: `com.dnewborn.launcher`. Paste the release key's SHA-1 from "Create the signing key" step 4 under **Debug signing certificate SHA-1** (the field name doesn't matter), then finish. Adding the debug key's SHA-1 is optional: debug builds talk to the local emulators (see "Testing locally"), not to this project. To add more fingerprints later: Project settings › Your apps › **Add fingerprint**.
3. **Build › Authentication › Get started**, then **Sign-in method › Google › Enable**, pick a support email and **Save**.
4. **Build › Firestore Database › Create database**. Pick a location near the Philippines (for example `asia-southeast1`), start in **production mode**. Then deploy this repo's security rules and indexes from a terminal:
   ```
   cd firestore-tests
   npm install
   npx firebase login
   npx firebase deploy --only firestore --project <your-project-id>
   ```
   Replace `<your-project-id>` with the Project ID from step 1. (Without `--project` the command uses `demo-dnewborn` from `.firebaserc`, which is the local test project. You can instead put your Project ID in `.firebaserc` once.) Deploy again the same way whenever `firestore.rules` changes.
5. Project settings › Your apps › **google-services.json** › download it, and put it at `app/google-services.json` (inside the `app` folder, next to `build.gradle.kts`). The release build needs it; it is git-ignored.
6. Build the APK (next section), install it on your own phone and sign in with Google. You'll see "Waiting for an officer to approve you". In the console, open **Firestore Database › users ›** your document (the one with your email) and set `status` to `approved`, `officer` to `true` and add a field `leader` set to `true` (both booleans). You can also set `role` to `Band leader`. Your launcher updates within seconds: you are now the band leader. From then on, officers approve and remove members in the app, on the **Members** screen, and only the band leader makes, demotes or removes officers. The band leader can't be changed in the app: to hand over, set `leader` to `true` on the new band leader's document and to `false` on your own, in the console.

## Build the members' APK

Needs `dnewborn-release.jks`, `keystore.properties` and `app/google-services.json` in place (see above).

1. Open a terminal (Git Bash, or PowerShell/Command Prompt) in this `DNewbornLauncher` folder.
2. Run `./gradlew assembleRelease` (in Command Prompt or PowerShell: `gradlew.bat assembleRelease`). The first build downloads tools and libraries, which takes a few minutes.
3. The APK is `app/build/outputs/apk/release/app-release.apk`. If you see `app-release-unsigned.apk` instead, `keystore.properties` wasn't found: check its name and that it is in this folder.
4. For the next version, raise `versionCode` (and `versionName`) in `app/build.gradle.kts` first, then build again. Members install it over the old one.

Opening the folder in Android Studio (**File › Open**) also works for editing and running; the APK for members should always be the release build above.

## Install on a phone
1. Copy `app-release.apk` to the phone, or download it there.
2. Open it. Allow **Install unknown apps** for your file manager or browser if Android asks. Anyone who installed an older test build (`app-debug.apk`) must uninstall it first, once.
3. Open **D'Newborn Launcher**. Go through the welcome steps (sign in with Google, pick your section), then tap **Open home app settings** and pick **D'Newborn Launcher**.
4. Press the Home button. To go back to the old home screen, change the default home app in **Settings › Apps › Default apps › Home app**.

New members see "Waiting for an officer to approve you" until an officer approves them on the Members screen. The clock, app drawer, dock and apps always work, even signed out or offline.

## Testing locally

Debug builds (`./gradlew assembleDebug`, or Run in Android Studio) never touch the real Firebase project. They use the Firebase Emulator Suite on this computer (project `demo-dnewborn`), reached from the Android emulator at `10.0.2.2`. So debug builds work only in the Android emulator, not on a real phone.

1. Start the Firebase emulators (needs Node.js 24 and JDK 17; leave the window open):
   ```
   cd firestore-tests
   npm install
   npm run emulators
   ```
   Firestore runs on port 8080, Auth on 9099, and the Emulator UI at http://localhost:4000, where you can see and edit the data.
2. Install the debug build on an Android emulator. In the welcome flow's **JOIN THE CORPS** step, debug builds show **Sign in as test band leader** (`leader@test.dnb`), **Sign in as test officer** (`officer@test.dnb`) and **Sign in as test member** (`member@test.dnb`) instead of Google sign-in. All use the password `test1234` and are created on first use.
3. After signing in once as the test band leader and once as the test officer, make them approved officers (the first one also the band leader):
   ```
   cd firestore-tests
   npm run seed
   ```
   (Same as `node seed.js`; an account not signed in yet is skipped.) Either one can then approve the test member on the Members screen; only the test band leader can make them an officer. Sign out in launcher settings to switch accounts.
4. Security rules tests: stop `npm run emulators` first (the tests start their own Firestore emulator on port 8080), then run `npm test` in `firestore-tests`.
5. Unit tests: `./gradlew testDebugUnitTest`.

## What's in it
- **Home screen**: live clock and date, the next-practice widget with RSVP, next gig and roster widgets, corps apps, Corps folder, dock (Phone, Messages, Camera, Browser), the notifications bell (news, practices and gigs posted since you last opened it) and launcher settings.
- **New-post notifications** (approved members): the phone checks for new news, practices and gigs about every 15 minutes in the background and shows a notification; Android may check less often to save battery. There is no server, so this stays on the free plan: each check reads one small record (`meta/lastPost`, which every post updates) and fetches the posts only when it changed. Your own posts and anything already seen in the bell aren't announced. Android 13+ asks once for permission; after that, members turn it on or off in the phone's app settings. Only posts made with version 1.0.9 or newer update `meta/lastPost`, so officers should update first. The settings cover corps colors, icon shape, 4 or 5 columns, dark widgets, officer tools (officers only), sign out and the default home app.
- **App drawer**: the corps apps plus every app installed on the phone, with search. Tap an app to open it.
- **Online corps screens** (approved members only): Members (officers approve and remove members; the band leader also makes, demotes and removes officers), Practice, Gigs & parades, Booking (members send requests; officers accept or decline), News and Calendar. Officers post, edit and delete practices, gigs and news on the Post screen. RSVPs and booking requests reach the officers. Firestore keeps a copy on the phone, so these screens still show the last data offline, and changes sync when the phone is back online.
- **Check-in** (approved members only): officers pick a practice or gig from today or earlier and mark each member Here, Late or Absent; one button marks everyone left as absent. Members see only their own marks, with their streak, this year's attendance and late count. A practice or gig without a mark doesn't count for or against a member. Deleting a practice or gig deletes its attendance.
- **Open to everyone** (no sign-in needed, nothing online): Music, Drill, Metronome (with beeps), Trips and the Welcome flow.
- **Who sees what** is enforced by the rules in `firestore.rules`: only approved members read corps data; only officers post, approve, remove members, accept or decline; only the band leader makes, demotes or removes officers.

## Placeholders and next steps
- Text in `[brackets]` marks a placeholder for your real details: the music list in `Data.kt`, drill sets in `ToolScreens.kt`, and the Trips screen (times, seat, bus).
- The launcher settings (colors, icon shape, columns, dark widgets) are saved on the phone only.
- Possible next steps: instant notifications (needs Cloud Functions, so the paid Blaze plan), and Music, Drill and Trips content posted by officers.

## Main files
- `MainActivity.kt`: navigation, sign-in gate, installed-apps list, opening apps
- `Launcher.kt`: home screen, app drawer, folder, settings, notifications
- `CorpsScreens.kt`: Members, Practice, Gigs, Booking
- `ToolScreens.kt`: Music, Drill, Check-in, Metronome, News, Trips, Calendar
- `SetupScreens.kt`: officer Post screen and Welcome / join
- `CorpsRepository.kt`: Firestore and Firebase Auth (all reads and writes of corps data)
- `Corps.kt`: corps data types and helpers (dates, sorting, the bell)
- `Notifications.kt`: the background new-post check and its notification
- `SignIn.kt`: Google sign-in (and the debug-only test sign-in)
- `Data.kt`: sections, music list, color presets, saved settings
- `Common.kt`: colors, racing type, checkered pattern and shared pieces
- `firestore.rules`: who may read and write what; `firestore-tests/`: rules tests, local emulators and `seed.js`
