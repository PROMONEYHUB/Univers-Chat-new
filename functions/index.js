const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { onRequest } = require("firebase-functions/v2/https");
const { logger } = require("firebase-functions");
const admin = require("firebase-admin");
const { getFirestore } = require("firebase-admin/firestore");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-pulsecha-e97cfd46-bc45-4fb2-80d8-677c380a25e2";
const FUNCTION_REGION = "asia-east1";
const MAX_MULTICAST_TOKENS = 500;
const INVALID_TOKEN_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
]);

/**
 * Helper: Merges FCM tokens from users/{userId}/private/settings and users/{userId}.
 */
async function getMergedUserTokens(db, userId) {
  const tokenSet = new Set();
  const refsToUpdate = [];
  let notificationsEnabled = true;
  let blockedUserIds = [];

  // 1. Check canonical private settings document
  const privateDoc = await db.collection("users").doc(userId).collection("private").doc("settings").get();
  if (privateDoc.exists) {
    const pData = privateDoc.data() || {};
    if (pData.notificationsEnabled === false) notificationsEnabled = false;
    if (Array.isArray(pData.blockedUserIds)) {
      blockedUserIds = blockedUserIds.concat(pData.blockedUserIds);
    }
    const pTokens = Array.isArray(pData.fcmTokens) ? pData.fcmTokens : [];
    pTokens.forEach((t) => {
      if (typeof t === "string" && t.trim().length > 0) tokenSet.add(t.trim());
    });
    refsToUpdate.push(privateDoc.ref);
  }

  // 2. Check canonical users document
  const userDoc = await db.collection("users").doc(userId).get();
  if (userDoc.exists) {
    const uData = userDoc.data() || {};
    if (uData.notificationsEnabled === false) notificationsEnabled = false;
    if (Array.isArray(uData.blockedUserIds)) {
      blockedUserIds = blockedUserIds.concat(uData.blockedUserIds);
    }
    const uTokens = Array.isArray(uData.fcmTokens) ? uData.fcmTokens : [];
    uTokens.forEach((t) => {
      if (typeof t === "string" && t.trim().length > 0) tokenSet.add(t.trim());
    });
    refsToUpdate.push(userDoc.ref);
  }

  return {
    tokens: Array.from(tokenSet),
    notificationsEnabled,
    blockedUserIds: Array.from(new Set(blockedUserIds)),
    refsToUpdate,
  };
}

/**
 * Helper: Prunes invalid or expired FCM registration tokens from all associated user documents.
 */
async function pruneStaleTokens(staleTokensByRefMap) {
  for (const [ref, tokens] of staleTokensByRefMap.entries()) {
    if (!tokens || tokens.length === 0) continue;
    await ref.update({
      fcmTokens: admin.firestore.FieldValue.arrayRemove(...tokens),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    }).catch((err) => {
      logger.warn(`Failed to prune stale tokens from ${ref.path}:`, err);
    });
  }
}

/**
 * 1. Contact Discovery Trigger:
 * Fired whenever a new user profile is created. Alerts existing contacts who have
 * the user's phone hash in their uploaded contact hashes.
 */
