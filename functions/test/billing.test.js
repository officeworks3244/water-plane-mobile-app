const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  calculateCustomerMonthlyBill,
  computeDueDate,
  getPreviousBillingMonthKarachi,
  isValidBillingMonth,
  runMonthlyBillingCycle,
} = require("../lib/billing/monthlyBilling");

function createFakeBillingAdapter(seed = {}) {
  const bills = new Map(Object.entries(seed.existingBills || {}));
  const ledgerByCustomer = new Map(
    Object.entries(seed.ledgerEntries || {}).map(([k, v]) => [k, [...v]]),
  );
  const runs = [];
  const failOnceFor = new Set(seed.failOnceFor || []);

  return {
    bills,
    ledgerByCustomer,
    runs,
    adapter: {
      async listCustomers() {
        return seed.customers || [];
      },
      async listDeliveriesForCustomer(customerId) {
        return (seed.deliveries && seed.deliveries[customerId]) || [];
      },
      async listPaymentsForCustomer(customerId) {
        return (seed.payments && seed.payments[customerId]) || [];
      },
      async listLedgerEntriesForCustomer(customerId) {
        return ledgerByCustomer.get(customerId) || [];
      },
      async saveBillIdempotent(bill) {
        if (failOnceFor.has(bill.customerId)) {
          failOnceFor.delete(bill.customerId);
          throw new Error(`Simulated transient failure for ${bill.customerId}`);
        }
        if (bills.has(bill.id)) {
          return "duplicate";
        }
        bills.set(bill.id, bill);
        const list = ledgerByCustomer.get(bill.customerId) || [];
        if (bill.totalAmount > 0) {
          list.push({
            id: `bill_${bill.id}`,
            customerId: bill.customerId,
            entryType: "monthly_bill",
            amount: bill.totalAmount,
            referenceId: bill.id,
            status: "posted",
            billingMonth: bill.billingMonth,
          });
        }
        if (bill.advanceAdjusted > 0) {
          list.push({
            id: `adv_${bill.id}`,
            customerId: bill.customerId,
            entryType: "advance_adjustment",
            amount: bill.advanceAdjusted,
            referenceId: `adv_${bill.id}`,
            status: "posted",
            billingMonth: bill.billingMonth,
          });
        }
        ledgerByCustomer.set(bill.customerId, list);
        return "created";
      },
      async recordBillingRun(summary) {
        runs.push(summary);
      },
    },
  };
}

test("Asia/Karachi previous billing month rolls over accurately at year and month boundaries", () => {
  // 2026-12-31T19:05:00Z is 2027-01-01 00:05 PKT -> previous month is 2026-12
  assert.equal(getPreviousBillingMonthKarachi(new Date("2026-12-31T19:05:00Z")), "2026-12");
  // 2027-03-01 00:05 PKT -> 2027-02
  assert.equal(getPreviousBillingMonthKarachi(new Date("2027-02-28T19:05:00Z")), "2027-02");
  assert.equal(computeDueDate("2026-12"), "2027-01-10");
  assert.equal(computeDueDate("2026-11"), "2026-12-10");
  assert.equal(isValidBillingMonth("2026-12"), true);
  assert.equal(isValidBillingMonth("2026-13"), false);
  assert.equal(isValidBillingMonth("2026-1"), false);
});

test("Normal customer deliveries calculate exact monthly charges using delivered & partially_delivered only", () => {
  const res = calculateCustomerMonthlyBill({
    customer: { uid: "c1", fullName: "Ayesha", bottleRate: 150, paymentPlan: "monthly", accountStatus: "active" },
    billingMonth: "2026-11",
    deliveries: [
      { id: "d1", customerId: "c1", bottlesDelivered: 4, status: "delivered", deliveryDate: "2026-11-02" },
      { id: "d2", customerId: "c1", bottlesDelivered: 2, status: "partially_delivered", deliveryDate: "2026-11-15" },
      { id: "d3", customerId: "c1", bottlesDelivered: 5, status: "missed", deliveryDate: "2026-11-18" },
      { id: "d4", customerId: "c1", bottlesDelivered: 3, status: "scheduled", deliveryDate: "2026-11-20" },
      { id: "d5", customerId: "c1", bottlesDelivered: 10, status: "delivered", deliveryDate: "2026-12-01" },
    ],
    payments: [],
    ledgerEntries: [],
    source: "scheduled",
  });

  assert.equal(res.outcome, "generated");
  assert.equal(res.bill.id, "c1_2026-11");
  assert.equal(res.bill.totalBottles, 6);
  assert.equal(res.bill.totalAmount, 900);
  assert.equal(res.bill.previousOutstandingBalance, 0);
  assert.equal(res.bill.finalPayableAmount, 900);
  assert.equal(res.bill.remainingAmount, 900);
  assert.equal(res.bill.status, "issued");
  assert.equal(res.bill.dueDate, "2026-12-10");
});

