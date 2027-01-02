import * as admin from "firebase-admin";
import { randomUUID } from "crypto";
import { FieldValue } from "firebase-admin/firestore";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import {
  onDocumentCreated,
  onDocumentUpdated,
  onDocumentWritten,
} from "firebase-functions/v2/firestore";
import {
  DATABASE_ID,
  ensureAdminInitialized,
  getPlantFirestore,
  getPlantMessaging,
} from "./config";
import {
  createFirestoreMonthlyBillingAdapter,
  formatDateKarachi,
  getPreviousBillingMonthKarachi,
  isValidBillingMonth,
  runMonthlyBillingCycle,
} from "./billing/monthlyBilling";
import { createFirestoreNotificationAdapter, dispatchNotifications } from "./notifications/service";
import {
  handleAnnouncementCreated,
  handleCashCollectionCreated,
  handleCashCollectionUpdated,
  handleCashHandoverChanged,
  handleComplaintCreated,
  handleComplaintUpdated,
  handleCustomerCreated,
  handleCustomerUpdated,
  handleDailyStockRecordWritten,
  handleDeliveryCreated,
  handleDeliveryUpdated,
  handleMonthlyBillChanged,
  handleOrderCreated,
  handleOrderUpdated,
  handlePaymentCreated,
  handlePaymentSubmissionCreated,
  handlePaymentSubmissionUpdated,
  handleRiderAssignmentChanged,
  handleRiderUpdated,
  handleSendOutstandingPaymentReminders,
  handleUrgentRequestCreated,
  handleUrgentRequestUpdated,
} from "./notifications/handlers";

ensureAdminInitialized();
const db = getPlantFirestore();
const notificationAdapter = createFirestoreNotificationAdapter(db, getPlantMessaging());
const billingAdapter = createFirestoreMonthlyBillingAdapter(db);

async function requireActiveOwnerOrAdmin(auth: { uid?: string } | undefined) {
  if (!auth || !auth.uid) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  const adminSnap = await db.collection("admins").doc(auth.uid).get();
  if (!adminSnap.exists || adminSnap.data()?.accountStatus !== "active") {
    throw new HttpsError("permission-denied", "Active owner or admin authorization required.");
  }
  return adminSnap.data() as Record<string, unknown>;
}

function normalizePhoneForLookup(raw: unknown): string | null {
  const trimmed = String(raw || "").trim();
  if (!trimmed || trimmed.includes("@")) return null;
  let digits = trimmed.replace(/\D/g, "");
  if (digits.startsWith("00")) {
    digits = digits.slice(2);
  }
  if (digits.startsWith("920") && digits.length === 13) {
    digits = "92" + digits.slice(3);
  } else if (digits.startsWith("92") && (digits.length === 11 || digits.length === 12)) {
    // already canonical
  } else if (digits.startsWith("03") && digits.length === 11) {
    digits = "92" + digits.slice(1);
  } else if (digits.startsWith("3") && digits.length === 10) {
    digits = "92" + digits;
  } else if (digits.startsWith("0") && (digits.length === 10 || digits.length === 11)) {
    digits = "92" + digits.slice(1);
  }
  return digits.length >= 7 && digits.length <= 15 ? digits : null;
}

/**
 * Trusted server-side Rider account provisioning without replacing the caller's Auth session.
 */
