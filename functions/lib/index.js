"use strict";
var __createBinding = (this && this.__createBinding) || (Object.create ? (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    var desc = Object.getOwnPropertyDescriptor(m, k);
    if (!desc || ("get" in desc ? !m.__esModule : desc.writable || desc.configurable)) {
      desc = { enumerable: true, get: function() { return m[k]; } };
    }
    Object.defineProperty(o, k2, desc);
}) : (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    o[k2] = m[k];
}));
var __setModuleDefault = (this && this.__setModuleDefault) || (Object.create ? (function(o, v) {
    Object.defineProperty(o, "default", { enumerable: true, value: v });
}) : function(o, v) {
    o["default"] = v;
});
var __importStar = (this && this.__importStar) || (function () {
    var ownKeys = function(o) {
        ownKeys = Object.getOwnPropertyNames || function (o) {
            var ar = [];
            for (var k in o) if (Object.prototype.hasOwnProperty.call(o, k)) ar[ar.length] = k;
            return ar;
        };
        return ownKeys(o);
    };
    return function (mod) {
        if (mod && mod.__esModule) return mod;
        var result = {};
        if (mod != null) for (var k = ownKeys(mod), i = 0; i < k.length; i++) if (k[i] !== "default") __createBinding(result, mod, k[i]);
        __setModuleDefault(result, mod);
        return result;
    };
})();
Object.defineProperty(exports, "__esModule", { value: true });
exports.sendOutstandingPaymentReminders = exports.onAnnouncementCreated = exports.onDailyStockRecordWritten = exports.onCashCollectionUpdated = exports.onCashCollectionCreated = exports.onRiderUpdated = exports.onRiderCashHandoverWritten = exports.onCustomerRiderAssignmentWritten = exports.onCustomerUpdated = exports.onCustomerCreated = exports.onMonthlyBillWritten = exports.onPaymentCreated = exports.onPaymentSubmissionUpdated = exports.onPaymentSubmissionCreated = exports.onDeliveryUpdated = exports.onDeliveryCreated = exports.onOrderUpdated = exports.onOrderCreated = exports.onUrgentRequestUpdated = exports.onUrgentRequestCreated = exports.onComplaintUpdated = exports.onComplaintCreated = exports.sendCustomCustomerNotification = exports.runMonthlyBillingNow = exports.generateMonthlyBills = exports.generateNextDayOrderSheets = exports.createRiderAccount = void 0;
const admin = __importStar(require("firebase-admin"));
const crypto_1 = require("crypto");
const firestore_1 = require("firebase-admin/firestore");
const https_1 = require("firebase-functions/v2/https");
const scheduler_1 = require("firebase-functions/v2/scheduler");
const firestore_2 = require("firebase-functions/v2/firestore");
const config_1 = require("./config");
const monthlyBilling_1 = require("./billing/monthlyBilling");
const service_1 = require("./notifications/service");
const handlers_1 = require("./notifications/handlers");
(0, config_1.ensureAdminInitialized)();
const db = (0, config_1.getPlantFirestore)();
const notificationAdapter = (0, service_1.createFirestoreNotificationAdapter)(db, (0, config_1.getPlantMessaging)());
const billingAdapter = (0, monthlyBilling_1.createFirestoreMonthlyBillingAdapter)(db);
async function requireActiveOwnerOrAdmin(auth) {
    if (!auth || !auth.uid) {
        throw new https_1.HttpsError("unauthenticated", "Authentication is required.");
    }
    const adminSnap = await db.collection("admins").doc(auth.uid).get();
    if (!adminSnap.exists || adminSnap.data()?.accountStatus !== "active") {
        throw new https_1.HttpsError("permission-denied", "Active owner or admin authorization required.");
    }
    return adminSnap.data();
}
function normalizePhoneForLookup(raw) {
    const trimmed = String(raw || "").trim();
    if (!trimmed || trimmed.includes("@"))
        return null;
    let digits = trimmed.replace(/\D/g, "");
    if (digits.startsWith("00")) {
        digits = digits.slice(2);
    }
    if (digits.startsWith("920") && digits.length === 13) {
        digits = "92" + digits.slice(3);
    }
    else if (digits.startsWith("92") && (digits.length === 11 || digits.length === 12)) {
        // already canonical
    }
    else if (digits.startsWith("03") && digits.length === 11) {
        digits = "92" + digits.slice(1);
    }
    else if (digits.startsWith("3") && digits.length === 10) {
        digits = "92" + digits;
    }
    else if (digits.startsWith("0") && (digits.length === 10 || digits.length === 11)) {
        digits = "92" + digits.slice(1);
    }
    return digits.length >= 7 && digits.length <= 15 ? digits : null;
}
/**
 * Trusted server-side Rider account provisioning without replacing the caller's Auth session.
 */
