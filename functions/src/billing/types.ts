export type BillingGenerationSource = "scheduled" | "manual_retry" | "manual";

export interface BillingCustomerRecord {
  uid: string;
  fullName?: string;
  email?: string;
  bottleRate?: number;
  accountStatus?: string;
  paymentPlan?: string;
}

export interface BillingDeliveryRecord {
  id: string;
  customerId: string;
  bottlesDelivered?: number;
  status?: string;
  deliveryDate?: string | null;
  deliveredAt?: unknown;
  createdAt?: unknown;
}

export interface BillingPaymentRecord {
  id: string;
  customerId: string;
  amount?: number;
  method?: string;
  status?: string;
  referenceId?: string | null;
  billingMonth?: string | null;
  paymentDate?: string | null;
  createdAt?: unknown;
}

export interface BillingLedgerEntryRecord {
  id: string;
  customerId: string;
  entryType?: string;
  amount?: number;
  status?: string;
  referenceId?: string | null;
  billingMonth?: string | null;
  createdAt?: unknown;
}

export interface GeneratedMonthlyBillPayload {
  id: string;
  customerId: string;
  customerName: string;
  billingMonth: string;
  totalBottles: number;
  appliedRate: number;
  totalAmount: number;
  previousOutstandingBalance: number;
  verifiedPaymentsAmount: number;
  paidAmount: number;
  adjustmentsAmount: number;
  advanceAdjusted: number;
  finalPayableAmount: number;
  remainingAmount: number;
  billReferenceId: string;
  dueDate: string;
  generationSource: BillingGenerationSource;
  status: "issued" | "paid";
}

export interface CustomerBillingCalculationResult {
  outcome: "generated" | "skipped_no_rate" | "skipped_no_deliveries" | "skipped_duplicate";
  bill?: GeneratedMonthlyBillPayload;
  reason?: string;
}

export interface BillingRunError {
  customerId: string;
  message: string;
}

export interface BillingRunSummary {
  billingMonth: string;
  source: BillingGenerationSource;
  triggeredBy: string;
  eligibleCount: number;
  generatedCount: number;
  skippedDuplicateCount: number;
  skippedNoRateCount: number;
  skippedNoDeliveriesCount: number;
  failedCount: number;
  totalBilledAmount: number;
  totalPayableAmount: number;
  totalCollectedAmount: number;
  totalRemainingAmount: number;
  status: "completed" | "partial_failure" | "failed";
  errors: BillingRunError[];
}

export interface MonthlyBillingAdapter {
  listCustomers(): Promise<BillingCustomerRecord[]>;
  listDeliveriesForCustomer(customerId: string): Promise<BillingDeliveryRecord[]>;
  listPaymentsForCustomer(customerId: string): Promise<BillingPaymentRecord[]>;
  listLedgerEntriesForCustomer(customerId: string): Promise<BillingLedgerEntryRecord[]>;
  saveBillIdempotent(bill: GeneratedMonthlyBillPayload): Promise<"created" | "duplicate">;
  recordBillingRun(summary: BillingRunSummary): Promise<void>;
}
