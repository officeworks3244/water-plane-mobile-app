import { FieldValue, Firestore } from "firebase-admin/firestore";
import {
  BillingCustomerRecord,
  BillingDeliveryRecord,
  BillingLedgerEntryRecord,
  BillingPaymentRecord,
  BillingRunSummary,
  BillingGenerationSource,
  CustomerBillingCalculationResult,
  GeneratedMonthlyBillPayload,
  MonthlyBillingAdapter,
} from "./types";

const KARACHI_OFFSET_MS = 5 * 60 * 60 * 1000;
const VERIFIED_PAYMENT_STATUSES = new Set(["verified", "recorded"]);
const VERIFIED_PAYMENT_METHODS = new Set([
  "cash",
  "easypaisa",
  "jazzcash",
  "bank_transfer",
  "online",
]);
const COMPLETED_DELIVERY_STATUSES = new Set(["delivered", "partially_delivered"]);
const IGNORED_LEDGER_STATUSES = new Set(["pending_verification", "rejected", "reversed"]);

export function roundMoney(amount: number): number {
  return Math.round((Number.isFinite(amount) ? amount : 0) * 100) / 100;
}

export function isValidBillingMonth(month: string): boolean {
  if (!/^\d{4}-\d{2}$/.test(month.trim())) return false;
  const parts = month.trim().split("-");
  const mm = Number(parts[1]);
  return mm >= 1 && mm <= 12;
}

/**
 * Formats a UTC instant as YYYY-MM-DD in Asia/Karachi (UTC+05:00, no DST).
 */
export function formatDateKarachi(date: Date): string {
  const shifted = new Date(date.getTime() + KARACHI_OFFSET_MS);
  return shifted.toISOString().slice(0, 10);
}

/**
 * Returns the previous billing month (YYYY-MM) relative to the supplied instant in Asia/Karachi.
 * E.g. 2027-01-01 00:05 PKT (2026-12-31 19:05 UTC) -> "2026-12".
 */
export function getPreviousBillingMonthKarachi(now: Date = new Date()): string {
  const shifted = new Date(now.getTime() + KARACHI_OFFSET_MS);
  let year = shifted.getUTCFullYear();
  let month = shifted.getUTCMonth(); // 0-indexed: Jan=0 -> prev Dec=12 of year-1
  if (month === 0) {
    year -= 1;
    month = 12;
  }
  return `${year}-${String(month).padStart(2, "0")}`;
}

/**
 * Computes default due date as the 10th of the month immediately following billingMonth.
 */
export function computeDueDate(billingMonth: string): string {
  const [yStr, mStr] = billingMonth.trim().split("-");
  let year = Number(yStr);
  let month = Number(mStr) + 1;
  if (month > 12) {
    year += 1;
    month = 1;
  }
  return `${year}-${String(month).padStart(2, "0")}-10`;
}

export function monthlyBillDocId(customerId: string, billingMonth: string): string {
  const cleanCust = customerId.replace(/[^a-zA-Z0-9_-]/g, "").slice(0, 80);
  const cleanMonth = billingMonth.replace(/[^0-9-]/g, "").slice(0, 7);
  return `${cleanCust}_${cleanMonth}`;
}

function toDateFromUnknown(raw: unknown): Date | null {
  if (!raw) return null;
  if (raw instanceof Date) return Number.isNaN(raw.getTime()) ? null : raw;
  if (typeof raw === "object") {
    const asTs = raw as { toDate?: () => Date; seconds?: number; _seconds?: number };
    if (typeof asTs.toDate === "function") {
      const d = asTs.toDate();
      return d instanceof Date && !Number.isNaN(d.getTime()) ? d : null;
    }
    const sec = typeof asTs.seconds === "number" ? asTs.seconds : asTs._seconds;
    if (typeof sec === "number" && Number.isFinite(sec)) {
      return new Date(sec * 1000);
    }
  }
  if (typeof raw === "string") {
    const d = new Date(raw);
    return Number.isNaN(d.getTime()) ? null : d;
  }
  return null;
}

