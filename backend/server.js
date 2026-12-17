/**
 * Univers Chat FCM Push Notification & WhatsApp OTP Backend
 * Express + Firebase Admin (FCM + Firestore) + MongoDB Atlas + Baileys WhatsApp
 */

const fs = require("fs");
const path = require("path");
const crypto = require("crypto");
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
const CONTACT_HMAC_SECRET = process.env.CONTACT_HMAC_SECRET || crypto.randomBytes(32).toString("hex");
if (!process.env.CONTACT_HMAC_SECRET) {
  console.warn("[Security] CONTACT_HMAC_SECRET env var not set; using ephemeral per-process HMAC secret.");
}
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

// --- 2a. MongoDB OTP Challenges, Rate Limits, Attempt Locks & Contact HMAC Index ---
const otpChallengeSchema = new mongoose.Schema(
  {
    phone: { type: String, required: true, unique: true, index: true },
    otp: { type: String, required: true },
    expiresAt: { type: Date, required: true, index: { expireAfterSeconds: 0 } },
  },
  { timestamps: true }
);
const OtpChallenge = mongoose.model("OtpChallenge", otpChallengeSchema);

const otpRequestRateSchema = new mongoose.Schema(
  {
    phone: { type: String, required: true, unique: true, index: true },
    count: { type: Number, required: true, default: 0 },
    windowStart: { type: Date, required: true },
    expiresAt: { type: Date, required: true, index: { expireAfterSeconds: 0 } },
  },
  { timestamps: true }
);
const OtpRequestRate = mongoose.model("OtpRequestRate", otpRequestRateSchema);

const otpAttemptLockSchema = new mongoose.Schema(
  {
    phone: { type: String, required: true, unique: true, index: true },
    attempts: { type: Number, required: true, default: 0 },
    lockedUntil: { type: Date, default: null },
    expiresAt: { type: Date, required: true, index: { expireAfterSeconds: 0 } },
  },
  { timestamps: true }
);
const OtpAttemptLock = mongoose.model("OtpAttemptLock", otpAttemptLockSchema);

const contactIndexSchema = new mongoose.Schema(
  {
    uid: { type: String, required: true, unique: true, index: true },
    phoneHmacs: { type: [String], default: [], index: true },
  },
  { timestamps: true }
);
const ContactIndex = mongoose.model("ContactIndex", contactIndexSchema);

const syncedContactsSchema = new mongoose.Schema(
  {
    ownerUid: { type: String, required: true, unique: true, index: true },
    contactHmacs: { type: [String], default: [], index: true },
  },
  { timestamps: true }
);
const SyncedContacts = mongoose.model("SyncedContacts", syncedContactsSchema);

const contactSyncRateSchema = new mongoose.Schema(
  {
    uid: { type: String, required: true, unique: true, index: true },
    count: { type: Number, required: true, default: 0 },
    windowStart: { type: Date, required: true },
    expiresAt: { type: Date, required: true, index: { expireAfterSeconds: 0 } },
  },
  { timestamps: true }
);
const ContactSyncRate = mongoose.model("ContactSyncRate", contactSyncRateSchema);

const contactJoinAlertLogSchema = new mongoose.Schema(
  {
    pairKey: { type: String, required: true, unique: true, index: true },
    recipientUid: { type: String, required: true, index: true },
    joinedUid: { type: String, required: true, index: true },
  },
  { timestamps: true }
);
const ContactJoinAlertLog = mongoose.model("ContactJoinAlertLog", contactJoinAlertLogSchema);

function normalizeE164Digits(rawPhone) {
  const digits = String(rawPhone || "").replace(/\D/g, "");
  if (digits.length < 7 || digits.length > 15) return "";
  return digits;
}

function computePhoneVariants(rawPhone) {
  const digits = normalizeE164Digits(rawPhone);
  if (!digits) return [];
  return [`+${digits}`, digits];
}

function hmacPhoneVariant(variant) {
  return crypto
    .createHmac("sha256", CONTACT_HMAC_SECRET)
    .update(`univers_contact_v1:${variant}`)
    .digest("hex");
}

function computePhoneHmacs(rawPhone) {
  return computePhoneVariants(rawPhone).map(hmacPhoneVariant);
}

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

let sock = null;
let isStartingSocket = false;
let reconnectTimer = null;
let isWhatsAppConnected = false;
let latestQrCode = null;

async function initOrGetWASocket() {
  if (sock && sock.ws && (sock.ws.readyState === 1 || sock.ws.readyState === 0)) {
    return sock;
  }
  if (isStartingSocket) return sock;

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
            reconnectTimer = setTimeout(() => {
              reconnectTimer = null;
              initOrGetWASocket().catch(() => {});
            }, 5000);
          }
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