exports.createRiderAccount = (0, https_1.onCall)(async (request) => {
    const actor = await requireActiveOwnerOrAdmin(request.auth);
    const perms = actor.permissions || {};
    if (actor.role !== "owner" && perms.riders !== true) {
        throw new https_1.HttpsError("permission-denied", "Missing rider management permission.");
    }
    const data = (request.data || {});
    const cleanEmail = String(data.email || "").trim().toLowerCase();
    const cleanName = String(data.fullName || "").trim();
    const cleanPass = String(data.temporaryPassword || "");
    const cleanPhone = String(data.phone || "").trim();
    const phoneKey = normalizePhoneForLookup(cleanPhone);
    const assignedArea = String(data.assignedArea || "").trim();
    if (!cleanName || !cleanEmail.includes("@") || cleanPass.length < 6) {
        throw new https_1.HttpsError("invalid-argument", "Provide valid name, email, and password (min 6 chars).");
    }
    if (!phoneKey) {
        throw new https_1.HttpsError("invalid-argument", "Provide a valid phone number for rider sign-in.");
    }
    const lookupRef = db.collection("riderLoginLookup").doc(phoneKey);
    const existingLookup = await lookupRef.get();
    if (existingLookup.exists) {
        throw new https_1.HttpsError("already-exists", "A rider account with this phone number already exists.");
    }
    let userRecord;
    try {
        userRecord = await admin.auth().createUser({
            email: cleanEmail,
            password: cleanPass,
            displayName: cleanName,
            disabled: false,
        });
    }
    catch (err) {
        const code = err?.code;
        const msg = err?.message;
        if (code === "auth/email-already-exists") {
            throw new https_1.HttpsError("already-exists", "An account with this email already exists.");
        }
        throw new https_1.HttpsError("internal", msg || "Unable to create Auth user.");
    }
    const uid = userRecord.uid;
    const batch = db.batch();
    batch.set(db.collection("users").doc(uid), {
        uid,
        fullName: cleanName,
        email: cleanEmail,
        role: "rider",
        accountStatus: "active",
        createdAt: firestore_1.FieldValue.serverTimestamp(),
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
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
        createdAt: firestore_1.FieldValue.serverTimestamp(),
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    });
    batch.set(lookupRef, {
        email: cleanEmail,
        riderUid: uid,
        active: true,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    });
    batch.set(db.collection("auditLogs").doc(), {
        actorUid: request.auth?.uid || "",
        actorRole: String(actor.role || "owner"),
        action: "create_rider_server",
        targetCollection: "riders",
        targetId: uid,
        summary: `Server provisioned rider ${cleanEmail}`,
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    });
    await batch.commit();
    return { uid, email: cleanEmail, fullName: cleanName };
});
/**
 * Scheduled generator for next-day delivery order sheets (22:00 Asia/Karachi).
 */
exports.generateNextDayOrderSheets = (0, scheduler_1.onSchedule)({ schedule: "0 22 * * *", timeZone: "Asia/Karachi" }, async () => {
    const tomorrow = (0, monthlyBilling_1.formatDateKarachi)(new Date(Date.now() + 24 * 60 * 60 * 1000));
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
        if (c.recurringEnabled === false)
            continue;
        if (!c.dailyBottleQuantity || c.dailyBottleQuantity <= 0)
            continue;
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
                createdAt: firestore_1.FieldValue.serverTimestamp(),
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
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
                    createdAt: firestore_1.FieldValue.serverTimestamp(),
                    updatedAt: firestore_1.FieldValue.serverTimestamp(),
                });
                batchWrites += 1;
                await commitIfNeeded();
            }
        }
    }
    await commitIfNeeded(true);
});
/**
 * Automatic Monthly Bill Generation (1st of every month at 00:05 Asia/Karachi).
 * Calculates idempotent statements for the previous billing month on the named Firestore database.
 */
exports.generateMonthlyBills = (0, scheduler_1.onSchedule)({ schedule: "5 0 1 * *", timeZone: "Asia/Karachi" }, async () => {
    const billingMonth = (0, monthlyBilling_1.getPreviousBillingMonthKarachi)(new Date());
    await (0, monthlyBilling_1.runMonthlyBillingCycle)(billingAdapter, billingMonth, "scheduled", "system_scheduler");
});
/**
 * Secure manual generation / retry trigger restricted to active Owner/Admin accounts.
 */
