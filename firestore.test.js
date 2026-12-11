const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validPlatformPayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    platformType: "INSTAGRAM",
    connectionMode: "API_TOKEN",
    label: "Creator Instagram",
    credentialToken: "IGAA_token_sample_value",
    secondaryConfig: "17841400008460056",
    connectedHandle: "@creator_studio",
    active: true,
    lastSyncedAtEpochMs: Date.now() - 2000,
    createdAt: now,
    updatedAt: now,
  };
}

function validChatPayload(uid, platformId, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    platformId,
    platformType: "INSTAGRAM",
    externalChatId: "ig_thread_99887766",
    title: "VIP Collab Group",
    chatType: "GROUP",
    handleOrSubtitle: "@vip_collabs",
    lastMessagePreview: "Let's sync every 8 hours!",
    autoSendEnabled: true,
    messageTemplate: "Automated 8h pulse check-in for {name}",
    intervalHours: 8,
    lastSentStatus: "NEVER",
    lastSentEpochMs: 0,
    nextSendEpochMs: Date.now() + 8 * 3600 * 1000,
    totalSentCount: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function validLogPayload(uid, chatId, now = new Date(Date.now() - 1000)) {
  return {
    userId: uid,
    chatId,
    chatTitle: "VIP Collab Group",
    platformType: "INSTAGRAM",
    chatType: "GROUP",
    messageBody: "Automated 8h pulse check-in for VIP Collab Group",
    status: "SENT",
    detailMessage: "HTTP 200 OK",
    triggerType: "AUTO_8H",
    createdAt: now,
  };
}

test("Unauthenticated user: denied across platforms, chats, and deliveryLogs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/platforms`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/chats`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/deliveryLogs`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/platforms`)
      .doc("plat_1")
      .set(validPlatformPayload(ALICE_UID))
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's collections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection(`users/${ALICE_UID}/platforms`)
      .doc("plat_1")
      .set(validPlatformPayload(ALICE_UID));
    await db
      .collection(`users/${ALICE_UID}/chats`)
      .doc("chat_1")
      .set(validChatPayload(ALICE_UID, "plat_1"));
    await db
      .collection(`users/${ALICE_UID}/deliveryLogs`)
      .doc("log_1")
      .set(validLogPayload(ALICE_UID, "chat_1"));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/platforms`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/chats`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/deliveryLogs`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/chats`).doc("chat_1").get()
  );
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/chats`)
      .doc("chat_1")
      .update({ autoSendEnabled: false, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/chats`).doc("chat_1").delete()
  );
});

test("Owner: valid Kotlin payloads succeed for Instagram, TikTok, and Snapchat", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // 1. Create Instagram API platform
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/platforms`)
      .doc("plat_ig_1")
      .set(validPlatformPayload(ALICE_UID))
  );

  // 2. Create Snapchat Device Notifications platform (empty credentialToken allowed)
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/platforms`)
      .doc("plat_snap_1")
      .set({
        ...validPlatformPayload(ALICE_UID),
        platformType: "SNAPCHAT",
        connectionMode: "DEVICE_NOTIFICATIONS",
        label: "Snapchat Notifications",
        credentialToken: "",
        secondaryConfig: "com.snapchat.android",
        connectedHandle: "Device Notification Bridge",
      })
  );

  // 3. Create TikTok Web Session platform
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/platforms`)
      .doc("plat_tt_web")
      .set({
        ...validPlatformPayload(ALICE_UID),
        platformType: "TIKTOK",
        connectionMode: "WEB_SESSION",
        label: "حساب تيكتوك الشخصي",
        credentialToken: "https://www.tiktok.com/messages",
        secondaryConfig: "session_active",
        connectedHandle: "TikTok Web Session",
      })
  );

  // 4. Create TikTok Relay Webhook platform
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/platforms`)
      .doc("plat_tt_1")
      .set({
        ...validPlatformPayload(ALICE_UID),
        platformType: "TIKTOK",
        connectionMode: "WEBHOOK_RELAY",
        label: "TikTok Relay",
        credentialToken: "https://hooks.example.com/tiktok",
        secondaryConfig: "",
        connectedHandle: "@tiktok_relay",
      })
  );

  // 4. Partial update platform
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/platforms`)
      .doc("plat_ig_1")
      .update({
        label: "Updated IG Business",
        lastSyncedAtEpochMs: Date.now() - 500,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // 5. Create chat target referencing existing platform
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/chats`)
      .doc("chat_ig_1")
      .set(validChatPayload(ALICE_UID, "plat_ig_1"))
  );

  // 6. Action 1: Update automation rule on chat
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/chats`)
      .doc("chat_ig_1")
      .update({
        autoSendEnabled: false,
        messageTemplate: "New 8h template",
        intervalHours: 8,
        updatedAt: new Date(Date.now() - 400),
      })
  );

  // 7. Action 2: Record dispatch status on chat
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/chats`)
      .doc("chat_ig_1")
      .update({
        lastSentStatus: "SENT",
        lastSentEpochMs: Date.now() - 300,
        nextSendEpochMs: Date.now() + 8 * 3600 * 1000,
        totalSentCount: 1,
        lastMessagePreview: "Automated 8h pulse check-in",
        updatedAt: new Date(Date.now() - 300),
      })
  );

  // 8. Create immutable delivery log
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/deliveryLogs`)
      .doc("log_1")
      .set(validLogPayload(ALICE_UID, "chat_ig_1"))
  );

  // 9. Query subcollections cleanly
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/chats`).get()
  );
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/chats`)
      .where("autoSendEnabled", "==", true)
      .get()
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/deliveryLogs`).get()
  );
});

test("Security & Integrity bounds: reject ghost id, future timestamp, orphan chat, immutable edits, and log updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/platforms`)
      .doc("plat_1")
      .set(validPlatformPayload(ALICE_UID))
  );

  // Ghost "id" key rejected
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/platforms`)
      .doc("plat_ghost")
      .set({ ...validPlatformPayload(ALICE_UID), id: "plat_ghost" })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/platforms`)
      .doc("plat_future")
      .set(validPlatformPayload(ALICE_UID, new Date(Date.now() + 120000)))
  );

  // Orphan chat referencing non-existent platform rejected
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/chats`)
      .doc("chat_orphan")
      .set(validChatPayload(ALICE_UID, "missing_plat"))
  );

  // Invalid intervalHours rejected
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/chats`)
      .doc("chat_bad_interval")
      .set({ ...validChatPayload(ALICE_UID, "plat_1"), intervalHours: 0 })
  );

  // Valid chat setup for immutable field test
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/chats`)
      .doc("chat_1")
      .set(validChatPayload(ALICE_UID, "plat_1"))
  );

  // Immutable createdAt or externalChatId mutation rejected
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/chats`)
      .doc("chat_1")
      .update({
        createdAt: new Date(Date.now() - 100),
        updatedAt: new Date(Date.now() - 100),
      })
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/chats`)
      .doc("chat_1")
      .update({
        externalChatId: "hijacked_id",
        updatedAt: new Date(Date.now() - 100),
      })
  );

  // Delivery logs are immutable (update denied)
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/deliveryLogs`)
      .doc("log_immutable")
      .set(validLogPayload(ALICE_UID, "chat_1"))
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/deliveryLogs`)
      .doc("log_immutable")
      .update({ status: "FAILED" })
  );
});