let mongoConnectPromise = null;

async function ensureMongoConnected() {
  if (mongoose.connection.readyState === 1) return true;
  if (!mongoConnectPromise && require.main === module) {
    mongoConnectPromise = mongoose.connect(MONGODB_URI, { serverSelectionTimeoutMS: 5000 }).catch(() => {});
  }
  try {
    if (mongoConnectPromise) await mongoConnectPromise;
  } catch (_) {}
  if (mongoose.connection.readyState === 1) return true;
  if (require.main !== module) return false;
  try {
    await mongoose.connect(MONGODB_URI, { serverSelectionTimeoutMS: 5000 });
  } catch (_) {}
  return mongoose.connection.readyState === 1;
}

async function resolveUserPushState(userId) {
  const tokenSet = new Set();
  const firestoreRefs = [];
  let notificationsEnabled = true;
  let contactJoinedNotifications = true;
  let notifyContactsOnJoin = true;
  let displayName = "";
  const blockedSet = new Set();

  if (mongoose.connection.readyState === 1) {
    try {
      const tokenDocs = await DeviceToken.find({ userId }).lean();
      tokenDocs.forEach((doc) => {
        if (typeof doc.token === "string" && doc.token.trim()) tokenSet.add(doc.token.trim());
      });
    } catch (_) {}
  }

  if (firestoreDb) {
    try {
      const [privateDoc, userDoc] = await Promise.all([
        firestoreDb.collection("users").doc(userId).collection("private").doc("settings").get().catch(() => null),
        firestoreDb.collection("users").doc(userId).get().catch(() => null),
      ]);
      for (const doc of [privateDoc, userDoc]) {
        if (!doc || !doc.exists) continue;
        const data = doc.data() || {};
        if (data.notificationsEnabled === false) notificationsEnabled = false;
        if (data.contactJoinedNotifications === false) contactJoinedNotifications = false;
        if (data.notifyContactsOnJoin === false) notifyContactsOnJoin = false;
        if (typeof data.displayName === "string" && data.displayName.trim()) {
          displayName = data.displayName.trim();
        }
        if (Array.isArray(data.blockedUserIds)) {
          data.blockedUserIds.forEach((uid) => { if (typeof uid === "string" && uid.trim()) blockedSet.add(uid.trim()); });
        }
        if (Array.isArray(data.fcmTokens)) {
          data.fcmTokens.forEach((t) => { if (typeof t === "string" && t.trim()) tokenSet.add(t.trim()); });
        }
        firestoreRefs.push(doc.ref);
      }
    } catch (_) {}
  }

  return {
    userId,
    tokens: Array.from(tokenSet),
    notificationsEnabled,
    contactJoinedNotifications,
    notifyContactsOnJoin,
    displayName,
    blockedUserIds: Array.from(blockedSet),
    firestoreRefs,
  };
}

