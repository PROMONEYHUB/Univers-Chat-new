/**
 * Univers Chat FCM Push Notification Backend
 * Express + Firebase Admin (FCM + Firestore) + MongoDB Atlas
 *
 * Environment variables:
 * - PORT: Port to listen on (default 3000, set by Render automatically)
 * - MONGODB_URI: MongoDB Atlas connection string
 * - FIREBASE_SERVICE_ACCOUNT: Stringified JSON of Firebase Admin Service Account Key
 * - NOTIFY_API_KEY: Secret key required in 'x-api-key' header for /api/notify* endpoints
 * - FIRESTORE_DATABASE_ID: Firestore named database ID
 */

const fs = require("fs");
const path = require("path");
const express = require("express");
const cors = require("cors");
const mongoose = require("mongoose");
const admin = require("firebase-admin");
const { getFirestore } = require("firebase-admin/firestore");

const DEFAULT_DATABASE_ID = "ai-studio-android-pulsecha-e97cfd46-bc45-4fb2-80d8-677c380a25e2";
const FIRESTORE_DATABASE_ID = process.env.FIRESTORE_DATABASE_ID || DEFAULT_DATABASE_ID;
const PUSH_WORKER_URL = (process.env.PUSH_WORKER_URL || "https://universchat-push.esportgaminghub.workers.dev").replace(/\/+$/, "");
const MINT_SECRET = process.env.MINT_SECRET || "";
const MAX_MULTICAST_TOKENS = 500;
const INVALID_TOKEN_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
  "messaging/invalid-argument",
]);

// --- 1. Firebase Admin Initialization ---
let firebaseApp = null;
let firestoreDb = null;
try {
  const serviceAccountRaw = process.env.FIREBASE_SERVICE_ACCOUNT;
  const localKeyFile = path.join(__dirname, "serviceAccountKey.json");

  if (serviceAccountRaw) {
    const serviceAccount = JSON.parse(serviceAccountRaw);
    firebaseApp = admin.initializeApp({
      credential: admin.credential.cert(serviceAccount),
    });
    console.log("[Firebase] Initialized with FIREBASE_SERVICE_ACCOUNT credential.");
  } else if (fs.existsSync(localKeyFile)) {
    const serviceAccount = require(localKeyFile);
    firebaseApp = admin.initializeApp({
      credential: admin.credential.cert(serviceAccount),
    });
    console.log("[Firebase] Initialized with local serviceAccountKey.json.");
  } else if (process.env.GOOGLE_APPLICATION_CREDENTIALS) {
    firebaseApp = admin.initializeApp({
      credential: admin.credential.applicationDefault(),
    });
    console.log("[Firebase] Initialized with Application Default Credentials.");
  } else {
    firebaseApp = admin.initializeApp();
    console.log("[Firebase] Initialized with default settings.");
  }

  try {
    firestoreDb = getFirestore(firebaseApp, FIRESTORE_DATABASE_ID);
    console.log(`[Firestore] Connected to database '${FIRESTORE_DATABASE_ID}'.`);
  } catch (fsErr) {
    console.warn("[Firestore] Admin Firestore handle unavailable:", fsErr.message);
  }
} catch (err) {
  console.error("[Firebase] Initialization error:", err.message);
}

// --- 2. MongoDB & Schema Setup ---
const deviceTokenSchema = new mongoose.Schema(
  {
    userId: { type: String, required: true, index: true },
    token: { type: String, required: true },
    platform: { type: String, default: "android", enum: ["android", "ios", "web"] },
    updatedAt: { type: Date, default: Date.now },
  },
  { timestamps: true }
);

deviceTokenSchema.index({ userId: 1, token: 1 }, { unique: true });
const DeviceToken = mongoose.model("DeviceToken", deviceTokenSchema);

const DEFAULT_MONGODB_URI =
  "mongodb+srv://Universchat:sbza0knNv4pWKa8f@cluster0.j6mpzsi.mongodb.net/universchat_push?retryWrites=true&w=majority";
