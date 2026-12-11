const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "aliceUser123";
const BOB_UID = "bobUser456";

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

test("Unauthenticated users cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      title: "Unauthorized",
      category: "IMAGE",
      prompt: "Kano",
      outputSummary: "Summary",
      provider: "Nano Banana 2.1",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile create, partial update, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Amina Kano",
      email: "amina@example.com",
      preferredLanguage: "HAUSA",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "BILINGUAL",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Creative projects: Kotlin-aligned create, partial update, list query, and security rejections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      title: "Kano Royal Drama",
      category: "VIDEO_SCRIPT",
      prompt: "Create a dramatic Kannywood opening scene in Kano",
      outputSummary: "Scene 1: Golden hour over Kano city walls...",
      provider: "Gemini 4 Hydrogen",
      aspectRatio: "16:9",
      language: "HAUSA",
      createdAt: now,
      updatedAt: now,
    })
  );

  // List query succeeds for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("projects").get());

  // Cross-user list query fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      title: "Kano Royal Drama v2",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' leak
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_2").set({
      id: "proj_2",
      userId: ALICE_UID,
      title: "Bad Doc",
      category: "IMAGE",
      prompt: "Prompt",
      outputSummary: "Summary",
      provider: "Nano Banana 2.1",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_3").set({
      userId: ALICE_UID,
      title: "Future Doc",
      category: "IMAGE",
      prompt: "Prompt",
      outputSummary: "Summary",
      provider: "Nano Banana 2.1",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Chat threads, messages, and downloads follow ownership and parent existence rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Orphaned message without parent thread must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID)
      .collection("chatThreads").doc("thread_missing")
      .collection("messages").doc("msg_1")
      .set({
        userId: ALICE_UID,
        role: "USER",
        text: "Sannu",
        imageIncluded: false,
        createdAt: now,
      })
  );

  // Create thread then message succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatThreads").doc("thread_1").set({
      userId: ALICE_UID,
      title: "Hausa Story Session",
      languageMode: "HAUSA",
      lastMessagePreview: "Sannu!",
      messageCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID)
      .collection("chatThreads").doc("thread_1")
      .collection("messages").doc("msg_1")
      .set({
        userId: ALICE_UID,
        role: "USER",
        text: "Barka da rana, rubuta min labari",
        imageIncluded: false,
        createdAt: now,
      })
  );

  // Downloads log
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("downloads").doc("dl_1").set({
      userId: ALICE_UID,
      fileName: "kano_portrait_01.png",
      mediaType: "IMAGE",
      provider: "Nano Banana 2.1",
      localUri: "content://media/external/images/media/1",
      sizeBytes: 245000,
      createdAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("downloads").get());
});
