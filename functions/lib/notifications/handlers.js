"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.handleComplaintCreated = handleComplaintCreated;
exports.handleComplaintUpdated = handleComplaintUpdated;
exports.handleUrgentRequestCreated = handleUrgentRequestCreated;
exports.handleUrgentRequestUpdated = handleUrgentRequestUpdated;
exports.handleOrderCreated = handleOrderCreated;
exports.handleOrderUpdated = handleOrderUpdated;
exports.handleDeliveryCreated = handleDeliveryCreated;
exports.handleDeliveryUpdated = handleDeliveryUpdated;
exports.handlePaymentSubmissionCreated = handlePaymentSubmissionCreated;
exports.handlePaymentSubmissionUpdated = handlePaymentSubmissionUpdated;
exports.handlePaymentCreated = handlePaymentCreated;
exports.handleMonthlyBillChanged = handleMonthlyBillChanged;
exports.handleRiderUpdated = handleRiderUpdated;
exports.handleCustomerCreated = handleCustomerCreated;
exports.handleCustomerUpdated = handleCustomerUpdated;
exports.handleRiderAssignmentChanged = handleRiderAssignmentChanged;
exports.handleCashHandoverChanged = handleCashHandoverChanged;
exports.handleCashCollectionCreated = handleCashCollectionCreated;
exports.handleCashCollectionUpdated = handleCashCollectionUpdated;
exports.handleDailyStockRecordWritten = handleDailyStockRecordWritten;
exports.handleAnnouncementCreated = handleAnnouncementCreated;
exports.handleSendOutstandingPaymentReminders = handleSendOutstandingPaymentReminders;
const service_1 = require("./service");
function str(data, key, fallback = "") {
    if (!data)
        return fallback;
    const val = data[key];
    return typeof val === "string" ? val.trim() : fallback;
}
function num(data, key, fallback = 0) {
    if (!data)
        return fallback;
    const val = data[key];
    return typeof val === "number" && Number.isFinite(val) ? val : fallback;
}
function timestampToken(data) {
    if (!data)
        return String(Date.now());
    const raw = data.updatedAt ?? data.createdAt;
    if (raw && typeof raw.toMillis === "function") {
        return String(raw.toMillis());
    }
    if (raw && typeof raw.seconds === "number") {
        return String(raw.seconds);
    }
    return "t0";
}
function formatReadableStatus(raw) {
    return raw
        .split("_")
        .filter((p) => p.length > 0)
        .map((p) => p.charAt(0).toUpperCase() + p.slice(1).toLowerCase())
        .join(" ");
}
function formatPkr(amount) {
    return Number.isInteger(amount) ? `Rs. ${amount}` : `Rs. ${amount.toFixed(0)}`;
}
async function resolveCustomerLabel(adapter, customerId, fallback = "Customer") {
    const doc = await adapter.getDocument("customers", customerId);
    const name = str(doc ?? undefined, "fullName") || fallback;
    const area = str(doc ?? undefined, "area");
    const address = str(doc ?? undefined, "address");
    return { name, area, address };
}
async function handleComplaintCreated(adapter, complaintId, data) {
    if (!data)
        return null;
    const customerId = str(data, "customerId");
    const category = str(data, "category", "General");
    const message = str(data, "message");
    const ownerIds = await adapter.getActiveOwnerAdminUids();
    const customer = await resolveCustomerLabel(adapter, customerId);
    const isQuality = /quality|taste|odor|seal|dirty|bottle|damage|leak/i.test(category) ||
        /quality|taste|odor|dirty|seal|leak/i.test(message);
    const preview = message.length > 110 ? `${message.slice(0, 107)}...` : message;
    const title = isQuality
        ? `Quality/Bottle Alert: ${category}`
        : `New Complaint: ${category}`;
    const body = `${customer.name}${customer.area ? ` (${customer.area})` : ""} reported ${category}: ${preview || "Please review in console."}`;
    return (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `complaint_created_${complaintId}`,
        recipientUids: ownerIds,
        title,
        body,
        category: "complaints",
        eventType: "complaint_created",
        relatedId: complaintId,
        relatedCollection: "complaints",
        targetRole: "owner",
        targetTab: "complaints",
        androidChannelId: isQuality ? "aquaflow_alerts" : "aquaflow_complaints",
        highPriority: true,
        extraData: {
            complaintId,
            customerId,
            customerName: customer.name,
            complaintCategory: category,
        },
    });
}
async function handleComplaintUpdated(adapter, complaintId, before, after) {
    if (!after)
        return null;
    const prevStatus = str(before, "status");
    const nextStatus = str(after, "status");
    const prevNote = str(before, "resolutionNote");
    const nextNote = str(after, "resolutionNote");
    if (prevStatus === nextStatus && prevNote === nextNote) {
        return null;
    }
    const customerId = str(after, "customerId");
    if (!customerId)
        return null;
    const category = str(after, "category", "Support");
    const statusLabel = formatReadableStatus(nextStatus);
    const title = `Complaint ${statusLabel}: ${category}`;
    const notePart = nextNote ? ` Note: ${nextNote}` : "";
    const body = `Your ${category.toLowerCase()} complaint is now ${statusLabel}.${notePart}`;
    return (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `complaint_updated_${complaintId}_${nextStatus}_${timestampToken(after)}`,
        recipientUids: [customerId],
        title,
        body,
        category: "complaints",
        eventType: "complaint_updated",
        relatedId: complaintId,
        relatedCollection: "complaints",
        targetRole: "customer",
        targetTab: "history",
        androidChannelId: "aquaflow_complaints",
        highPriority: true,
        extraData: {
            complaintId,
            status: nextStatus,
            resolutionNote: nextNote,
        },
    });
}
async function handleUrgentRequestCreated(adapter, requestId, data) {
    if (!data)
        return null;
    const customerId = str(data, "customerId");
    const qty = num(data, "bottleQuantity", 1);
    const reason = str(data, "reason");
    const customer = await resolveCustomerLabel(adapter, customerId);
    const ownerIds = await adapter.getActiveOwnerAdminUids();
    const locationBits = [customer.area, customer.address].filter((s) => s.length > 0).join(" · ");
    const title = `Urgent Water Request (${qty} Bottles)`;
    const body = `${customer.name}${locationBits ? ` — ${locationBits}` : ""}${reason ? ` | ${reason}` : ""}`;
    return (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `urgent_created_${requestId}`,
        recipientUids: ownerIds,
        title,
        body,
        category: "urgent_requests",
        eventType: "urgent_request_created",
        relatedId: requestId,
        relatedCollection: "urgentRequests",
        targetRole: "owner",
        targetTab: "complaints",
        androidChannelId: "aquaflow_urgent",
        highPriority: true,
        extraData: {
            requestId,
            customerId,
            customerName: customer.name,
            area: customer.area,
            address: customer.address,
            bottleQuantity: String(qty),
        },
    });
}
async function handleUrgentRequestUpdated(adapter, requestId, before, after) {
    if (!after)
        return [];
    const results = [];
    const beforeRiderId = str(before, "riderId");
    const afterRiderId = str(after, "riderId");
    const beforeStatus = str(before, "status");
    const afterStatus = str(after, "status");
    const customerId = str(after, "customerId");
    const qty = num(after, "bottleQuantity", 1);
    const reason = str(after, "reason");
    const tsKey = timestampToken(after);
    if (afterRiderId && afterRiderId !== beforeRiderId) {
        const customer = await resolveCustomerLabel(adapter, customerId);
        const locationBits = [customer.area, customer.address].filter((s) => s.length > 0).join(" · ");
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `urgent_rider_assigned_${requestId}_${afterRiderId}_${tsKey}`,
            recipientUids: [afterRiderId],
            title: `Urgent Delivery Assigned (${qty} Bottles)`,
            body: `Deliver ${qty} urgent bottles to ${customer.name}${locationBits ? ` (${locationBits})` : ""}${reason ? `. Note: ${reason}` : ""}`,
            category: "urgent_requests",
            eventType: "urgent_rider_assigned",
            relatedId: requestId,
            relatedCollection: "urgentRequests",
            targetRole: "rider",
            targetTab: "deliveries",
            androidChannelId: "aquaflow_urgent",
            highPriority: true,
            extraData: {
                requestId,
                customerId,
                bottleQuantity: String(qty),
            },
        }));
        if (customerId) {
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `urgent_customer_assigned_${requestId}_${afterRiderId}_${tsKey}`,
                recipientUids: [customerId],
                title: "Urgent Request Accepted & Rider Assigned",
                body: `Your urgent request for ${qty} bottles has been accepted and assigned to a delivery rider.`,
                category: "urgent_requests",
                eventType: "urgent_request_accepted",
                relatedId: requestId,
                relatedCollection: "urgentRequests",
                targetRole: "customer",
                targetTab: "urgent",
                androidChannelId: "aquaflow_urgent",
                highPriority: true,
                extraData: {
                    requestId,
                    status: afterStatus,
                },
            }));
        }
        return results;
    }
    if (afterStatus !== beforeStatus && customerId) {
        const label = formatReadableStatus(afterStatus);
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `urgent_status_${requestId}_${afterStatus}_${tsKey}`,
            recipientUids: [customerId],
            title: `Urgent Water Request: ${label}`,
            body: `Your urgent request for ${qty} bottles is now ${label}.`,
            category: "urgent_requests",
            eventType: `urgent_request_${afterStatus}`,
            relatedId: requestId,
            relatedCollection: "urgentRequests",
            targetRole: "customer",
            targetTab: "urgent",
            androidChannelId: "aquaflow_urgent",
            highPriority: true,
            extraData: {
                requestId,
                status: afterStatus,
            },
        }));
        if (afterStatus === "fulfilled" || afterStatus === "rejected") {
            const ownerIds = await adapter.getActiveOwnerAdminUids();
            const customer = await resolveCustomerLabel(adapter, customerId);
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `urgent_owner_status_${requestId}_${afterStatus}_${tsKey}`,
                recipientUids: ownerIds,
                title: `Urgent Request ${label}`,
                body: `${customer.name}'s urgent request (${qty} bottles) was marked ${label}.`,
                category: "urgent_requests",
                eventType: `urgent_request_owner_${afterStatus}`,
                relatedId: requestId,
                relatedCollection: "urgentRequests",
                targetRole: "owner",
                targetTab: "complaints",
                androidChannelId: "aquaflow_urgent",
                highPriority: false,
            }));
        }
    }
    return results;
}
async function handleOrderCreated(adapter, orderId, data) {
    if (!data)
        return [];
    const results = [];
    const customerId = str(data, "customerId");
    const riderId = str(data, "riderId");
    const qty = num(data, "bottleQuantity", 1);
    const slot = str(data, "timeSlot", "Scheduled slot");
    const customerName = str(data, "customerDisplayName") || "Customer";
    const area = str(data, "deliveryArea");
    if (customerId) {
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `order_created_customer_${orderId}`,
            recipientUids: [customerId],
            title: "Water Order Received",
            body: `Your order for ${qty} bottle(s) (${slot}) has been placed.`,
            category: "orders",
            eventType: "order_created",
            relatedId: orderId,
            relatedCollection: "orders",
            targetRole: "customer",
            targetTab: "orders",
            androidChannelId: "aquaflow_orders",
            highPriority: true,
        }));
    }
    const ownerIds = await adapter.getActiveOwnerAdminUids();
    results.push(await (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `order_created_owner_${orderId}`,
        recipientUids: ownerIds,
        title: `New Order (${qty} Bottles)`,
        body: `${customerName}${area ? ` · ${area}` : ""} requested ${qty} bottles (${slot}).`,
        category: "orders",
        eventType: "order_created_owner",
        relatedId: orderId,
        relatedCollection: "orders",
        targetRole: "owner",
        targetTab: "orders",
        androidChannelId: "aquaflow_orders",
        highPriority: true,
    }));
    if (riderId) {
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `order_created_rider_${orderId}_${riderId}`,
            recipientUids: [riderId],
            title: `New Assigned Order (${qty} Bottles)`,
            body: `${customerName}${area ? ` (${area})` : ""} · ${slot}.`,
            category: "orders",
            eventType: "order_assigned_rider",
            relatedId: orderId,
            relatedCollection: "orders",
            targetRole: "rider",
            targetTab: "deliveries",
            androidChannelId: "aquaflow_deliveries",
            highPriority: true,
        }));
    }
    return results;
}
async function handleOrderUpdated(adapter, orderId, before, after) {
    if (!after)
        return [];
    const results = [];
    const beforeRiderId = str(before, "riderId");
    const afterRiderId = str(after, "riderId");
    const beforeStatus = str(before, "status");
    const afterStatus = str(after, "status");
    const beforeNotes = str(before, "notes");
    const afterNotes = str(after, "notes");
    const customerId = str(after, "customerId");
    const customerName = str(after, "customerDisplayName") || "Customer";
    const area = str(after, "deliveryArea");
    const deliveryAddress = str(after, "deliveryAddress");
    const qty = num(after, "bottleQuantity", 1);
    const shortRef = orderId.slice(0, 8).toUpperCase();
    const deterministicDeliveryId = `del_${orderId}`;
    const tsKey = timestampToken(after);
    if (afterRiderId && afterRiderId !== beforeRiderId) {
        // Strictly NO financial info (rates, balances, bill totals) in push notification payload
        const isReassign = Boolean(beforeRiderId);
        const locationPart = deliveryAddress || area;
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `order_rider_assigned_${orderId}_${afterRiderId}_${tsKey}`,
            recipientUids: [afterRiderId],
            title: isReassign
                ? `Order Reassigned #${shortRef} (${qty} Bottles)`
                : `New Delivery #${shortRef} (${qty} Bottles)`,
            body: `${customerName}${locationPart ? ` · ${locationPart}` : ""} · ${qty} bottle(s).`,
            category: "orders",
            eventType: isReassign ? "order_reassigned_rider" : "order_assigned_rider",
            relatedId: deterministicDeliveryId,
            relatedCollection: "deliveries",
            targetRole: "rider",
            targetTab: "deliveries",
            androidChannelId: "aquaflow_deliveries",
            highPriority: true,
            extraData: {
                orderId,
                deliveryId: deterministicDeliveryId,
                bottleQuantity: String(qty),
                deliveryAddress: locationPart,
            },
        }));
        if (beforeRiderId) {
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `order_rider_removed_${orderId}_${beforeRiderId}_${tsKey}`,
                recipientUids: [beforeRiderId],
                title: `Delivery Reassigned (#${shortRef})`,
                body: `Order #${shortRef} (${qty} bottle(s)) has been removed from your route.`,
                category: "orders",
                eventType: "order_reassigned_away",
                relatedId: orderId,
                relatedCollection: "orders",
                targetRole: "rider",
                targetTab: "deliveries",
                androidChannelId: "aquaflow_deliveries",
                highPriority: true,
            }));
        }
    }
    else if (beforeRiderId && !afterRiderId) {
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `order_rider_unassigned_${orderId}_${beforeRiderId}_${tsKey}`,
            recipientUids: [beforeRiderId],
            title: `Assignment Removed (#${shortRef})`,
            body: `Order #${shortRef} (${qty} bottle(s)) was unassigned from your route.`,
            category: "orders",
            eventType: "order_unassigned_rider",
            relatedId: orderId,
            relatedCollection: "orders",
            targetRole: "rider",
            targetTab: "deliveries",
            androidChannelId: "aquaflow_deliveries",
            highPriority: true,
        }));
    }
    else if (afterRiderId && afterNotes !== beforeNotes) {
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `order_instructions_${orderId}_${tsKey}`,
            recipientUids: [afterRiderId],
            title: `Delivery Note Updated (#${shortRef})`,
            body: `${customerName}: ${afterNotes || "Instructions cleared."}`,
            category: "orders",
            eventType: "order_note_updated",
            relatedId: deterministicDeliveryId,
            relatedCollection: "deliveries",
            targetRole: "rider",
            targetTab: "deliveries",
            androidChannelId: "aquaflow_deliveries",
            highPriority: false,
            extraData: {
                orderId,
                deliveryId: deterministicDeliveryId,
            },
        }));
    }
    if (afterStatus !== beforeStatus) {
        const label = formatReadableStatus(afterStatus);
        if (customerId) {
            const title = afterStatus === "confirmed" ? `Order Confirmed (#${shortRef})` : `Order ${label}`;
            const body = afterStatus === "confirmed"
                ? `Your order #${shortRef} for ${qty} bottle(s) has been confirmed and will be assigned to a rider shortly.`
                : `Your order #${shortRef} for ${qty} bottle(s) is now ${label}.`;
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `order_status_${orderId}_${afterStatus}_${tsKey}`,
                recipientUids: [customerId],
                title,
                body,
                category: "orders",
                eventType: `order_${afterStatus}`,
                relatedId: orderId,
                relatedCollection: "orders",
                targetRole: "customer",
                targetTab: "orders",
                androidChannelId: "aquaflow_orders",
                highPriority: true,
            }));
        }
        if (afterStatus === "cancelled") {
            if (afterRiderId) {
                results.push(await (0, service_1.dispatchNotifications)(adapter, {
                    eventKey: `order_cancelled_rider_${orderId}_${tsKey}`,
                    recipientUids: [afterRiderId],
                    title: "Assigned Order Cancelled",
                    body: `Order for ${customerName} (${qty} bottles) was cancelled.`,
                    category: "orders",
                    eventType: "order_cancelled_rider",
                    relatedId: orderId,
                    relatedCollection: "orders",
                    targetRole: "rider",
                    targetTab: "deliveries",
                    androidChannelId: "aquaflow_deliveries",
                    highPriority: true,
                }));
            }
            const ownerIds = await adapter.getActiveOwnerAdminUids();
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `order_cancelled_owner_${orderId}_${tsKey}`,
                recipientUids: ownerIds,
                title: "Order Cancelled",
                body: `${customerName}'s order (${qty} bottles) was cancelled.`,
                category: "orders",
                eventType: "order_cancelled_owner",
                relatedId: orderId,
                relatedCollection: "orders",
                targetRole: "owner",
                targetTab: "orders",
                androidChannelId: "aquaflow_orders",
                highPriority: false,
            }));
        }
    }
    return results;
}
async function handleDeliveryCreated(adapter, deliveryId, data) {
    if (!data)
        return null;
    const riderId = str(data, "riderId");
    if (!riderId)
        return null;
    const customerName = str(data, "customerDisplayName") || "Customer";
    const area = str(data, "deliveryArea");
    const qty = num(data, "requestedQuantity", num(data, "bottlesDelivered", 1));
    const slot = str(data, "timeSlot");
    return (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `delivery_created_${deliveryId}_${riderId}`,
        recipientUids: [riderId],
        title: `New Delivery Stop (${qty} Bottles)`,
        body: `${customerName}${area ? ` · ${area}` : ""}${slot ? ` · ${slot}` : ""}.`,
        category: "deliveries",
        eventType: "delivery_assigned",
        relatedId: deliveryId,
        relatedCollection: "deliveries",
        targetRole: "rider",
        targetTab: "deliveries",
        androidChannelId: "aquaflow_deliveries",
        highPriority: true,
    });
}
async function handleDeliveryUpdated(adapter, deliveryId, before, after) {
    if (!after)
        return [];
    const results = [];
    const beforeRiderId = str(before, "riderId");
    const afterRiderId = str(after, "riderId");
    const beforeStatus = str(before, "status");
    const afterStatus = str(after, "status");
    const customerId = str(after, "customerId");
    const customerName = str(after, "customerDisplayName") || "Customer";
    const deliveredCount = num(after, "bottlesDelivered", 0);
    const empties = num(after, "emptiesCollected", 0);
    const failedReason = str(after, "failedReason");
    const tsKey = timestampToken(after);
    if (afterRiderId && afterRiderId !== beforeRiderId) {
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `delivery_reassigned_${deliveryId}_${afterRiderId}_${tsKey}`,
            recipientUids: [afterRiderId],
            title: "Delivery Stop Assigned",
            body: `Stop for ${customerName} has been assigned to your route.`,
            category: "deliveries",
            eventType: "delivery_reassigned",
            relatedId: deliveryId,
            relatedCollection: "deliveries",
            targetRole: "rider",
            targetTab: "deliveries",
            androidChannelId: "aquaflow_deliveries",
            highPriority: true,
        }));
        if (beforeRiderId) {
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `delivery_reassigned_away_${deliveryId}_${beforeRiderId}_${tsKey}`,
                recipientUids: [beforeRiderId],
                title: "Delivery Stop Reassigned",
                body: `Delivery stop for ${customerName} has been removed from your route.`,
                category: "deliveries",
                eventType: "delivery_reassigned_away",
                relatedId: deliveryId,
                relatedCollection: "deliveries",
                targetRole: "rider",
                targetTab: "deliveries",
                androidChannelId: "aquaflow_deliveries",
                highPriority: true,
            }));
        }
    }
    else if (beforeRiderId && !afterRiderId) {
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `delivery_unassigned_${deliveryId}_${beforeRiderId}_${tsKey}`,
            recipientUids: [beforeRiderId],
            title: "Delivery Stop Removed",
            body: `Delivery stop for ${customerName} was unassigned from your route.`,
            category: "deliveries",
            eventType: "delivery_unassigned_rider",
            relatedId: deliveryId,
            relatedCollection: "deliveries",
            targetRole: "rider",
            targetTab: "deliveries",
            androidChannelId: "aquaflow_deliveries",
            highPriority: true,
        }));
    }
    if (afterStatus !== beforeStatus) {
        const orderId = str(after, "orderId");
        const shortRef = (orderId || deliveryId).slice(0, 8).toUpperCase();
        const completionTimeStr = new Date().toLocaleTimeString("en-US", {
            timeZone: "Asia/Karachi",
            hour: "2-digit",
            minute: "2-digit",
        });
        if (customerId && afterStatus !== "scheduled") {
            let title = "Delivery Update";
            let body = `Your delivery #${shortRef} status is now ${formatReadableStatus(afterStatus)}.`;
            if (afterStatus === "out_for_delivery") {
                title = `Rider Out for Delivery (#${shortRef})`;
                body = "Your 19L water bottle delivery is on the way.";
            }
            else if (afterStatus === "delivered") {
                title = `Order Delivered (#${shortRef})`;
                body = `Delivered ${deliveredCount} bottle(s) at ${completionTimeStr} (${empties} empty returned). Thank you!`;
            }
            else if (afterStatus === "partially_delivered") {
                title = `Partial Delivery Completed (#${shortRef})`;
                body = `Delivered ${deliveredCount} bottle(s) at ${completionTimeStr} (${empties} empty returned).`;
            }
            else if (afterStatus === "missed") {
                title = `Delivery Missed / Failed (#${shortRef})`;
                body = `Delivery could not be completed${failedReason ? `: ${failedReason}` : "."}`;
            }
            else if (afterStatus === "cancelled") {
                title = `Delivery Cancelled (#${shortRef})`;
                body = `Your delivery #${shortRef} has been cancelled.`;
            }
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `delivery_customer_${deliveryId}_${afterStatus}_${tsKey}`,
                recipientUids: [customerId],
                title,
                body,
                category: "deliveries",
                eventType: `delivery_${afterStatus}`,
                relatedId: deliveryId,
                relatedCollection: "deliveries",
                targetRole: "customer",
                targetTab: afterStatus === "out_for_delivery" ? "orders" : "history",
                androidChannelId: "aquaflow_deliveries",
                highPriority: true,
                extraData: {
                    deliveryId,
                    orderId,
                    bottlesDelivered: String(deliveredCount),
                    completedAt: completionTimeStr,
                },
            }));
        }
        if (afterStatus === "delivered" || afterStatus === "partially_delivered") {
            const ownerIds = await adapter.getActiveOwnerAdminUids();
            const isPartial = afterStatus === "partially_delivered";
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `delivery_completed_owner_${deliveryId}_${afterStatus}_${tsKey}`,
                recipientUids: ownerIds,
                title: isPartial ? `Partial Delivery (#${shortRef})` : `Delivery Completed (#${shortRef})`,
                body: `${customerName}: ${deliveredCount} bottle(s) delivered at ${completionTimeStr} (${empties} empty returned).`,
                category: "deliveries",
                eventType: `delivery_${afterStatus}_owner`,
                relatedId: deliveryId,
                relatedCollection: "deliveries",
                targetRole: "owner",
                targetTab: "deliveries",
                androidChannelId: "aquaflow_deliveries",
                highPriority: true,
                extraData: {
                    deliveryId,
                    orderId,
                    bottlesDelivered: String(deliveredCount),
                    completedAt: completionTimeStr,
                },
            }));
        }
        else if (afterStatus === "missed") {
            const ownerIds = await adapter.getActiveOwnerAdminUids();
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `delivery_missed_owner_${deliveryId}_${tsKey}`,
                recipientUids: ownerIds,
                title: `Delivery Missed / Failed (#${shortRef})`,
                body: `${customerName}'s delivery failed${failedReason ? ` (${failedReason})` : ""}.`,
                category: "deliveries",
                eventType: "delivery_missed_owner",
                relatedId: deliveryId,
                relatedCollection: "deliveries",
                targetRole: "owner",
                targetTab: "deliveries",
                androidChannelId: "aquaflow_alerts",
                highPriority: true,
            }));
        }
        else if (afterStatus === "cancelled" && afterRiderId) {
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `delivery_cancelled_rider_${deliveryId}_${tsKey}`,
                recipientUids: [afterRiderId],
                title: `Delivery Cancelled (#${shortRef})`,
                body: `Assigned stop for ${customerName} was cancelled.`,
                category: "deliveries",
                eventType: "delivery_cancelled_rider",
                relatedId: deliveryId,
                relatedCollection: "deliveries",
                targetRole: "rider",
                targetTab: "deliveries",
                androidChannelId: "aquaflow_deliveries",
                highPriority: true,
            }));
        }
    }
    return results;
}
async function handlePaymentSubmissionCreated(adapter, subId, data) {
    if (!data)
        return [];
    const results = [];
    const customerId = str(data, "customerId");
    const amount = num(data, "amount", 0);
    const method = formatReadableStatus(str(data, "method", "Digital"));
    const txRef = str(data, "transactionRef");
    if (customerId) {
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `paysub_created_customer_${subId}`,
            recipientUids: [customerId],
            title: "Payment Proof Submitted",
            body: `${method} payment of ${formatPkr(amount)} (Ref: ${txRef}) is awaiting owner verification.`,
            category: "payments",
            eventType: "payment_submitted",
            relatedId: subId,
            relatedCollection: "paymentSubmissions",
            targetRole: "customer",
            targetTab: "payments",
            androidChannelId: "aquaflow_payments",
            highPriority: false,
        }));
    }
    const ownerIds = await adapter.getActiveOwnerAdminUids();
    const customer = await resolveCustomerLabel(adapter, customerId);
    results.push(await (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `paysub_created_owner_${subId}`,
        recipientUids: ownerIds,
        title: `Payment Verification Needed (${formatPkr(amount)})`,
        body: `${customer.name} submitted ${method} proof ${formatPkr(amount)} (Ref: ${txRef}).`,
        category: "payments",
        eventType: "payment_verification_needed",
        relatedId: subId,
        relatedCollection: "paymentSubmissions",
        targetRole: "owner",
        targetTab: "approvals",
        androidChannelId: "aquaflow_payments",
        highPriority: true,
    }));
    return results;
}
async function handlePaymentSubmissionUpdated(adapter, subId, before, after) {
    if (!after)
        return null;
    const beforeStatus = str(before, "status");
    const afterStatus = str(after, "status");
    if (afterStatus === beforeStatus || afterStatus === "pending_verification") {
        return null;
    }
    const customerId = str(after, "customerId");
    if (!customerId)
        return null;
    const amount = num(after, "amount", 0);
    const method = formatReadableStatus(str(after, "method", "Digital"));
    const rejectionReason = str(after, "rejectionReason");
    const isVerified = afterStatus === "verified";
    const tsKey = timestampToken(after);
    return (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `paysub_status_${subId}_${afterStatus}_${tsKey}`,
        recipientUids: [customerId],
        title: isVerified ? "Payment Verified" : "Payment Proof Rejected",
        body: isVerified
            ? `Your ${method} payment of ${formatPkr(amount)} has been verified and credited.`
            : `Your ${method} submission of ${formatPkr(amount)} was rejected${rejectionReason ? `: ${rejectionReason}` : "."}`,
        category: "payments",
        eventType: isVerified ? "payment_verified" : "payment_rejected",
        relatedId: subId,
        relatedCollection: "paymentSubmissions",
        targetRole: "customer",
        targetTab: "payments",
        androidChannelId: "aquaflow_payments",
        highPriority: true,
    });
}
async function handlePaymentCreated(adapter, paymentId, data) {
    if (!data)
        return null;
    const method = str(data, "method");
    const status = str(data, "status");
    // Verified digital submissions already send "Payment Verified" via paymentSubmissions trigger.
    if (paymentId.startsWith("pay_") && status === "verified" && (method === "easypaisa" || method === "jazzcash")) {
        return null;
    }
    const customerId = str(data, "customerId");
    if (!customerId)
        return null;
    const amount = num(data, "amount", 0);
    return (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `payment_recorded_${paymentId}`,
        recipientUids: [customerId],
        title: "Payment Recorded",
        body: `${formatReadableStatus(method)} payment of ${formatPkr(amount)} has been recorded to your account.`,
        category: "payments",
        eventType: "payment_recorded",
        relatedId: paymentId,
        relatedCollection: "payments",
        targetRole: "customer",
        targetTab: "payments",
        androidChannelId: "aquaflow_payments",
        highPriority: false,
    });
}
async function handleMonthlyBillChanged(adapter, billId, before, after) {
    if (!after)
        return null;
    const beforeStatus = str(before, "status");
    const afterStatus = str(after, "status");
    if (afterStatus === "draft")
        return null;
    const customerId = str(after, "customerId");
    if (!customerId)
        return null;
    const month = str(after, "billingMonth", "Current Month");
    const totalAmount = num(after, "totalAmount", 0);
    const finalPayable = num(after, "finalPayableAmount", 0) > 0
        ? num(after, "finalPayableAmount", 0)
        : totalAmount;
    const prevPaid = num(before, "paidAmount", 0);
    const nextPaid = num(after, "paidAmount", 0);
    const remaining = num(after, "remainingAmount", finalPayable);
    const prevOutstanding = num(after, "previousOutstandingBalance", 0);
    const tsKey = timestampToken(after);
    // Detect partial payment received while bill stays issued/overdue
    if (before && beforeStatus === afterStatus) {
        if (nextPaid > prevPaid + 0.005) {
            const delta = nextPaid - prevPaid;
            return (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `bill_payment_${billId}_${Math.round(nextPaid * 100)}_${tsKey}`,
                recipientUids: [customerId],
                title: `Bill Payment Received (${month})`,
                body: `Received ${formatPkr(delta)} toward your ${month} bill. Remaining due: ${formatPkr(remaining)}.`,
                category: "payments",
                eventType: "bill_payment_received",
                relatedId: billId,
                relatedCollection: "monthlyBills",
                targetRole: "customer",
                targetTab: "payments",
                androidChannelId: "aquaflow_payments",
                highPriority: true,
            });
        }
        return null;
    }
    let title = `Monthly Bill Generated (${month})`;
    let body = prevOutstanding > 0
        ? `Your ${month} bill is ${formatPkr(finalPayable)} (incl. ${formatPkr(prevOutstanding)} prev. due). Remaining: ${formatPkr(remaining)}.`
        : `Your ${month} statement is ${formatPkr(finalPayable)} (Due: ${formatPkr(remaining)}).`;
    if (afterStatus === "paid") {
        title = `Monthly Bill Paid (${month})`;
        body = `Your ${month} bill of ${formatPkr(finalPayable)} is marked Paid.`;
    }
    else if (afterStatus === "overdue") {
        title = `Monthly Bill Overdue (${month})`;
        body = `Payment of ${formatPkr(remaining)} for ${month} is overdue. Please settle soon.`;
    }
    return (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `bill_${billId}_${afterStatus}_${tsKey}`,
        recipientUids: [customerId],
        title,
        body,
        category: "payments",
        eventType: `bill_${afterStatus}`,
        relatedId: billId,
        relatedCollection: "monthlyBills",
        targetRole: "customer",
        targetTab: "payments",
        androidChannelId: "aquaflow_payments",
        highPriority: true,
    });
}
async function handleRiderUpdated(adapter, riderId, before, after) {
    if (!after)
        return [];
    const results = [];
    const beforeAccount = str(before, "accountStatus");
    const afterAccount = str(after, "accountStatus");
    const beforeDuty = str(before, "dutyStatus");
    const afterDuty = str(after, "dutyStatus");
    const riderName = str(after, "fullName", "Rider");
    const area = str(after, "assignedArea");
    const tsKey = timestampToken(after);
    if (afterAccount && afterAccount !== beforeAccount) {
        const isActive = afterAccount === "active";
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `rider_account_${riderId}_${afterAccount}_${tsKey}`,
            recipientUids: [riderId],
            title: isActive ? "Rider Account Activated" : "Rider Account Updated",
            body: isActive
                ? "Your rider account is active. You can start duty and receive delivery stops."
                : `Your rider account status changed to ${formatReadableStatus(afterAccount)}. Contact the plant owner.`,
            category: "account",
            eventType: `rider_account_${afterAccount}`,
            relatedId: riderId,
            relatedCollection: "riders",
            targetRole: "rider",
            targetTab: "profile",
            androidChannelId: "aquaflow_alerts",
            highPriority: true,
        }));
    }
    if (afterDuty && afterDuty !== beforeDuty) {
        const ownerIds = await adapter.getActiveOwnerAdminUids();
        const onDuty = afterDuty === "on_duty";
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `rider_duty_${riderId}_${afterDuty}_${tsKey}`,
            recipientUids: ownerIds,
            title: onDuty ? `Rider Started Duty: ${riderName}` : `Rider Ended Duty: ${riderName}`,
            body: `${riderName}${area ? ` (${area})` : ""} is now ${onDuty ? "On Duty" : "Off Duty"}.`,
            category: "riders",
            eventType: `rider_duty_${afterDuty}`,
            relatedId: riderId,
            relatedCollection: "riders",
            targetRole: "owner",
            targetTab: "riders",
            androidChannelId: "aquaflow_alerts",
            highPriority: false,
        }));
    }
    return results;
}
async function handleCustomerCreated(adapter, customerId, data) {
    if (!data)
        return null;
    const fullName = str(data, "fullName", "New Customer");
    const area = str(data, "area");
    const ownerIds = await adapter.getActiveOwnerAdminUids();
    return (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `customer_registered_${customerId}`,
        recipientUids: ownerIds,
        title: "New Customer Registered",
        body: `${fullName}${area ? ` (${area})` : ""} joined The Mineral Water Shop.`,
        category: "customers",
        eventType: "customer_registered",
        relatedId: customerId,
        relatedCollection: "customers",
        targetRole: "owner",
        targetTab: "customers",
        androidChannelId: "aquaflow_alerts",
        highPriority: false,
    });
}
async function handleCustomerUpdated(adapter, customerId, before, after) {
    if (!after)
        return [];
    const results = [];
    const beforeStatus = str(before, "accountStatus");
    const afterStatus = str(after, "accountStatus");
    const beforeRider = str(before, "assignedRiderId");
    const afterRider = str(after, "assignedRiderId");
    const fullName = str(after, "fullName", "Customer");
    const area = str(after, "area");
    const tsKey = timestampToken(after);
    if (afterStatus && afterStatus !== beforeStatus) {
        const isActive = afterStatus === "active";
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `customer_account_${customerId}_${afterStatus}_${tsKey}`,
            recipientUids: [customerId],
            title: isActive ? "Account Activated" : "Account Status Updated",
            body: isActive
                ? "Your water delivery account is active."
                : `Your account status changed to ${formatReadableStatus(afterStatus)}. Contact plant support for details.`,
            category: "account",
            eventType: `account_${afterStatus}`,
            relatedId: customerId,
            relatedCollection: "customers",
            targetRole: "customer",
            targetTab: "profile",
            androidChannelId: "aquaflow_alerts",
            highPriority: true,
        }));
    }
    if (afterRider && afterRider !== beforeRider) {
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `customer_rider_assign_${customerId}_${afterRider}_${tsKey}`,
            recipientUids: [afterRider],
            title: "New Customer Assigned",
            body: `${fullName}${area ? ` (${area})` : ""} has been assigned to your route.`,
            category: "customers",
            eventType: "customer_assigned_rider",
            relatedId: customerId,
            relatedCollection: "customers",
            targetRole: "rider",
            targetTab: "dashboard",
            androidChannelId: "aquaflow_deliveries",
            highPriority: false,
        }));
        if (beforeRider) {
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `customer_rider_removed_${customerId}_${beforeRider}_${tsKey}`,
                recipientUids: [beforeRider],
                title: "Customer Removed from Route",
                body: `${fullName}${area ? ` (${area})` : ""} has been reassigned away from your route.`,
                category: "customers",
                eventType: "customer_removed_rider",
                relatedId: customerId,
                relatedCollection: "customers",
                targetRole: "rider",
                targetTab: "dashboard",
                androidChannelId: "aquaflow_deliveries",
                highPriority: false,
            }));
        }
    }
    else if (beforeRider && !afterRider) {
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `customer_rider_unassigned_${customerId}_${beforeRider}_${tsKey}`,
            recipientUids: [beforeRider],
            title: "Customer Removed from Route",
            body: `${fullName}${area ? ` (${area})` : ""} is no longer assigned to your route.`,
            category: "customers",
            eventType: "customer_removed_rider",
            relatedId: customerId,
            relatedCollection: "customers",
            targetRole: "rider",
            targetTab: "dashboard",
            androidChannelId: "aquaflow_deliveries",
            highPriority: false,
        }));
    }
    return results;
}
async function handleRiderAssignmentChanged(adapter, assignmentId, before, after) {
    if (!after)
        return null;
    const beforeRider = str(before, "riderId");
    const afterRider = str(after, "riderId");
    const beforeActive = before?.active;
    const afterActive = after.active;
    if (afterRider === beforeRider && beforeActive === afterActive) {
        return null;
    }
    const customerId = str(after, "customerId");
    const customer = await resolveCustomerLabel(adapter, customerId);
    const tsKey = timestampToken(after);
    if (afterActive === false || (beforeRider && beforeRider !== afterRider)) {
        if (beforeRider) {
            await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `assignment_removed_${assignmentId}_${beforeRider}_${tsKey}`,
                recipientUids: [beforeRider],
                title: "Customer Removed from Route",
                body: `${customer.name}${customer.area ? ` · ${customer.area}` : ""} was removed from your delivery route.`,
                category: "customers",
                eventType: "rider_assignment_removed",
                relatedId: assignmentId,
                relatedCollection: "customerRiderAssignments",
                targetRole: "rider",
                targetTab: "dashboard",
                androidChannelId: "aquaflow_deliveries",
                highPriority: false,
            });
        }
        if (afterActive === false)
            return null;
    }
    if (!afterRider)
        return null;
    return (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `assignment_${assignmentId}_${afterRider}_${tsKey}`,
        recipientUids: [afterRider],
        title: "Customer Assigned to Route",
        body: `${customer.name}${customer.area ? ` · ${customer.area}` : ""} added to your delivery route.`,
        category: "customers",
        eventType: "rider_assignment_updated",
        relatedId: assignmentId,
        relatedCollection: "customerRiderAssignments",
        targetRole: "rider",
        targetTab: "dashboard",
        androidChannelId: "aquaflow_deliveries",
        highPriority: false,
    });
}
async function handleCashHandoverChanged(adapter, handoverId, before, after) {
    if (!after)
        return [];
    const beforeStatus = str(before, "status");
    const afterStatus = str(after, "status");
    if (before && beforeStatus === afterStatus)
        return [];
    const results = [];
    const riderId = str(after, "riderId");
    const handoverDate = str(after, "handoverDate");
    const diff = num(after, "differenceAmount", 0);
    const tsKey = timestampToken(after);
    if (afterStatus === "discrepancy") {
        if (riderId) {
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `handover_disc_rider_${handoverId}_${tsKey}`,
                recipientUids: [riderId],
                title: "Cash Handover Discrepancy",
                body: `Cash handover for ${handoverDate} has a difference of ${formatPkr(Math.abs(diff))}.`,
                category: "handover",
                eventType: "handover_discrepancy",
                relatedId: handoverId,
                relatedCollection: "riderCashHandovers",
                targetRole: "rider",
                targetTab: "duty",
                androidChannelId: "aquaflow_alerts",
                highPriority: true,
            }));
        }
        const ownerIds = await adapter.getActiveOwnerAdminUids();
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `handover_disc_owner_${handoverId}_${tsKey}`,
            recipientUids: ownerIds,
            title: "Rider Cash Discrepancy Logged",
            body: `Handover for ${handoverDate} shows ${formatPkr(Math.abs(diff))} difference.`,
            category: "handover",
            eventType: "handover_discrepancy_owner",
            relatedId: handoverId,
            relatedCollection: "riderCashHandovers",
            targetRole: "owner",
            targetTab: "handover",
            androidChannelId: "aquaflow_alerts",
            highPriority: true,
        }));
    }
    else if (afterStatus === "verified" && riderId) {
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `handover_verified_rider_${handoverId}_${tsKey}`,
            recipientUids: [riderId],
            title: "Cash Handover Verified",
            body: `Your cash handover for ${handoverDate} has been verified.`,
            category: "handover",
            eventType: "handover_verified",
            relatedId: handoverId,
            relatedCollection: "riderCashHandovers",
            targetRole: "rider",
            targetTab: "duty",
            androidChannelId: "aquaflow_payments",
            highPriority: false,
        }));
    }
    return results;
}
async function handleCashCollectionCreated(adapter, colId, data) {
    if (!data)
        return null;
    const ownerIds = await adapter.getActiveOwnerAdminUids();
    if (ownerIds.length === 0)
        return null;
    const customerName = str(data, "customerDisplayName") || "Customer";
    const amount = num(data, "amountReceived", 0);
    const method = formatReadableStatus(str(data, "paymentMethod") || "cash");
    const colType = str(data, "collectionType") === "monthly_bill" ? "monthly bill" : "daily sale";
    return (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `cash_collection_created_${colId}`,
        recipientUids: ownerIds,
        title: `Payment Collected (${formatPkr(amount)})`,
        body: `${method} payment logged for ${customerName} (${colType}).`,
        category: "cash_collections",
        eventType: "cash_collection_created",
        relatedId: colId,
        relatedCollection: "cashCollections",
        targetRole: "owner",
        targetTab: "handover",
        androidChannelId: "aquaflow_payments",
        highPriority: false,
    });
}
async function handleCashCollectionUpdated(adapter, colId, before, after) {
    if (!after)
        return null;
    const beforeStatus = str(before, "status");
    const afterStatus = str(after, "status");
    if (beforeStatus === afterStatus || afterStatus !== "flagged")
        return null;
    const ownerIds = await adapter.getActiveOwnerAdminUids();
    const customerName = str(after, "customerDisplayName") || "Customer";
    const amount = num(after, "amountReceived", 0);
    const tsKey = timestampToken(after);
    return (0, service_1.dispatchNotifications)(adapter, {
        eventKey: `cash_collection_flagged_${colId}_${tsKey}`,
        recipientUids: ownerIds,
        title: "Payment Collection Flagged",
        body: `Collection of ${formatPkr(amount)} for ${customerName} requires review.`,
        category: "cash_collections",
        eventType: "cash_collection_flagged",
        relatedId: colId,
        relatedCollection: "cashCollections",
        targetRole: "owner",
        targetTab: "handover",
        androidChannelId: "aquaflow_alerts",
        highPriority: true,
    });
}
async function handleDailyStockRecordWritten(adapter, recordId, before, after) {
    if (!after)
        return [];
    const results = [];
    const filledBottles = num(after, "filledBottles", -1);
    const damagedBottles = num(after, "damagedBottles", 0);
    const beforeDamaged = num(before, "damagedBottles", 0);
    const beforeFilled = num(before, "filledBottles", -1);
    const recordDate = str(after, "recordDate") || recordId;
    const tsKey = timestampToken(after);
    const settings = await adapter.getDocument("plantSettings", "config");
    const threshold = num(settings ?? undefined, "lowStockThreshold", 20);
    const isLowStockNow = filledBottles >= 0 && filledBottles <= threshold;
    const wasLowStock = before && beforeFilled >= 0 && beforeFilled <= threshold;
    const shouldNotifyLowStock = isLowStockNow && (!wasLowStock || beforeFilled !== filledBottles);
    const hasNewDamaged = damagedBottles > beforeDamaged && damagedBottles > 0;
    if (!shouldNotifyLowStock && !hasNewDamaged)
        return [];
    const ownerIds = await adapter.getActiveOwnerAdminUids();
    if (ownerIds.length === 0)
        return [];
    if (shouldNotifyLowStock) {
        const isEmpty = filledBottles === 0;
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `stock_low_${recordId}_${filledBottles}_${recordDate}`,
            recipientUids: ownerIds,
            title: isEmpty ? "Critical: Full Bottle Stock Empty" : `Low Bottle Stock (${filledBottles} Left)`,
            body: `Filled stock on ${recordDate} is ${filledBottles} bottle(s) (threshold: ${threshold}).`,
            category: "stock",
            eventType: isEmpty ? "stock_shortage_critical" : "stock_low_alert",
            relatedId: recordId,
            relatedCollection: "dailyStockRecords",
            targetRole: "owner",
            targetTab: "stock",
            androidChannelId: "aquaflow_alerts",
            highPriority: true,
        }));
    }
    if (hasNewDamaged) {
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `stock_damaged_${recordId}_${damagedBottles}_${tsKey}`,
            recipientUids: ownerIds,
            title: `Inventory Discrepancy (${damagedBottles} Damaged)`,
            body: `Damaged bottles updated to ${damagedBottles} for ${recordDate}. Review daily stock.`,
            category: "stock",
            eventType: "stock_discrepancy",
            relatedId: recordId,
            relatedCollection: "dailyStockRecords",
            targetRole: "owner",
            targetTab: "stock",
            androidChannelId: "aquaflow_alerts",
            highPriority: true,
        }));
    }
    return results;
}
async function handleAnnouncementCreated(adapter, announcementId, data) {
    if (!data || data.active === false)
        return [];
    const title = str(data, "title") || "AquaFlow Announcement";
    const body = str(data, "body") || str(data, "message");
    if (!body)
        return [];
    const audience = str(data, "targetAudience", "all").toLowerCase();
    const results = [];
    if (audience === "customers" || audience === "all") {
        const customerUids = await adapter.getActiveCustomerUids();
        if (customerUids.length > 0) {
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `announcement_${announcementId}_customers`,
                recipientUids: customerUids,
                title,
                body,
                category: "announcements",
                eventType: "announcement_broadcast",
                relatedId: announcementId,
                relatedCollection: "announcements",
                targetRole: "customer",
                targetTab: "home",
                androidChannelId: "aquaflow_announcements",
                highPriority: false,
            }));
        }
    }
    if (audience === "riders" || audience === "all") {
        const riderUids = await adapter.getActiveRiderUids();
        if (riderUids.length > 0) {
            results.push(await (0, service_1.dispatchNotifications)(adapter, {
                eventKey: `announcement_${announcementId}_riders`,
                recipientUids: riderUids,
                title,
                body,
                category: "announcements",
                eventType: "announcement_broadcast",
                relatedId: announcementId,
                relatedCollection: "announcements",
                targetRole: "rider",
                targetTab: "dashboard",
                androidChannelId: "aquaflow_announcements",
                highPriority: false,
            }));
        }
    }
    return results;
}
async function handleSendOutstandingPaymentReminders(adapter, dateKey) {
    const unpaidBills = await adapter.getUnpaidMonthlyBills();
    const results = [];
    for (const bill of unpaidBills) {
        const data = bill.data;
        const customerId = str(data, "customerId");
        if (!customerId)
            continue;
        const status = str(data, "status").toLowerCase();
        const total = num(data, "finalPayableAmount", num(data, "totalAmount", 0));
        const paid = num(data, "paidAmount", 0);
        const remaining = num(data, "remainingAmount", Math.max(0, total - paid));
        if (remaining <= 0)
            continue;
        const billingMonth = str(data, "billingMonth") || "current period";
        const dueDate = str(data, "dueDate");
        const isOverdue = status === "overdue" || (dueDate.length >= 10 && dueDate < dateKey);
        if (!isOverdue && status !== "issued")
            continue;
        // Remind issued bills only when dueDate is reached or overdue; never spam early bills daily.
        if (!isOverdue && (!dueDate || dueDate > dateKey))
            continue;
        results.push(await (0, service_1.dispatchNotifications)(adapter, {
            eventKey: `bill_reminder_${bill.id}_${dateKey}`,
            recipientUids: [customerId],
            title: isOverdue ? "Overdue Bill Reminder" : "Monthly Bill Payment Reminder",
            body: `Outstanding balance of ${formatPkr(remaining)} for ${billingMonth}${dueDate ? ` (due ${dueDate})` : ""}.`,
            category: "reminders",
            eventType: isOverdue ? "bill_overdue_reminder" : "bill_due_reminder",
            relatedId: bill.id,
            relatedCollection: "monthlyBills",
            targetRole: "customer",
            targetTab: "payments",
            androidChannelId: "aquaflow_payments",
            highPriority: false,
        }));
    }
    return results;
}
//# sourceMappingURL=handlers.js.map