exports.notifyContactsOnUserJoined = onDocumentCreated(
  {
    document: "users/{userId}",
    database: DATABASE_ID,
    region: FUNCTION_REGION,
  },
  async (event) => {
    const snapshot = event.data;
    if (!snapshot) {
      logger.warn("No snapshot payload in users create event.");
      return;
    }

    const newUserId = event.params.userId;
    const newProfile = snapshot.data() || {};
    const phoneHash = typeof newProfile.phoneHash === "string" ? newProfile.phoneHash.trim() : "";

    if (!phoneHash || phoneHash.length !== 64) {
      logger.info(`User ${newUserId} created without a valid phoneHash; skipping contact alerts.`);
      return;
    }

    const displayName =
      typeof newProfile.displayName === "string" && newProfile.displayName.trim().length > 0
        ? newProfile.displayName.trim()
        : "Your contact";

    const db = getFirestore(DATABASE_ID);

    const [matchingPrivateSnap, matchingUsersSnap] = await Promise.all([
      db.collectionGroup("private").where("contactHashes", "array-contains", phoneHash).get(),
      db.collection("users").where("contactHashes", "array-contains", phoneHash).get(),
    ]);

    const recipientUidSet = new Set();
    matchingPrivateSnap.docs.forEach((doc) => {
      const parentUserRef = doc.ref.parent && doc.ref.parent.parent;
      if (parentUserRef && parentUserRef.id) recipientUidSet.add(parentUserRef.id);
    });
    matchingUsersSnap.docs.forEach((doc) => recipientUidSet.add(doc.id));

    if (recipientUidSet.size === 0) {
      logger.info(`No existing users had contact hash matching new user ${newUserId}.`);
      return;
    }

    const tokenEntries = [];
    for (const recipientUid of recipientUidSet) {
      if (recipientUid === newUserId) continue;

      const userTokens = await getMergedUserTokens(db, recipientUid);
      if (!userTokens.notificationsEnabled || userTokens.blockedUserIds.includes(newUserId)) {
        continue;
      }

      for (const token of userTokens.tokens) {
        tokenEntries.push({
          token,
          refsToUpdate: userTokens.refsToUpdate,
        });
      }
    }

    if (tokenEntries.length === 0) {
      logger.info(`Matched ${recipientUidSet.size} user(s) for ${newUserId}, but none had active FCM tokens.`);
      return;
    }

    const messaging = admin.messaging();
    const staleTokensByRef = new Map();
    let successCount = 0;
    let failureCount = 0;

    const dataPayload = {
      type: "contact_joined",
      joinedUserId: String(newUserId),
      joinedDisplayName: String(displayName),
      title: `${displayName} joined Univers Chat!`,
      body: "Say hello — your contact is now on Univers Chat with end-to-end encrypted messaging.",
    };

    for (let i = 0; i < tokenEntries.length; i += MAX_MULTICAST_TOKENS) {
      const batch = tokenEntries.slice(i, i + MAX_MULTICAST_TOKENS);
      const tokens = batch.map((entry) => entry.token);

      // Data-only push for Android; rich notification for WebPush
      const response = await messaging.sendEachForMulticast({
        tokens,
        data: dataPayload,
        android: {
          priority: "high",
        },
        webpush: {
          notification: {
            title: `${displayName} joined Univers Chat!`,
            body: "Say hello — your contact is now on Univers Chat with end-to-end encrypted messaging.",
            icon: "/universchat_logo_512.png",
          },
          headers: { Urgency: "high" },
          data: dataPayload,
        },
      });

      successCount += response.successCount;
      failureCount += response.failureCount;

      response.responses.forEach((sendResult, idx) => {
        if (!sendResult.success) {
          const errorCode = sendResult.error && sendResult.error.code;
          if (errorCode && INVALID_TOKEN_CODES.has(errorCode)) {
            const entry = batch[idx];
            entry.refsToUpdate.forEach((ref) => {
              if (!staleTokensByRef.has(ref)) {
                staleTokensByRef.set(ref, []);
              }
              staleTokensByRef.get(ref).push(entry.token);
            });
          }
        }
      });
    }

    await pruneStaleTokens(staleTokensByRef);
    logger.info(`Contact-joined push alerts for ${newUserId}: ${successCount} sent, ${failureCount} failed.`);
  }
);

/**
 * 2. Real-Time Message Created Trigger:
 * Fired whenever a new message document is created in chats/{conversationId}/messages/{messageId}.
 *
 * Requirements:
 * - Checks conversation.mutedBy[uid] === true (map, not mutedUserIds array). Skips muted users completely.
 * - Sends DATA-ONLY pushes for Android (NO top-level 'notification' block) with priority: "high",
 *   ensuring MyFirebaseMessagingService always wakes up and executes onMessageReceived even in background/killed states.
 * - Keeps rich webpush notification payloads intact for web clients.
 */
