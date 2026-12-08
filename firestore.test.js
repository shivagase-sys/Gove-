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

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function makeValidProfile(uid) {
  const ts = pastDate(5000);
  return {
    userId: uid,
    displayName: "Aarav",
    preferredLanguage: "hinglish",
    ageConfirmed18Plus: true,
    safetyPledgeClaimed: false,
    coinBalance: 150,
    totalEarned: 150,
    totalSpent: 0,
    giftsSentCount: 0,
    giftsReceivedCount: 0,
    dailyStreak: 0,
    selectedFilter: "GLOW",
    createdAt: ts,
    updatedAt: ts,
  };
}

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

test("Unauthenticated user is denied on all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(makeValidProfile(ALICE_UID)));
  await assertFails(unauthDb.collection("match_rooms").where("status", "==", "waiting").get());
  await assertFails(unauthDb.collection("safety_reports").where("reporterId", "==", ALICE_UID).get());
});

test("User profile creation enforces 150 initial coins and rejects forged wallet or ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(makeValidProfile(ALICE_UID)));

  // Forged coin balance must fail
  const forged = makeValidProfile(BOB_UID);
  forged.coinBalance = 99999;
  forged.totalEarned = 99999;
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(BOB_UID).set(forged));

  // Ghost field must fail
  const shadow = makeValidProfile(CHARLIE_UID);
  shadow.isAdmin = true;
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  await assertFails(charlieDb.collection("users").doc(CHARLIE_UID).set(shadow));

  // Cross-user read/write must fail
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("Virtual currency earn, purchase, gift spend, and immutable transaction ledger work securely", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(makeValidProfile(ALICE_UID)));

  // Daily check-in +50 coins
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coinBalance: 200,
      totalEarned: 200,
      dailyStreak: 1,
      lastDailyClaimAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // One-time safety pledge +75 coins
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coinBalance: 275,
      totalEarned: 275,
      safetyPledgeClaimed: true,
      ageConfirmed18Plus: true,
      updatedAt: pastDate(900),
    })
  );
  // Resetting safetyPledgeClaimed back to false must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coinBalance: 350,
      totalEarned: 350,
      safetyPledgeClaimed: false,
      ageConfirmed18Plus: true,
      updatedAt: pastDate(800),
    })
  );

  // Coin pack top-up +350 coins
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coinBalance: 625,
      totalEarned: 625,
      updatedAt: pastDate(700),
    })
  );

  // Forging > 2000 coins in one step must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coinBalance: 5000,
      totalEarned: 5000,
      updatedAt: pastDate(600),
    })
  );

  // Gift spend (-50 coins)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coinBalance: 575,
      totalSpent: 50,
      giftsSentCount: 1,
      updatedAt: pastDate(500),
    })
  );

  // Immutable transaction ledger create succeeds, update/delete fail
  const txRef = aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1");
  await assertSucceeds(
    txRef.set({
      userId: ALICE_UID,
      txType: "GIFT_SENT",
      direction: "DEBIT",
      coins: 50,
      title: "Sent Sparkle Crown",
      giftId: "crown",
      roomId: "room_1",
      createdAt: pastDate(400),
    })
  );
  await assertFails(txRef.update({ coins: 1 }));
  await assertFails(txRef.delete());

  // Subcollection list succeeds for owner, fails for other user
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").get());
});

test("Match rooms queue queries, join flow, denormalized messages, and terminal lock work properly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(3000);

  // Alice creates a waiting RANDOM_MATCH room
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_1").set({
      hostUid: ALICE_UID,
      hostName: "Aarav",
      hostLanguage: "hinglish",
      memberUids: [ALICE_UID],
      status: "waiting",
      mode: "RANDOM_MATCH",
      totalGiftsCoins: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered queue query succeeds; unfiltered query fails
  await assertSucceeds(
    bobDb.collection("match_rooms").where("status", "==", "waiting").where("mode", "==", "RANDOM_MATCH").get()
  );
  await assertFails(bobDb.collection("match_rooms").get());

  // Bob joins room_1
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("room_1").update({
      guestUid: BOB_UID,
      guestName: "Diya",
      memberUids: [ALICE_UID, BOB_UID],
      status: "active",
      updatedAt: pastDate(2000),
    })
  );

  // Member query succeeds
  await assertSucceeds(
    aliceDb.collection("match_rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Alice sends a chat message + gift in room_1
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_1").collection("messages").doc("msg_1").set({
      roomId: "room_1",
      authorUid: ALICE_UID,
      senderRole: "USER",
      senderName: "Aarav",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "GIFT",
      text: "Sent Sparkle Crown (50 Coins)",
      giftId: "crown",
      giftName: "Sparkle Crown",
      giftCoins: 50,
      moderationStatus: "CLEAN",
      createdAt: pastDate(1500),
    })
  );

  // Charlie (non-member) cannot read msg_1, query Alice's messages, query unfiltered, or write messages in room_1
  await assertFails(
    charlieDb.collection("match_rooms").doc("room_1").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("match_rooms").doc("room_1").collection("messages").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    charlieDb.collection("match_rooms").doc("room_1").collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("match_rooms").doc("room_1").collection("messages").doc("msg_2").set({
      roomId: "room_1",
      authorUid: CHARLIE_UID,
      senderRole: "USER",
      senderName: "Charlie",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      messageType: "TEXT",
      text: "Intruder",
      moderationStatus: "CLEAN",
      createdAt: pastDate(1200),
    })
  );

  // Bob updates room totalGiftsCoins
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("room_1").update({
      totalGiftsCoins: 50,
      updatedAt: pastDate(1000),
    })
  );

  // Alice ends the room (terminal lock)
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_1").update({
      status: "ended",
      updatedAt: pastDate(800),
    })
  );

  // Further updates after 'ended' must fail
  await assertFails(
    bobDb.collection("match_rooms").doc("room_1").update({
      totalGiftsCoins: 100,
      updatedAt: pastDate(500),
    })
  );
});

test("Safety reports and blocked users enforce reporter and owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked_users").doc(BOB_UID).set({
      userId: ALICE_UID,
      blockedUserId: BOB_UID,
      blockedName: "Bob",
      reason: "Inappropriate behavior",
      createdAt: pastDate(1000),
    })
  );
  // Cannot block self
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      blockedUserId: ALICE_UID,
      blockedName: "Self",
      reason: "Test",
      createdAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("safety_reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      reportedUserId: BOB_UID,
      roomId: "room_1",
      reason: "Harassment",
      details: "Abusive language during call",
      aiSeverity: "HIGH",
      status: "ACTION_TAKEN",
      createdAt: pastDate(1000),
    })
  );

  await assertSucceeds(aliceDb.collection("safety_reports").where("reporterId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("safety_reports").get());
  await assertFails(bobDb.collection("safety_reports").doc("rep_1").get());
});