export const createRiderAccount = onCall(async (request) => {
  const actor = await requireActiveOwnerOrAdmin(request.auth);
  const perms = (actor.permissions as Record<string, unknown> | undefined) || {};
  if (actor.role !== "owner" && perms.riders !== true) {
    throw new HttpsError("permission-denied", "Missing rider management permission.");
  }

  const data = (request.data || {}) as Record<string, unknown>;
  const cleanEmail = String(data.email || "").trim().toLowerCase();
  const cleanName = String(data.fullName || "").trim();
  const cleanPass = String(data.temporaryPassword || "");
  const cleanPhone = String(data.phone || "").trim();
  const phoneKey = normalizePhoneForLookup(cleanPhone);
  const assignedArea = String(data.assignedArea || "").trim();

  if (!cleanName || !cleanEmail.includes("@") || cleanPass.length < 6) {
    throw new HttpsError("invalid-argument", "Provide valid name, email, and password (min 6 chars).");
  }
  if (!phoneKey) {
    throw new HttpsError("invalid-argument", "Provide a valid phone number for rider sign-in.");
  }

  const lookupRef = db.collection("riderLoginLookup").doc(phoneKey);
  const existingLookup = await lookupRef.get();
  if (existingLookup.exists) {
    throw new HttpsError("already-exists", "A rider account with this phone number already exists.");
  }

  let userRecord;
  try {
    userRecord = await admin.auth().createUser({
      email: cleanEmail,
      password: cleanPass,
      displayName: cleanName,
      disabled: false,
    });
  } catch (err: unknown) {
    const code = (err as { code?: string })?.code;
    const msg = (err as { message?: string })?.message;
    if (code === "auth/email-already-exists") {
      throw new HttpsError("already-exists", "An account with this email already exists.");
    }
    throw new HttpsError("internal", msg || "Unable to create Auth user.");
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
    phone: cleanPhone,
    assignedArea,
    accountStatus: "active",
    dutyStatus: "off_duty",
    loadedFullBottles: 0,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });
  batch.set(lookupRef, {
    email: cleanEmail,
    riderUid: uid,
    active: true,
    updatedAt: FieldValue.serverTimestamp(),
  });
  batch.set(db.collection("auditLogs").doc(), {
    actorUid: request.auth?.uid || "",
    actorRole: String(actor.role || "owner"),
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
 * Scheduled generator for next-day delivery order sheets (22:00 Asia/Karachi).
 */
export const generateNextDayOrderSheets = onSchedule(
  { schedule: "0 22 * * *", timeZone: "Asia/Karachi" },
  async () => {
    const tomorrow = formatDateKarachi(new Date(Date.now() + 24 * 60 * 60 * 1000));
    const customersSnap = await db.collection("customers")
      .where("accountStatus", "==", "active")
      .get();

    const MAX_WRITES_PER_BATCH = 400;
    let batch = db.batch();
    let batchWrites = 0;

    const commitIfNeeded = async (force = false) => {
      if (batchWrites > 0 && (force || batchWrites >= MAX_WRITES_PER_BATCH)) {
        await batch.commit();
        batch = db.batch();
        batchWrites = 0;
      }
    };

    for (const doc of customersSnap.docs) {
      const c = doc.data();
      if (c.recurringEnabled === false) continue;
      if (!c.dailyBottleQuantity || c.dailyBottleQuantity <= 0) continue;

      const orderId = `auto_${doc.id}_${tomorrow}`;
      const orderRef = db.collection("orders").doc(orderId);
      const existingOrder = await orderRef.get();
      if (!existingOrder.exists) {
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
        batchWrites += 1;
        await commitIfNeeded();
      }

      if (c.assignedRiderId) {
        const deliveryId = `del_${orderId}`;
        const deliveryRef = db.collection("deliveries").doc(deliveryId);
        const existingDelivery = await deliveryRef.get();
        if (!existingDelivery.exists) {
          batch.set(deliveryRef, {
            customerId: doc.id,
            riderId: String(c.assignedRiderId),
            orderId,
            requestedQuantity: c.dailyBottleQuantity,
            deliveredQuantity: 0,
            emptyReturnedQuantity: 0,
            customerDisplayName: c.fullName || "",
            deliveryAddress: c.address || "",
            deliveryArea: c.area || "",
            deliveryLandmark: c.landmark || "",
            deliveryDate: tomorrow,
            timeSlot: c.preferredTimeSlot || "Morning",
            status: "scheduled",
            createdAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp(),
          });
          batchWrites += 1;
          await commitIfNeeded();
        }
      }
    }

    await commitIfNeeded(true);
  },
);

/**
 * Automatic Monthly Bill Generation (1st of every month at 00:05 Asia/Karachi).
 * Calculates idempotent statements for the previous billing month on the named Firestore database.
 */
export const generateMonthlyBills = onSchedule(
  { schedule: "5 0 1 * *", timeZone: "Asia/Karachi" },
  async () => {
    const billingMonth = getPreviousBillingMonthKarachi(new Date());
    await runMonthlyBillingCycle(
      billingAdapter,
      billingMonth,
      "scheduled",
      "system_scheduler",
    );
  },
);

/**
 * Secure manual generation / retry trigger restricted to active Owner/Admin accounts.
 */
export const runMonthlyBillingNow = onCall(async (request) => {
  const actor = await requireActiveOwnerOrAdmin(request.auth);
  const data = (request.data || {}) as Record<string, unknown>;
  const rawMonth = typeof data.billingMonth === "string" ? data.billingMonth.trim() : "";
  const billingMonth = rawMonth || getPreviousBillingMonthKarachi(new Date());
  if (!isValidBillingMonth(billingMonth)) {
    throw new HttpsError("invalid-argument", "Provide billingMonth in YYYY-MM format.");
  }

  const summary = await runMonthlyBillingCycle(
    billingAdapter,
    billingMonth,
    "manual_retry",
    request.auth?.uid || "owner",
  );

  await db.collection("auditLogs").add({
    actorUid: request.auth?.uid || "",
    actorRole: String(actor.role || "owner"),
    action: "run_monthly_billing",
    targetCollection: "billingRuns",
    targetId: billingMonth,
    summary: `Monthly billing ${billingMonth}: generated=${summary.generatedCount}, duplicates=${summary.skippedDuplicateCount}, failed=${summary.failedCount}`,
    createdAt: FieldValue.serverTimestamp(),
  });

  return summary;
});

/**
 * Owner/Admin initiated custom push notification for explicitly selected customers.
 * All recipient validation and FCM dispatch happens server-side.
 */
export const sendCustomCustomerNotification = onCall(
  { region: "us-central1", timeoutSeconds: 540, memory: "512MiB" },
  async (request) => {
    const actor = await requireActiveOwnerOrAdmin(request.auth);
    const permissions = (actor.permissions as Record<string, unknown> | undefined) || {};
    if (
      actor.role !== "owner" &&
      permissions.customers !== true &&
      permissions.dashboard !== true &&
      permissions.notifications !== true
    ) {
      throw new HttpsError("permission-denied", "Customer management or notification permission is required.");
    }

    const data = (request.data || {}) as Record<string, unknown>;
    const title = typeof data.title === "string" ? data.title.trim() : "";
    const body = typeof data.body === "string" ? data.body.trim() : "";
    const rawUids = Array.isArray(data.customerUids) ? data.customerUids : [];
    const customerUids = Array.from(new Set(rawUids
      .filter((value): value is string => typeof value === "string")
      .map((value) => value.trim())
      .filter(Boolean)));

    if (!title || title.length > 120) {
      throw new HttpsError("invalid-argument", "Notification title is required (maximum 120 characters).");
    }
    if (!body || body.length > 500) {
      throw new HttpsError("invalid-argument", "Notification message is required (maximum 500 characters).");
    }
    if (customerUids.length === 0 || customerUids.length > 500) {
      throw new HttpsError("invalid-argument", "Select between 1 and 500 customers.");
    }

    const customerRefs = customerUids.map((uid) => db.collection("customers").doc(uid));
    const customerDocs = await db.getAll(...customerRefs);
    const eligibleUids: string[] = [];
    for (let i = 0; i < customerDocs.length; i += 1) {
      const snap = customerDocs[i];
      if (!snap.exists) continue;
      const customer = snap.data() || {};
      const status = String(customer.accountStatus || customer.status || "").trim().toLowerCase();
      if (
        customer.isActive === false ||
        customer.deleted === true ||
        customer.isDeleted === true ||
        status === "inactive" ||
        status === "disabled" ||
        status === "deactivated" ||
        status === "suspended" ||
        status === "deleted"
      ) {
        continue;
      }
      eligibleUids.push(snap.id);
    }

    if (eligibleUids.length === 0) {
      throw new HttpsError("failed-precondition", "None of the selected customers are active and eligible.");
    }

    const eventKey = `custom_customer_announcement_${randomUUID()}`;
    const result = await dispatchNotifications(notificationAdapter, {
      eventKey,
      recipientUids: eligibleUids,
      title,
      body,
      category: "announcements",
      eventType: "custom_announcement",
      relatedId: eventKey,
      relatedCollection: "announcements",
      targetRole: "customer",
      targetTab: "home",
      androidChannelId: "aquaflow_announcements",
      highPriority: false,
    });

    await db.collection("auditLogs").add({
      actorUid: request.auth?.uid || "",
      actorRole: String(actor.role || "admin"),
      action: "send_custom_customer_notification",
      targetCollection: "notifications",
      targetId: eventKey,
      summary: `Sent custom notification to ${result.recipientCount} customer(s): ${title}`,
      createdAt: FieldValue.serverTimestamp(),
    });

    return result;
  },
);

// ---------------------------------------------------------------------------
// REAL-TIME NOTIFICATION FIRESTORE TRIGGERS (NAMED DATABASE ONLY)
// ---------------------------------------------------------------------------

export const onComplaintCreated = onDocumentCreated(
  { document: "complaints/{complaintId}", database: DATABASE_ID },
  async (event) => {
    await handleComplaintCreated(
      notificationAdapter,
      event.params.complaintId,
      event.data?.data(),
    );
  },
);

export const onComplaintUpdated = onDocumentUpdated(
  { document: "complaints/{complaintId}", database: DATABASE_ID },
  async (event) => {
    await handleComplaintUpdated(
      notificationAdapter,
      event.params.complaintId,
      event.data?.before.data(),
      event.data?.after.data(),
    );
  },
);

export const onUrgentRequestCreated = onDocumentCreated(
  { document: "urgentRequests/{requestId}", database: DATABASE_ID },
  async (event) => {
    await handleUrgentRequestCreated(
      notificationAdapter,
      event.params.requestId,
      event.data?.data(),
    );
  },
);

export const onUrgentRequestUpdated = onDocumentUpdated(
  { document: "urgentRequests/{requestId}", database: DATABASE_ID },
  async (event) => {
    await handleUrgentRequestUpdated(
      notificationAdapter,
      event.params.requestId,
      event.data?.before.data(),
      event.data?.after.data(),
    );
  },
);

export const onOrderCreated = onDocumentCreated(
  { document: "orders/{orderId}", database: DATABASE_ID },
  async (event) => {
    await handleOrderCreated(
      notificationAdapter,
      event.params.orderId,
      event.data?.data(),
    );
  },
);

export const onOrderUpdated = onDocumentUpdated(
  { document: "orders/{orderId}", database: DATABASE_ID },
  async (event) => {
    await handleOrderUpdated(
      notificationAdapter,
      event.params.orderId,
      event.data?.before.data(),
      event.data?.after.data(),
    );
  },
);

export const onDeliveryCreated = onDocumentCreated(
  { document: "deliveries/{deliveryId}", database: DATABASE_ID },
  async (event) => {
    await handleDeliveryCreated(
      notificationAdapter,
      event.params.deliveryId,
      event.data?.data(),
    );
  },
);

export const onDeliveryUpdated = onDocumentUpdated(
  { document: "deliveries/{deliveryId}", database: DATABASE_ID },
  async (event) => {
    await handleDeliveryUpdated(
      notificationAdapter,
      event.params.deliveryId,
      event.data?.before.data(),
      event.data?.after.data(),
    );
  },
);

export const onPaymentSubmissionCreated = onDocumentCreated(
  { document: "paymentSubmissions/{subId}", database: DATABASE_ID },
  async (event) => {
    await handlePaymentSubmissionCreated(
      notificationAdapter,
      event.params.subId,
      event.data?.data(),
    );
  },
);

export const onPaymentSubmissionUpdated = onDocumentUpdated(
  { document: "paymentSubmissions/{subId}", database: DATABASE_ID },
  async (event) => {
    await handlePaymentSubmissionUpdated(
      notificationAdapter,
      event.params.subId,
      event.data?.before.data(),
      event.data?.after.data(),
    );
  },
);

export const onPaymentCreated = onDocumentCreated(
  { document: "payments/{paymentId}", database: DATABASE_ID },
  async (event) => {
    await handlePaymentCreated(
      notificationAdapter,
      event.params.paymentId,
      event.data?.data(),
    );
  },
);

export const onMonthlyBillWritten = onDocumentWritten(
  { document: "monthlyBills/{billId}", database: DATABASE_ID },
  async (event) => {
    await handleMonthlyBillChanged(
      notificationAdapter,
      event.params.billId,
      event.data?.before.data(),
      event.data?.after.data(),
    );
  },
);

export const onCustomerCreated = onDocumentCreated(
  { document: "customers/{uid}", database: DATABASE_ID },
  async (event) => {
    await handleCustomerCreated(
      notificationAdapter,
      event.params.uid,
      event.data?.data(),
    );
  },
);

export const onCustomerUpdated = onDocumentUpdated(
  { document: "customers/{uid}", database: DATABASE_ID },
  async (event) => {
    await handleCustomerUpdated(
      notificationAdapter,
      event.params.uid,
      event.data?.before.data(),
      event.data?.after.data(),
    );
  },
);

export const onCustomerRiderAssignmentWritten = onDocumentWritten(
  { document: "customerRiderAssignments/{assignmentId}", database: DATABASE_ID },
  async (event) => {
    await handleRiderAssignmentChanged(
      notificationAdapter,
      event.params.assignmentId,
      event.data?.before.data(),
      event.data?.after.data(),
    );
  },
);

export const onRiderCashHandoverWritten = onDocumentWritten(
  { document: "riderCashHandovers/{handoverId}", database: DATABASE_ID },
  async (event) => {
    await handleCashHandoverChanged(
      notificationAdapter,
      event.params.handoverId,
      event.data?.before.data(),
      event.data?.after.data(),
    );
  },
);

export const onRiderUpdated = onDocumentUpdated(
  { document: "riders/{uid}", database: DATABASE_ID },
  async (event) => {
    await handleRiderUpdated(
      notificationAdapter,
      event.params.uid,
      event.data?.before.data(),
      event.data?.after.data(),
    );
  },
);

export const onCashCollectionCreated = onDocumentCreated(
  { document: "cashCollections/{colId}", database: DATABASE_ID },
  async (event) => {
    await handleCashCollectionCreated(
      notificationAdapter,
      event.params.colId,
      event.data?.data(),
    );
  },
);

export const onCashCollectionUpdated = onDocumentUpdated(
  { document: "cashCollections/{colId}", database: DATABASE_ID },
  async (event) => {
    await handleCashCollectionUpdated(
      notificationAdapter,
      event.params.colId,
      event.data?.before.data(),
      event.data?.after.data(),
    );
  },
);

export const onDailyStockRecordWritten = onDocumentWritten(
  { document: "dailyStockRecords/{recordId}", database: DATABASE_ID },
  async (event) => {
    await handleDailyStockRecordWritten(
      notificationAdapter,
      event.params.recordId,
      event.data?.before.data(),
      event.data?.after.data(),
    );
  },
);

export const onAnnouncementCreated = onDocumentCreated(
  { document: "announcements/{announcementId}", database: DATABASE_ID },
  async (event) => {
    await handleAnnouncementCreated(
      notificationAdapter,
      event.params.announcementId,
      event.data?.data(),
    );
  },
);

/**
 * Daily Outstanding Payment Reminders (10:00 AM Asia/Karachi).
 * Notifies customers only when a monthly bill is due or overdue, with idempotent daily keys.
 */
export const sendOutstandingPaymentReminders = onSchedule(
  { schedule: "0 10 * * *", timeZone: "Asia/Karachi" },
  async () => {
    const dateKey = formatDateKarachi(new Date());
    await handleSendOutstandingPaymentReminders(notificationAdapter, dateKey);
  },
);
