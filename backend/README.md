# Univers Chat Backend Services

## 1. Push Notification Backend (Node.js + Express + MongoDB + Firebase Admin)

Deployed on Render to handle device FCM token registration, multi-device management, and high-priority push dispatches.

### Environment Variables
- `PORT`: (Set automatically by Render, default `3000`)
- `MONGODB_URI`: `mongodb+srv://Universchat:sbza0knNv4pWKa8f@cluster0.j6mpzsi.mongodb.net/universchat_push?retryWrites=true&w=majority`
- `FIREBASE_SERVICE_ACCOUNT`: Stringified JSON of Firebase Admin service account private key.
- `NOTIFY_API_KEY`: Secret string required in `x-api-key` header (e.g., `k8Qw2mZx9Lp4Tn7Rv3Ya`).

### API Endpoints
- `GET /health` — Service health and database connection status.
- `POST /api/devices/register`
  - Body: `{"userId": "USER_ID", "token": "FCM_REGISTRATION_TOKEN", "platform": "android"}`
  - Saves or upserts device token.
- `POST /api/devices/unregister`
  - Body: `{"userId": "USER_ID", "token": "FCM_REGISTRATION_TOKEN"}`
  - Removes device token on sign-out.
- `POST /api/notify` (Protected by `x-api-key: NOTIFY_API_KEY`)
  - Body:
    ```json
    {
      "userId": "TARGET_USER_ID",
      "title": "Alex Vance",
      "body": "Hey, are you free for a call?",
      "data": {
        "screen": "chat",
        "id": "CONVERSATION_ID"
      }
    }
    ```

---

## 2. WhatsApp OTP Service (Render)
- **Base URL:** `https://universchat-otp.onrender.com`
- **API Key:** `k8Qw2mZx9Lp4Tn7Rv3Ya` (required in `x-api-key` header)
- **Health / Reachability:** `GET /ping` (returns `{"status":"awake","whatsappConnected":true}`)
- **QR Pairing:** `GET /qr?key=k8Qw2mZx9Lp4Tn7Rv3Ya`
- **Request OTP:** `POST /request-otp` (body: `{"phone": "+91XXXXXXXXXX"}`)
- **Verify OTP:** `POST /verify-otp` (body: `{"phone": "+91XXXXXXXXXX", "otp": "123456"}`)

