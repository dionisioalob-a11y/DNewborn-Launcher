// Makes the debug test officer an approved officer on the local emulators.
// The account must exist first: sign in once in the debug app with "Sign in as test officer".
// Run (emulators already started with `npm run emulators`):  npm run seed   (or: node seed.js)
process.env.FIRESTORE_EMULATOR_HOST ||= "127.0.0.1:8080";
process.env.FIREBASE_AUTH_EMULATOR_HOST ||= "127.0.0.1:9099";
const admin = require("firebase-admin");

admin.initializeApp({ projectId: "demo-dnewborn" });

(async () => {
  const user = await admin.auth().getUserByEmail("officer@test.dnb");
  await admin.firestore().doc(`users/${user.uid}`)
    .set({ status: "approved", officer: true, role: "Corps leader" }, { merge: true });
  console.log(`officer@test.dnb (${user.uid}) is now an approved officer`);
})().catch((e) => { console.error(e.message); process.exit(1); });
