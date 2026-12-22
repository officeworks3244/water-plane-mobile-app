/**
 * PROPOSED Firebase Cloud Functions for The Mineral Water Shop
 * STATUS: NOT DEPLOYED — review and approve before running `firebase deploy --only functions`.
 *
 * Uses the named Firestore database:
 *   ai-studio-android-aquaflow-db47f8aa-575d-4f71-8f36-c785730d80d7
 */
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const admin = require("firebase-admin");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

admin.initializeApp();
const DATABASE_ID = "ai-studio-android-aquaflow-db47f8aa-575d-4f71-8f36-c785730d80d7";
const db = getFirestore(DATABASE_ID);

async function requireActiveOwnerOrAdmin(auth) {
  if (!auth || !auth.uid) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  const adminSnap = await db.collection("admins").doc(auth.uid).get();
  if (!adminSnap.exists || adminSnap.data().accountStatus !== "active") {
    throw new HttpsError("permission-denied", "Active owner or admin authorization required.");
  }
  return adminSnap.data();
}

/**
 * Trusted server-side Rider account provisioning.
 * Creates the Firebase Auth user using Admin SDK WITHOUT touching the calling Admin's session,
 * writes users/{uid} and riders/{uid}, logs audit event, and NEVER stores plaintext passwords.
 */
exports.createRiderAccount = onCall(async (request) => {
  const actor = await requireActiveOwnerOrAdmin(request.auth);
  if (actor.role !== "owner" && actor.permissions?.riders !== true) {
    throw new HttpsError("permission-denied", "Missing rider management permission.");
  }

  const { fullName, email, temporaryPassword, phone = null, assignedArea = "" } = request.data || {};
  const cleanEmail = String(email || "").trim().toLowerCase();
  const cleanName = String(fullName || "").trim();
  const cleanPass = String(temporaryPassword || "");

  if (!cleanName || !cleanEmail.includes("@") || cleanPass.length < 6) {
    throw new HttpsError("invalid-argument", "Provide valid name, email, and password (min 6 chars).");
  }

  let userRecord;
  try {
    userRecord = await admin.auth().createUser({
      email: cleanEmail,
      password: cleanPass,
      displayName: cleanName,
      disabled: false,
    });
  } catch (err) {
    if (err.code === "auth/email-already-exists") {
      throw new HttpsError("already-exists", "An account with this email already exists.");
    }
    throw new HttpsError("internal", err.message || "Unable to create Auth user.");
  }

  const uid = userRecord.uid;
  const batch = db.batch();
  batch.set(db.collection("users").doc(uid), {
    uid,
    fullName: cleanName,
    email: cleanEmail,
    role: "rider",
    accountStatus: "active",
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });
  batch.set(db.collection("riders").doc(uid), {
    uid,
    fullName: cleanName,
    email: cleanEmail,
    phone: phone ? String(phone).trim() : null,
    assignedArea: String(assignedArea).trim(),
    accountStatus: "active",
    dutyStatus: "off_duty",
    loadedFullBottles: 0,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });
  batch.set(db.collection("auditLogs").doc(), {
    actorUid: request.auth.uid,
    actorRole: actor.role,
    action: "create_rider_server",
    targetCollection: "riders",
    targetId: uid,
    summary: `Server provisioned rider ${cleanEmail}`,
    createdAt: FieldValue.serverTimestamp(),
  });
  await batch.commit();

  return { uid, email: cleanEmail, fullName: cleanName };
});

/**
 * PROPOSED scheduled generator for next-day delivery order sheets.
 * Runs daily at 22:00 Asia/Karachi ONLY after explicit deployment & Cloud Scheduler enablement.
 */
exports.generateNextDayOrderSheets = onSchedule(
  { schedule: "0 22 * * *", timeZone: "Asia/Karachi" },
  async () => {
    const tomorrow = new Date(Date.now() + 24 * 60 * 60 * 1000).toISOString().slice(0, 10);
    const customersSnap = await db.collection("customers")
      .where("accountStatus", "==", "active")
      .get();

    const batch = db.batch();
    let count = 0;
    for (const doc of customersSnap.docs) {
      const c = doc.data();
      if (!c.dailyBottleQuantity || c.dailyBottleQuantity <= 0) continue;
      const orderId = `auto_${doc.id}_${tomorrow}`;
      const orderRef = db.collection("orders").doc(orderId);
      const existing = await orderRef.get();
      if (existing.exists) continue;
      batch.set(orderRef, {
        customerId: doc.id,
        riderId: c.assignedRiderId || null,
        bottleQuantity: c.dailyBottleQuantity,
        timeSlot: c.preferredTimeSlot || "Morning",
        customerDisplayName: c.fullName || "",
        deliveryAddress: c.address || "",
        deliveryArea: c.area || "",
        deliveryLandmark: c.landmark || "",
        deliveryDate: tomorrow,
        status: c.assignedRiderId ? "assigned" : "pending",
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
      count += 1;
    }
    if (count > 0) await batch.commit();
  },
);