test("Zero deliveries skipped when no previous balance; carried forward when previous balance exists", () => {
  const skipped = calculateCustomerMonthlyBill({
    customer: { uid: "c_zero", fullName: "Zero", bottleRate: 120, paymentPlan: "monthly", accountStatus: "active" },
    billingMonth: "2026-11",
    deliveries: [
      { id: "d1", customerId: "c_zero", bottlesDelivered: 0, status: "missed", deliveryDate: "2026-11-05" },
    ],
    payments: [],
    ledgerEntries: [],
    source: "scheduled",
  });
  assert.equal(skipped.outcome, "skipped_no_deliveries");

  const carried = calculateCustomerMonthlyBill({
    customer: { uid: "c_due", fullName: "Due Cust", bottleRate: 120, paymentPlan: "monthly", accountStatus: "active" },
    billingMonth: "2026-11",
    deliveries: [],
    payments: [],
    ledgerEntries: [
      { id: "old_bill", customerId: "c_due", entryType: "monthly_bill", amount: 600, status: "posted", billingMonth: "2026-10" },
    ],
    source: "scheduled",
  });
  assert.equal(carried.outcome, "generated");
  assert.equal(carried.bill.totalBottles, 0);
  assert.equal(carried.bill.totalAmount, 0);
  assert.equal(carried.bill.previousOutstandingBalance, 600);
  assert.equal(carried.bill.finalPayableAmount, 600);
  assert.equal(carried.bill.remainingAmount, 600);
});

test("Verified cash, Easypaisa, and JazzCash payments reduce dues; pending & rejected strictly excluded", () => {
  const res = calculateCustomerMonthlyBill({
    customer: { uid: "c_pay", fullName: "Bilal", bottleRate: 100, paymentPlan: "monthly", accountStatus: "active" },
    billingMonth: "2026-11",
    deliveries: [
      { id: "d1", customerId: "c_pay", bottlesDelivered: 20, status: "delivered", deliveryDate: "2026-11-10" },
    ],
    payments: [
      { id: "p1", customerId: "c_pay", amount: 500, method: "cash", status: "recorded", billingMonth: "2026-11", referenceId: "cash_1" },
      { id: "p2", customerId: "c_pay", amount: 400, method: "easypaisa", status: "verified", billingMonth: "2026-11", referenceId: "ep_1" },
      // Duplicate ref must only count once
      { id: "p2_dup", customerId: "c_pay", amount: 400, method: "easypaisa", status: "verified", billingMonth: "2026-11", referenceId: "ep_1" },
      { id: "p3", customerId: "c_pay", amount: 300, method: "jazzcash", status: "verified", billingMonth: "2026-11", referenceId: "jc_1" },
      // Pending, rejected, and voided MUST NOT count
      { id: "p4", customerId: "c_pay", amount: 800, method: "easypaisa", status: "pending_verification", billingMonth: "2026-11", referenceId: "ep_pend" },
      { id: "p5", customerId: "c_pay", amount: 700, method: "jazzcash", status: "rejected", billingMonth: "2026-11", referenceId: "jc_rej" },
      { id: "p6", customerId: "c_pay", amount: 600, method: "cash", status: "voided", billingMonth: "2026-11", referenceId: "cash_void" },
    ],
    ledgerEntries: [
      // Current-month discount/credit adjustment (-200)
      { id: "adj_1", customerId: "c_pay", entryType: "credit", amount: 200, status: "posted", billingMonth: "2026-11" },
    ],
    source: "scheduled",
  });

  assert.equal(res.outcome, "generated");
  assert.equal(res.bill.totalAmount, 2000);
  assert.equal(res.bill.adjustmentsAmount, -200);
  assert.equal(res.bill.finalPayableAmount, 1800);
  assert.equal(res.bill.verifiedPaymentsAmount, 1200); // 500 + 400 + 300
  assert.equal(res.bill.remainingAmount, 600);
  assert.equal(res.bill.status, "issued");
});

