const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const crypto = require("node:crypto");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";

const ALICE_UID = "alice_owner_101";
const ALICE_EMAIL = "alice@familyfeast.test";
const BOB_UID = "bob_member_202";
const BOB_EMAIL = "bob@familyfeast.test";
const CHARLIE_UID = "charlie_outsider_303";
const CHARLIE_EMAIL = "charlie@familyfeast.test";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function sha256(str) {
  return crypto.createHash("sha256").update(str, "utf8").digest("hex");
}

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 72 * 60 * 60 * 1000) {
  return new Date(Date.now() + msAhead);
}

function userProfilePayload(uid, email, displayName) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    email,
    displayName,
    avatarUrl: "",
    activeFamilyId: "",
    unitSystem: "metric",
    themeMode: "dark",
    dietaryTags: [],
    allergens: [],
    createdAt: ts,
    updatedAt: ts,
  };
}

function authedDb(uid, email, emailVerified = true) {
  return testEnv
    .authenticatedContext(uid, {
      email,
      email_verified: emailVerified,
    })
    .firestore();
}

async function seedFamilyWithOwner(familyId, ownerUid, ownerEmail, ownerName = "Alice") {
  const ts = pastDate(20000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ownerUid).set(userProfilePayload(ownerUid, ownerEmail, ownerName));
    await db.collection("families").doc(familyId).set({
      name: "Sunday Pasta Crew",
      description: "Heirloom Italian dinners",
      avatarEmoji: "🍲",
      accentColor: "#8B5CF6",
      ownerId: ownerUid,
      memberUids: [ownerUid],
      memberCount: 1,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("families").doc(familyId).collection("members").doc(ownerUid).set({
      userId: ownerUid,
      familyId,
      ownerId: ownerUid,
      displayName: ownerName,
      email: ownerEmail,
      avatarUrl: "",
      role: "owner",
      joinedAt: ts,
      updatedAt: ts,
    });
  });
}

