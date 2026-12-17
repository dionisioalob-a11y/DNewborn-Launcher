const fs = require("fs");
const path = require("path");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const {
  doc, getDoc, setDoc, updateDoc, deleteDoc, addDoc,
  collection, collectionGroup, query, where, getDocs, writeBatch,
} = require("firebase/firestore");

let env;

const user = (name, extra) => ({
  name, email: `${name}@x.com`, section: "Snare", role: "Member", officer: false,
  status: "approved", phone: "", since: "2020", uniformSize: "M", createdAt: 1, ...extra,
});

before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-dnewborn",
    firestore: { rules: fs.readFileSync(path.join(__dirname, "..", "firestore.rules"), "utf8") },
  });
});

after(async () => { await env.cleanup(); });

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "users/l"), user("l", { officer: true, leader: true, role: "Band leader" }));
    await setDoc(doc(db, "users/o"), user("o", { officer: true, role: "Captain" }));
    await setDoc(doc(db, "users/m"), user("m"));
    await setDoc(doc(db, "users/m2"), user("m2"));
    await setDoc(doc(db, "users/p"), user("p", { status: "pending" }));
    await setDoc(doc(db, "users/r"), user("r", { status: "removed" }));
    await setDoc(doc(db, "practices/pr1"), { title: "Full", date: "2026-12-20", time: "18:00", place: "Gym", focus: "Show", createdBy: "o", createdAt: 1 });
    await setDoc(doc(db, "gigs/g1"), { kind: "Parade", title: "Xmas", date: "2026-12-24", place: "Main St", callTime: "09:00", uniform: "Full", createdBy: "o", createdAt: 1 });
    await setDoc(doc(db, "news/n1"), { title: "Hi", body: "Welcome", pinned: false, authorUid: "o", authorName: "o", createdAt: 1 });
    await setDoc(doc(db, "bookings/bm"), { event: "Fiesta", date: "2027-01-05", place: "Plaza", who: "m", notes: "", status: "Pending", createdBy: "m", createdAt: 1 });
    await setDoc(doc(db, "bookings/bx"), { event: "Wedding", date: "2027-02-01", place: "Hall", who: "m2", notes: "", status: "Pending", createdBy: "m2", createdAt: 1 });
    await setDoc(doc(db, "practices/pr1/rsvps/o"), { going: true, name: "o", updatedAt: 1 });
    await setDoc(doc(db, "gigs/g1/rsvps/m"), { going: true, name: "m", updatedAt: 1 });
  });
});

// Token email is uid@x.com, matching user() and newUser() for that uid.
const as = (uid) => env.authenticatedContext(uid, { email: `${uid}@x.com` }).firestore();
const anon = () => env.unauthenticatedContext().firestore();
const newUser = (extra) => ({ name: "s", email: "s@x.com", section: "", role: "Member", officer: false, status: "pending", phone: "", since: "", uniformSize: "", createdAt: 1, ...extra });
const rsvp = (name) => ({ going: true, name, updatedAt: 2 });
const booking = (extra) => ({ event: "Party", date: "2027-03-01", place: "Here", who: "m", notes: "", status: "Pending", createdBy: "m", createdAt: 2, ...extra });
const corpsPaths = ["practices/pr1", "gigs/g1", "news/n1", "bookings/bm", "bookings/bx", "users/m", "practices/pr1/rsvps/o", "gigs/g1/rsvps/m"];

