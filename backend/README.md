# Univers Chat Backend Services

## 1. Push Notification Backend (Node.js + Express + MongoDB + Firebase Admin)

Deployed on Render (free tier) to deliver high-priority **data-only** FCM wakeups for messages and calls even when recipients have closed Univers Chat from background/Recents — no Blaze plan or 24/7 app service needed.

### Environment Variables
- `PORT`: (Set automatically by Render, default `3000`)
- `MONGODB_URI`: `mongodb+srv://Universchat:sbza0knNv4pWKa8f@cluster0.j6mpzsi.mongodb.net/universchat_push?retryWrites=true&w=majority`
- `FIREBASE_SERVICE_ACCOUNT`: Stringified JSON of Firebase Admin service account private key (from Firebase Console → Project Settings → Service accounts → Generate new private key).
- `NOTIFY_API_KEY`: Secret string required in `x-api-key` header (e.g., `k8Qw2mZx9Lp4Tn7Rv3Ya`).
- `FIRESTORE_DATABASE_ID`: `ai-studio-android-pulsecha-e97cfd46-bc45-4fb2-80d8-677c380a25e2`

### API Endpoints
- `GET /health` — Service health, MongoDB status, and Firebase Admin / Firestore status.
- `POST /api/devices/register` — Saves/upserts `{ userId, token, platform }`.
- `POST /api/devices/unregister` — Removes `{ userId, token }` on logout.
- `POST /api/notify` (`x-api-key`) — Sends high-priority data-only FCM push to `userId` or `recipientIds`.
- `POST /api/notify-message` (`x-api-key`) — Sends high-priority data-only message wakeup (respects `mutedBy`, `blockedUserIds`, `notificationsEnabled`).
- `POST /api/notify-call` (`x-api-key`) — Sends `call_incoming` (30s TTL) or `call_ended` (10s TTL) wakeup.

---

## 2. WhatsApp OTP Service (Render)
- **Base URL:** `https://universchat-otp.onrender.com`
- **API Key:** `k8Qw2mZx9Lp4Tn7Rv3Ya` (required in `x-api-key` header)
- **Health / Reachability:** `GET /ping` (returns `{"status":"awake","whatsappConnected":true}`)
- **QR Pairing:** `GET /qr?key=k8Qw2mZx9Lp4Tn7Rv3Ya`
- **Request OTP:** `POST /request-otp` (body: `{"phone": "+91XXXXXXXXXX"}`)
- **Verify OTP:** `POST /verify-otp` (body: `{"phone": "+91XXXXXXXXXX", "otp": "123456"}`)
  - On OTP verified: calls `POST {PUSH_WORKER_URL}/mint-token` with header `x-mint-secret: {MINT_SECRET}` and body `{"uid": "p" + phoneDigits}`.
  - Returns `firebaseToken` and `uid`.
  - Secrets:
    - `PUSH_WORKER_URL`: `https://universchat-push.esportgaminghub.workers.dev`
    - `MINT_SECRET`: Configured securely on Render / server (never logged or exposed to app).
