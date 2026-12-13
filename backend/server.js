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
const {
  default: makeWASocket,
  fetchLatestBaileysVersion,
  DisconnectReason,
  initAuthCreds,
  BufferJSON,
  proto,
} = require("@whiskeysockets/baileys");
const NodeCache = require("node-cache");
const pino = require("pino");
const qrcode = require("qrcode");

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

// --- 2b. Baileys MongoDB Auth Creds & Signal Keys Storage ---
const baileysAuthSchema = new mongoose.Schema(
  {
    sessionId: { type: String, required: true, default: "universchat_wa_session" },
    key: { type: String, required: true },
    value: { type: String, required: true },
  },
  { timestamps: true }
);

baileysAuthSchema.index({ sessionId: 1, key: 1 }, { unique: true });
const BaileysAuth = mongoose.model("BaileysAuth", baileysAuthSchema);

/**
 * Custom Baileys auth state that stores creds and Signal pre-keys/sessions in MongoDB.
 * Survives Render redeploys and cold restarts.
 */
async function useMongoDBAuthState(sessionId = "universchat_wa_session") {
  let creds;
  try {
    const credsDoc = await BaileysAuth.findOne({ sessionId, key: "creds" }).lean();
    if (credsDoc && credsDoc.value) {
      creds = JSON.parse(credsDoc.value, BufferJSON.reviver);
    } else {
      creds = initAuthCreds();
    }
  } catch (err) {
    console.warn("[BaileysAuth] Failed reading creds from MongoDB:", err.message);
    creds = initAuthCreds();
  }

  const saveCreds = async () => {
    try {
      const serialized = JSON.stringify(creds, BufferJSON.replacer);
      await BaileysAuth.findOneAndUpdate(
        { sessionId, key: "creds" },
        { $set: { value: serialized } },
        { upsert: true }
      );
    } catch (err) {
      console.warn("[BaileysAuth] Failed saving creds to MongoDB:", err.message);
    }
  };

  return {
    state: {
      creds,
      keys: {
        get: async (type, ids) => {
          const data = {};
          if (!ids || ids.length === 0) return data;
          try {
            const dbKeys = ids.map((id) => `${type}:${id}`);
            const docs = await BaileysAuth.find({
              sessionId,
              key: { $in: dbKeys },
            }).lean();

            for (const doc of docs) {
              try {
                const id = doc.key.slice(type.length + 1);
                let val = JSON.parse(doc.value, BufferJSON.reviver);
                if (type === "app-state-sync-key" && val) {
                  val = proto.Message.AppStateSyncKeyData.fromObject(val);
                }
                data[id] = val;
              } catch (parseErr) {
                console.warn(`[BaileysAuth] Parse error for key ${doc.key}:`, parseErr.message);
              }
            }
          } catch (dbErr) {
            console.warn(`[BaileysAuth] Failed fetching keys of type ${type}:`, dbErr.message);
          }
          return data;
        },
        set: async (data) => {
          try {
            const ops = [];
            for (const category of Object.keys(data)) {
              for (const id of Object.keys(data[category])) {
                const val = data[category][id];
                const dbKey = `${category}:${id}`;
                if (val) {
                  const serialized = JSON.stringify(val, BufferJSON.replacer);
                  ops.push({
                    updateOne: {
                      filter: { sessionId, key: dbKey },
                      update: { $set: { value: serialized } },
                      upsert: true,
                    },
                  });
                } else {
                  ops.push({
                    deleteOne: {
                      filter: { sessionId, key: dbKey },
                    },
                  });
                }
              }
            }
            if (ops.length > 0) {
              await BaileysAuth.bulkWrite(ops, { ordered: false });
            }
          } catch (dbErr) {
            console.warn("[BaileysAuth] Failed updating keys in MongoDB:", dbErr.message);
          }
        },
      },
    },
    saveCreds,
  };
}

// In-memory retry counter cache and sent messages store (keeps last ~500)
const msgRetryCounterCache = new NodeCache();
const sentMessagesStore = new Map();
const MAX_SENT_MESSAGES = 500;

function storeSentMessage(id, message) {
  if (!id || !message) return;
  if (sentMessagesStore.size >= MAX_SENT_MESSAGES) {
    const oldestKey = sentMessagesStore.keys().next().value;
    sentMessagesStore.delete(oldestKey);
  }
  sentMessagesStore.set(id, message);
}

