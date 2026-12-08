/* eslint-disable no-undef */
// Web Push & Firebase Cloud Messaging Background Service Worker for Univers Chat

const PROJECT_ID = "gen-lang-client-0069436027";
const FUNCTION_REGION = "asia-east1";

self.addEventListener("install", (event) => {
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(self.clients.claim());
});

// Background push notification event listener
self.addEventListener("push", (event) => {
  if (!event.data) return;

  let payload = {};
  try {
    payload = event.data.json();
  } catch (e) {
    payload = { data: { text: event.data.text() } };
  }

  const data = payload.data || {};
  const notification = payload.notification || {};

  // 1. Handle incoming call notification
  if (data.type === "call_incoming") {
    const callerName = data.callerName || "Someone";
    const isVideo = data.isVideoCall === "true";
    const callTitle = `Incoming ${isVideo ? "Video" : "Voice"} Call`;
    const callBody = `${callerName} is calling you...`;

    event.waitUntil(
      self.registration.showNotification(callTitle, {
        body: callBody,
        icon: data.callerPhotoUrl || "/universchat_logo_512.png",
        badge: "/universchat_logo_512.png",
        tag: `call-${data.callId}`,
        requireInteraction: true,
        renotify: true,
        vibrate: [500, 250, 500, 250, 500, 250, 500],
        data: data,
        actions: [
          { action: "accept", title: "Accept" },
          { action: "decline", title: "Decline" },
        ],
      })
    );
    return;
  }

  // 2. Handle call ended/dismissal
  if (data.type === "call_ended") {
    event.waitUntil(
      self.registration.getNotifications({ tag: `call-${data.callId}` }).then((notifications) => {
        notifications.forEach((notif) => notif.close());
      })
    );
    return;
  }

  // 3. Handle incoming message notification
  const title = notification.title || data.senderName || "Univers Chat";
  const body = notification.body || data.text || "You have a new message";
  const convId = data.conversationId || "general";

  event.waitUntil(
    self.registration.showNotification(title, {
      body: body,
      icon: "/universchat_logo_512.png",
      badge: "/universchat_logo_512.png",
      tag: `conv-${convId}`,
      renotify: true,
      data: data,
      actions: [
        { action: "open", title: "Open" },
      ],
    })
  );
});

// Notification click router
self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const data = event.notification.data || {};
  const action = event.action;

  // Handle Decline button action on incoming call
  if (action === "decline") {
    const callId = data.callId || data.call_id;
    if (callId) {
      const declineTask = async () => {
        // 1. Notify all open client tabs to decline locally if active
        const windowClients = await clients.matchAll({ type: "window", includeUncontrolled: true });
        for (const client of windowClients) {
          client.postMessage({
            type: "CALL_DECLINED",
            callId: callId,
          });
        }

        // 2. Execute secure HTTPS Cloud Function endpoint with declineToken verification
        const token = data.declineToken || "";
        const endpointUrl = `https://${FUNCTION_REGION}-${PROJECT_ID}.cloudfunctions.net/declineCallWeb?callId=${encodeURIComponent(callId)}&token=${encodeURIComponent(token)}`;
        try {
          await fetch(endpointUrl, {
            method: "GET",
            mode: "no-cors",
          });
        } catch (err) {
          console.error("Failed to decline call via secure HTTPS endpoint:", err);
        }
      };

      event.waitUntil(declineTask());
    }
    return;
  }

  let targetUrl = "/";
  if (data.type === "call_incoming") {
    targetUrl = `/?callId=${data.callId}&accept=true`;
  } else if (data.conversationId) {
    targetUrl = `/?conversationId=${data.conversationId}`;
  }

  event.waitUntil(
    clients.matchAll({ type: "window", includeUncontrolled: true }).then((windowClients) => {
      // Focus existing tab if open
      for (const client of windowClients) {
        if (client.url.includes(self.location.origin) && "focus" in client) {
          client.navigate(targetUrl);
          return client.focus();
        }
      }
      // Otherwise open a new window
      if (clients.openWindow) {
        return clients.openWindow(targetUrl);
      }
    })
  );
});