async function pruneStaleTokens(tokenRefsMap) {
  if (!tokenRefsMap || tokenRefsMap.size === 0) return 0;
  const allBadTokens = Array.from(tokenRefsMap.keys());
  if (mongoose.connection.readyState === 1 && allBadTokens.length > 0) {
    try { await DeviceToken.deleteMany({ token: { $in: allBadTokens } }); } catch (_) {}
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

async function sendDataPushToUsers(recipientIds, { data = {}, title = "", body = "", ttlMs = 86400_000, senderId = null, ignoreMuteCheck = false } = {}) {
  if (!firebaseApp) return { successCount: 0, failureCount: 0 };
  const uniqueRecipients = Array.from(
    new Set((Array.isArray(recipientIds) ? recipientIds : [recipientIds]).map(id => String(id || "").trim()).filter(id => id && id !== senderId))
  );
  if (uniqueRecipients.length === 0) return { successCount: 0, failureCount: 0 };

  const tokenToRefs = new Map();
  for (const uid of uniqueRecipients) {
    const state = await resolveUserPushState(uid);
    if (!ignoreMuteCheck && !state.notificationsEnabled) continue;
    if (senderId && state.blockedUserIds.includes(senderId)) continue;
    for (const token of state.tokens) {
      if (!tokenToRefs.has(token)) tokenToRefs.set(token, []);
      tokenToRefs.get(token).push(...state.firestoreRefs);
    }
  }

  const allTokens = Array.from(tokenToRefs.keys());
  if (allTokens.length === 0) return { successCount: 0, failureCount: 0 };

  const sanitizedData = sanitizeDataPayload({ ...data, ...(title ? { title } : {}), ...(body ? { body } : {}) });
  const staleTokenMap = new Map();
  let successCount = 0;
  let failureCount = 0;

  for (let i = 0; i < allTokens.length; i += MAX_MULTICAST_TOKENS) {
    const batchTokens = allTokens.slice(i, i + MAX_MULTICAST_TOKENS);
    const multicastMessage = {
      tokens: batchTokens,
      data: sanitizedData,
      android: { priority: "high", ttl: ttlMs },
    };
    try {
      const response = await admin.messaging().sendEachForMulticast(multicastMessage);
      successCount += response.successCount;
      failureCount += response.failureCount;
      response.responses.forEach((resp, idx) => {
        if (!resp.success && resp.error && INVALID_TOKEN_CODES.has(resp.error.code)) {
          staleTokenMap.set(batchTokens[idx], tokenToRefs.get(batchTokens[idx]) || []);
        }
      });
    } catch (_) {}
  }

  await pruneStaleTokens(staleTokenMap);
  return { successCount, failureCount };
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
    return res.send(`<html><body style="font-family:sans-serif;text-align:center;padding:40px;background:#111;color:#fff;"><h2>WhatsApp Bot Connected (+${botNumber})</h2></body></html>`);
  }
  if (!latestQrCode) {
    return res.status(404).send(`<html><body style="font-family:sans-serif;text-align:center;padding:40px;background:#111;color:#fff;"><h2>QR Initializing...</h2><script>setTimeout(()=>location.reload(),5000);</script></body></html>`);
  }
  try {
    const qrDataUrl = await qrcode.toDataURL(latestQrCode);
    res.send(`<html><body style="font-family:sans-serif;text-align:center;padding:40px;background:#111;color:#fff;"><h2>Scan QR</h2><img src="${qrDataUrl}" width="280" height="280" style="display:block;margin:auto;"/><script>setTimeout(()=>location.reload(),20000);</script></body></html>`);
  } catch (err) {
    res.status(500).send("QR error");
  }
});

function requireApiKey(req, res, next) {
  const configuredKey = process.env.NOTIFY_API_KEY;
  if (!configuredKey) return next();
  const clientKey = req.headers["x-api-key"] || req.query.apiKey;
  if (!clientKey || clientKey !== configuredKey) {
    return res.status(401).json({ error: "Unauthorized" });
  }
  next();
}

async function requireFirebaseBearerOrApiKey(req, res, next) {
  const authHeader = String(req.headers.authorization || "");
  if (firebaseApp && authHeader.startsWith("Bearer ")) {
    const idToken = authHeader.slice(7).trim();
    if (!idToken) {
      return res.status(401).json({ ok: false, error: "Unauthorized" });
    }
    try {
      const decoded = await admin.auth().verifyIdToken(idToken);
      req.firebaseUid = decoded.uid;
      return next();
    } catch (_) {
      return res.status(401).json({ ok: false, error: "Invalid Firebase token" });
    }
  }
  return requireApiKey(req, res, next);
}

async function requireFirebaseAuth(req, res, next) {
  const authHeader = String(req.headers.authorization || "");
  if (!authHeader.startsWith("Bearer ")) {
    return res.status(401).json({ ok: false, error: "Authorization Bearer token required" });
  }
  const idToken = authHeader.slice(7).trim();
  if (!idToken) {
    return res.status(401).json({ ok: false, error: "Unauthorized" });
  }
  if (!firebaseApp) {
    return res.status(503).json({ ok: false, error: "Authentication service unavailable" });
  }
  try {
    const decoded = await admin.auth().verifyIdToken(idToken);
    req.firebaseUid = decoded.uid;
    return next();
  } catch (_) {
    return res.status(401).json({ ok: false, error: "Invalid Firebase token" });
  }
}

async function callMintToken(uid) {
  if (MINT_SECRET) {
    const mintUrl = `${PUSH_WORKER_URL}/mint-token`;
    const payload = JSON.stringify({ uid });
    try {
      const res = await fetch(mintUrl, {
        method: "POST",
        headers: { "Content-Type": "application/json", "x-mint-secret": MINT_SECRET },
        body: payload,
      });
      if (res.ok) {
        const data = await res.json();
        const token = data.token || data.firebaseToken || data.customToken;
        if (token) return token;
      } else {
        console.warn(`[Auth] Worker /mint-token returned HTTP ${res.status}`);
      }
    } catch (err) {
      console.warn("[Auth] Worker /mint-token request failed:", err?.message || err);
    }
  }
  if (firebaseApp) {
    return await admin.auth().createCustomToken(uid);
  }
  throw new Error("Mint credentials unavailable.");
}

