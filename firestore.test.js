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

test("Unauthenticated user: denied across all user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("diagrams").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("todos").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("linked_apps").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notifications").get());

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("todos").doc("t1").set({
      userId: ALICE_UID,
      title: "Hack",
      category: "Personal",
      completed: false,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("RichNote: owner create, partial update, list, and negative security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Project Brief",
      plainText: "Important milestone review tomorrow.",
      spans: [
        { start: 0, end: 9, colorHex: 0xFFD32F2F, fontSizeSp: 24, bold: true, italic: false },
      ],
      accentColorHex: 0xFF1E293B,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      plainText: "Important milestone review today.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notes").get());

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      title: "Tampered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // @DocumentId `id` field injection denied on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_2").set({
      id: "note_2",
      userId: ALICE_UID,
      title: "Bad",
      plainText: "Text",
      spans: [],
      accentColorHex: 0xFF1E293B,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Immutable createdAt mutation denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("SketchDiagram: owner create, partial update, and shadow field denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("diagrams").doc("diag_1").set({
      userId: ALICE_UID,
      title: "Architecture Flowchart",
      paperColorHex: 0xFFFAF7F2,
      showGrid: true,
      strokes: [
        { colorHex: 0xFF1976D2, strokeWidth: 4.0, alpha: 1.0, xs: [10.0, 20.0], ys: [15.0, 30.0] },
      ],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("diagrams").doc("diag_1").update({
      showGrid: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow field denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("diagrams").doc("diag_2").set({
      userId: ALICE_UID,
      title: "Shadow",
      paperColorHex: 0xFFFAF7F2,
      showGrid: true,
      strokes: [],
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("TodoTask: owner create, strikethrough toggle update, optional note omission", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("todos").doc("todo_1").set({
      userId: ALICE_UID,
      title: "Finalize diagram export",
      category: "Work",
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Tap checkbox -> completed: true (line struck through, not deleted)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("todos").doc("todo_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("todos").doc("todo_2").set({
      userId: ALICE_UID,
      title: "Future spoof",
      category: "Work",
      completed: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("todos").doc("todo_1").delete());
});

test("LinkedApp & CustomNotification: owner create, enum checks, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("linked_apps").doc("app_1").set({
      userId: ALICE_UID,
      appName: "Messages",
      packageName: "com.google.android.apps.messaging",
      categoryLabel: "Messaging",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      userId: ALICE_UID,
      title: "Standup Reminder",
      message: "Sync at 10:30 AM with design review notes.",
      priorityTag: "Reminder",
      targetAppName: "Messages",
      targetPackageName: "com.google.android.apps.messaging",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid priorityTag rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_2").set({
      userId: ALICE_UID,
      title: "Invalid Priority",
      message: "Body",
      priorityTag: "CRITICAL_HACK",
      targetAppName: "Messages",
      targetPackageName: "",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("BackupSnapshot: owner create, list, delete, and checksum/cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const validSha = "a".repeat(64);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backup_snapshots").doc("snap_1").set({
      userId: ALICE_UID,
      label: "Before Redesign",
      summaryText: "2 notes • 1 sketch • 3 tasks",
      payloadJson: "{\"notes\":[]}",
      checksumSha256: validSha,
      totalItems: 6,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("backup_snapshots").get());

  // Cross-user read & delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backup_snapshots").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backup_snapshots").doc("snap_1").delete());

  // Invalid checksum length denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backup_snapshots").doc("snap_bad").set({
      userId: ALICE_UID,
      label: "Bad Checksum",
      summaryText: "0 items",
      payloadJson: "{}",
      checksumSha256: "short",
      totalItems: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("backup_snapshots").doc("snap_1").delete());
});

test("TodoCategory: owner create, update, list, delete, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("todo_categories").doc("cat_1").set({
      userId: ALICE_UID,
      name: "Fitness",
      colorHex: 0xFF1C7C54,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("todo_categories").doc("cat_1").update({
      name: "Wellness",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("todo_categories").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("todo_categories").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("todo_categories").doc("cat_1").delete());

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("todo_categories").doc("cat_1").delete());
});

test("UserProfile & UsernameClaim: owner profile isolation and cross-user uniqueness enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Alice claims "umar_studio" and creates her profile
  await assertSucceeds(
    aliceDb.collection("username_claims").doc("umar_studio").set({
      ownerUid: ALICE_UID,
      displayName: "Umar Studio",
      normalizedName: "umar_studio",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("user_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Umar Studio",
      normalizedName: "umar_studio",
      photoBase64: "dGVzdF9hdmF0YXI=",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob can check availability via get(), but cannot list all claims, read Alice's profile, or hijack her claim
  await assertSucceeds(bobDb.collection("username_claims").doc("umar_studio").get());
  await assertFails(bobDb.collection("username_claims").get());
  await assertFails(bobDb.collection("user_profiles").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("user_profiles").get());

  await assertFails(
    bobDb.collection("username_claims").doc("umar_studio").set({
      ownerUid: BOB_UID,
      displayName: "Umar Studio",
      normalizedName: "umar_studio",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    bobDb.collection("username_claims").doc("umar_studio").update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    bobDb.collection("username_claims").doc("umar_studio").delete()
  );

  // Alice can update her own claim display casing and profile photo, and release her own claim
  await assertSucceeds(
    aliceDb.collection("username_claims").doc("umar_studio").update({
      displayName: "Umar Studio Pro",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("user_profiles").doc(ALICE_UID).update({
      displayName: "Umar Studio Pro",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceDb.collection("username_claims").doc("umar_studio").delete());
});

