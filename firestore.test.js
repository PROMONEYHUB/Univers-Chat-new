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
  await assertFails(unauthDb.collection("user_profiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("conversations").doc("c1").get());
});

// --- 2. Users collection (/users/{uid}): get-only by signed-in users, list denied, write owner-only ---

test("Signed-in users can get a specific user doc by uid, cannot list users, and can only write their own doc", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      handle: "alice",
      bio: "Building things",
      photoUrl: "",
      statusVibe: "Online",
      isOnline: true,
      isDiscoverable: true,
      readReceiptsEnabled: true,
      notificationsEnabled: true,
      blockedUserIds: [],
      lastSeenAt: ts(),
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Single-doc get succeeds for both owner and another signed-in user (e.g. phone UID lookup)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(bobDb.collection("users").doc(ALICE_UID).get());

  // Listing /users MUST ALWAYS FAIL (even with filters)
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").where("isDiscoverable", "==", true).get());

  // Cross-user create/update/delete fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Spoof",
      handle: "spoof",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked Alice",
      updatedAt: ts(),
    })
  );
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());

  // Owner can update displayName, bio, and compressed JPEG data-URI profile picture
  const sampleAvatarDataUri = "data:image/jpeg;base64," + "A".repeat(4096);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Rivera",
      bio: "Product designer & coffee enthusiast.",
      photoUrl: sampleAvatarDataUri,
      updatedAt: ts(),
    })
  );

  // Oversized profile picture (> 60,000 chars) or ghost fields fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      photoUrl: "data:image/jpeg;base64," + "A".repeat(60000),
      updatedAt: ts(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: ts(),
    })
  );
});

// --- 3. Legacy collections denied by default ---

test("Legacy collections user_profiles, private_users, and conversations are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("user_profiles").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("private_users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("conversations").doc("c1").get());
});

// --- 4. Chats & Member Isolation (/chats/{chatId}) ---

test("Members can create, query, and update chat; non-members are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Non-existent doc get fails (strict member check without resource == null loophole)
  await assertFails(aliceDb.collection("chats").doc("dm_alice_bob").get());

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

  // Member query aligned with rule succeeds
  await assertSucceeds(
    bobDb.collection("chats").where("members", "array-contains", BOB_UID).get()
  );

  // Unfiltered query fails
  await assertFails(bobDb.collection("chats").get());

  // Charlie (non-member) cannot read or update
  await assertFails(charlieDb.collection("chats").doc("dm_alice_bob").get());
  await assertFails(
    charlieDb.collection("chats").doc("dm_alice_bob").update({
      lastMessageText: "Intruder",
      updatedAt: ts(),
    })
  );

  // Bob can mark read (Action 2)
  await assertSucceeds(
    bobDb.collection("chats").doc("dm_alice_bob").update({
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      updatedAt: ts(),
    })
  );

  // Bob cannot mutate immutable createdBy
  await assertFails(
    bobDb.collection("chats").doc("dm_alice_bob").update({
      createdBy: BOB_UID,
      updatedAt: ts(),
    })
  );

  // Charlie (non-member) cannot delete DM; Bob (member) can delete DM
  await assertFails(charlieDb.collection("chats").doc("dm_alice_bob").delete());
  await assertSucceeds(bobDb.collection("chats").doc("dm_alice_bob").delete());
});

// --- 5. Messages Subcollection (/chats/{chatId}/messages/{messageId}) ---

test("Members can send, react, vote on polls, edit own text, while non-members and spoofers fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("chats").doc("group_1").set({
      type: "group",
      title: "Design Club",
      topic: "Weekly sync",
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

  // Alice sends text message
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc("group_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        conversationId: "group_1",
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

  // Bob queries messages with members filter
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc("group_1")
      .collection("messages")
      .where("members", "array-contains", BOB_UID)
      .get()
  );

  // Charlie cannot read or send messages into group_1
  await assertFails(
    charlieDb
      .collection("chats")
      .doc("group_1")
      .collection("messages")
      .doc("msg_1")
      .get()
  );
  await assertFails(
    charlieDb
      .collection("chats")
      .doc("group_1")
      .collection("messages")
      .doc("msg_bad")
      .set({
        conversationId: "group_1",
        senderId: CHARLIE_UID,
        senderName: "Charlie",
        members: [ALICE_UID, BOB_UID, CHARLIE_UID],
        type: "text",
        text: "Bypass",
        isEdited: false,
        createdAt: ts(),
        updatedAt: ts(),
      })
  );

  // Bob can react to Alice's message (Action 2)
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc("group_1")
      .collection("messages")
      .doc("msg_1")
      .update({
        reactions: { [BOB_UID]: "🔥" },
        updatedAt: ts(),
      })
  );

  // Bob CANNOT edit Alice's message text
  await assertFails(
    bobDb
      .collection("chats")
      .doc("group_1")
      .collection("messages")
      .doc("msg_1")
      .update({
        text: "Edited by Bob",
        isEdited: true,
        updatedAt: ts(),
      })
  );

  // Alice CAN edit her own text message (Action 1)
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc("group_1")
      .collection("messages")
      .doc("msg_1")
      .update({
        text: "Hello Bob! (updated)",
        isEdited: true,
        updatedAt: ts(),
      })
  );

  // Alice creates a poll message and Bob votes (Action 3)
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc("group_1")
      .collection("messages")
      .doc("poll_1")
      .set({
        conversationId: "group_1",
        senderId: ALICE_UID,
        senderName: "Alice",
        members: [ALICE_UID, BOB_UID],
        type: "poll",
        text: "Coffee spot?",
        pollQuestion: "Coffee spot?",
        pollOptions: ["Blue Bottle", "Sightglass"],
        pollVotes: {},
        isEdited: false,
        createdAt: ts(),
        updatedAt: ts(),
      })
  );

  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc("group_1")
      .collection("messages")
      .doc("poll_1")
      .update({
        pollVotes: { [BOB_UID]: "0" },
        updatedAt: ts(),
      })
  );

  // Bob cannot delete Alice's message; Alice can delete her own
  await assertFails(
    bobDb
      .collection("chats")
      .doc("group_1")
      .collection("messages")
      .doc("msg_1")
      .delete()
  );
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc("group_1")
      .collection("messages")
      .doc("msg_1")
      .delete()
  );
});