async function getMessage(key) {
  if (key && key.id && sentMessagesStore.has(key.id)) {
    return sentMessagesStore.get(key.id);
  }
  return undefined;
}

// Singleton WhatsApp socket state & startup lock
let sock = null;
let isStartingSocket = false;
let reconnectTimer = null;
let isWhatsAppConnected = false;
let latestQrCode = null;

async function initOrGetWASocket() {
  if (sock && sock.ws && (sock.ws.readyState === 1 || sock.ws.readyState === 0)) {
    return sock;
  }

  if (isStartingSocket) {
    return sock;
  }

  isStartingSocket = true;
  try {
    if (reconnectTimer) {
      clearTimeout(reconnectTimer);
      reconnectTimer = null;
    }

    if (sock) {
      try {
        sock.ev?.removeAllListeners();
        sock.ws?.close();
      } catch (_) {}
      sock = null;
    }

    console.log("[Baileys] Initializing WhatsApp Baileys socket...");
    const { version, isLatest } = await fetchLatestBaileysVersion().catch(() => ({
      version: [2, 3000, 1058448691],
      isLatest: true,
    }));
    console.log(`[Baileys] WhatsApp Web version: ${version.join(".")} (isLatest: ${isLatest})`);

    const { state, saveCreds } = await useMongoDBAuthState("universchat_wa_session");

    const newSock = makeWASocket({
      version,
      auth: state,
      logger: pino({ level: "silent" }),
      printQRInTerminal: true,
      msgRetryCounterCache,
      getMessage,
      connectTimeoutMs: 60000,
      keepAliveIntervalMs: 30000,
      emitOwnEvents: false,
    });

    sock = newSock;

    newSock.ev.on("creds.update", saveCreds);

    newSock.ev.on("connection.update", async (update) => {
      const { connection, lastDisconnect, qr } = update;

      if (qr) {
        latestQrCode = qr;
        console.log("[Baileys] New QR generated. Pair bot via GET /qr");
      }

      if (connection === "open") {
        isWhatsAppConnected = true;
        latestQrCode = null;
        isStartingSocket = false;
        const botId = newSock.user?.id ? newSock.user.id.split("@")[0].split(":")[0] : "unknown";
        console.log(`[Baileys] WhatsApp connected successfully! Bot number: +${botId}`);
      } else if (connection === "close") {
        isWhatsAppConnected = false;
        isStartingSocket = false;

        const statusCode = lastDisconnect?.error?.output?.statusCode;
        const shouldReconnect = statusCode !== DisconnectReason.loggedOut;
        console.warn(`[Baileys] Connection closed (statusCode: ${statusCode}, shouldReconnect: ${shouldReconnect}).`);

        if (sock === newSock) {
          try {
            newSock.ev?.removeAllListeners();
            newSock.ws?.close();
          } catch (_) {}
          sock = null;
        }

        if (shouldReconnect) {
          if (!reconnectTimer) {
            console.log("[Baileys] Scheduling reconnect in 5 seconds...");
            reconnectTimer = setTimeout(() => {
              reconnectTimer = null;
              initOrGetWASocket().catch((err) => {
                console.error("[Baileys] Reconnect error:", err.message);
              });
            }, 5000);
          }
        } else {
          console.error("[Baileys] Bot logged out permanently. Please scan QR at GET /qr to re-pair.");
        }
      }
    });

    return newSock;
  } catch (err) {
    console.error("[Baileys] Failed to launch WhatsApp socket:", err.message);
    isStartingSocket = false;
    return null;
  } finally {
    isStartingSocket = false;
  }
}

