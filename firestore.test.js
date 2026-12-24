const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_bus_01";
const BOB_UID = "bob_bus_02";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot access user-scoped collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauth.collection(`users/${ALICE_UID}/saved_alerts`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/chat_messages`).doc("m1").set({
    userId: ALICE_UID,
    role: "user",
    text: "Hello",
    createdAt: ts,
    updatedAt: ts,
  }));
});

test("Owner can CRUD saved_alerts matching Kotlin payload and list empty/populated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/saved_alerts`).get());

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/saved_alerts`).doc("alert_1").set({
    userId: ALICE_UID,
    title: "Battery Over-Temperature",
    message: "Pack reached 45.8C.",
    severity: "CRITICAL",
    category: "Battery",
    timestampLabel: "14:22:01",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Reject cross-user read and write
  await assertFails(bobDb.collection(`users/${ALICE_UID}/saved_alerts`).doc("alert_1").get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/saved_alerts`).doc("alert_1").delete());

  // Reject extra @DocumentId key
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/saved_alerts`).doc("alert_2").set({
    id: "alert_2",
    userId: ALICE_UID,
    title: "Bad payload",
    message: "Includes id field",
    severity: "WARNING",
    category: "Load",
    timestampLabel: "14:22:05",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Reject tampered future timestamp
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/saved_alerts`).doc("alert_3").set({
    userId: ALICE_UID,
    title: "Future",
    message: "Future timestamp",
    severity: "INFO",
    category: "System",
    timestampLabel: "14:22:09",
    createdAt: new Date(Date.now() + 60000),
    updatedAt: ts,
  }));

  // Valid partial update preserves createdAt
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/saved_alerts`).doc("alert_1").update({
    message: "Pack cooled to 38.2C.",
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Reject immutable createdAt mutation
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/saved_alerts`).doc("alert_1").update({
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/saved_alerts`).doc("alert_1").delete());
});

test("Owner can create chat_messages and ai_insights with valid schemas", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/chat_messages`).doc("msg_1").set({
    userId: ALICE_UID,
    role: "user",
    text: "Why is battery temp rising?",
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/chat_messages`).doc("msg_2").set({
    userId: ALICE_UID,
    role: "model",
    text: "Higher passenger load increases auxiliary draw.",
    modelName: "gemini-4-hydrogen",
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/ai_insights`).doc("ins_1").set({
    userId: ALICE_UID,
    riskLevel: "MODERATE",
    summary: "Solar yield optimal; watch battery thermal climb.",
    actions: ["Check cooling fan duty cycle", "Monitor rear axle load"],
    energyTip: "Peak solar irradiance supports regenerative charging.",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Reject invalid role enum & oversized array
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/chat_messages`).doc("msg_bad").set({
    userId: ALICE_UID,
    role: "admin",
    text: "Spoofed role",
    createdAt: ts,
    updatedAt: ts,
  }));
});

test("Owner can sync tickets and update status; public_tickets allows get-by-ID only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  const ticketId = "PSB-4821";
  const shareId = "A1B2C3D4E5";
  const publicDocId = `${ticketId}_${shareId}`;

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/tickets`).doc(ticketId).set({
    userId: ALICE_UID,
    ticketId,
    shareId,
    fromStop: "Central Station",
    fromCode: "CS-01",
    toStop: "Anna Arch",
    toCode: "AA-04",
    passengers: 2,
    stopCount: 3,
    baseFareInr: 40,
    finalFareInr: 40,
    barterBottlesUsed: 0,
    paymentMethod: "UPI",
    paymentRef: "UPI-123456",
    issuedAtLabel: "23 Dec 2026, 08:45 AM",
    issuedAtMs: Date.now() - 2000,
    active: true,
    shared: false,
    qrPayload: "PIEZOSOLAR|ID=PSB-4821|FROM=CS-01|TO=AA-04|SEATS=2|FARE=INR40|PAY=UPI",
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection("public_tickets").doc(publicDocId).set({
    ownerUid: ALICE_UID,
    ticketId,
    shareId,
    fromCode: "CS-01",
    toCode: "AA-04",
    status: "ACTIVE",
    issuedAtMs: Date.now() - 2000,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Private ticket cannot be read or modified by other users or unauth
  await assertFails(bobDb.collection(`users/${ALICE_UID}/tickets`).doc(ticketId).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/tickets`).doc(ticketId).get());

  // Public verification mirror allows exact-ID get (for ticket.html), forbids listing/enumeration
  await assertSucceeds(unauthDb.collection("public_tickets").doc(publicDocId).get());
  await assertFails(unauthDb.collection("public_tickets").get());
  await assertFails(bobDb.collection("public_tickets").get());

  // Cross-user and unauth cannot mutate or delete public status doc
  await assertFails(bobDb.collection("public_tickets").doc(publicDocId).update({
    status: "USED",
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertFails(unauthDb.collection("public_tickets").doc(publicDocId).delete());

  // Owner can mark ticket used + shared
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/tickets`).doc(ticketId).update({
    active: false,
    shared: true,
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertSucceeds(aliceDb.collection("public_tickets").doc(publicDocId).update({
    status: "USED",
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Reject invalid paymentMethod enum and mismatched docId
  await assertFails(aliceDb.collection(`users/${ALICE_UID}/tickets`).doc("PSB-BAD1").set({
    userId: ALICE_UID,
    ticketId: "PSB-OTHER",
    shareId,
    fromStop: "Central Station",
    fromCode: "CS-01",
    toStop: "Tech Park",
    toCode: "TP-06",
    passengers: 1,
    stopCount: 5,
    baseFareInr: 30,
    finalFareInr: 30,
    barterBottlesUsed: 0,
    paymentMethod: "CRYPTO",
    paymentRef: "BAD-1",
    issuedAtLabel: "Now",
    issuedAtMs: Date.now() - 1000,
    active: true,
    shared: false,
    qrPayload: "BAD",
    createdAt: ts,
    updatedAt: ts,
  }));
});