exports.runMonthlyBillingNow = (0, https_1.onCall)(async (request) => {
    const actor = await requireActiveOwnerOrAdmin(request.auth);
    const data = (request.data || {});
    const rawMonth = typeof data.billingMonth === "string" ? data.billingMonth.trim() : "";
    const billingMonth = rawMonth || (0, monthlyBilling_1.getPreviousBillingMonthKarachi)(new Date());
    if (!(0, monthlyBilling_1.isValidBillingMonth)(billingMonth)) {
        throw new https_1.HttpsError("invalid-argument", "Provide billingMonth in YYYY-MM format.");
    }
    const summary = await (0, monthlyBilling_1.runMonthlyBillingCycle)(billingAdapter, billingMonth, "manual_retry", request.auth?.uid || "owner");
    await db.collection("auditLogs").add({
        actorUid: request.auth?.uid || "",
        actorRole: String(actor.role || "owner"),
        action: "run_monthly_billing",
        targetCollection: "billingRuns",
        targetId: billingMonth,
        summary: `Monthly billing ${billingMonth}: generated=${summary.generatedCount}, duplicates=${summary.skippedDuplicateCount}, failed=${summary.failedCount}`,
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    });
    return summary;
});
/**
 * Owner/Admin initiated custom push notification for explicitly selected customers.
 * All recipient validation and FCM dispatch happens server-side.
 */
