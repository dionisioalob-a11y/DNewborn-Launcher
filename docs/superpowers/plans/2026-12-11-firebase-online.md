# D'Newborn Launcher Online (Firebase) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Members sign in with Google, officers approve them, and practices, gigs, news, RSVPs and booking requests are shared through Firestore instead of living in `Data.kt` and in memory.

**Architecture:** The app talks to Firestore directly; `firestore.rules` is the real access control and has its own automated tests against the Firestore emulator. Plain Kotlin models and pure helpers live in `Corps.kt` (unit-tested with JUnit); one `CorpsRepository` holds Firebase listeners and writes and exposes Compose state; screens read that state. **Debug builds always talk to the local Firebase Emulator Suite** (with a demo config and a debug-only test sign-in); **release builds** use the owner's real project and Google sign-in.

**Tech Stack:** Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01), AGP 8.7.3, Firebase BoM 33.7.0 (`firebase-auth`, `firebase-firestore`), `com.google.gms.google-services` 4.4.2, `androidx.credentials` 1.3.0 + `credentials-play-services-auth` 1.3.0, `com.google.android.libraries.identity.googleid:googleid` 1.1.1, `kotlinx-coroutines-play-services` 1.9.0, JUnit 4.13.2. Rules tests: Node 24, `firebase-tools@13` (works with the installed JDK 17), `@firebase/rules-unit-testing@4`, `firebase@11`, `mocha`.

**Spec:** `docs/superpowers/specs/2026-12-11-firebase-online-design.md` (approved 2026-12-11). Read it before starting any task.

## Global Constraints

- Package / applicationId: `com.dnewborn.launcher`. minSdk 26, compileSdk/targetSdk 35. JDK 17.
- Nothing may require Firebase's paid Blaze plan: no Cloud Functions, no phone auth, no Storage.
- **The home screen never blocks.** Clock, app drawer, dock, folder and launching apps work when signed out, pending, removed, offline, or if Firebase fails to initialise. Only corps widgets and corps screens wait.
- Only approved members read corps data; only officers post, approve, promote, remove, accept or decline. Enforced in `firestore.rules`, mirrored in the UI.
- `users.status` values exactly: `"pending"`, `"approved"`, `"removed"`. `bookings.status` values exactly: `"Pending"`, `"Accepted"`, `"Declined"`. Dates stored as `"yyyy-MM-dd"` strings.
- Keep the existing structure: single `MainActivity`, string-keyed `screen` navigation in `LauncherApp`, launcher settings in SharedPreferences via `LauncherState`. No navigation library, no DI framework.
- `google-services.json` (real), the release keystore and `keystore.properties` are never committed.
- Copy fixed by the spec: booking confirmation body "Sent to the officers."; removed message "Your access was removed. Ask an officer."; pending message "Waiting for an officer to approve you".
- Windows build machine: run Gradle as `./gradlew` from Git Bash in the project root.

## Review Focus

1. **First launch with no network, or Firebase down:** the home screen must render immediately; corps widgets show a waiting/loading state, never a spinner over the whole screen. Pinned by the airplane-mode check in Task 10.
2. **Signed in but no `users` doc yet** (first sign-in, or the create write is still queued offline): the app must create the doc once and show "Waiting for an officer to approve you", not an error or a blank screen. Pinned by `gateFor` tests in Task 3 and the create-once rule test in Task 2.
3. **A member is removed or demoted while the app is open:** corps screens and Officer tools must disappear live, including cached data. Pinned by `gateFor` tests in Task 3 and the live check in Task 5.
4. **A Firestore doc with a missing or malformed field** (empty date, wrong type, hand-edited in the console): skip that doc, never crash the launcher. Pinned by `from(...)` returning null tests in Task 3.
5. **Two officers act on the same booking or member at once:** the last write wins, and both screens update live without a duplicate entry. Pinned by the two-device check in Task 9.

---

