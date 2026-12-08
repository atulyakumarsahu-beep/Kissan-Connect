const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_farmer_01";
const BOB_UID = "bob_farmer_02";
const CHARLIE_UID = "charlie_farmer_03";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPublicFarmerPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Ramesh Mohanty",
    state: "Odisha",
    district: "Cuttack",
    village: "Athagarh",
    crops: ["Paddy", "Turmeric"],
    farmSizeAcres: 4.5,
    farmingType: "ORGANIC",
    preferredLanguage: "or",
    accountStatus: "active",
    mobileVerified: true,
    bio: "Growing heirloom paddy and organic haldi.",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validFarmerPrivatePayload(uid, mobile = "+919876543210") {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    mobileNumber: mobile,
    email: `${uid}@example.com`,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users: denied on all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("publicFarmers").where("accountStatus", "==", "active").get());
  await assertFails(unauthDb.collection("posts").where("visibility", "==", "community").get());
  await assertFails(unauthDb.collection("farmerPrivate").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("superAdmin").doc("config").get());
});

test("Farmer onboarding: public profile, private PII isolation, and mobile uniqueness", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 4000);

  // Alice claims mobile number, creates private PII and public farmer profile
  await assertSucceeds(
    aliceDb.collection("mobileRegistry").doc("919876543210").set({
      ownerUid: ALICE_UID,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("farmerPrivate").doc(ALICE_UID).set(validFarmerPrivatePayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("publicFarmers").doc(ALICE_UID).set(validPublicFarmerPayload(ALICE_UID))
  );

  // Bob cannot claim Alice's already-registered mobile number
  await assertFails(
    bobDb.collection("mobileRegistry").doc("919876543210").set({
      ownerUid: BOB_UID,
      createdAt: now,
    })
  );

  // Bob cannot read or modify Alice's private PII
  await assertFails(bobDb.collection("farmerPrivate").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("farmerPrivate").doc(ALICE_UID).update({ mobileNumber: "+919999999999" }));

  // Bob CAN list publicFarmers with matching accountStatus filter, CANNOT list unfiltered
  await assertSucceeds(
    bobDb.collection("publicFarmers").where("accountStatus", "==", "active").get()
  );
  await assertFails(bobDb.collection("publicFarmers").get());

  // Shadow update / ghost field rejection on publicFarmers
  await assertFails(
    aliceDb.collection("publicFarmers").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid partial update by Alice succeeds
  await assertSucceeds(
    aliceDb.collection("publicFarmers").doc(ALICE_UID).update({
      bio: "Updated organic farming bio",
      preferredLanguage: "hi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Kisan Feed posts, likes, comments & query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Seed Alice and Bob as registered farmers
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("publicFarmers").doc(ALICE_UID).set(validPublicFarmerPayload(ALICE_UID));
    await db.collection("publicFarmers").doc(BOB_UID).set(validPublicFarmerPayload(BOB_UID, { displayName: "Sita Devi" }));
  });

  // Alice creates a valid community post
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_01").set({
      authorId: ALICE_UID,
      authorName: "Ramesh Mohanty",
      authorLocation: "Athagarh, Cuttack",
      category: "CROP_ADVICE",
      cropTag: "Paddy",
      content: "Applied neem cake before transplanting paddy seedlings. Zero stem borer issues so far.",
      visibility: "community",
      likesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can query community posts with matching visibility filter, fails without filter
  await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "community").get());
  await assertFails(bobDb.collection("posts").get());

  // Bob cannot edit Alice's post content
  await assertFails(
    bobDb.collection("posts").doc("post_01").update({
      content: "Hijacked content",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can like the post and increment likesCount by +1
  await assertSucceeds(
    bobDb.collection("posts").doc("post_01").collection("likes").doc(BOB_UID).set({
      userId: BOB_UID,
      postId: "post_01",
      postVisibility: "community",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_01").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot jump likesCount by +100
  await assertFails(
    bobDb.collection("posts").doc("post_01").update({
      likesCount: 101,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can comment and list comments with postVisibility filter
  await assertSucceeds(
    bobDb.collection("posts").doc("post_01").collection("comments").doc("c_1").set({
      postId: "post_01",
      postVisibility: "community",
      authorId: BOB_UID,
      authorName: "Sita Devi",
      authorLocation: "Athagarh, Cuttack",
      text: "Great tip Ramesh ji! What dosage per acre did you use?",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_01").collection("comments").where("postVisibility", "==", "community").get()
  );
});

test("Kisan Messenger: participant isolation & message security", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const chatId = `${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      participantUids: [ALICE_UID, BOB_UID],
      userAId: ALICE_UID,
      userAName: "Ramesh Mohanty",
      userBId: BOB_UID,
      userBName: "Sita Devi",
      lastMessage: "Namaskar! Is paddy seed available?",
      lastSenderId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "Ramesh Mohanty",
      participantUids: [ALICE_UID, BOB_UID],
      text: "Namaskar! Is paddy seed available?",
      createdAt: now,
    })
  );

  // Alice can query her chats & messages
  await assertSucceeds(
    aliceDb.collection("chats").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").where("participantUids", "array-contains", ALICE_UID).get()
  );

  // Charlie (non-participant) cannot read chat, read msg_1, run unfiltered list, or query Alice's messages
  await assertFails(charlieDb.collection("chats").doc(chatId).get());
  await assertFails(charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").get());
  await assertFails(charlieDb.collection("chats").doc(chatId).collection("messages").get());
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_hack").set({
      chatId,
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      participantUids: [ALICE_UID, CHARLIE_UID],
      text: "Sneak in",
      createdAt: now,
    })
  );
});

test("SuperAdmin protection: client writes are strictly blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("superAdmin").doc("config").set({
      superAdminUid: ALICE_UID,
      initializedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("superAdmin").doc("config").get());
});