exports.sendCustomCustomerNotification = (0, https_1.onCall)({ region: "us-central1", timeoutSeconds: 540, memory: "512MiB" }, async (request) => {
    const actor = await requireActiveOwnerOrAdmin(request.auth);
    const permissions = actor.permissions || {};
    if (actor.role !== "owner" &&
        permissions.customers !== true &&
        permissions.dashboard !== true &&
        permissions.notifications !== true) {
        throw new https_1.HttpsError("permission-denied", "Customer management or notification permission is required.");
    }
    const data = (request.data || {});
    const title = typeof data.title === "string" ? data.title.trim() : "";
    const body = typeof data.body === "string" ? data.body.trim() : "";
    const rawUids = Array.isArray(data.customerUids) ? data.customerUids : [];
    const customerUids = Array.from(new Set(rawUids
        .filter((value) => typeof value === "string")
        .map((value) => value.trim())
        .filter(Boolean)));
    if (!title || title.length > 120) {
        throw new https_1.HttpsError("invalid-argument", "Notification title is required (maximum 120 characters).");
    }
    if (!body || body.length > 500) {
        throw new https_1.HttpsError("invalid-argument", "Notification message is required (maximum 500 characters).");
    }
    if (customerUids.length === 0 || customerUids.length > 500) {
        throw new https_1.HttpsError("invalid-argument", "Select between 1 and 500 customers.");
    }
    const customerRefs = customerUids.map((uid) => db.collection("customers").doc(uid));
    const customerDocs = await db.getAll(...customerRefs);
    const eligibleUids = [];
    for (let i = 0; i < customerDocs.length; i += 1) {
        const snap = customerDocs[i];
        if (!snap.exists)
            continue;
        const customer = snap.data() || {};
        const status = String(customer.accountStatus || customer.status || "").trim().toLowerCase();
        if (customer.isActive === false ||
            customer.deleted === true ||
            customer.isDeleted === true ||
            status === "inactive" ||
            status === "disabled" ||
            status === "deactivated" ||
            status === "suspended" ||
            status === "deleted") {
            continue;
        }
        eligibleUids.push(snap.id);
    }
    if (eligibleUids.length === 0) {
        throw new https_1.HttpsError("failed-precondition", "None of the selected customers are active and eligible.");
    }
    const eventKey = `custom_customer_announcement_${(0, crypto_1.randomUUID)()}`;
    const result = await (0, service_1.dispatchNotifications)(notificationAdapter, {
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
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    });
    return result;
});
// ---------------------------------------------------------------------------
// REAL-TIME NOTIFICATION FIRESTORE TRIGGERS (NAMED DATABASE ONLY)
// ---------------------------------------------------------------------------
exports.onComplaintCreated = (0, firestore_2.onDocumentCreated)({ document: "complaints/{complaintId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleComplaintCreated)(notificationAdapter, event.params.complaintId, event.data?.data());
});
exports.onComplaintUpdated = (0, firestore_2.onDocumentUpdated)({ document: "complaints/{complaintId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleComplaintUpdated)(notificationAdapter, event.params.complaintId, event.data?.before.data(), event.data?.after.data());
});
exports.onUrgentRequestCreated = (0, firestore_2.onDocumentCreated)({ document: "urgentRequests/{requestId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleUrgentRequestCreated)(notificationAdapter, event.params.requestId, event.data?.data());
});
exports.onUrgentRequestUpdated = (0, firestore_2.onDocumentUpdated)({ document: "urgentRequests/{requestId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleUrgentRequestUpdated)(notificationAdapter, event.params.requestId, event.data?.before.data(), event.data?.after.data());
});
exports.onOrderCreated = (0, firestore_2.onDocumentCreated)({ document: "orders/{orderId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleOrderCreated)(notificationAdapter, event.params.orderId, event.data?.data());
});
exports.onOrderUpdated = (0, firestore_2.onDocumentUpdated)({ document: "orders/{orderId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleOrderUpdated)(notificationAdapter, event.params.orderId, event.data?.before.data(), event.data?.after.data());
});
exports.onDeliveryCreated = (0, firestore_2.onDocumentCreated)({ document: "deliveries/{deliveryId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleDeliveryCreated)(notificationAdapter, event.params.deliveryId, event.data?.data());
});
exports.onDeliveryUpdated = (0, firestore_2.onDocumentUpdated)({ document: "deliveries/{deliveryId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleDeliveryUpdated)(notificationAdapter, event.params.deliveryId, event.data?.before.data(), event.data?.after.data());
});
exports.onPaymentSubmissionCreated = (0, firestore_2.onDocumentCreated)({ document: "paymentSubmissions/{subId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handlePaymentSubmissionCreated)(notificationAdapter, event.params.subId, event.data?.data());
});
exports.onPaymentSubmissionUpdated = (0, firestore_2.onDocumentUpdated)({ document: "paymentSubmissions/{subId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handlePaymentSubmissionUpdated)(notificationAdapter, event.params.subId, event.data?.before.data(), event.data?.after.data());
});
exports.onPaymentCreated = (0, firestore_2.onDocumentCreated)({ document: "payments/{paymentId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handlePaymentCreated)(notificationAdapter, event.params.paymentId, event.data?.data());
});
exports.onMonthlyBillWritten = (0, firestore_2.onDocumentWritten)({ document: "monthlyBills/{billId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleMonthlyBillChanged)(notificationAdapter, event.params.billId, event.data?.before.data(), event.data?.after.data());
});
exports.onCustomerCreated = (0, firestore_2.onDocumentCreated)({ document: "customers/{uid}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleCustomerCreated)(notificationAdapter, event.params.uid, event.data?.data());
});
exports.onCustomerUpdated = (0, firestore_2.onDocumentUpdated)({ document: "customers/{uid}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleCustomerUpdated)(notificationAdapter, event.params.uid, event.data?.before.data(), event.data?.after.data());
});
exports.onCustomerRiderAssignmentWritten = (0, firestore_2.onDocumentWritten)({ document: "customerRiderAssignments/{assignmentId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleRiderAssignmentChanged)(notificationAdapter, event.params.assignmentId, event.data?.before.data(), event.data?.after.data());
});
exports.onRiderCashHandoverWritten = (0, firestore_2.onDocumentWritten)({ document: "riderCashHandovers/{handoverId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleCashHandoverChanged)(notificationAdapter, event.params.handoverId, event.data?.before.data(), event.data?.after.data());
});
exports.onRiderUpdated = (0, firestore_2.onDocumentUpdated)({ document: "riders/{uid}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleRiderUpdated)(notificationAdapter, event.params.uid, event.data?.before.data(), event.data?.after.data());
});
exports.onCashCollectionCreated = (0, firestore_2.onDocumentCreated)({ document: "cashCollections/{colId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleCashCollectionCreated)(notificationAdapter, event.params.colId, event.data?.data());
});
exports.onCashCollectionUpdated = (0, firestore_2.onDocumentUpdated)({ document: "cashCollections/{colId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleCashCollectionUpdated)(notificationAdapter, event.params.colId, event.data?.before.data(), event.data?.after.data());
});
exports.onDailyStockRecordWritten = (0, firestore_2.onDocumentWritten)({ document: "dailyStockRecords/{recordId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleDailyStockRecordWritten)(notificationAdapter, event.params.recordId, event.data?.before.data(), event.data?.after.data());
});
exports.onAnnouncementCreated = (0, firestore_2.onDocumentCreated)({ document: "announcements/{announcementId}", database: config_1.DATABASE_ID }, async (event) => {
    await (0, handlers_1.handleAnnouncementCreated)(notificationAdapter, event.params.announcementId, event.data?.data());
});
/**
 * Daily Outstanding Payment Reminders (10:00 AM Asia/Karachi).
 * Notifies customers only when a monthly bill is due or overdue, with idempotent daily keys.
 */
exports.sendOutstandingPaymentReminders = (0, scheduler_1.onSchedule)({ schedule: "0 10 * * *", timeZone: "Asia/Karachi" }, async () => {
    const dateKey = (0, monthlyBilling_1.formatDateKarachi)(new Date());
    await (0, handlers_1.handleSendOutstandingPaymentReminders)(notificationAdapter, dateKey);
});
//# sourceMappingURL=index.js.map