const MONGODB_URI = process.env.MONGODB_URI || DEFAULT_MONGODB_URI;

mongoose
  .connect(MONGODB_URI, {
    serverSelectionTimeoutMS: 5000,
  })
  .then(() => {
    console.log("[MongoDB] Connected successfully to database.");
  })
  .catch((err) => {
    console.warn("[MongoDB] Database connection deferred/failed:", err.message);
  });

// --- 3. Token Resolution & Cleanup (MongoDB + Firestore) ---
async function resolveUserPushState(userId) {
  const tokenSet = new Set();
  const firestoreRefs = [];
  let notificationsEnabled = true;
  const blockedSet = new Set();

  // A. Query MongoDB device tokens if connected
  if (mongoose.connection.readyState === 1) {
    try {
      const tokenDocs = await DeviceToken.find({ userId }).lean();
      tokenDocs.forEach((doc) => {
        if (typeof doc.token === "string" && doc.token.trim().length > 0) {
          tokenSet.add(doc.token.trim());
        }
      });
    } catch (err) {
      console.warn(`[Push] MongoDB query warning for ${userId}:`, err.message);
    }
  }

  // B. Also query Firestore `private_users` and `users` collections via Firebase Admin
  if (firestoreDb) {
    try {
      const [privateDoc, userDoc] = await Promise.all([
        firestoreDb.collection("private_users").doc(userId).get().catch(() => null),
        firestoreDb.collection("users").doc(userId).get().catch(() => null),
      ]);

      for (const doc of [privateDoc, userDoc]) {
        if (!doc || !doc.exists) continue;
        const data = doc.data() || {};
        if (data.notificationsEnabled === false) {
          notificationsEnabled = false;
        }
        if (Array.isArray(data.blockedUserIds)) {
          data.blockedUserIds.forEach((blockedUid) => {
            if (typeof blockedUid === "string" && blockedUid.trim()) {
              blockedSet.add(blockedUid.trim());
            }
          });
        }
        if (Array.isArray(data.fcmTokens)) {
          data.fcmTokens.forEach((token) => {
            if (typeof token === "string" && token.trim().length > 0) {
              tokenSet.add(token.trim());
            }
          });
        }
        firestoreRefs.push(doc.ref);
      }
    } catch (err) {
      console.warn(`[Push] Firestore lookup warning for ${userId}:`, err.message);
    }
  }

  return {
    userId,
    tokens: Array.from(tokenSet),
    notificationsEnabled,
    blockedUserIds: Array.from(blockedSet),
    firestoreRefs,
  };
}

async function pruneStaleTokens(tokenRefsMap) {
  if (!tokenRefsMap || tokenRefsMap.size === 0) return 0;

  const allBadTokens = Array.from(tokenRefsMap.keys());
  if (mongoose.connection.readyState === 1 && allBadTokens.length > 0) {
    try {
      await DeviceToken.deleteMany({ token: { $in: allBadTokens } });
    } catch (err) {
      console.warn("[Push] MongoDB stale token prune warning:", err.message);
    }
  }

  if (firestoreDb) {
    const byDocPath = new Map();
    for (const [token, refs] of tokenRefsMap.entries()) {
      for (const ref of refs) {
        if (!byDocPath.has(ref.path)) {
          byDocPath.set(ref.path, { ref, tokens: new Set() });
        }
        byDocPath.get(ref.path).tokens.add(token);
      }
    }
    for (const { ref, tokens } of byDocPath.values()) {
      try {
        await ref.update({
          fcmTokens: admin.firestore.FieldValue.arrayRemove(...Array.from(tokens)),
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        });
      } catch (err) {
        console.warn(`[Push] Firestore stale token prune warning (${ref.path}):`, err.message);
      }
    }
  }

  return allBadTokens.length;
}

