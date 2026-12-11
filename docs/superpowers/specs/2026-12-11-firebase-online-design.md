# D'Newborn Launcher: going online with Firebase

Date: 2026-12-11
Status: ready for the owner's approval

## Why

The launcher is fully offline today. Everything members see (roster, practices, gigs, news, booking requests) is fixed sample data in `Data.kt`, and what members enter (RSVPs, booking requests) stays on their own phone and is lost when the app restarts. Officers can't reach members through it, and members' answers never reach officers.

The owner wants: **officers post once and every member's launcher shows it; members' RSVPs and booking requests reach the officers.**

Success: an officer posts a practice on their phone, and a member's home-screen widget shows it the next time they unlock; the member taps Going, and the officer sees the count go up.

## Goals

- Real members, signed in with Google, approved by an officer before they see anything.
- Officers post practices, gigs and news from the existing Post screen; every approved member sees them.
- RSVPs (practices and gigs) and booking requests are stored online; officers see them all.
- Officers approve, promote and remove members, and accept or decline bookings, from the app.
- Works with a bad connection: shows the last data it loaded, and queues what the member sends until it's back online.

## Non-goals (this round)

- Push notifications. Sending them automatically needs Cloud Functions, which need Firebase's paid (Blaze) plan. New posts appear when the launcher is next opened; the launcher is the home screen, so that's every unlock.
- Music audio, drill sets, trips, check-in scanning, the metronome: stay built into the app as today.
- An officer website or admin panel. Officers use the app; the very first officer is set by hand in the Firebase console.
- Phone-number sign-in, iOS, Google Play publishing.

## Anti-goals (failure even if it "works")

- **Strangers seeing the roster or members' phone numbers.** Anyone can download the APK; only approved members may read corps data. Enforced by Firestore security rules, not by hiding screens.
- **A member posting to the whole corps, or approving themselves.** Enforced by security rules.
- **The home screen ever being blocked.** This app is the phone's home screen. Signed out, waiting for approval, offline, or with Firebase down, the clock, app drawer, dock and launching apps must always work. Only the corps widgets and corps screens wait.
- **Losing a member's RSVP or booking request** because they were offline when they sent it.

## Constraints

- Existing app: Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01), single `MainActivity`, string-keyed screen navigation in `LauncherApp`, state in `LauncherState` (`Data.kt`). Keep that structure; don't introduce a navigation library or DI framework.
- Firebase's free (Spark) plan. Nothing in this design may require Blaze.
- The owner creates the Firebase project with their own Google account; the builder can't. The builder writes step-by-step setup instructions (see "Owner setup").
- **One fixed signing key, builds made on the owner's computer** (owner's decision). Google sign-in only works for APKs whose signing certificate SHA-1 is registered in Firebase. Member APKs become signed release builds (`assembleRelease`) made on the owner's computer, with a release keystore kept there; its SHA-1 is registered once. The keystore path and passwords come from a local, uncommitted properties file. The debug build keeps working for testing (its SHA-1 is registered too). `.github/workflows/build-apk.yml` is removed and README Option B goes, since GitHub runners can't sign with the right key. `google-services.json` stays local in `app/` (in `.gitignore`). Members on an old debug-signed build must uninstall once.
- Launcher settings (colours, icon shape, columns, dark widgets) stay on the phone in SharedPreferences as today.

## Approaches considered

1. **Firestore, read and written directly by the app, protected by security rules.** Picked. No server to host. Rules express "approved members read, officers write" cleanly. Android's Firestore SDK caches data and queues writes offline by default.
2. **Firebase Realtime Database.** Same idea; its rules make "is this user an officer" checks clumsier, and its offline support is weaker. Rejected.
3. **Own server and database.** Something to host, secure and pay for, with no gain at this size (one corps, a few dozen members). Rejected.

Sign-in: the owner chose **Google sign-in** over phone/SMS codes (needs Blaze, costs per text) and a shared corps code (anyone with the code gets in).

Joining: the owner chose **officers approve new members** over a pre-filled email list and over open sign-up.

## How it works

### Roles

| Who | Sees | Can do |
|---|---|---|
| Signed out | Home screen without corps data; a "Sign in with Google" card | Sign in |
| Pending (signed in, not approved) | Home screen; corps widgets show "Waiting for an officer to approve you" | Edit their own name, section and phone |
| Member (approved) | Everything corps-related | RSVP, send booking requests, edit own profile |
| Officer | Everything | All of the above, plus post/edit/delete practices, gigs and news; approve, promote, demote and remove members; accept/decline bookings |

"Officer tools" in launcher settings is shown only to officers. Officer status comes from the database, never from the phone.

### Sign-in and joining

