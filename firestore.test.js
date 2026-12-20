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
const CHARLIE_UID = "charlie_789";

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

function makeUser(uid, username, visibility = "public") {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    username,
    displayName: username,
    bio: "Creator on Vibe",
    link: "",
    avatarKey: "violet",
    accountPrivate: visibility === "private",
    profileVisibility: visibility,
    followersCount: 0,
    followingCount: 0,
    postsCount: 0,
    verified: false,
    showActivityStatus: true,
    hideViewCounts: false,
    whoCanMessage: "everyone",
    whoCanComment: "everyone",
    onboardingComplete: true,
    createdAt: now,
    updatedAt: now,
  };
}

function makePost(authorId, visibility = "public") {
  const now = new Date(Date.now() - 1000);
  return {
    authorId,
    authorHandle: "alice.vibe",
    authorName: "Alice",
    authorAvatarKey: "violet",
    authorVerified: false,
    kind: "post",
    title: "Neon night",
    caption: "Midnight rain reflections #tokyo #vibe",
    hashtags: ["tokyo", "vibe"],
    mentions: [],
    mediaKey: "neon_city",
    audioLabel: "Original Audio - alice.vibe",
    durationLabel: "0:42",
    whoCanComment: "everyone",
    visibility,
    likesCount: 0,
    commentsCount: 0,
    savesCount: 0,
    sharesCount: 0,
    remixesCount: 0,
    viewsCount: 0,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users are blocked from all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("posts").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("notifications").where("recipientUid", "==", ALICE_UID).get());
});

test("User profiles: owner create/update, verified escalation denied, PII isolated", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(makeUser(ALICE_UID, "alice")));
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({ ...makeUser(BOB_UID, "bob"), verified: true })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({ ...makeUser(ALICE_UID, "alice"), id: ALICE_UID })
  );

  // Private settings readable/writable ONLY by owner
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("private").doc("settings").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      themeMode: "dark",
      languageCode: "bn",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("private").doc("settings").get()
  );

  // Private profile hidden from other users
  await assertSucceeds(bob.collection("users").doc(BOB_UID).set(makeUser(BOB_UID, "bob_priv", "private")));
  await assertFails(alice.collection("users").doc(BOB_UID).get());
  await assertSucceeds(bob.collection("users").doc(BOB_UID).get());
});

test("Posts: valid create, owner edit, single-step counter update, block arbitrary jump", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("posts").doc("post_1").set(makePost(ALICE_UID)));
  await assertSucceeds(
    alice.collection("posts").where("visibility", "==", "public").get()
  );
  await assertFails(alice.collection("posts").get());

  // Bob can like (+1), NOT +100 and NOT edit caption
  await assertSucceeds(
    bob.collection("posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bob.collection("posts").doc("post_1").update({
      likesCount: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bob.collection("posts").doc("post_1").update({
      caption: "Hacked caption",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("posts").doc("post_future").set({
      ...makePost(ALICE_UID),
      createdAt: new Date(Date.now() + 120000),
    })
  );
});

test("Conversations & messages: strictly restricted to participants", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const convId = "alice_123_bob_456";

  await assertSucceeds(
    alice.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      userAId: ALICE_UID,
      userAName: "Alice",
      userAHandle: "alice",
      userAAvatarKey: "violet",
      userBId: BOB_UID,
      userBName: "Bob",
      userBHandle: "bob",
      userBAvatarKey: "cyan",
      lastMessage: "Hey!",
      lastSenderId: ALICE_UID,
      unreadForA: 0,
      unreadForB: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("conversations").doc(convId).collection("messages").doc("msg_1").set({
      senderId: ALICE_UID,
      participantIds: [ALICE_UID, BOB_UID],
      kind: "text",
      text: "Hey Bob!",
      seenBy: [ALICE_UID],
      createdAt: now,
    })
  );

  // Bob can read and mark seen
  await assertSucceeds(
    bob.collection("conversations").doc(convId).collection("messages").where("participantIds", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bob.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      seenBy: [ALICE_UID, BOB_UID],
    })
  );

  // Charlie cannot read or write
  await assertFails(charlie.collection("conversations").doc(convId).get());
  await assertFails(
    charlie.collection("conversations").doc(convId).collection("messages").doc("msg_1").get()
  );
});

test("Notifications & reports: scoped to recipient/reporter", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("notifications").doc("n1").set({
      recipientUid: BOB_UID,
      actorUid: ALICE_UID,
      actorHandle: "alice",
      actorName: "Alice",
      kind: "like",
      targetPostId: "post_1",
      previewText: "liked your reel",
      read: false,
      createdAt: now,
    })
  );
  await assertFails(bob.collection("notifications").where("recipientUid", "==", ALICE_UID).get());
  await assertSucceeds(bob.collection("notifications").where("recipientUid", "==", BOB_UID).get());
  await assertSucceeds(bob.collection("notifications").doc("n1").update({ read: true }));

  await assertSucceeds(
    alice.collection("reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      targetType: "post",
      targetId: "post_1",
      reason: "Spam",
      status: "open",
      createdAt: now,
    })
  );
  await assertFails(bob.collection("reports").doc("rep_1").get());
});