### Task 0: Put the project under git

The folder is not a repository yet; every later task commits.

**Files:**
- Modify: `.gitignore`

- [ ] **Step 1:** Add to `.gitignore`: `app/google-services.json`, `keystore.properties`, `*.jks`, `*.keystore`, `firestore-tests/node_modules/`, `firebase-debug.log`, `firestore-debug.log`.
- [ ] **Step 2:** Run `git init && git add -A && git commit -m "chore: baseline before Firebase work"` in the project root. Expected: one commit; `git status` clean; `git ls-files | grep -c local.properties` prints `0`.

---

### Task 1: Firebase build wiring, debug emulator config, release signing

**Files:**
- Modify: `build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`
- Create: `app/src/debug/google-services.json`, `app/src/debug/AndroidManifest.xml`, `app/src/debug/res/xml/network_security_config.xml`
- Delete: `.github/workflows/build-apk.yml`

**Interfaces:**
- Produces: `BuildConfig.DEBUG` true ⇒ app must use emulators at host `10.0.2.2` (Firestore 8080, Auth 9099). Generated `R.string.default_web_client_id` exists in both build types.

- [ ] **Step 1:** Root `build.gradle.kts`: add plugin `id("com.google.gms.google-services") version "4.4.2" apply false`. App: apply it; enable `buildFeatures { buildConfig = true }`; add dependencies from the Tech Stack line plus `testImplementation("junit:junit:4.13.2")`.
- [ ] **Step 2:** Add `INTERNET` permission to the main manifest.
- [ ] **Step 3:** Create `app/src/debug/google-services.json` for project id `demo-dnewborn` (the `demo-` prefix makes the emulators accept it without a real project) with one Android client for `com.dnewborn.launcher` and one `oauth_client` of `client_type` 3 (any dummy client id) so `default_web_client_id` is generated. The google-services plugin prefers `src/debug/` over `app/` for debug builds; that is intended.
- [ ] **Step 4:** Debug-only manifest + network security config allowing cleartext to `10.0.2.2` only (the Auth emulator is plain HTTP).
- [ ] **Step 5:** Release signing: `signingConfigs.release` reads `storeFile`, `storePassword`, `keyAlias`, `keyPassword` from `keystore.properties` in the project root **if that file exists**; `buildTypes.release.signingConfig` uses it only then (so the project still builds without it).
- [ ] **Step 6:** Delete `.github/workflows/build-apk.yml` (and the now-empty `.github` folder).
- [ ] **Step 7:** Verify. Run `./gradlew assembleDebug testDebugUnitTest --no-daemon -q`. Expected: BUILD SUCCESSFUL, no errors. Run `./gradlew assembleRelease --no-daemon -q`. Expected: fails only with a missing `app/google-services.json` message (the real file comes from the owner); no other errors.
- [ ] **Step 8:** Commit: `git add -A && git commit -m "build: add Firebase, emulator debug config, release signing"`

---

### Task 2: Security rules with emulator tests

**Files:**
- Create: `firebase.json`, `.firebaserc` (default project `demo-dnewborn`), `firestore.rules`, `firestore.indexes.json` (empty indexes), `firestore-tests/package.json`, `firestore-tests/rules.test.js`

**Interfaces:**
- Produces: the collection layout below, which Tasks 3–9 must match exactly.
  - `users/{uid}`: `name, email, section, role, officer:bool, status, phone, since, uniformSize, createdAt`
  - `practices/{id}`: `title, date, time, place, focus, createdBy, createdAt`
  - `gigs/{id}`: `kind, title, date, place, callTime, uniform, createdBy, createdAt`
  - `news/{id}`: `title, body, pinned:bool, authorUid, authorName, createdAt`
  - `bookings/{id}`: `event, date, place, who, notes, status, createdBy, createdAt`
  - `practices/{id}/rsvps/{uid}` and `gigs/{id}/rsvps/{uid}`: `going:bool, name, updatedAt`