// --- 6. WebRTC HD Calls & ICE Candidates (/calls/{callId}/candidates/{candidateId}) ---

test("Participants can initiate, accept, exchange ICE candidates, end HD calls; outsiders and post-terminal updates fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Seed Bob's user doc because call creation verifies callee exists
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

  await assertFails(bobDb.collection("calls").get());
  await assertSucceeds(
    bobDb.collection("calls").where("participantIds", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("calls").doc("call_hd_1").get());

  await assertSucceeds(
    bobDb.collection("calls").doc("call_hd_1").update({
      status: "accepted",
      answerSdp: "v=0\no=- 67890 2 IN IP4 127.0.0.1\ns=-\nt=0 0\n",
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("calls")
      .doc("call_hd_1")
      .collection("candidates")
      .doc("ice_a1")
      .set({
        callId: "call_hd_1",
        senderId: ALICE_UID,
        participantIds: [ALICE_UID, BOB_UID],
        sdpMid: "0",
        sdpMLineIndex: 0,
        candidate: "candidate:1 1 UDP 2122252543 192.168.1.10 54321 typ host",
        createdAt: ts(),
      })
  );

  await assertSucceeds(
    bobDb.collection("calls").doc("call_hd_1").update({
      status: "ended",
      endedBy: BOB_UID,
      updatedAt: ts(),
    })
  );

  await assertFails(
    aliceDb.collection("calls").doc("call_hd_1").update({
      qualityPreset: "HD_720P",
      updatedAt: ts(),
    })
  );
});

// --- 7. Self-Healing Migration for Legacy Backend-Created User Docs ---

test("Owner can migrate legacy /users/{uid} into canonical schema and immutability locks after migration", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      phoneNumber: "+919706150227",
      displayName: "Member 0227",
      photoUrl: "",
      authProvider: "phone_otp",
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Bob CANNOT overwrite Alice's legacy user document
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hijacked",
      handle: "hijacked",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Alice CAN replace her legacy /users/{uid} with canonical schema
  const migratedCreatedAt = new Date(Date.now() - 5000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "+919706150227",
      displayName: "Member 0227",
      handle: "member0227",
      bio: "Hey there! I'm on Univers Chat.",
      photoUrl: "",
      statusVibe: "Available",
      isOnline: true,
      isDiscoverable: true,
      readReceiptsEnabled: true,
      notificationsEnabled: true,
      blockedUserIds: [],
      contactHashes: [],
      fcmTokens: [],
      lastSeenAt: ts(),
      createdAt: migratedCreatedAt,
      updatedAt: ts(),
    })
  );

  // Once migrated, normal online presence update succeeds and createdAt is immutable
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isOnline: false,
      lastSeenAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
});

// --- 8. Tapback Reactions, Voice Notes, Read Receipts & Typing ---

test("Members can react, update own typingBy/lastReadAt, and send audioUrl voice notes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("chats").doc("dm_social").set({
      type: "direct",
      title: "",
      topic: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantPhotos: {},
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      typingBy: {},
      lastReadAt: {},
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc("dm_social").update({
      [`typingBy.${ALICE_UID}`]: ts(),
      updatedAt: ts(),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("dm_social").update({
      [`typingBy.${ALICE_UID}`]: ts(),
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc("dm_social").update({
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      [`lastReadAt.${BOB_UID}`]: ts(),
      updatedAt: ts(),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("dm_social").update({
      [`lastReadAt.${ALICE_UID}`]: ts(),
      updatedAt: ts(),
    })
  );

  const storageAudioUrl =
    "https://firebasestorage.googleapis.com/v0/b/universchat.appspot.com/o/voice_messages%2Falice_123%2Fdm_social%2Fnote.m4a?alt=media";
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc("dm_social")
      .collection("messages")
      .doc("m_voice_1")
      .set({
        conversationId: "dm_social",
        senderId: ALICE_UID,
        senderName: "Alice",
        members: [ALICE_UID, BOB_UID],
        type: "audio",
        text: storageAudioUrl,
        audioUrl: storageAudioUrl,
        audioDurationSec: 14,
        reactions: {},
        isEdited: false,
        createdAt: ts(),
        updatedAt: ts(),
      })
  );

  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc("dm_social")
      .collection("messages")
      .doc("m_voice_1")
      .update({
        [`reactions.${BOB_UID}`]: "❤️",
        updatedAt: ts(),
      })
  );
});
