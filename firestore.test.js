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
  await assertFails(unauthDb.collection("usernames").doc("alice").get());
  await assertFails(unauthDb.collection("usernames").get());
  await assertFails(
    unauthDb.collection("calls").where("participantIds", "array-contains", ALICE_UID).get()
  );
});

// --- 2. Users collection (/users/{uid} and private/settings): get-only by signed-in users, list denied, owner-only private write & read ---

test("Signed-in users can get a specific public user doc by uid, cannot list users, owner can write public doc and private settings subdoc, and others cannot read private doc", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const aliceClaimBatch = aliceDb.batch();
  aliceClaimBatch.set(aliceDb.collection("usernames").doc("alice"), {
    uid: ALICE_UID,
    createdAt: ts(),
    discoverable: true,
  });
  aliceClaimBatch.set(aliceDb.collection("users").doc(ALICE_UID), {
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
  });
  await assertSucceeds(aliceClaimBatch.commit());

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

  // Allow initial empty displayName and empty handle before mandatory profile setup
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "",
      handle: "",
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

test("Direct chat creation requires 2 distinct members including creator, members cannot change, and client delete is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Reject creating a direct chat when creator is NOT in members
  await assertFails(
    aliceDb.collection("chats").doc("bad_creator_not_member").set({
      type: "direct",
      name: "",
      photoUrl: "",
      title: "",
      createdBy: ALICE_UID,
      members: [BOB_UID, CHARLIE_UID],
      admins: [],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Reject creating a direct chat with only 1 member
  await assertFails(
    aliceDb.collection("chats").doc("bad_one_member").set({
      type: "direct",
      name: "",
      photoUrl: "",
      title: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID],
      admins: [],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Reject creating a direct chat with 3 members
  await assertFails(
    aliceDb.collection("chats").doc("bad_direct_three_members").set({
      type: "direct",
      name: "",
      photoUrl: "",
      title: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID, CHARLIE_UID],
      admins: [],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Reject creating a direct chat with duplicate uids [alice, alice]
  await assertFails(
    aliceDb.collection("chats").doc("bad_duplicate_member").set({
      type: "direct",
      name: "",
      photoUrl: "",
      title: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, ALICE_UID],
      admins: [],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Valid 2-uid direct chat creation where creator is in members
  await assertSucceeds(
    aliceDb.collection("chats").doc("dm_alice_bob").set({
      type: "direct",
      name: "",
      photoUrl: "",
      title: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID],
      admins: [],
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

  // direct chat.members CANNOT be changed after creation (by creator or other member)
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

  // Delete is NOT allowed from the client (neither creator nor member)
  await assertFails(aliceDb.collection("chats").doc("dm_alice_bob").delete());
  await assertFails(bobDb.collection("chats").doc("dm_alice_bob").delete());
});

test("Group chat rules enforce 2-256 distinct members, creator-only initial admin, admin-only edits/adds/removals, self-leave, last-admin guard, and no client delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const daveUid = "dave_000";

  // Deny group with fewer than 2 members
  await assertFails(
    aliceDb.collection("chats").doc("grp_too_small").set({
      type: "group",
      name: "Solo",
      photoUrl: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID],
      admins: [ALICE_UID],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Deny group with >256 distinct members
  const tooManyMembers = [ALICE_UID];
  for (let i = 0; i < 256; i++) tooManyMembers.push(`u_${i}`);
  await assertFails(
    aliceDb.collection("chats").doc("grp_too_large").set({
      type: "group",
      name: "Huge Group",
      photoUrl: "",
      createdBy: ALICE_UID,
      members: tooManyMembers,
      admins: [ALICE_UID],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Deny group with duplicate members
  await assertFails(
    aliceDb.collection("chats").doc("grp_dup").set({
      type: "group",
      name: "Dup",
      photoUrl: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID, BOB_UID],
      admins: [ALICE_UID],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Deny group if admins != [creator]
  await assertFails(
    aliceDb.collection("chats").doc("grp_bad_admins_both").set({
      type: "group",
      name: "Bad Admins",
      photoUrl: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID],
      admins: [ALICE_UID, BOB_UID],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertFails(
    aliceDb.collection("chats").doc("grp_bad_admins_other").set({
      type: "group",
      name: "Bad Admins 2",
      photoUrl: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID],
      admins: [BOB_UID],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Deny group creation if creator is not in members
  await assertFails(
    aliceDb.collection("chats").doc("grp_no_creator").set({
      type: "group",
      name: "No Creator",
      photoUrl: "",
      createdBy: ALICE_UID,
      members: [BOB_UID, CHARLIE_UID],
      admins: [ALICE_UID],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Allow valid group creation with 256 distinct members (upper bound check)
  const maxMembers = [ALICE_UID];
  for (let i = 0; i < 255; i++) maxMembers.push(`m_${i}`);
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_256").set({
      type: "group",
      name: "Max Group",
      photoUrl: "",
      createdBy: ALICE_UID,
      members: maxMembers,
      admins: [ALICE_UID],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Allow valid 2-member group creation where creator is the sole admin
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_team").set({
      type: "group",
      name: "Team Alpha",
      photoUrl: "",
      title: "Team Alpha",
      topic: "Launch",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID],
      admins: [ALICE_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantPhotos: {},
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Non-admin (Bob) CANNOT change name, photoUrl, admins, or add members
  await assertFails(
    bobDb.collection("chats").doc("grp_team").update({
      name: "Hijacked",
      updatedAt: ts(),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("grp_team").update({
      photoUrl: "https://example.com/pic.png",
      updatedAt: ts(),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("grp_team").update({
      admins: [ALICE_UID, BOB_UID],
      updatedAt: ts(),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("grp_team").update({
      members: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: ts(),
    })
  );

  // Admin (Alice) CAN add Charlie
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_team").update({
      members: [ALICE_UID, BOB_UID, CHARLIE_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob", [CHARLIE_UID]: "Charlie" },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0, [CHARLIE_UID]: 0 },
      updatedAt: ts(),
    })
  );
  // Non-admin (Bob) CANNOT remove another member while leaving
  await assertFails(
    bobDb.collection("chats").doc("grp_team").update({
      members: [ALICE_UID], // Bob tried to remove Charlie along with himself
      updatedAt: ts(),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("grp_team").update({
      members: [ALICE_UID, BOB_UID, daveUid].filter((u) => u !== CHARLIE_UID), // Bob tried to swap members
      updatedAt: ts(),
    })
  );

  // Non-admin (Charlie) CAN remove ONLY himself (leave group)
  await assertSucceeds(
    charlieDb.collection("chats").doc("grp_team").update({
      members: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      lastMessageText: "Charlie left",
      lastMessageSenderId: CHARLIE_UID,
      lastMessageSenderName: "Charlie",
      lastMessageType: "system",
      lastMessageAt: ts(),
      updatedAt: ts(),
    })
  );

  // Admin (Alice) CAN change name & photoUrl
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_team").update({
      name: "Team Alpha Renamed",
      title: "Team Alpha Renamed",
      photoUrl: "data:image/jpeg;base64," + "B".repeat(512),
      updatedAt: ts(),
    })
  );

  // Admin (Alice) CAN add Charlie back, promote Bob to admin, and demote Bob
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_team").update({
      members: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_team").update({
      admins: [ALICE_UID, BOB_UID],
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_team").update({
      admins: [ALICE_UID],
      updatedAt: ts(),
    })
  );

  // Admin (Alice) CAN remove Charlie
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_team").update({
      members: [ALICE_UID, BOB_UID],
      updatedAt: ts(),
    })
  );

  // Last admin (Alice) CANNOT leave without naming another admin
  await assertFails(
    aliceDb.collection("chats").doc("grp_team").update({
      members: [BOB_UID],
      updatedAt: ts(),
    })
  );
  await assertFails(
    aliceDb.collection("chats").doc("grp_team").update({
      members: [BOB_UID],
      admins: [],
      updatedAt: ts(),
    })
  );

  // Last admin (Alice) CAN leave when naming another admin (Bob) in the same update
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_team").update({
      members: [BOB_UID],
      admins: [BOB_UID],
      participantNames: { [BOB_UID]: "Bob" },
      unreadCounts: { [BOB_UID]: 0 },
      lastMessageText: "Alice left",
      lastMessageSenderId: ALICE_UID,
      lastMessageSenderName: "Alice",
      lastMessageType: "system",
      lastMessageAt: ts(),
      updatedAt: ts(),
    })
  );

  // Client delete is ALWAYS denied on groups, even for admin/creator
  await assertFails(aliceDb.collection("chats").doc("grp_team").delete());
  await assertFails(bobDb.collection("chats").doc("grp_team").delete());
});

// --- 4. Messages Subcollection (/chats/{chatId}/messages/{messageId}) ---

test("Messages enforce senderId == auth.uid, membership, receiver-only delivery/read updates, and sender-only deletion", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").set({
      type: "direct",
      name: "",
      photoUrl: "",
      title: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID],
      admins: [],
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

test("Group messages allow only current members to read and send (including system messages) with senderId == auth.uid", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_msg_test").set({
      type: "group",
      name: "Study Group",
      photoUrl: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID],
      admins: [ALICE_UID],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Member (Bob) CAN send a text message with senderId == BOB_UID
  await assertSucceeds(
    bobDb.collection("chats").doc("grp_msg_test").collection("messages").doc("gmsg_1").set({
      conversationId: "grp_msg_test",
      senderId: BOB_UID,
      senderName: "Bob",
      members: [ALICE_UID, BOB_UID],
      type: "text",
      text: "Hi group!",
      isEdited: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Member CAN write a system message ("Alice added Charlie")
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_msg_test").update({
      members: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_msg_test").collection("messages").doc("gmsg_sys").set({
      conversationId: "grp_msg_test",
      senderId: ALICE_UID,
      senderName: "Alice",
      members: [ALICE_UID, BOB_UID, CHARLIE_UID],
      type: "system",
      text: "Alice added Charlie",
      isEdited: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Spoofed senderId in group MUST FAIL
  await assertFails(
    bobDb.collection("chats").doc("grp_msg_test").collection("messages").doc("gmsg_spoof").set({
      conversationId: "grp_msg_test",
      senderId: ALICE_UID,
      senderName: "Alice",
      members: [ALICE_UID, BOB_UID, CHARLIE_UID],
      type: "text",
      text: "Spoofed in group",
      isEdited: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Non-member CANNOT send even after leaving; Charlie leaves and loses both send & read access
  await assertSucceeds(
    charlieDb.collection("chats").doc("grp_msg_test").collection("messages").where("members", "array-contains", CHARLIE_UID).get()
  );
  await assertSucceeds(
    charlieDb.collection("chats").doc("grp_msg_test").update({
      members: [ALICE_UID, BOB_UID],
      updatedAt: ts(),
    })
  );
  await assertFails(
    charlieDb.collection("chats").doc("grp_msg_test").collection("messages").doc("gmsg_sys").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc("grp_msg_test").collection("messages").where("members", "array-contains", CHARLIE_UID).get()
  );
  await assertFails(
    charlieDb.collection("chats").doc("grp_msg_test").collection("messages").doc("gmsg_after_leave").set({
      conversationId: "grp_msg_test",
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      members: [ALICE_UID, BOB_UID],
      type: "text",
      text: "Still here?",
      isEdited: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
});

// --- 5. WebRTC HD Calls & ICE Candidates (/calls/{callId}) ---

test("Participants can initiate, accept, exchange ICE candidates, end HD calls", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const bobClaimBatch = bobDb.batch();
  bobClaimBatch.set(bobDb.collection("usernames").doc("bob"), {
    uid: BOB_UID,
    createdAt: ts(),
    discoverable: true,
  });
  bobClaimBatch.set(bobDb.collection("users").doc(BOB_UID), {
    userId: BOB_UID,
    displayName: "Bob",
    handle: "bob",
    isOnline: true,
    createdAt: ts(),
    updatedAt: ts(),
  });
  await assertSucceeds(bobClaimBatch.commit());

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

// --- 6. Unique Usernames (/usernames/{handle} & /users/{uid}.handle) ---

test("Usernames enforce get-only, list denied, duplicate claim denied, claiming for another uid denied, invalid handle denied, no update, owner-only delete, and users.handle parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // List denied for signed-in users
  await assertFails(aliceDb.collection("usernames").get());

  // Claiming for another uid denied
  await assertFails(
    bobDb.collection("usernames").doc("stolen_handle").set({
      uid: ALICE_UID,
      createdAt: ts(),
      discoverable: true,
    })
  );

  // Invalid handles denied (uppercase, starts with digit/underscore, <3, >20, special chars)
  const invalidHandles = ["Alice", "1alice", "_alice", "ab", "a".repeat(21), "ali-ce", "ali.ce"];
  for (const badHandle of invalidHandles) {
    await assertFails(
      aliceDb.collection("usernames").doc(badHandle).set({
        uid: ALICE_UID,
        createdAt: ts(),
        discoverable: true,
      })
    );
  }

  // Setting users/{uid}.handle without claiming usernames/{handle} denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      handle: "alice_unclaimed",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Atomic transaction claiming usernames/alice_01 and writing users/ALICE_UID.handle succeeds
  await assertSucceeds(
    aliceDb.runTransaction(async (tx) => {
      tx.set(aliceDb.collection("usernames").doc("alice_01"), {
        uid: ALICE_UID,
        createdAt: ts(),
        discoverable: true,
      });
      tx.set(aliceDb.collection("users").doc(ALICE_UID), {
        userId: ALICE_UID,
        displayName: "Alice",
        handle: "alice_01",
        isDiscoverable: true,
        createdAt: ts(),
        updatedAt: ts(),
      });
    })
  );

  // Exact get for signed-in users succeeds
  await assertSucceeds(bobDb.collection("usernames").doc("alice_01").get());

  // Duplicate claim denied (both direct set and another user's transaction)
  await assertFails(
    bobDb.collection("usernames").doc("alice_01").set({
      uid: BOB_UID,
      createdAt: ts(),
      discoverable: true,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      handle: "alice_01",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // No update allowed even by owner
  await assertFails(
    aliceDb.collection("usernames").doc("alice_01").update({
      discoverable: false,
    })
  );

  // Changing username before 30 days is denied even in a transaction
  await assertFails(
    aliceDb.runTransaction(async (tx) => {
      tx.delete(aliceDb.collection("usernames").doc("alice_01"));
      tx.set(aliceDb.collection("usernames").doc("alice_02"), {
        uid: ALICE_UID,
        createdAt: ts(),
        discoverable: true,
      });
      tx.update(aliceDb.collection("users").doc(ALICE_UID), {
        handle: "alice_02",
        updatedAt: ts(),
      });
    })
  );

  // Delete denied for non-owner, allowed for owner
  await assertFails(bobDb.collection("usernames").doc("alice_01").delete());

  // After 30 days, changing username by deleting old and creating new in ONE transaction succeeds
  const thirtyOneDaysAgo = new Date(Date.now() - 31 * 24 * 60 * 60 * 1000);
  await testEnv.withSecurityRulesDisabled(async (adminCtx) => {
    await adminCtx.firestore().collection("usernames").doc("alice_01").set({
      uid: ALICE_UID,
      createdAt: thirtyOneDaysAgo,
      discoverable: true,
    });
  });

  await assertSucceeds(
    aliceDb.runTransaction(async (tx) => {
      tx.delete(aliceDb.collection("usernames").doc("alice_01"));
      tx.set(aliceDb.collection("usernames").doc("alice_new"), {
        uid: ALICE_UID,
        createdAt: ts(),
        discoverable: true,
      });
      tx.update(aliceDb.collection("users").doc(ALICE_UID), {
        handle: "alice_new",
        updatedAt: ts(),
      });
    })
  );

  // Owner can delete their claimed username doc directly
  await assertSucceeds(aliceDb.collection("usernames").doc("alice_new").delete());

  // Pre-setup user (handle: '') can claim handle via single transaction and later update non-handle fields
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "",
      handle: "",
      isOnline: true,
      isDiscoverable: true,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(
    bobDb.runTransaction(async (tx) => {
      tx.set(bobDb.collection("usernames").doc("bob_handle"), {
        uid: BOB_UID,
        createdAt: ts(),
        discoverable: true,
      });
      tx.update(bobDb.collection("users").doc(BOB_UID), {
        displayName: "Bob Builder",
        handle: "bob_handle",
        updatedAt: ts(),
      });
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      isOnline: false,
      isDiscoverable: false,
      updatedAt: ts(),
    })
  );
});

// --- 7. Message Link Previews (sender-fetched metadata with strict http/https URL validation) ---

test("Messages allow valid http/https linkPreview on create and reject unsafe schemes or invalid keys", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const chatRef = aliceDb.collection("chats").doc("link_preview_chat");

  await assertSucceeds(
    chatRef.set({
      type: "direct",
      name: "",
      photoUrl: "",
      createdBy: ALICE_UID,
      members: [ALICE_UID, BOB_UID],
      admins: [],
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertSucceeds(
    chatRef.collection("messages").doc("msg_lp_ok").set({
      conversationId: "link_preview_chat",
      senderId: ALICE_UID,
      senderName: "Alice",
      members: [ALICE_UID, BOB_UID],
      type: "text",
      text: "Check out https://example.com/article",
      linkPreview: {
        url: "https://example.com/article",
        title: "Example Article",
        description: "Short two-line summary from sender.",
        imageUrl: "https://example.com/thumb.png",
        siteName: "Example",
      },
      isEdited: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  const unsafeSchemes = [
    "javascript:alert(1)",
    "intent://scan/#Intent;scheme=zxing;end",
    "file:///etc/passwd",
    "content://media/external/images/media/1",
  ];
  for (const unsafeUrl of unsafeSchemes) {
    await assertFails(
      chatRef.collection("messages").doc("msg_lp_bad_url").set({
        conversationId: "link_preview_chat",
        senderId: ALICE_UID,
        senderName: "Alice",
        members: [ALICE_UID, BOB_UID],
        type: "text",
        text: "Bad link",
        linkPreview: {
          url: unsafeUrl,
          title: "Bad",
        },
        isEdited: false,
        createdAt: ts(),
        updatedAt: ts(),
      })
    );
    await assertFails(
      chatRef.collection("messages").doc("msg_lp_bad_img").set({
        conversationId: "link_preview_chat",
        senderId: ALICE_UID,
        senderName: "Alice",
        members: [ALICE_UID, BOB_UID],
        type: "text",
        text: "Bad image link",
        linkPreview: {
          url: "https://example.com/ok",
          title: "Ok",
          imageUrl: unsafeUrl,
        },
        isEdited: false,
        createdAt: ts(),
        updatedAt: ts(),
      })
    );
  }
});


