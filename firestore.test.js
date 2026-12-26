const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CUSTOMER_UID = "customer_101";
const OTHER_CUSTOMER_UID = "customer_202";
const RIDER_UID = "rider_303";
const OWNER_UID = "owner_999";
const OWNER_EMAIL = "officeworks3244@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedUsers() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastDate(20000);
    await db.collection("users").doc(CUSTOMER_UID).set({
      uid: CUSTOMER_UID,
      fullName: "Alice Customer",
      email: "alice@example.com",
      role: "customer",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(RIDER_UID).set({
      uid: RIDER_UID,
      fullName: "Bob Rider",
      email: "bob@example.com",
      role: "rider",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      uid: OWNER_UID,
      fullName: "Plant Owner",
      email: OWNER_EMAIL,
      role: "owner",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users are denied across all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(CUSTOMER_UID).get());
  await assertFails(db.collection("customers").doc(CUSTOMER_UID).get());
  await assertFails(db.collection("payments").get());
  await assertFails(db.collection("dailyStockRecords").get());
});

test("Public registration allows customer role only and blocks rider/owner self-assignment", async () => {
  const db = testEnv.authenticatedContext(CUSTOMER_UID, { email: "new@example.com", email_verified: true }).firestore();
  const ts = pastDate();

  await assertSucceeds(
    db.collection("users").doc(CUSTOMER_UID).set({
      uid: CUSTOMER_UID,
      fullName: "New Customer",
      email: "new@example.com",
      role: "customer",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot escalate to owner or rider
  await assertFails(
    db.collection("users").doc(OTHER_CUSTOMER_UID).set({
      uid: OTHER_CUSTOMER_UID,
      fullName: "Spoofed Owner",
      email: "evil@example.com",
      role: "owner",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore().collection("users").doc(OTHER_CUSTOMER_UID).set({
      uid: OTHER_CUSTOMER_UID,
      fullName: "Spoofed Rider",
      email: "evil@example.com",
      role: "rider",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Verified bootstrap owner email can initialize owner role; unverified spoof fails", async () => {
  const ts = pastDate();
  const unverifiedOwnerDb = testEnv.authenticatedContext("spoof_owner", {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    unverifiedOwnerDb.collection("users").doc("spoof_owner").set({
      uid: "spoof_owner",
      fullName: "Spoof",
      email: OWNER_EMAIL,
      role: "owner",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const realOwnerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    realOwnerDb.collection("users").doc(OWNER_UID).set({
      uid: OWNER_UID,
      fullName: "Verified Owner",
      email: OWNER_EMAIL,
      role: "owner",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Customer profile isolates owner-controlled bottleRate and prevents cross-user reads", async () => {
  await seedUsers();
  const ts = pastDate(15000);
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(
    customerDb.collection("customers").doc(CUSTOMER_UID).set({
      uid: CUSTOMER_UID,
      fullName: "Alice Customer",
      email: "alice@example.com",
      address: "Apt 4B",
      area: "North",
      dailyBottleQuantity: 2,
      preferredTimeSlot: "09:00 AM - 11:00 AM",
      paymentPlan: "monthly",
      bottleRate: 0,
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Customer updates allowed fields
  await assertSucceeds(
    customerDb.collection("customers").doc(CUSTOMER_UID).update({
      address: "Apt 9C",
      dailyBottleQuantity: 3,
      updatedAt: pastDate(1000),
    })
  );

  // Customer cannot change owner-controlled bottleRate
  await assertFails(
    customerDb.collection("customers").doc(CUSTOMER_UID).update({
      bottleRate: 1,
      updatedAt: pastDate(500),
    })
  );

  // Other customer cannot read Alice's profile
  await assertFails(otherDb.collection("customers").doc(CUSTOMER_UID).get());

  // Owner can set bottleRate
  await assertSucceeds(
    ownerDb.collection("customers").doc(CUSTOMER_UID).update({
      bottleRate: 2.5,
      updatedAt: pastDate(500),
    })
  );
});

test("Financial collections are read-only for owning customer and writable only by owner", async () => {
  await seedUsers();
  const ts = pastDate(10000);
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(
    ownerDb.collection("payments").doc("pay_1").set({
      customerId: CUSTOMER_UID,
      amount: 25,
      method: "cash",
      status: "verified",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Customer can read own payment with matching filter
  await assertSucceeds(
    customerDb.collection("payments").where("customerId", "==", CUSTOMER_UID).get()
  );

  // Customer cannot create or modify payments
  await assertFails(
    customerDb.collection("payments").doc("pay_2").set({
      customerId: CUSTOMER_UID,
      amount: 100,
      method: "online",
      status: "verified",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unfiltered query & other customer read fail
  await assertFails(customerDb.collection("payments").get());
  await assertFails(otherDb.collection("payments").doc("pay_1").get());

  // Ledger entries are immutable even after creation
  await assertSucceeds(
    ownerDb.collection("ledgerEntries").doc("led_1").set({
      customerId: CUSTOMER_UID,
      entryType: "payment",
      amount: 25,
      description: "Cash received",
      createdAt: ts,
    })
  );
  await assertFails(
    ownerDb.collection("ledgerEntries").doc("led_1").update({ amount: 99 })
  );
});

test("Rider accesses only assigned deliveries and cannot modify admin stock records", async () => {
  await seedUsers();
  const ts = pastDate(10000);
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(
    ownerDb.collection("deliveries").doc("del_1").set({
      customerId: CUSTOMER_UID,
      riderId: RIDER_UID,
      bottlesDelivered: 0,
      emptiesCollected: 0,
      status: "scheduled",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    riderDb.collection("deliveries").where("riderId", "==", RIDER_UID).get()
  );

  await assertSucceeds(
    riderDb.collection("deliveries").doc("del_1").update({
      bottlesDelivered: 2,
      emptiesCollected: 2,
      status: "delivered",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(riderDb.collection("dailyStockRecords").get());
  await assertFails(
    riderDb.collection("customers").doc(CUSTOMER_UID).update({ bottleRate: 0.5, updatedAt: pastDate(500) })
  );
});

test("Phase 08: Rider duty timestamps and loaded stock update allowed only for self; cross-rider blocked", async () => {
  await seedUsers();
  const ts = pastDate(15000);
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const otherRiderUid = "rider_404";
  const otherRiderDb = testEnv.authenticatedContext(otherRiderUid).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(otherRiderUid).set({
      uid: otherRiderUid,
      fullName: "Second Rider",
      email: "rider2@example.com",
      role: "rider",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  await assertSucceeds(
    ownerDb.collection("riders").doc(RIDER_UID).set({
      uid: RIDER_UID,
      fullName: "Bob Rider",
      email: "bob@example.com",
      assignedArea: "North Zone",
      accountStatus: "active",
      dutyStatus: "off_duty",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Self update with dutyStartTime & loadedFullBottles succeeds
  await assertSucceeds(
    riderDb.collection("riders").doc(RIDER_UID).update({
      dutyStatus: "on_duty",
      dutyStartTime: pastDate(2000),
      loadedFullBottles: 25,
      updatedAt: pastDate(1000),
    })
  );

  // Rider cannot modify another rider's record
  await assertFails(
    otherRiderDb.collection("riders").doc(RIDER_UID).update({
      dutyStatus: "off_duty",
      updatedAt: pastDate(500),
    })
  );

  // Rider cannot read customers PII, payments, or daily stock records
  await assertFails(riderDb.collection("customers").doc(CUSTOMER_UID).get());
  await assertFails(riderDb.collection("payments").get());
  await assertFails(riderDb.collection("dailyStockRecords").get());
});

test("Phase 08: Extended delivery execution fields and partially_delivered status enforced", async () => {
  await seedUsers();
  const ts = pastDate(15000);
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(
    ownerDb.collection("deliveries").doc("del_p8").set({
      customerId: CUSTOMER_UID,
      riderId: RIDER_UID,
      requestedQuantity: 4,
      bottlesDelivered: 0,
      emptiesCollected: 0,
      customerDisplayName: "Alice",
      deliveryAddress: "Street 12, North Zone",
      deliveryArea: "North Zone",
      deliveryLandmark: "Near Park",
      deliveryDate: "2026-12-21",
      previousDeliveryNote: "1 empty pending",
      status: "scheduled",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Rider can mark partially_delivered with actual counts & note
  await assertSucceeds(
    riderDb.collection("deliveries").doc("del_p8").update({
      requestedQuantity: 4,
      bottlesDelivered: 2,
      emptiesCollected: 1,
      extraFullBottles: 1,
      deliveryNote: "Delivered 2, remaining 2 tomorrow",
      deliveredAt: pastDate(1000),
      status: "partially_delivered",
      updatedAt: pastDate(500),
    })
  );

  // Rider cannot reassign customerId or riderId
  await assertFails(
    riderDb.collection("deliveries").doc("del_p8").update({
      customerId: OTHER_CUSTOMER_UID,
      updatedAt: pastDate(200),
    })
  );
});

test("Phase 08: bottleExchangeTransactions are append-only, idempotent by referenceId, and isolated", async () => {
  await seedUsers();
  const ts = pastDate(5000);
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherCustomerDb = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const refId = "ret_cust101_delp8_12345";

  // Rider creates own transaction with matching referenceId == docId
  await assertSucceeds(
    riderDb.collection("bottleExchangeTransactions").doc(refId).set({
      referenceId: refId,
      customerId: CUSTOMER_UID,
      riderId: RIDER_UID,
      deliveryId: "del_p8",
      txType: "empty_return",
      fullDelivered: 0,
      emptiesReturned: 2,
      extraFullIssued: 0,
      note: "Returned later in evening",
      createdAt: ts,
    })
  );

  // Duplicate write / update to same referenceId is rejected (immutable)
  await assertFails(
    riderDb.collection("bottleExchangeTransactions").doc(refId).set({
      referenceId: refId,
      customerId: CUSTOMER_UID,
      riderId: RIDER_UID,
      txType: "empty_return",
      fullDelivered: 0,
      emptiesReturned: 2,
      extraFullIssued: 0,
      createdAt: ts,
    })
  );
  await assertFails(riderDb.collection("bottleExchangeTransactions").doc(refId).delete());

  // Mismatched referenceId or spoofed riderId fails
  await assertFails(
    riderDb.collection("bottleExchangeTransactions").doc("wrong_doc_id").set({
      referenceId: "other_ref_id",
      customerId: CUSTOMER_UID,
      riderId: RIDER_UID,
      txType: "extra_full_issued",
      fullDelivered: 1,
      emptiesReturned: 0,
      extraFullIssued: 1,
      createdAt: ts,
    })
  );

  // Owning customer can read own tx; other customer cannot
  await assertSucceeds(
    customerDb.collection("bottleExchangeTransactions").where("customerId", "==", CUSTOMER_UID).get()
  );
  await assertFails(
    otherCustomerDb.collection("bottleExchangeTransactions").doc(refId).get()
  );
});

test("Digital payment submissions start pending, prevent self-verification, and isolate riders", async () => {
  await seedUsers();
  const ts = pastDate(5000);
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherCustomerDb = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const subId = "easypaisa_cust101_1001";

  // Customer cannot self-verify on create
  await assertFails(
    customerDb.collection("paymentSubmissions").doc("bad_sub").set({
      referenceId: "bad_sub",
      customerId: CUSTOMER_UID,
      method: "easypaisa",
      transactionRef: "EP-FAKE-999",
      amount: 1200,
      paymentDate: "2026-12-21",
      status: "verified",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid pending submission succeeds
  await assertSucceeds(
    customerDb.collection("paymentSubmissions").doc(subId).set({
      referenceId: subId,
      customerId: CUSTOMER_UID,
      method: "easypaisa",
      transactionRef: "EP-12345678",
      amount: 1200,
      paymentDate: "2026-12-21",
      status: "pending_verification",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Customer cannot self-approve, delete, or read others
  await assertFails(
    customerDb.collection("paymentSubmissions").doc(subId).update({ status: "verified", updatedAt: pastDate(1000) })
  );
  await assertFails(customerDb.collection("paymentSubmissions").doc(subId).delete());
  await assertFails(otherCustomerDb.collection("paymentSubmissions").doc(subId).get());

  // Rider is strictly denied access to paymentSubmissions, payments, monthlyBills, and ledgerEntries
  await assertFails(riderDb.collection("paymentSubmissions").doc(subId).get());
  await assertFails(riderDb.collection("payments").get());
  await assertFails(riderDb.collection("monthlyBills").get());
  await assertFails(riderDb.collection("ledgerEntries").get());

  // Owner can verify pending submission
  await assertSucceeds(
    ownerDb.collection("paymentSubmissions").doc(subId).update({
      status: "verified",
      reviewedBy: OWNER_UID,
      reviewedAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("Rider cash collections exclude rate/balance fields and owner handovers lock when verified", async () => {
  await seedUsers();
  const ts = pastDate(5000);
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const colId = "cash_del1_1001";

  // Rider can submit cash collection without rate/balance fields
  await assertSucceeds(
    riderDb.collection("cashCollections").doc(colId).set({
      referenceId: colId,
      riderId: RIDER_UID,
      customerId: CUSTOMER_UID,
      customerDisplayName: "Alice",
      deliveryId: "del_1",
      collectionType: "daily_sale",
      cashReceivedFlag: true,
      amountReceived: 600,
      paymentDate: "2026-12-21",
      status: "submitted",
      createdAt: ts,
    })
  );

  // Rider cannot attach bottleRate or self-verify
  await assertFails(
    riderDb.collection("cashCollections").doc("cash_bad_rate").set({
      referenceId: "cash_bad_rate",
      riderId: RIDER_UID,
      customerId: CUSTOMER_UID,
      customerDisplayName: "Alice",
      collectionType: "daily_sale",
      cashReceivedFlag: true,
      amountReceived: 600,
      bottleRate: 150,
      paymentDate: "2026-12-21",
      status: "submitted",
      createdAt: ts,
    })
  );
  await assertFails(
    riderDb.collection("cashCollections").doc(colId).update({ status: "verified" })
  );

  // Owner creates verified handover; rider cannot edit or delete; owner cannot overwrite verified handover
  const hoId = "ho_rider303_20261221";
  await assertSucceeds(
    ownerDb.collection("riderCashHandovers").doc(hoId).set({
      referenceId: hoId,
      riderId: RIDER_UID,
      handoverDate: "2026-12-21",
      dailySaleCashExpected: 600,
      monthlyBillCashExpected: 1500,
      totalExpected: 2100,
      actualCashHandedOver: 2100,
      differenceAmount: 0,
      status: "verified",
      verifiedBy: OWNER_UID,
      verifiedAt: pastDate(500),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    riderDb.collection("riderCashHandovers").doc(hoId).update({ actualCashHandedOver: 1000, updatedAt: pastDate(100) })
  );
  await assertFails(
    ownerDb.collection("riderCashHandovers").doc(hoId).update({ actualCashHandedOver: 1800, updatedAt: pastDate(100) })
  );
  await assertFails(ownerDb.collection("riderCashHandovers").doc(hoId).delete());
});

test("Admin accounts: Primary owner can create and manage, customer and rider cannot, active admin has owner privileges", async () => {
  await seedUsers();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const riderDb = testEnv.authenticatedContext(RIDER_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const ts = pastDate(10000);
  const adminUid = "admin_subordinate_505";

  // Customer cannot read or write to admins collection
  await assertFails(customerDb.collection("admins").get());
  await assertFails(customerDb.collection("admins").doc(adminUid).set({
    uid: adminUid,
    fullName: "Rogue Admin",
    email: "rogue@example.com",
    role: "admin",
    accountStatus: "active",
    permissions: {},
    createdAt: ts,
  }));

  // Rider cannot read or write to admins collection
  await assertFails(riderDb.collection("admins").get());
  await assertFails(riderDb.collection("admins").doc(adminUid).set({
    uid: adminUid,
    fullName: "Rogue Admin",
    email: "rogue@example.com",
    role: "admin",
    accountStatus: "active",
    permissions: {},
    createdAt: ts,
  }));

  // Primary owner can create admin account
  await assertSucceeds(
    ownerDb.collection("admins").doc(adminUid).set({
      uid: adminUid,
      fullName: "Subordinate Admin",
      email: "subadmin@example.com",
      role: "admin",
      accountStatus: "active",
      permissions: { customers: true, orders: true, payments: true },
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Primary owner can list admins
  await assertSucceeds(ownerDb.collection("admins").get());

  // Primary owner can update admin status
  await assertSucceeds(
    ownerDb.collection("admins").doc(adminUid).update({
      accountStatus: "inactive",
      updatedAt: pastDate(2000),
    })
  );
});

test("Primary owner UID hehm15loIYfBhil4tOHVp8fCj4R2 can initialize admins/{uid} and repair users/{uid} role; spoofing & unbacked user-doc role fail", async () => {
  const ts = pastDate(10000);
  const designatedUid = "hehm15loIYfBhil4tOHVp8fCj4R2";
  const designatedEmail = "hunainhaider811@gmail.com";
  const designatedDb = testEnv.authenticatedContext(designatedUid, {
    email: designatedEmail,
    email_verified: false,
  }).firestore();

  // Simulate earlier buggy login that created users/{uid} as customer
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(designatedUid).set({
      uid: designatedUid,
      fullName: "Hunain Haider",
      email: designatedEmail,
      role: "customer",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Designated primary owner can initialize their admins/{uid} record
  await assertSucceeds(
    designatedDb.collection("admins").doc(designatedUid).set({
      uid: designatedUid,
      fullName: "Hunain Haider",
      email: designatedEmail,
      role: "owner",
      accountStatus: "active",
      permissions: { customers: true, riders: true, orders: true, payments: true },
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Designated primary owner can repair users/{uid} from customer -> owner
  await assertSucceeds(
    designatedDb.collection("users").doc(designatedUid).update({
      role: "owner",
      accountStatus: "active",
      updatedAt: pastDate(1000),
    })
  );

  // A verified designated owner email can recover safely if Firebase issues a new UID.
  const reissuedUid = "firebase_reissued_owner_888";
  const verifiedOwnerDb = testEnv.authenticatedContext(reissuedUid, {
    email: designatedEmail,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    verifiedOwnerDb.collection("admins").doc(reissuedUid).set({
      uid: reissuedUid,
      fullName: "Hunain Haider",
      email: designatedEmail,
      role: "owner",
      accountStatus: "active",
      permissions: { customers: true, riders: true, orders: true, payments: true },
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // The same email is not trusted when Firebase has not verified it.
  const unverifiedUidDb = testEnv.authenticatedContext("unverified_owner_999", {
    email: designatedEmail,
    email_verified: false,
  }).firestore();
  await assertFails(
    unverifiedUidDb.collection("admins").doc("unverified_owner_999").set({
      uid: "unverified_owner_999",
      fullName: "Unverified",
      email: designatedEmail,
      role: "owner",
      accountStatus: "active",
      permissions: {},
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // User with users/{uid}.role == 'owner' WITHOUT an admins/{uid} record cannot read/write admins or owner collections
  const unbackedUid = "unbacked_user_777";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(unbackedUid).set({
      uid: unbackedUid,
      fullName: "Unbacked User",
      email: "unbacked@example.com",
      role: "owner",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    });
  });
  const unbackedDb = testEnv.authenticatedContext(unbackedUid, {
    email: "unbacked@example.com",
    email_verified: true,
  }).firestore();
  await assertFails(unbackedDb.collection("admins").get());
  await assertFails(unbackedDb.collection("dailyStockRecords").get());
});

test("Only customers self-register; owner and riders cannot create customer profiles or delete them", async () => {
  await seedUsers();
  const ts = pastDate(10000);
  const designatedUid = "hehm15loIYfBhil4tOHVp8fCj4R2";
  const designatedEmail = "hunainhaider811@gmail.com";
  const designatedDb = testEnv.authenticatedContext(designatedUid, {
    email: designatedEmail,
    email_verified: false,
  }).firestore();
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();

  // Primary owner CANNOT self-create users/{uid} with role == 'customer'
  await assertFails(
    designatedDb.collection("users").doc(designatedUid).set({
      uid: designatedUid,
      fullName: "Hunain Haider",
      email: designatedEmail,
      role: "customer",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Primary owner initializes valid owner users/{uid} & admins/{uid}
  await assertSucceeds(
    designatedDb.collection("admins").doc(designatedUid).set({
      uid: designatedUid,
      fullName: "Hunain Haider",
      email: designatedEmail,
      role: "owner",
      accountStatus: "active",
      permissions: { customers: true, riders: true, orders: true, payments: true },
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    designatedDb.collection("users").doc(designatedUid).set({
      uid: designatedUid,
      fullName: "Hunain Haider",
      email: designatedEmail,
      role: "owner",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Primary owner CANNOT downgrade own users/{uid} back to 'customer'
  await assertFails(
    designatedDb.collection("users").doc(designatedUid).update({
      role: "customer",
      updatedAt: pastDate(1000),
    })
  );

  // Primary owner CANNOT self-create customers/{ownerUid}
  await assertFails(
    designatedDb.collection("customers").doc(designatedUid).set({
      uid: designatedUid,
      fullName: "Hunain Haider",
      email: designatedEmail,
      dailyBottleQuantity: 2,
      paymentPlan: "monthly",
      bottleRate: 0,
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Active rider CANNOT self-create customers/{riderUid}
  await assertFails(
    riderDb.collection("customers").doc(RIDER_UID).set({
      uid: RIDER_UID,
      fullName: "Bob Rider",
      email: "bob@example.com",
      dailyBottleQuantity: 1,
      paymentPlan: "daily",
      bottleRate: 0,
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Simulate a legacy stray customers/{ownerUid} doc; even owner cannot delete customer profiles.
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("customers").doc(designatedUid).set({
      uid: designatedUid,
      fullName: "Hunain Haider",
      email: designatedEmail,
      dailyBottleQuantity: 1,
      paymentPlan: "monthly",
      bottleRate: 0,
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    });
  });
  await assertFails(designatedDb.collection("customers").doc(designatedUid).delete());

  // Owner cannot create a customer profile for another UID; the customer must self-register.
  await assertFails(
    designatedDb.collection("customers").doc("legit_customer_888").set({
      uid: "legit_customer_888",
      fullName: "Legit Customer",
      email: "legit@example.com",
      dailyBottleQuantity: 2,
      paymentPlan: "monthly",
      bottleRate: 120,
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Primary owner UID hehm15loIYfBhil4tOHVp8fCj4R2 can list riderDutyRecords and riderLocations; customers are denied", async () => {
  await seedUsers();
  const designatedUid = "hehm15loIYfBhil4tOHVp8fCj4R2";
  const designatedDb = testEnv.authenticatedContext(designatedUid, {
    email: "hunainhaider811@gmail.com",
    email_verified: false,
  }).firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();

  await assertSucceeds(designatedDb.collection("riderDutyRecords").get());
  await assertSucceeds(designatedDb.collection("riderLocations").get());
  await assertFails(customerDb.collection("riderDutyRecords").get());
  await assertFails(customerDb.collection("riderLocations").get());
});

test("Notifications: recipient-scoped reads & readFlag-only updates; client creation and cross-user reads denied", async () => {
  await seedUsers();
  const ts = pastDate(10000);
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("notifications").doc("notif_c1").set({
      userId: CUSTOMER_UID,
      title: "Complaint Resolved",
      body: "Fresh replacement bottle dispatched.",
      category: "complaints",
      relatedId: "comp_1",
      targetRole: "customer",
      targetTab: "history",
      readFlag: false,
      createdAt: ts,
    });
    await db.collection("notifications").doc("notif_owner").set({
      userId: OWNER_UID,
      title: "New Urgent Request",
      body: "Alice requested 3 bottles.",
      category: "urgent_requests",
      relatedId: "urg_1",
      targetRole: "owner",
      targetTab: "complaints",
      readFlag: false,
      createdAt: ts,
    });
  });

  // Clients (including owner) cannot forge notification docs directly
  await assertFails(
    customerDb.collection("notifications").doc("notif_fake").set({
      userId: CUSTOMER_UID,
      title: "Fake",
      body: "Fake",
      readFlag: false,
      createdAt: ts,
    })
  );
  await assertFails(
    ownerDb.collection("notifications").doc("notif_owner_fake").set({
      userId: CUSTOMER_UID,
      title: "Fake",
      body: "Fake",
      readFlag: false,
      createdAt: ts,
    })
  );

  // Recipient can list/get own notifications and toggle readFlag only
  await assertSucceeds(
    customerDb.collection("notifications").where("userId", "==", CUSTOMER_UID).get()
  );
  await assertSucceeds(customerDb.collection("notifications").doc("notif_c1").update({ readFlag: true }));

  // Recipient cannot mutate title or body, nor delete
  await assertFails(customerDb.collection("notifications").doc("notif_c1").update({ title: "Edited", readFlag: true }));
  await assertFails(customerDb.collection("notifications").doc("notif_c1").delete());

  // Cross-user reads denied (even owner reading customer notification doc)
  await assertFails(otherDb.collection("notifications").doc("notif_c1").get());
  await assertFails(ownerDb.collection("notifications").doc("notif_c1").get());
  await assertSucceeds(ownerDb.collection("notifications").where("userId", "==", OWNER_UID).get());
});

test("FCM tokens: strictly owner-of-uid scoped with schema validation", async () => {
  await seedUsers();
  const ts = pastDate(5000);
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(
    customerDb.collection("users").doc(CUSTOMER_UID).collection("fcmTokens").doc("dev_1").set({
      uid: CUSTOMER_UID,
      deviceId: "dev_1",
      token: "fcm_valid_sample_token_1234567890",
      platform: "android",
      appRole: "customer",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot write into another user's fcmTokens subcollection
  await assertFails(
    ownerDb.collection("users").doc(CUSTOMER_UID).collection("fcmTokens").doc("dev_evil").set({
      uid: CUSTOMER_UID,
      deviceId: "dev_evil",
      token: "fcm_valid_sample_token_1234567890",
      platform: "android",
      appRole: "customer",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid platform rejected
  await assertFails(
    customerDb.collection("users").doc(CUSTOMER_UID).collection("fcmTokens").doc("dev_bad").set({
      uid: CUSTOMER_UID,
      deviceId: "dev_bad",
      token: "fcm_valid_sample_token_1234567890",
      platform: "web",
      appRole: "customer",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    customerDb.collection("users").doc(CUSTOMER_UID).collection("fcmTokens").doc("dev_1").delete()
  );
});

test("Urgent requests: assigned rider can read and mark out_for_delivery/fulfilled only", async () => {
  await seedUsers();
  const ts = pastDate(10000);
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("urgentRequests").doc("urg_assigned").set({
      customerId: CUSTOMER_UID,
      riderId: RIDER_UID,
      bottleQuantity: 3,
      reason: "Guests arriving",
      status: "accepted",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  await assertSucceeds(riderDb.collection("urgentRequests").where("riderId", "==", RIDER_UID).get());
  await assertSucceeds(
    riderDb.collection("urgentRequests").doc("urg_assigned").update({
      status: "out_for_delivery",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    riderDb.collection("urgentRequests").doc("urg_assigned").update({
      status: "fulfilled",
      updatedAt: pastDate(100),
    })
  );
  // Rider cannot assign to another rider or change quantity
  await assertFails(
    riderDb.collection("urgentRequests").doc("urg_assigned").update({
      bottleQuantity: 99,
      updatedAt: pastDate(50),
    })
  );
  // Customer cannot self-accept
  await assertFails(
    customerDb.collection("urgentRequests").doc("urg_assigned").update({
      status: "fulfilled",
      updatedAt: pastDate(50),
    })
  );
});

test("Automated monthlyBills schema & billingRuns: owner read-only runs, customer own bills only, rider denied", async () => {
  await seedUsers();
  const ts = pastDate(10000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();

  const billId = `${CUSTOMER_UID}_2026-11`;
  await assertSucceeds(
    ownerDb.collection("monthlyBills").doc(billId).set({
      customerId: CUSTOMER_UID,
      customerName: "Alice Customer",
      billingMonth: "2026-11",
      totalBottles: 12,
      appliedRate: 150,
      totalAmount: 1800,
      previousOutstandingBalance: 300,
      verifiedPaymentsAmount: 500,
      paidAmount: 500,
      adjustmentsAmount: -100,
      advanceAdjusted: 0,
      finalPayableAmount: 2000,
      remainingAmount: 1500,
      billReferenceId: billId,
      dueDate: "2026-12-10",
      generationSource: "manual_retry",
      status: "issued",
      generatedAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owning customer can read own bill; other customer & rider denied; nobody can delete
  await assertSucceeds(customerDb.collection("monthlyBills").doc(billId).get());
  await assertFails(otherDb.collection("monthlyBills").doc(billId).get());
  await assertFails(riderDb.collection("monthlyBills").doc(billId).get());
  await assertFails(ownerDb.collection("monthlyBills").doc(billId).delete());

  // Customer cannot fabricate monthly bill
  await assertFails(
    customerDb.collection("monthlyBills").doc(`${CUSTOMER_UID}_2026-12`).set({
      customerId: CUSTOMER_UID,
      billingMonth: "2026-12",
      totalBottles: 1,
      totalAmount: 10,
      paidAmount: 10,
      status: "paid",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // billingRuns seeded by Admin SDK: owner can read; customer/rider denied; ALL client writes denied
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("billingRuns").doc("2026-11").set({
      billingMonth: "2026-11",
      source: "scheduled",
      generatedCount: 1,
      failedCount: 0,
      status: "completed",
      lastRunAt: ts,
    });
  });

  await assertSucceeds(ownerDb.collection("billingRuns").doc("2026-11").get());
  await assertFails(customerDb.collection("billingRuns").doc("2026-11").get());
  await assertFails(riderDb.collection("billingRuns").doc("2026-11").get());
  await assertFails(ownerDb.collection("billingRuns").doc("2026-12").set({ billingMonth: "2026-12" }));
});

test("Customer address coordinates, defaultDeliveryInstructions, and order coordinates are strictly bounded and isolated", async () => {
  await seedUsers();
  const ts = pastDate(10000);
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_CUSTOMER_UID).firestore();

  // Seed customer profile
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("customers").doc(CUSTOMER_UID).set({
      uid: CUSTOMER_UID,
      fullName: "Alice Customer",
      email: "alice@example.com",
      address: "Apt 4B",
      area: "North",
      dailyBottleQuantity: 2,
      preferredTimeSlot: "morning",
      paymentPlan: "monthly",
      bottleRate: 120,
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Valid defaultDeliveryInstructions & coordinates update succeeds
  await assertSucceeds(
    customerDb.collection("customers").doc(CUSTOMER_UID).update({
      defaultDeliveryInstructions: "Ring bell twice at side gate",
      defaultLatitude: 24.860734,
      defaultLongitude: 67.001137,
      updatedAt: pastDate(1000),
    })
  );

  // Oversized instructions (> 180 chars) denied
  await assertFails(
    customerDb.collection("customers").doc(CUSTOMER_UID).update({
      defaultDeliveryInstructions: "x".repeat(181),
      updatedAt: pastDate(500),
    })
  );

  // Out-of-range coordinates denied on customer profile
  await assertFails(
    customerDb.collection("customers").doc(CUSTOMER_UID).update({
      defaultLatitude: 91,
      defaultLongitude: 67.0,
      updatedAt: pastDate(500),
    })
  );

  // Address subcollection create with valid coordinates succeeds; cross-user read denied
  const addrRef = customerDb.collection("customers").doc(CUSTOMER_UID).collection("addresses").doc("addr_1");
  await assertSucceeds(
    addrRef.set({
      uid: CUSTOMER_UID,
      label: "Home",
      streetHouseNumber: "House 12",
      addressLine: "Block 4, Gulshan",
      area: "Gulshan",
      landmark: "Near Park",
      isDefault: true,
      latitude: 24.918027,
      longitude: 67.097092,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    otherDb.collection("customers").doc(CUSTOMER_UID).collection("addresses").doc("addr_1").get()
  );

  // Address with out-of-range longitude denied
  await assertFails(
    customerDb.collection("customers").doc(CUSTOMER_UID).collection("addresses").doc("addr_bad").set({
      uid: CUSTOMER_UID,
      label: "Bad Pin",
      streetHouseNumber: "House 99",
      addressLine: "Block 9",
      area: "North",
      landmark: "",
      isDefault: false,
      latitude: 24.9,
      longitude: 185.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Order create with valid delivery coordinates succeeds; invalid denied
  await assertSucceeds(
    customerDb.collection("orders").doc("ord_coords_ok").set({
      customerId: CUSTOMER_UID,
      bottleQuantity: 2,
      deliveryDate: "2026-12-25",
      timeSlot: "morning",
      deliveryAddress: "House 12 | Block 4, Gulshan",
      deliveryLatitude: 24.918027,
      deliveryLongitude: 67.097092,
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    customerDb.collection("orders").doc("ord_coords_bad").set({
      customerId: CUSTOMER_UID,
      bottleQuantity: 2,
      deliveryDate: "2026-12-25",
      timeSlot: "morning",
      deliveryAddress: "House 12",
      deliveryLatitude: -95.0,
      deliveryLongitude: 67.0,
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
