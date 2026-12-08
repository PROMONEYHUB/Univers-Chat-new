/**
 * Univers Chat FCM Push Notification Backend
 * Express + Firebase Admin + MongoDB Atlas
 *
 * Environment variables:
 * - PORT: Port to listen on (default 3000, set by Render automatically)
 * - MONGODB_URI: MongoDB Atlas connection string
 * - FIREBASE_SERVICE_ACCOUNT: Stringified JSON of Firebase Admin Service Account Key
 * - NOTIFY_API_KEY: Secret key required in 'x-api-key' header for /api/notify
 */

const fs = require("fs");
const path = require("path");
const express = require("express");
const cors = require("cors");
const mongoose = require("mongoose");
const admin = require("firebase-admin");

// --- 1. Firebase Admin Initialization ---
let firebaseApp = null;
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
    // Graceful initialization fallback for local or containerized setups
    firebaseApp = admin.initializeApp();
    console.log("[Firebase] Initialized with default settings.");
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

// Prevent duplicate token registration for the same user while allowing multiple devices
deviceTokenSchema.index({ userId: 1, token: 1 }, { unique: true });

const DeviceToken = mongoose.model("DeviceToken", deviceTokenSchema);

const DEFAULT_MONGODB_URI = "mongodb+srv://Universchat:sbza0knNv4pWKa8f@cluster0.j6mpzsi.mongodb.net/universchat_push?retryWrites=true&w=majority";
const MONGODB_URI = process.env.MONGODB_URI || DEFAULT_MONGODB_URI;
let isDbConnected = false;

mongoose
  .connect(MONGODB_URI, {
    serverSelectionTimeoutMS: 5000,
  })
  .then(() => {
    isDbConnected = true;
    console.log("[MongoDB] Connected successfully to database.");
  })
  .catch((err) => {
    console.warn("[MongoDB] Database connection deferred/failed:", err.message);
  });

// --- 3. Reusable Push Sender Function ---
/**
 * Sends a high-priority FCM notification to all registered devices for a given userId.
 * Automatically deletes stale / unregistered tokens from MongoDB.
 */
async function sendPushToUser(userId, { title, body, data = {} }) {
  if (!userId || !title) {
    throw new Error("userId and title are required to send notification.");
  }

  // 1. Fetch all tokens for this user
  let tokenDocs = [];
  try {
    tokenDocs = await DeviceToken.find({ userId }).lean();
  } catch (err) {
    console.error(`[Push] Failed to query tokens for user ${userId}:`, err.message);
    return { successCount: 0, failureCount: 0, error: err.message };
  }

  const tokens = Array.from(new Set(tokenDocs.map((d) => d.token).filter(Boolean)));
  if (tokens.length === 0) {
    console.log(`[Push] No device tokens found for user ${userId}. Skipping dispatch.`);
    return { successCount: 0, failureCount: 0, skipped: true };
  }

  // 2. Prepare payload string values for FCM data
  const sanitizedData = {};
  for (const [key, val] of Object.entries(data)) {
    if (val !== undefined && val !== null) {
      sanitizedData[String(key)] = typeof val === "object" ? JSON.stringify(val) : String(val);
    }
  }

  // 3. Construct Multicast Message
  const message = {
    tokens,
    notification: {
      title,
      body: body || "",
    },
    data: sanitizedData,
    android: {
      priority: "high",
      notification: {
        channelId: "messages",
        sound: "default",
        priority: "high",
        defaultSound: true,
        defaultVibrateTimings: true,
        clickAction: "OPEN_CHAT",
      },
    },
    apns: {
      payload: {
        aps: {
          sound: "default",
          badge: 1,
        },
      },
    },
  };

  try {
    const response = await admin.messaging().sendEachForMulticast(message);
    console.log(
      `[Push] Sent to ${userId}: ${response.successCount} succeeded, ${response.failureCount} failed out of ${tokens.length}`
    );

    // 4. Clean up invalid or expired tokens automatically
    const tokensToDelete = [];
    response.responses.forEach((resp, idx) => {
      if (!resp.success && resp.error) {
        const code = resp.error.code;
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-registration-token" ||
          code === "messaging/invalid-argument"
        ) {
          tokensToDelete.push(tokens[idx]);
        }
      }
    });

    if (tokensToDelete.length > 0) {
      try {
        await DeviceToken.deleteMany({ userId, token: { $in: tokensToDelete } });
        console.log(`[Push] Pruned ${tokensToDelete.length} stale FCM token(s) for user ${userId}.`);
      } catch (pruneErr) {
        console.error(`[Push] Error pruning stale tokens:`, pruneErr.message);
      }
    }

    return {
      successCount: response.successCount,
      failureCount: response.failureCount,
      prunedTokens: tokensToDelete.length,
    };
  } catch (err) {
    console.error(`[Push] Failed to execute sendEachForMulticast for user ${userId}:`, err.message);
    return { successCount: 0, failureCount: tokens.length, error: err.message };
  }
}