- `firebase.json` emulators: firestore 8080, auth 9099, ui 4000, all with `host: "0.0.0.0"` so the Android emulator can reach them.

- [ ] **Step 1: Write the failing tests** in `firestore-tests/rules.test.js` (mocha + `@firebase/rules-unit-testing`, project id `demo-dnewborn`). Seed with rules disabled: officer `o` (approved, officer), member `m` (approved), pending `p`, removed `r`, one practice, one gig, one news post, booking `bm` by `m`, booking `bx` by another member. Tests, one `it` each:
  - stranger (signed in, no doc) **can** create `users/{self}` with `status:"pending", officer:false`
  - stranger **cannot** create own doc with `status:"approved"`, or with `officer:true`, or `users/{someoneElse}`
  - removed `r` **cannot** re-create (set/overwrite) their own doc; `p` cannot overwrite an existing doc via create
  - `p` **can** update own `name`, `section`, `phone`; **cannot** update own `status`, `officer` or `role`
  - unauthenticated **cannot** read anything
  - `p` and `r` **cannot** read practices, gigs, news, bookings, other users, or rsvps (incl. collection group `rsvps`)
  - `m` **can** read practices, gigs, news, approved users (single doc and the query `users where status == "approved"`), collection group `rsvps`; **cannot** read `users/p` (pending) or run an unfiltered `users` query
  - `m` **can** run the query `bookings where createdBy == "m"`; **cannot** run an unfiltered `bookings` query
  - `m` **cannot** create/update/delete practices, gigs or news; `o` **can**
  - `m` **can** set `practices/{id}/rsvps/m` and `gigs/{id}/rsvps/m`; **cannot** set `.../rsvps/o`
  - `m` **can** create a booking with `status:"Pending", createdBy:"m"`; **cannot** with `status:"Accepted"` or `createdBy:"o"`
  - `m` **can** read `bookings/bm`, **cannot** read `bookings/bx`; `m` cannot update any booking
  - `o` **can** read all bookings, update booking `status`; **can** read pending users; **can** set another user's `status`, `officer`, `role`
  - `o` **cannot** delete users (removal is `status:"removed"`, per spec)
  - any path not listed is denied for `o`
- [ ] **Step 2:** `cd firestore-tests && npm install` then `npx firebase emulators:exec --only firestore "npx mocha rules.test.js"`. Expected: FAIL (rules file denies everything or is missing).
- [ ] **Step 3:** Write `firestore.rules` (rules_version 2) to satisfy exactly those tests: helper functions for signed-in, own doc, approved (reads `users/$(uid).status == "approved"`), officer (approved and `officer == true`); `create` on `users` only when `!exists(...)`; field-level update checks with `diff(...).affectedKeys().hasOnly(...)`; `match /{path=**}/rsvps/{uid}` for the collection-group read.
- [ ] **Step 4:** Rerun the Step 2 command. Expected: all tests pass.
- [ ] **Step 5:** Commit: `git add -A && git commit -m "feat: Firestore security rules with emulator tests"`

---

### Task 3: Models and pure helpers

**Files:**
- Create: `app/src/main/java/com/dnewborn/launcher/Corps.kt`
- Test: `app/src/test/java/com/dnewborn/launcher/CorpsTest.kt`

