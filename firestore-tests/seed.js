// Makes the debug test band leader and test officer approved officers on the local emulators.
// Each account must exist first: sign in once in the debug app with "Sign in as test band leader" /
// "Sign in as test officer". Accounts not created yet are skipped.
// Run (emulators already started with `npm run emulators`):  npm run seed   (or: node seed.js)
process.env.FIRESTORE_EMULATOR_HOST ||= "127.0.0.1:8080";
process.env.FIREBASE_AUTH_EMULATOR_HOST ||= "127.0.0.1:9099";
const admin = require("firebase-admin");

admin.initializeApp({ projectId: "demo-dnewborn" });

const accounts = [
  ["leader@test.dnb", { status: "approved", officer: true, leader: true, role: "Band leader" }],
  ["officer@test.dnb", { status: "approved", officer: true, leader: false, role: "Corps leader" }],
];

(async () => {
  let done = 0;
  for (const [email, fields] of accounts) {
    let user;
    try {
      user = await admin.auth().getUserByEmail(email);
    } catch (e) {
      if (e.code !== "auth/user-not-found") throw e;
      console.log(`${email}: not signed in yet, skipped`);
      continue;
    }
    await admin.firestore().doc(`users/${user.uid}`).set(fields, { merge: true });
    console.log(`${email} (${user.uid}) is now an approved officer${fields.leader ? " and the band leader" : ""}`);
    done++;
  }
  if (done === 0) throw new Error("No test account found: sign in once in the debug app first.");
})().catch((e) => { console.error(e.message); process.exit(1); });
