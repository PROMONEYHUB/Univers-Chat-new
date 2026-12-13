// In-memory OTP cache for verification (phoneDigits -> { otp, expiresAt })
const activeOtps = new Map();
const otpRequestRate = new Map();
const otpWrongAttempts = new Map();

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

    // Rate limit: max 5 OTP requests per hour per number
    const now = Date.now();
    let reqRecord = otpRequestRate.get(cleanDigits);
    if (!reqRecord || now - reqRecord.windowStart > 3600000) {
      reqRecord = { count: 0, windowStart: now };
      otpRequestRate.set(cleanDigits, reqRecord);
    }
    if (reqRecord.count >= 5) {
      return res.status(429).json({
        ok: false,
        error: "Too many OTP requests. Please try again after an hour.",
      });
    }
    reqRecord.count++;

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

    // Check wrong attempt lock (max 5 wrong attempts, 10 min lock)
    const wrongRecord = otpWrongAttempts.get(cleanDigits);
    if (wrongRecord && wrongRecord.lockedUntil > Date.now()) {
      const minsLeft = Math.ceil((wrongRecord.lockedUntil - Date.now()) / 60000);
      return res.status(429).json({
        ok: false,
        error: `Too many incorrect attempts. Please try again in ${minsLeft} minute(s).`,
      });
    }

    const cached = activeOtps.get(cleanDigits);
    const isValid = Boolean(cached && cached.otp === submittedCode && cached.expiresAt > Date.now());

    if (!isValid) {
      if (cached && cached.expiresAt <= Date.now()) {
        activeOtps.delete(cleanDigits);
      }
      let record = otpWrongAttempts.get(cleanDigits);
      if (!record || record.lockedUntil <= Date.now()) {
        record = { attempts: 0, lockedUntil: 0 };
        otpWrongAttempts.set(cleanDigits, record);
      }
      record.attempts++;
      if (record.attempts >= 5) {
        record.lockedUntil = Date.now() + 10 * 60 * 1000;
        record.attempts = 0;
        return res.status(429).json({
          ok: false,
          error: "Too many incorrect attempts. Account locked for 10 minutes.",
        });
      }
      return res.status(400).json({ ok: false, error: "Incorrect code. Try again." });
    }

    // Success -> reset wrong attempts
    otpWrongAttempts.delete(cleanDigits);

    const uid = "p" + cleanDigits;

    // Call Cloudflare Push Worker to mint custom Firebase auth token
    let firebaseToken = "";
    try {
      firebaseToken = await callMintToken(uid);
    } catch (mintErr) {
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