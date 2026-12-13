const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const BUYER_ALICE = "buyer_alice";
const BUYER_BOB = "buyer_bob";
const ADMIN_UID = "seller_admin";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write products, orders, users, or cashflow", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("products").where("available", "==", true).get());
  await assertFails(unauth.collection("orders").where("userId", "==", BUYER_ALICE).get());
  await assertFails(unauth.collection("users").doc(BUYER_ALICE).get());
  await assertFails(unauth.collection("cashflow").get());
});

test("Buyer can create & update own profile, cannot read/write another buyer profile", async () => {
  const aliceDb = testEnv.authenticatedContext(BUYER_ALICE, { email: "alice@example.com" }).firestore();
  const bobDb = testEnv.authenticatedContext(BUYER_BOB, { email: "bob@example.com" }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(BUYER_ALICE).set({
      userId: BUYER_ALICE,
      name: "Alice Pembeli",
      email: "alice@example.com",
      phone: "08123456789",
      address: "Jl. Samudra No. 10",
      latitude: -6.2,
      longitude: 106.8,
      profileCompleted: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(BUYER_ALICE).update({
      address: "Jl. Samudra No. 12",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(BUYER_ALICE).get());
  await assertFails(bobDb.collection("users").doc(BUYER_ALICE).update({ name: "Hijack", updatedAt: new Date(Date.now() - 500) }));
});

test("Products: buyer can list available products only, admin can create/update products", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "slitogdstore@gmail.com", email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(BUYER_ALICE, { email: "alice@example.com" }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    adminDb.collection("products").doc("lele_hidup_1").set({
      name: "Lele Segar Hidup",
      category: "SEGAR_HIDUP",
      description: "Lele segar langsung dari kolam beroksigen",
      pricePerUnit: 26000,
      unitLabel: "1 kg",
      stock: 40,
      imageKey: "lele_hidup",
      available: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("products").where("available", "==", true).get());
  await assertFails(aliceDb.collection("products").get());
  await assertFails(
    aliceDb.collection("products").doc("hacked_prod").set({
      name: "Fake",
      category: "SEGAR_HIDUP",
      description: "Fake",
      pricePerUnit: 1000,
      unitLabel: "1 kg",
      stock: 10,
      imageKey: "lele_hidup",
      available: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Orders: buyer scoped isolation, AI verified creation, and terminal state lock", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "slitogdstore@gmail.com", email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(BUYER_ALICE, { email: "alice@example.com" }).firestore();
  const bobDb = testEnv.authenticatedContext(BUYER_BOB, { email: "bob@example.com" }).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("orders").doc("order_1").set({
      userId: BUYER_ALICE,
      buyerName: "Alice Pembeli",
      buyerPhone: "08123456789",
      items: [{ productId: "lele_hidup_1", productName: "Lele Segar Hidup", unitLabel: "1 kg", quantity: 2, unitPrice: 26000 }],
      subtotal: 52000,
      shippingFee: 7500,
      distanceKm: 1.5,
      totalAmount: 59500,
      paymentMethod: "BANK_TRANSFER",
      paymentStatus: "AI_VERIFIED",
      orderStatus: "TERKONFIRMASI",
      aiDetectedAmount: 59500,
      aiSenderName: "ALICE",
      aiBankName: "BCA",
      aiReferenceCode: "REF123",
      aiConfidence: 96,
      aiSummary: "Transfer cocok",
      deliveryAddress: "Jl. Samudra No. 10",
      buyerLat: -6.2,
      buyerLng: 106.8,
      courierLat: -6.21,
      courierLng: 106.81,
      courierName: "Kurir LeleKu",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", BUYER_ALICE).get());
  await assertFails(aliceDb.collection("orders").get());
  await assertFails(bobDb.collection("orders").doc("order_1").get());
  await assertFails(aliceDb.collection("orders").doc("order_1").update({ orderStatus: "SELESAI", updatedAt: new Date(Date.now() - 1000) }));

  await assertSucceeds(
    adminDb.collection("orders").doc("order_1").update({
      orderStatus: "DIKIRIM",
      courierLat: -6.205,
      courierLng: 106.805,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("orders").doc("order_1").update({
      orderStatus: "SELESAI",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: buyer cannot update after SELESAI
  await assertFails(
    aliceDb.collection("orders").doc("order_1").update({
      orderStatus: "DIBATALKAN",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cashflow: restricted exclusively to verified admin", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "slitogdstore@gmail.com", email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(BUYER_ALICE, { email: "alice@example.com" }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    adminDb.collection("cashflow").doc("cf_1").set({
      type: "EXPENSE",
      category: "Pakan Lele",
      title: "Pakan Pelet Hi-Pro 30kg",
      amount: 340000,
      recordedBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(aliceDb.collection("cashflow").get());
  await assertFails(
    aliceDb.collection("cashflow").doc("cf_2").set({
      type: "EXPENSE",
      category: "Fake",
      title: "Fake",
      amount: 1000,
      recordedBy: BUYER_ALICE,
      createdAt: now,
      updatedAt: now,
    })
  );
});
