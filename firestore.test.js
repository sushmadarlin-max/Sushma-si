const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_1";
const BOB_UID = "bob_user_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Hack",
      content: "Body",
      category: "PERSONAL",
      pinned: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can manage profile, notes, reminders, history, and memories", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // UserProfile create & partial update
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav",
      preferredLanguage: "hi",
      speechSpeed: 1.0,
      speechVolume: 0.9,
      memoryEnabled: true,
      notificationsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "hinglish",
      updatedAt: updated,
    })
  );
  await assertFails(db.collection("users").get());

  // Notes CRUD & list
  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "दैनिक योजना",
      content: "सुबह ध्यान और अध्ययन",
      category: "PERSONAL",
      pinned: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      pinned: false,
      updatedAt: updated,
    })
  );
  // Reject immutable createdAt mutation
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      createdAt: updated,
      updatedAt: updated,
    })
  );
  // Reject shadow field
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("notes").doc("note_2").set({
      id: "note_2",
      userId: ALICE_UID,
      title: "Bad Note",
      content: "Should fail because id field is forbidden",
      category: "IDEA",
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reminders CRUD
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").set({
      userId: ALICE_UID,
      title: "Meeting",
      description: "Project sync call",
      dueAtMillis: Date.now() + 3600000,
      completed: false,
      priority: "HIGH",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").update({
      completed: true,
      updatedAt: updated,
    })
  );

  // History create & delete (update disallowed)
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("history").doc("msg_1").set({
      userId: ALICE_UID,
      sessionId: "sess_1",
      role: "USER",
      content: "नमस्ते SUSHMA AI",
      module: "CHAT",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("history").doc("msg_1").update({
      content: "tampered",
    })
  );
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("history").doc("msg_1").delete()
  );

  // Memories CRUD
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      key: "preferred_tone",
      value: "Polite Hindi responses",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("memories").doc("mem_future").set({
      userId: ALICE_UID,
      key: "bad_ts",
      value: "Future timestamp should fail",
      createdAt: new Date(Date.now() + 120000),
      updatedAt: created,
    })
  );
});

test("Cross-user isolation blocks Bob from accessing Alice data", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(ALICE_UID).collection("notes").doc("secret_1").set({
      userId: ALICE_UID,
      title: "Private",
      content: "Alice secret",
      category: "PERSONAL",
      pinned: false,
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("secret_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("secret_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("secret_1").delete());
});