function resolveMonthOfDate(dateStr?: string | null, ...fallbacks: unknown[]): string | null {
  if (typeof dateStr === "string" && /^\d{4}-\d{2}/.test(dateStr.trim())) {
    return dateStr.trim().slice(0, 7);
  }
  for (const raw of fallbacks) {
    const d = toDateFromUnknown(raw);
    if (d) return formatDateKarachi(d).slice(0, 7);
  }
  return null;
}

/**
 * Pure, deterministic monthly bill calculation engine for a single customer.
 */
export function calculateCustomerMonthlyBill(input: {
  customer: BillingCustomerRecord;
  billingMonth: string;
  deliveries: BillingDeliveryRecord[];
  payments: BillingPaymentRecord[];
  ledgerEntries: BillingLedgerEntryRecord[];
  source: BillingGenerationSource;
  existingBillExists?: boolean;
}): CustomerBillingCalculationResult {
  const { customer, deliveries, payments, ledgerEntries, source } = input;
  const cleanMonth = input.billingMonth.trim();
  if (!isValidBillingMonth(cleanMonth)) {
    throw new Error(`Invalid billingMonth format: ${input.billingMonth}`);
  }

  if (input.existingBillExists) {
    return { outcome: "skipped_duplicate", reason: `Bill already exists for ${cleanMonth}` };
  }

  const rate = typeof customer.bottleRate === "number" && Number.isFinite(customer.bottleRate)
    ? roundMoney(customer.bottleRate)
    : 0;
  if (rate <= 0) {
    return { outcome: "skipped_no_rate", reason: "Customer bottle rate is not configured" };
  }

  const billId = monthlyBillDocId(customer.uid, cleanMonth);

  // 1. Completed deliveries strictly within billingMonth
  const totalBottles = deliveries.reduce((sum, del) => {
    if (del.customerId !== customer.uid) return sum;
    const status = String(del.status || "").trim().toLowerCase();
    if (!COMPLETED_DELIVERY_STATUSES.has(status)) return sum;
    const month = resolveMonthOfDate(del.deliveryDate, del.deliveredAt, del.createdAt);
    if (month !== cleanMonth) return sum;
    const qty = typeof del.bottlesDelivered === "number" && Number.isFinite(del.bottlesDelivered)
      ? Math.max(0, Math.floor(del.bottlesDelivered))
      : 0;
    return sum + qty;
  }, 0);

  const currentMonthCharges = roundMoney(totalBottles * rate);

  // 2. Deduplicated verified payments strictly for billingMonth (NEVER pending or rejected)
  const seenPaymentRefs = new Set<string>();
  let verifiedPaymentsForMonth = 0;
  for (const pay of payments) {
    if (pay.customerId !== customer.uid) continue;
    const status = String(pay.status || "").trim().toLowerCase();
    if (!VERIFIED_PAYMENT_STATUSES.has(status)) continue;
    const method = String(pay.method || "").trim().toLowerCase();
    if (!VERIFIED_PAYMENT_METHODS.has(method)) continue;

    const dedupeKey = (pay.referenceId && pay.referenceId.trim()) || pay.id;
    if (seenPaymentRefs.has(dedupeKey)) continue;

    const month = resolveMonthOfDate(pay.billingMonth, pay.paymentDate, pay.createdAt);
    if (month !== cleanMonth) continue;

    const amt = typeof pay.amount === "number" && Number.isFinite(pay.amount) ? Math.max(0, pay.amount) : 0;
    if (amt <= 0) continue;
    seenPaymentRefs.add(dedupeKey);
    verifiedPaymentsForMonth += amt;
  }
  verifiedPaymentsForMonth = roundMoney(verifiedPaymentsForMonth);

  // 3. Prior outstanding/advance balance and current-month adjustments from authoritative ledger entries
  const seenLedgerRefs = new Set<string>();
  let priorNet = 0;
  let adjustmentsAmount = 0;
  for (const entry of ledgerEntries) {
    if (entry.customerId !== customer.uid) continue;
    const status = String(entry.status || "posted").trim().toLowerCase();
    if (IGNORED_LEDGER_STATUSES.has(status)) continue;

    // Exclude this bill's own ledger documents so retries remain exact.
    if (entry.id === `bill_${billId}` || entry.id === `adv_${billId}`) continue;
    if (entry.referenceId === billId || entry.referenceId === `adv_${billId}`) continue;

    const dedupeKey = (entry.referenceId && entry.referenceId.trim()) || entry.id;
    if (seenLedgerRefs.has(dedupeKey)) continue;
    seenLedgerRefs.add(dedupeKey);

    const amt = typeof entry.amount === "number" && Number.isFinite(entry.amount) ? entry.amount : 0;
    const entryType = String(entry.entryType || "").trim().toLowerCase();
    const entryMonth = resolveMonthOfDate(entry.billingMonth, entry.createdAt);

    if (entryMonth !== null && entryMonth < cleanMonth) {
      if (entryType === "charge" || entryType === "daily_sale" || entryType === "monthly_bill") {
        if (amt > 0) priorNet += amt;
      } else if (entryType === "payment" || entryType === "verified_payment") {
        if (amt > 0) priorNet -= amt;
      } else if (entryType === "credit" || entryType === "refund" || entryType === "advance_adjustment") {
        if (amt > 0) priorNet -= amt;
      } else if (entryType === "adjustment" || entryType === "correction") {
        priorNet += amt;
      }
    } else if (entryMonth === cleanMonth) {
      if (entryType === "credit" || entryType === "refund") {
        if (amt > 0) adjustmentsAmount -= amt;
      } else if (entryType === "adjustment" || entryType === "correction") {
        adjustmentsAmount += amt;
      }
    }
  }

  priorNet = roundMoney(priorNet);
  adjustmentsAmount = roundMoney(adjustmentsAmount);

  const previousOutstandingBalance = priorNet > 0 ? priorNet : 0;
  const availableAdvance = priorNet < 0 ? roundMoney(Math.abs(priorNet)) : 0;

  // Handle zero-delivery month cleanly: skip if there is no previous balance to carry forward.
  if (totalBottles <= 0 && previousOutstandingBalance <= 0.005) {
    return {
      outcome: "skipped_no_deliveries",
      reason: `No completed deliveries or previous balance for ${cleanMonth}`,
    };
  }

  const finalPayableAmount = Math.max(
    0,
    roundMoney(currentMonthCharges + previousOutstandingBalance + adjustmentsAmount),
  );
  const afterPayments = Math.max(0, roundMoney(finalPayableAmount - verifiedPaymentsForMonth));
  const advanceAdjusted = roundMoney(Math.min(availableAdvance, afterPayments));
  const remainingAmount = Math.max(0, roundMoney(afterPayments - advanceAdjusted));
  const status: "issued" | "paid" = remainingAmount <= 0.005 ? "paid" : "issued";

  const bill: GeneratedMonthlyBillPayload = {
    id: billId,
    customerId: customer.uid,
    customerName: (customer.fullName || customer.email || "Customer").trim(),
    billingMonth: cleanMonth,
    totalBottles,
    appliedRate: rate,
    totalAmount: currentMonthCharges,
    previousOutstandingBalance,
    verifiedPaymentsAmount: verifiedPaymentsForMonth,
    paidAmount: verifiedPaymentsForMonth,
    adjustmentsAmount,
    advanceAdjusted,
    finalPayableAmount,
    remainingAmount,
    billReferenceId: billId,
    dueDate: computeDueDate(cleanMonth),
    generationSource: source,
    status,
  };

  return { outcome: "generated", bill };
}