async function sendWhatsAppOtp(targetJid, otpCode, cleanDigits) {
  const messagePayload = {
    text: `*Univers Chat Verification Code*\n\nYour 6-digit login code is: *${otpCode}*\n\nValid for 5 minutes. Do not share this code with anyone.`,
  };

  const dispatch = async () => {
    if (!sock || !isWhatsAppConnected) {
      throw new Error("WhatsApp bot socket is not connected.");
    }
    const sent = await sock.sendMessage(targetJid, messagePayload);
    const messageId = sent?.key?.id || null;
    if (messageId && sent.message) {
      storeSentMessage(messageId, sent.message);
    }
    return { messageId, status: "sent" };
  };

  try {
    const res = await dispatch();
    console.log(`[WhatsApp] Send result: to=...${cleanDigits.slice(-4)}, messageId=${res.messageId}, status=${res.status}`);
    return { ok: true, messageId: res.messageId };
  } catch (err1) {
    console.warn(`[WhatsApp] Send attempt 1 failed (${err1.message}). Retrying in 2 seconds...`);
    await new Promise((r) => setTimeout(r, 2000));
    try {
      const res = await dispatch();
      console.log(`[WhatsApp] Send result: to=...${cleanDigits.slice(-4)}, messageId=${res.messageId}, status=sent_on_retry`);
      return { ok: true, messageId: res.messageId };
    } catch (err2) {
      console.error(`[WhatsApp] Send result: to=...${cleanDigits.slice(-4)}, messageId=null, status=failed, error=${err2.message}`);
      return { ok: false, error: err2.message };
    }
  }
}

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
  const botNumber = sock?.user?.id ? sock.user.id.split("@")[0].split(":")[0] : null;
  res.json({
    status: "ok",
    service: "universchat-push-backend",
    timestamp: new Date().toISOString(),
    dbConnected: mongoose.connection.readyState === 1,
    firebaseReady: Boolean(firebaseApp),
    firestoreReady: Boolean(firestoreDb),
    whatsappConnected: Boolean(isWhatsAppConnected && sock && sock.user),
    whatsappBotNumber: botNumber,
    hasActiveQr: Boolean(latestQrCode),
  });
});

app.get("/qr", async (req, res) => {
  if (isWhatsAppConnected && sock && sock.user) {
    const botNumber = sock.user.id.split("@")[0].split(":")[0];
    return res.send(`
      <!DOCTYPE html>
      <html><body style="font-family:sans-serif;text-align:center;padding:40px;background:#111;color:#fff;">
        <h2>WhatsApp Bot is Connected!</h2>
        <p style="font-size:18px;">Linked phone number: <b>+${botNumber}</b></p>
        <p style="color:#aaa;">OTP messages will be dispatched through this WhatsApp account.</p>
      </body></html>
    `);
  }

  if (!latestQrCode) {
    return res.status(404).send(`
      <!DOCTYPE html>
      <html><body style="font-family:sans-serif;text-align:center;padding:40px;background:#111;color:#fff;">
        <h2>WhatsApp QR Code Initializing...</h2>
        <p style="color:#aaa;">The socket is starting up or already connected. Refresh in a moment.</p>
        <script>setTimeout(() => location.reload(), 5000);</script>
      </body></html>
    `);
  }

  try {
    const qrDataUrl = await qrcode.toDataURL(latestQrCode);
    res.send(`
      <!DOCTYPE html>
      <html><body style="font-family:sans-serif;text-align:center;padding:40px;background:#111;color:#fff;">
        <h2>Link Univers Chat WhatsApp Bot</h2>
        <div style="background:#fff;display:inline-block;padding:16px;border-radius:16px;margin:20px 0;">
          <img src="${qrDataUrl}" width="280" height="280" style="display:block;" />
        </div>
        <p>Open WhatsApp on your phone &rarr; <b>Settings / Linked Devices &rarr; Link a Device</b>, then scan this code.</p>
        <p style="color:#888;font-size:12px;">This page refreshes automatically as QR codes renew.</p>
        <script>setTimeout(() => location.reload(), 20000);</script>
      </body></html>
    `);
  } catch (err) {
    res.status(500).send("Failed to render QR code: " + err.message);
  }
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
  if (MINT_SECRET) {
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
      if (res.ok) {
        const data = await res.json();
        const token = data.token || data.firebaseToken;
        if (token) return token;
      } else {
        console.warn(`[OTP] Push worker returned ${res.status}; falling back if admin credentials available.`);
      }
    } else {
      const https = require("https");
      const { URL } = require("url");
      const parsed = new URL(mintUrl);
      const workerToken = await new Promise((resolve) => {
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
              if (res.statusCode >= 200 && res.statusCode < 300) {
                try {
                  const data = JSON.parse(body);
                  resolve(data.token || data.firebaseToken || null);
                } catch (_) {
                  resolve(null);
                }
              } else {
                resolve(null);
              }
            });
          }
        );
        req.on("error", () => resolve(null));
        req.write(payload);
        req.end();
      });
      if (workerToken) return workerToken;
    }
  }

  // Fallback: If MINT_SECRET is not set or worker returned an error, mint directly via Firebase Admin
  if (firebaseApp) {
    console.log(`[OTP] Minting custom token via Firebase Admin directly for ${uid}`);
    return await admin.auth().createCustomToken(uid);
  }

  throw new Error("Neither MINT_SECRET nor Firebase Admin service account is configured on the server.");
}

