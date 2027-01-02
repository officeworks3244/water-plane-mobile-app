const { test } = require("node:test");
const assert = require("node:assert/strict");
const { DATABASE_ID } = require("../lib/config");
const { dispatchNotifications } = require("../lib/notifications/service");
const handlers = require("../lib/notifications/handlers");

function createFakeAdapter(seed = {}) {
  const claimedKeys = new Set();
  const createdNotifications = [];
  const sentPushes = [];
  const deletedTokens = [];

  const docs = {
    customers: {
      cust_1: { fullName: "Ayesha Khan", area: "Model Town", address: "House 14, St 5" },
      ...(seed.customers || {}),
    },
  };
  const ownerUids = seed.ownerUids || ["owner_1", "admin_2"];
  const tokensByUid = new Map(Object.entries(seed.tokensByUid || {}));

  return {
    claimedKeys,
    createdNotifications,
    sentPushes,
    deletedTokens,
    adapter: {
      async claimIdempotency(eventKey) {
        if (claimedKeys.has(eventKey)) return false;
        claimedKeys.add(eventKey);
        return true;
      },
      async createNotificationDoc(docId, payload) {
        createdNotifications.push({ docId, payload });
      },
      async getActiveTokens(uid) {
        return tokensByUid.get(uid) || [];
      },
      async deactivateOrDeleteToken(uid, deviceId) {
        deletedTokens.push({ uid, deviceId });
      },
      async getActiveOwnerAdminUids() {
        return ownerUids;
      },
      async getDocument(collection, id) {
        return (docs[collection] && docs[collection][id]) || null;
      },
      async sendMulticast(tokens, notification, data, channelId, highPriority) {
        sentPushes.push({ tokens, notification, data, channelId, highPriority });
        return tokens.map((token) =>
          token === "dead_token"
            ? { token, success: false, errorCode: "messaging/registration-token-not-registered" }
            : { token, success: true },
        );
      },
    },
  };
}

test("Named Firestore database constant matches project configuration", () => {
  assert.equal(
    DATABASE_ID,
    "ai-studio-android-aquaflow-db47f8aa-575d-4f71-8f36-c785730d80d7",
  );
});

test("Customer complaint creation notifies active owners with water quality highlight and cleans dead FCM tokens", async () => {
  const ctx = createFakeAdapter({
    tokensByUid: {
      owner_1: [
        { deviceId: "dev_ok", token: "valid_fcm_owner_token", active: true },
        { deviceId: "dev_dead", token: "dead_token", active: true },
      ],
    },
  });

  const res = await handlers.handleComplaintCreated(ctx.adapter, "comp_99", {
    customerId: "cust_1",
    category: "Water Quality",
    message: "Seal looked loose on bottle.",
    status: "open",
  });

  assert.equal(res.createdNotifications, 2);
  assert.equal(res.sentPushCount, 1);
  assert.equal(res.cleanedTokenCount, 1);
  assert.deepEqual(ctx.deletedTokens, [{ uid: "owner_1", deviceId: "dev_dead" }]);
  assert.equal(ctx.createdNotifications[0].payload.targetRole, "owner");
  assert.equal(ctx.createdNotifications[0].payload.targetTab, "complaints");
  assert.equal(ctx.createdNotifications[0].payload.relatedId, "comp_99");
  assert.match(ctx.createdNotifications[0].payload.title, /Quality\/Bottle Alert/);
});

test("Complaint update skips no-op updates and includes resolutionNote on status change", async () => {
  const ctx = createFakeAdapter();

  const noop = await handlers.handleComplaintUpdated(
    ctx.adapter,
    "comp_99",
    { customerId: "cust_1", status: "in_review", resolutionNote: "Checking batch" },
    { customerId: "cust_1", status: "in_review", resolutionNote: "Checking batch" },
  );
  assert.equal(noop, null);
  assert.equal(ctx.createdNotifications.length, 0);

  await handlers.handleComplaintUpdated(
    ctx.adapter,
    "comp_99",
    { customerId: "cust_1", category: "Water Quality", status: "in_review", resolutionNote: "" },
    {
      customerId: "cust_1",
      category: "Water Quality",
      status: "resolved",
      resolutionNote: "Replacement bottle dispatched.",
      updatedAt: { seconds: 1700001000 },
    },
  );
  assert.equal(ctx.createdNotifications.length, 1);
  assert.equal(ctx.createdNotifications[0].payload.userId, "cust_1");
  assert.equal(ctx.createdNotifications[0].payload.targetTab, "history");
  assert.match(ctx.createdNotifications[0].payload.body, /Replacement bottle dispatched/);
});