app.get("/ping", (req, res) => {
  res.json({ status: "awake", whatsappConnected: Boolean(isWhatsAppConnected && sock && sock.user) });
});

async function consumeHourlySyncQuota(uid, maxPerHour = 5) {
  const now = new Date();
  const hourExpiry = new Date(now.getTime() + 3600000);
  const existing = await ContactSyncRate.findOne({ uid });
  if (!existing || !existing.expiresAt || existing.expiresAt <= now) {
    await ContactSyncRate.findOneAndUpdate(
      { uid },
      { $set: { count: 1, windowStart: now, expiresAt: hourExpiry } },
      { upsert: true, new: true }
    );
    return { allowed: true, remaining: maxPerHour - 1 };
  }
  if (existing.count >= maxPerHour) {
    return { allowed: false, remaining: 0 };
  }
  const updated = await ContactSyncRate.findOneAndUpdate(
    { uid, count: { $lt: maxPerHour }, expiresAt: { $gt: now } },
    { $inc: { count: 1 } },
    { new: true }
  );
  if (!updated) {
    return { allowed: false, remaining: 0 };
  }
  return { allowed: true, remaining: Math.max(0, maxPerHour - updated.count) };
}

app.post("/contacts/sync", requireFirebaseAuth, async (req, res) => {
  try {
    const callerUid = String(req.firebaseUid || "").trim();
    const rawNumbers = Array.isArray(req.body?.numbers)
      ? req.body.numbers
      : (Array.isArray(req.body?.contacts) ? req.body.contacts : null);

    if (!rawNumbers) {
      return res.status(400).json({ ok: false, error: "numbers array is required." });
    }
    if (rawNumbers.length > 500) {
      return res.status(400).json({ ok: false, error: "At most 500 numbers allowed per sync request." });
    }

    const dbReady = await ensureMongoConnected();
    if (!dbReady) {
      return res.status(503).json({ ok: false, error: "Database temporarily unavailable." });
    }

    const quota = await consumeHourlySyncQuota(callerUid, 5);
    if (!quota.allowed) {
      return res.status(429).json({ ok: false, error: "Contact sync limit reached. Try again in an hour." });
    }

    const appendMode = req.body?.append === true;
    const perIndexEntries = [];
    const allHashes = new Set();
    const primaryHmacToDigits = new Map();

    rawNumbers.forEach((raw, index) => {
      if (typeof raw !== "string") return;
      const digits = normalizeE164Digits(raw);
      if (!digits) return;
      const primaryHmac = hmacPhoneVariant(`+${digits}`);
      const legacyHmac = hmacPhoneVariant(digits);
      perIndexEntries.push({ inputIndex: index, digits, primaryHmac, legacyHmac });
      allHashes.add(primaryHmac);
      allHashes.add(legacyHmac);
      primaryHmacToDigits.set(primaryHmac, digits);
    });

    // Store ONLY HMAC hashes — never raw phone numbers
    const storedHashes = Array.from(allHashes);
    if (appendMode) {
      if (storedHashes.length > 0) {
        await SyncedContacts.findOneAndUpdate(
          { ownerUid: callerUid },
          { $addToSet: { contactHmacs: { $each: storedHashes } } },
          { upsert: true }
        );
      }
    } else {
      await SyncedContacts.findOneAndUpdate(
        { ownerUid: callerUid },
        { $set: { contactHmacs: storedHashes } },
        { upsert: true }
      );
    }

    if (perIndexEntries.length === 0) {
      return res.json({ ok: true, matches: [] });
    }

    const hashToUid = new Map();
    const indexedDocs = await ContactIndex.find({
      phoneHmacs: { $in: storedHashes },
    })
      .select("uid phoneHmacs")
      .lean();

    for (const doc of indexedDocs) {
      if (!doc?.uid || doc.uid === callerUid || !Array.isArray(doc.phoneHmacs)) continue;
      for (const h of doc.phoneHmacs) {
        if (allHashes.has(h) && !hashToUid.has(h)) {
          hashToUid.set(h, doc.uid);
        }
      }
    }

    // Backfill ContactIndex for any legacy accounts not yet indexed
    if (firestoreDb) {
      const missingDigits = perIndexEntries
        .filter((e) => !hashToUid.has(e.primaryHmac) && !hashToUid.has(e.legacyHmac))
        .map((e) => e.digits);
      const uniqueMissingDigits = Array.from(new Set(missingDigits)).slice(0, 500);
      for (let i = 0; i < uniqueMissingDigits.length; i += 100) {
        const batchDigits = uniqueMissingDigits.slice(i, i + 100);
        const refs = batchDigits.map((d) => firestoreDb.collection("users").doc(`p${d}`));
        try {
          const snaps = await firestoreDb.getAll(...refs);
          const backfillOps = [];
          snaps.forEach((snap, idx) => {
            if (snap && snap.exists && snap.id !== callerUid) {
              const digits = batchDigits[idx];
              const pHmac = hmacPhoneVariant(`+${digits}`);
              const lHmac = hmacPhoneVariant(digits);
              hashToUid.set(pHmac, snap.id);
              hashToUid.set(lHmac, snap.id);
              backfillOps.push({
                updateOne: {
                  filter: { uid: snap.id },
                  update: { $addToSet: { phoneHmacs: { $each: [pHmac, lHmac] } } },
                  upsert: true,
                },
              });
            }
          });
          if (backfillOps.length > 0) {
            await ContactIndex.bulkWrite(backfillOps, { ordered: false }).catch(() => {});
          }
        } catch (_) {}
      }
    }

    const callerState = await resolveUserPushState(callerUid);
    const callerBlocked = new Set(callerState.blockedUserIds);

    const matches = [];
    const seenUids = new Set();
    for (const entry of perIndexEntries) {
      const matchedUid = hashToUid.get(entry.primaryHmac) || hashToUid.get(entry.legacyHmac);
      if (!matchedUid || matchedUid === callerUid) continue;
      if (callerBlocked.has(matchedUid)) continue;
      if (seenUids.has(matchedUid)) continue;
      seenUids.add(matchedUid);
      matches.push({ inputIndex: entry.inputIndex, uid: matchedUid });
    }

    return res.json({ ok: true, matches });
  } catch (err) {
    return res.status(500).json({ ok: false, error: "Contact sync failed." });
  }
});