/**
 * Runs an idempotent, partial-failure-safe monthly billing cycle across all active monthly customers.
 */
export async function runMonthlyBillingCycle(
  adapter: MonthlyBillingAdapter,
  billingMonth: string,
  source: BillingGenerationSource,
  triggeredBy = "system_scheduler",
): Promise<BillingRunSummary> {
  const cleanMonth = billingMonth.trim();
  if (!isValidBillingMonth(cleanMonth)) {
    throw new Error(`Invalid billing month: ${billingMonth}. Use YYYY-MM.`);
  }

  const summary: BillingRunSummary = {
    billingMonth: cleanMonth,
    source,
    triggeredBy,
    eligibleCount: 0,
    generatedCount: 0,
    skippedDuplicateCount: 0,
    skippedNoRateCount: 0,
    skippedNoDeliveriesCount: 0,
    failedCount: 0,
    totalBilledAmount: 0,
    totalPayableAmount: 0,
    totalCollectedAmount: 0,
    totalRemainingAmount: 0,
    status: "completed",
    errors: [],
  };

  const customers = await adapter.listCustomers();
  const monthlyCustomers = customers.filter((c) => {
    const status = String(c.accountStatus || "active").trim().toLowerCase();
    const plan = String(c.paymentPlan || "monthly").trim().toLowerCase();
    return status === "active" && plan === "monthly";
  });
  summary.eligibleCount = monthlyCustomers.length;

  for (const customer of monthlyCustomers) {
    try {
      const [deliveries, payments, ledgerEntries] = await Promise.all([
        adapter.listDeliveriesForCustomer(customer.uid),
        adapter.listPaymentsForCustomer(customer.uid),
        adapter.listLedgerEntriesForCustomer(customer.uid),
      ]);

      const calc = calculateCustomerMonthlyBill({
        customer,
        billingMonth: cleanMonth,
        deliveries,
        payments,
        ledgerEntries,
        source,
      });

      if (calc.outcome === "skipped_no_rate") {
        summary.skippedNoRateCount += 1;
        continue;
      }
      if (calc.outcome === "skipped_no_deliveries") {
        summary.skippedNoDeliveriesCount += 1;
        continue;
      }
      if (calc.outcome === "skipped_duplicate" || !calc.bill) {
        summary.skippedDuplicateCount += 1;
        continue;
      }

      const saveOutcome = await adapter.saveBillIdempotent(calc.bill);
      if (saveOutcome === "duplicate") {
        summary.skippedDuplicateCount += 1;
      } else {
        summary.generatedCount += 1;
        summary.totalBilledAmount = roundMoney(summary.totalBilledAmount + calc.bill.totalAmount);
        summary.totalPayableAmount = roundMoney(summary.totalPayableAmount + calc.bill.finalPayableAmount);
        summary.totalCollectedAmount = roundMoney(summary.totalCollectedAmount + calc.bill.paidAmount);
        summary.totalRemainingAmount = roundMoney(summary.totalRemainingAmount + calc.bill.remainingAmount);
      }
    } catch (err: unknown) {
      summary.failedCount += 1;
      summary.errors.push({
        customerId: customer.uid,
        message: err instanceof Error ? err.message : String(err),
      });
    }
  }

  if (summary.failedCount > 0) {
    summary.status = summary.generatedCount > 0 || summary.skippedDuplicateCount > 0
      ? "partial_failure"
      : "failed";
  }

  await adapter.recordBillingRun(summary);
  return summary;
}

