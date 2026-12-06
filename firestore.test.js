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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function pastDate(msOffset = 1000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated user cannot read or write any user collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("warranties").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("subscriptions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notifications").get());
});

test("User profile: owner create, partial update, cross-user denial, and shadow field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Ahmet Yılmaz",
      email: "ahmet@example.com",
      currency: "TRY",
      themeMode: "SYSTEM",
      timezone: "Europe/Istanbul",
      notificationsEnabled: true,
      warrantyAlertsEnabled: true,
      subscriptionAlertsEnabled: true,
      expiryAlertsEnabled: true,
      notificationHour: 9,
      notificationMinute: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currency: "EUR",
      themeMode: "DARK",
      updatedAt: pastDate(1000),
    })
  );

  // Shadow field injection fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt change fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Bob cannot read or overwrite Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(100),
    })
  );
});

test("Warranties: create, list, update, delete, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  // Empty list query succeeds for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("warranties").get());
  // Bob cannot list Alice's warranties
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("warranties").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("warranties").doc("war_1").set({
      userId: ALICE_UID,
      productName: "Galaxy S26",
      brand: "Samsung",
      category: "Elektronik",
      purchaseDateMillis: 1796470000000,
      warrantyMonths: 24,
      warrantyEndDateMillis: 1859630000000,
      price: 49999.0,
      currency: "TRY",
      storeName: "Teknosa",
      serialNumber: "SN12345",
      invoiceUri: "",
      productImageUri: "",
      notes: "Ekran koruyucu hediye",
      historyEntries: ["2026-12-05|Garanti eklendi"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Extra @DocumentId 'id' field must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("warranties").doc("war_2").set({
      id: "war_2",
      userId: ALICE_UID,
      productName: "TV",
      brand: "LG",
      category: "Elektronik",
      purchaseDateMillis: 1796470000000,
      warrantyMonths: 24,
      warrantyEndDateMillis: 1859630000000,
      price: 25000.0,
      currency: "TRY",
      storeName: "",
      serialNumber: "",
      invoiceUri: "",
      productImageUri: "",
      notes: "",
      historyEntries: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update by owner succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("warranties").doc("war_1").update({
      notes: "Fatura eklendi",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read/write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("warranties").doc("war_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("warranties").doc("war_1").delete());
});

test("Subscriptions: create, confirm payment update, and invalid frequency rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("sub_1").set({
      userId: ALICE_UID,
      name: "Netflix Standart",
      provider: "Netflix",
      iconKey: "netflix",
      amount: 229.99,
      currency: "TRY",
      frequency: "MONTHLY",
      customIntervalDays: 30,
      lastPaymentDateMillis: 1793878000000,
      nextPaymentDateMillis: 1796470000000,
      category: "Eğlence",
      notes: "",
      status: "ACTIVE",
      paymentHistory: ["2026-11-05|229.99|TRY|Ödeme onaylandı"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Confirm payment update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("sub_1").update({
      lastPaymentDateMillis: 1796470000000,
      nextPaymentDateMillis: 1799148400000,
      paymentHistory: [
        "2026-11-05|229.99|TRY|Ödeme onaylandı",
        "2026-12-05|229.99|TRY|Ödeme onaylandı",
      ],
      updatedAt: pastDate(1000),
    })
  );

  // Invalid frequency fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("sub_1").update({
      frequency: "HOURLY",
      updatedAt: pastDate(500),
    })
  );
});

test("Products & Notifications: create, mark consumed, mark read, and future timestamp rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Tam Yağlı Süt",
      category: "İçecek",
      imageUri: "",
      expiryDateMillis: 1797074800000,
      productionDateMillis: 0,
      quantity: 2,
      notes: "Buzdolabı",
      barcode: "",
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").update({
      status: "CONSUMED",
      quantity: 0,
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      userId: ALICE_UID,
      title: "Garanti Uyarısı",
      message: "Galaxy S26 garantisi 7 gün içinde doluyor.",
      category: "WARRANTY",
      relatedItemId: "war_1",
      dedupeKey: "warranty_war_1_7d",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").update({
      read: true,
      updatedAt: pastDate(1000),
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_future").set({
      userId: ALICE_UID,
      title: "Future",
      message: "Test",
      category: "WARRANTY",
      relatedItemId: "war_1",
      dedupeKey: "future_1",
      read: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("AI & Barcode extended fields: owner create/update succeeds; cross-user fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("warranties").doc("war_ai").set({
      userId: ALICE_UID,
      productName: "Dyson V15",
      brand: "Dyson",
      model: "Detect Absolute",
      category: "Küçük Ev Aletleri",
      purchaseDateMillis: 1796470000000,
      warrantyMonths: 24,
      warrantyEndDateMillis: 1859630000000,
      price: 29999.0,
      currency: "TRY",
      storeName: "MediaMarkt",
      invoiceNumber: "MM-2026-9812",
      serialNumber: "DY-123",
      barcode: "5025155052501",
      invoiceUri: "",
      productImageUri: "",
      notes: "",
      historyEntries: ["2026-12-05|Yapay zekâ ile eklendi"],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("sub_ai").set({
      userId: ALICE_UID,
      name: "Spotify Premium",
      provider: "Spotify",
      planName: "Bireysel",
      iconKey: "spotify",
      amount: 99.99,
      currency: "TRY",
      frequency: "MONTHLY",
      customIntervalDays: 30,
      lastPaymentDateMillis: 0,
      nextPaymentDateMillis: 1799990000000,
      startDateMillis: 1796470000000,
      trialEndDateMillis: 0,
      paymentMethodLabel: "Kredi Kartı",
      category: "Müzik",
      notes: "",
      status: "ACTIVE",
      paymentHistory: ["2026-12-05|99.99|TRY|Abonelik eklendi"],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_scan").set({
      userId: ALICE_UID,
      name: "Pınar Tam Yağlı Süt",
      brand: "Pınar",
      category: "İçecek",
      imageUri: "",
      expiryDateMillis: 1809990000000,
      productionDateMillis: 0,
      lotNumber: "LOT-2026A",
      quantity: 2,
      notes: "",
      barcode: "8690504012345",
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_scan").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("warranties").doc("war_ai").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("sub_ai").get());
});