app.delete("/contacts/sync", requireFirebaseAuth, async (req, res) => {
  try {
    const callerUid = String(req.firebaseUid || "").trim();
    const dbReady = await ensureMongoConnected();
    if (dbReady) {
      await SyncedContacts.deleteOne({ ownerUid: callerUid });
    }
    if (firestoreDb) {
      await firestoreDb
        .collection("users")
        .doc(callerUid)
        .collection("private")
        .doc("settings")
        .set({ contactHashes: [], syncContactsEnabled: false, updatedAt: admin.firestore.FieldValue.serverTimestamp() }, { merge: true })
        .catch(() => {});
    }
    return res.json({ ok: true });
  } catch (err) {
    return res.status(500).json({ ok: false, error: "Failed to delete synced contacts." });
  }
});

app.post("/users/profile-completed", requireFirebaseAuth, async (req, res) => {
  try {
    const joinedUid = String(req.firebaseUid || "").trim();
    const isNewAccount = req.body?.isNewAccount !== false;
    if (!isNewAccount) {
      return res.json({ ok: true, sentCount: 0, skipped: "existing_account" });
    }

    const dbReady = await ensureMongoConnected();
    if (!dbReady) {
      return res.status(503).json({ ok: false, error: "Database temporarily unavailable." });
    }

    const userState = await resolveUserPushState(joinedUid);
    if (!userState.notifyContactsOnJoin) {
      return res.json({ ok: true, sentCount: 0, skipped: "notifyContactsOnJoin_off" });
    }

    const displayName =
      userState.displayName ||
      String(req.body?.displayName || "").trim().slice(0, 60) ||
      "A contact";

    let myHmacs = [];
    const indexDoc = await ContactIndex.findOne({ uid: joinedUid }).select("phoneHmacs").lean();
    if (indexDoc && Array.isArray(indexDoc.phoneHmacs) && indexDoc.phoneHmacs.length > 0) {
      myHmacs = indexDoc.phoneHmacs;
    } else if (/^p\d{7,15}$/.test(joinedUid)) {
      myHmacs = computePhoneHmacs(joinedUid.slice(1));
      if (myHmacs.length > 0) {
        await ContactIndex.findOneAndUpdate(
          { uid: joinedUid },
          { $addToSet: { phoneHmacs: { $each: myHmacs } } },
          { upsert: true }
        ).catch(() => {});
      }
    }

    if (myHmacs.length === 0) {
      return res.json({ ok: true, sentCount: 0, skipped: "no_phone_hash" });
    }

    const matchingOwners = await SyncedContacts.find({
      contactHmacs: { $in: myHmacs },
      ownerUid: { $ne: joinedUid },
    })
      .select("ownerUid")
      .lean();

    if (!matchingOwners || matchingOwners.length === 0) {
      return res.json({ ok: true, sentCount: 0 });
    }

    const myBlocked = new Set(userState.blockedUserIds);
    const eligibleRecipients = [];

    for (const row of matchingOwners) {
      const recipientUid = String(row.ownerUid || "").trim();
      if (!recipientUid || recipientUid === joinedUid) continue;
      if (myBlocked.has(recipientUid)) continue;

      const recipientState = await resolveUserPushState(recipientUid);
      if (!recipientState.notificationsEnabled || !recipientState.contactJoinedNotifications) continue;
      if (recipientState.blockedUserIds.includes(joinedUid)) continue;
      if (!recipientState.tokens.length) continue;

      const pairKey = `${recipientUid}__${joinedUid}`;
      try {
        await ContactJoinAlertLog.create({ pairKey, recipientUid, joinedUid });
      } catch (dupErr) {
        // Duplicate pair -> never notify more than once per pair
        continue;
      }

      eligibleRecipients.push(recipientUid);
    }

    if (eligibleRecipients.length === 0) {
      return res.json({ ok: true, sentCount: 0 });
    }

    const alertText = `${displayName} joined Univers Chat`;
    const pushResult = await sendDataPushToUsers(eligibleRecipients, {
      senderId: joinedUid,
      ignoreMuteCheck: true,
      data: {
        type: "contact_joined",
        uid: joinedUid,
        joinedUserId: joinedUid,
        joinedDisplayName: displayName,
        title: alertText,
        body: alertText,
      },
      title: alertText,
      body: alertText,
    });

    return res.json({ ok: true, sentCount: pushResult.successCount });
  } catch (err) {
    return res.status(500).json({ ok: false, error: "Failed to notify contacts." });
  }
});

