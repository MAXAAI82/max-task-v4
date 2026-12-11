const crypto = require("node:crypto");
const { onRequest } = require("firebase-functions/v2/https");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-maxtask-adaa1981-407d-43dd-ac28-9966703ed916";
const db = getFirestore(DATABASE_ID);

/**
 * Verifies Google AdMob Server-Side Verification (SSV) callback signature
 * using Google's official ECDSA public key set and atomically credits the user wallet.
 * Configure this HTTPS endpoint URL in AdMob Console -> Rewarded Ad Unit -> Server-side verification.
 */
exports.admobRewardedSsv = onRequest(async (req, res) => {
  try {
    const { user_id: userId, custom_data: customData, signature, key_id: keyId } = req.query;
    if (!userId || !customData || !signature || !keyId) {
      return res.status(400).send("Missing required AdMob SSV parameters");
    }

    // Fetch Google's official AdMob SSV public keys
    const keysResp = await fetch("https://gstatic.com/admob/reward/verifier-keys.json");
    if (!keysResp.ok) {
      return res.status(502).send("Unable to fetch AdMob verifier keys");
    }
    const { keys } = await keysResp.json();
    const keyEntry = (keys || []).find((k) => String(k.keyId) === String(keyId));
    if (!keyEntry || !keyEntry.pem) {
      return res.status(400).send("Unknown AdMob key_id");
    }

    // Reconstruct raw query string prior to &signature=
    const rawUrl = req.originalUrl || "";
    const queryIdx = rawUrl.indexOf("?");
    const rawQuery = queryIdx >= 0 ? rawUrl.slice(queryIdx + 1) : "";
    const sigIdx = rawQuery.indexOf("&signature=");
    if (sigIdx < 0) {
      return res.status(400).send("Malformed SSV query payload");
    }
    const message = rawQuery.slice(0, sigIdx);

    const verifier = crypto.createVerify("SHA256");
    verifier.update(message);
    verifier.end();

    const sigBuf = Buffer.from(String(signature).replace(/-/g, "+").replace(/_/g, "/"), "base64");
    const isValid = verifier.verify(keyEntry.pem, sigBuf);
    if (!isValid) {
      return res.status(403).send("Invalid AdMob SSV signature");
    }

    const claimId = `${userId}_${customData}`;
    const claimRef = db.collection("ad_claims").doc(claimId);
    const userRef = db.collection("users").doc(String(userId));

    await db.runTransaction(async (tx) => {
      const claimSnap = await tx.get(claimRef);
      if (!claimSnap.exists || claimSnap.get("status") !== "PENDING_VERIFICATION") {
        return;
      }
      const rewardCoins = Number(claimSnap.get("rewardCoins") || 0);
      const adIndex = Number(claimSnap.get("adIndex") || 1);
      const dateKey = String(claimSnap.get("dateKey") || "");
      const userSnap = await tx.get(userRef);
      if (!userSnap.exists || userSnap.get("accountBlocked") === true) {
        return;
      }

      tx.update(claimRef, {
        status: "CREDITED",
        verificationSource: "ADMOB_SSV_VERIFIED",
        updatedAt: FieldValue.serverTimestamp(),
      });
      tx.update(userRef, {
        availableBalance: FieldValue.increment(rewardCoins),
        totalEarned: FieldValue.increment(rewardCoins),
        adsCompletedTotal: FieldValue.increment(1),
        updatedAt: FieldValue.serverTimestamp(),
      });
      const txRef = db.collection("transactions").doc();
      tx.set(txRef, {
        userId: String(userId),
        type: "AD_REWARD",
        direction: "CREDIT",
        amountCoins: rewardCoins,
        title: `Verified AdMob Reward #${adIndex} (${dateKey})`,
        referenceId: claimId,
        createdAt: FieldValue.serverTimestamp(),
      });
      const notifRef = userRef.collection("notifications").doc();
      tx.set(notifRef, {
        title: "Ad Reward Credited!",
        body: `+${rewardCoins} coins verified via AdMob SSV.`,
        category: "AD",
        read: false,
        createdAt: FieldValue.serverTimestamp(),
      });
    });

    return res.status(200).send("OK");
  } catch (err) {
    console.error("AdMob SSV error:", err);
    return res.status(500).send("Internal error");
  }
});

/**
 * Dispatches FCM push notifications when global announcements are created.
 * Requires Firebase Cloud Messaging enabled and clients subscribed to topic "all_users".
 */
exports.onAnnouncementCreated = onDocumentCreated(
  { document: "announcements/{announcementId}", database: DATABASE_ID },
  async (event) => {
    const data = event.data?.data();
    if (!data || !data.active) return;
    try {
      await getMessaging().send({
        topic: "all_users",
        notification: {
          title: String(data.title || "Max Task Update"),
          body: String(data.body || ""),
        },
      });
    } catch (err) {
      console.warn("FCM dispatch skipped or not configured:", err.message);
    }
  }
);