**Interfaces:**
- Produces:
  - `data class UserDoc(val uid: String, val name: String, val email: String, val section: String, val role: String, val officer: Boolean, val status: String, val phone: String, val since: String, val uniformSize: String)` with `companion fun from(id: String, m: Map<String, Any?>): UserDoc?`
  - `data class PracticeDoc(val id: String, val title: String, val date: LocalDate, val time: String, val place: String, val focus: String)` + `from(id, map): PracticeDoc?`
  - `data class GigDoc(val id: String, val kind: String, val title: String, val date: LocalDate, val place: String, val callTime: String, val uniform: String)` + `from`
  - `data class NewsDoc(val id: String, val title: String, val body: String, val pinned: Boolean, val authorName: String, val createdAtMillis: Long)` + `from`
  - `data class BookingDoc(val id: String, val event: String, val date: String, val place: String, val who: String, val notes: String, val status: String, val createdAtMillis: Long)` + `from`
  - `enum class Gate { SignedOut, Joining, Pending, Removed, Member, Officer }` and `fun gateFor(signedIn: Boolean, user: UserDoc?): Gate`
  - `fun nextPractice(list: List<PracticeDoc>, today: LocalDate): PracticeDoc?` (earliest with date ≥ today)
  - `fun splitGigs(list: List<GigDoc>, today: LocalDate): Pair<List<GigDoc>, List<GigDoc>>` (upcoming ascending incl. today; past descending)
  - `fun sortNews(list: List<NewsDoc>): List<NewsDoc>` (pinned first, then newest)
  - `fun newSince(news: List<NewsDoc>, practices: List<Pair<PracticeDoc, Long>>, gigs: List<Pair<GigDoc, Long>>, lastSeenMillis: Long): Int` (count created after last seen; the Long is `createdAtMillis`)
  - `fun isPlaceholderPhone(phone: String): Boolean` (blank or starts with `[`)
- `createdAt` values arrive as `com.google.firebase.Timestamp`; `from` accepts `Timestamp` or `Long` (tests pass `Long`), and `null` (a write still pending) as `Long.MAX_VALUE`-safe "now" for sorting.

- [ ] **Step 1: Write the failing tests** in `CorpsTest.kt`:
  - `gateFor(false, null) == SignedOut`; `gateFor(true, null) == Joining`; pending → `Pending`; removed → `Removed`; approved → `Member`; approved+officer → `Officer`; removed+officer → `Removed`; pending+officer → `Pending`
  - `PracticeDoc.from("x", mapOf("title" to "T", "date" to "2026-12-12"))` non-null with `date == LocalDate.of(2026,12,12)` and missing strings as `""`; `from` returns `null` for missing date, `"2026-13-40"`, and `date` of type `Long`
  - `UserDoc.from` returns null when `status` is missing; `officer` missing → false
  - `nextPractice` with dates 2026-12-05, 2026-12-12, 2026-12-19 and today 2026-12-12 → the 12th; all past → null
  - `splitGigs` with 2026-12-10, 2026-12-11, 2027-01-17 and today 2026-12-11 → upcoming `[12-11, 01-17]`, past `[12-10]`
  - `sortNews`: pinned old post before unpinned new post; two unpinned → newer first
  - `newSince` counts only items with createdAt > lastSeen across all three lists
  - `isPlaceholderPhone("[09XX XXX XXXX]")`, `isPlaceholderPhone("")` true; `"09171234567"` false
- [ ] **Step 2:** `./gradlew testDebugUnitTest --no-daemon -q`. Expected: FAIL (unresolved references).
- [ ] **Step 3:** Implement `Corps.kt` per the Interfaces block. `from` never throws.
- [ ] **Step 4:** Rerun. Expected: PASS.
- [ ] **Step 5:** Commit: `git add -A && git commit -m "feat: corps models, gate and list helpers"`

---

### Task 4: CorpsRepository

**Files:**
- Create: `app/src/main/java/com/dnewborn/launcher/CorpsRepository.kt`
- Modify: `MainActivity.kt` (create one repository in `onCreate`, pass to `LauncherApp`)

