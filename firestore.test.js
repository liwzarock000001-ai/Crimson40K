const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_host_uid";
const BOB_UID = "bob_peer_uid";
const EVE_UID = "eve_outsider_uid";
const ROOM_CODE = "482915";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validRoomPayload(uid = ALICE_UID, name = "Commander 1", ts = new Date(Date.now() - 2000)) {
  return {
    roomCode: ROOM_CODE,
    hostUid: uid,
    hostName: name,
    status: "LOBBY",
    openForJoin: true,
    memberUids: [uid],
    spawnAiEnemyIfSameFaction: true,
    players: [
      { id: "p1", name: name, faction: "MARINES", slotMode: "HOST", ready: true, connectedClient: true, uid },
      { id: "p2", name: "Commander 2", faction: "MARINES", slotMode: "LAN_CLIENT", ready: true, connectedClient: false, uid: "" },
    ],
    assignedUnits: [
      { entryId: "c1", ownerPlayerId: "p1", templateId: "captain" },
      { entryId: "c2", ownerPlayerId: "p2", templateId: "intercessors" },
    ],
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read, list, or create coop rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("coop_rooms").doc(ROOM_CODE).set(validRoomPayload()));
  await assertFails(unauthDb.collection("coop_rooms").doc(ROOM_CODE).get());
  await assertFails(unauthDb.collection("coop_rooms").get());
});

