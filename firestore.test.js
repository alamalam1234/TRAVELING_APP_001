const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_admin_01";
const BOB_UID = "bob_member_02";
const EVE_UID = "eve_outsider_03";
const TRIP_ID = "trip_kyoto_001";
const INVITE_CODE = "MNL901";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = () => new Date(Date.now() - 5000);
const futureDate = () => new Date(Date.now() + 120000);

async function seedTripWithAliceAndBob() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastDate();
    await db.collection("trips").doc(TRIP_ID).set({
      title: "Kyoto Night Monolith",
      destination: "Kyoto, Japan",
      startDate: "2026-12-20",
      endDate: "2026-12-25",
      preferences: "Architecture, coffee, quiet temples",
      inviteCode: INVITE_CODE,
      status: "ACTIVE",
      adminUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      coverPreset: "coastal_fog",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("tripInvites").doc(INVITE_CODE).set({
      tripId: TRIP_ID,
      title: "Kyoto Night Monolith",
      destination: "Kyoto, Japan",
      adminUid: ALICE_UID,
      active: true,
      createdAt: ts,
    });
  });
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

test("Unauthenticated user: denied across all collections", async () => {
  await seedTripWithAliceAndBob();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("trips").doc(TRIP_ID).get());
  await assertFails(unauth.collection("trips").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("tripInvites").doc(INVITE_CODE).get());
});

test("Users PII isolation: owner CRUD succeeds; cross-user & shadow field rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user PII read rejected
  await assertFails(bob.collection("users").doc(ALICE_UID).get());

  // Shadow ghost field rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice V2",
      isVerified: true,
      updatedAt: pastDate(),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Future",
      updatedAt: futureDate(),
    })
  );

  // Valid partial update succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Monochrome",
      updatedAt: pastDate(),
    })
  );
});

