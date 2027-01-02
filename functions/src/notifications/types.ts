export type AppRole = "customer" | "rider" | "owner";

export type NotificationCategory =
  | "complaints"
  | "urgent_requests"
  | "orders"
  | "deliveries"
  | "payments"
  | "customers"
  | "riders"
  | "account"
  | "handover"
  | "announcements";

export interface NotificationDispatchInput {
  eventKey: string;
  recipientUids: string[];
  title: string;
  body: string;
  category: NotificationCategory;
  eventType: string;
  relatedId: string;
  relatedCollection: string;
  targetRole: AppRole;
  targetTab: string;
  androidChannelId: string;
  highPriority?: boolean;
  extraData?: Record<string, string>;
}

export interface DispatchResult {
  skippedDuplicate: boolean;
  recipientCount: number;
  createdNotifications: number;
  sentPushCount: number;
  cleanedTokenCount: number;
}

export interface TokenRecord {
  deviceId: string;
  token: string;
  active: boolean;
}

export interface NotificationStorageAdapter {
  claimIdempotency(eventKey: string, metadata: Record<string, unknown>): Promise<boolean>;
  createNotificationDoc(
    docId: string,
    payload: Record<string, unknown>,
  ): Promise<void>;
  getActiveTokens(uid: string): Promise<TokenRecord[]>;
  deactivateOrDeleteToken(uid: string, deviceId: string): Promise<void>;
  getActiveOwnerAdminUids(): Promise<string[]>;
  getDocument(collection: string, id: string): Promise<Record<string, unknown> | null>;
  sendMulticast(
    tokens: string[],
    notification: { title: string; body: string },
    data: Record<string, string>,
    channelId: string,
    highPriority: boolean,
  ): Promise<Array<{ token: string; success: boolean; errorCode?: string }>>;
}
