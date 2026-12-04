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
    bestHordeWave: 0,
    bestHordeScore: 0,
    meleeExecutions: 0,
    createdAt: timestamp,
    updatedAt: timestamp,
  };
}

function validMissionRecordPayload(uid, chapter = 7, timestamp = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    chapterNumber: chapter,
    bestScore: 3450,
    bestTimeSeconds: 215,
    highestDifficultyCleared: "VETERAN",
    completed: true,
    kills: 28,
    headshots: 9,
    createdAt: timestamp,
    updatedAt: timestamp,
  };
}

function validHordeEntryPayload(uid, timestamp = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    callsign: "SGT. VARGA",
    bestWave: 7,
    bestScore: 12450,
    arenaId: "citadel_atlas",
    difficulty: "VETERAN",
    kills: 64,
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

test("Unauthenticated user: cannot read or write profiles, mission records, or horde leaderboard", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("missionRecords").get()
  );
  await assertFails(unauthDb.collection("hordeLeaderboard").get());
  await assertFails(
    unauthDb.collection("hordeLeaderboard").doc(ALICE_UID).set(validHordeEntryPayload(ALICE_UID))
  );
});

test("Authenticated owner: valid Kotlin profile create and action-based updates (Chapters 1-7 & Horde stats) succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));

  // Action 1: Mission/Horde progress & stats update up to Chapter 7
  await assertSucceeds(
    profileRef.update({
      xp: 1250,
      level: 4,
      tacticalCredits: 980,
      highestUnlockedChapter: 7,
      lastPlayedChapter: 7,
      lastCheckpointIndex: 1,
      completedChapters: [1, 2, 3, 4, 5, 6, 7],
      unlockedWeaponIds: ["vx9_pistol", "m47_rifle", "krag12_shotgun", "aegis_plasma"],
      unlockedAchievementIds: ["ach_first_blood", "ach_ch7_clear", "ach_horde_wave5"],
      totalKills: 88,
      headshots: 24,
      coverKills: 30,
      shotsFired: 420,
      shotsHit: 274,
      missionsCompleted: 7,
      bossDefeatedCount: 2,
      bestHordeWave: 8,
      bestHordeScore: 16200,
      meleeExecutions: 12,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Action 2: Arsenal upgrade & loadout equip
  await assertSucceeds(
    profileRef.update({
      tacticalCredits: 600,
      weaponDamageLevels: { vx9_pistol: 0, m47_rifle: 2 },
      equippedPrimaryId: "krag12_shotgun",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Action 3: Cosmetic store purchase & equip
  await assertSucceeds(
    profileRef.update({
      tacticalCredits: 350,
      ownedSkinIds: ["armor_vanguard", "armor_obsidian", "visor_cyan", "camo_matte"],
      equippedArmorSkinId: "armor_obsidian",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Security bounds: reject ghost fields, out-of-range chapters, future timestamps, immutable createdAt change, and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(aliceRef.set(validProfilePayload(ALICE_UID)));

  // Reject chapter > 7
  await assertFails(
    aliceRef.update({
      highestUnlockedChapter: 8,
      updatedAt: new Date(Date.now() - 100),
    })
  );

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

test("MissionRecords subcollection: owner CRUD & list for Chapters 1-7 succeed; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const recordRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("missionRecords")
    .doc("mission_7");

  await assertSucceeds(recordRef.set(validMissionRecordPayload(ALICE_UID, 7)));
  await assertSucceeds(
    recordRef.update({
      bestScore: 4200,
      bestTimeSeconds: 180,
      highestDifficultyCleared: "FRONTIER",
      kills: 34,
      headshots: 14,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("missionRecords").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("missionRecords").doc("mission_7").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("missionRecords").get()
  );
});

test("HordeLeaderboard: authenticated read allowed, owner create/update allowed, cross-user write & invalid arena denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceEntryRef = aliceDb.collection("hordeLeaderboard").doc(ALICE_UID);

  // Owner creates entry
  await assertSucceeds(aliceEntryRef.set(validHordeEntryPayload(ALICE_UID)));

  // Owner updates with higher wave/score
  await assertSucceeds(
    aliceEntryRef.update({
      bestWave: 11,
      bestScore: 24900,
      kills: 112,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Authenticated peer Bob can read & list leaderboard
  await assertSucceeds(bobDb.collection("hordeLeaderboard").doc(ALICE_UID).get());
  await assertSucceeds(bobDb.collection("hordeLeaderboard").get());

  // Cross-user write/update/delete denied
  await assertFails(
    bobDb.collection("hordeLeaderboard").doc(ALICE_UID).update({
      bestScore: 9999999,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(bobDb.collection("hordeLeaderboard").doc(ALICE_UID).delete());

  // Invalid arena rejected
  await assertFails(
    bobDb.collection("hordeLeaderboard").doc(BOB_UID).set({
      ...validHordeEntryPayload(BOB_UID),
      arenaId: "hacked_arena",
    })
  );
});
