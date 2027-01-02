"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.sanitizeId = sanitizeId;
exports.createFirestoreNotificationAdapter = createFirestoreNotificationAdapter;
exports.dispatchNotifications = dispatchNotifications;
const firestore_1 = require("firebase-admin/firestore");
const INVALID_TOKEN_CODES = new Set([
    "messaging/registration-token-not-registered",
    "messaging/invalid-registration-token",
    "messaging/invalid-argument",
]);
function sanitizeId(raw) {
    const cleaned = raw.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 120);
    return cleaned.length > 0 ? cleaned : "evt";
}
function createFirestoreNotificationAdapter(db, messaging) {
    return {
        async claimIdempotency(eventKey, metadata) {
            const ref = db.collection("notificationEvents").doc(sanitizeId(eventKey));
            return db.runTransaction(async (tx) => {
                const snap = await tx.get(ref);
                if (snap.exists) {
                    return false;
                }
                tx.set(ref, {
                    ...metadata,
                    eventKey: sanitizeId(eventKey),
                    processedAt: firestore_1.FieldValue.serverTimestamp(),
                });
                return true;
            });
        },
        async createNotificationDoc(docId, payload) {
            await db
                .collection("notifications")
                .doc(sanitizeId(docId))
                .set({
                ...payload,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: false });
        },
        async getActiveTokens(uid) {
            const snap = await db
                .collection("users")
                .doc(uid)
                .collection("fcmTokens")
                .where("active", "==", true)
                .get();
            const tokens = [];
            for (const doc of snap.docs) {
                const data = doc.data();
                const token = typeof data.token === "string" ? data.token.trim() : "";
                if (token.length > 0) {
                    tokens.push({
                        deviceId: doc.id,
                        token,
                        active: data.active === true,
                    });
                }
            }
            return tokens;
        },
        async deactivateOrDeleteToken(uid, deviceId) {
            await db
                .collection("users")
                .doc(uid)
                .collection("fcmTokens")
                .doc(deviceId)
                .delete();
        },
        async getActiveOwnerAdminUids() {
            const uids = new Set();
            const adminsSnap = await db
                .collection("admins")
                .where("accountStatus", "==", "active")
                .get();
            for (const doc of adminsSnap.docs) {
                const data = doc.data();
                const role = String(data.role || "").toLowerCase();
                if (role === "owner" || role === "admin") {
                    uids.add(doc.id);
                }
            }
            const usersSnap = await db
                .collection("users")
                .where("role", "in", ["owner", "admin"])
                .get();
            for (const doc of usersSnap.docs) {
                const data = doc.data();
                if (String(data.accountStatus || "").toLowerCase() === "active") {
                    uids.add(doc.id);
                }
            }
            return Array.from(uids);
        },
        async getActiveCustomerUids() {
            const uids = new Set();
            const snap = await db
                .collection("customers")
                .where("accountStatus", "==", "active")
                .get();
            for (const doc of snap.docs) {
                uids.add(doc.id);
            }
            return Array.from(uids);
        },
        async getActiveRiderUids() {
            const uids = new Set();
            const snap = await db
                .collection("riders")
                .where("accountStatus", "==", "active")
                .get();
            for (const doc of snap.docs) {
                uids.add(doc.id);
            }
            return Array.from(uids);
        },
        async getUnpaidMonthlyBills() {
            const snap = await db
                .collection("monthlyBills")
                .where("status", "in", ["issued", "overdue"])
                .get();
            return snap.docs.map((doc) => ({
                id: doc.id,
                data: doc.data(),
            }));
        },
        async getDocument(collection, id) {
            if (!id)
                return null;
            const snap = await db.collection(collection).doc(id).get();
            return snap.exists ? snap.data() : null;
        },
        async sendMulticast(tokens, notification, data, channelId, highPriority) {
            if (tokens.length === 0)
                return [];
            const MAX_FCM_MULTICAST = 500;
            const results = [];
            for (let offset = 0; offset < tokens.length; offset += MAX_FCM_MULTICAST) {
                const chunk = tokens.slice(offset, offset + MAX_FCM_MULTICAST);
                const response = await messaging.sendEachForMulticast({
                    tokens: chunk,
                    notification,
                    data,
                    android: {
                        priority: highPriority ? "high" : "normal",
                        notification: {
                            channelId,
                            title: notification.title,
                            body: notification.body,
                            sound: "default",
                            clickAction: "OPEN_AQUAFLOW_NOTIFICATION",
                            priority: highPriority ? "high" : "default",
                        },
                    },
                });
                for (let i = 0; i < response.responses.length; i++) {
                    const res = response.responses[i];
                    results.push({
                        token: chunk[i],
                        success: res.success,
                        errorCode: res.error?.code,
                    });
                }
            }
            return results;
        },
    };
}
async function dispatchNotifications(adapter, input) {
    const uniqueUids = Array.from(new Set(input.recipientUids
        .map((u) => u.trim())
        .filter((u) => u.length > 0)));
    if (uniqueUids.length === 0) {
        return {
            skippedDuplicate: false,
            recipientCount: 0,
            createdNotifications: 0,
            sentPushCount: 0,
            cleanedTokenCount: 0,
        };
    }
    const safeEventKey = sanitizeId(input.eventKey);
    const claimed = await adapter.claimIdempotency(safeEventKey, {
        category: input.category,
        eventType: input.eventType,
        relatedId: input.relatedId,
        relatedCollection: input.relatedCollection,
        targetRole: input.targetRole,
        recipientCount: uniqueUids.length,
    });
    if (!claimed) {
        return {
            skippedDuplicate: true,
            recipientCount: uniqueUids.length,
            createdNotifications: 0,
            sentPushCount: 0,
            cleanedTokenCount: 0,
        };
    }
    let createdNotifications = 0;
    let sentPushCount = 0;
    let cleanedTokenCount = 0;
    const title = input.title.slice(0, 120);
    const body = input.body.slice(0, 500);
    for (const uid of uniqueUids) {
        const notificationId = sanitizeId(`${safeEventKey}_${uid}`);
        const dataMap = {
            notificationId,
            recipientUid: uid,
            category: input.category,
            eventType: input.eventType,
            relatedId: input.relatedId,
            relatedCollection: input.relatedCollection,
            targetRole: input.targetRole,
            targetTab: input.targetTab,
            title,
            body,
            ...(input.extraData || {}),
        };
        try {
            await adapter.createNotificationDoc(notificationId, {
                userId: uid,
                recipientUid: uid,
                title,
                body,
                category: input.category,
                eventType: input.eventType,
                relatedId: input.relatedId,
                relatedCollection: input.relatedCollection,
                targetRole: input.targetRole,
                targetTab: input.targetTab,
                data: dataMap,
                readFlag: false,
            });
            createdNotifications += 1;
            const tokenRecords = await adapter.getActiveTokens(uid);
            if (tokenRecords.length === 0)
                continue;
            const tokenStrings = tokenRecords.map((r) => r.token);
            const sendResults = await adapter.sendMulticast(tokenStrings, { title, body }, dataMap, input.androidChannelId, input.highPriority !== false);
            for (let i = 0; i < sendResults.length; i++) {
                const result = sendResults[i];
                if (result.success) {
                    sentPushCount += 1;
                }
                else if (result.errorCode && INVALID_TOKEN_CODES.has(result.errorCode)) {
                    const record = tokenRecords[i];
                    if (record) {
                        await adapter.deactivateOrDeleteToken(uid, record.deviceId);
                        cleanedTokenCount += 1;
                    }
                }
            }
        }
        catch (err) {
            console.error(`Notification dispatch failed for event=${safeEventKey}, uid=${uid}`, err);
        }
    }
    return {
        skippedDuplicate: false,
        recipientCount: uniqueUids.length,
        createdNotifications,
        sentPushCount,
        cleanedTokenCount,
    };
}
//# sourceMappingURL=service.js.map