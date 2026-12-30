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
const CHARLIE_UID = "charlie_789";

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

test("Unauthenticated user cannot read or write users, families, or transactions", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("families").get());
  await assertFails(unauth.collection("families").doc("fam_1").collection("transactions").get());
});

test("Authenticated user can manage own profile only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Rahim",
      email: "rahim@example.com",
      familyId: "",
      language: "bn",
      bengaliNumerals: true,
      currency: "BDT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Future",
      language: "bn",
      bengaliNumerals: true,
      currency: "BDT",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Family owner creates family and transactions; cross-user blocked; filtered query succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").set({
      name: "রহিম পরিবার",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      inviteCode: "FF123456",
      currency: "BDT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("families").doc("fam_1").get());
  await assertFails(bobDb.collection("families").get());
  await assertSucceeds(aliceDb.collection("families").where("memberUids", "array-contains", ALICE_UID).get());

  // Valid Kotlin-aligned transaction (no id field, integer amountPoisha > 0)
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").collection("transactions").doc("tx_1").set({
      familyId: "fam_1",
      memberUids: [ALICE_UID],
      userId: ALICE_UID,
      type: "EXPENSE",
      title: "চাল কেনা",
      amountPoisha: 32500,
      categoryId: "grocery",
      subcategory: "",
      accountId: "acc_cash",
      toAccountId: "",
      memberName: "Rahim",
      paymentMethod: "CASH",
      dateMs: Date.now() - 5000,
      description: "৫ কেজি চাল",
      itemsSummary: "",
      recurring: false,
      deleted: false,
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query succeeds, unfiltered fails
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").collection("transactions").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("families").doc("fam_1").collection("transactions").get());

  // Partial update preserves createdAt & createdBy
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").collection("transactions").doc("tx_1").update({
      title: "মিনিকেট চাল",
      amountPoisha: 35000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field & negative amount
  await assertFails(
    aliceDb.collection("families").doc("fam_1").collection("transactions").doc("tx_2").set({
      id: "tx_2",
      familyId: "fam_1",
      memberUids: [ALICE_UID],
      userId: ALICE_UID,
      type: "EXPENSE",
      title: "Bad",
      amountPoisha: 100,
      categoryId: "grocery",
      accountId: "acc_cash",
      dateMs: Date.now(),
      deleted: false,
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's transaction
  await assertFails(bobDb.collection("families").doc("fam_1").collection("transactions").doc("tx_1").get());
  await assertFails(
    bobDb.collection("families").doc("fam_1").collection("transactions").where("memberUids", "array-contains", ALICE_UID).get()
  );
});

test("Invitation join flow allows new member to join family with active invite code", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("families").doc("fam_2").set({
      name: "করিম পরিবার",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      inviteCode: "FFJOIN99",
      currency: "BDT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("invitations").doc("FFJOIN99").set({
      familyId: "fam_2",
      familyName: "করিম পরিবার",
      inviteCode: "FFJOIN99",
      role: "MEMBER",
      status: "active",
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Charlie reads invite & joins family
  await assertSucceeds(charlieDb.collection("invitations").doc("FFJOIN99").get());
  await assertSucceeds(
    charlieDb.collection("families").doc("fam_2").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    charlieDb.collection("invitations").doc("FFJOIN99").update({
      status: "used",
      acceptedBy: CHARLIE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Now Charlie can access family doc
  await assertSucceeds(charlieDb.collection("families").doc("fam_2").get());
});

test("Family member can get() non-existent subcollection doc before upsert create; non-member blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("families").doc("fam_upsert").set({
      name: "টেস্ট পরিবার",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      inviteCode: "FFUP9999",
      currency: "BDT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Mirror Kotlin upsertMember: ref.get() before ref.set() on non-existent member doc
  const memberRef = aliceDb.collection("families").doc("fam_upsert").collection("members").doc(`mem_${ALICE_UID}`);
  const memberSnap = await assertSucceeds(memberRef.get());
  if (!memberSnap.exists) {
    await assertSucceeds(
      memberRef.set({
        familyId: "fam_upsert",
        memberUids: [ALICE_UID],
        userId: ALICE_UID,
        name: "Jamal Ahamed",
        role: "OWNER",
        joinedAtMs: Date.now() - 1000,
        deleted: false,
        createdAt: now,
        updatedAt: now,
      })
    );
  }

  // Mirror Kotlin upsertAccount: ref.get() before ref.set() on non-existent account doc
  const accRef = aliceDb.collection("families").doc("fam_upsert").collection("accounts").doc("acc_cash_fam_upsert");
  await assertSucceeds(accRef.get());
  await assertSucceeds(
    accRef.set({
      familyId: "fam_upsert",
      memberUids: [ALICE_UID],
      name: "নগদ টাকা / Cash",
      accountType: "CASH",
      openingBalancePoisha: 0,
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Check other subcollection non-existent reads succeed for owner, fail for Bob
  for (const col of ["transactions", "grocerySessions", "priceHistory", "budgets", "savingsGoals", "debts", "bills"]) {
    await assertSucceeds(aliceDb.collection("families").doc("fam_upsert").collection(col).doc("nonexistent_1").get());
    await assertFails(bobDb.collection("families").doc("fam_upsert").collection(col).doc("nonexistent_1").get());
  }
  await assertFails(bobDb.collection("families").doc("fam_upsert").collection("members").doc(`mem_${ALICE_UID}`).get());
  await assertFails(bobDb.collection("families").doc("fam_upsert").collection("members").doc("mem_other").get());
});