describe("users: self sign-up", () => {
  it("stranger can create own doc as pending, non-officer", async () => {
    await assertSucceeds(setDoc(doc(as("s"), "users/s"), newUser()));
  });
  it("stranger can create own doc only with the token's email", async () => {
    await assertFails(setDoc(doc(as("s"), "users/s"), newUser({ email: "boss@x.com" })));
    await assertFails(setDoc(doc(env.authenticatedContext("s").firestore(), "users/s"), newUser()));
    await assertSucceeds(setDoc(doc(as("s"), "users/s"), newUser({ email: "s@x.com" })));
  });
  it("stranger can create own doc with role absent", async () => {
    const { role, ...noRole } = newUser();
    await assertSucceeds(setDoc(doc(as("s"), "users/s"), noRole));
  });
  it("stranger cannot create own doc as approved", async () => {
    await assertFails(setDoc(doc(as("s"), "users/s"), newUser({ status: "approved" })));
  });
  it("stranger cannot create own doc as officer", async () => {
    await assertFails(setDoc(doc(as("s"), "users/s"), newUser({ officer: true })));
  });
  it("stranger cannot create own doc as band leader", async () => {
    await assertFails(setDoc(doc(as("s"), "users/s"), newUser({ leader: true })));
  });
  it("stranger cannot create own doc with an officer role", async () => {
    await assertFails(setDoc(doc(as("s"), "users/s"), newUser({ role: "Captain" })));
  });
  it("stranger cannot create own doc without officer/status fields", async () => {
    const { officer, status, ...partial } = newUser();
    await assertFails(setDoc(doc(as("s"), "users/s"), partial));
  });
  it("stranger cannot create someone else's doc", async () => {
    await assertFails(setDoc(doc(as("s"), "users/other"), newUser()));
  });
  it("removed r cannot re-create (overwrite) own doc", async () => {
    await assertFails(setDoc(doc(as("r"), "users/r"), newUser({ name: "r", email: "r@x.com" })));
  });
  it("pending p cannot overwrite existing doc via create", async () => {
    await assertFails(setDoc(doc(as("p"), "users/p"), newUser({ name: "p" })));
  });
  it("user cannot delete own doc", async () => {
    await assertFails(deleteDoc(doc(as("p"), "users/p")));
  });
});

describe("users: own updates", () => {
  it("p can update own name, section, phone", async () => {
    await assertSucceeds(updateDoc(doc(as("p"), "users/p"), { name: "P2", section: "Bass", phone: "555" }));
  });
  for (const [k, v] of [["status", "approved"], ["officer", true], ["role", "Captain"]]) {
    it(`p cannot update own ${k}`, async () => {
      await assertFails(updateDoc(doc(as("p"), "users/p"), { [k]: v }));
    });
  }
  it("m cannot update own officer", async () => {
    await assertFails(updateDoc(doc(as("m"), "users/m"), { officer: true }));
  });
  it("m and o cannot make themselves band leader", async () => {
    await assertFails(updateDoc(doc(as("m"), "users/m"), { leader: true }));
    await assertFails(updateDoc(doc(as("o"), "users/o"), { leader: true }));
  });
  it("m cannot update another user's name", async () => {
    await assertFails(updateDoc(doc(as("m"), "users/m2"), { name: "x" }));
  });
});

describe("reads: unauthenticated / pending / removed", () => {
  it("unauthenticated cannot read anything", async () => {
    for (const p of [...corpsPaths, "users/o", "users/p"]) await assertFails(getDoc(doc(anon(), p)));
    await assertFails(getDocs(query(collection(anon(), "users"), where("status", "==", "approved"))));
    await assertFails(getDocs(collectionGroup(anon(), "rsvps")));
  });
  for (const who of ["p", "r"]) {
    it(`${who} cannot read corps data, other users or rsvps`, async () => {
      for (const p of corpsPaths) await assertFails(getDoc(doc(as(who), p)));
      await assertFails(getDocs(collection(as(who), "practices")));
      await assertFails(getDocs(query(collection(as(who), "users"), where("status", "==", "approved"))));
      await assertFails(getDocs(query(collection(as(who), "bookings"), where("createdBy", "==", who))));
      await assertFails(getDocs(collectionGroup(as(who), "rsvps")));
    });
    it(`${who} can read own user doc (to learn their status)`, async () => {
      await assertSucceeds(getDoc(doc(as(who), `users/${who}`)));
    });
  }
});