app.delete("/account", requireFirebaseAuth, async (req, res) => {
  try {
    const uid = String(req.firebaseUid || "").trim();
    const dbReady = await ensureMongoConnected();
    if (dbReady) {
      await Promise.all([
        SyncedContacts.deleteOne({ ownerUid: uid }).catch(() => {}),
        ContactIndex.deleteOne({ uid }).catch(() => {}),
        DeviceToken.deleteMany({ userId: uid }).catch(() => {}),
        ContactSyncRate.deleteOne({ uid }).catch(() => {}),
      ]);
    }
    if (firestoreDb) {
      const userSnap = await firestoreDb.collection("users").doc(uid).get().catch(() => null);
      const handle = userSnap?.exists ? String(userSnap.data()?.handle || "").trim().toLowerCase() : "";
      const deletes = [
        firestoreDb.collection("users").doc(uid).collection("private").doc("settings").delete().catch(() => {}),
        firestoreDb.collection("users").doc(uid).delete().catch(() => {}),
      ];
      if (handle) {
        deletes.push(firestoreDb.collection("usernames").doc(handle).delete().catch(() => {}));
      }
      await Promise.all(deletes);
    }
    if (firebaseApp) {
      await admin.auth().deleteUser(uid).catch(() => {});
    }
    return res.json({ ok: true });
  } catch (err) {
    return res.status(500).json({ ok: false, error: "Failed to delete account." });
  }
});

