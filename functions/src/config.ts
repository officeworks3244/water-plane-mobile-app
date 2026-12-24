import * as admin from "firebase-admin";
import { getFirestore, Firestore } from "firebase-admin/firestore";
import { getMessaging, Messaging } from "firebase-admin/messaging";

export const DATABASE_ID =
  "ai-studio-android-aquaflow-db47f8aa-575d-4f71-8f36-c785730d80d7";

export function ensureAdminInitialized(): void {
  if (admin.apps.length === 0) {
    admin.initializeApp();
  }
}

export function getPlantFirestore(): Firestore {
  ensureAdminInitialized();
  return getFirestore(DATABASE_ID);
}

export function getPlantMessaging(): Messaging {
  ensureAdminInitialized();
  return getMessaging();
}