describe("reads: approved member", () => {
  it("m can read practices, gigs, news (doc and collection)", async () => {
    for (const p of ["practices/pr1", "gigs/g1", "news/n1"]) await assertSucceeds(getDoc(doc(as("m"), p)));
    for (const c of ["practices", "gigs", "news"]) await assertSucceeds(getDocs(collection(as("m"), c)));
  });
  it("m can read approved users (doc and status query)", async () => {
    await assertSucceeds(getDoc(doc(as("m"), "users/o")));
    await assertSucceeds(getDocs(query(collection(as("m"), "users"), where("status", "==", "approved"))));
  });
  it("m can listen to collection group rsvps", async () => {
    await assertSucceeds(getDocs(collectionGroup(as("m"), "rsvps")));
  });
  it("m cannot read pending user or run unfiltered users query", async () => {
    await assertFails(getDoc(doc(as("m"), "users/p")));
    await assertFails(getDocs(collection(as("m"), "users")));
  });
  it("m can query own bookings, not unfiltered bookings", async () => {
    await assertSucceeds(getDocs(query(collection(as("m"), "bookings"), where("createdBy", "==", "m"))));
    await assertFails(getDocs(collection(as("m"), "bookings")));
  });
  it("m can read bookings/bm, not bookings/bx", async () => {
    await assertSucceeds(getDoc(doc(as("m"), "bookings/bm")));
    await assertFails(getDoc(doc(as("m"), "bookings/bx")));
  });
});

describe("posts: practices, gigs, news", () => {
  for (const c of ["practices", "gigs", "news"]) {
    it(`m cannot create/update/delete ${c}`, async () => {
      await assertFails(addDoc(collection(as("m"), c), { title: "x" }));
      await assertFails(updateDoc(doc(as("m"), `${c}/${c === "news" ? "n1" : c === "gigs" ? "g1" : "pr1"}`), { title: "y" }));
      await assertFails(deleteDoc(doc(as("m"), `${c}/${c === "news" ? "n1" : c === "gigs" ? "g1" : "pr1"}`)));
    });
    it(`o can create/update/delete ${c}`, async () => {
      const id = c === "news" ? "n1" : c === "gigs" ? "g1" : "pr1";
      await assertSucceeds(addDoc(collection(as("o"), c), { title: "x", createdBy: "o", createdAt: 2 }));
      await assertSucceeds(updateDoc(doc(as("o"), `${c}/${id}`), { title: "y" }));
      await assertSucceeds(deleteDoc(doc(as("o"), `${c}/${id}`)));
    });
  }
  it("p cannot post news", async () => {
    await assertFails(addDoc(collection(as("p"), "news"), { title: "x" }));
  });
});

describe("rsvps", () => {
  it("m can set own rsvp on practice and gig", async () => {
    await assertSucceeds(setDoc(doc(as("m"), "practices/pr1/rsvps/m"), rsvp("m")));
    await assertSucceeds(setDoc(doc(as("m"), "gigs/g1/rsvps/m"), rsvp("m")));
  });
  it("m cannot set someone else's rsvp", async () => {
    await assertFails(setDoc(doc(as("m"), "practices/pr1/rsvps/o"), rsvp("m")));
    await assertFails(setDoc(doc(as("m"), "gigs/g1/rsvps/o"), rsvp("m")));
  });
  it("m cannot write rsvps under other parents", async () => {
    await assertFails(setDoc(doc(as("m"), "news/n1/rsvps/m"), rsvp("m")));
  });
  it("p cannot set own rsvp", async () => {
    await assertFails(setDoc(doc(as("p"), "practices/pr1/rsvps/p"), rsvp("p")));
  });
  it("m cannot delete rsvps", async () => {
    await assertFails(deleteDoc(doc(as("m"), "practices/pr1/rsvps/o")));
    await assertFails(deleteDoc(doc(as("m"), "gigs/g1/rsvps/m")));
  });
  it("o can delete others' rsvps", async () => {
    await assertSucceeds(deleteDoc(doc(as("o"), "gigs/g1/rsvps/m")));
  });
  for (const item of ["practices/pr1", "gigs/g1"]) {
    it(`o can delete ${item} with its rsvps in one batch`, async () => {
      const db = as("o");
      const b = writeBatch(db);
      (await getDocs(collection(db, `${item}/rsvps`))).forEach((d) => b.delete(d.ref));
      b.delete(doc(db, item));
      await assertSucceeds(b.commit());
    });
  }
});