test("Urgent water request creation notifies owners; rider assignment notifies BOTH rider and customer", async () => {
  const ctx = createFakeAdapter();

  await handlers.handleUrgentRequestCreated(ctx.adapter, "urg_42", {
    customerId: "cust_1",
    bottleQuantity: 4,
    reason: "Afternoon (2:00 PM) | Guests arriving",
    status: "pending",
  });
  assert.equal(ctx.createdNotifications.length, 2);
  assert.equal(ctx.createdNotifications[0].payload.targetTab, "complaints");
  assert.match(ctx.createdNotifications[0].payload.body, /Ayesha Khan/);
  assert.match(ctx.createdNotifications[0].payload.body, /Model Town/);

  ctx.createdNotifications.length = 0;
  await handlers.handleUrgentRequestUpdated(
    ctx.adapter,
    "urg_42",
    { customerId: "cust_1", bottleQuantity: 4, status: "pending", riderId: null },
    {
      customerId: "cust_1",
      bottleQuantity: 4,
      status: "accepted",
      riderId: "rider_7",
      updatedAt: { seconds: 1700002000 },
    },
  );

  assert.equal(ctx.createdNotifications.length, 2);
  const riderDoc = ctx.createdNotifications.find((n) => n.payload.userId === "rider_7");
  const custDoc = ctx.createdNotifications.find((n) => n.payload.userId === "cust_1");
  assert.ok(riderDoc);
  assert.ok(custDoc);
  assert.equal(riderDoc.payload.targetRole, "rider");
  assert.equal(riderDoc.payload.targetTab, "deliveries");
  assert.equal(custDoc.payload.targetRole, "customer");
  assert.equal(custDoc.payload.targetTab, "urgent");
});

test("Payment submission verification notifies customer without duplicate payment receipt", async () => {
  const ctx = createFakeAdapter();

  await handlers.handlePaymentSubmissionUpdated(
    ctx.adapter,
    "easypaisa_cust1_1",
    { customerId: "cust_1", status: "pending_verification", method: "easypaisa", amount: 1500 },
    { customerId: "cust_1", status: "verified", method: "easypaisa", amount: 1500, updatedAt: { seconds: 50 } },
  );
  assert.equal(ctx.createdNotifications.length, 1);
  assert.match(ctx.createdNotifications[0].payload.title, /Payment Verified/);

  // Paired pay_* payment doc must not double-notify
  const dup = await handlers.handlePaymentCreated(ctx.adapter, "pay_easypaisa_cust1_1", {
    customerId: "cust_1",
    method: "easypaisa",
    status: "verified",
    amount: 1500,
  });
  assert.equal(dup, null);
});

test("Delivery missed notifies customer and alerts owner", async () => {
  const ctx = createFakeAdapter();
  await handlers.handleDeliveryUpdated(
    ctx.adapter,
    "del_10",
    { customerId: "cust_1", riderId: "rider_7", status: "out_for_delivery" },
    {
      customerId: "cust_1",
      riderId: "rider_7",
      customerDisplayName: "Ayesha Khan",
      status: "missed",
      failedReason: "Gate locked",
      updatedAt: { seconds: 77 },
    },
  );
  const custNotif = ctx.createdNotifications.find((n) => n.payload.userId === "cust_1");
  const ownerNotif = ctx.createdNotifications.find((n) => n.payload.userId === "owner_1");
  assert.ok(custNotif);
  assert.ok(ownerNotif);
  assert.match(custNotif.payload.body, /Gate locked/);
  assert.equal(ownerNotif.payload.targetTab, "deliveries");
});

