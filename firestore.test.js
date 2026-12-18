const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_001";
const BOB = "bob_uid_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated users cannot read or write any PyCash collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection(`users/${ALICE}/incomes`).get());
  await assertFails(db.collection(`users/${ALICE}/expenses`).get());
  await assertFails(db.collection(`users/${ALICE}/loans`).get());
  await assertFails(db.collection(`users/${ALICE}/goals`).get());
  await assertFails(db.collection(`users/${ALICE}/settings`).get());
  await assertFails(
    db.collection(`users/${ALICE}/incomes`).doc("inc1").set({
      userId: ALICE,
      amount: 5000000,
      description: "Salary",
      date: "2026-12-18",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Cross-user isolation: Bob cannot read, write, update, or delete Alice's records", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE}/expenses/exp1`).set({
      userId: ALICE,
      amount: 250000,
      category: "Food",
      description: "Lunch",
      date: "2026-12-18",
      createdAt: past,
      updatedAt: past,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  await assertFails(bobDb.doc(`users/${ALICE}/expenses/exp1`).get());
  await assertFails(bobDb.collection(`users/${ALICE}/expenses`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE}/expenses/exp1`).update({
      amount: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE}/expenses/exp1`).delete());
});

test("Income CRUD, partial update, immutable createdAt, shadow field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE}/incomes/inc1`).set({
      userId: ALICE,
      amount: 12000000,
      description: "Monthly salary",
      date: "2026-12-01",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List matches repository query
  await assertSucceeds(aliceDb.collection(`users/${ALICE}/incomes`).get());

  // Valid partial update
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE}/incomes/inc1`).update({
      amount: 13500000,
      description: "Updated salary",
      date: "2026-12-01",
      updatedAt: updated,
    })
  );

  // Reject ghost field / @DocumentId 'id' on create
  await assertFails(
    aliceDb.doc(`users/${ALICE}/incomes/inc2`).set({
      id: "inc2",
      userId: ALICE,
      amount: 1000,
      description: "Bad",
      date: "2026-12-01",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    aliceDb.doc(`users/${ALICE}/incomes/inc1`).update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject non-positive amount
  await assertFails(
    aliceDb.doc(`users/${ALICE}/incomes/inc3`).set({
      userId: ALICE,
      amount: 0,
      description: "Zero",
      date: "2026-12-01",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE}/incomes/inc4`).set({
      userId: ALICE,
      amount: 1000,
      description: "Future",
      date: "2026-12-01",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(aliceDb.doc(`users/${ALICE}/incomes/inc1`).delete());
});

test("Expense validation rejects empty category or oversized description", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE}/expenses/e1`).set({
      userId: ALICE,
      amount: 350000,
      category: "Groceries",
      description: "Weekly market",
      date: "2026-12-18",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE}/expenses/e2`).set({
      userId: ALICE,
      amount: 10000,
      category: "",
      description: "No category",
      date: "2026-12-18",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE}/expenses/e3`).set({
      userId: ALICE,
      amount: 10000,
      category: "Food",
      description: "x".repeat(301),
      date: "2026-12-18",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Loan state transitions and terminal lock after completion", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE}/loans/l1`).set({
      userId: ALICE,
      name: "Car Loan",
      amount: 100000000,
      monthlyPayment: 5000000,
      remainingMonths: 1,
      interestRate: 18.5,
      startDate: "2026-01-01",
      endDate: "2027-01-01",
      status: "active",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Inconsistent remainingMonths vs status rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE}/loans/l2`).set({
      userId: ALICE,
      name: "Bad Loan",
      amount: 50000000,
      monthlyPayment: 5000000,
      remainingMonths: 0,
      interestRate: 0,
      startDate: "2026-01-01",
      endDate: "2026-01-01",
      status: "active",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Pay final installment -> completed
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE}/loans/l1`).update({
      remainingMonths: 0,
      status: "completed",
      updatedAt: updated,
    })
  );

  // Completed loan is locked from updates (terminal state)
  await assertFails(
    aliceDb.doc(`users/${ALICE}/loans/l1`).update({
      remainingMonths: 5,
      status: "active",
      updatedAt: updated,
    })
  );

  // Owner can still delete completed loan
  await assertSucceeds(aliceDb.doc(`users/${ALICE}/loans/l1`).delete());
});

test("Goals and budget settings CRUD and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE}/goals/g1`).set({
      userId: ALICE,
      subject: "Emergency Fund",
      targetAmount: 50000000,
      achieved: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE}/goals/g1`).update({
      achieved: true,
      updatedAt: updated,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE}/settings/budget`).set({
      userId: ALICE,
      monthlyBudget: 15000000,
      baseCurrency: "IRR",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject lowercase currency code
  await assertFails(
    aliceDb.doc(`users/${ALICE}/settings/budget`).update({
      baseCurrency: "usd",
      updatedAt: updated,
    })
  );
});