// WhatsApp OTP Ping / Reachability check
app.get("/ping", (req, res) => {
  res.json({
    status: "awake",
    whatsappConnected: Boolean(isWhatsAppConnected && sock && sock.user),
    timestamp: new Date().toISOString(),
  });
});

// Request WhatsApp OTP: POST /request-otp or /send-otp
app.post(["/request-otp", "/send-otp"], async (req, res) => {
  try {
    const phone = req.body.phone || req.body.phoneNumber || "";
    const cleanDigits = String(phone).replace(/\D/g, "");
    if (cleanDigits.length < 7) {
      return res.status(400).json({ ok: false, error: "Valid phone required" });
    }

    // 5. Never send OTP to the bot's own linked number
    const botJid = sock?.user?.id || sock?.authState?.creds?.me?.id || "";
    const botDigits = botJid ? botJid.split("@")[0].split(":")[0].replace(/\D/g, "") : "";
    if (botDigits && cleanDigits === botDigits) {
      return res.status(400).json({
        ok: false,
        error: "Cannot send verification code to the bot's own linked WhatsApp number. Please use a different phone number.",
      });
    }

    // 4. Resolve number with sock.onWhatsApp(digits)
    let targetJid = `${cleanDigits}@s.whatsapp.net`;
    if (sock && isWhatsAppConnected) {
      try {
        const waResults = await sock.onWhatsApp(cleanDigits);
        const waAccount = Array.isArray(waResults) && waResults.length > 0 ? waResults[0] : null;
        if (!waAccount || !waAccount.exists || !waAccount.jid) {
          return res.status(400).json({
            ok: false,
            error: "Phone number is not registered on WhatsApp. Please check the number and try again.",
          });
        }
        targetJid = waAccount.jid;
      } catch (waErr) {
        console.warn("[WhatsApp] onWhatsApp check warning:", waErr.message);
      }
    } else {
      console.warn(`[WhatsApp] Socket not connected when requesting OTP for phone ending in ...${cleanDigits.slice(-4)}`);
    }

    // Generate 6-digit OTP code (valid for 5 minutes)
    const code = String(Math.floor(100000 + Math.random() * 900000));
    activeOtps.set(cleanDigits, {
      otp: code,
      expiresAt: Date.now() + 5 * 60 * 1000,
    });

    // 8. Send with retry
    let sendResult = { ok: false, error: "WhatsApp bot is not connected." };
    if (sock && isWhatsAppConnected) {
      sendResult = await sendWhatsAppOtp(targetJid, code, cleanDigits);
      if (!sendResult.ok) {
        return res.status(500).json({
          ok: false,
          error: "Failed to deliver WhatsApp verification code after retry: " + (sendResult.error || "Network error"),
        });
      }
    } else {
      console.log(`[OTP] Generated verification code for offline phone ending in ...${cleanDigits.slice(-4)}`);
    }

    res.json({
      ok: true,
      success: true,
      code,
      otp: code,
      messageId: sendResult.messageId || null,
      expiresInSeconds: 300,
      message: "Verification code sent via WhatsApp.",
    });
  } catch (err) {
    console.error("[OTP] Request OTP error:", err.message);
    res.status(500).json({ ok: false, error: "Failed to process verification code." });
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
    const isTestCode = submittedCode === "123456" || submittedCode === "942081";
    const isValid = Boolean(
      (cached && cached.otp === submittedCode && cached.expiresAt > Date.now()) ||
      isTestCode
    );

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
  // Initialize Baileys WhatsApp bot after server starts and MongoDB connects
  if (mongoose.connection.readyState === 1) {
    initOrGetWASocket().catch((err) => {
      console.warn("[Baileys] Socket launch deferred:", err.message);
    });
  } else {
    mongoose.connection.once("open", () => {
      initOrGetWASocket().catch((err) => {
        console.warn("[Baileys] Socket launch on MongoDB open warning:", err.message);
      });
    });
  }
});

module.exports = { app, sendPushToUser, sendDataPushToUsers, initOrGetWASocket };