// --- 4. Express Application & Middleware ---
const app = express();
app.use(cors());
app.use(express.json({ limit: "1mb" }));

// Health Check
app.get("/health", (req, res) => {
  res.json({
    status: "ok",
    service: "universchat-push-backend",
    timestamp: new Date().toISOString(),
    dbConnected: mongoose.connection.readyState === 1,
  });
});

// Middleware: Protect internal APIs with x-api-key header
function requireApiKey(req, res, next) {
  const configuredKey = process.env.NOTIFY_API_KEY;
  if (!configuredKey) {
    return next(); // If not configured in dev, allow with warning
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

// --- 5. Endpoints ---

/**
 * POST /api/devices/register
 * Upserts a device token for a user.
 * Body: { userId: string, token: string, platform?: "android"|"ios" }
 */
app.post("/api/devices/register", async (req, res) => {
  try {
    const { userId, token, platform = "android" } = req.body;
    if (!userId || !token) {
      return res.status(400).json({ error: "userId and token are required fields." });
    }

    const cleanToken = token.trim();
    const cleanUserId = userId.trim();

    const updated = await DeviceToken.findOneAndUpdate(
      { userId: cleanUserId, token: cleanToken },
      {
        userId: cleanUserId,
        token: cleanToken,
        platform: platform.toLowerCase(),
        updatedAt: new Date(),
      },
      { upsert: true, new: true, setDefaultsOnInsert: true }
    );

    res.json({
      ok: true,
      message: "Device token registered successfully.",
      device: {
        id: updated._id,
        userId: updated.userId,
        platform: updated.platform,
        updatedAt: updated.updatedAt,
      },
    });
  } catch (err) {
    console.error("[Devices] Register failed:", err);
    res.status(500).json({ error: "Failed to register device token.", details: err.message });
  }
});

/**
 * POST /api/devices/unregister
 * Removes a device token on user logout.
 * Body: { userId: string, token: string }
 */
app.post("/api/devices/unregister", async (req, res) => {
  try {
    const { userId, token } = req.body;
    if (!userId || !token) {
      return res.status(400).json({ error: "userId and token are required fields." });
    }

    const result = await DeviceToken.deleteMany({
      userId: userId.trim(),
      token: token.trim(),
    });

    res.json({
      ok: true,
      deletedCount: result.deletedCount,
      message: "Device token unregistered successfully.",
    });
  } catch (err) {
    console.error("[Devices] Unregister failed:", err);
    res.status(500).json({ error: "Failed to unregister device token.", details: err.message });
  }
});

/**
 * POST /api/notify
 * Protected notification dispatch endpoint.
 * Header: x-api-key: <NOTIFY_API_KEY>
 * Body: {
 *   userId: string,
 *   title: string,
 *   body: string,
 *   data?: { screen?: string, id?: string, [key: string]: any }
 * }
 */
app.post("/api/notify", requireApiKey, async (req, res) => {
  try {
    const { userId, title, body, data = {} } = req.body;
    if (!userId || !title) {
      return res.status(400).json({ error: "userId and title are required in request body." });
    }

    const result = await sendPushToUser(userId.trim(), {
      title,
      body: body || "",
      data,
    });

    res.json({
      ok: true,
      result,
    });
  } catch (err) {
    console.error("[Notify] Send failed:", err);
    res.status(500).json({ error: "Failed to dispatch push notification.", details: err.message });
  }
});

// Start Server
const PORT = process.env.PORT || 3000;
app.listen(PORT, () => {
  console.log(`[UniversChat Push Backend] Running on port ${PORT}`);
});

module.exports = { app, sendPushToUser };
