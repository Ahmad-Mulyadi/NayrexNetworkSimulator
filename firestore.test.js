const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_derrex_123";
const BOB_UID = "bob_rival_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSavePayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 2000);
  return {
    userId: uid,
    slotName: "Autosave",
    companyName: "Nayrex Network",
    day: 1,
    month: 1,
    year: 2026,
    balance: 15000000,
    reputation: 50,
    officeLevel: 1,
    activeCustomers: 2,
    employeesCount: 0,
    stateJson: "{\"version\":1,\"day\":1}",
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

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

test("Unauthenticated user cannot read or write save slots", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("save_slots").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("save_slots").doc("slot_autosave")
      .set(validSavePayload(ALICE_UID))
  );
});

test("Authenticated owner can create, list, get, update, and delete own save slot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("save_slots").doc("slot_autosave");

  // Create without @DocumentId 'id' field
  await assertSucceeds(ref.set(validSavePayload(ALICE_UID)));

  // List & Get
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("save_slots").get());
  await assertSucceeds(ref.get());

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    ref.update({
      day: 2,
      balance: 18500000,
      reputation: 55,
      activeCustomers: 3,
      stateJson: "{\"version\":1,\"day\":2}",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete
  await assertSucceeds(ref.delete());
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("save_slots").doc("slot_main")
      .set(validSavePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("save_slots").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("save_slots").doc("slot_main").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("save_slots").doc("slot_main").update({
      balance: 999999999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Rejects ghost fields, immutable createdAt change, invalid officeLevel, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("save_slots");

  // Ghost field 'id' or 'isAdmin' rejected
  await assertFails(col.doc("slot_bad1").set(validSavePayload(ALICE_UID, { id: "slot_bad1" })));
  await assertFails(col.doc("slot_bad2").set(validSavePayload(ALICE_UID, { isAdmin: true })));

  // Out-of-bounds officeLevel rejected
  await assertFails(col.doc("slot_bad3").set(validSavePayload(ALICE_UID, { officeLevel: 99 })));

  // Future timestamp rejected
  await assertFails(
    col.doc("slot_bad4").set(validSavePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Immutable createdAt mutation on update rejected
  await assertSucceeds(col.doc("slot_ok").set(validSavePayload(ALICE_UID)));
  await assertFails(
    col.doc("slot_ok").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