test("Transactional idempotency blocks duplicate event dispatch", async () => {
  const ctx = createFakeAdapter();
  const payload = {
    eventKey: "same_event_key",
    recipientUids: ["cust_1"],
    title: "Hello",
    body: "World",
    category: "orders",
    eventType: "test",
    relatedId: "ord_1",
    relatedCollection: "orders",
    targetRole: "customer",
    targetTab: "orders",
    androidChannelId: "aquaflow_orders",
  };
  const first = await dispatchNotifications(ctx.adapter, payload);
  const second = await dispatchNotifications(ctx.adapter, payload);
  assert.equal(first.skippedDuplicate, false);
  assert.equal(second.skippedDuplicate, true);
  assert.equal(ctx.createdNotifications.length, 1);
  assert.equal(ctx.createdNotifications[0].payload.userId, "cust_1");
  assert.equal(ctx.createdNotifications[0].payload.recipientUid, "cust_1");
  assert.equal(ctx.createdNotifications[0].payload.data.recipientUid, "cust_1");
});

test("Rider account status change notifies rider and duty status change notifies active owners", async () => {
  const ctx = createFakeAdapter();

  await handlers.handleRiderUpdated(
    ctx.adapter,
    "rider_7",
    { fullName: "Bilal Rider", assignedArea: "F-10", accountStatus: "active", dutyStatus: "off_duty" },
    { fullName: "Bilal Rider", assignedArea: "F-10", accountStatus: "suspended", dutyStatus: "on_duty", updatedAt: { seconds: 500 } },
  );

  const riderNotif = ctx.createdNotifications.find((n) => n.payload.userId === "rider_7");
  const ownerNotifs = ctx.createdNotifications.filter((n) => n.payload.targetRole === "owner");
  assert.ok(riderNotif);
  assert.match(riderNotif.payload.title, /Rider Account Updated/);
  assert.equal(ownerNotifs.length, 2);
  assert.match(ownerNotifs[0].payload.title, /Rider Started Duty: Bilal Rider/);
});

test("Monthly bill notifications cover generated bill with previous balance, partial payment received, and paid status", async () => {
  const ctx = createFakeAdapter();

  // Newly generated bill including previous balance
  await handlers.handleMonthlyBillChanged(
    ctx.adapter,
    "cust_1_2026-11",
    undefined,
    {
      customerId: "cust_1",
      billingMonth: "2026-11",
      totalAmount: 1000,
      previousOutstandingBalance: 400,
      finalPayableAmount: 1400,
      paidAmount: 0,
      remainingAmount: 1400,
      status: "issued",
      updatedAt: { seconds: 100 },
    },
  );
  assert.equal(ctx.createdNotifications.length, 1);
  assert.match(ctx.createdNotifications[0].payload.title, /Monthly Bill Generated/);
  assert.match(ctx.createdNotifications[0].payload.body, /1400/);
  assert.match(ctx.createdNotifications[0].payload.body, /400/);

  // Partial payment received while staying issued
  await handlers.handleMonthlyBillChanged(
    ctx.adapter,
    "cust_1_2026-11",
    {
      customerId: "cust_1",
      billingMonth: "2026-11",
      finalPayableAmount: 1400,
      paidAmount: 0,
      remainingAmount: 1400,
      status: "issued",
    },
    {
      customerId: "cust_1",
      billingMonth: "2026-11",
      finalPayableAmount: 1400,
      paidAmount: 600,
      remainingAmount: 800,
      status: "issued",
      updatedAt: { seconds: 200 },
    },
  );
  assert.equal(ctx.createdNotifications.length, 2);
  assert.match(ctx.createdNotifications[1].payload.title, /Bill Payment Received/);
  assert.match(ctx.createdNotifications[1].payload.body, /600/);
  assert.match(ctx.createdNotifications[1].payload.body, /800/);

  // Full settlement
  await handlers.handleMonthlyBillChanged(
    ctx.adapter,
    "cust_1_2026-11",
    {
      customerId: "cust_1",
      billingMonth: "2026-11",
      finalPayableAmount: 1400,
      paidAmount: 600,
      remainingAmount: 800,
      status: "issued",
    },
    {
      customerId: "cust_1",
      billingMonth: "2026-11",
      finalPayableAmount: 1400,
      paidAmount: 1400,
      remainingAmount: 0,
      status: "paid",
      updatedAt: { seconds: 300 },
    },
  );
  assert.equal(ctx.createdNotifications.length, 3);
  assert.match(ctx.createdNotifications[2].payload.title, /Monthly Bill Paid/);
});