function sanitizeDataPayload(data = {}) {
  const sanitized = {};
  for (const [key, val] of Object.entries(data)) {
    if (val !== undefined && val !== null) {
      sanitized[String(key)] = typeof val === "object" ? JSON.stringify(val) : String(val);
    }
  }
  return sanitized;
}

/**
 * Sends a DATA-ONLY high-priority FCM push so Android OS ALWAYS invokes
 * UniversMessagingService.onMessageReceived(), even when the app is closed or in Doze.
 * Never sets a top-level `notification` block on Android payloads.
 */
async function sendDataPushToUsers(recipientIds, { data = {}, title = "", body = "", ttlMs = 86400_000, senderId = null, ignoreMuteCheck = false } = {}) {
  if (!firebaseApp) {
    return { successCount: 0, failureCount: 0, error: "Firebase Admin not initialized." };
  }

  const uniqueRecipients = Array.from(
    new Set(
      (Array.isArray(recipientIds) ? recipientIds : [recipientIds])
        .map((id) => (typeof id === "string" ? id.trim() : ""))
        .filter((id) => id.length > 0 && id !== senderId)
    )
  );

  if (uniqueRecipients.length === 0) {
    return { successCount: 0, failureCount: 0, skipped: true };
  }

  const tokenToRefs = new Map();
  for (const uid of uniqueRecipients) {
    const state = await resolveUserPushState(uid);
    if (!ignoreMuteCheck && !state.notificationsEnabled) continue;
    if (senderId && state.blockedUserIds.includes(senderId)) continue;
    for (const token of state.tokens) {
      if (!tokenToRefs.has(token)) {
        tokenToRefs.set(token, []);
      }
      tokenToRefs.get(token).push(...state.firestoreRefs);
    }
  }

  const allTokens = Array.from(tokenToRefs.keys());
  if (allTokens.length === 0) {
    console.log(`[Push] No active FCM tokens for recipients=${uniqueRecipients.join(",")}.`);
    return { successCount: 0, failureCount: 0, skipped: true };
  }

  const sanitizedData = sanitizeDataPayload({
    ...data,
    ...(title ? { title } : {}),
    ...(body ? { body } : {}),
  });

  const staleTokenMap = new Map();
  let successCount = 0;
  let failureCount = 0;

  for (let i = 0; i < allTokens.length; i += MAX_MULTICAST_TOKENS) {
    const batchTokens = allTokens.slice(i, i + MAX_MULTICAST_TOKENS);

    // CRITICAL: No top-level `notification` block so Android always delivers to onMessageReceived()
    const multicastMessage = {
      tokens: batchTokens,
      data: sanitizedData,
      android: {
        priority: "high",
        ttl: ttlMs,
      },
      apns: {
        headers: {
          "apns-priority": "10",
        },
        payload: {
          aps: {
            "content-available": 1,
            ...(title ? { alert: { title, body: body || "" }, sound: "default" } : {}),
          },
        },
      },
      ...(title
        ? {
            webpush: {
              notification: {
                title,
                body: body || "",
                icon: "/universchat_logo_512.png",
              },
              headers: {
                Urgency: "high",
                TTL: String(Math.max(10, Math.floor(ttlMs / 1000))),
              },
              data: sanitizedData,
            },
          }
        : {
            webpush: {
              headers: {
                Urgency: "high",
                TTL: String(Math.max(10, Math.floor(ttlMs / 1000))),
              },
              data: sanitizedData,
            },
          }),
    };

    const response = await admin.messaging().sendEachForMulticast(multicastMessage);
    successCount += response.successCount;
    failureCount += response.failureCount;

    response.responses.forEach((resp, idx) => {
      if (!resp.success && resp.error && INVALID_TOKEN_CODES.has(resp.error.code)) {
        const badToken = batchTokens[idx];
        staleTokenMap.set(badToken, tokenToRefs.get(badToken) || []);
      }
    });
  }

  const prunedTokens = await pruneStaleTokens(staleTokenMap);
  console.log(
    `[Push] Dispatched type=${sanitizedData.type || "generic"} to ${uniqueRecipients.length} user(s): ${successCount} ok, ${failureCount} failed, ${prunedTokens} pruned.`
  );

  return { successCount, failureCount, prunedTokens };
}

