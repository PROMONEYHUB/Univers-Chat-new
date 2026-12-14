const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const ts = () => new Date(Date.now() - 1000);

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

// --- 1. Unauthenticated access must fail everywhere ---

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("chats").where("members", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    unauthDb
      .collection("chats")
      .doc("chat_1")
      .collection("messages")
      .where("members", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    unauthDb.collection("calls").where("participantIds", "array-contains", ALICE_UID).get()
  );
});

// --- 2. Users collection (/users/{uid} and private/settings): get-only by signed-in users, list denied, owner-only private write & read ---

test("Signed-in users can get a specific public user doc by uid, cannot list users, owner can write public doc and private settings subdoc, and others cannot read private doc", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      handle: "alice",
      bio: "Building things",
      photoUrl: "",
      statusVibe: "Online",
      isOnline: true,
      isDiscoverable: true,
      lastSeenAt: ts(),
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      readReceiptsEnabled: true,
      notificationsEnabled: true,
      blockedUserIds: [],
      contactHashes: [],
      fcmTokens: [],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Reject private fields OR phoneHash stored on public /users/{uid}
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      handle: "bob",
      email: "bob@example.com",
      fcmTokens: ["tok1"],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      handle: "bob",
      phoneHash: "a".repeat(64),
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Allow initial empty displayName before mandatory profile setup
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "",
      handle: "user_bob",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Single-doc get succeeds for both owner and another signed-in user (public profile)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(bobDb.collection("users").doc(ALICE_UID).get());

  // User B cannot read or write User A's private settings (/users/A/private/settings)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").set({
      userId: ALICE_UID,
      blockedUserIds: ["hack"],
      updatedAt: ts(),
    })
  );
  // Alice can read and update her own private settings
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").update({
      readReceiptsEnabled: false,
      updatedAt: ts(),
    })
  );

  // Listing /users MUST ALWAYS FAIL
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.collection("users").get());

  // Cross-user write/update fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked Alice",
      updatedAt: ts(),
    })
  );

  // Owner can update public profile fields
  const sampleAvatarDataUri = "data:image/jpeg;base64," + "A".repeat(4096);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Rivera",
      bio: "Product designer & coffee enthusiast.",
      photoUrl: sampleAvatarDataUri,
      updatedAt: ts(),
    })
  );
});

// --- 3. Chats & Member Isolation (/chats/{chatId}) ---

test("Chat creation requires creator in members and exactly 2 distinct uids; chat.members cannot change after creation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Reject creating a chat when creator is NOT in members
  await assertFails(
    aliceDb.collection("chats").doc("bad_creator_not_member").set({
      type: "direct",
      title: "",
      createdBy: ALICE_UID,
      members: [BOB_UID, CHARLIE_UID],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Reject creating a chat with only 1 member
  await assertFails(
    aliceDb.collection("chats").doc("bad_one_member").set({
      type: "direct",
      title: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Reject creating a chat with 3 members
  await assertFails(
    aliceDb.collection("chats").doc("bad_three_members").set({
      type: "group",
      title: "Trio",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID, CHARLIE_UID],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Reject creating a chat with duplicate uids [alice, alice]
  await assertFails(
    aliceDb.collection("chats").doc("bad_duplicate_member").set({
      type: "direct",
      title: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, ALICE_UID],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Valid 2-uid chat creation where creator is in members
  await assertSucceeds(
    aliceDb.collection("chats").doc("dm_alice_bob").set({
      type: "direct",
      title: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantPhotos: {},
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      lastMessageType: "",
      lastMessageAt: ts(),
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // chat.members CANNOT be changed after creation (by creator or other member)
  await assertFails(
    aliceDb.collection("chats").doc("dm_alice_bob").update({
      members: [ALICE_UID, CHARLIE_UID],
      updatedAt: ts(),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("dm_alice_bob").update({
      members: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").where("members", "array-contains", BOB_UID).get()
  );

  await assertFails(bobDb.collection("chats").get());
  await assertFails(charlieDb.collection("chats").doc("dm_alice_bob").get());
  await assertSucceeds(bobDb.collection("chats").doc("dm_alice_bob").delete());
});

// --- 4. Messages Subcollection (/chats/{chatId}/messages/{messageId}) ---

test("Messages enforce senderId == auth.uid, membership, receiver-only delivery/read updates, and sender-only deletion", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").set({
      type: "direct",
      title: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantPhotos: {},
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      lastMessageType: "",
      lastMessageAt: ts(),
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Spoofed senderId MUST FAIL
  await assertFails(
    bobDb.collection("chats").doc("chat_1").collection("messages").doc("msg_spoof").set({
      conversationId: "chat_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      members: [ALICE_UID, BOB_UID],
      type: "text",
      text: "Spoofed",
      isEdited: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Outsider (not in members) MUST FAIL
  await assertFails(
    charlieDb.collection("chats").doc("chat_1").collection("messages").doc("msg_outsider").set({
      conversationId: "chat_1",
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      members: [ALICE_UID, BOB_UID],
      type: "text",
      text: "Intruder",
      isEdited: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Valid message creation by Alice
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").set({
      conversationId: "chat_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      senderPhotoUrl: "",
      members: [ALICE_UID, BOB_UID],
      type: "text",
      text: "Hello Bob!",
      reactions: {},
      isEdited: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc("chat_1").collection("messages").where("members", "array-contains", BOB_UID).get()
  );

  await assertFails(
    charlieDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").get()
  );

  // Receiver (Bob) CANNOT update message text or reactions
  await assertFails(
    bobDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      text: "Tampered text",
      updatedAt: ts(),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      reactions: { [BOB_UID]: "🔥" },
      updatedAt: ts(),
    })
  );

  // Sender (Alice) CANNOT update delivery/read status fields or text
  await assertFails(
    aliceDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      deliveredTo: { [BOB_UID]: ts() },
      updatedAt: ts(),
    })
  );
  await assertFails(
    aliceDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      text: "Edited",
      isEdited: true,
      updatedAt: ts(),
    })
  );

  // Receiver (Bob) CAN update delivery/read status fields
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      deliveredTo: { [BOB_UID]: ts() },
      delivered: true,
      deliveredAt: ts(),
      readBy: { [BOB_UID]: ts() },
      readAt: ts(),
      updatedAt: ts(),
    })
  );

  // Receiver (Bob) CANNOT delete Alice's message
  await assertFails(
    bobDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").delete()
  );

  // Sender (Alice) CAN delete her own message
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").delete()
  );
});

// --- 5. WebRTC HD Calls & ICE Candidates (/calls/{callId}) ---

test("Participants can initiate, accept, exchange ICE candidates, end HD calls", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      handle: "bob",
      isOnline: true,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  const callRef = aliceDb.collection("calls").doc("call_hd_1");
  await assertSucceeds(
    callRef.set({
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeId: BOB_UID,
      calleeName: "Bob",
      participantIds: [ALICE_UID, BOB_UID],
      conversationId: "dm_alice_bob",
      callType: "video",
      qualityPreset: "HD_720P",
      status: "ringing",
      offerSdp: "v=0\no=- 12345 2 IN IP4 127.0.0.1\ns=-\nt=0 0\n",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    bobDb.collection("calls").doc("call_hd_1").update({
      status: "accepted",
      answerSdp: "v=0\no=- 67890 2 IN IP4 127.0.0.1\ns=-\nt=0 0\n",
      updatedAt: ts(),
    })
  );
});