describe("attendance", () => {
  const mark = (uid, extra) => ({ uid, status: "here", markedBy: "o", markedAt: 2, ...extra });
  const items = ["practices/pr1", "gigs/g1"];
  beforeEach(() => env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), "practices/pr1/attendance/m"), mark("m"));
    await setDoc(doc(ctx.firestore(), "practices/pr1/attendance/m2"), mark("m2", { status: "absent" }));
  }));
  it("o can mark, change and clear attendance, also in one batch", async () => {
    for (const item of items) {
      const db = as("o"), b = writeBatch(db);
      for (const u of ["m", "m2", "o"]) b.set(doc(db, `${item}/attendance/${u}`), mark(u, { status: "absent" }));
      await assertSucceeds(b.commit());
      await assertSucceeds(setDoc(doc(as("o"), `${item}/attendance/m`), mark("m", { status: "late" })));
      await assertSucceeds(deleteDoc(doc(as("o"), `${item}/attendance/m`)));
    }
  });
  it("o cannot write an invalid mark", async () => {
    for (const bad of [{ status: "x" }, { uid: "m2" }, { markedBy: "l" }, { note: "x" }])
      await assertFails(setDoc(doc(as("o"), "practices/pr1/attendance/m"), mark("m", bad)));
  });
  for (const who of ["m", "p", "r"]) it(`${who} cannot mark or clear attendance`, async () => {
    for (const item of items) await assertFails(setDoc(doc(as(who), `${item}/attendance/${who}`), mark(who, { markedBy: who })));
    await assertFails(updateDoc(doc(as(who), "practices/pr1/attendance/m"), { status: "late", markedBy: who }));
    await assertFails(deleteDoc(doc(as(who), "practices/pr1/attendance/m")));
  });
  it("o can read everyone's marks for an event", async () => {
    await assertSucceeds(getDocs(collection(as("o"), "practices/pr1/attendance")));
  });
  it("m can read only own marks", async () => {
    const mine = await assertSucceeds(getDocs(query(collectionGroup(as("m"), "attendance"), where("uid", "==", "m"))));
    if (mine.size !== 1) throw new Error(`expected 1 mark, got ${mine.size}`);
    await assertFails(getDocs(query(collectionGroup(as("m"), "attendance"), where("uid", "==", "m2"))));
    await assertFails(getDocs(collection(as("m"), "practices/pr1/attendance")));
  });
  for (const who of ["p", "r"]) it(`${who} cannot read attendance`, async () => {
    await assertFails(getDocs(query(collectionGroup(as(who), "attendance"), where("uid", "==", who))));
  });
});

describe("meta/lastPost (new-post check)", () => {
  it("o can post news and bump meta/lastPost in one batch", async () => {
    const db = as("o");
    const b = writeBatch(db);
    b.set(doc(collection(db, "news")), { title: "New", body: "x", pinned: false, createdBy: "o", createdAt: 3 });
    b.set(doc(db, "meta/lastPost"), { at: 3, kind: "news" });
    await assertSucceeds(b.commit());
  });
  it("m can read meta/lastPost but not write it", async () => {
    await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), "meta/lastPost"), { at: 1, kind: "news" }));
    await assertSucceeds(getDoc(doc(as("m"), "meta/lastPost")));
    await assertFails(setDoc(doc(as("m"), "meta/lastPost"), { at: 9, kind: "news" }));
  });
  for (const who of ["p", "r"]) {
    it(`${who} cannot read meta/lastPost`, async () => {
      await assertFails(getDoc(doc(as(who), "meta/lastPost")));
    });
  }
  it("m can query news created after a time", async () => {
    await assertSucceeds(getDocs(query(collection(as("m"), "news"), where("createdAt", ">", 0))));
  });
});