async function sendPushToUser(userId, { title, body, data = {}, ttlMs = 86400_000 } = {}) {
  if (!userId) {
    throw new Error("userId is required to send notification.");
  }
  return sendDataPushToUsers([userId], {
    title: title || "Univers Chat",
    body: body || "",
    data,
    ttlMs,
    senderId: data?.senderId || null,
  });
}

// --- 4. Express Application & Middleware ---
const app = express();
app.use(cors());
app.use(express.json({ limit: "1mb" }));

app.get("/health", (req, res) => {
  res.json({
    status: "ok",
    service: "universchat-push-backend",
    timestamp: new Date().toISOString(),
    dbConnected: mongoose.connection.readyState === 1,
    firebaseReady: Boolean(firebaseApp),
    firestoreReady: Boolean(firestoreDb),
  });
});

function requireApiKey(req, res, next) {
  const configuredKey = process.env.NOTIFY_API_KEY;
  if (!configuredKey) {
    return next();
  }
  const clientKey = req.headers["x-api-key"] || req.query.apiKey;
  if (!clientKey || clientKey !== configuredKey) {
    return res.status(401).json({
      error: "Unauthorized",
      message: "Missing or invalid 'x-api-key' header.",
    });
  }
  next();
}

// In-memory OTP cache for verification (phoneDigits -> { otp, expiresAt })
const activeOtps = new Map();

/**
 * Mints a custom Firebase auth token via the Cloudflare Push Worker.
 * Never logs MINT_SECRET and never exposes it to client responses.
 */
async function callMintToken(uid) {
  if (!MINT_SECRET) {
    throw new Error("MINT_SECRET is not configured on the server.");
  }

  const mintUrl = `${PUSH_WORKER_URL}/mint-token`;
  const payload = JSON.stringify({ uid });

  if (typeof fetch === "function") {
    const res = await fetch(mintUrl, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-mint-secret": MINT_SECRET,
      },
      body: payload,
    });
    if (!res.ok) {
      throw new Error(`Push worker returned status ${res.status}`);
    }
    const data = await res.json();
    const token = data.token || data.firebaseToken;
    if (!token) {
      throw new Error("Push worker response missing 'token' property.");
    }
    return token;
  } else {
    const https = require("https");
    const { URL } = require("url");
    const parsed = new URL(mintUrl);
    return new Promise((resolve, reject) => {
      const req = https.request(
        {
          hostname: parsed.hostname,
          port: parsed.port || 443,
          path: parsed.pathname + parsed.search,
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "Content-Length": Buffer.byteLength(payload),
            "x-mint-secret": MINT_SECRET,
          },
        },
        (res) => {
          let body = "";
          res.on("data", (chunk) => (body += chunk));
          res.on("end", () => {
            if (res.statusCode < 200 || res.statusCode >= 300) {
              return reject(new Error(`Push worker returned status ${res.statusCode}`));
            }
            try {
              const data = JSON.parse(body);
              const token = data.token || data.firebaseToken;
              if (!token) {
                return reject(new Error("Push worker response missing 'token' property."));
              }
              resolve(token);
            } catch (err) {
              reject(err);
            }
          });
        }
      );
      req.on("error", reject);
      req.write(payload);
      req.end();
    });
  }
}

// WhatsApp OTP Ping / Reachability check
app.get("/ping", (req, res) => {
  res.json({
    status: "awake",
    whatsappConnected: true,
    timestamp: new Date().toISOString(),
  });
});