test("Host can create room, remote friend can join by Room Code, outsider cannot scrape or hijacking hostUid", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  // Create valid room
  await assertSucceeds(aliceDb.collection("coop_rooms").doc(ROOM_CODE).set(validRoomPayload()));

  // Shadow field attack must fail
  await assertFails(
    aliceDb.collection("coop_rooms").doc("999111").set({
      ...validRoomPayload(ALICE_UID),
      roomCode: "999111",
      isAdminOverride: true,
    })
  );

  // Unfiltered list query must fail
  await assertFails(bobDb.collection("coop_rooms").get());

  // Bob joins by knowing the Room Code
  await assertSucceeds(bobDb.collection("coop_rooms").doc(ROOM_CODE).get());
  await assertSucceeds(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).update({
      memberUids: [ALICE_UID, BOB_UID],
      players: [
        { id: "p1", name: "Commander 1", faction: "MARINES", slotMode: "HOST", ready: true, connectedClient: true, uid: ALICE_UID },
        { id: "p2", name: "Bob", faction: "MARINES", slotMode: "LAN_CLIENT", ready: true, connectedClient: true, uid: BOB_UID },
      ],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob queries his own joined rooms
  await assertSucceeds(bobDb.collection("coop_rooms").where("memberUids", "array-contains", BOB_UID).get());

  // Bob (non-host) cannot change room status or hostName
  await assertFails(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).update({
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Eve cannot hijack closed/existing room after host sets openForJoin = false
  await assertSucceeds(
    aliceDb.collection("coop_rooms").doc(ROOM_CODE).update({
      openForJoin: false,
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(eveDb.collection("coop_rooms").doc(ROOM_CODE).get());
});

test("Active room members can submit Co-op actions while non-members are denied, and FINISHED locks writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("coop_rooms").doc(ROOM_CODE).set({
      ...validRoomPayload(),
      status: "ACTIVE",
      openForJoin: false,
      memberUids: [ALICE_UID, BOB_UID],
    });
  });

  // Bob submits a valid command action
  await assertSucceeds(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).collection("actions").doc("act_1").set({
      userId: BOB_UID,
      hostUid: ALICE_UID,
      playerId: "p2",
      actionType: "TAP_WORLD",
      wx: 4.5,
      wy: 6.0,
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Spoofed userId fails
  await assertFails(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).collection("actions").doc("act_2").set({
      userId: ALICE_UID,
      hostUid: ALICE_UID,
      playerId: "p1",
      actionType: "END_TURN",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Outsider Eve cannot post an action
  await assertFails(
    eveDb.collection("coop_rooms").doc(ROOM_CODE).collection("actions").doc("act_3").set({
      userId: EVE_UID,
      hostUid: ALICE_UID,
      playerId: "p3",
      actionType: "END_TURN",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Host listens using matching .where("hostUid", "==", ALICE_UID) and cleans up processed action
  await assertSucceeds(
    aliceDb.collection("coop_rooms").doc(ROOM_CODE).collection("actions").where("hostUid", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("coop_rooms").doc(ROOM_CODE).collection("actions").doc("act_1").delete()
  );

  // Terminal state lock: once FINISHED, room cannot be updated
  await assertSucceeds(
    aliceDb.collection("coop_rooms").doc(ROOM_CODE).update({
      status: "FINISHED",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.collection("coop_rooms").doc(ROOM_CODE).update({
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("Host can sync customTemplates and non-hosts cannot alter them; FIGHT_FIRST action allowed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const customTemplates = [
    { id: "von_ryans_leaper", name: "Von Ryan's Leaper", points: 85, moveCm: 20, strength: 6 }
  ];

  // Host creates room with customTemplates
  await assertSucceeds(
    aliceDb.collection("coop_rooms").doc(ROOM_CODE).set({
      ...validRoomPayload(),
      customTemplates,
    })
  );

  // Host updates customTemplates in LOBBY
  await assertSucceeds(
    aliceDb.collection("coop_rooms").doc(ROOM_CODE).update({
      customTemplates: [
        { id: "von_ryans_leaper", name: "Von Ryan's Leaper", points: 95, moveCm: 22, strength: 7 }
      ],
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Bob joins, then tries to overwrite customTemplates -> must fail
  await assertSucceeds(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).update({
      memberUids: [ALICE_UID, BOB_UID],
      players: [
        { id: "p1", name: "Commander 1", faction: "MARINES", slotMode: "HOST", ready: true, connectedClient: true, uid: ALICE_UID },
        { id: "p2", name: "Bob", faction: "XENOS", slotMode: "LAN_CLIENT", ready: true, connectedClient: true, uid: BOB_UID },
      ],
      updatedAt: new Date(Date.now() - 300),
    })
  );

  await assertFails(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).update({
      customTemplates: [{ id: "intercessors", strength: 99 }],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Host starts battle -> Bob submits FIGHT_FIRST action
  await assertSucceeds(
    aliceDb.collection("coop_rooms").doc(ROOM_CODE).update({
      status: "ACTIVE",
      openForJoin: false,
      updatedAt: new Date(Date.now() - 150),
    })
  );

  await assertSucceeds(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).collection("actions").doc("act_ff").set({
      userId: BOB_UID,
      hostUid: ALICE_UID,
      playerId: "p2",
      actionType: "FIGHT_FIRST",
      createdAt: new Date(Date.now() - 100),
    })
  );

  await assertSucceeds(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).collection("actions").doc("act_join").set({
      userId: BOB_UID,
      hostUid: ALICE_UID,
      playerId: "p2",
      actionType: "JOIN_SQUAD",
      wx: 0,
      wy: 1,
      createdAt: new Date(Date.now() - 80),
    })
  );

  await assertSucceeds(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).collection("actions").doc("act_pact").set({
      userId: BOB_UID,
      hostUid: ALICE_UID,
      playerId: "p2",
      actionType: "SELECT_DARK_PACT",
      cm: 1,
      createdAt: new Date(Date.now() - 60),
    })
  );
});

test("Host can set and update pointLimit within 500..5000 while invalid bounds and non-host updates fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Out-of-bounds pointLimit on create fails
  await assertFails(
    aliceDb.collection("coop_rooms").doc(ROOM_CODE).set({
      ...validRoomPayload(),
      pointLimit: 100,
    })
  );

  // Valid pointLimit create succeeds
  await assertSucceeds(
    aliceDb.collection("coop_rooms").doc(ROOM_CODE).set({
      ...validRoomPayload(),
      pointLimit: 1500,
    })
  );

  // Host can update pointLimit
  await assertSucceeds(
    aliceDb.collection("coop_rooms").doc(ROOM_CODE).update({
      pointLimit: 2000,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Bob joins, then cannot alter pointLimit
  await assertSucceeds(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).update({
      memberUids: [ALICE_UID, BOB_UID],
      players: [
        { id: "p1", name: "Commander 1", faction: "MARINES", slotMode: "HOST", ready: true, connectedClient: true, uid: ALICE_UID },
        { id: "p2", name: "Bob", faction: "MARINES", slotMode: "LAN_CLIENT", ready: true, connectedClient: true, uid: BOB_UID },
      ],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertFails(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).update({
      pointLimit: 5000,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Members can send their own heartbeat, cannot spoof another member heartbeat, and can clean up FINISHED or stale rooms", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  const freshTs = new Date(Date.now() - 5000);
  await assertSucceeds(
    aliceDb.collection("coop_rooms").doc(ROOM_CODE).set({
      ...validRoomPayload(ALICE_UID, "Commander 1", freshTs),
      heartbeats: {
        [ALICE_UID]: freshTs,
      },
    })
  );

  // Bob joins with his initial heartbeat
  await assertSucceeds(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).update({
      memberUids: [ALICE_UID, BOB_UID],
      players: [
        { id: "p1", name: "Commander 1", faction: "MARINES", slotMode: "HOST", ready: true, connectedClient: true, uid: ALICE_UID },
        { id: "p2", name: "Bob", faction: "MARINES", slotMode: "LAN_CLIENT", ready: true, connectedClient: true, uid: BOB_UID },
      ],
      [`heartbeats.${BOB_UID}`]: freshTs,
      updatedAt: freshTs,
    })
  );

  // Bob updates ONLY his own heartbeat
  const hbTs = new Date(Date.now() - 1000);
  await assertSucceeds(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).update({
      [`heartbeats.${BOB_UID}`]: hbTs,
      updatedAt: hbTs,
    })
  );

  // Bob cannot spoof Alice's heartbeat
  await assertFails(
    bobDb.collection("coop_rooms").doc(ROOM_CODE).update({
      [`heartbeats.${ALICE_UID}`]: hbTs,
      updatedAt: hbTs,
    })
  );

  // Bob cannot delete a fresh active LOBBY room owned by Alice
  await assertFails(bobDb.collection("coop_rooms").doc(ROOM_CODE).delete());

  // Eve (outsider) cannot delete even if stale
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const staleTs = new Date(Date.now() - 10 * 60 * 1000); // 10 minutes ago
    await ctx.firestore().collection("coop_rooms").doc(ROOM_CODE).update({
      updatedAt: staleTs,
    });
  });
  await assertFails(eveDb.collection("coop_rooms").doc(ROOM_CODE).delete());

  // Joined member Bob CAN remove his own memberUid and his own heartbeat on leave, even after another room is FINISHED
  await assertSucceeds(
    aliceDb.collection("coop_rooms").doc("888222").set({
      ...validRoomPayload(ALICE_UID, "Commander 1", freshTs),
      roomCode: "888222",
      heartbeats: {
        [ALICE_UID]: freshTs,
      },
    })
  );
  await assertSucceeds(
    bobDb.collection("coop_rooms").doc("888222").update({
      memberUids: [ALICE_UID, BOB_UID],
      players: [
        { id: "p1", name: "Commander 1", faction: "MARINES", slotMode: "HOST", ready: true, connectedClient: true, uid: ALICE_UID },
        { id: "p2", name: "Bob", faction: "MARINES", slotMode: "LAN_CLIENT", ready: true, connectedClient: true, uid: BOB_UID },
      ],
      [`heartbeats.${BOB_UID}`]: freshTs,
      updatedAt: freshTs,
    })
  );
  // Bob cannot remove Alice's heartbeat while leaving
  await assertFails(
    bobDb.collection("coop_rooms").doc("888222").update({
      memberUids: [ALICE_UID],
      players: [
        { id: "p1", name: "Commander 1", faction: "MARINES", slotMode: "HOST", ready: true, connectedClient: true, uid: ALICE_UID },
        { id: "p2", name: "Bob", faction: "MARINES", slotMode: "LAN_CLIENT", ready: true, connectedClient: false, uid: "" },
      ],
      heartbeats: {},
      updatedAt: hbTs,
    })
  );
  // Bob CAN remove his own heartbeat while leaving
  await assertSucceeds(
    bobDb.collection("coop_rooms").doc("888222").update({
      memberUids: [ALICE_UID],
      players: [
        { id: "p1", name: "Commander 1", faction: "MARINES", slotMode: "HOST", ready: true, connectedClient: true, uid: ALICE_UID },
        { id: "p2", name: "Bob", faction: "MARINES", slotMode: "LAN_CLIENT", ready: true, connectedClient: false, uid: "" },
      ],
      heartbeats: {
        [ALICE_UID]: freshTs,
      },
      updatedAt: hbTs,
    })
  );
  await assertSucceeds(aliceDb.collection("coop_rooms").doc("888222").delete());

  // Joined member Bob CAN delete an abandoned room older than 3 minutes
  await assertSucceeds(bobDb.collection("coop_rooms").doc(ROOM_CODE).delete());

  // Host Alice can always delete her own fresh LOBBY room
  await assertSucceeds(
    aliceDb.collection("coop_rooms").doc("777111").set({
      ...validRoomPayload(ALICE_UID, "Commander 1", freshTs),
      roomCode: "777111",
    })
  );
  await assertSucceeds(aliceDb.collection("coop_rooms").doc("777111").delete());
});

function validSettingsSave(uid = ALICE_UID, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    saveType: "settings",
    schemaVersion: 1,
    clientUpdatedAtMs: Date.now() - 1000,
    payload: {
      soundVolume: 0.8,
      sfxEnabled: true,
      bgmVolume: 0.75,
      bgmEnabled: true,
      graphicsLevel: 3,
      screenBrightness: 1.0,
    },
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSetupSave(uid = ALICE_UID, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    saveType: "setup",
    schemaVersion: 1,
    clientUpdatedAtMs: Date.now() - 1000,
    payload: {
      playerFaction: "MARINES",
      enemyFaction: "BLACK_LEGION",
      pointLimit: 2000,
      p2Enabled: true,
      p4Enabled: true,
      p1Roster: [{ slotId: "p1_1", templateId: "intercessors", weaponOption: "" }],
      p2Roster: [{ slotId: "p2_1", templateId: "incursors", weaponOption: "" }],
      p3Roster: [{ slotId: "p3_1", templateId: "legionaries", weaponOption: "CHAINSWORD" }],
      p4Roster: [{ slotId: "p4_1", templateId: "legionaries", weaponOption: "BOLTGUN" }],
      customTemplates: [{ id: "intercessors", points: 85, squadSize: 5 }],
    },
    createdAt: ts,
    updatedAt: ts,
  };
}

function validBattleSave(uid = ALICE_UID, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    saveType: "battle",
    schemaVersion: 1,
    clientUpdatedAtMs: Date.now() - 1000,
    payload: {
      hasSave: true,
      round: 2,
      activeFaction: "MARINES",
      playerFaction: "MARINES",
      enemyFaction: "BLACK_LEGION",
      mapId: 123456789,
      units: [{ uid: "u1", templateId: "intercessors", x: 5, y: 10, totalWounds: 10 }],
      reserveUnits: [],
      isDeploymentPhase: false,
      deploymentTurnPlayerId: "",
      deploymentTurnPlayerName: "",
      deploymentTeamIndex: 0,
      isCoopMode: true,
      coopTurnOrder: [{ id: "p1", name: "Commander", faction: "MARINES", slotMode: "HOST" }],
      coopTurnIndex: 0,
      activeCoopPlayerId: "p1",
      activeCoopPlayerName: "Commander",
      selectedUnitUid: "u1",
      selectedReserveUnitUid: "",
      templates: [{ id: "intercessors", points: 85 }],
      playerKills: 1,
      enemyKills: 0,
      marineModelsAlive: 5,
      xenosModelsAlive: 4,
      combatLogs: [],
      battleUpdatedAtMs: Date.now() - 1000,
    },
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Cloud Save: owner can create, read, list, partial update all save sections, and cross-user / unauth / malformed writes fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Unauthenticated denied
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("saves").doc("settings").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("saves").doc("settings").set(validSettingsSave())
  );

  // Alice creates settings, setup, and battle cloud save sections
  const createdTs = new Date(Date.now() - 5000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("settings").set(
      validSettingsSave(ALICE_UID, createdTs)
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("setup").set(
      validSetupSave(ALICE_UID, createdTs)
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("battle").set(
      validBattleSave(ALICE_UID, createdTs)
    )
  );

  // Alice reads & lists her own saves
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("battle").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saves").get());

  // Alice performs partial update (preserving createdAt, userId, and saveType)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("settings").update({
      clientUpdatedAtMs: Date.now(),
      payload: {
        soundVolume: 0.5,
        sfxEnabled: false,
        bgmVolume: 0.4,
        bgmEnabled: true,
        graphicsLevel: 4,
        screenBrightness: 1.2,
      },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("settings").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow ghost field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("settings").update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid bounds (graphicsLevel = 9) fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("settings").update({
      payload: {
        soundVolume: 0.5,
        sfxEnabled: true,
        bgmVolume: 0.5,
        bgmEnabled: true,
        graphicsLevel: 9,
        screenBrightness: 1.0,
      },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Unknown saveId fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("unknown_slot").set(
      validSettingsSave(ALICE_UID, createdTs)
    )
  );

  // Future timestamp (> request.time) fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("coop_setup").set({
      userId: ALICE_UID,
      saveType: "coop_setup",
      schemaVersion: 1,
      clientUpdatedAtMs: Date.now(),
      payload: {
        hostCommanderName: "Cmd",
        joinCommanderName: "Cmd2",
        pointLimit: 1000,
        spawnAiEnemyIfSameFaction: true,
        players: [],
        assignedUnits: [],
      },
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's cloud saves
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saves").doc("settings").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saves").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saves").doc("settings").update({
      clientUpdatedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saves").doc("settings").delete());

  // Spoofed userId inside Bob's own path fails
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("saves").doc("settings").set(
      validSettingsSave(ALICE_UID, createdTs)
    )
  );
});

test("Battle Records: owner can create & list immutable records while outsiders and updates fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("battle_records").doc("rec_1").set({
      userId: ALICE_UID,
      winnerFaction: "Ultramarines",
      playerFaction: "Ultramarines",
      playerWon: true,
      rounds: 4,
      playerKills: 6,
      enemyKills: 2,
      recordedAtMs: Date.now() - 3000,
      createdAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("battle_records").get());

  // Immutable: update denied even for owner
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("battle_records").doc("rec_1").update({
      playerKills: 99,
    })
  );

  // Bob cannot list or read Alice's battle records
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("battle_records").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("battle_records").doc("rec_1").get());
});