test("Trip creation, invite join, member-scoped list query, and terminal COMPLETED lock", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const eve = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = pastDate();

  // Batch create trip + invite code atomically (mirrors Kotlin createTrip)
  const batch = alice.batch();
  batch.set(alice.collection("trips").doc(TRIP_ID), {
    title: "Iceland Basalt Loop",
    destination: "Reykjavik, Iceland",
    startDate: "2026-12-18",
    endDate: "2026-12-22",
    preferences: "Minimalist architecture & hot springs",
    inviteCode: INVITE_CODE,
    status: "PLANNING",
    adminUid: ALICE_UID,
    memberUids: [ALICE_UID],
    memberNames: { [ALICE_UID]: "Alice" },
    coverPreset: "coastal_fog",
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(alice.collection("tripInvites").doc(INVITE_CODE), {
    tripId: TRIP_ID,
    title: "Iceland Basalt Loop",
    destination: "Reykjavik, Iceland",
    adminUid: ALICE_UID,
    active: true,
    createdAt: ts,
  });
  await assertSucceeds(batch.commit());

  // Invite list query is forbidden, direct get succeeds
  await assertFails(bob.collection("tripInvites").get());
  await assertSucceeds(bob.collection("tripInvites").doc(INVITE_CODE).get());

  // Bob joins trip using allowed Action 3 fields
  await assertSucceeds(
    bob.collection("trips").doc(TRIP_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      updatedAt: pastDate(),
    })
  );

  // Member-scoped list query matches Kotlin repository
  await assertSucceeds(
    bob.collection("trips").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Unfiltered list query denied
  await assertFails(bob.collection("trips").get());

  // Outsider Eve cannot read trip
  await assertFails(eve.collection("trips").doc(TRIP_ID).get());

  // Non-admin Bob cannot change trip status to COMPLETED
  await assertFails(
    bob.collection("trips").doc(TRIP_ID).update({
      status: "COMPLETED",
      updatedAt: pastDate(),
    })
  );

  // Admin Alice transitions trip to COMPLETED
  await assertSucceeds(
    alice.collection("trips").doc(TRIP_ID).update({
      status: "COMPLETED",
      updatedAt: pastDate(),
    })
  );

  // Terminal state lock: even Admin cannot mutate COMPLETED trip
  await assertFails(
    alice.collection("trips").doc(TRIP_ID).update({
      title: "Mutated After Complete",
      updatedAt: pastDate(),
    })
  );
});

test("Trip subcollections: chat, itinerary, live locations, expenses", async () => {
  await seedTripWithAliceAndBob();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const eve = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = pastDate();

  // Chat message create + scoped query
  await assertSucceeds(
    bob.collection("trips").doc(TRIP_ID).collection("messages").doc("msg_1").set({
      tripId: TRIP_ID,
      senderUid: BOB_UID,
      senderName: "Bob",
      text: "Landed at Kansai!",
      flagged: false,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
    })
  );
  await assertSucceeds(
    alice
      .collection("trips")
      .doc(TRIP_ID)
      .collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    eve.collection("trips").doc(TRIP_ID).collection("messages").doc("msg_1").get()
  );

  // Itinerary create + query
  await assertSucceeds(
    alice.collection("trips").doc(TRIP_ID).collection("itinerary").doc("stop_1").set({
      tripId: TRIP_ID,
      dayNumber: 1,
      timeSlot: "09:30",
      title: "Fushimi Inari Dawn Walk",
      locationName: "Fushimi Inari Taisha",
      notes: "Arrive early to avoid crowds",
      latitude: 34.9671,
      longitude: 135.7727,
      aiGenerated: true,
      createdByUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
    })
  );

  // Live location create (user can only write own UID doc)
  await assertSucceeds(
    bob.collection("trips").doc(TRIP_ID).collection("locations").doc(BOB_UID).set({
      tripId: TRIP_ID,
      userId: BOB_UID,
      displayName: "Bob",
      latitude: 35.0116,
      longitude: 135.7681,
      accuracyMeters: 12.5,
      sharingActive: true,
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: ts,
    })
  );
  await assertFails(
    bob.collection("trips").doc(TRIP_ID).collection("locations").doc(ALICE_UID).set({
      tripId: TRIP_ID,
      userId: ALICE_UID,
      displayName: "Spoofed",
      latitude: 35.0,
      longitude: 135.0,
      accuracyMeters: 10.0,
      sharingActive: true,
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: ts,
    })
  );

  // Shared expense create + settle
  await assertSucceeds(
    alice.collection("trips").doc(TRIP_ID).collection("expenses").doc("exp_1").set({
      tripId: TRIP_ID,
      title: "Ramen Dinner",
      category: "Dining",
      amountCents: 4800,
      paidByUid: ALICE_UID,
      paidByName: "Alice",
      splitBetweenUids: [ALICE_UID, BOB_UID],
      settled: false,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
    })
  );
  await assertSucceeds(
    bob.collection("trips").doc(TRIP_ID).collection("expenses").doc("exp_1").update({
      settled: true,
    })
  );
});

test("Synchronized Audio Broadcast: admin controls; member reads only; outsider blocked", async () => {
  await seedTripWithAliceAndBob();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const eve = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = pastDate();

  const audioRefAlice = alice.collection("trips").doc(TRIP_ID).collection("sync").doc("audio");
  const audioRefBob = bob.collection("trips").doc(TRIP_ID).collection("sync").doc("audio");
  const audioRefEve = eve.collection("trips").doc(TRIP_ID).collection("sync").doc("audio");

  // Non-admin Bob cannot create broadcast state
  await assertFails(
    audioRefBob.set({
      tripId: TRIP_ID,
      adminUid: BOB_UID,
      trackId: "obsidian_horizon",
      trackTitle: "Obsidian Horizon",
      artist: "Monolith Audio",
      durationMs: 16000,
      playing: true,
      positionMs: 0,
      customTrackLabel: "",
      updatedAt: ts,
    })
  );

  // Admin Alice creates and updates broadcast state
  await assertSucceeds(
    audioRefAlice.set({
      tripId: TRIP_ID,
      adminUid: ALICE_UID,
      trackId: "obsidian_horizon",
      trackTitle: "Obsidian Horizon",
      artist: "Monolith Audio",
      durationMs: 16000,
      playing: true,
      positionMs: 0,
      customTrackLabel: "",
      updatedAt: ts,
    })
  );

  // Member Bob can read synchronized audio state, cannot mutate it
  await assertSucceeds(audioRefBob.get());
  await assertFails(audioRefBob.update({ playing: false, updatedAt: pastDate() }));

  // Outsider Eve cannot read
  await assertFails(audioRefEve.get());
});

test("Moderation Reports, Spoofed Admin Email Block, and Post-Trip Dual Ratings", async () => {
  await seedTripWithAliceAndBob();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const spoofedSupport = testEnv
    .authenticatedContext("spoof_uid", {
      email: "mdalamalamki@gmail.com",
      email_verified: false,
    })
    .firestore();
  const verifiedSupport = testEnv
    .authenticatedContext("support_uid", {
      email: "mdalamalamki@gmail.com",
      email_verified: true,
    })
    .firestore();
  const ts = pastDate();

  // Member Bob submits moderation report
  await assertSucceeds(
    bob.collection("trips").doc(TRIP_ID).collection("reports").doc("rep_1").set({
      tripId: TRIP_ID,
      reporterUid: BOB_UID,
      reporterName: "Bob",
      targetType: "ISSUE",
      targetLabel: "Hotel booking discrepancy",
      reason: "Logistics Conflict",
      details: "Check-in time mismatch for Day 2.",
      status: "OPEN",
      adminResponse: "",
      adminUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unverified spoofed admin email cannot read or update
  await assertFails(
    spoofedSupport.collection("trips").doc(TRIP_ID).collection("reports").doc("rep_1").get()
  );

  // Trip Admin Alice reviews & resolves report
  await assertSucceeds(
    alice.collection("trips").doc(TRIP_ID).collection("reports").doc("rep_1").update({
      status: "RESOLVED",
      adminResponse: "Contacted hotel desk; early check-in confirmed.",
      updatedAt: pastDate(),
    })
  );

  // Verified support admin can read
  await assertSucceeds(
    verifiedSupport.collection("trips").doc(TRIP_ID).collection("reports").doc("rep_1").get()
  );

  // Post-trip dual rating submitted by Bob
  await assertSucceeds(
    bob.collection("trips").doc(TRIP_ID).collection("ratings").doc(BOB_UID).set({
      tripId: TRIP_ID,
      userId: BOB_UID,
      userName: "Bob",
      tripRating: 5,
      tripReview: "Seamless coordination throughout Kyoto.",
      appRating: 5,
      appReview: "Love the monochrome spatial player.",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
    })
  );

  // Invalid rating > 5 rejected
  await assertFails(
    alice.collection("trips").doc(TRIP_ID).collection("ratings").doc(ALICE_UID).set({
      tripId: TRIP_ID,
      userId: ALICE_UID,
      userName: "Alice",
      tripRating: 6,
      tripReview: "Too high",
      appRating: 5,
      appReview: "Great",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
    })
  );
});