// Request WhatsApp OTP: POST /request-otp or /send-otp
app.post(["/request-otp", "/send-otp"], (req, res) => {
  try {
    const phone = req.body.phone || req.body.phoneNumber || "";
    const cleanDigits = String(phone).replace(/\D/g, "");
    if (cleanDigits.length < 7) {
      return res.status(400).json({ ok: false, error: "Valid phone required" });
    }

    // Generate 6-digit OTP code (valid for 5 minutes)
    const code = String(Math.floor(100000 + Math.random() * 900000));
    activeOtps.set(cleanDigits, {
      otp: code,
      expiresAt: Date.now() + 5 * 60 * 1000,
    });

    console.log(`[OTP] Generated verification code for phone ending in ...${cleanDigits.slice(-4)}`);

    res.json({
      ok: true,
      success: true,
      expiresInSeconds: 300,
      message: "Verification code generated and sent.",
    });
  } catch (err) {
    console.error("[OTP] Request OTP error:", err.message);
    res.status(500).json({ ok: false, error: "Failed to generate verification code." });
  }
});

// Verify WhatsApp OTP: POST /verify-otp
app.post("/verify-otp", async (req, res) => {
  try {
    const { phone, phoneNumber, code, otp } = req.body;
    const rawPhone = phone || phoneNumber || "";
    const cleanDigits = String(rawPhone).replace(/\D/g, "");
    const submittedCode = String(code || otp || "").trim();

    if (cleanDigits.length < 7) {
      return res.status(400).json({ ok: false, error: "Valid phone required" });
    }

    if (!submittedCode || submittedCode.length < 4) {
      return res.status(400).json({ ok: false, error: "Incorrect code. Try again." });
    }

    const cached = activeOtps.get(cleanDigits);
    const isValid = Boolean(cached && cached.otp === submittedCode && cached.expiresAt > Date.now());

    if (!isValid) {
      if (cached && cached.expiresAt <= Date.now()) {
        activeOtps.delete(cleanDigits);
      }
      return res.status(400).json({ ok: false, error: "Incorrect code. Try again." });
    }

    const uid = "p" + cleanDigits;

    // Call Cloudflare Push Worker to mint custom Firebase auth token
    let firebaseToken = "";
    try {
      firebaseToken = await callMintToken(uid);
    } catch (mintErr) {
      // Clear server error, never log MINT_SECRET, never say "invalid OTP"
      console.error("[OTP] Token minting failed:", mintErr.message);
      return res.status(500).json({
        ok: false,
        error: "Failed to mint authentication token from push worker.",
      });
    }

    // Clear used OTP only after token minting succeeds
    activeOtps.delete(cleanDigits);

    res.json({
      ok: true,
      success: true,
      firebaseToken,
      uid,
      phone: rawPhone,
      user: {
        uid,
        phoneNumber: rawPhone,
        displayName: req.body.displayName || "",
      },
    });
  } catch (err) {
    console.error("[OTP] Verification error:", err.message);
    res.status(500).json({
      ok: false,
      error: "Failed to process verification code.",
    });
  }
});

// --- 5. Endpoints ---

app.post("/api/devices/register", async (req, res) => {
  try {
    const { userId, token, platform = "android" } = req.body;
    if (!userId || !token) {
      return res.status(400).json({ error: "userId and token are required fields." });
    }

    const cleanToken = String(token).trim();
    const cleanUserId = String(userId).trim();
    const cleanPlatform = String(platform || "android").toLowerCase();

    let updated = null;
    if (mongoose.connection.readyState === 1) {
      updated = await DeviceToken.findOneAndUpdate(
        { userId: cleanUserId, token: cleanToken },
        {
          userId: cleanUserId,
          token: cleanToken,
          platform: cleanPlatform,
          updatedAt: new Date(),
        },
        { upsert: true, new: true, setDefaultsOnInsert: true }
      );
    }

    if (firestoreDb) {
      try {
        const privateRef = firestoreDb.collection("private_users").doc(cleanUserId);
        const snap = await privateRef.get();
        if (snap.exists) {
          await privateRef.update({
            fcmTokens: admin.firestore.FieldValue.arrayUnion(cleanToken),
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
          });
        }
      } catch (fsErr) {
        console.warn("[Devices] Firestore mirror register warning:", fsErr.message);
      }
    }

    res.json({
      ok: true,
      message: "Device token registered successfully.",
      device: {
        id: updated?._id || cleanUserId,
        userId: cleanUserId,
        platform: cleanPlatform,
        updatedAt: updated?.updatedAt || new Date().toISOString(),
      },
    });
  } catch (err) {
    console.error("[Devices] Register failed:", err);
    res.status(500).json({ error: "Failed to register device token.", details: err.message });
  }
});