**Interfaces:**
- Consumes: Task 3 models and `gateFor`.
- Produces: `class CorpsRepository(context: Context)` exposing Compose state (`by mutableStateOf` / state lists) and suspend writes:
  - state: `uid: String?`, `me: UserDoc?`, `gate: Gate` (derived via `gateFor`), `users: List<UserDoc>` (officers: all; members: approved), `practices`, `gigs`, `news`, `bookings` (officers: all; members: own), `rsvps: Map<String, Map<String, Boolean>>` keyed `"practices/{id}"` / `"gigs/{id}"` → uid → going, `ready: Boolean` (first snapshot of `me` arrived, from cache or server)
  - `fun start()` / `fun stop()` (attach/detach listeners; called from `MainActivity` lifecycle)
  - `suspend fun ensureMyDoc(name: String, email: String, section: String)` (creates `users/{uid}` pending only if absent; called when `gate == Joining`)
  - `suspend fun updateMyProfile(name: String, section: String, phone: String)`
  - `suspend fun setStatus(uid: String, status: String)`, `suspend fun setOfficer(uid: String, officer: Boolean, role: String)`
  - `suspend fun post(kind: String, fields: Map<String, Any>)` (kind ∈ `practices|gigs|news`; adds `createdBy`, `createdAt` server timestamp), `suspend fun update(path: String, fields: Map<String, Any>)`, `suspend fun delete(path: String)`
  - `suspend fun rsvp(itemPath: String, going: Boolean)`
  - `suspend fun sendBooking(event: String, date: String, place: String, who: String, notes: String)`, `suspend fun setBookingStatus(id: String, status: String)`
  - `fun signOut()`
- Queries must match the rules or Firestore rejects the listener: for members, `users` is queried `whereEqualTo("status", "approved")` and `bookings` `whereEqualTo("createdBy", uid)`; officers query both unfiltered. RSVPs use one `collectionGroup("rsvps")` listener; the item path is `doc.reference.parent.parent!!.path`.
- Rules: listeners for corps collections attach only when `gate` is `Member` or `Officer` and detach (and clear the lists) on any other gate — this is what makes Review Focus 3 hold. In `BuildConfig.DEBUG`, call `useEmulator("10.0.2.2", 8080)` / `(…, 9099)` before first use. Any Firebase init exception is caught and leaves `gate = SignedOut` with `ready = true`, never crashing the launcher. Write failures surface as a `lastError: String?` state the screens may show as a Toast.

- [ ] **Step 1:** Implement per the Interfaces block. Firestore offline persistence stays at its Android default (on).
- [ ] **Step 2:** Verify: `./gradlew assembleDebug testDebugUnitTest --no-daemon -q`. Expected: BUILD SUCCESSFUL; Task 3 tests still pass. (Behaviour is verified through the screens in Tasks 5–9.)
- [ ] **Step 3:** Commit: `git add -A && git commit -m "feat: CorpsRepository over Firestore and Auth"`

---

### Task 5: Sign-in, joining, and the corps gate

**Files:**
- Create: `app/src/main/java/com/dnewborn/launcher/SignIn.kt`, `firestore-tests/seed.js`
- Modify: `SetupScreens.kt` (onboarding step 1), `MainActivity.kt` (gate corps screens), `Launcher.kt` (home widgets by gate; settings: Sign out, Officer tools only for `Gate.Officer`), `Data.kt` (drop `rsvp`, `bookings` from `LauncherState`)

**Interfaces:**
- Consumes: `CorpsRepository` (Task 4).
- Produces: `suspend fun signInWithGoogle(activity: Activity): Result<Unit>` (Credential Manager `GetGoogleIdOption` with `R.string.default_web_client_id`, then `FirebaseAuth.signInWithCredential`); `suspend fun signInTestUser(email: String): Result<Unit>` (debug only: email/password on the Auth emulator, password `"test1234"`, creating the account if missing). `@Composable fun CorpsGateScreen(repo: CorpsRepository, onBack: () -> Unit)` shown instead of any corps screen when gate isn't Member/Officer.
- Corps screens = `members, practice, gigs, booking, news, calendar, admin` (plus `music, drill, checkin, metronome, trips` stay open to everyone: built-in content).