exports.notifyOnMessageCreated = onDocumentCreated(
  {
    document: "chats/{conversationId}/messages/{messageId}",
    database: DATABASE_ID,
    region: FUNCTION_REGION,
  },
  async (event) => {
    const snapshot = event.data;
    if (!snapshot) return;

    const messageData = snapshot.data() || {};
    const conversationId = event.params.conversationId;
    const messageId = event.params.messageId;
    const senderId = messageData.senderId;

    if (!senderId || !conversationId) return;

    const db = getFirestore(DATABASE_ID);

    // 1. Fetch conversation metadata
    const convDoc = await db.collection("chats").doc(conversationId).get();
    if (!convDoc.exists) return;

    const convData = convDoc.data() || {};
    const participantIds = Array.isArray(convData.members)
      ? convData.members
      : Array.isArray(convData.participantIds)
        ? convData.participantIds
        : [];
    const isGroup = convData.type === "group";
    const convTitle = convData.name || convData.title || "Group Chat";

    // Muted users map: mutedBy[uid] === true
    const mutedBy = (convData.mutedBy && typeof convData.mutedBy === "object") ? convData.mutedBy : {};

    // Filter out sender and any participant who has MUTED this conversation
    const recipients = participantIds.filter((uid) => uid !== senderId && mutedBy[uid] !== true);
    if (recipients.length === 0) {
      logger.info(`Message ${messageId} in ${conversationId}: no eligible unmuted recipients.`);
      return;
    }

    const senderName = messageData.senderName || "Someone";
    const msgType = messageData.type || "text";
    let bodyPreview = "";
    if (msgType === "image") {
      bodyPreview = "📷 Photo";
    } else if (msgType === "audio") {
      bodyPreview = "🎤 Voice message";
    } else if (msgType === "poll") {
      bodyPreview = `📊 Poll: ${messageData.pollQuestion || "Vote now"}`;
    } else if (messageData.isEncrypted) {
      bodyPreview = "🔒 Encrypted message";
    } else {
      bodyPreview = typeof messageData.text === "string" ? messageData.text.slice(0, 120) : "New message";
    }

    const notificationTitle = isGroup ? `${senderName} in ${convTitle}` : senderName;

    const tokenEntries = [];
    for (const recipientUid of recipients) {
      const userTokens = await getMergedUserTokens(db, recipientUid);

      if (!userTokens.notificationsEnabled || userTokens.blockedUserIds.includes(senderId)) {
        continue;
      }

      for (const token of userTokens.tokens) {
        tokenEntries.push({
          token,
          refsToUpdate: userTokens.refsToUpdate,
        });
      }
    }

    if (tokenEntries.length === 0) return;

    const messaging = admin.messaging();
    const staleTokensByRef = new Map();

    const dataPayload = {
      type: "message",
      conversationId: String(conversationId),
      messageId: String(messageId),
      senderId: String(senderId),
      senderName: String(senderName),
      conversationTitle: String(convTitle),
      isGroup: String(isGroup),
      text: String(bodyPreview),
      timestamp: String(Date.now()),
    };

    for (let i = 0; i < tokenEntries.length; i += MAX_MULTICAST_TOKENS) {
      const batch = tokenEntries.slice(i, i + MAX_MULTICAST_TOKENS);
      const tokens = batch.map((e) => e.token);

      // CRITICAL: DATA-ONLY payload for Android. No top-level 'notification' block.
      // This forces Android OS to invoke MyFirebaseMessagingService.onMessageReceived()
      // directly, even when the application process is terminated/killed or in Doze mode.
      const response = await messaging.sendEachForMulticast({
        tokens,
        data: dataPayload,
        android: {
          priority: "high",
        },
        webpush: {
          notification: {
            title: notificationTitle,
            body: bodyPreview,
            icon: "/universchat_logo_512.png",
            badge: "/universchat_logo_512.png",
            tag: `conv-${conversationId}`,
          },
          headers: {
            Urgency: "high",
            TTL: "86400",
          },
          data: dataPayload,
        },
      });

      response.responses.forEach((res, idx) => {
        if (!res.success && res.error && INVALID_TOKEN_CODES.has(res.error.code)) {
          const entry = batch[idx];
          if (entry) {
            entry.refsToUpdate.forEach((ref) => {
              if (!staleTokensByRef.has(ref)) {
                staleTokensByRef.set(ref, []);
              }
              staleTokensByRef.get(ref).push(entry.token);
            });
          }
        }
      });
    }

    await pruneStaleTokens(staleTokensByRef);

    // Record server-side push dispatch timestamp
    await snapshot.ref.update({
      pushSentAt: admin.firestore.FieldValue.serverTimestamp(),
      pushSent: true,
    }).catch((err) => {
      logger.warn(`Failed to update pushSent on message ${messageId}:`, err);
    });
  }
);

/**
 * 3. Real-Time Incoming Call Created Trigger:
 * Fired whenever a call document is created in calls/{callId}.
 * Requirements:
 * - isVideoCall: (callData.callType === "video" || callData.isVideoCall === true).
 * - Sends high-priority data payload with 30-second TTL to wake up lockscreen UI and service workers.
 */
exports.notifyOnCallSessionCreated = onDocumentCreated(
  {
    document: "calls/{callId}",
    database: DATABASE_ID,
    region: FUNCTION_REGION,
  },
  async (event) => {
    const snapshot = event.data;
    if (!snapshot) return;

    const callData = snapshot.data() || {};
    const callId = event.params.callId;
    const { callerId, calleeId, callerName, callerPhotoUrl, callType, status, channelName, conversationId } = callData;

    if (status !== "ringing" || !calleeId) return;

    const isVideoCall = callType === "video" || callData.isVideoCall === true;

    const db = getFirestore(DATABASE_ID);
    const calleeTokens = await getMergedUserTokens(db, calleeId);

    if (calleeTokens.blockedUserIds.includes(callerId) || calleeTokens.tokens.length === 0) {
      logger.info(`Call ${callId}: callee ${calleeId} is blocked or has no active tokens.`);
      return;
    }

    const messaging = admin.messaging();
    const dataPayload = {
      type: "call_incoming",
      callId: String(callId),
      callerId: String(callerId || ""),
      callerName: String(callerName || "Incoming Call"),
      callerPhotoUrl: String(callerPhotoUrl || ""),
      isVideoCall: String(Boolean(isVideoCall)),
      channelName: String(channelName || callId),
      conversationId: String(conversationId || ""),
      declineToken: String(callData.declineToken || ""),
    };

    const response = await messaging.sendEachForMulticast({
      tokens: calleeTokens.tokens,
      data: dataPayload,
      android: {
        priority: "high",
        ttl: 30 * 1000,
      },
      webpush: {
        headers: {
          Urgency: "high",
          TTL: "30",
        },
        data: dataPayload,
      },
    });

    const staleTokensByRef = new Map();
    response.responses.forEach((res, idx) => {
      if (!res.success && res.error && INVALID_TOKEN_CODES.has(res.error.code)) {
        const token = calleeTokens.tokens[idx];
        calleeTokens.refsToUpdate.forEach((ref) => {
          if (!staleTokensByRef.has(ref)) {
            staleTokensByRef.set(ref, []);
          }
          staleTokensByRef.get(ref).push(token);
        });
      }
    });

    await pruneStaleTokens(staleTokensByRef);
    logger.info(`Call incoming push sent for call ${callId}: ${response.successCount} succeeded, ${response.failureCount} failed.`);
  }
);

