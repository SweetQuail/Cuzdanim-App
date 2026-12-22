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

function validTransactionPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    type: "EXPENSE",
    amount: 245.5,
    currency: "TRY",
    category: "Market",
    merchant: "BİM",
    paymentMethod: "Kredi Kartı",
    note: "Haftalık alışveriş",
    deviceLabel: "Telefon",
    accountId: "acc_card_1",
    accountName: "World Kart",
    transactionDate: now,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validAccountPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "VakıfBank",
    group: "BANK",
    initialBalance: 12500.0,
    currency: "TRY",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validDebtPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    personName: "Ahmet Yılmaz",
    direction: "MY_DEBT",
    amount: 1500.0,
    currency: "TRY",
    note: "Ortak fatura",
    isSettled: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validSettingsPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    currency: "TRY",
    reminderEnabled: true,
    reminderHour: 21,
    reminderMinute: 0,
    monthlyBudget: 15000.0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validRecurringPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  const nextMonth = new Date(Date.now() + 86400000 * 30);
  return {
    userId: uid,
    type: "EXPENSE",
    amount: 199.9,
    currency: "TRY",
    category: "Fatura",
    merchant: "Dijital Abonelik",
    paymentMethod: "Kredi Kartı",
    period: "MONTHLY",
    nextRunAt: nextMonth,
    isActive: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("debts").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .set(validTransactionPayload(ALICE_UID))
  );
});

function validUserProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    email: `${uid}@example.com`,
    displayName: "Alice Yılmaz",
    lastDevice: "Tablet",
    transactionCount: 5,
    accountCount: 2,
    debtCount: 1,
    createdAt: now,
    lastSeenAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Owner can create, get, and update own user profile but cannot list peers or cross-read", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceProfileRef = aliceDb.collection("users").doc(ALICE_UID);

  // Create own profile succeeds
  await assertSucceeds(aliceProfileRef.set(validUserProfilePayload(ALICE_UID)));

  // Get own profile succeeds
  await assertSucceeds(aliceProfileRef.get());

  // Listing all users is strictly denied to clients
  await assertFails(aliceDb.collection("users").get());

  // Bob cannot read, overwrite, or delete Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());

  // Alice can update allowed fields while keeping createdAt immutable
  const later = new Date(Date.now() - 500);
  await assertSucceeds(
    aliceProfileRef.update({
      displayName: "Alice K.",
      transactionCount: 12,
      lastSeenAt: later,
      updatedAt: later,
    })
  );

  // Mutating createdAt or userId is rejected
  await assertFails(
    aliceProfileRef.update({ createdAt: later, updatedAt: later })
  );
  await assertFails(
    aliceProfileRef.update({ userId: BOB_UID, updatedAt: later })
  );

  // Negative counts and future timestamps are rejected
  await assertFails(
    aliceProfileRef.update({ transactionCount: -1, updatedAt: later })
  );
  const future = new Date(Date.now() + 86400000);
  await assertFails(
    aliceProfileRef.update({ lastSeenAt: future, updatedAt: later })
  );
});

