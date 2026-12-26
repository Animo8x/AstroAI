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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function baseProfile(uid, ts) {
  return {
    userId: uid,
    hasCompletedOnboarding: true,
    personaStyle: "PROFESSIONAL",
    themeMode: "DARK",
    accentColor: "MONOCHROME",
    appThemePreset: "OBSIDIAN",
    languageCode: "ar",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write any AstroAI data", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set(baseProfile(ALICE_UID, ts))
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("projects").get()
  );
});

test("User profile supports preferred name create, change, delete, and rejects ghost keys/API keys", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      ...baseProfile(ALICE_UID, ts),
      preferredName: "Omar",
    })
  );

  // Bob cannot read or mutate Alice's profile
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      preferredName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can rename and clear preferred name
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      preferredName: "Astro Captain",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      preferredName: "",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot smuggle geminiApiKey or ghost field into Firestore
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      geminiApiKey: "AIzaSecret",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  // Cannot alter immutable createdAt
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  // Cannot write future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      preferredName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Conversations and messages isolate by owner and mode", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 4000);

  const convRef = alice
    .collection("users")
    .doc(ALICE_UID)
    .collection("conversations")
    .doc("conv_1");

  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      mode: "CHAT",
      title: "Math Explanation",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // List matches Kotlin repository filtered by mode
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .where("mode", "==", "CHAT")
      .get()
  );

  // Mode cannot be mutated after creation
  await assertFails(
    convRef.update({
      mode: "STUDIO",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Messages create & cross-user block
  const msgRef = convRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      role: "USER",
      text: "Solve x^2 - 4 = 0",
      mediaCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    bob
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .get()
  );

  // Reject @DocumentId field inside payload
  await assertFails(
    convRef.collection("messages").doc("msg_bad").set({
      id: "msg_bad",
      userId: ALICE_UID,
      conversationId: "conv_1",
      role: "USER",
      text: "Should fail",
      mediaCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("HTML Studio projects, files, and immutable versions enforce ownership and schema", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 4000);

  const projRef = alice
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_1");

  await assertSucceeds(
    projRef.set({
      userId: ALICE_UID,
      name: "Space Runner",
      description: "2D canvas arcade game",
      projectType: "GAME_2D",
      entryFile: "index.html",
      currentVersion: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const fileRef = projRef.collection("files").doc("file_index");
  await assertSucceeds(
    fileRef.set({
      userId: ALICE_UID,
      projectId: "proj_1",
      path: "index.html",
      content: "<!DOCTYPE html><html><body>Hi</body></html>",
      language: "HTML",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // File update succeeds
  await assertSucceeds(
    fileRef.update({
      content: "<!DOCTYPE html><html><body>Updated</body></html>",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Version snapshot create succeeds, update fails (immutable)
  const verRef = projRef.collection("versions").doc("v_1");
  await assertSucceeds(
    verRef.set({
      userId: ALICE_UID,
      projectId: "proj_1",
      versionNumber: 1,
      summary: "Initial build",
      files: [
        {
          path: "index.html",
          content: "<!DOCTYPE html><html><body>Hi</body></html>",
          language: "HTML",
        },
      ],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    verRef.update({
      summary: "Tampered history",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Bob cannot list or delete Alice's project
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").delete()
  );
});
