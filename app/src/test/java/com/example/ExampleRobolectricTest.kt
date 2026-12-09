package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Crimson Sector", appName)
  }

  @Test
  fun `template serialization preserves pistol attacks and attack count`() {
    val baseTpl = com.example.engine.DefaultCatalog.defaultTemplates.first { it.id == "hellblasters" }
    val customTpl = baseTpl.copy(attacksPerModel = 4, pistolAttacks = 3, mainWeaponPistol = true)
    val json = com.example.engine.DefaultCatalog.serializeTemplates(mapOf(customTpl.id to customTpl))
    val restored = com.example.engine.DefaultCatalog.deserializeTemplates(json)["hellblasters"]
    org.junit.Assert.assertNotNull(restored)
    assertEquals(4, restored!!.attacksPerModel)
    assertEquals(3, restored.pistolAttacks)
    org.junit.Assert.assertTrue(restored.mainWeaponPistol)
  }

  @Test
  fun `terminator weapon serialization and legacy migration work properly`() {
    val termiBase = com.example.engine.DefaultCatalog.defaultTemplates.first { it.id == "terminators" }
    val clawsCustom = termiBase.copy(
      terminatorWeapon = com.example.model.TerminatorWeaponChoice.LIGHTNING_CLAWS,
      mainWeaponName = "Twin Lightning Claws",
      woundsPerModel = 3,
      attacksPerModel = 5,
      strength = 5,
      damage = 1
    )
    val json = com.example.engine.DefaultCatalog.serializeTemplates(mapOf(clawsCustom.id to clawsCustom))
    val restored = com.example.engine.DefaultCatalog.deserializeTemplates(json)["terminators"]
    org.junit.Assert.assertNotNull(restored)
    assertEquals(com.example.model.TerminatorWeaponChoice.LIGHTNING_CLAWS, restored!!.terminatorWeapon)
    assertEquals("Twin Lightning Claws", restored.mainWeaponName)
    assertEquals(5, restored.attacksPerModel)

    // Pre-patch saved Terminator had range = 4 and old combined name without terminatorWeapon -> migrates to Hammer & Shield (range 1)
    val legacyJson = """[{"id":"terminators","range":4,"woundsPerModel":4,"attacksPerModel":3,"strength":6,"damage":2,"mainWeaponName":"Lightning Claws & Thunder Hammer"}]"""
    val migrated = com.example.engine.DefaultCatalog.deserializeTemplates(legacyJson)["terminators"]
    org.junit.Assert.assertNotNull(migrated)
    assertEquals(com.example.model.TerminatorWeaponChoice.THUNDER_HAMMER_SHIELD, migrated!!.terminatorWeapon)
    assertEquals(1, migrated.range)
    assertEquals("Thunder Hammer & Storm Shield", migrated.mainWeaponName)
  }

  @Test
  fun `serializer and coop snapshot preserve unit owners and turn order`() {
    val map = com.example.engine.MapGenerator.generateSectorMap(99L)
    val sectorMap = com.example.model.SectorMap(99L, map)
    val templates = com.example.engine.DefaultCatalog.defaultTemplates.associateBy { it.id }
    val marineTpl = templates.getValue("intercessors")
    val termiTpl = templates.getValue("terminators")

    val u1 = com.example.model.BattleUnit(
      uid = "coop_p1_1",
      template = marineTpl,
      faction = com.example.model.Faction.MARINES,
      x = 1,
      y = 5,
      facing = com.example.model.Facing.EAST,
      totalWounds = marineTpl.maxTotalWounds,
      maxTotalWounds = marineTpl.maxTotalWounds,
      moveCmLeft = marineTpl.moveCm.toFloat(),
      ownerPlayerId = "p1",
      ownerPlayerName = "Commander 1 (Host)"
    )
    val u2 = com.example.model.BattleUnit(
      uid = "coop_p2_1",
      template = termiTpl,
      faction = com.example.model.Faction.MARINES,
      x = 2,
      y = 6,
      facing = com.example.model.Facing.EAST,
      totalWounds = termiTpl.maxTotalWounds,
      maxTotalWounds = termiTpl.maxTotalWounds,
      moveCmLeft = termiTpl.moveCm.toFloat(),
      ownerPlayerId = "p2",
      ownerPlayerName = "Commander 2"
    )

    val bgTpl = templates.getValue("bladeguard_veterans")
    val u3 = com.example.model.BattleUnit(
      uid = "coop_p1_bg",
      template = bgTpl,
      faction = com.example.model.Faction.MARINES,
      x = 3,
      y = 5,
      facing = com.example.model.Facing.EAST,
      totalWounds = bgTpl.maxTotalWounds,
      maxTotalWounds = bgTpl.maxTotalWounds,
      moveCmLeft = bgTpl.moveCm.toFloat(),
      ownerPlayerId = "p1",
      ownerPlayerName = "Commander 1 (Host)",
      bladeguardRerollBuffActive = true
    )

    val unitsJson = com.example.engine.BattleStateSerializer.serializeUnits(listOf(u1, u2, u3))
    val restored = com.example.engine.BattleStateSerializer.deserializeUnits(unitsJson, templates)
    assertEquals(3, restored.size)
    assertEquals("p1", restored[0].ownerPlayerId)
    assertEquals("Commander 2", restored[1].ownerPlayerName)
    org.junit.Assert.assertTrue(restored[2].bladeguardRerollBuffActive)

    val p1 = com.example.model.CoopPlayer("p1", "Commander 1 (Host)", com.example.model.Faction.MARINES, com.example.model.CoopSlotMode.HOST)
    val p2 = com.example.model.CoopPlayer("p2", "Commander 2", com.example.model.Faction.MARINES, com.example.model.CoopSlotMode.LAN_CLIENT)
    val state = com.example.viewmodel.BattleUiState(
      active = true,
      round = 2,
      activeFaction = com.example.model.Faction.MARINES,
      playerFaction = com.example.model.Faction.MARINES,
      map = sectorMap,
      units = listOf(u1, u2),
      selectedUnitUid = u2.uid,
      isCoopMode = true,
      coopTurnOrder = listOf(p1, p2),
      coopTurnIndex = 1,
      activeCoopPlayerId = "p2",
      activeCoopPlayerName = "Commander 2",
      localControlledPlayerId = "p2"
    )
    org.junit.Assert.assertFalse(state.canCommandUnit(u1))
    org.junit.Assert.assertTrue(state.canCommandUnit(u2))

    val snap = com.example.engine.BattleStateSerializer.serializeCoopBattleSnapshot(state, templates)
    val applied = com.example.engine.BattleStateSerializer.applyCoopBattleSnapshot(snap, com.example.viewmodel.BattleUiState())
    org.junit.Assert.assertNotNull(applied)
    assertEquals("p2", applied!!.activeCoopPlayerId)
    assertEquals(2, applied.round)
    assertEquals(2, applied.coopTurnOrder.size)
    assertEquals("Commander 2", applied.activeCoopPlayerName)
  }

  @Test
  fun `coop lobby snapshot preserves room code players point limit and assigned units`() {
    val lobbyState = com.example.model.CoopState(
      inRoom = true,
      roomCode = "739204",
      hostIp = "192.168.1.44",
      pointLimit = 1500,
      spawnAiEnemyIfSameFaction = false
    )
    val json = com.example.engine.BattleStateSerializer.serializeCoopLobbySnapshot(lobbyState)
    val clientApplied = com.example.engine.BattleStateSerializer.applyCoopLobbySnapshot(
      json,
      com.example.model.CoopState(inRoom = false, roomCode = "000000")
    )
    org.junit.Assert.assertNotNull(clientApplied)
    org.junit.Assert.assertTrue(clientApplied!!.inRoom)
    assertEquals("739204", clientApplied.roomCode)
    assertEquals(1500, clientApplied.pointLimit)
    assertEquals(4, clientApplied.players.size)
    assertEquals(lobbyState.assignedUnits.size, clientApplied.assignedUnits.size)
    org.junit.Assert.assertFalse(clientApplied.spawnAiEnemyIfSameFaction)
  }

  @Test
  fun `shared screen removed and host cannot control p2 p3 p4 or AI turns`() {
    val modeNames = com.example.model.CoopSlotMode.entries.map { it.name }
    org.junit.Assert.assertFalse(modeNames.contains("LOCAL_PLAYER"))
    org.junit.Assert.assertTrue(modeNames.contains("AI_BOT"))

    val map = com.example.model.SectorMap(99L, com.example.engine.MapGenerator.generateSectorMap(99L))
    val marineTpl = com.example.engine.DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
    val u1 = com.example.model.BattleUnit("u_p1", marineTpl, com.example.model.Faction.MARINES, 1, 5, com.example.model.Facing.EAST, marineTpl.maxTotalWounds, marineTpl.maxTotalWounds, 15f, ownerPlayerId = "p1")
    val u2 = u1.copy(uid = "u_p2", x = 2, ownerPlayerId = "p2")
    val u3 = u1.copy(uid = "u_p3", x = 22, facing = com.example.model.Facing.WEST, ownerPlayerId = "p3")

    val p1 = com.example.model.CoopPlayer("p1", "Host", com.example.model.Faction.MARINES, com.example.model.CoopSlotMode.HOST, connectedClient = true)
    val p2 = com.example.model.CoopPlayer("p2", "AI Ally", com.example.model.Faction.MARINES, com.example.model.CoopSlotMode.AI_BOT)
    val p3 = com.example.model.CoopPlayer("p3", "Friend", com.example.model.Faction.XENOS, com.example.model.CoopSlotMode.LAN_CLIENT, connectedClient = true)

    val hostOnP1Turn = com.example.viewmodel.BattleUiState(
      active = true,
      map = map,
      units = listOf(u1, u2, u3),
      isCoopMode = true,
      coopTurnOrder = listOf(p1, p2, p3),
      activeCoopPlayerId = "p1",
      localControlledPlayerId = "p1"
    )
    org.junit.Assert.assertTrue(hostOnP1Turn.isPlayerTurn)
    org.junit.Assert.assertTrue(hostOnP1Turn.canCommandUnit(u1))
    org.junit.Assert.assertFalse(hostOnP1Turn.canCommandUnit(u2))

    // Host must NOT be able to control P2 (AI_BOT) or P3 (LAN_CLIENT)
    val hostDuringP2Turn = hostOnP1Turn.copy(activeCoopPlayerId = "p2")
    org.junit.Assert.assertFalse(hostDuringP2Turn.isPlayerTurn)
    org.junit.Assert.assertFalse(hostDuringP2Turn.canCommandUnit(u2))

    val hostDuringP3Turn = hostOnP1Turn.copy(activeCoopPlayerId = "p3")
    org.junit.Assert.assertFalse(hostDuringP3Turn.isPlayerTurn)
    org.junit.Assert.assertFalse(hostDuringP3Turn.canCommandUnit(u3))

    // Deployment phase also locks Host out when it is P3's deployment turn
    val hostDuringP3Deploy = hostOnP1Turn.copy(isDeploymentPhase = true, deploymentTurnPlayerId = "p3")
    org.junit.Assert.assertFalse(hostDuringP3Deploy.isPlayerTurn)
  }

  @Test
  fun `11th edition catalog migration upgrades pre-11e configs and persists custom ld oc and squadSize`() {
    val pre11eJson = """
      [
        {"id":"intercessors","points":80,"squadSize":5,"strength":4},
        {"id":"termagants","points":60,"squadSize":5,"attacksPerModel":2},
        {"id":"terminators","points":175,"terminatorWeapon":"LIGHTNING_CLAWS","damage":1}
      ]
    """.trimIndent()
    val upgraded = com.example.engine.DefaultCatalog.deserializeTemplates(pre11eJson)
    assertEquals(85, upgraded.getValue("intercessors").points)
    assertEquals(5, upgraded.getValue("intercessors").strength)
    assertEquals(55, upgraded.getValue("termagants").points)
    assertEquals(10, upgraded.getValue("termagants").squadSize)
    assertEquals(180, upgraded.getValue("terminators").points)
    assertEquals(com.example.model.TerminatorWeaponChoice.LIGHTNING_CLAWS, upgraded.getValue("terminators").terminatorWeapon)
    assertEquals(6, upgraded.getValue("terminators").attacksPerModel)

    val byId = com.example.engine.DefaultCatalog.defaultTemplates.associateBy { it.id }.toMutableMap()
    val termagants = byId.getValue("termagants")
    byId["termagants"] = termagants.copy(points = 65, squadSize = 10, leadership = 7, objectiveControl = 3)
    val roundTripped = com.example.engine.DefaultCatalog.deserializeTemplates(
      com.example.engine.DefaultCatalog.serializeTemplates(byId)
    )
    assertEquals(65, roundTripped.getValue("termagants").points)
    assertEquals(10, roundTripped.getValue("termagants").squadSize)
    assertEquals(7, roundTripped.getValue("termagants").leadership)
    assertEquals(3, roundTripped.getValue("termagants").objectiveControl)
  }

  @Test
  fun `coop battle snapshot preserves detailed combat dice logs`() {
    val templates = com.example.engine.DefaultCatalog.defaultTemplates.associateBy { it.id }
    val map = com.example.model.SectorMap(42L, com.example.engine.MapGenerator.generateSectorMap(42L))
    val sampleLog = com.example.model.CombatLogEntry(
      id = 701L,
      round = 2,
      faction = com.example.model.Faction.MARINES,
      title = "INTERCESSOR SQUAD ▸ GENESTEALERS",
      subtitle = "BOLT RIFLE • RANGED",
      steps = listOf(
        com.example.model.DiceStepDetail(
          phaseName = "HIT",
          stepLabel = "BS 3+",
          targetNeeded = 3,
          rolled = 6,
          passed = 4,
          failed = 2,
          diceValues = listOf(6, 5, 4, 3, 2, 1),
          note = ""
        ),
        com.example.model.DiceStepDetail(
          phaseName = "WOUND",
          stepLabel = "S5 vs T5 (4+)",
          targetNeeded = 4,
          rolled = 4,
          passed = 3,
          failed = 1,
          diceValues = listOf(6, 5, 4, 2),
          note = ""
        ),
        com.example.model.DiceStepDetail(
          phaseName = "SAVE",
          stepLabel = "SV 5+",
          targetNeeded = 5,
          rolled = 3,
          passed = 1,
          failed = 2,
          diceValues = listOf(6, 3, 1),
          note = "AP-1"
        )
      ),
      resultSummary = "4 Hits • 3 Wounds • 1 Saved • -2W",
      isCounterOrFightFirst = false,
      isSuccess = true
    )

    val state = com.example.viewmodel.BattleUiState(
      active = true,
      round = 2,
      map = map,
      isCoopMode = true,
      combatLogs = listOf(sampleLog)
    )
    val snap = com.example.engine.BattleStateSerializer.serializeCoopBattleSnapshot(state, templates)
    val restored = com.example.engine.BattleStateSerializer.applyCoopBattleSnapshot(snap, com.example.viewmodel.BattleUiState())
    org.junit.Assert.assertNotNull(restored)
    assertEquals(1, restored!!.combatLogs.size)
    val log = restored.combatLogs.first()
    assertEquals(701L, log.id)
    assertEquals(2, log.round)
    assertEquals(3, log.steps.size)
    assertEquals(6, log.steps[0].rolled)
    assertEquals(4, log.steps[0].passed)
    assertEquals(2, log.steps[0].failed)
    assertEquals(listOf(6, 5, 4, 3, 2, 1), log.steps[0].diceValues)
    assertEquals("AP-1", log.steps[2].note)
  }

  @Test
  fun `per squad weapon options survive roster coop lobby and battle unit serialization`() {
    val templates = com.example.engine.DefaultCatalog.defaultTemplates.associateBy { it.id }
    val legBase = templates.getValue("legionaries")

    // 1. Skirmish roster slots can carry independent weaponOption on duplicate squads
    val roster = listOf(
      com.example.model.RosterSlot("s1", "legionaries", com.example.model.LegionaryWeaponChoice.BOLTGUN.name),
      com.example.model.RosterSlot("s2", "legionaries", com.example.model.LegionaryWeaponChoice.CHAINSWORD.name),
      com.example.model.RosterSlot("s3", "terminators", com.example.model.TerminatorWeaponChoice.LIGHTNING_CLAWS.name),
      com.example.model.RosterSlot("s4", "devastator_centurion", squadSizeOverride = 6)
    )
    val rosterJson = com.example.engine.DefaultCatalog.serializeRoster(roster)
    val restoredRoster = com.example.engine.DefaultCatalog.deserializeRoster(rosterJson, emptyList())
    assertEquals(4, restoredRoster.size)
    assertEquals("BOLTGUN", restoredRoster[0].weaponOption)
    assertEquals("CHAINSWORD", restoredRoster[1].weaponOption)
    assertEquals("LIGHTNING_CLAWS", restoredRoster[2].weaponOption)
    assertEquals(6, restoredRoster[3].squadSizeOverride)

    // 2. Co-op lobby snapshot preserves per-unit weaponOption for Host & Clients
    val lobbyState = com.example.model.CoopState(
      inRoom = true,
      roomCode = "555111",
      assignedUnits = listOf(
        com.example.model.CoopRosterUnit("c1", "p1", "legionaries", com.example.model.LegionaryWeaponChoice.BOLTGUN.name),
        com.example.model.CoopRosterUnit("c2", "p2", "legionaries", com.example.model.LegionaryWeaponChoice.CHAINSWORD.name)
      )
    )
    val lobbyJson = com.example.engine.BattleStateSerializer.serializeCoopLobbySnapshot(lobbyState)
    val restoredLobby = com.example.engine.BattleStateSerializer.applyCoopLobbySnapshot(lobbyJson, com.example.model.CoopState())
    org.junit.Assert.assertNotNull(restoredLobby)
    assertEquals("BOLTGUN", restoredLobby!!.assignedUnits[0].weaponOption)
    assertEquals("CHAINSWORD", restoredLobby.assignedUnits[1].weaponOption)

    // 3. Battle units from the same templateId preserve their individual resolved weapons across serializeUnits/deserializeUnits
    val boltTpl = legBase.resolveWeaponOption("BOLTGUN")
    val chainTpl = legBase.resolveWeaponOption("CHAINSWORD")
    val u1 = com.example.model.BattleUnit("u_bolt", boltTpl, com.example.model.Faction.BLACK_LEGION, 1, 2, com.example.model.Facing.EAST, boltTpl.maxTotalWounds, boltTpl.maxTotalWounds, 15f)
    val u2 = com.example.model.BattleUnit("u_chain", chainTpl, com.example.model.Faction.BLACK_LEGION, 1, 3, com.example.model.Facing.EAST, chainTpl.maxTotalWounds, chainTpl.maxTotalWounds, 15f)
    val unitsJson = com.example.engine.BattleStateSerializer.serializeUnits(listOf(u1, u2))
    val restoredUnits = com.example.engine.BattleStateSerializer.deserializeUnits(unitsJson, templates)
    assertEquals(2, restoredUnits.size)
    assertEquals("Boltgun", restoredUnits[0].template.mainWeaponName)
    assertEquals("Close combat weapon", restoredUnits[0].template.effectiveMeleeWeaponName)
    assertEquals("Astartes Chainsword", restoredUnits[1].template.mainWeaponName)
    assertEquals(1, restoredUnits[1].template.range)

    // 4. Saved legacy Legionaries without legionaryWeapon migrate away from combined Chainsword melee
    val legacyEd20 = """[{"catalogEdition":20,"id":"legionaries","mainWeaponName":"Boltgun","meleeWeaponName":"Astartes Chainsword","meleeAttacks":4,"meleeStrength":5,"meleeArmorPen":1}]"""
    val migratedLeg = com.example.engine.DefaultCatalog.deserializeTemplates(legacyEd20).getValue("legionaries")
    assertEquals(com.example.model.LegionaryWeaponChoice.BOLTGUN, migratedLeg.legionaryWeapon)
    assertEquals("Close combat weapon", migratedLeg.meleeWeaponName)
    assertEquals(3, migratedLeg.meleeAttacks)
  }

  @Test
  fun malumCaedoExtraMeleeStateSerializationRoundTrip() {
    val templates = com.example.engine.DefaultCatalog.defaultTemplates.associateBy { it.id }
    val caedoTpl = templates.getValue("malum_caedo")
    val caedo = com.example.model.BattleUnit(
      uid = "mc_ser",
      template = caedoTpl,
      faction = com.example.model.Faction.MARINES,
      x = 5,
      y = 5,
      facing = com.example.model.Facing.EAST,
      totalWounds = caedoTpl.maxTotalWounds,
      maxTotalWounds = caedoTpl.maxTotalWounds,
      moveCmLeft = caedoTpl.moveCm.toFloat(),
      hasUsedExtraMelee = true,
      powerSwordProfile = com.example.model.PowerSwordProfile.SWEEP
    )
    val json = com.example.engine.BattleStateSerializer.serializeUnits(listOf(caedo))
    val restored = com.example.engine.BattleStateSerializer.deserializeUnits(json, templates)
    assertEquals(1, restored.size)
    org.junit.Assert.assertTrue(restored[0].hasUsedExtraMelee)
    assertEquals(com.example.model.PowerSwordProfile.SWEEP, restored[0].powerSwordProfile)
  }

  @Test
  fun `online reconnect store saves loads clears and GameViewModel restores Host and Client battles`() {
    val context = ApplicationProvider.getApplicationContext<Context>() as android.app.Application
    val session = com.example.data.SavedOnlineSession(
      roomCode = "912345",
      userId = "user_alpha",
      slotId = "p2",
      isHost = false,
      hostName = "Commander Rex",
      status = "ACTIVE"
    )
    com.example.data.OnlineReconnectStore.save(context, session)
    val loaded = com.example.data.OnlineReconnectStore.load(context, "user_alpha")
    org.junit.Assert.assertNotNull(loaded)
    assertEquals("912345", loaded!!.roomCode)
    assertEquals("p2", loaded.slotId)
    org.junit.Assert.assertFalse(loaded.isHost)

    // Mismatched roomCode clear should NOT remove the saved session
    com.example.data.OnlineReconnectStore.clear(context, "user_alpha", onlyIfRoomCode = "000000")
    org.junit.Assert.assertNotNull(com.example.data.OnlineReconnectStore.load(context, "user_alpha"))

    // Matching roomCode clear removes it
    com.example.data.OnlineReconnectStore.clear(context, "user_alpha", onlyIfRoomCode = "912345")
    org.junit.Assert.assertNull(com.example.data.OnlineReconnectStore.load(context, "user_alpha"))

    // 12-hour expiry check
    val nowMs = 1_700_000_000_000L
    val agedSession = session.copy(savedAtMs = nowMs)
    val rawJson = agedSession.toJsonString()
    org.junit.Assert.assertNotNull(com.example.data.SavedOnlineSession.fromJsonString(rawJson, nowMs + 60_000L))
    org.junit.Assert.assertNull(
      com.example.data.SavedOnlineSession.fromJsonString(
        rawJson,
        nowMs + com.example.data.SavedOnlineSession.MAX_AGE_MS + 1000L
      )
    )

    val templates = com.example.engine.DefaultCatalog.defaultTemplates.associateBy { it.id }
    val marineTpl = templates.getValue("intercessors")
    val xenosTpl = templates.getValue("genestealers")
    val map = com.example.model.SectorMap(77L, com.example.engine.MapGenerator.generateSectorMap(77L))
    val p1 = com.example.model.CoopPlayer("p1", "Host", com.example.model.Faction.MARINES, com.example.model.CoopSlotMode.HOST, connectedClient = true)
    val p2 = com.example.model.CoopPlayer("p2", "Guest", com.example.model.Faction.MARINES, com.example.model.CoopSlotMode.LAN_CLIENT, connectedClient = true)
    val p3 = com.example.model.CoopPlayer("p3", "Enemy", com.example.model.Faction.XENOS, com.example.model.CoopSlotMode.AI_BOT)

    val u1 = com.example.model.BattleUnit("COOP_p1_250", marineTpl, com.example.model.Faction.MARINES, 2, 4, com.example.model.Facing.EAST, 8, 10, 12f, ownerPlayerId = "p1", ownerPlayerName = "Host")
    val u2 = com.example.model.BattleUnit("COOP_p2_251", marineTpl, com.example.model.Faction.MARINES, 3, 5, com.example.model.Facing.EAST, 10, 10, 15f, ownerPlayerId = "p2", ownerPlayerName = "Guest")
    val u3 = com.example.model.BattleUnit("COOP_p3_252", xenosTpl, com.example.model.Faction.XENOS, 12, 5, com.example.model.Facing.WEST, 18, 18, 15f, ownerPlayerId = "p3", ownerPlayerName = "Enemy")

    val syncedBattle = com.example.viewmodel.BattleUiState(
      active = true,
      round = 3,
      activeFaction = com.example.model.Faction.MARINES,
      playerFaction = com.example.model.Faction.MARINES,
      enemyFaction = com.example.model.Faction.XENOS,
      map = map,
      units = listOf(u1, u2, u3),
      selectedUnitUid = u1.uid,
      isCoopMode = true,
      coopTurnOrder = listOf(p1, p2, p3),
      coopTurnIndex = 0,
      activeCoopPlayerId = "p1",
      activeCoopPlayerName = "Host",
      syncRevision = 42L
    )

    // 1. Host reconnect restoration
    val hostVm = com.example.viewmodel.GameViewModel(context)
    var publishedRevision = 0L
    hostVm.onlineHostStatePublisher = { st, _ -> publishedRevision = st.syncRevision }
    hostVm.enterOnlineRoom("912345", "p1", isHost = true)
    hostVm.restoreOnlineBattleState(syncedBattle, roomStatus = "ACTIVE", isHost = true)

    assertEquals(com.example.model.AppScreen.COOP_BATTLE, hostVm.currentScreen.value)
    assertEquals("p1", hostVm.battleState.value.localControlledPlayerId)
    assertEquals(3, hostVm.battleState.value.round)
    assertEquals(3, hostVm.battleState.value.units.size)
    org.junit.Assert.assertTrue("Host syncRevision must bump past restored 42L (got $publishedRevision)", publishedRevision >= 43L)

    // 2. Client reconnect restoration
    val clientVm = com.example.viewmodel.GameViewModel(context)
    clientVm.enterOnlineRoom("912345", "p2", isHost = false)
    clientVm.restoreOnlineBattleState(syncedBattle, roomStatus = "ACTIVE", isHost = false)

    assertEquals(com.example.model.AppScreen.COOP_BATTLE, clientVm.currentScreen.value)
    assertEquals("p2", clientVm.battleState.value.localControlledPlayerId)
    assertEquals(3, clientVm.battleState.value.round)
    assertEquals(3, clientVm.battleState.value.units.size)
  }

  @Test
  fun `endPlayerTurn clears targetPreview prevents duplicate strikes and skips eliminated coop player`() {
    val context = ApplicationProvider.getApplicationContext<Context>() as android.app.Application
    val templates = com.example.engine.DefaultCatalog.defaultTemplates.associateBy { it.id }
    val marineTpl = templates.getValue("intercessors")
    val xenosTpl = templates.getValue("genestealers")
    val map = com.example.model.SectorMap(88L, com.example.engine.MapGenerator.generateSectorMap(88L))

    val p1 = com.example.model.CoopPlayer("p1", "Host", com.example.model.Faction.MARINES, com.example.model.CoopSlotMode.HOST, connectedClient = true)
    val p2 = com.example.model.CoopPlayer("p2", "Fallen Ally", com.example.model.Faction.MARINES, com.example.model.CoopSlotMode.LAN_CLIENT, connectedClient = true)
    val p3 = com.example.model.CoopPlayer("p3", "Rival", com.example.model.Faction.XENOS, com.example.model.CoopSlotMode.LAN_CLIENT, connectedClient = true)

    val u1 = com.example.model.BattleUnit("u_p1", marineTpl, com.example.model.Faction.MARINES, 2, 5, com.example.model.Facing.EAST, marineTpl.maxTotalWounds, marineTpl.maxTotalWounds, 15f, ownerPlayerId = "p1", ownerPlayerName = "Host")
    // u2 belongs to p2 but is already eliminated (totalWounds = 0), so ending p1's turn should skip p2 and go straight to p3
    val u2Dead = u1.copy(uid = "u_p2", totalWounds = 0, ownerPlayerId = "p2", ownerPlayerName = "Fallen Ally")
    val u3 = com.example.model.BattleUnit("u_p3", xenosTpl, com.example.model.Faction.XENOS, 12, 5, com.example.model.Facing.WEST, xenosTpl.maxTotalWounds, xenosTpl.maxTotalWounds, 15f, ownerPlayerId = "p3", ownerPlayerName = "Rival")

    val vm = com.example.viewmodel.GameViewModel(context)
    val initialBattle = com.example.viewmodel.BattleUiState(
      active = true,
      round = 1,
      activeFaction = com.example.model.Faction.MARINES,
      playerFaction = com.example.model.Faction.MARINES,
      enemyFaction = com.example.model.Faction.XENOS,
      map = map,
      units = listOf(u1, u2Dead, u3),
      selectedUnitUid = u1.uid,
      isCoopMode = true,
      coopTurnOrder = listOf(p1, p2, p3),
      coopTurnIndex = 0,
      activeCoopPlayerId = "p1",
      activeCoopPlayerName = "Host",
      localControlledPlayerId = "p1",
      syncRevision = 10L
    )

    vm.enterOnlineRoom("881122", "p1", isHost = true)
    vm.restoreOnlineBattleState(initialBattle, roomStatus = "ACTIVE", isHost = true)

    // Out-of-range strike attempt should clear targetPreview without triggering a dice-roll animation
    vm.onWorldTapped(u3.worldX, u3.worldY)
    vm.confirmStrike()
    org.junit.Assert.assertNull(vm.battleState.value.targetPreview)
    org.junit.Assert.assertFalse(vm.battleState.value.isAnimating)

    // Ending p1's turn must skip eliminated p2 and advance directly to p3
    vm.endPlayerTurn()
    assertEquals("p3", vm.battleState.value.activeCoopPlayerId)
  }
}