test("Owner can create/update standard, TRANSFER, and BIST stock transactions and query with pagination", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions");

  await assertSucceeds(txCol.doc("tx_1").set(validTransactionPayload(ALICE_UID)));

  // Ordered paginated query matching Kotlin LedgerRepository
  await assertSucceeds(
    txCol
      .orderBy("transactionDate", "desc")
      .orderBy("createdAt", "desc")
      .limit(61)
      .get()
  );

  // Transfer transaction with Havale / EFT commission
  await assertSucceeds(
    txCol.doc("tx_transfer").set(
      validTransactionPayload(ALICE_UID, {
        type: "TRANSFER",
        amount: 2000.0,
        category: "Hesap Transferi",
        merchant: "VakıfBank → Yapı Kredi",
        paymentMethod: "Havale / EFT",
        commission: 4.5,
        accountId: "acc_1",
        accountName: "VakıfBank",
        toAccountId: "acc_2",
        toAccountName: "Yapı Kredi",
      })
    )
  );

  // BIST stock sale with T+2 settlementDate timestamp
  await assertSucceeds(
    txCol.doc("tx_bist_sell_t2").set(
      validTransactionPayload(ALICE_UID, {
        type: "INCOME",
        amount: 5000.0,
        category: "Borsa Hissesi",
        merchant: "BIST: THYAO",
        paymentMethod: "Yatırım",
        stockTicker: "THYAO",
        stockQuantity: 10,
        stockUnitPrice: 500,
        commission: 5.0,
        accountId: "borsa_hesabi_default",
        accountName: "Borsa Hesabı",
        settlementDate: new Date(Date.now() + 2 * 86400000),
      })
    )
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    txCol.doc("tx_1").update({
      amount: 310.0,
      merchant: "A101",
      currency: "EUR",
      deviceLabel: "Tablet",
      toAccountId: "",
      toAccountName: "",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject missing currency on create
  const missingCurrency = validTransactionPayload(ALICE_UID);
  delete missingCurrency.currency;
  await assertFails(txCol.doc("tx_no_cur").set(missingCurrency));

  // Reject malformed accountId
  await assertFails(
    txCol.doc("tx_bad_acc_id").set(validTransactionPayload(ALICE_UID, { accountId: "bad id/.." }))
  );

  // Reject invalid transaction type
  await assertFails(
    txCol.doc("tx_bad_type").set(validTransactionPayload(ALICE_UID, { type: "LOAN" }))
  );

  // Reject negative commission
  await assertFails(
    txCol.doc("tx_bad_comm").set(validTransactionPayload(ALICE_UID, { commission: -5 }))
  );

  // Reject ghost field
  await assertFails(
    txCol.doc("tx_ghost").set(validTransactionPayload(ALICE_UID, { isVerified: true }))
  );

  // Reject immutable createdAt mutation
  await assertFails(
    txCol.doc("tx_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(txCol.doc("tx_1").delete());
});

test("Owner can manage accounts and debts with server-ordered queries and strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const accCol = aliceDb.collection("users").doc(ALICE_UID).collection("accounts");
  const debtCol = aliceDb.collection("users").doc(ALICE_UID).collection("debts");

  await assertSucceeds(accCol.doc("acc_1").set(validAccountPayload(ALICE_UID)));
  await assertSucceeds(
    accCol.doc("acc_2").set(validAccountPayload(ALICE_UID, { name: "Nakit", group: "CASH", initialBalance: -200 }))
  );
  await assertSucceeds(
    accCol.orderBy("group", "asc").orderBy("name", "asc").limit(150).get()
  );
  await assertSucceeds(
    accCol.doc("acc_1").update({
      initialBalance: 14000,
      allowNegativeBalance: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    accCol.doc("acc_bist").set(
      validAccountPayload(ALICE_UID, {
        name: "Midas BIST",
        group: "INVESTMENT",
        initialBalance: 0,
        allowNegativeBalance: false,
      })
    )
  );
  await assertFails(
    accCol.doc("acc_bad_group").set(validAccountPayload(ALICE_UID, { group: "CRYPTO" }))
  );
  await assertFails(
    accCol.doc("acc_1").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(debtCol.doc("debt_1").set(validDebtPayload(ALICE_UID)));
  await assertSucceeds(
    debtCol.orderBy("isSettled", "asc").orderBy("createdAt", "desc").limit(150).get()
  );
  await assertSucceeds(
    debtCol.doc("debt_1").update({
      isSettled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    debtCol.doc("debt_bad_dir").set(validDebtPayload(ALICE_UID, { direction: "UNKNOWN" }))
  );
  await assertFails(
    debtCol.doc("debt_zero").set(validDebtPayload(ALICE_UID, { amount: 0 }))
  );
  await assertFails(
    debtCol.doc("debt_bad_link").set(validDebtPayload(ALICE_UID, { linkedTransactionId: "bad/id" }))
  );
});

test("Settings collection only permits document ID 'preferences' and disallows listing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const settingsCol = aliceDb.collection("users").doc(ALICE_UID).collection("settings");

  await assertSucceeds(settingsCol.doc("preferences").set(validSettingsPayload(ALICE_UID)));
  await assertSucceeds(settingsCol.doc("preferences").get());
  await assertSucceeds(
    settingsCol.doc("preferences").update({
      monthlyBudget: 20000,
      accountGroupOrder: ["BANK", "CASH", "CREDIT_CARD", "INVESTMENT", "OTHER"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(settingsCol.get());
  await assertFails(settingsCol.doc("arbitrary_doc").set(validSettingsPayload(ALICE_UID)));
  await assertFails(settingsCol.doc("arbitrary_doc").get());
  await assertSucceeds(settingsCol.doc("preferences").delete());
});

test("Cross-user access is strictly blocked across all subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const bobRef = context.firestore().collection("users").doc(BOB_UID);
    await bobRef.collection("transactions").doc("bob_tx").set(validTransactionPayload(BOB_UID));
    await bobRef.collection("accounts").doc("bob_acc").set(validAccountPayload(BOB_UID));
    await bobRef.collection("debts").doc("bob_debt").set(validDebtPayload(BOB_UID));
    await bobRef.collection("settings").doc("preferences").set(validSettingsPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobRef = aliceDb.collection("users").doc(BOB_UID);
  await assertFails(bobRef.collection("transactions").get());
  await assertFails(bobRef.collection("accounts").get());
  await assertFails(bobRef.collection("debts").get());
  await assertFails(bobRef.collection("transactions").doc("bob_tx").delete());
  await assertFails(bobRef.collection("accounts").doc("bob_acc").delete());
  await assertFails(bobRef.collection("debts").doc("bob_debt").delete());
  await assertFails(bobRef.collection("settings").doc("preferences").get());
  await assertFails(bobRef.collection("settings").doc("preferences").delete());
  await assertFails(bobRef.collection("recurring").get());
  await assertFails(bobRef.collection("openingHoldings").get());
});

test("Owner can manage recurring rules, query due rules, and batch related writes atomically", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);
  const recCol = aliceRef.collection("recurring");

  await assertSucceeds(recCol.doc("rule_1").set(validRecurringPayload(ALICE_UID)));
  await assertSucceeds(
    recCol.doc("rule_custom").set(
      validRecurringPayload(ALICE_UID, {
        period: "CUSTOM",
        customIntervalValue: 2,
        customIntervalUnit: "WEEK",
      })
    )
  );
  // Due rules & sorted rules queries matching Kotlin LedgerRepository
  await assertSucceeds(
    recCol.where("isActive", "==", true).where("nextRunAt", "<=", new Date()).get()
  );
  await assertSucceeds(
    recCol.orderBy("isActive", "desc").orderBy("nextRunAt", "asc").limit(150).get()
  );

  // CUSTOM period without customIntervalValue/Unit must fail
  await assertFails(
    recCol.doc("rule_missing_custom").set(validRecurringPayload(ALICE_UID, { period: "CUSTOM" }))
  );
  // Non-CUSTOM period with customIntervalValue must fail
  await assertFails(
    recCol.doc("rule_stray_custom").set(
      validRecurringPayload(ALICE_UID, {
        period: "MONTHLY",
        customIntervalValue: 2,
        customIntervalUnit: "MONTH",
      })
    )
  );
  await assertFails(
    recCol.doc("rule_bad_custom").set(
      validRecurringPayload(ALICE_UID, {
        period: "CUSTOM",
        customIntervalValue: 0,
        customIntervalUnit: "WEEK",
      })
    )
  );
  await assertSucceeds(
    recCol.doc("rule_1").update({
      isActive: false,
      lastGeneratedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    recCol.doc("rule_bad_period").set(validRecurringPayload(ALICE_UID, { period: "HOURLY" }))
  );
  await assertFails(
    recCol.doc("rule_bad_type").set(validRecurringPayload(ALICE_UID, { type: "TRANSFER" }))
  );

  // Atomic batch write: transaction + linked debt + recurring rule
  const batch = aliceDb.batch();
  batch.set(
    aliceRef.collection("transactions").doc("batch_tx_1"),
    validTransactionPayload(ALICE_UID, { category: "Borç", merchant: "Mehmet" })
  );
  batch.set(
    aliceRef.collection("debts").doc("batch_debt_1"),
    validDebtPayload(ALICE_UID, {
      personName: "Mehmet",
      direction: "OWED_TO_ME",
      linkedTransactionId: "batch_tx_1",
    })
  );
  batch.set(
    aliceRef.collection("recurring").doc("batch_rec_1"),
    validRecurringPayload(ALICE_UID, { category: "Borç", merchant: "Mehmet" })
  );
  await assertSucceeds(batch.commit());

  await assertSucceeds(recCol.doc("rule_1").delete());
});

test("Owner can manage openingHoldings with strict validation and no cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const holdCol = aliceDb.collection("users").doc(ALICE_UID).collection("openingHoldings");
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    holdCol.doc("hold_1").set({
      userId: ALICE_UID,
      ticker: "THYAO",
      lots: 25,
      avgCostPerLotTry: 280.5,
      accountId: "acc_bist",
      accountName: "Midas BIST",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(holdCol.get());
  await assertSucceeds(
    holdCol.doc("hold_1").update({
      lots: 30,
      avgCostPerLotTry: 275.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    holdCol.doc("hold_zero").set({
      userId: ALICE_UID,
      ticker: "BIMAS",
      lots: 0,
      avgCostPerLotTry: 100,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("openingHoldings").doc("hold_1").get()
  );
  await assertSucceeds(holdCol.doc("hold_1").delete());
});