- [ ] **Step 1:** Onboarding step 1 becomes "JOIN THE CORPS" with a "Sign in with Google" button (release) / "Sign in as test officer" + "Sign in as test member" buttons (debug, emails `officer@test.dnb` / `member@test.dnb`). Remove the phone and corps-code fields. Step 1's main button reads "NEXT" and is enabled once signed in; the section chosen in step 2 is written via `ensureMyDoc` (or `updateMyProfile` if the doc exists).
- [ ] **Step 2:** Home screen: when gate is `SignedOut` the practice/gig/roster widgets are replaced by one card "Sign in to see practice and gigs" (opens onboarding step 1); `Joining`/`Pending` → card "Waiting for an officer to approve you"; `Removed` → "Your access was removed. Ask an officer." The clock, drawer, dock and folder are unchanged in every gate.
- [ ] **Step 3:** `CorpsGateScreen` shows the same message as the home card, for corps screens opened from the drawer or folder.
- [ ] **Step 4:** Settings sheet: "Officer tools" visible only for `Gate.Officer`; add "Sign out" (any signed-in gate).
- [ ] **Step 5:** `firestore-tests/seed.js`: with the Admin SDK against the emulators, make `officer@test.dnb` approved + officer (run after that test account first signs in). Document the command in its header comment.
- [ ] **Step 6: Verify on the Android emulator.** Start `npx firebase emulators:start` in `firestore-tests`, install debug, sign in as test officer → home shows "Waiting for an officer…"; run `node seed.js` → within seconds the widgets appear and Officer tools shows in settings. In the Emulator UI (localhost:4000) set that user's `status` to `removed` → home and an open Members screen switch to the removed message live. Set back to approved; set `officer` false → Officer tools disappears. Airplane mode + restart launcher → home renders immediately. Expected: all as described; `adb logcat -b crash` empty.
- [ ] **Step 7:** Commit: `git add -A && git commit -m "feat: Google sign-in, joining and corps gate"`

---

### Task 6: Members online, approvals, profile

**Files:**
- Modify: `CorpsScreens.kt` (`MembersScreen`), `MainActivity.kt` (`contactMember` takes `UserDoc`), `Launcher.kt` (roster widget count)

**Interfaces:**
- Consumes: `repo.users`, `repo.me`, `setStatus`, `setOfficer`, `updateMyProfile`, `isPlaceholderPhone`.
- Produces: `fun contactMember(context: Context, name: String, phone: String, text: Boolean)`.

- [ ] **Step 1:** Roster = approved `repo.users` with existing search and section chips. Member card: section, role, since, uniform size, Call/Message (placeholder or blank phone → existing "No number for {name} yet" toast). Attendance and gigs-played stats removed.
- [ ] **Step 2:** "Edit my profile" row at the top of the list: name, section (existing `Pill`s over `SECTIONS`), phone → `updateMyProfile`.
- [ ] **Step 3:** Officers only: "Waiting for approval (N)" list above the roster with Approve (`setStatus(uid,"approved")`) / Reject (`"removed"`); collapsed "Removed (N)" list with Approve. Member card for officers adds: "Make officer" / "Remove officer" (role text field, default "Section leader" / "Member") and "Remove from corps" (`"removed"`), with a confirm dialog for removal. An officer can't remove or demote themselves (button hidden).
- [ ] **Step 4:** Home roster widget: count of approved users, sections count unchanged.
- [ ] **Step 5: Verify on the emulator** with two Android emulators or by signing out/in: test member signs up → appears in officer's waiting list → Approve → member's home unlocks live; officer adds a phone to their own profile → Call from the member's device opens the dialer with that number. Expected: as described; no crash.
- [ ] **Step 6:** Commit: `git add -A && git commit -m "feat: online roster, approvals and profiles"`

---

### Task 7: Practices, gigs, RSVPs, Post screen

