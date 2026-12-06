const crypto = require("node:crypto");
const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const admin = require("firebase-admin");

admin.initializeApp();

const UPDATE_WEBHOOK_SECRET = defineSecret("UPDATE_WEBHOOK_SECRET");
const APP_UPDATES_TOPIC = "app_updates";

function verifySecret(provided, expected) {
  if (typeof provided !== "string" || typeof expected !== "string") {
    return false;
  }
  const a = Buffer.from(provided, "utf8");
  const b = Buffer.from(expected, "utf8");
  if (a.length !== b.length || a.length === 0) {
    return false;
  }
  return crypto.timingSafeEqual(a, b);
}

exports.notifyAppUpdate = onRequest(
  {
    region: "europe-west3",
    secrets: [UPDATE_WEBHOOK_SECRET],
    cors: false,
  },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ error: "Method Not Allowed" });
      return;
    }

    const providedSecret = req.get("x-webhook-secret") || "";
    const expectedSecret = UPDATE_WEBHOOK_SECRET.value();
    if (!verifySecret(providedSecret, expectedSecret)) {
      res.status(401).json({ error: "Unauthorized webhook signature" });
      return;
    }

    const {
      versionName,
      versionCode = "",
      releaseNotes = "",
      releaseUrl = "",
      publishedAt = "",
    } = req.body || {};

    if (!versionName || typeof versionName !== "string") {
      res.status(400).json({ error: "Missing or invalid versionName" });
      return;
    }

    let cleanVersion = versionName.trim().slice(0, 40);
    if (/^\.\d+\.\d+\.\d+$/.test(cleanVersion)) {
      cleanVersion = `v${cleanVersion}`;
    }
    if (!/^v\.\d+\.\d+\.\d+$/.test(cleanVersion)) {
      res.status(400).json({ error: `Invalid versionName format: ${cleanVersion}` });
      return;
    }
    const cleanNotes = String(releaseNotes || `YADDA ${cleanVersion} kullanıma hazır.`)
      .trim()
      .slice(0, 300);

    const message = {
      topic: APP_UPDATES_TOPIC,
      notification: {
        title: `YADDA ${cleanVersion} Yayınlandı`,
        body: cleanNotes,
      },
      data: {
        type: "app_update",
        category: "APP_UPDATE",
        versionName: cleanVersion,
        versionCode: String(versionCode || ""),
        releaseNotes: cleanNotes,
        releaseUrl: String(releaseUrl || ""),
        publishedAt: String(publishedAt || ""),
        dedupeKey: `app_update_${cleanVersion}`,
      },
      android: {
        priority: "high",
        notification: {
          channelId: "tamira_updates",
        },
      },
    };

    try {
      const messageId = await admin.messaging().send(message);
      res.status(200).json({ ok: true, messageId, topic: APP_UPDATES_TOPIC });
    } catch (err) {
      console.error("FCM send failed:", err);
      res.status(500).json({ error: "Failed to send FCM update notification" });
    }
  }
);