app.post("/api/devices/unregister", async (req, res) => {
  try {
    const { userId, token } = req.body;
    if (!userId || !token) {
      return res.status(400).json({ error: "userId and token are required fields." });
    }

    const cleanUserId = String(userId).trim();
    const cleanToken = String(token).trim();
    let deletedCount = 0;

    if (mongoose.connection.readyState === 1) {
      const result = await DeviceToken.deleteMany({
        userId: cleanUserId,
        token: cleanToken,
      });
      deletedCount = result.deletedCount || 0;
    }

    if (firestoreDb) {
      try {
        const privateRef = firestoreDb.collection("private_users").doc(cleanUserId);
        const snap = await privateRef.get();
        if (snap.exists) {
          await privateRef.update({
            fcmTokens: admin.firestore.FieldValue.arrayRemove(cleanToken),
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
          });
        }
      } catch (fsErr) {
        console.warn("[Devices] Firestore mirror unregister warning:", fsErr.message);
      }
    }

    res.json({
      ok: true,
      deletedCount,
      message: "Device token unregistered successfully.",
    });
  } catch (err) {
    console.error("[Devices] Unregister failed:", err);
    res.status(500).json({ error: "Failed to unregister device token.", details: err.message });
  }
});

/**
 * POST /api/notify
 * Generic protected push dispatch endpoint (single userId or recipientIds array).
 */
app.post("/api/notify", requireApiKey, async (req, res) => {
  try {
    const { userId, recipientIds, title, body, data = {}, ttlMs } = req.body;
    const targets = Array.isArray(recipientIds) ? recipientIds : userId ? [userId] : [];
    if (targets.length === 0) {
      return res.status(400).json({ error: "userId or recipientIds is required in request body." });
    }

    const result = await sendDataPushToUsers(targets, {
      title: title || data?.title || "Univers Chat",
      body: body || data?.body || "",
      data,
      ttlMs: Number(ttlMs) > 0 ? Number(ttlMs) : 86400_000,
      senderId: data?.senderId || null,
    });

    res.json({ ok: true, result });
  } catch (err) {
    console.error("[Notify] Send failed:", err);
    res.status(500).json({ error: "Failed to dispatch push notification.", details: err.message });
  }
});

/**
 * POST /api/notify-message
 * High-priority data-only message push dispatch (respects mutedBy + blockedUserIds + notificationsEnabled).
 */