describe("bookings", () => {
  it("m can create a Pending booking as self", async () => {
    await assertSucceeds(addDoc(collection(as("m"), "bookings"), booking()));
  });
  it("m cannot create an Accepted booking", async () => {
    await assertFails(addDoc(collection(as("m"), "bookings"), booking({ status: "Accepted" })));
  });
  it("m cannot create a booking for someone else", async () => {
    await assertFails(addDoc(collection(as("m"), "bookings"), booking({ createdBy: "o" })));
  });
  it("p cannot create a booking", async () => {
    await assertFails(addDoc(collection(as("p"), "bookings"), booking({ createdBy: "p" })));
  });
  it("m cannot update any booking", async () => {
    await assertFails(updateDoc(doc(as("m"), "bookings/bm"), { status: "Accepted" }));
    await assertFails(updateDoc(doc(as("m"), "bookings/bm"), { notes: "x" }));
    await assertFails(updateDoc(doc(as("m"), "bookings/bx"), { status: "Declined" }));
  });
});

describe("officer", () => {
  it("o can read all bookings and update booking status", async () => {
    await assertSucceeds(getDocs(collection(as("o"), "bookings")));
    await assertSucceeds(updateDoc(doc(as("o"), "bookings/bx"), { status: "Accepted" }));
    await assertSucceeds(updateDoc(doc(as("o"), "bookings/bm"), { status: "Declined" }));
  });
  it("o cannot set an invalid booking status", async () => {
    await assertFails(updateDoc(doc(as("o"), "bookings/bm"), { status: "Maybe" }));
  });
  it("o can read pending users and unfiltered users", async () => {
    await assertSucceeds(getDoc(doc(as("o"), "users/p")));
    await assertSucceeds(getDocs(collection(as("o"), "users")));
  });
  it("o can approve, re-role and remove plain members", async () => {
    await assertSucceeds(updateDoc(doc(as("o"), "users/p"), { status: "approved" }));
    await assertSucceeds(updateDoc(doc(as("o"), "users/m"), { role: "Drum Major" }));
    await assertSucceeds(updateDoc(doc(as("o"), "users/m2"), { status: "removed" }));
  });
  it("o cannot make an officer", async () => {
    await assertFails(updateDoc(doc(as("o"), "users/m"), { officer: true, role: "Drum Major" }));
  });
  it("o cannot set an invalid user status", async () => {
    await assertFails(updateDoc(doc(as("o"), "users/p"), { status: "banned" }));
  });
  it("o cannot change another user's phone/email", async () => {
    await assertFails(updateDoc(doc(as("o"), "users/m"), { phone: "999" }));
    await assertFails(updateDoc(doc(as("o"), "users/m"), { email: "evil@x.com" }));
  });
  it("o cannot add an unknown key to a user", async () => {
    await assertFails(updateDoc(doc(as("o"), "users/m"), { junk: "x".repeat(1000) }));
  });
  it("o cannot set officer to a non-bool", async () => {
    await assertFails(updateDoc(doc(as("o"), "users/m"), { officer: "yes" }));
  });
  it("o can remove or reject with officer cleared (status, officer, role)", async () => {
    const removal = { status: "removed", officer: false, role: "Member" };
    await assertSucceeds(updateDoc(doc(as("o"), "users/p"), removal));
    await assertSucceeds(updateDoc(doc(as("o"), "users/m"), removal));
  });
  it("o cannot demote, remove or re-role self", async () => {
    await assertFails(updateDoc(doc(as("o"), "users/o"), { officer: false }));
    await assertFails(updateDoc(doc(as("o"), "users/o"), { status: "removed" }));
    await assertFails(updateDoc(doc(as("o"), "users/o"), { role: "Member" }));
    await assertFails(updateDoc(doc(as("o"), "users/o"), { status: "removed", officer: false, role: "Member" }));
  });
  it("o cannot demote, re-role or remove another officer", async () => {
    await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), "users/o2"), user("o2", { officer: true, role: "Captain" })));
    await assertFails(updateDoc(doc(as("o"), "users/o2"), { officer: false, role: "Member" }));
    await assertFails(updateDoc(doc(as("o"), "users/o2"), { role: "Drum Major" }));
    await assertFails(updateDoc(doc(as("o"), "users/o2"), { status: "removed", officer: false, role: "Member" }));
  });
  it("l can make, demote and remove officers", async () => {
    await assertSucceeds(updateDoc(doc(as("l"), "users/m"), { officer: true, role: "Drum Major" }));
    await assertSucceeds(updateDoc(doc(as("l"), "users/m"), { officer: false, role: "Member" }));
    await assertSucceeds(updateDoc(doc(as("l"), "users/o"), { status: "removed", officer: false, role: "Member" }));
  });
  it("l can approve and remove plain members", async () => {
    await assertSucceeds(updateDoc(doc(as("l"), "users/p"), { status: "approved" }));
    await assertSucceeds(updateDoc(doc(as("l"), "users/m2"), { status: "removed", officer: false, role: "Member" }));
  });
  it("l cannot demote, remove or re-role self", async () => {
    await assertFails(updateDoc(doc(as("l"), "users/l"), { officer: false }));
    await assertFails(updateDoc(doc(as("l"), "users/l"), { status: "removed" }));
    await assertFails(updateDoc(doc(as("l"), "users/l"), { leader: false }));
  });
  it("nobody changes a band leader or the leader flag from the app", async () => {
    await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), "users/l2"), user("l2", { officer: true, leader: true, role: "Band leader" })));
    await assertFails(updateDoc(doc(as("l"), "users/l2"), { officer: false, role: "Member" }));
    await assertFails(updateDoc(doc(as("o"), "users/l"), { status: "removed", officer: false, role: "Member" }));
    await assertFails(updateDoc(doc(as("l"), "users/m"), { leader: true }));
  });
  it("a removed band leader loses leader rights", async () => {
    await env.withSecurityRulesDisabled((ctx) => updateDoc(doc(ctx.firestore(), "users/l"), { status: "removed" }));
    await assertFails(updateDoc(doc(as("l"), "users/m"), { officer: true, role: "Drum Major" }));
  });
  it("o can edit own profile fields", async () => {
    await assertSucceeds(updateDoc(doc(as("o"), "users/o"), { name: "O2", section: "Tenor", phone: "1", uniformSize: "L" }));
  });
  it("o cannot delete users", async () => {
    await assertFails(deleteDoc(doc(as("o"), "users/m")));
  });
  it("o cannot create a user doc for someone else", async () => {
    await assertFails(setDoc(doc(as("o"), "users/new"), newUser()));
  });
  it("any path not listed is denied for o", async () => {
    await assertFails(getDoc(doc(as("o"), "secrets/x")));
    await assertFails(setDoc(doc(as("o"), "secrets/x"), { a: 1 }));
    await assertFails(setDoc(doc(as("o"), "users/m/private/x"), { a: 1 }));
  });
  it("removed officer loses officer rights", async () => {
    await env.withSecurityRulesDisabled((ctx) => updateDoc(doc(ctx.firestore(), "users/o"), { status: "removed" }));
    await assertFails(addDoc(collection(as("o"), "news"), { title: "x" }));
    await assertFails(getDocs(collection(as("o"), "bookings")));
  });
});