test("Previous outstanding balance & advance credit are handled accurately", () => {
  const withDebt = calculateCustomerMonthlyBill({
    customer: { uid: "c_debt", fullName: "Debt", bottleRate: 100, paymentPlan: "monthly", accountStatus: "active" },
    billingMonth: "2026-11",
    deliveries: [{ id: "d1", customerId: "c_debt", bottlesDelivered: 10, status: "delivered", deliveryDate: "2026-11-05" }],
    payments: [],
    ledgerEntries: [
      { id: "l1", customerId: "c_debt", entryType: "monthly_bill", amount: 900, status: "posted", billingMonth: "2026-10" },
      { id: "l2", customerId: "c_debt", entryType: "verified_payment", amount: 400, status: "verified", billingMonth: "2026-10" },
      // Rejected payment from prior month must NOT reduce previous debt
      { id: "l3", customerId: "c_debt", entryType: "verified_payment", amount: 500, status: "rejected", billingMonth: "2026-10" },
    ],
    source: "scheduled",
  });
  assert.equal(withDebt.bill.previousOutstandingBalance, 500);
  assert.equal(withDebt.bill.finalPayableAmount, 1500);
  assert.equal(withDebt.bill.remainingAmount, 1500);
  assert.equal(withDebt.bill.status, "issued");

  const withAdvance = calculateCustomerMonthlyBill({
    customer: { uid: "c_adv", fullName: "Advance", bottleRate: 100, paymentPlan: "monthly", accountStatus: "active" },
    billingMonth: "2026-11",
    deliveries: [{ id: "d1", customerId: "c_adv", bottlesDelivered: 5, status: "delivered", deliveryDate: "2026-11-05" }],
    payments: [],
    ledgerEntries: [
      { id: "a1", customerId: "c_adv", entryType: "verified_payment", amount: 700, status: "verified", billingMonth: "2026-10" },
    ],
    source: "scheduled",
  });
  assert.equal(withAdvance.bill.previousOutstandingBalance, 0);
  assert.equal(withAdvance.bill.advanceAdjusted, 500);
  assert.equal(withAdvance.bill.remainingAmount, 0);
  assert.equal(withAdvance.bill.status, "paid");
});

test("Repeated scheduled runs are idempotent, partial failure recovers cleanly on retry, and multiple customers aggregate accurately", async () => {
  const ctx = createFakeBillingAdapter({
    customers: [
      { uid: "c1", fullName: "Alice", bottleRate: 100, paymentPlan: "monthly", accountStatus: "active" },
      { uid: "c2", fullName: "Bob", bottleRate: 150, paymentPlan: "monthly", accountStatus: "active" },
      { uid: "c_norate", fullName: "No Rate", bottleRate: 0, paymentPlan: "monthly", accountStatus: "active" },
      { uid: "c_daily", fullName: "Daily Plan", bottleRate: 100, paymentPlan: "daily", accountStatus: "active" },
      { uid: "c_susp", fullName: "Suspended", bottleRate: 100, paymentPlan: "monthly", accountStatus: "suspended" },
    ],
    deliveries: {
      c1: [{ id: "d1", customerId: "c1", bottlesDelivered: 10, status: "delivered", deliveryDate: "2026-11-03" }],
      c2: [{ id: "d2", customerId: "c2", bottlesDelivered: 4, status: "delivered", deliveryDate: "2026-11-04" }],
      c_norate: [{ id: "d3", customerId: "c_norate", bottlesDelivered: 5, status: "delivered", deliveryDate: "2026-11-04" }],
    },
    payments: {
      c1: [{ id: "p1", customerId: "c1", amount: 1000, method: "easypaisa", status: "verified", billingMonth: "2026-11", referenceId: "ep_c1" }],
    },
    failOnceFor: ["c2"],
  });

  // Run 1: c1 succeeds, c2 hits transient failure, c_norate skipped -> partial_failure
  const run1 = await runMonthlyBillingCycle(ctx.adapter, "2026-11", "scheduled");
  assert.equal(run1.eligibleCount, 3);
  assert.equal(run1.generatedCount, 1);
  assert.equal(run1.failedCount, 1);
  assert.equal(run1.skippedNoRateCount, 1);
  assert.equal(run1.status, "partial_failure");
  assert.equal(run1.totalBilledAmount, 1000);
  assert.equal(run1.totalCollectedAmount, 1000);
  assert.equal(run1.totalRemainingAmount, 0);
  assert.equal(ctx.bills.size, 1);

  // Run 2 (manual retry): c1 skipped as duplicate, c2 now created cleanly!
  const run2 = await runMonthlyBillingCycle(ctx.adapter, "2026-11", "manual_retry", "owner_uid");
  assert.equal(run2.generatedCount, 1);
  assert.equal(run2.skippedDuplicateCount, 1);
  assert.equal(run2.failedCount, 0);
  assert.equal(run2.status, "completed");
  assert.equal(run2.totalBilledAmount, 600);
  assert.equal(run2.totalRemainingAmount, 600);
  assert.equal(ctx.bills.size, 2);

  // Run 3 (repeated scheduled run): zero new bills created, 2 skipped as duplicate
  const run3 = await runMonthlyBillingCycle(ctx.adapter, "2026-11", "scheduled");
  assert.equal(run3.generatedCount, 0);
  assert.equal(run3.skippedDuplicateCount, 2);
  assert.equal(run3.failedCount, 0);
  assert.equal(run3.status, "completed");
  assert.equal(ctx.bills.size, 2);
});