**Files:**
- Modify: `CorpsScreens.kt` (`PracticeScreen`, `GigsScreen`, `GigDetail`), `Launcher.kt` (next-practice and next-gig widgets), `SetupScreens.kt` (`AdminScreen`)

**Interfaces:**
- Consumes: `repo.practices`, `repo.gigs`, `repo.rsvps`, `repo.rsvp`, `repo.post/update/delete`, `nextPractice`, `splitGigs`.

- [ ] **Step 1:** Practice screen lists upcoming practices (date ≥ today, ascending) with "N going" from `repo.rsvps` and `RsvpRow` bound to `repo.rsvp("practices/{id}", …)`; subtitle "You're going to X of Y". Empty state "No practices posted yet". "Add practice" only for officers.
- [ ] **Step 2:** Gigs screen: Upcoming/Past from `splitGigs`; detail RSVP bound to `repo.rsvp("gigs/{id}", …)`; past gigs show no RSVP. Empty states "No gigs posted yet" / "No past gigs".
- [ ] **Step 3:** Home widgets: next practice from `nextPractice` with RSVP; "Tomorrow"/"Today"/"In N days" badge as now; no practice → "No practice posted yet". Next-gig widget from the first upcoming gig; none → "No gigs yet".
- [ ] **Step 4:** Post screen: remove the "Send notification" row and the "Who should come" picker and their state. Date becomes a button opening Material3 `DatePickerDialog` (stores `yyyy-MM-dd`; shows "Sat, Jan 9"). "Post" is disabled until title and date are set; it calls `repo.post` with the Task 2 field names; the "POSTED" screen text becomes "“{title}” is now on every member’s home screen." and drops the notification preview card.
- [ ] **Step 5:** Officers get Edit (reopens Post prefilled, saves via `repo.update`) and Delete (confirm dialog, `repo.delete`) on practice and gig cards.
- [ ] **Step 6: Verify on the emulator:** officer posts a practice for tomorrow → member's home widget shows it with "Tomorrow"; member taps Going → officer's practice card shows "1 going"; officer deletes it → widget shows "No practice posted yet" on both. Expected: as described; no crash.
- [ ] **Step 7:** Commit: `git add -A && git commit -m "feat: online practices, gigs and RSVPs"`

---

### Task 8: News, notification bell, calendar

**Files:**
- Modify: `ToolScreens.kt` (`NewsScreen`, `CalendarScreen`), `Launcher.kt` (bell panel and badge), `Data.kt` (`LauncherState`: `lastSeenMillis` in SharedPreferences, `fun markSeen(now: Long)`)

**Interfaces:**
- Consumes: `repo.news`, `repo.practices`, `repo.gigs`, `sortNews`, `newSince`.

- [ ] **Step 1:** News screen from `sortNews(repo.news)`; author initials from `authorName`; relative time from `createdAtMillis`; officers get Edit (Post screen prefilled, `repo.update`) and Delete (confirm, `repo.delete`). Empty state "No news yet". "Mark as seen" button removed (the bell replaces it).
- [ ] **Step 2:** Bell: badge = `newSince(...)` with `state.lastSeenMillis`; panel lists those items newest first (tap opens practice/gigs/news); opening the panel calls `state.markSeen(System.currentTimeMillis())`. The three hardcoded notes and `notesCleared` go. Hidden unless gate is Member/Officer.
- [ ] **Step 3:** Calendar: dots and the selected-day list from `repo.practices` and `repo.gigs`; remove the hardcoded Sinulog entry and the generated Saturdays.
- [ ] **Step 4: Verify on the emulator:** officer posts news → member's bell shows 1 → open panel → badge clears and stays cleared after relaunch; calendar shows a dot on a posted practice's day. Expected: as described.
- [ ] **Step 5:** Commit: `git add -A && git commit -m "feat: online news, bell and calendar"`

---

### Task 9: Bookings online

**Files:**
- Modify: `CorpsScreens.kt` (`BookingScreen`), `MainActivity.kt` (`BookingScreen` call)