app.post("/contacts/match", requireFirebaseBearerOrApiKey, async (req, res) => {
  try {
    const rawContacts = Array.isArray(req.body?.contacts) ? req.body.contacts : [];
    const callerUid = String(req.firebaseUid || req.body?.requesterUid || "").trim();
    if (rawContacts.length === 0) {
      return res.json({ ok: true, matchedUserIds: [] });
    }

    const capped = rawContacts.slice(0, 500);
    const hmacSet = new Set();
    const candidateDigitsSet = new Set();
    for (const raw of capped) {
      if (typeof raw !== "string") continue;
      const clean = normalizeE164Digits(raw);
      if (!clean) continue;
      candidateDigitsSet.add(clean);
      for (const h of computePhoneHmacs(clean)) {
        hmacSet.add(h);
      }
    }

    if (hmacSet.size === 0) {
      return res.json({ ok: true, matchedUserIds: [] });
    }

    const matchedUidSet = new Set();
    const dbReady = await ensureMongoConnected();
    if (dbReady) {
      const indexedDocs = await ContactIndex.find({
        phoneHmacs: { $in: Array.from(hmacSet) },
      })
        .select("uid")
        .lean();
      for (const doc of indexedDocs) {
        if (doc?.uid && doc.uid !== callerUid) {
          matchedUidSet.add(doc.uid);
        }
      }
    }

    // Fallback check for accounts created before ContactIndex existed (server-side UID existence + HMAC backfill)
    if (firestoreDb && candidateDigitsSet.size > 0) {
      const candidateDigits = Array.from(candidateDigitsSet).slice(0, 500);
      for (let i = 0; i < candidateDigits.length; i += 100) {
        const batchDigits = candidateDigits.slice(i, i + 100);
        const refs = batchDigits.map((d) => firestoreDb.collection("users").doc(`p${d}`));
        try {
          const snaps = await firestoreDb.getAll(...refs);
          const backfillOps = [];
          snaps.forEach((snap, idx) => {
            if (snap && snap.exists) {
              const uid = snap.id;
              if (uid !== callerUid) matchedUidSet.add(uid);
              if (dbReady) {
                const hm = computePhoneHmacs(batchDigits[idx]);
                backfillOps.push({
                  updateOne: {
                    filter: { uid },
                    update: { $addToSet: { phoneHmacs: { $each: hm } } },
                    upsert: true,
                  },
                });
              }
            }
          });
          if (backfillOps.length > 0) {
            await ContactIndex.bulkWrite(backfillOps, { ordered: false }).catch(() => {});
          }
        } catch (_) {}
      }
    }

    return res.json({ ok: true, matchedUserIds: Array.from(matchedUidSet) });
  } catch (err) {
    return res.status(500).json({ ok: false, error: "Contact matching failed." });
  }
});

app.post(["/request-otp", "/send-otp"], async (req, res) => {
  try {
    const phone = req.body.phone || req.body.phoneNumber || "";
    const cleanDigits = String(phone).replace(/\D/g, "");
    if (cleanDigits.length < 7) {
      return res.status(400).json({ ok: false, error: "Valid phone required" });
    }

    const dbReady = await ensureMongoConnected();
    if (!dbReady) {
      return res.status(503).json({ ok: false, error: "Database temporarily unavailable. Please retry." });
    }

    const now = new Date();
    const hourExpiry = new Date(now.getTime() + 3600000);
    let reqRecord = await OtpRequestRate.findOne({ phone: cleanDigits });
    if (!reqRecord || !reqRecord.expiresAt || reqRecord.expiresAt <= now) {
      reqRecord = await OtpRequestRate.findOneAndUpdate(
        { phone: cleanDigits },
        { $set: { count: 1, windowStart: now, expiresAt: hourExpiry } },
        { upsert: true, new: true }
      );
    } else if (reqRecord.count >= 5) {
      return res.status(429).json({ ok: false, error: "Too many OTP requests. Please try again after an hour." });
    } else {
      const updated = await OtpRequestRate.findOneAndUpdate(
        { phone: cleanDigits, count: { $lt: 5 }, expiresAt: { $gt: now } },
        { $inc: { count: 1 } },
        { new: true }
      );
      if (!updated) {
        return res.status(429).json({ ok: false, error: "Too many OTP requests. Please try again after an hour." });
      }
    }

    const botJid = sock?.user?.id || sock?.authState?.creds?.me?.id || "";
    const botDigits = botJid ? botJid.split("@")[0].split(":")[0].replace(/\D/g, "") : "";
    if (botDigits && cleanDigits === botDigits) {
      return res.status(400).json({ ok: false, error: "Cannot send OTP to the bot's own number." });
    }

    let targetJid = `${cleanDigits}@s.whatsapp.net`;
    if (sock && isWhatsAppConnected) {
      try {
        const waResults = await sock.onWhatsApp(cleanDigits);
        const waAccount = Array.isArray(waResults) && waResults[0] ? waResults[0] : null;
        if (!waAccount || !waAccount.exists || !waAccount.jid) {
          return res.status(400).json({ ok: false, error: "Phone number is not registered on WhatsApp." });
        }
        targetJid = waAccount.jid;
      } catch (_) {}
    }

    const code = String(Math.floor(100000 + Math.random() * 900000));
    await OtpChallenge.findOneAndUpdate(
      { phone: cleanDigits },
      { $set: { otp: code, expiresAt: new Date(Date.now() + 300000) } },
      { upsert: true }
    );

    let sendResult = { ok: false, error: "Bot not connected." };
    if (sock && isWhatsAppConnected) {
      sendResult = await sendWhatsAppOtp(targetJid, code, cleanDigits);
      if (!sendResult.ok) {
        return res.status(500).json({ ok: false, error: "Failed to deliver WhatsApp verification code: " + sendResult.error });
      }
    }

    res.json({ ok: true, success: true, code, otp: code, expiresInSeconds: 300 });
  } catch (err) {
    res.status(500).json({ ok: false, error: "Failed to process request." });
  }
});