export function createFirestoreMonthlyBillingAdapter(db: Firestore): MonthlyBillingAdapter {
  return {
    async listCustomers(): Promise<BillingCustomerRecord[]> {
      const snap = await db.collection("customers").get();
      return snap.docs.map((doc) => ({
        uid: doc.id,
        ...(doc.data() as Omit<BillingCustomerRecord, "uid">),
      }));
    },

    async listDeliveriesForCustomer(customerId: string): Promise<BillingDeliveryRecord[]> {
      const snap = await db.collection("deliveries")
        .where("customerId", "==", customerId)
        .get();
      return snap.docs.map((doc) => ({
        id: doc.id,
        ...(doc.data() as Omit<BillingDeliveryRecord, "id">),
      }));
    },

    async listPaymentsForCustomer(customerId: string): Promise<BillingPaymentRecord[]> {
      const snap = await db.collection("payments")
        .where("customerId", "==", customerId)
        .get();
      return snap.docs.map((doc) => ({
        id: doc.id,
        ...(doc.data() as Omit<BillingPaymentRecord, "id">),
      }));
    },

    async listLedgerEntriesForCustomer(customerId: string): Promise<BillingLedgerEntryRecord[]> {
      const snap = await db.collection("ledgerEntries")
        .where("customerId", "==", customerId)
        .get();
      return snap.docs.map((doc) => ({
        id: doc.id,
        ...(doc.data() as Omit<BillingLedgerEntryRecord, "id">),
      }));
    },

    async saveBillIdempotent(bill: GeneratedMonthlyBillPayload): Promise<"created" | "duplicate"> {
      const billRef = db.collection("monthlyBills").doc(bill.id);
      const billLedgerRef = db.collection("ledgerEntries").doc(`bill_${bill.id}`);
      const advLedgerRef = db.collection("ledgerEntries").doc(`adv_${bill.id}`);

      return db.runTransaction(async (tx) => {
        const existingBill = await tx.get(billRef);
        if (existingBill.exists) {
          return "duplicate";
        }
        const existingBillLedger = await tx.get(billLedgerRef);

        tx.set(billRef, {
          customerId: bill.customerId,
          customerName: bill.customerName,
          billingMonth: bill.billingMonth,
          totalBottles: bill.totalBottles,
          appliedRate: bill.appliedRate,
          totalAmount: bill.totalAmount,
          previousOutstandingBalance: bill.previousOutstandingBalance,
          verifiedPaymentsAmount: bill.verifiedPaymentsAmount,
          paidAmount: bill.paidAmount,
          adjustmentsAmount: bill.adjustmentsAmount,
          advanceAdjusted: bill.advanceAdjusted,
          finalPayableAmount: bill.finalPayableAmount,
          remainingAmount: bill.remainingAmount,
          billReferenceId: bill.billReferenceId,
          dueDate: bill.dueDate,
          generationSource: bill.generationSource,
          status: bill.status,
          generatedAt: FieldValue.serverTimestamp(),
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });

        if (!existingBillLedger.exists && bill.totalAmount > 0) {
          tx.set(billLedgerRef, {
            customerId: bill.customerId,
            entryType: "monthly_bill",
            amount: bill.totalAmount,
            description: `Monthly bill ${bill.billingMonth} (${bill.totalBottles} × PKR ${bill.appliedRate})`,
            referenceId: bill.id,
            status: "posted",
            createdBy: bill.generationSource === "scheduled" ? "system_monthly_billing" : "owner_manual_retry",
            billingMonth: bill.billingMonth,
            createdAt: FieldValue.serverTimestamp(),
          });
        }

        if (bill.advanceAdjusted > 0) {
          const existingAdv = await tx.get(advLedgerRef);
          if (!existingAdv.exists) {
            tx.set(advLedgerRef, {
              customerId: bill.customerId,
              entryType: "advance_adjustment",
              amount: bill.advanceAdjusted,
              description: `Advance balance applied to ${bill.billingMonth} bill`,
              referenceId: `adv_${bill.id}`,
              status: "posted",
              createdBy: bill.generationSource === "scheduled" ? "system_monthly_billing" : "owner_manual_retry",
              billingMonth: bill.billingMonth,
              createdAt: FieldValue.serverTimestamp(),
            });
          }
        }

        return "created";
      });
    },

    async recordBillingRun(summary: BillingRunSummary): Promise<void> {
      const runRef = db.collection("billingRuns").doc(summary.billingMonth);
      await runRef.set({
        ...summary,
        errors: summary.errors.slice(0, 50),
        lastRunAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      }, { merge: true });
    },
  };
}