**Interfaces:**
- Consumes: `repo.bookings`, `repo.sendBooking`, `repo.setBookingStatus`, `repo.gate`.

- [ ] **Step 1:** Requests tab from `repo.bookings` (newest first): officers see all with Accept/Decline; members see their own with status only. Keep the existing form validation and notes.
- [ ] **Step 2:** Send calls `repo.sendBooking`; the confirmation title becomes "REQUEST SENT" (today it reads "REQUEST SAVED") and the body becomes "Sent to the officers."; delete the `shortcut:` comment above it.
- [ ] **Step 3: Verify on the emulator:** member sends a request (also once in airplane mode, then reconnects) → it appears on the officer's Requests tab; two officers accept/decline the same request → both screens settle on the last choice, with one card, not two. Expected: as described.
- [ ] **Step 4:** Commit: `git add -A && git commit -m "feat: booking requests reach officers"`

---

### Task 10: Remove sample data, owner guide, release check

**Files:**
- Modify: `Data.kt`, `README.md`, any file still referencing removed sample lists
- Create: none

- [ ] **Step 1:** Delete `MEMBERS`, `PRACTICE_PLAN`, `GIGS_UPCOMING`, `GIGS_PAST`, `NEWS`, `BOOKINGS` and their now-unused classes (`Member`, `Practice`, `Gig`, `Post`, `BookingReq`) and the "Replace with Firebase later" comment. `grep -rn "MEMBERS\|PRACTICE_PLAN\|GIGS_\|NEWS\b\|BOOKINGS" app/src` → no matches.
- [ ] **Step 2:** Sweep for other hardcoded corps data (names, dates, "Sinulog", "[Practice venue]" in screens that now read Firestore). Per the spec: derived from practices/gigs/news/members/bookings → read from the repository; otherwise remove. Keep a list of each removal for the final report.
- [ ] **Step 3:** README: replace "Get the APK" Option A/B with "Build the members' APK" (signed release on this computer); add "One-time Firebase setup" (spec's Owner setup steps 1–6, including `npx firebase deploy --only firestore:rules` from `firestore-tests`); add "Create the signing key" (`keytool -genkeypair -v -keystore dnewborn-release.jks -alias dnewborn -keyalg RSA -keysize 2048 -validity 10000`, where to keep it, backing it up, `keystore.properties` format, and `keytool -list -v -keystore dnewborn-release.jks` to read the SHA-1 for Firebase); add "Testing locally" (emulators, `seed.js`, test sign-in). Update "What's in it" and "Placeholders and next steps".
- [ ] **Step 4: Verify.** `./gradlew clean assembleDebug testDebugUnitTest --no-daemon -q` passes; rules tests pass; on the emulator with the Firebase emulators running, repeat the Task 5–9 verification steps end to end and the airplane-mode launch; `adb logcat -b crash` empty. Release: with a throwaway keystore and a copy of the demo config placed temporarily at `app/google-services.json`, `./gradlew assembleRelease` produces `app/build/outputs/apk/release/app-release.apk` and `apksigner verify --print-certs` shows the throwaway certificate; then delete both throwaway files.
- [ ] **Step 5:** Commit: `git add -A && git commit -m "chore: drop sample data, owner setup guide"`

---

## Calls this plan makes beyond the spec

- **Debug builds use the local Firebase emulators, release builds use the real project.** This lets everything be built and tested before the owner creates the Firebase project. The spec's "register the debug SHA-1 too" is no longer needed.
- **Debug-only test sign-in** (email/password on the Auth emulator), because Google sign-in can't be exercised against the emulators. Google sign-in itself is first exercised on a release build after the owner's setup.
- **Officers can't remove or demote themselves**, so a corps can't lock itself out by accident.
- **Music, drill, check-in, metronome and trips stay open to everyone**, including signed-out users: they hold no member data.
