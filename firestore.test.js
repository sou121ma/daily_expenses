const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function makeProfile(uid, ts) {
  return {
    userId: uid,
    fullName: "Soumajit Maity",
    mobileNumber: "7585081578",
    createdAt: ts,
    updatedAt: ts,
  };
}

function makeMonth(uid, ts) {
  return {
    userId: uid,
    year: 2026,
    month: 12,
    monthName: "December",
    daysInMonth: 31,
    fileName: "Total_Expense_December_2026.csv",
    createdAt: ts,
    updatedAt: ts,
  };
}

function makeEntry(uid, monthId, day, ts) {
  return {
    userId: uid,
    monthId,
    dayOfMonth: day,
    autoAmount: 12.0,
    trainAmount: 0.0,
    metroAmount: 45.0,
    tiffinAmount: 6.0,
    busAmount: 13.0,
    launchAmount: 45.0,
    launchTag: "",
    extraAmount: 0.0,
    note: "Office duty",
    totalAmount: 121.0,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(makeProfile(ALICE_UID, ts))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("months").get()
  );
});

test("UserProfile: owner can create, read, update; cannot tamper immutable or add ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(makeProfile(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Valid partial update of name & mobileNumber
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Soumajit M.",
      mobileNumber: "9876543210",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Hacker",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("UserProfile: cross-user access and collection listing are denied (PII isolation)", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set(makeProfile(BOB_UID, ts));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      fullName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("ExpenseMonth & ExpenseEntry: owner lifecycle, parent gate, partial update, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty subcollection list succeeds without existing() errors
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("months").get()
  );

  // Parent gate: cannot create entry when parent month does not exist
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("months")
      .doc("2026-12")
      .collection("entries")
      .doc("day_01")
      .set(makeEntry(ALICE_UID, "2026-12", 1, created))
  );

  // Create month
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("months")
      .doc("2026-12")
      .set(makeMonth(ALICE_UID, created))
  );

  // Reject extra @DocumentId 'id' field on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("months")
      .doc("2026-11")
      .set({ ...makeMonth(ALICE_UID, created), id: "2026-11" })
  );

  // Create entry now that parent month exists
  const entryRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("months")
    .doc("2026-12")
    .collection("entries")
    .doc("day_01");

  await assertSucceeds(entryRef.set(makeEntry(ALICE_UID, "2026-12", 1, created)));

  // List entries
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("months")
      .doc("2026-12")
      .collection("entries")
      .get()
  );

  // Partial update entry (Launch = Bank, launchAmount = 0)
  await assertSucceeds(
    entryRef.update({
      autoAmount: 12.0,
      trainAmount: 0.0,
      metroAmount: 0.0,
      tiffinAmount: 0.0,
      busAmount: 0.0,
      launchAmount: 0.0,
      launchTag: "Bank",
      extraAmount: 14.0,
      note: "Bank lunch",
      totalAmount: 26.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject negative amount
  await assertFails(
    entryRef.update({
      autoAmount: -5.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable dayOfMonth mutation
  await assertFails(
    entryRef.update({
      dayOfMonth: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete entry and month
  await assertSucceeds(entryRef.delete());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("months").doc("2026-12").delete()
  );
});

test("Cross-user isolation on months and entries", async () => {
  const ts = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("months")
      .doc("2026-12")
      .set(makeMonth(BOB_UID, ts));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("months")
      .doc("2026-12")
      .collection("entries")
      .doc("day_01")
      .set(makeEntry(BOB_UID, "2026-12", 1, ts));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("months").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("months")
      .doc("2026-12")
      .collection("entries")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("months")
      .doc("2026-12")
      .collection("entries")
      .doc("day_01")
      .delete()
  );
});
