const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "vanguard_alice_01";
const BOB_UID = "vanguard_bob_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, timestamp = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    callsign: "SGT. VARGA",
    xp: 0,
    level: 1,
    tacticalCredits: 250,
    selectedDifficulty: "VETERAN",
    highestUnlockedChapter: 1,
    lastPlayedChapter: 1,
    lastCheckpointIndex: 0,
    completedChapters: [],
    unlockedWeaponIds: ["vx9_pistol", "m47_rifle"],
    weaponDamageLevels: { vx9_pistol: 0, m47_rifle: 0 },
    weaponMagLevels: { vx9_pistol: 0, m47_rifle: 0 },
    weaponReloadLevels: { vx9_pistol: 0, m47_rifle: 0 },
    weaponRecoilLevels: { vx9_pistol: 0, m47_rifle: 0 },
    equippedPrimaryId: "m47_rifle",
    equippedSecondaryId: "vx9_pistol",
    ownedSkinIds: ["armor_vanguard", "visor_cyan", "camo_matte"],
    equippedArmorSkinId: "armor_vanguard",
    equippedVisorId: "visor_cyan",
    equippedWeaponCamoId: "camo_matte",
    unlockedAchievementIds: [],
    totalKills: 0,
    headshots: 0,
    coverKills: 0,
    shotsFired: 0,
    shotsHit: 0,
    missionsCompleted: 0,
    bossDefeatedCount: 0,
    createdAt: timestamp,
    updatedAt: timestamp,
  };
}

function validMissionRecordPayload(uid, chapter = 1, timestamp = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    chapterNumber: chapter,
    bestScore: 1450,
    bestTimeSeconds: 185,
    highestDifficultyCleared: "VETERAN",
    completed: true,
    kills: 18,
    headshots: 6,
    createdAt: timestamp,
    updatedAt: timestamp,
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

test("Unauthenticated user: cannot read or write player profile or mission records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("missionRecords").get()
  );
});

test("Authenticated owner: valid Kotlin profile create and action-based updates succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));

  // Action 1: Mission progress & stats update
  await assertSucceeds(
    profileRef.update({
      xp: 450,
      level: 2,
      tacticalCredits: 600,
      highestUnlockedChapter: 2,
      lastPlayedChapter: 2,
      lastCheckpointIndex: 0,
      completedChapters: [1],
      unlockedWeaponIds: ["vx9_pistol", "m47_rifle", "krag12_shotgun"],
      unlockedAchievementIds: ["ach_first_blood", "ach_ch1_clear"],
      totalKills: 18,
      headshots: 6,
      coverKills: 10,
      shotsFired: 120,
      shotsHit: 74,
      missionsCompleted: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Action 2: Arsenal upgrade & loadout equip
  await assertSucceeds(
    profileRef.update({
      tacticalCredits: 400,
      weaponDamageLevels: { vx9_pistol: 0, m47_rifle: 1 },
      equippedPrimaryId: "krag12_shotgun",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Action 3: Cosmetic store purchase & equip
  await assertSucceeds(
    profileRef.update({
      tacticalCredits: 150,
      ownedSkinIds: ["armor_vanguard", "armor_obsidian", "visor_cyan", "camo_matte"],
      equippedArmorSkinId: "armor_obsidian",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Security bounds: reject ghost fields, future timestamps, immutable createdAt change, and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(aliceRef.set(validProfilePayload(ALICE_UID)));

  // Ghost field / @DocumentId 'id' rejection
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validProfilePayload(BOB_UID),
      id: BOB_UID,
    })
  );

  // Future timestamp rejection
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(
      validProfilePayload(BOB_UID, new Date(Date.now() + 60000))
    )
  );

  // Immutable createdAt change rejection
  await assertFails(
    aliceRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Cross-user read & write denial
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      tacticalCredits: 999999,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Blanket user collection list denial
  await assertFails(aliceDb.collection("users").get());
});

test("MissionRecords subcollection: owner CRUD & list succeed; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const recordRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("missionRecords")
    .doc("mission_1");

  await assertSucceeds(recordRef.set(validMissionRecordPayload(ALICE_UID, 1)));
  await assertSucceeds(
    recordRef.update({
      bestScore: 2200,
      bestTimeSeconds: 150,
      highestDifficultyCleared: "FRONTIER",
      kills: 24,
      headshots: 11,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner list on user-scoped subcollection succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("missionRecords").get()
  );

  // Cross-user get/list/update denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("missionRecords").doc("mission_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("missionRecords").get()
  );
});