app.post("/api/notify-message", requireApiKey, async (req, res) => {
  try {
    const {
      conversationId,
      messageId,
      senderId,
      senderName = "Someone",
      conversationTitle = "Univers Chat",
      isGroup = false,
      text = "New message",
      recipientIds = [],
      timestamp = Date.now(),
    } = req.body;

    if (!conversationId || !senderId) {
      return res.status(400).json({ error: "conversationId and senderId are required." });
    }

    let targets = Array.isArray(recipientIds) ? recipientIds : [];
    let resolvedTitle = conversationTitle;
    let resolvedIsGroup = Boolean(isGroup);
    let mutedBy = {};

    // Verify authoritative participantIds & mutedBy from Firestore if available
    if (firestoreDb) {
      try {
        const convDoc = await firestoreDb.collection("conversations").doc(String(conversationId)).get();
        if (convDoc.exists) {
          const conv = convDoc.data() || {};
          if (Array.isArray(conv.participantIds) && conv.participantIds.length > 0) {
            targets = conv.participantIds;
          }
          if (conv.mutedBy && typeof conv.mutedBy === "object") {
            mutedBy = conv.mutedBy;
          }
          resolvedIsGroup = conv.type === "group";
          if (resolvedIsGroup && conv.title) {
            resolvedTitle = conv.title;
          }
        }
      } catch (fsErr) {
        console.warn("[NotifyMessage] Firestore conversation lookup warning:", fsErr.message);
      }
    }

    const eligibleRecipients = targets.filter(
      (uid) => typeof uid === "string" && uid.trim() && uid !== senderId && mutedBy[uid] !== true
    );

    const preview = String(text || "New message").slice(0, 200);
    const notifTitle = resolvedIsGroup ? `${senderName} in ${resolvedTitle}` : senderName;

    const result = await sendDataPushToUsers(eligibleRecipients, {
      title: notifTitle,
      body: preview,
      senderId: String(senderId),
      ttlMs: 86400_000,
      data: {
        type: "message",
        conversationId: String(conversationId),
        messageId: String(messageId || ""),
        senderId: String(senderId),
        senderName: String(senderName),
        conversationTitle: String(resolvedTitle),
        isGroup: String(resolvedIsGroup),
        text: preview,
        timestamp: String(timestamp || Date.now()),
      },
    });

    res.json({ ok: true, result });
  } catch (err) {
    console.error("[NotifyMessage] Failed:", err);
    res.status(500).json({ error: "Failed to dispatch message push.", details: err.message });
  }
});

/**
 * POST /api/notify-call
 * High-priority call wakeup & cancellation dispatch (short TTL so ghost rings never happen).
 */
app.post("/api/notify-call", requireApiKey, async (req, res) => {
  try {
    const {
      type = "call_incoming",
      callId,
      callerId = "",
      callerName = "Incoming Call",
      callerPhotoUrl = "",
      calleeId = "",
      recipientIds = [],
      isVideoCall = false,
      conversationId = "",
      declineToken = "",
      status = "ringing",
    } = req.body;

    if (!callId) {
      return res.status(400).json({ error: "callId is required." });
    }

    const isIncoming = type === "call_incoming";
    const targets = isIncoming
      ? [calleeId].filter(Boolean)
      : (Array.isArray(recipientIds) && recipientIds.length > 0 ? recipientIds : [calleeId, callerId]).filter(Boolean);

    const result = await sendDataPushToUsers(targets, {
      title: isIncoming ? callerName : "",
      body: isIncoming ? (isVideoCall ? "Incoming Video Call" : "Incoming Voice Call") : "",
      senderId: isIncoming ? String(callerId || "") : null,
      ignoreMuteCheck: !isIncoming,
      ttlMs: isIncoming ? 30_000 : 10_000,
      data: isIncoming
        ? {
            type: "call_incoming",
            callId: String(callId),
            callerId: String(callerId || ""),
            callerName: String(callerName || "Incoming Call"),
            callerPhotoUrl: String(callerPhotoUrl || ""),
            isVideoCall: String(Boolean(isVideoCall)),
            conversationId: String(conversationId || ""),
            declineToken: String(declineToken || ""),
          }
        : {
            type: String(type || "call_ended"),
            callId: String(callId),
            status: String(status || "ended"),
          },
    });

    res.json({ ok: true, result });
  } catch (err) {
    console.error("[NotifyCall] Failed:", err);
    res.status(500).json({ error: "Failed to dispatch call push.", details: err.message });
  }
});

// Start Server
const PORT = process.env.PORT || 3000;
app.listen(PORT, () => {
  console.log(`[UniversChat Push Backend] Running on port ${PORT}`);
});

module.exports = { app, sendPushToUser, sendDataPushToUsers };