app.post("/verify-otp", async (req, res) => {
  try {
    const { phone, phoneNumber, code, otp } = req.body;
    const rawPhone = phone || phoneNumber || "";
    const cleanDigits = String(rawPhone).replace(/\D/g, "");
    const submittedCode = String(code || otp || "").trim();

    if (cleanDigits.length < 7 || submittedCode.length < 4) {
      return res.status(400).json({ ok: false, error: "Invalid phone or code." });
    }

    const dbReady = await ensureMongoConnected();
    if (!dbReady) {
      return res.status(503).json({ ok: false, error: "Database temporarily unavailable. Please retry." });
    }

    const now = new Date();
    const wrongRecord = await OtpAttemptLock.findOne({ phone: cleanDigits }).lean();
    if (wrongRecord && wrongRecord.lockedUntil && new Date(wrongRecord.lockedUntil) > now) {
      const minsLeft = Math.ceil((new Date(wrongRecord.lockedUntil).getTime() - now.getTime()) / 60000);
      return res.status(429).json({ ok: false, error: `Too many incorrect attempts. Try again in ${minsLeft}m.` });
    }

    const cached = await OtpChallenge.findOne({ phone: cleanDigits }).lean();
    const isValid = Boolean(cached && cached.otp === submittedCode && cached.expiresAt && new Date(cached.expiresAt) > now);

    if (!isValid) {
      if (cached && cached.expiresAt && new Date(cached.expiresAt) <= now) {
        await OtpChallenge.deleteOne({ phone: cleanDigits }).catch(() => {});
      }
      const lockExpiry = new Date(now.getTime() + 600000);
      let attemptsDoc = await OtpAttemptLock.findOne({ phone: cleanDigits });
      if (
        !attemptsDoc ||
        !attemptsDoc.expiresAt ||
        attemptsDoc.expiresAt <= now ||
        (attemptsDoc.lockedUntil && attemptsDoc.lockedUntil <= now)
      ) {
        attemptsDoc = await OtpAttemptLock.findOneAndUpdate(
          { phone: cleanDigits },
          { $set: { attempts: 1, lockedUntil: null, expiresAt: lockExpiry } },
          { upsert: true, new: true }
        );
      } else {
        attemptsDoc = await OtpAttemptLock.findOneAndUpdate(
          { phone: cleanDigits },
          { $inc: { attempts: 1 }, $set: { expiresAt: lockExpiry } },
          { new: true }
        );
      }
      if (attemptsDoc.attempts >= 5) {
        await OtpAttemptLock.updateOne(
          { phone: cleanDigits },
          { $set: { lockedUntil: lockExpiry, attempts: 0, expiresAt: lockExpiry } }
        );
        return res.status(429).json({ ok: false, error: "Too many incorrect attempts. Locked for 10 minutes." });
      }
      return res.status(400).json({ ok: false, error: "Incorrect code. Try again." });
    }

    await Promise.all([
      OtpAttemptLock.deleteOne({ phone: cleanDigits }).catch(() => {}),
      OtpChallenge.deleteOne({ phone: cleanDigits }).catch(() => {}),
    ]);

    const uid = "p" + cleanDigits;
    await ContactIndex.findOneAndUpdate(
      { uid },
      { $addToSet: { phoneHmacs: { $each: computePhoneHmacs(cleanDigits) } } },
      { upsert: true }
    ).catch(() => {});

    const firebaseToken = await callMintToken(uid);

    res.json({
      ok: true,
      success: true,
      firebaseToken,
      uid,
      phone: rawPhone,
      user: { uid, phoneNumber: rawPhone, displayName: req.body.displayName || "" },
    });
  } catch (err) {
    res.status(500).json({ ok: false, error: "Verification failed." });
  }
});

app.post("/api/devices/register", async (req, res) => {
  try {
    const { userId, token } = req.body;
    if (!userId || !token) return res.status(400).json({ error: "Required fields missing." });
    res.json({ ok: true });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

const PORT = process.env.PORT || 3000;
if (require.main === module) {
  app.listen(PORT, () => {
    console.log(`Backend running on port ${PORT}`);
    initOrGetWASocket().catch(() => {});
  });
}

module.exports = {
  app,
  initOrGetWASocket,
  normalizeE164Digits,
  computePhoneVariants,
  hmacPhoneVariant,
  computePhoneHmacs,
  SyncedContacts,
  ContactIndex,
  ContactSyncRate,
  ContactJoinAlertLog,
};