async function seedFamilyWithTwoMembers(familyId, bobRole = "editor") {
  const ts = pastDate(20000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(userProfilePayload(ALICE_UID, ALICE_EMAIL, "Alice"));
    await db.collection("users").doc(BOB_UID).set(userProfilePayload(BOB_UID, BOB_EMAIL, "Bob"));
    await db.collection("families").doc(familyId).set({
      name: "Sunday Pasta Crew",
      description: "Heirloom Italian dinners",
      avatarEmoji: "🍲",
      accentColor: "#8B5CF6",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("families").doc(familyId).collection("members").doc(ALICE_UID).set({
      userId: ALICE_UID,
      familyId,
      ownerId: ALICE_UID,
      displayName: "Alice",
      email: ALICE_EMAIL,
      avatarUrl: "",
      role: "owner",
      joinedAt: ts,
      updatedAt: ts,
    });
    await db.collection("families").doc(familyId).collection("members").doc(BOB_UID).set({
      userId: BOB_UID,
      familyId,
      ownerId: ALICE_UID,
      displayName: "Bob",
      email: BOB_EMAIL,
      avatarUrl: "",
      role: bobRole,
      joinedAt: ts,
      updatedAt: ts,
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

// =============================================================================
// 1. UNAUTHENTICATED DEFAULT-DENY ENFORCEMENT
// =============================================================================
test("Unauthenticated requests are denied across all collections", async () => {
  await seedFamilyWithOwner("fam_alpha", ALICE_UID, ALICE_EMAIL);
  const unauth = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").get());
  await assertFails(unauth.collection("families").doc("fam_alpha").get());
  await assertFails(unauth.collection("families").get());
  await assertFails(unauth.collection("families").doc("fam_alpha").collection("members").doc(ALICE_UID).get());
  await assertFails(unauth.collection("invitations").get());
  await assertFails(unauth.collection("unknown_collection").doc("doc_1").set({ hello: "world" }));
});

// =============================================================================
// 2. PRIVATE USER PROFILES & SCHEMA VALIDATION
// =============================================================================
test("User profile: owner creates & updates valid profile; cross-user & malformed payloads fail", async () => {
  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobDb = authedDb(BOB_UID, BOB_EMAIL);

  // Valid Kotlin create payload (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(userProfilePayload(ALICE_UID, ALICE_EMAIL, "Alice"))
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Chef Alice",
      unitSystem: "imperial",
      themeMode: "light",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user isolation: Bob cannot read, list, or edit Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: pastDate(1000) })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject unexpected @DocumentId `id` field on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      ...userProfilePayload(BOB_UID, BOB_EMAIL, "Bob"),
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...userProfilePayload(BOB_UID, BOB_EMAIL, "Bob"),
      createdAt: futureDate(60000),
      updatedAt: futureDate(60000),
    })
  );
});

// =============================================================================
// 3. MULTI-FAMILY CREATION & CROSS-FAMILY ISOLATION
// =============================================================================
test("Atomic family workspace creation succeeds and supports multiple families per user", async () => {
  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(userProfilePayload(ALICE_UID, ALICE_EMAIL, "Alice"))
  );

  for (const famId of ["fam_one", "fam_two"]) {
    const ts = pastDate(2000);
    const batch = aliceDb.batch();
    const famRef = aliceDb.collection("families").doc(famId);
    batch.set(famRef, {
      name: `Kitchen ${famId}`,
      description: "Shared cookbook",
      avatarEmoji: "🥘",
      accentColor: "#FF3D68",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      memberCount: 1,
      createdAt: ts,
      updatedAt: ts,
    });
    batch.set(famRef.collection("members").doc(ALICE_UID), {
      userId: ALICE_UID,
      familyId: famId,
      ownerId: ALICE_UID,
      displayName: "Alice",
      email: ALICE_EMAIL,
      avatarUrl: "",
      role: "owner",
      joinedAt: ts,
      updatedAt: ts,
    });
    batch.set(famRef.collection("activityLogs").doc(`log_${famId}`), {
      familyId: famId,
      ownerId: ALICE_UID,
      actorUid: ALICE_UID,
      actorName: "Alice",
      actionType: "family_created",
      summary: `Created family workspace "${famId}"`,
      createdAt: ts,
    });
    batch.update(aliceDb.collection("users").doc(ALICE_UID), {
      activeFamilyId: famId,
      updatedAt: ts,
    });
    await assertSucceeds(batch.commit());
  }

  // Matches Kotlin query: collection("families").whereArrayContains("memberUids", uid)
  await assertSucceeds(
    aliceDb.collection("families").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Unfiltered collection scan MUST fail
  await assertFails(aliceDb.collection("families").get());

  // Cross-family isolation: Charlie cannot read or modify Alice's families
  const charlieDb = authedDb(CHARLIE_UID, CHARLIE_EMAIL);
  await assertFails(charlieDb.collection("families").doc("fam_one").get());
  await assertFails(charlieDb.collection("families").doc("fam_one").collection("members").doc(ALICE_UID).get());
  await assertFails(
    charlieDb.collection("families").doc("fam_one").update({ name: "Hijacked", updatedAt: pastDate(1000) })
  );
});

test("Creating a family without atomic owner membership or spoofing ownerId fails", async () => {
  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const ts = pastDate(2000);

  // Standalone family doc without atomic /members/{uid} fails
  await assertFails(
    aliceDb.collection("families").doc("fam_orphan").set({
      name: "Orphan Family",
      description: "",
      avatarEmoji: "🍲",
      accentColor: "#8B5CF6",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      memberCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Spoofing ownerId fails
  await assertFails(
    aliceDb.collection("families").doc("fam_spoof").set({
      name: "Spoof Family",
      description: "",
      avatarEmoji: "🍲",
      accentColor: "#8B5CF6",
      ownerId: BOB_UID,
      memberUids: [BOB_UID],
      memberCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

// =============================================================================
// 4. INVITATIONS: SINGLE-USE, EXPIRY, VERIFIED EMAIL & ANTI-ESCALATION
// =============================================================================
test("Owner creates targeted invitation; invitee accepts atomically with locked role; replay & escalation blocked", async () => {
  await seedFamilyWithOwner("fam_invite", ALICE_UID, ALICE_EMAIL);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set(userProfilePayload(BOB_UID, BOB_EMAIL, "Bob"));
  });

  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobDb = authedDb(BOB_UID, BOB_EMAIL, true);
  const bobUnverifiedDb = authedDb(BOB_UID, BOB_EMAIL, false);
  const charlieDb = authedDb(CHARLIE_UID, CHARLIE_EMAIL, true);

  const code = "FF-9K4P-X7M2-Q8R5";
  const tokenHash = sha256(code);
  const inviteId = `inv_${tokenHash.slice(0, 32)}`;
  const ts = pastDate(3000);

  // Owner creates pending VIEWER invite for bob@familyfeast.test
  await assertSucceeds(
    aliceDb.collection("invitations").doc(inviteId).set({
      familyId: "fam_invite",
      familyName: "Sunday Pasta Crew",
      ownerId: ALICE_UID,
      invitedByUid: ALICE_UID,
      invitedByName: "Alice",
      inviteeEmail: BOB_EMAIL,
      role: "viewer",
      tokenHash,
      inviteCode: code,
      status: "pending",
      expiresAt: futureDate(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner queries sent invites; Bob queries verified incoming invites
  await assertSucceeds(aliceDb.collection("invitations").where("ownerId", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("invitations").where("inviteeEmail", "==", BOB_EMAIL).get());

  // Unverified email & outsider Charlie cannot read Bob's targeted invite
  await assertFails(bobUnverifiedDb.collection("invitations").doc(inviteId).get());
  await assertFails(charlieDb.collection("invitations").doc(inviteId).get());

  // PRIVILEGE ESCALATION ATTEMPT: Bob tries to join as 'editor' (or 'owner') on a 'viewer' invite -> MUST FAIL
  for (const escalatedRole of ["editor", "owner"]) {
    const badBatch = bobDb.batch();
    badBatch.update(bobDb.collection("invitations").doc(inviteId), {
      status: "accepted",
      acceptedByUid: BOB_UID,
      updatedAt: pastDate(1000),
    });
    badBatch.set(
      bobDb.collection("families").doc("fam_invite").collection("members").doc(BOB_UID),
      {
        userId: BOB_UID,
        familyId: "fam_invite",
        ownerId: ALICE_UID,
        displayName: "Bob",
        email: BOB_EMAIL,
        avatarUrl: "",
        role: escalatedRole,
        inviteId,
        joinedAt: pastDate(1000),
        updatedAt: pastDate(1000),
      }
    );
    badBatch.update(bobDb.collection("families").doc("fam_invite"), {
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      updatedAt: pastDate(1000),
    });
    await assertFails(badBatch.commit());
  }

  // VALID ATOMIC ACCEPTANCE with exact role 'viewer'
  const okBatch = bobDb.batch();
  okBatch.update(bobDb.collection("invitations").doc(inviteId), {
    status: "accepted",
    acceptedByUid: BOB_UID,
    updatedAt: pastDate(1000),
  });
  okBatch.set(
    bobDb.collection("families").doc("fam_invite").collection("members").doc(BOB_UID),
    {
      userId: BOB_UID,
      familyId: "fam_invite",
      ownerId: ALICE_UID,
      displayName: "Bob",
      email: BOB_EMAIL,
      avatarUrl: "",
      role: "viewer",
      inviteId,
      joinedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    }
  );
  okBatch.update(bobDb.collection("families").doc("fam_invite"), {
    memberUids: [ALICE_UID, BOB_UID],
    memberCount: 2,
    updatedAt: pastDate(1000),
  });
  okBatch.set(
    bobDb.collection("families").doc("fam_invite").collection("activityLogs").doc("log_join_bob"),
    {
      familyId: "fam_invite",
      ownerId: ALICE_UID,
      actorUid: BOB_UID,
      actorName: "Bob",
      actionType: "member_joined",
      summary: "Bob joined as Viewer",
      createdAt: pastDate(1000),
    }
  );
  okBatch.update(bobDb.collection("users").doc(BOB_UID), {
    activeFamilyId: "fam_invite",
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(okBatch.commit());

  // SINGLE-USE TERMINAL LOCK: accepted invite cannot be reused, rejected, or revoked
  await assertFails(
    aliceDb.collection("invitations").doc(inviteId).update({
      status: "revoked",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    charlieDb.collection("invitations").doc(inviteId).update({
      status: "accepted",
      acceptedByUid: CHARLIE_UID,
      updatedAt: pastDate(500),
    })
  );
});

test("Expired invitations cannot be accepted; invitee reject & owner revoke enforce terminal lock", async () => {
  await seedFamilyWithOwner("fam_exp", ALICE_UID, ALICE_EMAIL);
  const expiredCode = "FF-EXPD-1111-2222";
  const expiredId = `inv_${sha256(expiredCode).slice(0, 32)}`;
  const rejectCode = "FF-REJT-3333-4444";
  const rejectId = `inv_${sha256(rejectCode).slice(0, 32)}`;
  const revokeCode = "FF-REVK-5555-6666";
  const revokeId = `inv_${sha256(revokeCode).slice(0, 32)}`;
  const ts = pastDate(50000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("invitations").doc(expiredId).set({
      familyId: "fam_exp",
      familyName: "Sunday Pasta Crew",
      ownerId: ALICE_UID,
      invitedByUid: ALICE_UID,
      invitedByName: "Alice",
      inviteeEmail: "",
      role: "editor",
      tokenHash: sha256(expiredCode),
      inviteCode: expiredCode,
      status: "pending",
      expiresAt: pastDate(5000), // already expired!
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("invitations").doc(rejectId).set({
      familyId: "fam_exp",
      familyName: "Sunday Pasta Crew",
      ownerId: ALICE_UID,
      invitedByUid: ALICE_UID,
      invitedByName: "Alice",
      inviteeEmail: BOB_EMAIL,
      role: "editor",
      tokenHash: sha256(rejectCode),
      inviteCode: rejectCode,
      status: "pending",
      expiresAt: futureDate(),
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("invitations").doc(revokeId).set({
      familyId: "fam_exp",
      familyName: "Sunday Pasta Crew",
      ownerId: ALICE_UID,
      invitedByUid: ALICE_UID,
      invitedByName: "Alice",
      inviteeEmail: "",
      role: "viewer",
      tokenHash: sha256(revokeCode),
      inviteCode: revokeCode,
      status: "pending",
      expiresAt: futureDate(),
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobDb = authedDb(BOB_UID, BOB_EMAIL);

  // Expired secret code cannot be read or accepted
  await assertFails(bobDb.collection("invitations").doc(expiredId).get());
  await assertFails(
    bobDb.collection("invitations").doc(expiredId).update({
      status: "accepted",
      acceptedByUid: BOB_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Bob rejects pending invite -> succeeds, then locked
  await assertSucceeds(
    bobDb.collection("invitations").doc(rejectId).update({
      status: "rejected",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("invitations").doc(rejectId).update({
      status: "accepted",
      acceptedByUid: BOB_UID,
      updatedAt: pastDate(500),
    })
  );

  // Owner revokes pending secret code -> succeeds, then Bob cannot accept
  await assertSucceeds(
    aliceDb.collection("invitations").doc(revokeId).update({
      status: "revoked",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("invitations").doc(revokeId).get());
});

// =============================================================================
// 5. SERVER-SIDE RBAC: OWNER vs EDITOR vs VIEWER, LEAVE, TRANSFER, DELETE, AUDIT
// =============================================================================
test("RBAC: Editor/Viewer cannot edit family, invite, change roles, or remove members; Owner can", async () => {
  await seedFamilyWithTwoMembers("fam_rbac", "editor");
  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobDb = authedDb(BOB_UID, BOB_EMAIL);

  // Editor Bob cannot edit family details
  await assertFails(
    bobDb.collection("families").doc("fam_rbac").update({
      name: "Bob Took Over",
      updatedAt: pastDate(1000),
    })
  );

  // Editor Bob cannot self-escalate own role to owner
  await assertFails(
    bobDb.collection("families").doc("fam_rbac").collection("members").doc(BOB_UID).update({
      role: "owner",
      updatedAt: pastDate(1000),
    })
  );

  // Editor Bob cannot create invitations
  const code = "FF-NOPE-1234-5678";
  await assertFails(
    bobDb.collection("invitations").doc(`inv_${sha256(code).slice(0, 32)}`).set({
      familyId: "fam_rbac",
      familyName: "Sunday Pasta Crew",
      ownerId: ALICE_UID,
      invitedByUid: BOB_UID,
      invitedByName: "Bob",
      inviteeEmail: CHARLIE_EMAIL,
      role: "viewer",
      tokenHash: sha256(code),
      inviteCode: code,
      status: "pending",
      expiresAt: futureDate(),
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Editor Bob cannot remove Alice
  await assertFails(
    bobDb.collection("families").doc("fam_rbac").collection("members").doc(ALICE_UID).delete()
  );

  // Owner Alice edits family details -> succeeds
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_rbac").update({
      name: "Sunday Pasta & Pizza Crew",
      description: "Updated tagline",
      updatedAt: pastDate(1000),
    })
  );

  // Owner Alice changes Bob's role from editor to viewer -> succeeds
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_rbac").collection("members").doc(BOB_UID).update({
      role: "viewer",
      updatedAt: pastDate(1000),
    })
  );

  // Owner Alice removes Bob atomically -> succeeds
  const removeBatch = aliceDb.batch();
  removeBatch.delete(aliceDb.collection("families").doc("fam_rbac").collection("members").doc(BOB_UID));
  removeBatch.update(aliceDb.collection("families").doc("fam_rbac"), {
    memberUids: [ALICE_UID],
    memberCount: 1,
    updatedAt: pastDate(500),
  });
  await assertSucceeds(removeBatch.commit());
});

test("Non-owner can leave atomically; Owner transfers ownership atomically; Sole owner deletes workspace", async () => {
  await seedFamilyWithTwoMembers("fam_leave", "viewer");
  const bobDb = authedDb(BOB_UID, BOB_EMAIL);
  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);

  // Bob (non-owner) leaves atomically
  const leaveBatch = bobDb.batch();
  leaveBatch.delete(bobDb.collection("families").doc("fam_leave").collection("members").doc(BOB_UID));
  leaveBatch.update(bobDb.collection("families").doc("fam_leave"), {
    memberUids: [ALICE_UID],
    memberCount: 1,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(leaveBatch.commit());

  // Now Alice is sole owner and deletes solo workspace atomically
  const deleteBatch = aliceDb.batch();
  deleteBatch.delete(aliceDb.collection("families").doc("fam_leave").collection("members").doc(ALICE_UID));
  deleteBatch.delete(aliceDb.collection("families").doc("fam_leave"));
  await assertSucceeds(deleteBatch.commit());

  // Ownership transfer on a 2-member workspace
  await seedFamilyWithTwoMembers("fam_xfer", "editor");
  const xferBatch = aliceDb.batch();
  xferBatch.update(aliceDb.collection("families").doc("fam_xfer"), {
    ownerId: BOB_UID,
    updatedAt: pastDate(1000),
  });
  xferBatch.update(aliceDb.collection("families").doc("fam_xfer").collection("members").doc(BOB_UID), {
    role: "owner",
    ownerId: BOB_UID,
    updatedAt: pastDate(1000),
  });
  xferBatch.update(aliceDb.collection("families").doc("fam_xfer").collection("members").doc(ALICE_UID), {
    role: "editor",
    ownerId: BOB_UID,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(xferBatch.commit());

  // Activity logs are strictly append-only (no update or delete)
  const logRef = bobDb.collection("families").doc("fam_xfer").collection("activityLogs").doc("log_append_1");
  await assertSucceeds(
    logRef.set({
      familyId: "fam_xfer",
      ownerId: BOB_UID,
      actorUid: BOB_UID,
      actorName: "Bob",
      actionType: "ownership_transferred",
      summary: "Bob accepted workspace ownership",
      createdAt: pastDate(1000),
    })
  );
  await assertFails(logRef.update({ summary: "Tampered audit log" }));
  await assertFails(logRef.delete());
});

// =============================================================================
// 6. PHASE 3: RECIPES, DRAFTS, MEDIA, IMMUTABLE VERSIONS, COLLECTIONS & SHOPPING
// =============================================================================
function recipePayload(familyId, authorUid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    familyId,
    title: "Grandma's Butter Chicken",
    shortDescription: "Rich heirloom tomato gravy with smoky charred chicken.",
    cuisine: "Indian",
    mealCategory: "Dinner",
    prepMinutes: 25,
    cookMinutes: 35,
    totalMinutes: 60,
    servings: 4,
    difficulty: "Medium",
    ingredients: [
      { id: "ing_1", groupName: "Marinade", name: "Chicken Thighs", quantity: 600, unit: "g", prepNote: "cubed", optional: false, sortOrder: 0 },
      { id: "ing_2", groupName: "Sauce", name: "Tomatoes", quantity: 4, unit: "pieces", prepNote: "pureed", optional: false, sortOrder: 1 },
    ],
    steps: [
      { id: "stp_1", stepNumber: 1, instruction: "Marinate chicken in spiced yogurt.", durationMinutes: 20, note: "Overnight is best", photoMediaId: "" },
      { id: "stp_2", stepNumber: 2, instruction: "Simmer tomato gravy with butter.", durationMinutes: 15, note: "Low heat", photoMediaId: "" },
    ],
    tags: ["sunday", "heirloom"],
    dietaryLabels: ["Gluten-Free"],
    contributorUid: authorUid,
    contributorName: "Alice",
    familyStory: "Passed down from Nani's 1978 notebook.",
    sourceInfo: "Family Kitchen Binder",
    status: "published",
    coverMediaId: "",
    coverImageData: "",
    currentVersion: 1,
    favoriteCount: 0,
    createdByUid: authorUid,
    updatedByUid: authorUid,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function versionPayload(familyId, recipeId, editorUid, versionNumber = 1) {
  return {
    familyId,
    recipeId,
    versionNumber,
    editedByUid: editorUid,
    editorName: "Alice",
    changeSummary: versionNumber === 1 ? "Created initial published recipe" : "Updated Ingredients, Instructions",
    changedSections: versionNumber === 1 ? ["Initial Version"] : ["Ingredients", "Instructions"],
    snapshotTitle: "Grandma's Butter Chicken",
    snapshotDescription: "Rich heirloom tomato gravy",
    snapshotServings: 4,
    snapshotPrepMinutes: 25,
    snapshotCookMinutes: 35,
    snapshotDifficulty: "Medium",
    snapshotCuisine: "Indian",
    snapshotMealCategory: "Dinner",
    snapshotFamilyStory: "Passed down from Nani.",
    snapshotSourceInfo: "Binder",
    snapshotCoverImageData: "",
    snapshotIngredients: [{ id: "ing_1", name: "Chicken", quantity: 600, unit: "g" }],
    snapshotSteps: [{ id: "stp_1", stepNumber: 1, instruction: "Simmer gently." }],
    snapshotTags: ["sunday"],
    snapshotDietaryLabels: ["Gluten-Free"],
    createdAt: pastDate(3000),
  };
}

test("Phase 3: Owner & Editor create draft/published recipes, edit, upload private media, and append immutable versions", async () => {
  await seedFamilyWithTwoMembers("fam_rec", "editor");
  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobDb = authedDb(BOB_UID, BOB_EMAIL);

  const famRef = aliceDb.collection("families").doc("fam_rec");
  const rec1Ref = famRef.collection("recipes").doc("rec_pub_1");

  // Owner Alice creates published recipe + v1 snapshot + main photo atomically
  const batch = aliceDb.batch();
  batch.set(rec1Ref, recipePayload("fam_rec", ALICE_UID));
  batch.set(rec1Ref.collection("versions").doc("ver_1"), versionPayload("fam_rec", "rec_pub_1", ALICE_UID, 1));
  batch.set(rec1Ref.collection("media").doc("med_main_1"), {
    familyId: "fam_rec",
    recipeId: "rec_pub_1",
    uploadedByUid: ALICE_UID,
    mediaRole: "main",
    mimeType: "image/jpeg",
    sizeBytes: 42000,
    dataUri: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2w==",
    caption: "Plated dish",
    sortOrder: 0,
    createdAt: pastDate(3000),
  });
  await assertSucceeds(batch.commit());

  // Editor Bob creates a draft recipe & edits Alice's published recipe (bumps version 1 -> 2)
  await assertSucceeds(
    bobDb.collection("families").doc("fam_rec").collection("recipes").doc("rec_draft_bob").set(
      recipePayload("fam_rec", BOB_UID, { title: "Quick Garlic Naan Draft", status: "draft", ingredients: [], steps: [] })
    )
  );
  await assertSucceeds(
    bobDb.collection("families").doc("fam_rec").collection("recipes").doc("rec_pub_1").update({
      shortDescription: "Updated with toasted fenugreek leaves.",
      currentVersion: 2,
      updatedByUid: BOB_UID,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("families").doc("fam_rec").collection("recipes").doc("rec_pub_1").collection("versions").doc("ver_2").set(
      versionPayload("fam_rec", "rec_pub_1", BOB_UID, 2)
    )
  );

  // Immutable versions: NOT EVEN OWNER Alice can update or delete a version snapshot
  await assertFails(rec1Ref.collection("versions").doc("ver_1").update({ changeSummary: "Rewritten history" }));
  await assertFails(rec1Ref.collection("versions").doc("ver_1").delete());

  // Editor Bob replaces/deletes media -> succeeds; bad MIME or oversized media -> fails
  await assertSucceeds(
    bobDb.collection("families").doc("fam_rec").collection("recipes").doc("rec_pub_1").collection("media").doc("med_main_1").delete()
  );
  await assertFails(
    bobDb.collection("families").doc("fam_rec").collection("recipes").doc("rec_pub_1").collection("media").doc("med_bad_mime").set({
      familyId: "fam_rec",
      recipeId: "rec_pub_1",
      uploadedByUid: BOB_UID,
      mediaRole: "additional",
      mimeType: "application/pdf",
      sizeBytes: 12000,
      dataUri: "data:application/pdf;base64,JVBERi0xLjQK",
      caption: "",
      sortOrder: 1,
      createdAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_rec").collection("recipes").doc("rec_pub_1").collection("media").doc("med_too_big").set({
      familyId: "fam_rec",
      recipeId: "rec_pub_1",
      uploadedByUid: BOB_UID,
      mediaRole: "additional",
      mimeType: "image/jpeg",
      sizeBytes: 900000,
      dataUri: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQ==",
      caption: "",
      sortOrder: 1,
      createdAt: pastDate(1000),
    })
  );
});

test("Phase 3: Viewer reads published recipes & toggles own favourites, but is blocked from drafts and all recipe/media/collection writes", async () => {
  await seedFamilyWithTwoMembers("fam_view", "viewer");
  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobViewerDb = authedDb(BOB_UID, BOB_EMAIL);

  const famAlice = aliceDb.collection("families").doc("fam_view");
  await assertSucceeds(famAlice.collection("recipes").doc("rec_pub").set(recipePayload("fam_view", ALICE_UID, { status: "published" })));
  await assertSucceeds(famAlice.collection("recipes").doc("rec_draft").set(recipePayload("fam_view", ALICE_UID, { status: "draft", title: "Secret Draft" })));

  const famBob = bobViewerDb.collection("families").doc("fam_view");

  // Viewer CAN read published recipe and list where status == 'published'
  await assertSucceeds(famBob.collection("recipes").doc("rec_pub").get());
  await assertSucceeds(famBob.collection("recipes").where("status", "==", "published").get());

  // Viewer CANNOT read draft recipe or run unfiltered list exposing drafts
  await assertFails(famBob.collection("recipes").doc("rec_draft").get());
  await assertFails(famBob.collection("recipes").get());

  // Viewer CANNOT create, edit, or delete recipes
  await assertFails(famBob.collection("recipes").doc("rec_viewer_new").set(recipePayload("fam_view", BOB_UID)));
  await assertFails(famBob.collection("recipes").doc("rec_pub").update({ title: "Viewer Hack", updatedByUid: BOB_UID, updatedAt: pastDate(1000) }));
  await assertFails(famBob.collection("recipes").doc("rec_pub").delete());

  // Viewer CAN favourite & unfavourite published recipe atomically
  const favBatch = bobViewerDb.batch();
  favBatch.set(famBob.collection("favorites").doc(`${BOB_UID}_rec_pub`), {
    familyId: "fam_view",
    recipeId: "rec_pub",
    userId: BOB_UID,
    createdAt: pastDate(1000),
  });
  favBatch.update(famBob.collection("recipes").doc("rec_pub"), { favoriteCount: 1 });
  await assertSucceeds(favBatch.commit());

  // Viewer CANNOT alter title alongside favoriteCount or jump favoriteCount by +5
  await assertFails(famBob.collection("recipes").doc("rec_pub").update({ favoriteCount: 6 }));
  await assertFails(famBob.collection("recipes").doc("rec_pub").update({ favoriteCount: 2, title: "Sneaky Edit" }));

  // Viewer CANNOT create favourite impersonating Alice
  await assertFails(
    famBob.collection("favorites").doc(`${ALICE_UID}_rec_pub`).set({
      familyId: "fam_view",
      recipeId: "rec_pub",
      userId: ALICE_UID,
      createdAt: pastDate(1000),
    })
  );
});

test("Phase 3: Cross-family isolation, immutable familyId, and Owner vs Editor delete authorization", async () => {
  await seedFamilyWithTwoMembers("fam_iso_a", "editor");
  await seedFamilyWithOwner("fam_iso_b", CHARLIE_UID, CHARLIE_EMAIL, "Charlie");

  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobEditorDb = authedDb(BOB_UID, BOB_EMAIL);
  const charlieDb = authedDb(CHARLIE_UID, CHARLIE_EMAIL);

  await assertSucceeds(
    aliceDb.collection("families").doc("fam_iso_a").collection("recipes").doc("rec_alice").set(
      recipePayload("fam_iso_a", ALICE_UID)
    )
  );
  await assertSucceeds(
    bobEditorDb.collection("families").doc("fam_iso_a").collection("recipes").doc("rec_bob").set(
      recipePayload("fam_iso_a", BOB_UID, { title: "Bob's Tacos" })
    )
  );

  // Outsider Charlie CANNOT read, list, create, update, or delete recipes in Alice's workspace
  await assertFails(charlieDb.collection("families").doc("fam_iso_a").collection("recipes").doc("rec_alice").get());
  await assertFails(charlieDb.collection("families").doc("fam_iso_a").collection("recipes").where("status", "==", "published").get());
  await assertFails(charlieDb.collection("families").doc("fam_iso_a").collection("recipes").doc("rec_c").set(recipePayload("fam_iso_a", CHARLIE_UID)));
  await assertFails(charlieDb.collection("families").doc("fam_iso_a").collection("recipes").doc("rec_alice").delete());

  // Cross-workspace move attack: Owner/Editor CANNOT mutate familyId on an existing recipe
  await assertFails(
    aliceDb.collection("families").doc("fam_iso_a").collection("recipes").doc("rec_alice").update({
      familyId: "fam_iso_b",
      updatedByUid: ALICE_UID,
      updatedAt: pastDate(500),
    })
  );

  // Editor Bob CANNOT delete Alice's recipe, CAN delete his own; Owner Alice CAN delete any workspace recipe
  await assertFails(bobEditorDb.collection("families").doc("fam_iso_a").collection("recipes").doc("rec_alice").delete());
  await assertSucceeds(bobEditorDb.collection("families").doc("fam_iso_a").collection("recipes").doc("rec_bob").delete());
  await assertSucceeds(aliceDb.collection("families").doc("fam_iso_a").collection("recipes").doc("rec_alice").delete());
});

test("Phase 3: Collections and Shopping List items enforce member reads and Owner/Editor writes", async () => {
  await seedFamilyWithTwoMembers("fam_col", "viewer");
  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobViewerDb = authedDb(BOB_UID, BOB_EMAIL);
  const charlieDb = authedDb(CHARLIE_UID, CHARLIE_EMAIL);
  const ts = pastDate(2000);

  // Owner creates collection & shopping item
  const colRef = aliceDb.collection("families").doc("fam_col").collection("collections").doc("col_sunday");
  await assertSucceeds(
    colRef.set({
      familyId: "fam_col",
      name: "Sunday Lunch",
      description: "Family favourites for relaxed weekends",
      emoji: "🍛",
      accentColor: "#8B5CF6",
      recipeIds: ["rec_1", "rec_2"],
      createdByUid: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reorder recipes in collection
  await assertSucceeds(
    colRef.update({
      recipeIds: ["rec_2", "rec_1"],
      updatedAt: pastDate(500),
    })
  );

  const shopRef = aliceDb.collection("families").doc("fam_col").collection("shoppingItems").doc("shp_1");
  await assertSucceeds(
    shopRef.set({
      familyId: "fam_col",
      name: "Basmati Rice",
      quantity: 500,
      unit: "g",
      prepNote: "aged",
      sourceRecipeId: "rec_1",
      sourceRecipeTitle: "Biryani",
      checked: false,
      addedByUid: ALICE_UID,
      checkedByUid: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Viewer reads collections & shopping items, but cannot create/edit/delete them
  await assertSucceeds(bobViewerDb.collection("families").doc("fam_col").collection("collections").get());
  await assertSucceeds(bobViewerDb.collection("families").doc("fam_col").collection("shoppingItems").get());
  await assertFails(
    bobViewerDb.collection("families").doc("fam_col").collection("collections").doc("col_sunday").update({
      name: "Viewer Rename",
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    bobViewerDb.collection("families").doc("fam_col").collection("shoppingItems").doc("shp_1").delete()
  );

  // Outsider Charlie cannot read either subcollection
  await assertFails(charlieDb.collection("families").doc("fam_col").collection("collections").get());
  await assertFails(charlieDb.collection("families").doc("fam_col").collection("shoppingItems").get());
});

// =============================================================================
// 7. PHASE 4: AI CONVERSATIONS, MESSAGES, DRAFTS, PANTRY & APPEND-ONLY AI LOGS
// =============================================================================
test("Phase 4: AI conversations & messages enforce strict user + family workspace isolation", async () => {
  await seedFamilyWithTwoMembers("fam_ai_1", "editor");
  await seedFamilyWithOwner("fam_ai_2", CHARLIE_UID, CHARLIE_EMAIL, "Charlie");

  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobDb = authedDb(BOB_UID, BOB_EMAIL);
  const charlieDb = authedDb(CHARLIE_UID, CHARLIE_EMAIL);
  const ts = pastDate(3000);

  const convRef = aliceDb.collection("families").doc("fam_ai_1").collection("aiConversations").doc("conv_a1");
  await assertSucceeds(
    convRef.set({
      familyId: "fam_ai_1",
      userId: ALICE_UID,
      title: "Mom's Spicy Paneer",
      contextSummary: "",
      activeDraftId: "",
      messageCount: 1,
      provider: "firebase_ai_logic",
      modelName: "gemini-3.8-flash",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    convRef.collection("messages").doc("msg_1").set({
      familyId: "fam_ai_1",
      conversationId: "conv_a1",
      userId: ALICE_UID,
      role: "user",
      content: "I want to add my mother's spicy paneer recipe.",
      inputModality: "text",
      toolNames: [],
      uncertainNotes: [],
      promptTokens: 42,
      completionTokens: 0,
      createdAt: ts,
    })
  );

  // Alice lists own conversations in fam_ai_1 -> succeeds
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_ai_1").collection("aiConversations").where("userId", "==", ALICE_UID).get()
  );

  // Same-family peer Bob CANNOT read or write Alice's private AI conversation or messages
  await assertFails(bobDb.collection("families").doc("fam_ai_1").collection("aiConversations").doc("conv_a1").get());
  await assertFails(bobDb.collection("families").doc("fam_ai_1").collection("aiConversations").doc("conv_a1").collection("messages").doc("msg_1").get());
  await assertFails(
    bobDb.collection("families").doc("fam_ai_1").collection("aiConversations").doc("conv_a1").collection("messages").doc("msg_spoof").set({
      familyId: "fam_ai_1",
      conversationId: "conv_a1",
      userId: BOB_UID,
      role: "user",
      content: "Injected message",
      inputModality: "text",
      toolNames: [],
      uncertainNotes: [],
      promptTokens: 5,
      completionTokens: 0,
      createdAt: pastDate(1000),
    })
  );

  // Outsider Charlie CANNOT access fam_ai_1 conversations; Alice CANNOT move conversation to fam_ai_2
  await assertFails(charlieDb.collection("families").doc("fam_ai_1").collection("aiConversations").doc("conv_a1").get());
  await assertFails(
    convRef.update({ familyId: "fam_ai_2", updatedAt: pastDate(500) })
  );

  // Alice CAN delete own message & conversation (data-retention control)
  await assertSucceeds(convRef.collection("messages").doc("msg_1").delete());
  await assertSucceeds(convRef.delete());
});

test("Phase 4: AI Drafts enforce Editor+ writes; AI Usage & Action Logs are strictly append-only", async () => {
  await seedFamilyWithTwoMembers("fam_ai_rbac", "viewer");
  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobViewerDb = authedDb(BOB_UID, BOB_EMAIL);
  const charlieDb = authedDb(CHARLIE_UID, CHARLIE_EMAIL);
  const ts = pastDate(3000);

  // Owner Alice creates an AI draft recipe -> succeeds
  const draftRef = aliceDb.collection("families").doc("fam_ai_rbac").collection("aiDraftRecipes").doc("draft_1");
  await assertSucceeds(
    draftRef.set({
      familyId: "fam_ai_rbac",
      userId: ALICE_UID,
      conversationId: "conv_1",
      linkedRecipeId: "",
      status: "collecting",
      title: "Spicy Paneer Curry",
      draftJson: "{\"title\":\"Spicy Paneer Curry\"}",
      manuallyEditedFields: ["title"],
      uncertainFields: ["salt quantity"],
      missingFields: ["cookMinutes"],
      extractedRawText: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Viewer Bob CANNOT create AI draft recipes
  await assertFails(
    bobViewerDb.collection("families").doc("fam_ai_rbac").collection("aiDraftRecipes").doc("draft_bob").set({
      familyId: "fam_ai_rbac",
      userId: BOB_UID,
      conversationId: "conv_bob",
      linkedRecipeId: "",
      status: "collecting",
      title: "Viewer Draft",
      draftJson: "{}",
      manuallyEditedFields: [],
      uncertainFields: [],
      missingFields: [],
      extractedRawText: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Viewer Bob CAN still chat & append own usage/action logs inside family
  const usageRef = bobViewerDb.collection("families").doc("fam_ai_rbac").collection("aiUsageLogs").doc("use_bob_1");
  await assertSucceeds(
    usageRef.set({
      familyId: "fam_ai_rbac",
      userId: BOB_UID,
      conversationId: "conv_bob",
      provider: "firebase_ai_logic",
      modelName: "gemini-3.8-flash",
      requestType: "chat",
      promptTokens: 120,
      completionTokens: 85,
      totalTokens: 205,
      estimatedCostUsd: 0.00025,
      latencyMs: 920,
      success: true,
      errorCode: "",
      createdAt: ts,
    })
  );

  const actionRef = aliceDb.collection("families").doc("fam_ai_rbac").collection("aiActionLogs").doc("act_1");
  await assertSucceeds(
    actionRef.set({
      familyId: "fam_ai_rbac",
      userId: ALICE_UID,
      conversationId: "conv_1",
      recipeId: "",
      toolName: "add_approved_shopping_items",
      actionStatus: "approved",
      actorRole: "owner",
      summary: "User approved adding 4 items to family shopping list",
      createdAt: ts,
    })
  );

  // Usage logs & Action logs are strictly append-only (neither Bob nor Owner Alice can tamper/delete)
  await assertFails(usageRef.update({ totalTokens: 0 }));
  await assertFails(usageRef.delete());
  await assertFails(actionRef.update({ actionStatus: "rejected" }));
  await assertFails(actionRef.delete());

  // Owner Alice can audit family usage & action logs; Outsider Charlie cannot
  await assertSucceeds(aliceDb.collection("families").doc("fam_ai_rbac").collection("aiUsageLogs").get());
  await assertSucceeds(aliceDb.collection("families").doc("fam_ai_rbac").collection("aiActionLogs").get());
  await assertFails(charlieDb.collection("families").doc("fam_ai_rbac").collection("aiUsageLogs").get());
  await assertFails(charlieDb.collection("families").doc("fam_ai_rbac").collection("aiActionLogs").get());
});

// =============================================================================
// 8. PHASE 5: SMART KITCHEN MANAGEMENT (MEAL PLAN, SHOPPING, PANTRY, LEFTOVERS, ALERTS)
// =============================================================================
test("Phase 5: Meal Plans, Shopping Lists & Leftovers enforce Editor+ write, Viewer read-only, and cross-family isolation", async () => {
  await seedFamilyWithTwoMembers("fam_p5_viewer", "viewer");
  await seedFamilyWithTwoMembers("fam_p5_editor", "editor");
  const aliceViewerFamDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobViewerDb = authedDb(BOB_UID, BOB_EMAIL);
  const charlieDb = authedDb(CHARLIE_UID, CHARLIE_EMAIL);
  const ts = pastDate(3000);

  // 1. Meal Plan Items: Editor Bob succeeds on fam_p5_editor; Viewer Bob FAILS on fam_p5_viewer
  const validMeal = {
    familyId: "fam_p5_editor",
    planId: "",
    dateIso: "2026-11-28",
    mealCategory: "Dinner",
    sortOrder: 0,
    recipeId: "",
    recipeTitle: "",
    customTitle: "Dal Tadka & Rice",
    servings: 4,
    notes: "Use expiring spinach",
    status: "planned",
    sourceType: "manual",
    createdByUid: BOB_UID,
    updatedByUid: BOB_UID,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(
    bobViewerDb.collection("families").doc("fam_p5_editor").collection("mealPlanItems").doc("meal_1").set(validMeal)
  );
  await assertFails(
    bobViewerDb.collection("families").doc("fam_p5_viewer").collection("mealPlanItems").doc("meal_bad").set({
      ...validMeal,
      familyId: "fam_p5_viewer",
    })
  );
  // Outsider Charlie cannot read fam_p5_editor meals
  await assertFails(charlieDb.collection("families").doc("fam_p5_editor").collection("mealPlanItems").get());

  // 2. Shopping Lists & Items (INR default): Editor succeeds, Viewer fails
  const listRef = bobViewerDb.collection("families").doc("fam_p5_editor").collection("shoppingLists").doc("slist_1");
  await assertSucceeds(
    listRef.set({
      familyId: "fam_p5_editor",
      title: "Weekend Bazaar",
      sourceType: "meal_plan",
      linkedPlanId: "",
      status: "active",
      currency: "INR",
      budgetLimit: 2500,
      estimatedTotal: 600,
      notes: "Non-destructive pantry comparison",
      createdByUid: BOB_UID,
      updatedByUid: BOB_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    listRef.collection("items").doc("sitem_1").set({
      familyId: "fam_p5_editor",
      listId: "slist_1",
      name: "Tomatoes",
      normalizedName: "tomato",
      quantity: 1.5,
      unit: "kg",
      category: "Produce",
      optional: false,
      incompatibleUnitWarning: false,
      pantryAvailableQty: 0.5,
      pantryAvailableUnit: "kg",
      deductedFromPantry: true,
      sourceRecipeIds: ["rec_1"],
      sourceRecipeTitles: ["Dal Tadka"],
      estimatedCost: 90,
      currency: "INR",
      assignedToUid: BOB_UID,
      assignedToName: "Bob",
      purchased: false,
      purchasedByUid: "",
      notes: "",
      createdByUid: BOB_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobViewerDb.collection("families").doc("fam_p5_viewer").collection("shoppingLists").doc("slist_bad").set({
      familyId: "fam_p5_viewer",
      title: "Viewer List",
      sourceType: "manual",
      linkedPlanId: "",
      status: "active",
      currency: "INR",
      budgetLimit: null,
      estimatedTotal: 0,
      notes: "",
      createdByUid: BOB_UID,
      updatedByUid: BOB_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. Leftover Items: Editor succeeds, Viewer fails, Outsider cannot read
  await assertSucceeds(
    bobViewerDb.collection("families").doc("fam_p5_editor").collection("leftoverItems").doc("left_1").set({
      familyId: "fam_p5_editor",
      dishName: "Rajma Masala",
      sourceRecipeId: "",
      quantityText: "2 bowls",
      servingsRemaining: 2,
      preparedDateEpochMs: Date.now(),
      storageMethod: "Refrigerator",
      useByDateEpochMs: Date.now() + 86400000,
      notes: "Reheat thoroughly",
      status: "active",
      createdByUid: BOB_UID,
      updatedByUid: BOB_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobViewerDb.collection("families").doc("fam_p5_viewer").collection("leftoverItems").doc("left_bad").set({
      familyId: "fam_p5_viewer",
      dishName: "Viewer Leftover",
      sourceRecipeId: "",
      quantityText: "1 bowl",
      servingsRemaining: 1,
      preparedDateEpochMs: Date.now(),
      storageMethod: "Refrigerator",
      useByDateEpochMs: null,
      notes: "",
      status: "active",
      createdByUid: BOB_UID,
      updatedByUid: BOB_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(charlieDb.collection("families").doc("fam_p5_editor").collection("leftoverItems").get());
  // Owner Alice can read everything in fam_p5_viewer
  await assertSucceeds(aliceViewerFamDb.collection("families").doc("fam_p5_viewer").collection("mealPlanItems").get());
});

test("Phase 5: Pantry negative stock guard, Owner-only admin override, immutable ledgers, and per-user Notification Preferences", async () => {
  await seedFamilyWithTwoMembers("fam_p5_pantry", "editor");
  const aliceOwnerDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobEditorDb = authedDb(BOB_UID, BOB_EMAIL);
  const charlieDb = authedDb(CHARLIE_UID, CHARLIE_EMAIL);
  const ts = pastDate(3000);

  const pantryRef = bobEditorDb.collection("families").doc("fam_p5_pantry").collection("pantryItems").doc("p_rice");

  // Editor creates valid positive pantry item -> succeeds
  await assertSucceeds(
    pantryRef.set({
      familyId: "fam_p5_pantry",
      name: "Basmati Rice",
      quantity: 2,
      unit: "kg",
      category: "Grains & Pulses",
      storageLocation: "Pantry",
      currency: "INR",
      minStockThreshold: 1,
      notes: "",
      adminNegativeOverride: false,
      updatedByUid: BOB_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Editor tries to set negative stock (even with adminNegativeOverride: true) -> MUST FAIL
  await assertFails(
    pantryRef.update({
      quantity: -1,
      adminNegativeOverride: true,
      updatedByUid: BOB_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Owner sets negative stock WITHOUT adminNegativeOverride: true -> MUST FAIL
  await assertFails(
    aliceOwnerDb.collection("families").doc("fam_p5_pantry").collection("pantryItems").doc("p_rice").update({
      quantity: -1,
      adminNegativeOverride: false,
      updatedByUid: ALICE_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Owner sets negative stock WITH explicit adminNegativeOverride: true -> SUCCEEDS
  await assertSucceeds(
    aliceOwnerDb.collection("families").doc("fam_p5_pantry").collection("pantryItems").doc("p_rice").update({
      quantity: -1,
      adminNegativeOverride: true,
      updatedByUid: ALICE_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Immutable append-only ledgers: pantryTransactions, shoppingHistory, automationEvents
  const txRef = aliceOwnerDb.collection("families").doc("fam_p5_pantry").collection("pantryTransactions").doc("ptx_1");
  await assertSucceeds(
    txRef.set({
      familyId: "fam_p5_pantry",
      pantryItemId: "p_rice",
      itemName: "Basmati Rice",
      transactionType: "admin_correction",
      deltaQuantity: -3,
      previousQuantity: 2,
      resultingQuantity: -1,
      unit: "kg",
      estimatedCost: null,
      currency: "INR",
      reason: "Owner inventory audit correction",
      isAdminCorrection: true,
      actorUid: ALICE_UID,
      actorName: "Alice",
      createdAt: ts,
    })
  );
  await assertFails(txRef.update({ deltaQuantity: 0 }));
  await assertFails(txRef.delete());

  const histRef = bobEditorDb.collection("families").doc("fam_p5_pantry").collection("shoppingHistory").doc("shist_1");
  await assertSucceeds(
    histRef.set({
      familyId: "fam_p5_pantry",
      listId: "slist_1",
      listTitle: "Weekend Bazaar",
      purchasedItemCount: 5,
      totalEstimatedCost: 650,
      currency: "INR",
      actorUid: BOB_UID,
      actorName: "Bob",
      summary: "Purchased 5 items",
      createdAt: ts,
    })
  );
  await assertFails(histRef.update({ purchasedItemCount: 99 }));
  await assertFails(histRef.delete());

  const evtRef = bobEditorDb.collection("families").doc("fam_p5_pantry").collection("automationEvents").doc("evt_idempotent_1");
  await assertSucceeds(
    evtRef.set({
      familyId: "fam_p5_pantry",
      eventType: "shopping_list_generated",
      idempotencyKey: "shopping_list_generated_abc12345",
      actorUid: BOB_UID,
      summary: "Generated shopping list",
      payloadJson: "{}",
      deliveryStatus: "recorded",
      createdAt: ts,
    })
  );
  await assertFails(evtRef.update({ deliveryStatus: "failed" }));
  await assertFails(evtRef.delete());

  // Per-member Notification Preferences: strictly self-scoped (no cross-member read/write/list)
  const bobPrefRef = bobEditorDb.collection("families").doc("fam_p5_pantry").collection("notificationPreferences").doc(BOB_UID);
  await assertSucceeds(
    bobPrefRef.set({
      familyId: "fam_p5_pantry",
      userId: BOB_UID,
      expiryLeadDays: 5,
      notifyExpiringSoon: true,
      notifyExpired: true,
      notifyLowStock: true,
      notifyShoppingUpdates: true,
      notifyMealPlanReminders: true,
      quietHoursStart: "22:00",
      quietHoursEnd: "07:00",
      updatedAt: ts,
    })
  );
  await assertSucceeds(bobPrefRef.get());
  // Even Owner Alice cannot read/write Bob's private notification preferences, nor list the collection
  await assertFails(aliceOwnerDb.collection("families").doc("fam_p5_pantry").collection("notificationPreferences").doc(BOB_UID).get());
  await assertFails(aliceOwnerDb.collection("families").doc("fam_p5_pantry").collection("notificationPreferences").get());
  await assertFails(charlieDb.collection("families").doc("fam_p5_pantry").collection("notificationPreferences").doc(BOB_UID).get());
});

// =============================================================================
// 9. PHASE 6: INTERACTIVE COOKING SESSIONS, TIMERS, NOTES & ANTI-STALE GUARD
// =============================================================================
test("Phase 6: Any family member (including Viewer) can run own cooking session, timers & notes; monotonic revision blocks stale overwrites", async () => {
  await seedFamilyWithTwoMembers("fam_p6_cook", "viewer");
  const aliceOwnerDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobViewerDb = authedDb(BOB_UID, BOB_EMAIL);
  const ts = pastDate(5000);
  const nowMs = Date.now();

  const sessionRef = bobViewerDb
    .collection("families")
    .doc("fam_p6_cook")
    .collection("cookingSessions")
    .doc("csess_bob_1");

  // Viewer Bob starts his own cooking session -> SUCCEEDS (does not mutate recipe)
  await assertSucceeds(
    sessionRef.set({
      familyId: "fam_p6_cook",
      recipeId: "rec_pasta_1",
      recipeTitle: "Sunday Vodka Rigatoni",
      recipeVersion: 2,
      userId: BOB_UID,
      chefName: "Bob",
      status: "preparing",
      currentStepIndex: 0,
      completedStepIndices: [],
      skippedStepIndices: [],
      totalSteps: 5,
      baseServings: 4,
      adjustedServings: 6,
      startedAtEpochMs: nowMs - 60000,
      pausedAtEpochMs: null,
      accumulatedPauseMs: 0,
      completedAtEpochMs: null,
      preparedIngredientIds: ["ing_1"],
      unavailableIngredientIds: [],
      ingredientOverridesJson: "{\"ing_1\":{\"quantity\":450,\"unit\":\"g\"}}",
      notesSummary: "",
      revision: 1,
      deviceId: "pixel_9_bob",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Advance step & bump revision 1 -> 2 -> SUCCEEDS
  await assertSucceeds(
    sessionRef.update({
      status: "cooking",
      currentStepIndex: 2,
      completedStepIndices: [0, 1],
      revision: 2,
      updatedAt: pastDate(2000),
    })
  );

  // STALE DEVICE OVERWRITE ATTACK: older revision 1 trying to overwrite revision 2 -> MUST FAIL
  await assertFails(
    sessionRef.update({
      currentStepIndex: 0,
      completedStepIndices: [],
      revision: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Timestamp-based timer create & pause update under own session -> SUCCEEDS
  const timerRef = sessionRef.collection("timers").doc("ctmr_1");
  await assertSucceeds(
    timerRef.set({
      familyId: "fam_p6_cook",
      sessionId: "csess_bob_1",
      userId: BOB_UID,
      label: "Simmer sauce",
      stepNumber: 3,
      durationSeconds: 900,
      remainingSecondsAtPause: 900,
      startedAtEpochMs: nowMs,
      targetEndEpochMs: nowMs + 900000,
      status: "running",
      soundEnabled: true,
      notifiedAtEpochMs: null,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    timerRef.update({
      status: "paused",
      remainingSecondsAtPause: 612,
      targetEndEpochMs: null,
      updatedAt: pastDate(1500),
    })
  );

  // Append-only session note -> create SUCCEEDS, tamper update MUST FAIL
  const noteRef = sessionRef.collection("notes").doc("cnote_1");
  await assertSucceeds(
    noteRef.set({
      familyId: "fam_p6_cook",
      sessionId: "csess_bob_1",
      recipeId: "rec_pasta_1",
      userId: BOB_UID,
      authorName: "Bob",
      stepNumber: 3,
      noteText: "Added a splash of pasta water before emulsifying.",
      createdAt: pastDate(1200),
    })
  );
  await assertFails(noteRef.update({ noteText: "Tampered note" }));

  // Family member Alice CAN read Bob's session history & timers
  await assertSucceeds(
    aliceOwnerDb.collection("families").doc("fam_p6_cook").collection("cookingSessions").doc("csess_bob_1").get()
  );
  await assertSucceeds(
    aliceOwnerDb.collection("families").doc("fam_p6_cook").collection("cookingSessions").doc("csess_bob_1").collection("timers").get()
  );
});

test("Phase 6: Cross-user session tamper denied and cross-family cooking session isolation strictly enforced", async () => {
  await seedFamilyWithTwoMembers("fam_p6_iso_a", "editor");
  await seedFamilyWithOwner("fam_p6_iso_b", CHARLIE_UID, CHARLIE_EMAIL, "Charlie");

  const aliceDb = authedDb(ALICE_UID, ALICE_EMAIL);
  const bobDb = authedDb(BOB_UID, BOB_EMAIL);
  const charlieDb = authedDb(CHARLIE_UID, CHARLIE_EMAIL);
  const ts = pastDate(4000);

  const aliceSession = aliceDb
    .collection("families")
    .doc("fam_p6_iso_a")
    .collection("cookingSessions")
    .doc("csess_alice_1");

  await assertSucceeds(
    aliceSession.set({
      familyId: "fam_p6_iso_a",
      recipeId: "rec_dal_1",
      recipeTitle: "Dal Makhani",
      recipeVersion: 1,
      userId: ALICE_UID,
      chefName: "Alice",
      status: "cooking",
      currentStepIndex: 1,
      completedStepIndices: [0],
      skippedStepIndices: [],
      totalSteps: 4,
      baseServings: 4,
      adjustedServings: 4,
      startedAtEpochMs: Date.now(),
      pausedAtEpochMs: null,
      accumulatedPauseMs: 0,
      completedAtEpochMs: null,
      preparedIngredientIds: [],
      unavailableIngredientIds: [],
      ingredientOverridesJson: "{}",
      notesSummary: "",
      revision: 1,
      deviceId: "alice_phone",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Same-family Editor Bob CANNOT mutate Alice's active cooking session or inject timers/notes into it
  await assertFails(
    bobDb.collection("families").doc("fam_p6_iso_a").collection("cookingSessions").doc("csess_alice_1").update({
      status: "abandoned",
      revision: 2,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb
      .collection("families")
      .doc("fam_p6_iso_a")
      .collection("cookingSessions")
      .doc("csess_alice_1")
      .collection("timers")
      .doc("ctmr_spoof")
      .set({
        familyId: "fam_p6_iso_a",
        sessionId: "csess_alice_1",
        userId: BOB_UID,
        label: "Injected",
        stepNumber: 1,
        durationSeconds: 60,
        remainingSecondsAtPause: 60,
        startedAtEpochMs: Date.now(),
        targetEndEpochMs: Date.now() + 60000,
        status: "running",
        soundEnabled: true,
        notifiedAtEpochMs: null,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Outsider Charlie CANNOT read, list, create, or delete cooking sessions in fam_p6_iso_a
  await assertFails(
    charlieDb.collection("families").doc("fam_p6_iso_a").collection("cookingSessions").doc("csess_alice_1").get()
  );
  await assertFails(
    charlieDb.collection("families").doc("fam_p6_iso_a").collection("cookingSessions").get()
  );
  await assertFails(
    charlieDb.collection("families").doc("fam_p6_iso_a").collection("cookingSessions").doc("csess_alice_1").delete()
  );

  // Alice CANNOT move her session to Charlie's family workspace
  await assertFails(
    aliceSession.update({
      familyId: "fam_p6_iso_b",
      revision: 2,
      updatedAt: pastDate(500),
    })
  );
});