/**
 * 4. Call Session Status Updated Trigger:
 * When a call is ended, cancelled, declined, or missed, sends an instant data push
 * so active ringtones and full-screen incoming call notifications dismiss immediately.
 */
exports.notifyOnCallSessionUpdated = onDocumentUpdated(
  {
    document: "calls/{callId}",
    database: DATABASE_ID,
    region: FUNCTION_REGION,
  },
  async (event) => {
    const afterSnap = event.data.after;
    if (!afterSnap) return;

    const callData = afterSnap.data() || {};
    const status = callData.status;

    if (!["ended", "cancelled", "declined", "missed"].includes(status)) return;

    const calleeId = callData.calleeId;
    const callerId = callData.callerId;
    const callId = event.params.callId;

    const db = getFirestore(DATABASE_ID);
    const targetUids = [calleeId, callerId].filter(Boolean);
    const allTokens = new Set();
    const allRefs = [];

    for (const uid of targetUids) {
      const userTokens = await getMergedUserTokens(db, uid);
      userTokens.tokens.forEach((t) => allTokens.add(t));
      allRefs.push(...userTokens.refsToUpdate);
    }

    if (allTokens.size === 0) return;

    const messaging = admin.messaging();
    await messaging.sendEachForMulticast({
      tokens: Array.from(allTokens),
      data: {
        type: "call_ended",
        callId: String(callId),
        status: String(status),
      },
      android: { priority: "high", ttl: 10 * 1000 },
      webpush: { headers: { Urgency: "high", TTL: "10" } },
    });
  }
);

/**
 * 5. Secure Web Decline HTTPS Endpoint:
 * Allows web service workers or push actions to securely settle an incoming call
 * to "declined" using admin privileges, avoiding unauthenticated Firestore REST failures.
 * Requires a cryptographically random declineToken generated during call creation.
 */
exports.declineCallWeb = onRequest(
  {
    region: FUNCTION_REGION,
    cors: [
      /localhost/,
      /\.web\.app$/,
      /\.firebaseapp\.com$/,
      /\.run\.app$/,
      "https://ais-dev-yoon2hvx4jdqixycdcu2pl-491219220289.asia-east1.run.app",
      "https://ais-pre-yoon2hvx4jdqixycdcu2pl-491219220289.asia-east1.run.app",
    ],
  },
  async (req, res) => {
    try {
      const callId = req.query.callId || req.body?.callId;
      const token = req.query.token || req.body?.token;

      if (!callId) {
        res.status(400).json({ error: "Missing callId parameter" });
        return;
      }

      const db = getFirestore(DATABASE_ID);
      const callRef = db.collection("calls").doc(callId);
      const callSnap = await callRef.get();

      if (!callSnap.exists) {
        res.status(404).json({ error: "Call document not found" });
        return;
      }

      const callData = callSnap.data() || {};

      // Authenticate request using declineToken stored in call session
      if (!callData.declineToken || !token || token !== callData.declineToken) {
        logger.warn(`Unauthorized attempt to decline call ${callId} with invalid or missing declineToken.`);
        res.status(403).json({ error: "Forbidden: invalid or missing declineToken" });
        return;
      }

      if (callData.status !== "ringing") {
        res.status(200).json({ status: callData.status, message: "Call already settled" });
        return;
      }

      await callRef.update({
        status: "declined",
        endedBy: callData.calleeId || "callee_web",
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });

      logger.info(`Web decline endpoint settled call ${callId} to declined with verified declineToken.`);
      res.status(200).json({ success: true, callId, status: "declined" });
    } catch (err) {
      logger.error("Failed to decline call via endpoint:", err);
      res.status(500).json({ error: "Internal server error" });
    }
  }
);