- The welcome flow's "Join the corps" step (phone number + code, currently fake) becomes "Sign in with Google", using Android Credential Manager with Google ID, then Firebase Auth.
- On first sign-in the app creates `users/{uid}` with `status = "pending"`, `officer = false`, name and email from Google, and the section chosen in the welcome flow. The member can fill in their phone number.
- Officers see a "Waiting for approval" list (on the Members screen, officers only) with Approve and Reject.
- *(Builder's call, confirmed in review.)* Reject and Remove don't delete the person's doc; they set `status = "removed"`. A removed person sees "Your access was removed. Ask an officer." and can't recreate or edit their way back (rules allow creating a user doc only when none exists). Officers see removed people in a collapsed "Removed" list and can approve them again.
- The very first officer: the owner signs in, then sets their own `status = "approved"` and `officer = true` in the Firebase console. After that, officers promote others in the app.
- Sign out lives in launcher settings.

### Data (Firestore)

| Collection | One document per | Fields (beyond an auto id) |
|---|---|---|
| `users/{uid}` | person who signed in | `name`, `email`, `section`, `role` (display text such as "Member", "Section leader", "Corps leader"), `officer` (bool), `status` ("pending" / "approved" / "removed"), `phone`, `since` (year), `uniformSize`, `createdAt` |
| `practices/{id}` | practice | `title`, `date` (yyyy-MM-dd), `time` (e.g. "3:00 PM"), `place`, `focus`, `createdBy`, `createdAt` |
| `gigs/{id}` | gig or parade | `kind`, `title`, `date`, `place`, `callTime`, `uniform`, `createdBy`, `createdAt` |
| `news/{id}` | announcement | `title`, `body`, `pinned` (bool), `authorUid`, `authorName`, `createdAt` |
| `bookings/{id}` | booking request | `event`, `date`, `place`, `who`, `notes`, `status` ("Pending" / "Accepted" / "Declined"), `createdBy`, `createdAt` |
| `practices/{id}/rsvps/{uid}` and `gigs/{id}/rsvps/{uid}` | member's answer | `going` (bool), `name`, `updatedAt` |

What replaces today's sample data:
- `MEMBERS` → approved `users`. Attendance % and gigs-played counts are dropped from the member card for now (nothing records them yet); the card shows section, role, since, uniform size, and Call/Message from `phone`.
- `PRACTICE_PLAN` (generated weekly Saturdays) → `practices` posted by officers. The home widget shows the next practice by date.
- `GIGS_UPCOMING` / `GIGS_PAST` → `gigs`, split by date against today.
- `NEWS` → `news`, pinned first, then newest.
- `BOOKINGS` → `bookings`.
- "N going" counts come from each item's `rsvps` subcollection.
- Sample data stays in `Data.kt` only as preview data if the builder wants it; the app no longer shows it. Every list gets an empty state ("No practices posted yet").
- *(Builder's call, confirmed in review.)* The Calendar screen's dots and day list come from `practices` and `gigs` (its hardcoded Sinulog gig goes).
- *(Builder's call, confirmed in review.)* The home-screen bell lists news, practices and gigs created since the member last opened the panel; the last-opened time is saved on the phone. The badge counts those. Its three hardcoded notes go.
- *(Builder's call.)* Any other hardcoded corps data found while building: if it's derived from practices, gigs, news, members or bookings, read it from Firestore; otherwise remove it, and list each such removal for the owner.

### Security rules (the real protection)

- `users`: anyone signed in can create **their own** doc, only if it doesn't exist yet, and only with `status = "pending"` and `officer = false`. A person can read and update their own doc but can't change `status`, `officer` or `role`. Approved members can read approved users. Officers can read all users and update `status`, `officer`, `role`. Nobody deletes user docs: removal is `status = "removed"`, so a removed person can't re-create their doc (see Sign-in and joining).
- `practices`, `gigs`, `news`: approved members read; officers create, update, delete.
- `rsvps`: approved members read all (for counts) and write only their own (`{uid}` == their uid).
- `bookings`: approved members create with `status = "Pending"` and `createdBy` = their uid, and read their own; officers read all and change `status`.
- Everything else denied.
- Rules live in `firestore.rules` in the project and are covered by automated tests run against the Firestore emulator (Node 24 is installed on the build machine; Firebase CLI is not yet).

### Offline and loading

- Firestore's built-in offline cache stays on (Android default). Lists show cached data immediately and update live through snapshot listeners while the launcher is open.
- RSVPs and booking requests sent offline are queued by Firestore and sent when the phone reconnects; the UI shows them as already done.
- The booking confirmation text changes to "Sent to the officers." (replacing today's "saved on this phone" wording and its `shortcut:` comment).

### Officer Post screen

The existing Post screen (`AdminScreen` in `SetupScreens.kt`) writes real documents: practice → `practices`, gig → `gigs`, news → `news`. Its "Send notification" toggle is removed (no push this round). Its "Who should come" picker (Everyone / Bugle / Drums / Lyre) is removed too (owner's decision): every post goes to every approved member. Officers can edit or delete their posts from the Practice, Gigs and News screens.

## Owner setup (the builder writes this as a step-by-step guide in the README)

1. Create a Firebase project (free Spark plan).
2. Add an Android app with package `com.dnewborn.launcher`, and add the SHA-1 of the release keystore and of the build computer's debug keystore.
3. Turn on Authentication › Google.
4. Create a Firestore database; deploy `firestore.rules`.
5. Download `google-services.json` into `app/`.
6. Build, sign in on your own phone, then in the console set your user's `status` to `approved` and `officer` to `true`.

## Left to the builder

- Exact Firebase and Credential Manager library versions (Firebase BoM), and whether to add a small repository class per collection or one `CorpsRepository`.
- Screen-level loading and error states, as long as the home screen never blocks.
- How the release keystore is created, documented for the owner step by step (never committed; losing it means members must reinstall).
- Whether the rules tests are a Node script with `@firebase/rules-unit-testing` or similar.
