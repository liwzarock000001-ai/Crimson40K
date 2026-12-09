package com.example

import com.example.engine.AiController
import com.example.engine.AiDecision
import com.example.engine.DefaultCatalog
import com.example.engine.MapGenerator
import com.example.engine.SquadFormation
import com.example.engine.TacticalRules
import com.example.model.BattleUnit
import com.example.model.CoverTag
import com.example.model.Facing
import com.example.model.Faction
import com.example.model.GridPos
import com.example.model.RosterSlot
import com.example.model.TerrainType
import com.example.model.TerminatorWeaponChoice
import com.example.model.UnitArchetype
import com.example.model.UnitRoleCategory
import com.example.model.UnitTemplate
import com.example.model.WeaponMode
import com.example.ui.battle.UnitMeshSculptor3D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class TacticalEngineTest {

    @Test
    fun pathfindingAvoidsRuinWallsAndOccupiedTiles() {
        val map = MapGenerator.generateSectorMap(42L)
        val tpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val unit = BattleUnit(
            uid = "u1",
            template = tpl,
            faction = Faction.MARINES,
            x = 6,
            y = 10,
            facing = Facing.EAST,
            totalWounds = tpl.maxTotalWounds,
            maxTotalWounds = tpl.maxTotalWounds,
            moveCmLeft = tpl.moveCm.toFloat()
        )
        val search = TacticalRules.computeReachableTiles(unit, map, listOf(unit))
        assertTrue(search.costs.isNotEmpty())
        assertFalse(GridPos(8, 10) in search.costs) // PILLAR
        assertFalse(GridPos(6, 10) in search.costs) // Start tile excluded
    }

    @Test
    fun flankingAndRearCoverTagDetection() {
        val map = MapGenerator.generateSectorMap(1L)
        val marineTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val xenosTpl = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" }

        val attacker = BattleUnit(
            uid = "m1",
            template = marineTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 6,
            facing = Facing.EAST,
            totalWounds = marineTpl.maxTotalWounds,
            maxTotalWounds = marineTpl.maxTotalWounds,
            moveCmLeft = 12f
        )
        val defenderFacingEast = BattleUnit(
            uid = "x1",
            template = xenosTpl,
            faction = Faction.XENOS,
            x = 5,
            y = 6,
            facing = Facing.EAST,
            totalWounds = xenosTpl.maxTotalWounds,
            maxTotalWounds = xenosTpl.maxTotalWounds,
            moveCmLeft = 15f
        )
        assertEquals(CoverTag.OPEN, TacticalRules.evaluateCoverTag(attacker, defenderFacingEast, map))

        val outcome = TacticalRules.resolveAttack(
            attacker = attacker,
            primaryTarget = defenderFacingEast,
            allUnits = listOf(attacker, defenderFacingEast),
            mode = WeaponMode.MAIN,
            map = map,
            rng = Random(7)
        )
        assertTrue(outcome.totalDamageDealt > 0)
    }

    @Test
    fun aiSelectsValidActionAgainstEnemy() {
        val map = MapGenerator.generateSectorMap(1L)
        val marineTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val xenosTpl = DefaultCatalog.defaultTemplates.first { it.id == "termagants" }
        val marine = BattleUnit("m1", marineTpl, Faction.MARINES, 2, 6, Facing.EAST, marineTpl.maxTotalWounds, marineTpl.maxTotalWounds, 15f)
        val xenos = BattleUnit("x1", xenosTpl, Faction.XENOS, 12, 6, Facing.WEST, xenosTpl.maxTotalWounds, xenosTpl.maxTotalWounds, 15f)

        val decision = AiController.decideNextAction(Faction.XENOS, listOf(marine, xenos), map)
        assertNotNull(decision)
        assertTrue(decision is AiDecision.Move || decision is AiDecision.Attack || decision is AiDecision.Advance || decision is AiDecision.Charge)
    }

    @Test
    fun allSculptedUnitMeshesBuildWithValidFiniteGeometry() {
        for (archetype in com.example.model.UnitArchetype.entries) {
            val mesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(archetype)
            assertTrue("Expected vertices for $archetype", mesh.vertexCount > 50)
            assertEquals("Strided 10-float layout for $archetype", 0, mesh.data.size % 10)
            for (v in mesh.data) {
                assertTrue("Non-finite vertex value in $archetype", v.isFinite())
            }
        }
    }

    @Test
    fun tabletopWoundChartAndSavesWorkAuthentically() {
        assertEquals(2, TacticalRules.woundRollNeeded(8, 4))
        assertEquals(3, TacticalRules.woundRollNeeded(5, 4))
        assertEquals(4, TacticalRules.woundRollNeeded(4, 4))
        assertEquals(5, TacticalRules.woundRollNeeded(4, 5))
        assertEquals(6, TacticalRules.woundRollNeeded(4, 8))

        val marineTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val termiTpl = DefaultCatalog.defaultTemplates.first { it.id == "terminators" }
        val gantTpl = DefaultCatalog.defaultTemplates.first { it.id == "termagants" }

        val marine = BattleUnit("m", marineTpl, Faction.MARINES, 2, 2, Facing.EAST, marineTpl.maxTotalWounds, marineTpl.maxTotalWounds, 15f)
        val termi = BattleUnit("t", termiTpl, Faction.MARINES, 3, 2, Facing.EAST, termiTpl.maxTotalWounds, termiTpl.maxTotalWounds, 12f)
        val gant = BattleUnit("g", gantTpl, Faction.XENOS, 4, 2, Facing.WEST, gantTpl.maxTotalWounds, gantTpl.maxTotalWounds, 15f)

        // Marine 3+ Sv vs AP-2 -> 5+
        assertEquals(5 to false, TacticalRules.computeEffectiveSave(marine, 2, CoverTag.OPEN))
        // Marine 3+ Sv in Cover vs AP0 stays 3+, vs AP-1 improves back to 3+
        assertEquals(3 to false, TacticalRules.computeEffectiveSave(marine, 0, CoverTag.COVER))
        assertEquals(3 to false, TacticalRules.computeEffectiveSave(marine, 1, CoverTag.COVER))
        // Terminator 2+/4++ vs AP-3 uses 4++ Invulnerable Save
        assertEquals(4 to true, TacticalRules.computeEffectiveSave(termi, 3, CoverTag.OPEN))
        // Termagant 5+ vs AP-2 -> 7 (No Save); in Cover vs AP0 -> 3+ (+2 bonus)
        assertEquals(7 to false, TacticalRules.computeEffectiveSave(gant, 2, CoverTag.OPEN))
        assertEquals(3 to false, TacticalRules.computeEffectiveSave(gant, 0, CoverTag.COVER))
    }

    @Test
    fun traitorGuardsmenProximitySaveBonusWorks() {
        val traitorTpl = DefaultCatalog.defaultTemplates.first { it.id == "traitor_guardsmen" }
        val enemyTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val traitor = BattleUnit("tg", traitorTpl, Faction.BLACK_LEGION, 2, 2, Facing.EAST, traitorTpl.maxTotalWounds, traitorTpl.maxTotalWounds, 15f)
        val enemyNear = BattleUnit("en", enemyTpl, Faction.MARINES, 3, 2, Facing.WEST, enemyTpl.maxTotalWounds, enemyTpl.maxTotalWounds, 15f)
        val enemyFar = BattleUnit("ef", enemyTpl, Faction.MARINES, 10, 10, Facing.WEST, enemyTpl.maxTotalWounds, enemyTpl.maxTotalWounds, 15f)

        assertEquals(4 to false, TacticalRules.computeEffectiveSave(traitor, 0, CoverTag.OPEN, listOf(traitor, enemyNear)))
        assertEquals(5 to false, TacticalRules.computeEffectiveSave(traitor, 0, CoverTag.OPEN, listOf(traitor, enemyFar)))
    }

    @Test
    fun tabletopTargetPreviewDistinguishesBsAndWs() {
        val map = MapGenerator.generateSectorMap(1L)
        val intercessorTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val warriorTpl = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" }

        val rangedMarine = BattleUnit("m", intercessorTpl, Faction.MARINES, 0, 6, Facing.EAST, intercessorTpl.maxTotalWounds, intercessorTpl.maxTotalWounds, 15f)
        val meleeMarine = BattleUnit("m_adj", intercessorTpl, Faction.MARINES, 4, 6, Facing.EAST, intercessorTpl.maxTotalWounds, intercessorTpl.maxTotalWounds, 15f)
        val warrior = BattleUnit("w", warriorTpl, Faction.XENOS, 5, 6, Facing.WEST, warriorTpl.maxTotalWounds, warriorTpl.maxTotalWounds, 15f)

        val rangedPreview = TacticalRules.canTarget(rangedMarine, warrior, WeaponMode.MAIN, map, listOf(rangedMarine, warrior))
        assertNotNull(rangedPreview)
        assertFalse(rangedPreview!!.isMelee)
        // Intercessor BS 3+ with stationary (+1) => 2+
        assertEquals(2, rangedPreview.hitRollNeeded)
        assertEquals(4, rangedPreview.targetToughness)

        val meleePreview = TacticalRules.canTarget(warrior, meleeMarine, WeaponMode.MAIN, map, listOf(warrior, meleeMarine))
        assertNotNull(meleePreview)
        assertTrue(meleePreview!!.isMelee)
        assertEquals(2, meleePreview.hitRollNeeded) // Genestealer WS 2+
        assertEquals(5, meleePreview.woundRollNeeded) // S4 vs T5 => 5+
    }

    @Test
    fun woundAllocationPreventsExcessDamageSpilloverBetweenModels() {
        // Squad of 5x 1W Termagants (total 5W) hit by a D3 attack -> only 1W kills front model (no spillover!)
        assertEquals(1, TacticalRules.allocateWoundDamage(5, woundsPerModel = 1, rawAttackDamage = 3))
        // Squad of 5x 2W Intercessors (total 10W) hit by D3 -> 2W kills front model (no 3rd point spills over)
        assertEquals(2, TacticalRules.allocateWoundDamage(10, woundsPerModel = 2, rawAttackDamage = 3))
        // Wounded 2W Intercessor with 1W left (total 9W) hit by D2 -> only 1W finishes wounded model
        assertEquals(1, TacticalRules.allocateWoundDamage(9, woundsPerModel = 2, rawAttackDamage = 2))
        // Single 12W Dreadnought takes full D3 damage cleanly
        assertEquals(3, TacticalRules.allocateWoundDamage(12, woundsPerModel = 12, rawAttackDamage = 3))
    }

    @Test
    fun centimeterMovementPreviewSupportsFractionalDistancesAndForwardSteps() {
        val map = MapGenerator.generateSectorMap(1L)
        val marineTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val marine = BattleUnit(
            uid = "m1",
            template = marineTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 5,
            facing = Facing.EAST,
            totalWounds = marineTpl.maxTotalWounds,
            maxTotalWounds = marineTpl.maxTotalWounds,
            moveCmLeft = 15f
        )

        // Move forward 3.0 cm -> +1.0 tile in +X direction
        val forward3 = TacticalRules.computeForwardCmPreview(marine, 3f, listOf(marine), map)
        assertNotNull(forward3)
        assertEquals(3.0f, forward3!!.distanceCm, 0.05f)
        assertEquals(3.0f, forward3.targetX, 0.05f)
        assertEquals(5.0f, forward3.targetY, 0.05f)

        // Tap world point 1.5 tiles ahead of squad's leading model in open lane -> 4.5 cm
        val leadEast = TacticalRules.leadingModelProjectionTiles(marine, 1f, 0f, listOf(marine))
        val tapPreview = TacticalRules.computeCmMovePreview(marine, 3.5f + leadEast, 5.0f, listOf(marine), map)
        assertNotNull(tapPreview)
        assertEquals(4.5f, tapPreview!!.distanceCm, 0.05f)
        assertEquals(3.5f, tapPreview.targetX, 0.05f)

        // Tapping directly inside/against PILLAR at (8, 10) should be blocked
        val nearPillar = marine.copy(x = 6, y = 10, worldX = 6.0f, worldY = 10.0f)
        val blockedWall = TacticalRules.computeCmMovePreview(nearPillar, 8.0f, 10.0f, listOf(nearPillar), map)
        assertEquals(null, blockedWall)
    }

    @Test
    fun tabletopPhaseRulesAllowShootAndMeleeWithoutActionPoints() {
        val map = MapGenerator.generateSectorMap(1L)
        val intercessorTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val assaultTpl = DefaultCatalog.defaultTemplates.first { it.id == "assault_intercessors" }
        val warriorTpl = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" }

        val shooter = BattleUnit("m1", intercessorTpl, Faction.MARINES, 0, 5, Facing.EAST, intercessorTpl.maxTotalWounds, intercessorTpl.maxTotalWounds, 15f)
        val brawler = BattleUnit("m2", assaultTpl, Faction.MARINES, 4, 6, Facing.EAST, assaultTpl.maxTotalWounds, assaultTpl.maxTotalWounds, 18f)
        val enemy = BattleUnit("x1", warriorTpl, Faction.XENOS, 5, 6, Facing.WEST, warriorTpl.maxTotalWounds, warriorTpl.maxTotalWounds, 15f)

        // Ranged shooter fires once -> hasShot becomes true and blocks further ranged shots this turn
        val shootOutcome = TacticalRules.resolveAttack(shooter, enemy, listOf(shooter, enemy), WeaponMode.MAIN, map, Random(1))
        assertTrue(shootOutcome.updatedAttacker.hasShot)
        assertFalse(TacticalRules.canUseMode(shootOutcome.updatedAttacker, WeaponMode.MAIN))
        assertFalse(TacticalRules.canUseMode(shootOutcome.updatedAttacker, WeaponMode.PISTOL))
        assertFalse(TacticalRules.canUseMode(shootOutcome.updatedAttacker, WeaponMode.SKILL))

        // Assault Intercessor fires Pistol (Shooting phase) and can STILL Fight in Melee (Fight phase)
        val pistolOutcome = TacticalRules.resolveAttack(brawler, enemy, listOf(brawler, enemy), WeaponMode.PISTOL, map, Random(2))
        assertTrue(pistolOutcome.updatedAttacker.hasShot)
        assertFalse(pistolOutcome.updatedAttacker.hasFought)
        assertFalse(TacticalRules.canUseMode(pistolOutcome.updatedAttacker, WeaponMode.PISTOL))
        assertTrue(TacticalRules.canUseMode(pistolOutcome.updatedAttacker, WeaponMode.MAIN))

        val meleeOutcome = TacticalRules.resolveAttack(pistolOutcome.updatedAttacker, enemy, listOf(pistolOutcome.updatedAttacker, enemy), WeaponMode.MAIN, map, Random(3))
        assertTrue(meleeOutcome.updatedAttacker.hasFought)
        assertFalse(TacticalRules.canUseMode(meleeOutcome.updatedAttacker, WeaponMode.MAIN))
        assertFalse(TacticalRules.canUseMode(meleeOutcome.updatedAttacker, WeaponMode.SKILL))
    }

    @Test
    fun advanceRollsD6AndBlocksChargeAndNonAssaultWeapons() {
        val (roll, bonusCm) = TacticalRules.rollAdvanceBonus(Random(42))
        assertTrue(roll in 1..6)
        assertEquals(roll.toFloat(), bonusCm, 0.01f)

        val intercessorTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" } // Assault = true
        val hellblasterTpl = DefaultCatalog.defaultTemplates.first { it.id == "hellblasters" } // 11e Assault = true
        val dreadTpl = DefaultCatalog.defaultTemplates.first { it.id == "dreadnought" } // Macro Plasma Assault = false

        val advancedIntercessor = BattleUnit(
            uid = "m_adv1",
            template = intercessorTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 5,
            facing = Facing.EAST,
            totalWounds = intercessorTpl.maxTotalWounds,
            maxTotalWounds = intercessorTpl.maxTotalWounds,
            moveCmLeft = intercessorTpl.moveCm + bonusCm,
            hasAdvanced = true
        )
        // Advanced unit cannot Charge, cannot fire Pistol, CAN shoot Assault Bolt Rifle
        assertFalse(advancedIntercessor.canAdvance)
        assertFalse(advancedIntercessor.canCharge)
        assertTrue(advancedIntercessor.canShoot)
        assertTrue(TacticalRules.canUseMode(advancedIntercessor, WeaponMode.MAIN))
        assertFalse(TacticalRules.canUseMode(advancedIntercessor, WeaponMode.PISTOL))

        // In 11th Edition, Hellblasters' Plasma Incinerator has [ASSAULT]
        assertTrue(hellblasterTpl.mainWeaponAssault)
        val advancedHellblaster = BattleUnit(
            uid = "m_adv2",
            template = hellblasterTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 6,
            facing = Facing.EAST,
            totalWounds = hellblasterTpl.maxTotalWounds,
            maxTotalWounds = hellblasterTpl.maxTotalWounds,
            moveCmLeft = hellblasterTpl.moveCm + bonusCm,
            hasAdvanced = true
        )
        assertFalse(advancedHellblaster.canCharge)
        assertTrue(advancedHellblaster.canShoot)
        assertTrue(TacticalRules.canUseMode(advancedHellblaster, WeaponMode.MAIN))
        assertFalse(TacticalRules.canUseMode(advancedHellblaster, WeaponMode.PISTOL))

        // Non-Assault Macro Plasma Incinerator cannot shoot or charge after Advancing
        val advancedDread = BattleUnit(
            uid = "m_adv3",
            template = dreadTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 7,
            facing = Facing.EAST,
            totalWounds = dreadTpl.maxTotalWounds,
            maxTotalWounds = dreadTpl.maxTotalWounds,
            moveCmLeft = dreadTpl.moveCm + bonusCm,
            hasAdvanced = true
        )
        assertFalse(advancedDread.canCharge)
        assertFalse(advancedDread.canShoot)
        assertFalse(TacticalRules.canUseMode(advancedDread, WeaponMode.MAIN))
        assertFalse(TacticalRules.canUseMode(advancedDread, WeaponMode.SKILL))
    }

    @Test
    fun chargeComputesEngagementSpotAndEnablesMeleeForChargedUnits() {
        val map = MapGenerator.generateSectorMap(1L)
        val intercessorTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val warriorTpl = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" }

        val charger = BattleUnit("m1", intercessorTpl, Faction.MARINES, 5, 8, Facing.EAST, intercessorTpl.maxTotalWounds, intercessorTpl.maxTotalWounds, 0f)
        val enemy = BattleUnit("x1", warriorTpl, Faction.XENOS, 10, 8, Facing.WEST, warriorTpl.maxTotalWounds, warriorTpl.maxTotalWounds, 15f)

        val preview = TacticalRules.findChargeEngagementSpot(charger, enemy, listOf(charger, enemy), map)
        assertNotNull(preview)
        assertTrue(preview!!.requiredRoll in 2..12)
        assertTrue(preview.path.isNotEmpty())

        // After Charge lands adjacent to enemy, shooting is blocked and Melee WS fight is unlocked
        val chargedUnit = charger.copy(
            x = 9,
            y = 8,
            worldX = preview.destinationX,
            worldY = preview.destinationY,
            hasCharged = true
        )
        assertFalse(chargedUnit.canShoot)
        assertTrue(chargedUnit.canFight)
        assertFalse(TacticalRules.canUseMode(chargedUnit, WeaponMode.PISTOL))

        val meleePreview = TacticalRules.canTarget(chargedUnit, enemy, WeaponMode.MAIN, map)
        assertNotNull(meleePreview)
        assertTrue(meleePreview!!.isMelee)
        assertTrue(meleePreview.inRange)
        assertEquals(3, meleePreview.hitRollNeeded) // Intercessor WS 3+
    }

    @Test
    fun baseSquadSizesAndWeaponAttacksAreConfigurable() {
        val termis = DefaultCatalog.defaultTemplates.first { it.id == "terminators" }
        val hellblasters = DefaultCatalog.defaultTemplates.first { it.id == "hellblasters" }

        // Verify base squad sizes are 5
        assertEquals(5, termis.squadSize)
        assertEquals(20, termis.maxTotalWounds) // 5 models * 4W = 20W
        assertEquals(5, hellblasters.squadSize)
        assertEquals(10, hellblasters.maxTotalWounds) // 5 models * 2W = 10W

        // Unit attacks count scales with aliveModels * attacksPerModel (main) or pistolAttacks (pistol)
        val fullHellblaster = BattleUnit(
            uid = "h1",
            template = hellblasters,
            faction = Faction.MARINES,
            x = 2,
            y = 2,
            facing = Facing.EAST,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 15f
        )
        assertEquals(5, fullHellblaster.aliveModels)
        assertEquals(10, TacticalRules.attacksCount(fullHellblaster, WeaponMode.MAIN)) // 5 * 2
        assertEquals(5, TacticalRules.attacksCount(fullHellblaster, WeaponMode.PISTOL)) // 5 * 1

        // Custom template with adjusted attacks: Main A=4, Pistol A=3
        val customTpl = hellblasters.copy(attacksPerModel = 4, pistolAttacks = 3)
        val customUnit = fullHellblaster.copy(
            template = customTpl,
            totalWounds = 6 // 3 models alive (3 * 2W = 6W)
        )
        assertEquals(3, customUnit.aliveModels)
        assertEquals(12, TacticalRules.attacksCount(customUnit, WeaponMode.MAIN)) // 3 models * 4 attacks = 12
        assertEquals(9, TacticalRules.attacksCount(customUnit, WeaponMode.PISTOL)) // 3 models * 3 pistol attacks = 9
    }

    @Test
    fun engagedMeleeBlocksNonPistolRangedAndAllowsPistols() {
        val map = MapGenerator.generateSectorMap(1L)
        val intercessorTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" } // has Bolt Pistol
        val hellblasterTpl = DefaultCatalog.defaultTemplates.first { it.id == "hellblasters" } // has Plasma Pistol
        val warriorTpl = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" }

        // Intercessor engaged with adjacent Warrior at (3,6), plus distant Warrior at (6,6)
        val intercessor = BattleUnit("m1", intercessorTpl, Faction.MARINES, 2, 6, Facing.EAST, intercessorTpl.maxTotalWounds, intercessorTpl.maxTotalWounds, 15f)
        val adjacentFoe = BattleUnit("x1", warriorTpl, Faction.XENOS, 3, 6, Facing.WEST, warriorTpl.maxTotalWounds, warriorTpl.maxTotalWounds, 15f)
        val distantFoe = BattleUnit("x2", warriorTpl, Faction.XENOS, 6, 6, Facing.WEST, warriorTpl.maxTotalWounds, warriorTpl.maxTotalWounds, 15f)
        val allUnits = listOf(intercessor, adjacentFoe, distantFoe)

        assertTrue(TacticalRules.isEngagedInMelee(intercessor, allUnits))

        // Non-pistol main weapon (Bolt Rifle) CANNOT shoot distant enemy while engaged
        assertEquals(null, TacticalRules.canTarget(intercessor, distantFoe, WeaponMode.MAIN, map, allUnits))
        // Non-pistol ranged SKILL is also blocked while engaged
        assertFalse(TacticalRules.canUseMode(intercessor, WeaponMode.SKILL, allUnits))
        assertEquals(null, TacticalRules.canTarget(intercessor, distantFoe, WeaponMode.SKILL, map, allUnits))

        // Targeting the adjacent foe in MAIN mode switches to MELEE (WS)
        val meleeVsAdjacent = TacticalRules.canTarget(intercessor, adjacentFoe, WeaponMode.MAIN, map, allUnits)
        assertNotNull(meleeVsAdjacent)
        assertTrue(meleeVsAdjacent!!.isMelee)

        // Bolt Pistol CAN shoot even while engaged in melee!
        assertTrue(TacticalRules.canUseMode(intercessor, WeaponMode.PISTOL, allUnits))
        val pistolVsAdjacent = TacticalRules.canTarget(intercessor, adjacentFoe, WeaponMode.PISTOL, map, allUnits)
        assertNotNull(pistolVsAdjacent)
        assertFalse(pistolVsAdjacent!!.isMelee)
        assertTrue(pistolVsAdjacent.inRange)

        // Main weapon WITH Pistol tag CAN shoot while engaged in melee!
        val pistolTaggedHellblaster = BattleUnit(
            "m2",
            hellblasterTpl.copy(mainWeaponPistol = true),
            Faction.MARINES,
            2,
            6,
            Facing.EAST,
            hellblasterTpl.maxTotalWounds,
            hellblasterTpl.maxTotalWounds,
            15f
        )
        val shootWithPistolTag = TacticalRules.canTarget(pistolTaggedHellblaster, distantFoe, WeaponMode.MAIN, map, listOf(pistolTaggedHellblaster, adjacentFoe, distantFoe))
        assertNotNull(shootWithPistolTag)
        assertFalse(shootWithPistolTag!!.isMelee)
    }

    @Test
    fun meleeCounterAttackUsesSurvivingModelsWeaponStats() {
        val map = MapGenerator.generateSectorMap(1L)
        val termiTpl = DefaultCatalog.defaultTemplates.first { it.id == "terminators" }
        val warriorTpl = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" }

        // Terminator squad (5x 4W = 20W, reduced to 12W -> 3 surviving models) attacks adjacent Warrior
        val attacker = BattleUnit("m1", termiTpl, Faction.MARINES, 2, 6, Facing.EAST, 12, termiTpl.maxTotalWounds, 12f)
        val survivor = BattleUnit("x1", warriorTpl, Faction.XENOS, 3, 6, Facing.WEST, warriorTpl.maxTotalWounds, warriorTpl.maxTotalWounds, 15f)

        val counter = TacticalRules.resolveMeleeCounterAttack(survivor, attacker, map, Random(7))
        assertNotNull(counter)
        assertTrue(counter!!.hits > 0 || counter.floatingTexts.isNotEmpty())

        // Eliminated target (0 wounds left) cannot counter-attack
        val deadDefender = survivor.copy(totalWounds = 0)
        assertEquals(null, TacticalRules.resolveMeleeCounterAttack(deadDefender, attacker, map, Random(7)))
    }

    @Test
    fun vonRyansLeaperPassivesCloakAndTargetWeaponNameWork() {
        val map = MapGenerator.generateSectorMap(1L)
        val intercessorTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val leaperTpl = DefaultCatalog.defaultTemplates.first { it.id == "von_ryans_leaper" }

        val shooter = BattleUnit("m1", intercessorTpl, Faction.MARINES, 1, 6, Facing.EAST, intercessorTpl.maxTotalWounds, intercessorTpl.maxTotalWounds, 15f)
        val leaper = BattleUnit("x_vr", leaperTpl, Faction.XENOS, 6, 6, Facing.WEST, leaperTpl.maxTotalWounds, leaperTpl.maxTotalWounds, 20f)

        // Ranged shot at Von Ryan's Leaper has -1 BS (+1 to hit roll needed: stationary 2+ becomes 3+)
        val rangedPreview = TacticalRules.canTarget(shooter, leaper, WeaponMode.MAIN, map, listOf(shooter, leaper))
        assertNotNull(rangedPreview)
        assertFalse(rangedPreview!!.isMelee)
        assertEquals(3, rangedPreview.hitRollNeeded)
        assertEquals(intercessorTpl.mainWeaponName, rangedPreview.weaponName)

        // Activate Chameleonic Cloak (1 turn invisible, 3 turn cooldown)
        val cloakedLeaper = TacticalRules.activateSelfSkillIfApplicable(leaper)
        assertNotNull(cloakedLeaper)
        assertEquals(1, cloakedLeaper!!.stealthTurnsLeft)
        assertEquals(3, cloakedLeaper.skillCooldownLeft)
        assertTrue(cloakedLeaper.isCloaked)

        // Cloaked Leaper cannot be targeted in ranged, melee, charge, or counter-attack
        assertEquals(null, TacticalRules.canTarget(shooter, cloakedLeaper, WeaponMode.MAIN, map, listOf(shooter, cloakedLeaper)))
        val adjMarine = shooter.copy(x = 5, y = 6, worldX = 5f, worldY = 6f)
        assertEquals(null, TacticalRules.canTarget(adjMarine, cloakedLeaper, WeaponMode.MAIN, map, listOf(adjMarine, cloakedLeaper)))
        assertEquals(null, TacticalRules.findChargeEngagementSpot(shooter, cloakedLeaper, listOf(shooter, cloakedLeaper), map))
        assertEquals(null, TacticalRules.resolveMeleeCounterAttack(adjMarine, cloakedLeaper, map, Random(1)))

        // Cloaked Leaper cannot Move, Advance, or Charge while stealth is active
        assertFalse(cloakedLeaper.canAdvance)
        assertFalse(cloakedLeaper.canCharge)
        assertFalse(TacticalRules.canAdvance(cloakedLeaper, listOf(shooter, cloakedLeaper)))
        assertEquals(null, TacticalRules.computeCmMovePreview(cloakedLeaper, 8f, 6f, listOf(shooter, cloakedLeaper), map))
        assertEquals(null, TacticalRules.computeForwardCmPreview(cloakedLeaper, 6f, listOf(shooter, cloakedLeaper), map))
        assertTrue(TacticalRules.computeReachableTiles(cloakedLeaper, map, listOf(shooter, cloakedLeaper)).costs.isEmpty())
        assertEquals(null, TacticalRules.findChargeEngagementSpot(cloakedLeaper, shooter, listOf(shooter, cloakedLeaper), map))

        // Uncloaked Leaper engaged in melee cannot activate Chameleonic Cloak
        assertTrue(TacticalRules.isEngagedInMelee(leaper, listOf(adjMarine, leaper)))
        assertFalse(TacticalRules.canUseMode(leaper, WeaponMode.SKILL, listOf(adjMarine, leaper)))
        assertEquals(null, TacticalRules.activateSelfSkillIfApplicable(leaper, listOf(adjMarine, leaper)))
    }

    @Test
    fun chargeRespectsMax12CmPerPipDistance() {
        val map = MapGenerator.generateSectorMap(1L)
        val intercessorTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val warriorTpl = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" }

        // 4 tiles = 12.0 cm center-to-center; adjacent engagement spot sits ~1.1 tiles from enemy (<= 12 cm) -> valid
        val chargerNear = BattleUnit("m_near", intercessorTpl, Faction.MARINES, 5, 8, Facing.EAST, intercessorTpl.maxTotalWounds, intercessorTpl.maxTotalWounds, 0f)
        val enemy = BattleUnit("x1", warriorTpl, Faction.XENOS, 9, 8, Facing.WEST, warriorTpl.maxTotalWounds, warriorTpl.maxTotalWounds, 15f)
        val nearPreview = TacticalRules.findChargeEngagementSpot(chargerNear, enemy, listOf(chargerNear, enemy), map)
        assertNotNull(nearPreview)
        assertTrue(nearPreview!!.distanceCm <= 12.0f)

        // 9 tiles center-to-center -> outer model edge gap > 14 cm (needs > 12 cm move even to reach 2cm engagement) -> denied!
        val chargerFar = BattleUnit("m_far", intercessorTpl, Faction.MARINES, 0, 8, Facing.EAST, intercessorTpl.maxTotalWounds, intercessorTpl.maxTotalWounds, 0f)
        val farPreview = TacticalRules.findChargeEngagementSpot(chargerFar, enemy, listOf(chargerFar, enemy), map)
        assertEquals(null, farPreview)
    }

    @Test
    fun allMeleeAttacksEnforce2CmReach() {
        val map = MapGenerator.generateSectorMap(1L)
        val assaultTpl = DefaultCatalog.defaultTemplates.first { it.id == "assault_intercessors" }
        val termiTpl = DefaultCatalog.defaultTemplates.first { it.id == "terminators" }
        val warriorTpl = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" }

        // Adjacent squads -> outer models within 2.0cm -> WITHIN melee reach
        val closeMarine = BattleUnit("m1", assaultTpl, Faction.MARINES, 2, 6, Facing.EAST, assaultTpl.maxTotalWounds, assaultTpl.maxTotalWounds, 18f)
        val closeTermi = BattleUnit("m2", termiTpl, Faction.MARINES, 2, 5, Facing.EAST, termiTpl.maxTotalWounds, termiTpl.maxTotalWounds, 12f)
        val enemy = BattleUnit("x1", warriorTpl, Faction.XENOS, 3, 6, Facing.WEST, warriorTpl.maxTotalWounds, warriorTpl.maxTotalWounds, 15f)

        val closeMain = TacticalRules.canTarget(closeMarine, enemy, WeaponMode.MAIN, map, listOf(closeMarine, enemy))
        assertNotNull(closeMain)
        assertTrue(closeMain!!.inRange)
        assertTrue(closeMain.isMelee)

        val closeSkill = TacticalRules.canTarget(closeMarine, enemy, WeaponMode.SKILL, map, listOf(closeMarine, enemy))
        assertNull(closeSkill) // Requires Charge to use Skill

        val chargedMarine = closeMarine.copy(hasCharged = true)
        val chargedSkill = TacticalRules.canTarget(chargedMarine, enemy, WeaponMode.SKILL, map, listOf(chargedMarine, enemy))
        assertNotNull(chargedSkill)
        assertTrue(chargedSkill!!.inRange)
        assertTrue(chargedSkill.isMelee)

        val closeTermiHammer = TacticalRules.canTarget(closeTermi, enemy, WeaponMode.MAIN, map, listOf(closeTermi, enemy))
        assertNotNull(closeTermiHammer)
        assertTrue(closeTermiHammer!!.inRange)
        assertTrue(closeTermiHammer.isMelee)

        // Move enemy out so nearest model edge-to-edge gap exceeds 2.0 cm (~0.667 tiles) for both Assault Intercessors & Terminators
        val outOf2CmEnemy = enemy.copy(x = 6, y = 6, worldX = 6.0f, worldY = 6.0f)
        assertTrue(TacticalRules.minModelEdgeDistanceTiles(closeMarine, closeMarine.worldX, closeMarine.worldY, outOf2CmEnemy, listOf(closeMarine, outOf2CmEnemy)) > TacticalRules.MELEE_REACH_TILES)
        assertTrue(TacticalRules.minModelEdgeDistanceTiles(closeTermi, closeTermi.worldX, closeTermi.worldY, outOf2CmEnemy, listOf(closeTermi, outOf2CmEnemy)) > TacticalRules.MELEE_REACH_TILES)

        val tooFarMain = TacticalRules.canTarget(closeMarine, outOf2CmEnemy, WeaponMode.MAIN, map, listOf(closeMarine, outOf2CmEnemy))
        assertEquals(false, tooFarMain?.inRange ?: false)

        val tooFarSkill = TacticalRules.canTarget(closeMarine, outOf2CmEnemy, WeaponMode.SKILL, map, listOf(closeMarine, outOf2CmEnemy))
        assertEquals(false, tooFarSkill?.inRange ?: false)

        val tooFarTermi = TacticalRules.canTarget(closeTermi, outOf2CmEnemy, WeaponMode.MAIN, map, listOf(closeTermi, outOf2CmEnemy))
        assertEquals(false, tooFarTermi?.inRange ?: false)
    }

    @Test
    fun assaultTerminatorDefaultsToHammerAndShieldAndSwitchesModelWithLightningClaws() {
        val termiTpl = DefaultCatalog.defaultTemplates.first { it.id == "terminators" }
        assertEquals(com.example.model.TerminatorWeaponChoice.THUNDER_HAMMER_SHIELD, termiTpl.terminatorWeapon)
        assertEquals(1, termiTpl.range)
        assertEquals("Thunder Hammer & Storm Shield", termiTpl.mainWeaponName)
        assertEquals(4, termiTpl.woundsPerModel)
        assertEquals(8, termiTpl.strength)
        assertEquals(3, termiTpl.damage)
        assertTrue(termiTpl.mainDevastatingWounds)
        assertTrue(termiTpl.terminatorHammerProfile?.devastatingWounds == true)
        assertFalse(termiTpl.terminatorClawsProfile?.devastatingWounds == true)

        val resolvedClaws = termiTpl.resolveWeaponOption(com.example.model.TerminatorWeaponChoice.LIGHTNING_CLAWS.name)
        assertFalse(resolvedClaws.mainDevastatingWounds)
        val resolvedHammer = resolvedClaws.resolveWeaponOption(com.example.model.TerminatorWeaponChoice.THUNDER_HAMMER_SHIELD.name)
        assertTrue(resolvedHammer.mainDevastatingWounds)

        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val targetTpl = DefaultCatalog.defaultTemplates.first { it.id == "dreadnought" }
        val termiUnit = BattleUnit("t_dw", termiTpl, Faction.MARINES, 4, 10, Facing.EAST, 4, termiTpl.maxTotalWounds, 12f) // 1 model -> 3 attacks
        val dreadTarget = BattleUnit("d_dw", targetTpl, Faction.XENOS, 5, 10, Facing.WEST, targetTpl.maxTotalWounds, targetTpl.maxTotalWounds, 0f)
        val preview = TacticalRules.canTarget(termiUnit, dreadTarget, WeaponMode.MAIN, openMap, listOf(termiUnit, dreadTarget))!!
        assertTrue(preview.devastatingWounds)

        // Attack 1: Hit 4 (WS3+), Wound 6 (Crit -> Devastating Wounds 3 MW bypassing Sv2+/4+); Attacks 2-3 miss (Hit 1)
        val dwRolls = intArrayOf(4, 6, 1, 1)
        var dwIdx = 0
        val dwRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                val v = if (dwIdx < dwRolls.size) dwRolls[dwIdx] else 1
                dwIdx++
                return v.coerceIn(from, until - 1)
            }
        }
        val dwOutcome = TacticalRules.resolveAttack(termiUnit, dreadTarget, listOf(termiUnit, dreadTarget), WeaponMode.MAIN, openMap, dwRng)
        assertEquals(3, dwOutcome.totalDamageDealt)
        val saveStep = dwOutcome.logEntries.first().steps.firstOrNull { it.phaseName == "SAVE" }
        assertEquals("NO SAVE (DEV WOUNDS)", saveStep?.stepLabel)
        assertEquals(0, saveStep?.rolled)

        val clawsTpl = termiTpl.copy(
            terminatorWeapon = com.example.model.TerminatorWeaponChoice.LIGHTNING_CLAWS,
            mainWeaponName = "Twin Lightning Claws",
            woundsPerModel = 3,
            attacksPerModel = 6,
            strength = 5,
            armorPen = 2,
            damage = 1,
            range = 1
        )
        assertEquals(com.example.model.TerminatorWeaponChoice.LIGHTNING_CLAWS, clawsTpl.terminatorWeapon)
        assertEquals(1, clawsTpl.range)

        val hammerMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(com.example.model.UnitArchetype.TERMINATOR, "")
        val clawsMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(com.example.model.UnitArchetype.TERMINATOR, "CLAWS")
        assertTrue(hammerMesh.vertexCount > 50)
        assertTrue(clawsMesh.vertexCount > 100_000)
        assertNotNull("Expected embedded texture for Lightning Claws GLB", clawsMesh.textureBytes)
        assertNotNull("Expected UV coordinates for Lightning Claws GLB", clawsMesh.texCoords)
        assertEquals(0, clawsMesh.data.size % 10)
        assertTrue("Expected distinct geometry between Hammer+Shield and Twin Lightning Claws", hammerMesh.vertexCount != clawsMesh.vertexCount || !hammerMesh.data.contentEquals(clawsMesh.data))

        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var i = 0
        while (i < clawsMesh.data.size) {
            val x = clawsMesh.data[i]
            val y = clawsMesh.data[i + 1]
            val z = clawsMesh.data[i + 2]
            assertTrue(x.isFinite() && y.isFinite() && z.isFinite())
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
            i += 10
        }
        val glbHeight = maxY - minY
        assertEquals(0f, minY, 0.005f)
        assertEquals(0.923f, glbHeight, 0.02f)

        var bMinX = Float.POSITIVE_INFINITY
        var bMaxX = Float.NEGATIVE_INFINITY
        var bMinZ = Float.POSITIVE_INFINITY
        var bMaxZ = Float.NEGATIVE_INFINITY
        i = 0
        while (i < clawsMesh.data.size) {
            val y = clawsMesh.data[i + 1]
            if (y <= glbHeight * 0.045f) {
                val x = clawsMesh.data[i]
                val z = clawsMesh.data[i + 2]
                if (x < bMinX) bMinX = x
                if (x > bMaxX) bMaxX = x
                if (z < bMinZ) bMinZ = z
                if (z > bMaxZ) bMaxZ = z
            }
            i += 10
        }
        assertEquals(0f, (bMinX + bMaxX) * 0.5f, 0.02f)
        assertEquals(0f, (bMinZ + bMaxZ) * 0.5f, 0.02f)
        assertTrue("Lightning Claws must extend along +X", maxX > 0.25f)
        assertTrue("Terminator backpack/base must extend along -X", minX < -0.20f)
    }

    @Test
    fun terminatorGlbReplacesDefaultModelWithMatchingHeightAndCenteredBase() {
        val glbMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(com.example.model.UnitArchetype.TERMINATOR, "")
        val legacyMesh = com.example.ui.battle.UnitMeshSculptor3D.build(com.example.model.UnitArchetype.TERMINATOR, "")

        // Verify the bundled assault_terminatorH_S.glb with UV texture is loaded instead of low-poly fallback
        assertTrue("Expected bundled Terminator GLB mesh", glbMesh.vertexCount > legacyMesh.vertexCount && glbMesh.vertexCount > 50_000)
        assertEquals(0, glbMesh.data.size % 10)
        assertEquals(glbMesh.vertexCount * 2, glbMesh.texCoords?.size)
        assertTrue((glbMesh.textureBytes?.size ?: 0) > 10_000)

        fun computeBounds(data: FloatArray): FloatArray {
            var minX = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY
            var maxZ = Float.NEGATIVE_INFINITY
            var i = 0
            while (i < data.size) {
                val x = data[i]
                val y = data[i + 1]
                val z = data[i + 2]
                assertTrue(x.isFinite() && y.isFinite() && z.isFinite())
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                if (z < minZ) minZ = z
                if (z > maxZ) maxZ = z
                i += 10
            }
            return floatArrayOf(minX, maxX, minY, maxY, minZ, maxZ)
        }

        val glbBounds = computeBounds(glbMesh.data)
        val legacyBounds = computeBounds(legacyMesh.data)
        val glbHeight = glbBounds[3] - glbBounds[2]
        val legacyHeight = legacyBounds[3] - legacyBounds[2]

        assertEquals(0f, glbBounds[2], 0.005f)
        assertEquals(legacyHeight, glbHeight, 0.02f)

        // Base plinth (bottom 4.5%) must be centered near (0, 0) in XZ
        var bMinX = Float.POSITIVE_INFINITY
        var bMaxX = Float.NEGATIVE_INFINITY
        var bMinZ = Float.POSITIVE_INFINITY
        var bMaxZ = Float.NEGATIVE_INFINITY
        var i = 0
        while (i < glbMesh.data.size) {
            val y = glbMesh.data[i + 1]
            if (y <= glbHeight * 0.045f) {
                val x = glbMesh.data[i]
                val z = glbMesh.data[i + 2]
                if (x < bMinX) bMinX = x
                if (x > bMaxX) bMaxX = x
                if (z < bMinZ) bMinZ = z
                if (z > bMaxZ) bMaxZ = z
            }
            i += 10
        }
        assertEquals(0f, (bMinX + bMaxX) * 0.5f, 0.02f)
        assertEquals(0f, (bMinZ + bMaxZ) * 0.5f, 0.02f)
    }

    @Test
    fun bladeguardGlbLoadsWithMatchingHeightAndCenteredBase() {
        val glbMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(com.example.model.UnitArchetype.BLADEGUARD, "")
        val legacyMesh = com.example.ui.battle.UnitMeshSculptor3D.build(com.example.model.UnitArchetype.BLADEGUARD, "")

        assertTrue("Bladeguard GLB must have vertices", glbMesh.vertexCount > 1000)
        assertEquals(0, glbMesh.data.size % 10)

        fun computeBounds(data: FloatArray): FloatArray {
            var minX = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY
            var maxZ = Float.NEGATIVE_INFINITY
            var i = 0
            while (i < data.size) {
                val x = data[i]
                val y = data[i + 1]
                val z = data[i + 2]
                assertTrue(x.isFinite() && y.isFinite() && z.isFinite())
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                if (z < minZ) minZ = z
                if (z > maxZ) maxZ = z
                i += 10
            }
            return floatArrayOf(minX, maxX, minY, maxY, minZ, maxZ)
        }

        val glbBounds = computeBounds(glbMesh.data)
        val legacyBounds = computeBounds(legacyMesh.data)
        val glbHeight = glbBounds[3] - glbBounds[2]
        val legacyHeight = legacyBounds[3] - legacyBounds[2]

        assertEquals(0f, glbBounds[2], 0.005f)
        assertEquals(legacyHeight, glbHeight, 0.03f)

        // Base plinth (bottom 4.5%) must be centered near (0, 0) in XZ
        var bMinX = Float.POSITIVE_INFINITY
        var bMaxX = Float.NEGATIVE_INFINITY
        var bMinZ = Float.POSITIVE_INFINITY
        var bMaxZ = Float.NEGATIVE_INFINITY
        var i = 0
        while (i < glbMesh.data.size) {
            val y = glbMesh.data[i + 1]
            if (y <= glbHeight * 0.045f) {
                val x = glbMesh.data[i]
                val z = glbMesh.data[i + 2]
                if (x < bMinX) bMinX = x
                if (x > bMaxX) bMaxX = x
                if (z < bMinZ) bMinZ = z
                if (z > bMaxZ) bMaxZ = z
            }
            i += 10
        }
        assertEquals(0f, (bMinX + bMaxX) * 0.5f, 0.03f)
        // Unit must face +X (forward-most points in X > 0.25f, backpack in -X < -0.20f)
        assertTrue("Bladeguard front weapon/shield extends along +X", glbBounds[1] > 0.25f)
        assertTrue("Bladeguard backpack extends along -X", glbBounds[0] < -0.20f)
    }

    @Test
    fun incursorSquadGlbLoadsWithMatchingHeightAndCenteredBase() {
        val glbMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(com.example.model.UnitArchetype.INCURSOR, "")
        val legacyMesh = com.example.ui.battle.UnitMeshSculptor3D.build(com.example.model.UnitArchetype.INCURSOR, "")

        assertTrue("Incursor GLB must have vertices", glbMesh.vertexCount > 1000)
        assertEquals(0, glbMesh.data.size % 10)

        fun computeBounds(data: FloatArray): FloatArray {
            var minX = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY
            var maxZ = Float.NEGATIVE_INFINITY
            var i = 0
            while (i < data.size) {
                val x = data[i]
                val y = data[i + 1]
                val z = data[i + 2]
                assertTrue(x.isFinite() && y.isFinite() && z.isFinite())
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                if (z < minZ) minZ = z
                if (z > maxZ) maxZ = z
                i += 10
            }
            return floatArrayOf(minX, maxX, minY, maxY, minZ, maxZ)
        }

        val glbBounds = computeBounds(glbMesh.data)
        val legacyBounds = computeBounds(legacyMesh.data)
        val glbHeight = glbBounds[3] - glbBounds[2]
        val legacyHeight = legacyBounds[3] - legacyBounds[2]

        assertEquals(0f, glbBounds[2], 0.005f)
        assertEquals(legacyHeight, glbHeight, 0.02f)

        // Base plinth (bottom 4.5%) must be centered near (0, 0) in XZ
        var bMinX = Float.POSITIVE_INFINITY
        var bMaxX = Float.NEGATIVE_INFINITY
        var bMinZ = Float.POSITIVE_INFINITY
        var bMaxZ = Float.NEGATIVE_INFINITY
        var i = 0
        while (i < glbMesh.data.size) {
            val y = glbMesh.data[i + 1]
            if (y <= glbHeight * 0.045f) {
                val x = glbMesh.data[i]
                val z = glbMesh.data[i + 2]
                if (x < bMinX) bMinX = x
                if (x > bMaxX) bMaxX = x
                if (z < bMinZ) bMinZ = z
                if (z > bMaxZ) bMaxZ = z
            }
            i += 10
        }
        assertEquals(0f, (bMinX + bMaxX) * 0.5f, 0.03f)
        // Unit must face +X (bolt carbine extends along +X > 0.20f, backpack extends along -X < -0.15f)
        assertTrue("Incursor bolt carbine extends along +X", glbBounds[1] > 0.20f)
        assertTrue("Incursor backpack extends along -X", glbBounds[0] < -0.15f)
    }

    @Test
    fun meleeEngagementLocksMovementAdvanceChargeTeleportAndAiUntilEnemyDies() {
        val map = MapGenerator.generateSectorMap(1L)
        val termiTpl = DefaultCatalog.defaultTemplates.first { it.id == "terminators" }
        val warriorTpl = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" }

        val engagedTermi = BattleUnit("m1", termiTpl, Faction.MARINES, 2, 6, Facing.EAST, termiTpl.maxTotalWounds, termiTpl.maxTotalWounds, 12f)
        val engagedFoe = BattleUnit("x1", warriorTpl, Faction.XENOS, 3, 6, Facing.WEST, warriorTpl.maxTotalWounds, warriorTpl.maxTotalWounds, 15f, skillCooldownLeft = 2)
        val distantFoe = BattleUnit("x2", warriorTpl, Faction.XENOS, 7, 6, Facing.WEST, warriorTpl.maxTotalWounds, warriorTpl.maxTotalWounds, 15f, skillCooldownLeft = 2)
        val engagedUnits = listOf(engagedTermi, engagedFoe, distantFoe)

        assertTrue(TacticalRules.isEngagedInMelee(engagedTermi, engagedUnits))
        assertTrue(TacticalRules.computeReachableTiles(engagedTermi, map, engagedUnits).costs.isEmpty())
        assertEquals(null, TacticalRules.computeCmMovePreview(engagedTermi, 1.0f, 6.0f, engagedUnits, map))
        assertEquals(null, TacticalRules.computeForwardCmPreview(engagedTermi, 3.0f, engagedUnits, map))
        assertFalse(TacticalRules.canAdvance(engagedTermi, engagedUnits))
        assertEquals(null, TacticalRules.findChargeEngagementSpot(engagedTermi, distantFoe, engagedUnits, map))
        assertTrue(TacticalRules.computeTeleportTiles(engagedTermi, map, engagedUnits).isEmpty())

        // AI in melee duel must NEVER Move/Advance/Charge away while engaged foe is alive
        val aiDecision = AiController.decideNextAction(Faction.XENOS, engagedUnits, map)
        assertTrue(aiDecision is AiDecision.Attack || aiDecision is AiDecision.TurnComplete)

        // Once the engaged enemy is eliminated (totalWounds = 0), movement & teleport unlock immediately!
        val deadFoe = engagedFoe.copy(totalWounds = 0)
        val freedUnits = listOf(engagedTermi, deadFoe, distantFoe)
        assertFalse(TacticalRules.isEngagedInMelee(engagedTermi, freedUnits))
        assertTrue(TacticalRules.computeReachableTiles(engagedTermi, map, freedUnits).costs.isNotEmpty())
        assertTrue(TacticalRules.canAdvance(engagedTermi, freedUnits))
        assertNotNull(TacticalRules.computeCmMovePreview(engagedTermi, 1.0f, 6.0f, freedUnits, map))
    }

    @Test
    fun sectorMapExpanded2xTo72x64AndDeploymentZonesCover6BorderColumns() {
        assertEquals(72, MapGenerator.GRID_W)
        assertEquals(64, MapGenerator.GRID_H)
        assertEquals(6, MapGenerator.DEPLOY_COLS)
        val map = MapGenerator.generateSectorMap(99L)
        assertEquals(64, map.size)
        assertEquals(72, map[0].size)

        // Team 0 (West) occupies columns 0..5 and must be 100% walkable
        assertTrue(TacticalRules.isWithinDeploymentZone(0, 32, 0))
        assertTrue(TacticalRules.isWithinDeploymentZone(5, 32, 0))
        assertFalse(TacticalRules.isWithinDeploymentZone(6, 32, 0))
        assertFalse(TacticalRules.isWithinDeploymentZone(68, 32, 0))
        assertFalse(TacticalRules.isWithinDeploymentZone(-1, 32, 0))

        // Team 1 (East) occupies columns 66..71 and must be 100% walkable
        assertTrue(TacticalRules.isWithinDeploymentZone(66, 32, 1))
        assertTrue(TacticalRules.isWithinDeploymentZone(71, 32, 1))
        assertFalse(TacticalRules.isWithinDeploymentZone(65, 32, 1))
        assertFalse(TacticalRules.isWithinDeploymentZone(2, 32, 1))
        assertFalse(TacticalRules.isWithinDeploymentZone(72, 32, 1))

        for (y in 0 until MapGenerator.GRID_H) {
            for (x in listOf(0, 1, 2, 3, 4, 5, 66, 67, 68, 69, 70, 71)) {
                assertTrue("Deployment tile ($x,$y) must be walkable", MapGenerator.isWalkable(map[y][x]))
            }
        }
    }

    @Test
    fun twoVsTwoTeamsSupportSameFactionAndCoverDropsFlankRear() {
        assertEquals(listOf(CoverTag.OPEN, CoverTag.COVER), CoverTag.entries.toList())

        val map = MapGenerator.generateSectorMap(1L)
        val marineTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }

        val p1Marine = BattleUnit(
            uid = "u_p1",
            template = marineTpl,
            faction = Faction.MARINES,
            x = 1,
            y = 8,
            facing = Facing.EAST,
            totalWounds = marineTpl.maxTotalWounds,
            maxTotalWounds = marineTpl.maxTotalWounds,
            moveCmLeft = 15f,
            ownerPlayerId = "p1"
        )
        val p2Marine = p1Marine.copy(uid = "u_p2", x = 2, y = 9, ownerPlayerId = "p2")
        val p3Marine = p1Marine.copy(uid = "u_p3", x = 4, y = 8, facing = Facing.WEST, ownerPlayerId = "p3")
        val aiMarine = p1Marine.copy(uid = "u_ai", x = 6, y = 8, facing = Facing.WEST, ownerPlayerId = "AI")

        assertTrue(p1Marine.isAllyOf(p2Marine))
        assertFalse(p1Marine.isEnemyOf(p2Marine))
        assertTrue(p1Marine.isEnemyOf(p3Marine))
        assertTrue(p1Marine.isEnemyOf(aiMarine))

        val units = listOf(p1Marine, p2Marine, p3Marine, aiMarine)
        val preview = TacticalRules.canTarget(p1Marine, p3Marine, WeaponMode.MAIN, map, units)
        assertNotNull(preview)
        assertEquals(null, TacticalRules.canTarget(p1Marine, p2Marine, WeaponMode.MAIN, map, units))

        // AI controller scoped to aiOwnerId = "AI" only moves/attacks with AI-owned unit against Team 0
        val aiDecision = AiController.decideNextAction(Faction.MARINES, units, map, aiOwnerId = "AI")
        assertNotNull(aiDecision)
        assertTrue(aiDecision !is AiDecision.TurnComplete)

        // Team 1 AI Ally (p2) targets Team 2 (p3/AI) and ignores Team 1 (p1) even in Marine mirror
        val p2AiDecision = AiController.decideNextAction(Faction.MARINES, units, map, aiOwnerId = "p2")
        assertNotNull(p2AiDecision)
        assertTrue(p2AiDecision !is AiDecision.TurnComplete)
        if (p2AiDecision is AiDecision.Attack) {
            assertEquals("u_p2", p2AiDecision.attackerUid)
            assertTrue(p2AiDecision.targetUid in listOf("u_p3", "u_ai"))
        }

        // Team 2 AI (p3) targets Team 1 (p1/p2) and ignores Team 2 (AI)
        val p3AiDecision = AiController.decideNextAction(Faction.MARINES, units, map, aiOwnerId = "p3")
        assertNotNull(p3AiDecision)
        assertTrue(p3AiDecision !is AiDecision.TurnComplete)
        if (p3AiDecision is AiDecision.Attack) {
            assertEquals("u_p3", p3AiDecision.attackerUid)
            assertTrue(p3AiDecision.targetUid in listOf("u_p1", "u_p2"))
        }
    }

    @Test
    fun incursorSkillFiresGunStatsAndMarksTargetForAlliedRangedOnly() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val incursorTpl = DefaultCatalog.defaultTemplates.first { it.id == "incursors" }
        assertEquals(UnitArchetype.INCURSOR, incursorTpl.archetype)
        assertEquals(1, incursorTpl.skillCooldown)
        assertEquals(1, incursorTpl.meleeSustainedHits)
        assertEquals("Paired Combat Blades", incursorTpl.meleeWeaponName)
        assertTrue(UnitMeshSculptor3D.build(UnitArchetype.INCURSOR).vertexCount > 100)

        val allyTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val meleeAllyTpl = DefaultCatalog.defaultTemplates.first { it.id == "assault_intercessors" }
        val enemyTpl = DefaultCatalog.defaultTemplates.first { it.id == "carnifex" }

        val incursor = BattleUnit(
            uid = "u_incursor",
            template = incursorTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 10,
            facing = Facing.EAST,
            totalWounds = incursorTpl.maxTotalWounds,
            maxTotalWounds = incursorTpl.maxTotalWounds,
            moveCmLeft = incursorTpl.moveCm.toFloat(),
            ownerPlayerId = "p1"
        )
        val rangedAlly = BattleUnit(
            uid = "u_ally_ranged",
            template = allyTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 12,
            facing = Facing.EAST,
            totalWounds = allyTpl.maxTotalWounds,
            maxTotalWounds = allyTpl.maxTotalWounds,
            moveCmLeft = 0f, // spent move so stationary +1 bonus doesn't obscure mark delta
            ownerPlayerId = "p2"
        )
        val meleeAlly = BattleUnit(
            uid = "u_ally_melee",
            template = meleeAllyTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 10,
            facing = Facing.EAST,
            totalWounds = meleeAllyTpl.maxTotalWounds,
            maxTotalWounds = meleeAllyTpl.maxTotalWounds,
            moveCmLeft = 0f,
            ownerPlayerId = "p2"
        )
        val enemy = BattleUnit(
            uid = "u_enemy",
            template = enemyTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 10,
            facing = Facing.WEST,
            totalWounds = enemyTpl.maxTotalWounds,
            maxTotalWounds = enemyTpl.maxTotalWounds,
            moveCmLeft = enemyTpl.moveCm.toFloat(),
            ownerPlayerId = "p3"
        )

        val units = listOf(incursor, rangedAlly, meleeAlly, enemy)
        val skillPreview = TacticalRules.canTarget(incursor, enemy, WeaponMode.SKILL, openMap, units)
        val mainPreview = TacticalRules.canTarget(incursor, enemy, WeaponMode.MAIN, openMap, units)
        assertNotNull(skillPreview)
        assertNotNull(mainPreview)
        // Skill uses full main gun stats
        assertEquals(mainPreview!!.attacksCount, skillPreview!!.attacksCount)
        assertEquals(mainPreview.weaponStrength, skillPreview.weaponStrength)
        assertEquals(mainPreview.weaponAp, skillPreview.weaponAp)
        assertEquals(mainPreview.hitRollNeeded, skillPreview.hitRollNeeded)

        val beforeMarkRanged = TacticalRules.canTarget(rangedAlly, enemy, WeaponMode.MAIN, openMap, units)!!
        val beforeMarkMelee = TacticalRules.canTarget(meleeAlly, enemy, WeaponMode.MAIN, openMap, units)!!
        assertFalse(beforeMarkRanged.markedBonusApplied)
        assertEquals(3, beforeMarkRanged.hitRollNeeded)
        assertEquals(3, beforeMarkMelee.hitRollNeeded)

        val outcome = TacticalRules.resolveAttack(incursor, enemy, units, WeaponMode.SKILL, openMap, Random(7))
        assertEquals(1, outcome.updatedAttacker.skillCooldownLeft)
        val markedEnemy = outcome.updatedTargets.first()
        assertTrue(markedEnemy.isAlive)
        assertEquals(incursor.effectiveTeam, markedEnemy.markedByTeam)
        assertTrue(outcome.floatingTexts.any { it.second.first.contains("MARKED") })

        val unitsAfterMark = listOf(outcome.updatedAttacker, rangedAlly, meleeAlly, markedEnemy)
        val afterMarkRanged = TacticalRules.canTarget(rangedAlly, markedEnemy, WeaponMode.MAIN, openMap, unitsAfterMark)!!
        val afterMarkPistol = TacticalRules.canTarget(rangedAlly, markedEnemy, WeaponMode.PISTOL, openMap, unitsAfterMark)!!
        val afterMarkMelee = TacticalRules.canTarget(meleeAlly, markedEnemy, WeaponMode.MAIN, openMap, unitsAfterMark)!!

        // Allied gun attacks get +1 to Hit roll (3+ -> 2+), allied melee does NOT
        assertTrue(afterMarkRanged.markedBonusApplied)
        assertEquals(2, afterMarkRanged.hitRollNeeded)
        assertTrue(afterMarkPistol.markedBonusApplied)
        assertEquals(2, afterMarkPistol.hitRollNeeded)
        assertFalse(afterMarkMelee.markedBonusApplied)
        assertEquals(3, afterMarkMelee.hitRollNeeded)
    }

    @Test
    fun sustainedHitsGeneratesExtraHitsOnUnmodifiedSixAndSupportsCustomX() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val baseIncursor = DefaultCatalog.defaultTemplates.first { it.id == "incursors" }
        val customTemplate = baseIncursor.copy(meleeSustainedHits = 3)
        val enemyTpl = DefaultCatalog.defaultTemplates.first { it.id == "carnifex" }

        val attacker = BattleUnit(
            uid = "u_inc_melee",
            template = customTemplate,
            faction = Faction.MARINES,
            x = 5,
            y = 10,
            facing = Facing.EAST,
            totalWounds = customTemplate.maxTotalWounds,
            maxTotalWounds = customTemplate.maxTotalWounds,
            moveCmLeft = 0f
        )
        val target = BattleUnit(
            uid = "u_target",
            template = enemyTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 10,
            facing = Facing.WEST,
            totalWounds = 50,
            maxTotalWounds = 50,
            moveCmLeft = 0f
        )
        val units = listOf(attacker, target)
        val preview = TacticalRules.canTarget(attacker, target, WeaponMode.MAIN, openMap, units)!!
        assertTrue(preview.isMelee)
        assertEquals(3, preview.sustainedHits)

        // With 15 melee attacks (5 models x 3A), deterministic RNG should roll 6s -> hits > attacksCount
        val outcome = TacticalRules.resolveAttack(attacker, target, units, WeaponMode.MAIN, openMap, Random(1234))
        assertTrue(outcome.hits > preview.attacksCount)
        assertTrue(outcome.floatingTexts.any { it.second.first.startsWith("SUSTAINED +") })
    }

    @Test
    fun weaponProfilesAreCompletelyIndependentPerWeapon() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val baseTermi = DefaultCatalog.defaultTemplates.first { it.id == "terminators" }
        val editedHammer = baseTermi.terminatorHammerProfile!!.copy(attacksPerModel = 5, strength = 9)
        val editedClaws = baseTermi.terminatorClawsProfile!!.copy(attacksPerModel = 7, strength = 6)

        val termiSaved = baseTermi.copy(
            terminatorWeapon = TerminatorWeaponChoice.LIGHTNING_CLAWS,
            attacksPerModel = editedClaws.attacksPerModel,
            weaponSkill = editedClaws.skill,
            strength = editedClaws.strength,
            armorPen = editedClaws.armorPen,
            damage = editedClaws.damage,
            mainWeaponName = editedClaws.name,
            terminatorHammerProfile = editedHammer,
            terminatorClawsProfile = editedClaws
        )

        // Switching to Lightning Claws keeps Hammer & Shield profile completely independent
        assertEquals(5, termiSaved.terminatorHammerProfile?.attacksPerModel)
        assertEquals(9, termiSaved.terminatorHammerProfile?.strength)
        assertEquals(7, termiSaved.terminatorClawsProfile?.attacksPerModel)
        assertEquals(6, termiSaved.terminatorClawsProfile?.strength)

        // Ranged-main unit (Incursor) uses independent melee stats in close combat vs gun stats at range
        val customIncursorTpl = DefaultCatalog.defaultTemplates.first { it.id == "incursors" }.copy(
            attacksPerModel = 2,
            strength = 4,
            armorPen = 0,
            mainSustainedHits = 0,
            meleeAttacks = 5,
            meleeWeaponSkill = 2,
            meleeStrength = 6,
            meleeArmorPen = 2,
            meleeDamage = 2,
            meleeSustainedHits = 2
        )
        val incursor = BattleUnit(
            uid = "u_inc_indep",
            template = customIncursorTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 10,
            facing = Facing.EAST,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 0f
        )
        val nearEnemy = BattleUnit(
            uid = "u_near",
            template = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" },
            faction = Faction.XENOS,
            x = 6,
            y = 10,
            facing = Facing.WEST,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 0f
        )
        val farEnemy = nearEnemy.copy(uid = "u_far", x = 10, y = 10, worldX = 10f, worldY = 10f)
        val meleePreview = TacticalRules.canTarget(incursor, nearEnemy, WeaponMode.MAIN, openMap, listOf(incursor, nearEnemy))!!
        val rangedPreview = TacticalRules.canTarget(incursor, farEnemy, WeaponMode.MAIN, openMap, listOf(incursor, farEnemy))!!
        assertTrue(meleePreview.isMelee)
        assertFalse(rangedPreview.isMelee)
        assertEquals(25, meleePreview.attacksCount)
        assertEquals(6, meleePreview.weaponStrength)
        assertEquals(2, meleePreview.weaponAp)
        assertEquals(2, meleePreview.sustainedHits)
        assertEquals(2, meleePreview.hitRollNeeded)

        assertEquals(10, rangedPreview.attacksCount)
        assertEquals(4, rangedPreview.weaponStrength)
        assertEquals(0, rangedPreview.weaponAp)
        assertEquals(0, rangedPreview.sustainedHits)
    }

    @Test
    fun assaultIntercessorSkillRequiresChargeAndGrantsPlusOneStrengthAndAp() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val assaultTpl = DefaultCatalog.defaultTemplates.first { it.id == "assault_intercessors" }
        val enemyTpl = DefaultCatalog.defaultTemplates.first { it.id == "carnifex" }

        val enemy = BattleUnit(
            uid = "u_car_target",
            template = enemyTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 10,
            facing = Facing.WEST,
            totalWounds = enemyTpl.maxTotalWounds,
            maxTotalWounds = enemyTpl.maxTotalWounds,
            moveCmLeft = 0f
        )

        // 1. Not engaged & not charged -> Skill blocked (placed well outside 105mm Carnifex base + 5-model formation + 2cm)
        val unchargedFar = BattleUnit(
            uid = "u_ai_1",
            template = assaultTpl,
            faction = Faction.MARINES,
            x = 1,
            y = 10,
            facing = Facing.EAST,
            totalWounds = assaultTpl.maxTotalWounds,
            maxTotalWounds = assaultTpl.maxTotalWounds,
            moveCmLeft = 18f,
            hasCharged = false
        )
        assertFalse(TacticalRules.canUseMode(unchargedFar, WeaponMode.SKILL, listOf(unchargedFar, enemy)))
        assertNull(TacticalRules.activateSelfSkillIfApplicable(unchargedFar, listOf(unchargedFar, enemy)))

        // 2. In melee range WITHOUT charging (e.g., walked or still engaged at start of new turn with hasCharged = false) -> Skill blocked!
        val engagedNoCharge = unchargedFar.copy(x = 5, worldX = 5f, hasCharged = false, skillCooldownLeft = 0)
        assertFalse(TacticalRules.canUseMode(engagedNoCharge, WeaponMode.SKILL, listOf(engagedNoCharge, enemy)))
        assertNull(TacticalRules.activateSelfSkillIfApplicable(engagedNoCharge, listOf(engagedNoCharge, enemy)))

        // 3. Charged but failed to reach melee (hasCharged = true, not engaged) -> Skill blocked!
        val failedChargeNotEngaged = unchargedFar.copy(x = 1, worldX = 1f, hasCharged = true)
        assertFalse(TacticalRules.canUseMode(failedChargeNotEngaged, WeaponMode.SKILL, listOf(failedChargeNotEngaged, enemy)))
        assertNull(TacticalRules.activateSelfSkillIfApplicable(failedChargeNotEngaged, listOf(failedChargeNotEngaged, enemy)))

        // 4. Charged and reached melee target -> Skill ready & activates +1S +1AP melee buff within turn
        val chargedInMelee = engagedNoCharge.copy(hasCharged = true)
        assertTrue(TacticalRules.canUseMode(chargedInMelee, WeaponMode.SKILL, listOf(chargedInMelee, enemy)))

        val basePreview = TacticalRules.canTarget(chargedInMelee, enemy, WeaponMode.MAIN, openMap, listOf(chargedInMelee, enemy))!!
        assertEquals(assaultTpl.strength, basePreview.weaponStrength)
        assertEquals(assaultTpl.armorPen, basePreview.weaponAp)

        val buffed = TacticalRules.activateSelfSkillIfApplicable(chargedInMelee, listOf(chargedInMelee, enemy))
        assertNotNull(buffed)
        assertTrue(buffed!!.meleeChargeBuffActive)
        assertEquals(assaultTpl.skillCooldown, buffed.skillCooldownLeft)
        // Cannot activate twice in the same turn
        assertFalse(TacticalRules.canUseMode(buffed, WeaponMode.SKILL, listOf(buffed, enemy)))

        val buffedPreview = TacticalRules.canTarget(buffed, enemy, WeaponMode.MAIN, openMap, listOf(buffed, enemy))!!
        assertTrue(buffedPreview.isMelee)
        assertEquals(assaultTpl.strength + 1, buffedPreview.weaponStrength)
        assertEquals(assaultTpl.armorPen + 1, buffedPreview.weaponAp)
        assertEquals(assaultTpl.effectiveMeleeWeaponSkill, buffedPreview.hitRollNeeded)
        assertEquals(assaultTpl.strength + 1, buffed.effectiveMainStrength)
        assertEquals(assaultTpl.armorPen + 1, buffed.effectiveMainArmorPen)
        // Pistol stats are unaffected by melee Charge buff
        assertEquals(assaultTpl.pistolStrength, TacticalRules.weaponStrength(buffed, WeaponMode.PISTOL))
        assertEquals(assaultTpl.pistolArmorPen, TacticalRules.weaponAp(buffed, WeaponMode.PISTOL))
    }

    @Test
    fun allTwelveUnitsMatchWarhammer40k11thEditionStatsPointsAndMigrateOldConfigs() {
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }
        assertEquals(34, byId.size)
        assertFalse(byId.containsKey("warriors"))
        assertFalse(DefaultCatalog.defaultXenosRoster().any { it.templateId == "warriors" })
        assertTrue(
            "All Space Marines (Faction.MARINES) must have Toughness >= 5",
            DefaultCatalog.defaultTemplates.filter { it.faction == Faction.MARINES }.all { it.toughness >= 5 }
        )

        val invaderAtv = byId.getValue("invader_atvs")
        assertEquals(UnitArchetype.INVADER_ATV, invaderAtv.archetype)
        assertEquals(UnitRoleCategory.MOUNTED, invaderAtv.category)
        assertEquals(65, invaderAtv.points)
        assertEquals(1, invaderAtv.squadSize)
        assertEquals(1, invaderAtv.startingSquadSize)
        assertEquals(1, invaderAtv.maxSquadSize)
        assertEquals(6, invaderAtv.toughness)
        assertEquals(3, invaderAtv.save)
        assertEquals(8, invaderAtv.woundsPerModel)
        assertEquals(30, invaderAtv.moveCm)
        assertEquals(6, invaderAtv.leadership)
        assertEquals(2, invaderAtv.objectiveControl)
        assertEquals(80, invaderAtv.baseDiameterMm)
        assertEquals("Onslaught Gatling Cannon", invaderAtv.mainWeaponName)
        assertEquals(8, invaderAtv.attacksPerModel)
        assertEquals(1, invaderAtv.mainSustainedHits)
        assertTrue(invaderAtv.mainDevastatingWounds)

        // --- Ultramarines (11e) ---
        val titus = byId.getValue("captain_titus")
        assertTrue(titus.isHero)
        assertEquals(105, titus.points)
        assertEquals(1, titus.squadSize)
        assertEquals(5, titus.toughness)
        assertEquals(2, titus.save)
        assertEquals(4, titus.invulnSave)
        assertEquals(5, titus.woundsPerModel)
        assertEquals(0, titus.skillCooldown)
        assertTrue(titus.mainWeaponAssault)
        assertTrue(titus.mainWeaponHeavy)
        assertEquals(1, titus.mainRapidFire)
        assertEquals(8, titus.meleeAttacks)
        assertEquals(2, titus.meleeWeaponSkill)
        assertEquals(0, titus.meleeSustainedHits)
        assertEquals(2, titus.meleeAntiNonMonsterVehicle)
        assertEquals(
            setOf("assault_intercessors", "intercessors", "hellblasters", "bladeguard_veterans"),
            titus.leadableIds.toSet()
        )

        val malumCaedo = byId.getValue("malum_caedo")
        assertTrue(malumCaedo.isHero)
        assertEquals(150, malumCaedo.points)
        assertEquals(1, malumCaedo.squadSize)
        assertEquals(5, malumCaedo.toughness)
        assertEquals(2, malumCaedo.save)
        assertEquals(6, malumCaedo.woundsPerModel)
        assertEquals(4, malumCaedo.feelNoPainTarget)
        assertEquals(
            setOf("assault_intercessors", "bladeguard_veterans"),
            malumCaedo.leadableIds.toSet()
        )

        val intercessors = byId.getValue("intercessors")
        assertEquals(85, intercessors.points)
        assertEquals(5, intercessors.squadSize)
        assertEquals(15, intercessors.moveCm)
        assertEquals(5, intercessors.toughness)
        assertEquals(3, intercessors.save)
        assertEquals(2, intercessors.woundsPerModel)
        assertEquals(6, intercessors.leadership)
        assertEquals(2, intercessors.objectiveControl)
        assertEquals(5, intercessors.strength) // Bolt Rifle S5 AP-1 D1 Assault
        assertEquals(1, intercessors.armorPen)
        assertTrue(intercessors.mainWeaponAssault)
        assertEquals(5, intercessors.meleeStrength) // Knives and Fists S5

        val incursors = byId.getValue("incursors")
        assertEquals(90, incursors.points)
        assertEquals(20, incursors.moveCm) // 8"
        assertEquals(6, incursors.leadership)
        assertEquals(1, incursors.objectiveControl)
        assertEquals(5, incursors.strength) // Occulus Bolt Carbine S5 AP-1
        assertEquals(1, incursors.armorPen)
        assertEquals(5, incursors.meleeStrength) // Paired Combat Blades S5 AP-1 Sustained 1
        assertEquals(1, incursors.meleeArmorPen)
        assertEquals(1, incursors.meleeSustainedHits)
        assertEquals(5, incursors.pistolStrength)
        assertEquals(1, incursors.pistolArmorPen)

        val hellblasters = byId.getValue("hellblasters")
        assertEquals(115, hellblasters.points)
        assertEquals(5, hellblasters.toughness) // T5
        assertEquals(6, hellblasters.leadership)
        assertEquals(1, hellblasters.objectiveControl)
        assertEquals(7, hellblasters.strength)
        assertEquals(2, hellblasters.armorPen)
        assertEquals(2, hellblasters.damage) // D2 standard & overcharge
        assertTrue(hellblasters.mainWeaponAssault)
        assertEquals(3, hellblasters.meleeWeaponSkill)
        assertEquals(5, hellblasters.meleeStrength)

        val assaultMarines = byId.getValue("assault_intercessors")
        assertEquals(85, assaultMarines.points)
        assertEquals(15, assaultMarines.moveCm) // 6"
        assertEquals(4, assaultMarines.attacksPerModel)
        assertEquals(5, assaultMarines.strength)
        assertEquals(1, assaultMarines.armorPen)
        assertEquals(4, assaultMarines.pistolRange) // Heavy Bolt Pistol 18"
        assertEquals(2, assaultMarines.objectiveControl)

        val bladeguard = byId.getValue("bladeguard_veterans")
        assertEquals(90, bladeguard.points)
        assertEquals(3, bladeguard.squadSize)
        assertEquals(3, bladeguard.woundsPerModel)
        assertEquals(5, bladeguard.toughness)
        assertEquals(3, bladeguard.save)
        assertEquals(4, bladeguard.invulnSave)
        assertEquals(15, bladeguard.moveCm) // 6"
        assertEquals(4, bladeguard.attacksPerModel)
        assertEquals(3, bladeguard.weaponSkill)
        assertEquals(5, bladeguard.strength)
        assertEquals(2, bladeguard.armorPen)
        assertEquals(2, bladeguard.damage)
        assertEquals(0, bladeguard.skillCooldown)
        assertEquals(4, bladeguard.pistolRange) // Heavy Bolt Pistol 18"

        val termis = byId.getValue("terminators")
        assertEquals(180, termis.points)
        assertEquals(12, termis.moveCm) // 5"
        assertEquals(6, termis.toughness)
        assertEquals(2, termis.save)
        assertEquals(4, termis.invulnSave)
        assertEquals(4, termis.woundsPerModel)
        assertEquals(3, termis.damage) // Thunder Hammer D3
        assertEquals(6, termis.terminatorClawsProfile?.attacksPerModel)

        val dread = byId.getValue("dreadnought")
        assertEquals(180, dread.points)
        assertEquals(20, dread.moveCm) // 8"
        assertEquals(10, dread.toughness)
        assertEquals(2, dread.save)
        assertEquals(12, dread.woundsPerModel)
        assertEquals(4, dread.objectiveControl)
        assertEquals(3, dread.ballisticSkill) // BS 3+
        assertEquals(12, dread.attacksPerModel) // Heavy Onslaught Gatling Cannon
        assertEquals(5, dread.meleeDamage) // Redemptor Fist D5
        assertEquals(3, dread.meleeArmorPen)

        // --- Tyranids (11e) ---
        val termagants = byId.getValue("termagants")
        assertEquals(55, termagants.points)
        assertEquals(10, termagants.squadSize)
        assertEquals(15, termagants.moveCm) // 6"
        assertEquals(8, termagants.leadership)
        assertEquals(2, termagants.objectiveControl)
        assertEquals(1, termagants.attacksPerModel) // Fleshborer 1A S5 AP0
        assertEquals(5, termagants.strength)

        val hormagaunts = byId.getValue("hormagaunts")
        assertEquals(70, hormagaunts.points)
        assertEquals(10, hormagaunts.squadSize)
        assertEquals(25, hormagaunts.moveCm) // 10"
        assertEquals(8, hormagaunts.leadership)
        assertEquals(2, hormagaunts.objectiveControl)
        assertEquals(3, hormagaunts.attacksPerModel)

        val carnifex = byId.getValue("carnifex")
        assertEquals(90, carnifex.points)
        assertEquals(20, carnifex.moveCm) // 8"
        assertEquals(8, carnifex.woundsPerModel) // 8W
        assertEquals(9, carnifex.toughness)
        assertEquals(2, carnifex.save)
        assertEquals(3, carnifex.objectiveControl)
        assertEquals(4, carnifex.weaponSkill) // Crushing Claws WS 4+ 4A D4
        assertEquals(4, carnifex.attacksPerModel)
        assertEquals(4, carnifex.damage)
        assertEquals(5, carnifex.pistolAttacks) // Spine Banks 5A S5 AP0 R2
        assertEquals(5, carnifex.pistolStrength)
        assertEquals(0, carnifex.pistolArmorPen)
        assertEquals(2, carnifex.pistolRange)

        val genestealers = byId.getValue("genestealers")
        assertEquals(75, genestealers.points)
        assertEquals(5, genestealers.squadSize)
        assertEquals(20, genestealers.moveCm) // 8"
        assertEquals(5, genestealers.invulnSave)
        assertEquals(2, genestealers.weaponSkill)

        val leapers = byId.getValue("von_ryans_leaper")
        assertEquals(55, leapers.points)
        assertEquals(3, leapers.squadSize)
        assertEquals(25, leapers.moveCm) // 10"
        assertEquals(6, leapers.invulnSave) // 6++
        assertEquals(6, leapers.attacksPerModel) // 6A S5 AP-1 D1
        assertEquals(1, leapers.armorPen)
        assertEquals(1, leapers.damage)

        val psychophage = byId.getValue("psychophage")
        assertEquals(95, psychophage.points)
        assertEquals(1, psychophage.squadSize)
        assertEquals(10, psychophage.woundsPerModel)
        assertEquals(9, psychophage.toughness)
        assertEquals(3, psychophage.save)
        assertEquals(5, psychophage.feelNoPainTarget)
        assertTrue(psychophage.mainWeaponTorrent)
        assertEquals(6, psychophage.meleeAttacks)
        assertEquals(4, psychophage.meleeAntiPsyker)
        assertTrue(psychophage.meleeDevastatingWounds)

        // --- Black Legion ---
        val legionaries = byId.getValue("legionaries")
        assertEquals(Faction.BLACK_LEGION, legionaries.faction)
        assertEquals(UnitArchetype.LEGIONARY, legionaries.archetype)
        assertEquals("Veterans of the Long War", legionaries.skillName)
        assertEquals(1, legionaries.skillCooldown)
        assertEquals("Dark Pacts", legionaries.passiveName)
        assertEquals(5, legionaries.squadSize)
        assertEquals(5, legionaries.toughness)
        assertEquals(3, legionaries.save)

        val chaosTermis = byId.getValue("chaos_terminator")
        assertEquals(6, chaosTermis.toughness)
    }

    @Test
    fun blackLegionLegionariesAutoActivateRerollWoundOnesAndDarkPactsWork() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val legTpl = DefaultCatalog.defaultTemplates.first { it.id == "legionaries" }
        val marineTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }

        val legionaries = BattleUnit(
            uid = "bl_1",
            template = legTpl,
            faction = Faction.BLACK_LEGION,
            x = 2,
            y = 10,
            facing = Facing.EAST,
            totalWounds = legTpl.maxTotalWounds,
            maxTotalWounds = legTpl.maxTotalWounds,
            moveCmLeft = legTpl.moveCm.toFloat(),
            ownerPlayerId = "player"
        )
        val rangedTarget = BattleUnit(
            uid = "m_far",
            template = marineTpl,
            faction = Faction.MARINES,
            x = 6,
            y = 10,
            facing = Facing.WEST,
            totalWounds = 30,
            maxTotalWounds = 30,
            moveCmLeft = 0f,
            ownerPlayerId = "AI"
        )

        // 1. Previews show Reroll Wound 1s ready + Dark Pact options
        val basePreview = TacticalRules.canTarget(legionaries, rangedTarget, WeaponMode.MAIN, openMap, listOf(legionaries, rangedTarget))!!
        assertTrue(basePreview.rerollWoundOnes)
        assertFalse(basePreview.lethalHits)
        assertEquals(0, basePreview.sustainedHits)

        val lethalPreview = TacticalRules.canTarget(
            legionaries, rangedTarget, WeaponMode.MAIN, openMap, listOf(legionaries, rangedTarget),
            darkPactChoice = com.example.model.DarkPactChoice.LETHAL_HITS
        )!!
        assertTrue(lethalPreview.lethalHits)
        assertEquals(com.example.model.DarkPactChoice.LETHAL_HITS, lethalPreview.darkPactChoice)

        val sustainedPreview = TacticalRules.canTarget(
            legionaries, rangedTarget, WeaponMode.MAIN, openMap, listOf(legionaries, rangedTarget),
            darkPactChoice = com.example.model.DarkPactChoice.SUSTAINED_HITS_1
        )!!
        assertEquals(1, sustainedPreview.sustainedHits)

        // 2. Deterministic RNG: Fail 2D6 Ld test (2 + 2 = 4 < 6), suffer D3=2 mortal wounds (4 models remain -> 8 boltgun attacks),
        //    then roll Hit=6 (Lethal Hit -> auto-wound without Wound roll, Save=1 fail),
        //    and remaining Hit=3, Wound=1 -> reroll Wound=6!
        val deterministicRolls = intArrayOf(
            2, 2, // 2D6 Ld = 4 (fail 6+)
            2,    // D3 mortal wounds = 2 (Legionaries 10W -> 8W = 4 alive models = 8 attacks)
            6, 1, // Atk 1: Hit=6 (Lethal auto-wound, NO wound roll), Save=1 (fail -> -1W)
            3, 1, 6, 6 // Atk 2: Hit=3, Wound=1 (re-rolled!) -> 6 (pass!), Save=6 (saved)
        )
        var rollIdx = 0
        val testRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                // Remaining attacks miss cleanly on Hit=2
                val v = if (rollIdx < deterministicRolls.size) deterministicRolls[rollIdx] else 2
                rollIdx++
                return v.coerceIn(from, until - 1)
            }
        }

        val outcome = TacticalRules.resolveAttack(
            attacker = legionaries,
            primaryTarget = rangedTarget,
            allUnits = listOf(legionaries, rangedTarget),
            mode = WeaponMode.MAIN,
            map = openMap,
            rng = testRng,
            darkPactChoice = com.example.model.DarkPactChoice.LETHAL_HITS
        )

        // Auto-activated Veterans of the Long War (Reroll Wound 1s) with 1 turn cooldown & took 2 MW from failed Dark Pact
        assertTrue(outcome.updatedAttacker.legionaryWoundRerollBuffActive)
        assertEquals(1, outcome.updatedAttacker.skillCooldownLeft)
        assertEquals(8, outcome.updatedAttacker.totalWounds)
        assertEquals(4, outcome.updatedAttacker.aliveModels)

        val log = outcome.logEntries.first()
        val pactStep = log.steps.first { it.phaseName == "DARK PACT" }
        assertEquals(0, pactStep.passed)
        assertEquals(1, pactStep.failed)
        assertEquals(listOf(2, 2), pactStep.diceValues)

        val hitStep = log.steps.first { it.phaseName == "HIT" }
        assertEquals(8, hitStep.rolled) // 4 surviving models x 2 attacks each!
        assertTrue(hitStep.note.contains("LETHAL HITS"))

        val woundStep = log.steps.first { it.phaseName == "WOUND" }
        assertEquals(1, woundStep.rolled) // Atk 1 auto-wounded via Lethal Hits; only Atk 2 rolled wound!
        assertTrue(woundStep.note.contains("RE-ROLL 1s"))

        // 3. Sustained Hits 1 with passed 2D6 Leadership test (4 + 3 = 7 >= 6) -> 0 self-damage, Hit 6 adds +1 hit
        val susRolls = intArrayOf(
            4, 3, // 2D6 Ld = 7 (pass 6+)
            6, 4, 1, 4, 1 // Atk 1: Hit=6 (+1 Sustained -> 2 hits): Wound 4/Save 1 (-1W), Wound 4/Save 1 (-1W)
        )
        var susIdx = 0
        val susRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                val v = if (susIdx < susRolls.size) susRolls[susIdx] else 2
                susIdx++
                return v.coerceIn(from, until - 1)
            }
        }
        val susOutcome = TacticalRules.resolveAttack(
            attacker = legionaries,
            primaryTarget = rangedTarget,
            allUnits = listOf(legionaries, rangedTarget),
            mode = WeaponMode.MAIN,
            map = openMap,
            rng = susRng,
            darkPactChoice = com.example.model.DarkPactChoice.SUSTAINED_HITS_1
        )
        assertEquals(10, susOutcome.updatedAttacker.totalWounds)
        assertEquals(2, susOutcome.totalDamageDealt)
        assertEquals(2, susOutcome.hits)

        // 4. Veterans buff persists for melee counter-attacks and re-rolls Wound rolls of 1
        val adjMarine = rangedTarget.copy(x = 3, worldX = 3f)
        val counterRolls = intArrayOf(
            3, 1, 6, 1 // Atk 1: Hit=3, Wound=1 (re-rolled!) -> 6 (pass!), Save=1 (fail -> -1W)
        )
        var cIdx = 0
        val counterRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                val v = if (cIdx < counterRolls.size) counterRolls[cIdx] else 2
                cIdx++
                return v.coerceIn(from, until - 1)
            }
        }
        val counter = TacticalRules.resolveMeleeCounterAttack(
            counterAttacker = outcome.updatedAttacker,
            target = adjMarine,
            map = openMap,
            rng = counterRng
        )!!
        assertEquals(1, counter.totalDamageDealt)
        val cWoundStep = counter.logEntry!!.steps.first { it.phaseName == "WOUND" }
        assertTrue(cWoundStep.note.contains("RE-ROLL 1s"))
    }

    @Test
    fun diceLogCapturesStepByStepRollsPassesAndFailures() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val intercessorTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val warriorTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }

        val shooter = BattleUnit(
            uid = "m_log",
            template = intercessorTpl,
            faction = Faction.MARINES,
            x = 1,
            y = 10,
            facing = Facing.EAST,
            totalWounds = intercessorTpl.maxTotalWounds,
            maxTotalWounds = intercessorTpl.maxTotalWounds,
            moveCmLeft = intercessorTpl.moveCm.toFloat()
        )
        val warrior = BattleUnit(
            uid = "w_log",
            template = warriorTpl,
            faction = Faction.XENOS,
            x = 5,
            y = 10,
            facing = Facing.WEST,
            totalWounds = 30,
            maxTotalWounds = 30,
            moveCmLeft = warriorTpl.moveCm.toFloat()
        )

        val rangedOutcome = TacticalRules.resolveAttack(
            attacker = shooter,
            primaryTarget = warrior,
            allUnits = listOf(shooter, warrior),
            mode = WeaponMode.MAIN,
            map = openMap,
            rng = Random(99)
        )
        assertEquals(1, rangedOutcome.logEntries.size)
        val log = rangedOutcome.logEntries.first()
        assertTrue(log.steps.isNotEmpty())
        val hitStep = log.steps.first { it.phaseName == "HIT" }
        assertTrue(hitStep.stepLabel.startsWith("BS "))
        assertEquals(10, hitStep.rolled)
        assertEquals(hitStep.rolled, hitStep.passed + hitStep.failed)
        assertEquals(hitStep.rolled, hitStep.diceValues.size)

        val woundStep = log.steps.firstOrNull { it.phaseName == "WOUND" }
        assertNotNull(woundStep)
        assertEquals(hitStep.passed, woundStep!!.rolled)
        assertEquals(woundStep.rolled, woundStep.passed + woundStep.failed)
        assertTrue(woundStep.stepLabel.contains("S5 vs T5"))

        val saveStep = log.steps.firstOrNull { it.phaseName == "SAVE" }
        if (woundStep.passed > 0) {
            assertNotNull(saveStep)
            assertEquals(woundStep.passed, saveStep!!.rolled)
            assertEquals(saveStep.rolled, saveStep.passed + saveStep.failed)
        }

        // Melee counter-attack also records step-by-step WS -> S vs T -> Save log
        val adjMarine = shooter.copy(x = 4, worldX = 4f)
        val counter = TacticalRules.resolveMeleeCounterAttack(warrior, adjMarine, openMap, Random(7))
        assertNotNull(counter)
        val counterLog = counter!!.logEntry
        assertNotNull(counterLog)
        assertTrue(counterLog!!.isCounterOrFightFirst)
        assertTrue(counterLog.steps.first().stepLabel.startsWith("WS "))
        counterLog.steps.forEach { step ->
            assertEquals(step.rolled, step.passed + step.failed)
        }
    }

    @Test
    fun bladeguardVeteransStormShieldInvulnAndTurnScopedRerollOnesWorkInAttackAndCounter() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val bgTpl = DefaultCatalog.defaultTemplates.first { it.id == "bladeguard_veterans" }
        val carniTpl = DefaultCatalog.defaultTemplates.first { it.id == "carnifex" }

        // 1. 3D Mesh builds cleanly with rich geometry
        val mesh = UnitMeshSculptor3D.build(UnitArchetype.BLADEGUARD)
        assertTrue(mesh.vertexCount > 300)
        assertEquals(0, mesh.data.size % 10)
        assertTrue(mesh.data.all { it.isFinite() })

        val bladeguard = BattleUnit(
            uid = "u_bg",
            template = bgTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 10,
            facing = Facing.EAST,
            totalWounds = bgTpl.maxTotalWounds,
            maxTotalWounds = bgTpl.maxTotalWounds,
            moveCmLeft = bgTpl.moveCm.toFloat()
        )
        val carnifex = BattleUnit(
            uid = "u_carni_bg",
            template = carniTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 10,
            facing = Facing.WEST,
            totalWounds = 30,
            maxTotalWounds = 30,
            moveCmLeft = 0f
        )

        // 2. Passive 4++ Invulnerable Save kicks in against AP-3 Crushing Claws (Sv 3+ + AP3 = 6+, so 4++ is used)
        val carniVsBg = TacticalRules.canTarget(carnifex, bladeguard, WeaponMode.MAIN, openMap, listOf(carnifex, bladeguard))!!
        assertEquals(4, carniVsBg.saveRollNeeded)
        assertTrue(carniVsBg.usingInvuln)

        // 3. Bladeguard Skill ("Swords & Shields") is an always-active Auto Passive (no manual SKILL mode needed, works with or without Leader)
        assertFalse(TacticalRules.canUseMode(bladeguard, WeaponMode.SKILL, listOf(bladeguard, carnifex)))
        assertNull(TacticalRules.activateSelfSkillIfApplicable(bladeguard, listOf(bladeguard, carnifex)))
        assertTrue(TacticalRules.unitHasBladeguardReroll(bladeguard, listOf(bladeguard, carnifex)))

        val titusTpl = DefaultCatalog.defaultTemplates.first { it.id == "captain_titus" }
        val titusLeader = BattleUnit(
            uid = "u_titus_bg",
            template = titusTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 11,
            facing = Facing.EAST,
            totalWounds = titusTpl.maxTotalWounds,
            maxTotalWounds = titusTpl.maxTotalWounds,
            moveCmLeft = titusTpl.moveCm.toFloat(),
            bodyguardUid = bladeguard.uid
        )
        val attachedBg = bladeguard.copy(attachedLeaderUid = titusLeader.uid)
        assertTrue(TacticalRules.unitHasBladeguardReroll(attachedBg, listOf(attachedBg, titusLeader, carnifex)))
        assertTrue(TacticalRules.unitHasBladeguardReroll(titusLeader, listOf(attachedBg, titusLeader, carnifex)))

        // 4. Deterministic seed check: Hit rolls of 1 are automatically re-rolled on Bladeguard attack
        var foundHitReroll = false
        for (seed in 1..200) {
            val out = TacticalRules.resolveAttack(bladeguard, carnifex, listOf(bladeguard, carnifex), WeaponMode.MAIN, openMap, Random(seed))
            val hitNote = out.logEntries.firstOrNull()?.steps?.firstOrNull { it.phaseName == "HIT" }?.note.orEmpty()
            if (hitNote.contains("RE-ROLL 1s")) {
                foundHitReroll = true
                break
            }
        }
        assertTrue("Expected Bladeguard attack to auto re-roll Hit rolls of 1", foundHitReroll)

        // 5. Deterministic seed check: Save rolls of 1 are automatically re-rolled on Enemy Counter-Attack vs Bladeguard
        var foundSaveReroll = false
        for (seed in 1..400) {
            val counter = TacticalRules.resolveMeleeCounterAttack(carnifex, bladeguard, openMap, Random(seed)) ?: continue
            val svStep = counter.logEntry?.steps?.firstOrNull { it.phaseName == "SAVE" } ?: continue
            if (svStep.note.contains("RE-ROLL 1s")) {
                assertTrue(svStep.stepLabel.contains("INV 4++"))
                foundSaveReroll = true
                break
            }
        }
        assertTrue("Expected Enemy Counter-Attack against Bladeguard to auto re-roll Save rolls of 1", foundSaveReroll)
    }

    @Test
    fun testBiovoresAndSporeMine11thEditionStats() {
        val biovore = DefaultCatalog.defaultTemplates.first { it.id == "biovores" }
        assertEquals(UnitArchetype.BIOVORE, biovore.archetype)
        assertEquals(50, biovore.points)
        assertEquals(1, biovore.squadSize)
        assertEquals(5, biovore.woundsPerModel)
        assertEquals(6, biovore.toughness)
        assertEquals(4, biovore.save)
        assertNull(biovore.invulnSave)
        assertEquals(12, biovore.moveCm)
        assertEquals(8, biovore.range) // 24"
        assertEquals(1, biovore.attacksPerModel)
        assertEquals(4, biovore.ballisticSkill)
        assertEquals(6, biovore.strength)
        assertEquals(1, biovore.armorPen)
        assertEquals(2, biovore.damage)
        assertEquals("Seed Spore Mine", biovore.skillName)
        assertEquals(1, biovore.skillCooldown)

        val sporeMine = DefaultCatalog.defaultTemplates.first { it.id == "spore_mine" }
        assertEquals(UnitArchetype.SPORE_MINE, sporeMine.archetype)
        assertEquals(0, sporeMine.points)
        assertEquals(1, sporeMine.squadSize)
        assertEquals(1, sporeMine.woundsPerModel)
        assertEquals(1, sporeMine.toughness)
        assertEquals(6, sporeMine.save)
        assertEquals(12, sporeMine.moveCm) // 12 cm move
        assertEquals(1, sporeMine.range)
        assertEquals("Self-Destruct", sporeMine.skillName)

        val xenosRoster = DefaultCatalog.defaultXenosRoster()
        assertTrue("Xenos roster must include biovores", xenosRoster.any { it.templateId == "biovores" })
    }

    @Test
    fun testComputeSeedSporeMineTilesRequiresAtLeast8CmFromEnemies() {
        val biovoreTemplate = DefaultCatalog.defaultTemplates.first { it.id == "biovores" }
        val enemyTemplate = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }

        val biovore = BattleUnit(
            uid = "bio1",
            template = biovoreTemplate,
            faction = Faction.XENOS,
            x = 4,
            y = 4,
            facing = Facing.EAST,
            totalWounds = biovoreTemplate.maxTotalWounds,
            maxTotalWounds = biovoreTemplate.maxTotalWounds,
            moveCmLeft = biovoreTemplate.moveCm.toFloat(),
            worldX = 4f,
            worldY = 4f
        )
        val enemy = BattleUnit(
            uid = "marine1",
            template = enemyTemplate,
            faction = Faction.MARINES,
            x = 8,
            y = 4,
            facing = Facing.WEST,
            totalWounds = enemyTemplate.maxTotalWounds,
            maxTotalWounds = enemyTemplate.maxTotalWounds,
            moveCmLeft = enemyTemplate.moveCm.toFloat(),
            worldX = 8f,
            worldY = 4f
        )

        val map = Array(14) { Array(16) { TerrainType.OPEN } }
        val tiles = TacticalRules.computeSeedSporeMineTiles(
            biovore = biovore,
            map = map,
            allUnits = listOf(biovore, enemy),
            maxDist = 8,
            minEnemyDistCm = 8.0f
        )

        assertTrue("Should have valid spawn tiles", tiles.isNotEmpty())
        for (tile in tiles) {
            val distCm = kotlin.math.hypot(tile.x - enemy.worldX, tile.y - enemy.worldY) * TacticalRules.CM_PER_TILE
            assertTrue("Every seed tile must be >= 8 cm from enemy ($distCm cm at tile $tile)", distCm >= 8.0f - 0.05f)
        }
        // Enemy is at (8, 4), so adjacent tile (7, 4) is 1 tile away = 3 cm < 8 cm -> must not be allowed
        assertFalse("Tile (7,4) is 3 cm from enemy, must not be valid", tiles.contains(GridPos(7, 4)))
    }

    @Test
    fun testSporeMineDetonationMechanic() {
        val sporeMineTemplate = DefaultCatalog.defaultTemplates.first { it.id == "spore_mine" }
        val enemyTemplate = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }

        val sporeMine = BattleUnit(
            uid = "mine1",
            template = sporeMineTemplate,
            faction = Faction.XENOS,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = 1,
            maxTotalWounds = 1,
            moveCmLeft = 4f,
            worldX = 5f,
            worldY = 5f
        )
        // Squad of 5 Intercessors (10 total wounds, 2W each)
        val enemy = BattleUnit(
            uid = "marine1",
            template = enemyTemplate,
            faction = Faction.MARINES,
            x = 5,
            y = 6,
            facing = Facing.NORTH,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = enemyTemplate.moveCm.toFloat(),
            worldX = 5f,
            worldY = 6f
        )

        val map = Array(14) { Array(16) { TerrainType.OPEN } }
        // Verify canTarget acknowledges melee reach detonation
        val preview = TacticalRules.canTarget(sporeMine, enemy, WeaponMode.MAIN, map, listOf(sporeMine, enemy))
        assertNotNull("Spore mine adjacent to enemy must be able to target for detonation", preview)
        assertEquals(5, preview!!.attacksCount) // 1 D6 per enemy model

        // Deterministic RNG test:
        // Mock RNG returning rolls [1, 2, 3, 4, 1]
        // 4 of 5 rolls are < 4 (rolls of 1, 2, 3, 1), so exactly 4 Mortal Wounds must be inflicted
        val customRng = object : Random() {
            private val rolls = intArrayOf(1, 2, 3, 4, 1)
            private var idx = 0
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                val r = rolls[idx % rolls.size]
                idx++
                return r
            }
        }

        val outcome = TacticalRules.resolveAttack(
            attacker = sporeMine,
            primaryTarget = enemy,
            allUnits = listOf(sporeMine, enemy),
            mode = WeaponMode.MAIN,
            map = map,
            rng = customRng
        )

        // Spore mine must be dead (0 wounds)
        assertEquals(0, outcome.updatedAttacker.totalWounds)
        assertFalse(outcome.updatedAttacker.isAlive)

        // Target must have suffered 4 mortal wounds (10 - 4 = 6W)
        val updatedEnemy = outcome.updatedTargets.first()
        assertEquals(6, updatedEnemy.totalWounds)
        assertEquals(3, updatedEnemy.aliveModels) // 6W with 2W per model = 3 models alive
        assertEquals(4, outcome.totalDamageDealt)

        // Verify combat log
        val log = outcome.logEntries.first()
        val detonateStep = log.steps.first()
        assertEquals("DETONATE", detonateStep.phaseName)
        assertEquals(5, detonateStep.rolled)
        assertEquals(4, detonateStep.passed)
        assertEquals(1, detonateStep.failed)
        assertTrue(log.title.contains("Detonates"))
    }

    @Test
    fun testSporeMineSeededTurnRestrictionsAndSmartAi() {
        val sporeMineTemplate = DefaultCatalog.defaultTemplates.first { it.id == "spore_mine" }
        val intercessorTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val dreadTpl = DefaultCatalog.defaultTemplates.first { it.id == "dreadnought" }
        val map = Array(14) { Array(16) { TerrainType.OPEN } }

        val seededMine = BattleUnit(
            uid = "mine_seeded",
            template = sporeMineTemplate,
            faction = Faction.XENOS,
            x = 2,
            y = 5,
            facing = Facing.EAST,
            totalWounds = 1,
            maxTotalWounds = 1,
            moveCmLeft = 0f,
            hasCharged = false,
            seededThisTurn = true,
            worldX = 2f,
            worldY = 5f
        )
        val enemySquad = BattleUnit(
            uid = "marine_squad",
            template = intercessorTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 5,
            facing = Facing.WEST,
            totalWounds = intercessorTpl.maxTotalWounds,
            maxTotalWounds = intercessorTpl.maxTotalWounds,
            moveCmLeft = intercessorTpl.moveCm.toFloat(),
            worldX = 5f,
            worldY = 5f
        )
        val enemyDread = BattleUnit(
            uid = "dread1",
            template = dreadTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 8,
            facing = Facing.NORTH,
            totalWounds = 12,
            maxTotalWounds = 12,
            moveCmLeft = dreadTpl.moveCm.toFloat(),
            worldX = 2f,
            worldY = 8f
        )

        assertFalse("Seeded Spore Mine cannot Advance on spawn turn", seededMine.canAdvance)
        assertFalse("TacticalRules.canAdvance must return false for seeded Spore Mine", TacticalRules.canAdvance(seededMine, listOf(seededMine, enemySquad)))
        assertTrue("Seeded Spore Mine CAN Charge on spawn turn", seededMine.canCharge)
        assertNull(
            "Seeded Spore Mine cannot move via AI during spawn turn",
            AiController.pickCunningSporeMineMove(seededMine, listOf(enemySquad), listOf(seededMine, enemySquad), map)
        )

        val bestSeededCharge = AiController.pickBestSporeMineCharge(
            seededMine,
            listOf(enemyDread, enemySquad),
            listOf(seededMine, enemyDread, enemySquad),
            map
        )
        assertNotNull("Seeded Spore Mine AI should find a valid Charge target within 12 cm", bestSeededCharge)
        assertEquals(enemySquad.uid, bestSeededCharge!!.first.targetUid)

        val activeMine = seededMine.copy(seededThisTurn = false, moveCmLeft = 12f)
        assertTrue("Unseeded Spore Mine can Advance", activeMine.canAdvance)
        val movePlan = AiController.pickCunningSporeMineMove(
            activeMine,
            listOf(enemySquad),
            listOf(activeMine, enemySquad),
            map
        )
        assertNotNull("Active Spore Mine with 12cm move should find direct detonation move plan", movePlan)
        assertNotNull("Move plan should lock onto direct detonation target", movePlan!!.detonateTarget)
        assertEquals(enemySquad.uid, movePlan.detonateTarget!!.uid)
    }

    @Test
    fun testBiovoreAndSporeMine3DMeshes() {
        val biovoreMesh = UnitMeshSculptor3D.build(UnitArchetype.BIOVORE)
        assertTrue("Biovore mesh vertex count must be > 100", biovoreMesh.vertexCount > 100)
        assertEquals("Biovore float buffer size must be multiple of 10", 0, biovoreMesh.data.size % 10)
        for (v in biovoreMesh.data) {
            assertFalse("Biovore float must not be NaN", v.isNaN())
            assertFalse("Biovore float must not be Infinite", v.isInfinite())
        }

        val sporeMineMesh = UnitMeshSculptor3D.build(UnitArchetype.SPORE_MINE)
        assertTrue("Spore Mine mesh vertex count must be > 100", sporeMineMesh.vertexCount > 100)
        assertEquals("Spore Mine float buffer size must be multiple of 10", 0, sporeMineMesh.data.size % 10)
        for (v in sporeMineMesh.data) {
            assertFalse("Spore Mine float must not be NaN", v.isNaN())
            assertFalse("Spore Mine float must not be Infinite", v.isInfinite())
        }
    }

    @Test
    fun coopRemoteClientCanCommandOwnUnitAndMoveModeState() {
        val mapRows = MapGenerator.generateSectorMap(1L)
        val map = com.example.model.SectorMap(1L, mapRows)
        val tpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val p1Unit = BattleUnit(
            uid = "u_p1",
            template = tpl,
            faction = Faction.MARINES,
            x = 2,
            y = 4,
            facing = Facing.EAST,
            totalWounds = tpl.maxTotalWounds,
            maxTotalWounds = tpl.maxTotalWounds,
            moveCmLeft = 15f,
            ownerPlayerId = "p1",
            ownerPlayerName = "Host"
        )
        val p2Unit = BattleUnit(
            uid = "u_p2",
            template = tpl,
            faction = Faction.MARINES,
            x = 2,
            y = 8,
            facing = Facing.EAST,
            totalWounds = tpl.maxTotalWounds,
            maxTotalWounds = tpl.maxTotalWounds,
            moveCmLeft = 15f,
            ownerPlayerId = "p2",
            ownerPlayerName = "Friend"
        )
        val movePreview = TacticalRules.computeForwardCmPreview(p2Unit, 5f, listOf(p1Unit, p2Unit), mapRows)
        assertNotNull(movePreview)

        val clientState = com.example.viewmodel.BattleUiState(
            active = true,
            round = 1,
            activeFaction = Faction.MARINES,
            playerFaction = Faction.MARINES,
            map = map,
            units = listOf(p1Unit, p2Unit),
            selectedUnitUid = p2Unit.uid,
            moveModeActive = true,
            cmStepChoice = 5f,
            movePreview = movePreview,
            isCoopMode = true,
            activeCoopPlayerId = "p2",
            activeCoopPlayerName = "Friend",
            localControlledPlayerId = "p2",
            isAnimating = false
        )

        assertTrue(clientState.isPlayerTurn)
        assertTrue(clientState.canAcceptInput(false))
        assertTrue(clientState.canCommandUnit(p2Unit))
        assertFalse(clientState.canCommandUnit(p1Unit))
        assertTrue(clientState.moveModeActive)
        assertEquals(5f, clientState.cmStepChoice, 0.01f)
        assertNotNull(clientState.movePreview)
    }

    @Test
    fun brutalisDreadnoughtCatalogSerializationAndMesh() {
        val brutalis = DefaultCatalog.defaultTemplates.first { it.id == "brutalis_dreadnought" }
        assertEquals(UnitArchetype.BRUTALIS_DREADNOUGHT, brutalis.archetype)
        assertEquals(90, brutalis.baseDiameterMm)
        assertEquals("Brutalis Talons", brutalis.mainWeaponName)
        assertEquals(8, brutalis.attacksPerModel)
        assertEquals(3, brutalis.weaponSkill)
        assertEquals(10, brutalis.strength)
        assertEquals(2, brutalis.armorPen)
        assertEquals(2, brutalis.damage)
        assertEquals(2, brutalis.mainCleave)
        assertEquals(1, brutalis.mainSustainedNonMonsterVehicle)
        assertTrue(brutalis.mainTwinLinked)
        assertEquals("Twin multi-melta", brutalis.pistolWeaponName)
        assertFalse(brutalis.pistolIsPistol)
        assertEquals(3, brutalis.pistolMelta)
        assertTrue(brutalis.pistolTwinLinked)
        val aux = brutalis.auxRangedProfile
        assertNotNull(aux)
        assertEquals("Twin Icarus ironhail heavy stubber", aux!!.name)
        assertEquals(3, aux.antiFly)
        assertEquals(3, aux.rapidFire)
        assertTrue(aux.twinLinked)
        assertTrue(DefaultCatalog.defaultMarineRoster().any { it.templateId == "brutalis_dreadnought" })

        val mesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.BRUTALIS_DREADNOUGHT)
        assertTrue("Brutalis GLB mesh should load > 1000 vertices", mesh.vertexCount > 1000)
        assertNotNull("Brutalis GLB texture should be present", mesh.textureBytes)
        for (v in mesh.data) {
            assertFalse(v.isNaN())
            assertFalse(v.isInfinite())
        }
    }

    @Test
    fun brutalisDreadnoughtTwinMultiMeltaAndIcarusRules() {
        val brutalisTpl = DefaultCatalog.defaultTemplates.first { it.id == "brutalis_dreadnought" }
        val sporeTpl = DefaultCatalog.defaultTemplates.first { it.id == "spore_mine" }
        val marineTpl = DefaultCatalog.defaultTemplates.first { it.id == "legionaries" }
        val map = Array(14) { Array(16) { TerrainType.OPEN } }

        val brutalis = BattleUnit(
            uid = "brut1",
            template = brutalisTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 6,
            facing = Facing.EAST,
            totalWounds = brutalisTpl.maxTotalWounds,
            maxTotalWounds = brutalisTpl.maxTotalWounds,
            moveCmLeft = 20f
        )
        // Flying enemy at center distance 4 (edge distance ~2.56 tiles: within half range 3 of Icarus range 6, outside half range 2 of Multi-melta range 4)
        val flyTarget = BattleUnit(
            uid = "fly1",
            template = sporeTpl.copy(isFly = true, toughness = 6),
            faction = Faction.XENOS,
            x = 6,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 6,
            maxTotalWounds = 6,
            moveCmLeft = 10f
        )
        // Close enemy at distance 2 (within half range 2 of Multi-melta range 4, NOT adjacent melee)
        val meltaTarget = BattleUnit(
            uid = "m2",
            template = marineTpl.copy(woundsPerModel = 10, toughness = 9),
            faction = Faction.BLACK_LEGION,
            x = 4,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 15f
        )

        val all = listOf(brutalis, flyTarget, meltaTarget)
        assertFalse("Brutalis SKILL is auto passive, not manual", TacticalRules.canUseMode(brutalis, WeaponMode.SKILL, all))
        assertTrue(TacticalRules.canUseMode(brutalis, WeaponMode.PISTOL, all))
        assertTrue(TacticalRules.canUseMode(brutalis, WeaponMode.AUX_RANGED, all))

        // Anti-Fly 3+ & Rapid Fire 3 at half-range 3 on Twin Icarus
        val icarusPreview = TacticalRules.canTarget(brutalis, flyTarget, WeaponMode.AUX_RANGED, map, all)!!
        assertTrue(icarusPreview.inRange)
        assertEquals(6, icarusPreview.attacksCount) // 3 base + 3 Rapid Fire
        assertEquals(3, icarusPreview.rapidFireBonus)
        assertTrue(icarusPreview.antiFlyTriggered)
        assertTrue(icarusPreview.twinLinked)
        assertEquals(3, icarusPreview.woundRollNeeded) // S4 vs T6 normally 5+, Anti-Fly 3+ overrides to 3+

        // Melta 3 at half-range 2 on Twin multi-melta (beyond half range gives 0)
        val meltaClosePreview = TacticalRules.canTarget(brutalis, meltaTarget, WeaponMode.PISTOL, map, all)!!
        assertEquals(3, meltaClosePreview.meltaBonus)
        assertTrue(meltaClosePreview.twinLinked)
        val meltaFarPreview = TacticalRules.canTarget(brutalis, flyTarget, WeaponMode.PISTOL, map, all)!!
        assertEquals(0, meltaFarPreview.meltaBonus)

        // Engaged in melee: Big Guns Never Tire allows Monster/Vehicle to shoot ranged weapons in melee (at -1 to Hit)
        val engagedFoe = flyTarget.copy(uid = "eng1", x = 3, y = 6, worldX = 3f, worldY = 6f)
        val engagedList = listOf(brutalis, engagedFoe)
        assertTrue("Vehicle Twin multi-melta can fire in melee (Big Guns Never Tire)", TacticalRules.canUseMode(brutalis, WeaponMode.PISTOL, engagedList))
        assertTrue("Vehicle Twin Icarus can fire in melee (Big Guns Never Tire)", TacticalRules.canUseMode(brutalis, WeaponMode.AUX_RANGED, engagedList))
        assertEquals(4, TacticalRules.computeHitRollNeeded(brutalis, WeaponMode.PISTOL, CoverTag.OPEN, isMelee = false, defender = engagedFoe, allUnits = engagedList)) // BS3+ +1 = 4+
        assertTrue("Brutalis Talons melee works in melee", TacticalRules.canUseMode(brutalis, WeaponMode.MAIN, engagedList))

        // Verify Melta +3D and Twin-Linked wound reroll in resolveAttack (per-attack loop):
        // Atk1: Hit 4, Wound 1 -> reroll 4 (7 dmg); Atk2: Hit 4, Wound 4 (7 dmg) -> kills 10W (Save is 7+ auto-fail)
        val detRng = object : Random() {
            private val seq = intArrayOf(4, 1, 4, 4, 4)
            private var i = 0
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = seq[i++ % seq.size]
        }
        val meltaOutcome = TacticalRules.resolveAttack(brutalis, meltaTarget, all, WeaponMode.PISTOL, map, rng = detRng)
        assertEquals(0, meltaOutcome.updatedTargets.first().totalWounds)
        assertTrue(meltaOutcome.logEntries.first().steps.any { it.note.contains("TWIN-LINKED") })
    }

    @Test
    fun brutalisDreadnoughtChargeBuffAndPermanentKillStack() {
        val brutalisTpl = DefaultCatalog.defaultTemplates.first { it.id == "brutalis_dreadnought" }
        val gauntsTpl = DefaultCatalog.defaultTemplates.first { it.id == "hormagaunts" }
        val map = Array(14) { Array(16) { TerrainType.OPEN } }

        val enemy = BattleUnit(
            uid = "e1",
            template = gauntsTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 20f
        )

        // 1. Without Charge buff: S10 AP-2 D2 8A, killing enemy does NOT grant stack
        val unchargedBrutalis = BattleUnit(
            uid = "b1",
            template = brutalisTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 6,
            facing = Facing.EAST,
            totalWounds = 12,
            maxTotalWounds = 12,
            moveCmLeft = 20f,
            brutalisChargeBuffActive = false
        )
        assertEquals(10, unchargedBrutalis.effectiveMainStrength)
        assertEquals(2, unchargedBrutalis.effectiveMainArmorPen)
        assertEquals(8, unchargedBrutalis.effectiveMainAttacksPerModel)

        val alwaysSixRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = 6
        }
        val noChargeOutcome = TacticalRules.resolveAttack(
            unchargedBrutalis,
            enemy,
            listOf(unchargedBrutalis, enemy),
            WeaponMode.MAIN,
            map,
            rng = alwaysSixRng
        )
        assertEquals(0, noChargeOutcome.updatedAttacker.brutalisAttackStacks)
        assertFalse(noChargeOutcome.updatedAttacker.brutalisStackEarnedThisTurn)

        // 2. With Charge buff active: S12 (+2) AP-3 (+1), killing >=1 model adds +1 stack
        val chargedBrutalis = unchargedBrutalis.copy(
            hasCharged = true,
            brutalisChargeBuffActive = true
        )
        assertEquals(12, chargedBrutalis.effectiveMainStrength)
        assertEquals(3, chargedBrutalis.effectiveMainArmorPen)
        val preview = TacticalRules.canTarget(chargedBrutalis, enemy, WeaponMode.MAIN, map, listOf(chargedBrutalis, enemy))!!
        assertEquals(12, preview.weaponStrength)
        assertEquals(3, preview.weaponAp)

        val chargeKillOutcome = TacticalRules.resolveAttack(
            chargedBrutalis,
            enemy,
            listOf(chargedBrutalis, enemy),
            WeaponMode.MAIN,
            map,
            rng = alwaysSixRng
        )
        val stackedOnce = chargeKillOutcome.updatedAttacker
        assertEquals(1, stackedOnce.brutalisAttackStacks)
        assertTrue(stackedOnce.brutalisStackEarnedThisTurn)
        assertEquals(9, stackedOnce.effectiveMainAttacksPerModel)

        // 3. Another kill in the SAME turn cannot add a second stack
        val secondEnemy = enemy.copy(uid = "e2")
        val sameTurnSecondKill = TacticalRules.resolveAttack(
            stackedOnce.copy(hasFought = false),
            secondEnemy,
            listOf(stackedOnce, secondEnemy),
            WeaponMode.MAIN,
            map,
            rng = alwaysSixRng
        )
        assertEquals(1, sameTurnSecondKill.updatedAttacker.brutalisAttackStacks)

        // 4. Subsequent turns cap permanent stack at 4 (total 12A)
        var carrier = stackedOnce.copy(
            hasFought = false,
            hasCharged = true,
            brutalisChargeBuffActive = true,
            brutalisStackEarnedThisTurn = false
        )
        for (turn in 2..5) {
            val freshEnemy = enemy.copy(uid = "et_$turn")
            val out = TacticalRules.resolveAttack(
                carrier,
                freshEnemy,
                listOf(carrier, freshEnemy),
                WeaponMode.MAIN,
                map,
                rng = alwaysSixRng
            )
            carrier = out.updatedAttacker.copy(
                hasFought = false,
                hasCharged = true,
                brutalisChargeBuffActive = true,
                brutalisStackEarnedThisTurn = false
            )
        }
        assertEquals(4, carrier.brutalisAttackStacks)
        assertEquals(12, carrier.effectiveMainAttacksPerModel)
    }

    @Test
    fun brutalisTalonsCleaveSustainedNonMonsterAndTwinLinked() {
        val brutalisTpl = DefaultCatalog.defaultTemplates.first { it.id == "brutalis_dreadnought" }
        val gauntsTpl = DefaultCatalog.defaultTemplates.first { it.id == "termagants" } // 10 models
        val legionaryTpl = DefaultCatalog.defaultTemplates.first { it.id == "legionaries" } // 5 models, 2W
        val carnifexTpl = DefaultCatalog.defaultTemplates.first { it.id == "carnifex" } // Monster
        val map = Array(14) { Array(16) { TerrainType.OPEN } }

        val brutalis = BattleUnit(
            uid = "b1",
            template = brutalisTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 6,
            facing = Facing.EAST,
            totalWounds = 12,
            maxTotalWounds = 12,
            moveCmLeft = 20f
        )

        // 10-model squad => Cleave 2 adds (10/5)*2 = +4A (8 + 4 = 12A) + Sustained Hits 1 (non-Monster/Vehicle)
        val horde10 = BattleUnit(
            uid = "g10",
            template = gauntsTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 15f
        )
        val hordePreview = TacticalRules.canTarget(brutalis, horde10, WeaponMode.MAIN, map, listOf(brutalis, horde10))!!
        assertEquals(4, hordePreview.cleaveBonus)
        assertEquals(12, hordePreview.attacksCount)
        assertEquals(1, hordePreview.sustainedHits)
        assertTrue(hordePreview.twinLinked)

        // 5-model squad => Cleave 2 adds (5/5)*2 = +2A (8 + 2 = 10A) + Sustained Hits 1
        val squad5 = BattleUnit(
            uid = "l5",
            template = legionaryTpl,
            faction = Faction.BLACK_LEGION,
            x = 6,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 15f
        )
        val squad5Preview = TacticalRules.canTarget(brutalis, squad5, WeaponMode.MAIN, map, listOf(brutalis, squad5))!!
        assertEquals(2, squad5Preview.cleaveBonus)
        assertEquals(10, squad5Preview.attacksCount)
        assertEquals(1, squad5Preview.sustainedHits)

        // 4-model squad (under 5 models) => Cleave 2 adds 0A (remains 8A)
        val squad4 = squad5.copy(uid = "l4", totalWounds = 8)
        val squad4Preview = TacticalRules.canTarget(brutalis, squad4, WeaponMode.MAIN, map, listOf(brutalis, squad4))!!
        assertEquals(0, squad4Preview.cleaveBonus)
        assertEquals(8, squad4Preview.attacksCount)

        // Monster/Vehicle target => Cleave 0A AND Sustained Hits 0 (does NOT trigger Sustained Hits 1)
        val carnifex = BattleUnit(
            uid = "c1",
            template = carnifexTpl.copy(woundsPerModel = 20),
            faction = Faction.XENOS,
            x = 6,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 20,
            maxTotalWounds = 20,
            moveCmLeft = 15f
        )
        val monsterPreview = TacticalRules.canTarget(brutalis, carnifex, WeaponMode.MAIN, map, listOf(brutalis, carnifex))!!
        assertEquals(0, monsterPreview.cleaveBonus)
        assertEquals(8, monsterPreview.attacksCount)
        assertEquals(0, monsterPreview.sustainedHits)
        assertTrue(monsterPreview.twinLinked)

        // Resolve attacks with all 6s: vs 5-model Legionaries -> 10 attacks, each crit adds +1 sustained hit = 20 hits
        val alwaysSixRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = 6
        }
        val vsInfantryOutcome = TacticalRules.resolveAttack(
            brutalis,
            squad5.copy(totalWounds = 200, maxTotalWounds = 200), // keep wounds high so all 10 attacks run if same model count; note totalWounds=10 is 5 models
            listOf(brutalis, squad5),
            WeaponMode.MAIN,
            map,
            rng = alwaysSixRng
        )
        assertTrue(vsInfantryOutcome.floatingTexts.any { it.second.first.contains("CLEAVE +2A") })
        assertTrue(vsInfantryOutcome.floatingTexts.any { it.second.first.contains("SUSTAINED") })

        // vs Carnifex (20W) with all 6s -> exactly 8 hits (no Sustained extra hits!)
        val vsMonsterOutcome = TacticalRules.resolveAttack(
            brutalis,
            carnifex,
            listOf(brutalis, carnifex),
            WeaponMode.MAIN,
            map,
            rng = alwaysSixRng
        )
        assertEquals(8, vsMonsterOutcome.hits)
        assertFalse(vsMonsterOutcome.floatingTexts.any { it.second.first.contains("SUSTAINED") })

        // Verify Twin-linked wound reroll on Brutalis Talons: Hit 4, Wound 1 -> reroll 4, Save 1 (all other attacks 4/4/1)
        val twinLinkedRng = object : Random() {
            private val seq = intArrayOf(4, 1, 4, 1, 4, 4, 1)
            private var i = 0
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = seq[i++ % seq.size]
        }
        val twinOut = TacticalRules.resolveAttack(
            brutalis,
            carnifex,
            listOf(brutalis, carnifex),
            WeaponMode.MAIN,
            map,
            rng = twinLinkedRng
        )
        assertTrue(twinOut.logEntries.first().steps.any { it.note.contains("TWIN-LINKED") })
    }

    @Test
    fun coopEnemyFactionAndMirrorEngagementRulesMatchHudChecks() {
        val stateMirrorBl = com.example.viewmodel.BattleUiState(
            isCoopMode = true,
            playerFaction = Faction.BLACK_LEGION,
            enemyFaction = Faction.BLACK_LEGION
        )
        assertEquals(Faction.BLACK_LEGION, stateMirrorBl.resolvedEnemyFaction)

        val stateSkirmish = com.example.viewmodel.BattleUiState(
            isCoopMode = false,
            playerFaction = Faction.BLACK_LEGION,
            enemyFaction = Faction.MARINES
        )
        assertEquals(Faction.MARINES, stateSkirmish.resolvedEnemyFaction)

        val setupError = com.example.viewmodel.SetupUiState(
            statusMessage = "Cannot add Termagants: exceeds 2000 pt limit!",
            statusIsError = true
        )
        assertTrue(setupError.statusIsError)

        val leaperTpl = DefaultCatalog.defaultTemplates.first { it.id == "von_ryans_leaper" }
        val p1Leaper = BattleUnit("l1", leaperTpl, Faction.XENOS, 5, 5, Facing.EAST, leaperTpl.maxTotalWounds, leaperTpl.maxTotalWounds, 20f, ownerPlayerId = "p1")
        val p2AllyLeaper = p1Leaper.copy(uid = "l2", x = 5, y = 6, ownerPlayerId = "p2")
        val p3EnemyLeaper = p1Leaper.copy(uid = "l3", x = 6, y = 5, ownerPlayerId = "p3")
        assertFalse(p1Leaper.isEnemyOf(p2AllyLeaper))
        assertTrue(p1Leaper.isEnemyOf(p3EnemyLeaper))
    }

    @Test
    fun captainTitusJoinEligibilityModelReachAndHeroLimit() {
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val titusTpl = byId.getValue("captain_titus")
        val intercessorsTpl = byId.getValue("intercessors")
        val assaultTpl = byId.getValue("assault_intercessors")
        val hellblastersTpl = byId.getValue("hellblasters")
        val bladeguardTpl = byId.getValue("bladeguard_veterans")
        val dreadTpl = byId.getValue("dreadnought")
        val termisTpl = byId.getValue("terminators")
        val incursorsTpl = byId.getValue("incursors")

        fun spawn(uid: String, tpl: UnitTemplate, wx: Float, wy: Float): BattleUnit = BattleUnit(
            uid = uid,
            template = tpl,
            faction = tpl.faction,
            x = wx.toInt(),
            y = wy.toInt(),
            worldX = wx,
            worldY = wy,
            facing = Facing.EAST,
            totalWounds = tpl.maxTotalWounds,
            maxTotalWounds = tpl.maxTotalWounds,
            moveCmLeft = tpl.moveCm.toFloat(),
            isHero = tpl.isHero,
            hasFeelNoPain = tpl.isHero
        )

        val titus = spawn("t1", titusTpl, 5f, 5f)
        val intercessors = spawn("i1", intercessorsTpl, 5.4f, 5f)
        val assault = spawn("a1", assaultTpl, 5.4f, 5f)
        val hellblasters = spawn("h1", hellblastersTpl, 5.4f, 5f)
        val bladeguard = spawn("b1", bladeguardTpl, 5.4f, 5f)
        val dread = spawn("d1", dreadTpl, 5.4f, 5f)
        val termis = spawn("tm1", termisTpl, 5.4f, 5f)
        val incursors = spawn("inc1", incursorsTpl, 5.4f, 5f)

        assertTrue(TacticalRules.canLeadSquad(titus, intercessors))
        assertTrue(TacticalRules.canLeadSquad(titus, assault))
        assertTrue(TacticalRules.canLeadSquad(titus, hellblasters))
        assertTrue(TacticalRules.canLeadSquad(titus, bladeguard))
        assertFalse(TacticalRules.canLeadSquad(titus, dread))
        assertFalse(TacticalRules.canLeadSquad(titus, termis))
        assertFalse(TacticalRules.canLeadSquad(titus, incursors))

        // Far apart (> 2cm) vs within 2cm of a squad edge model
        val farIntercessors = spawn("i_far", intercessorsTpl, 9f, 5f)
        assertFalse(TacticalRules.isWithinJoiningReach(titus, farIntercessors))

        // Center-to-center is ~1.05 tile (~2.1cm), while edge sub-model of a 5-man squad is 0.42 tile closer -> within 2cm
        val edgeIntercessors = spawn("i_edge", intercessorsTpl, 6.0f, 5f)
        assertTrue(TacticalRules.isWithinJoiningReach(titus, edgeIntercessors))

        // Hero limit: max 1 Hero in Skirmish army validation
        val setupDoubleHero = com.example.viewmodel.SetupUiState(
            templates = byId,
            playerFaction = Faction.MARINES,
            enemyFaction = Faction.XENOS,
            marineRoster = listOf(RosterSlot("s1", "captain_titus"), RosterSlot("s2", "captain_titus"))
        )
        assertNotNull(setupDoubleHero.validationWarning)
        assertFalse(setupDoubleHero.canDeploy)
    }

    @Test
    fun captainTitusHeavyAntiNonMvPressTheAttackAndFeelNoPain() {
        val map = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val titusTpl = byId.getValue("captain_titus")
        val gauntTpl = byId.getValue("termagants")
        val carnifexTpl = byId.getValue("carnifex")

        val titusStationary = BattleUnit(
            uid = "t1",
            template = titusTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 6,
            facing = Facing.EAST,
            totalWounds = 5,
            maxTotalWounds = 5,
            moveCmLeft = titusTpl.moveCm.toFloat(),
            isHero = true,
            hasFeelNoPain = true
        )
        val enemyInfantry = BattleUnit(
            uid = "g1",
            template = gauntTpl,
            faction = Faction.XENOS,
            x = 5,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 15f
        )

        // 1. Heavy +1 Hit when stationary (heavyApplied flag)
        val stationaryShot = TacticalRules.canTarget(titusStationary, enemyInfantry, WeaponMode.MAIN, map, listOf(titusStationary, enemyInfantry))!!
        assertTrue(stationaryShot.heavyApplied)
        val movedTitus = titusStationary.copy(moveCmLeft = 10f)
        val movedShot = TacticalRules.canTarget(movedTitus, enemyInfantry, WeaponMode.MAIN, map, listOf(movedTitus, enemyInfantry))!!
        assertFalse(movedShot.heavyApplied)

        // 2. Press the Attack + Anti-Non-Monster/Vehicle 2+ in melee
        val adjGaunt = enemyInfantry.copy(x = 3, y = 6, worldX = 3f, worldY = 6f)
        val meleeVsInfantry = TacticalRules.canTarget(titusStationary, adjGaunt, WeaponMode.MAIN, map, listOf(titusStationary, adjGaunt))!!
        assertTrue(meleeVsInfantry.isMelee)
        assertTrue(meleeVsInfantry.antiNonMonsterVehicleTriggered)
        assertEquals(2, meleeVsInfantry.woundRollNeeded)
        assertEquals(1, meleeVsInfantry.sustainedHits)

        val adjCarnifex = BattleUnit(
            uid = "c1",
            template = carnifexTpl,
            faction = Faction.XENOS,
            x = 3,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 8,
            maxTotalWounds = 8,
            moveCmLeft = 20f
        )
        val meleeVsMonsterNoCharge = TacticalRules.canTarget(titusStationary, adjCarnifex, WeaponMode.MAIN, map, listOf(titusStationary, adjCarnifex))!!
        assertFalse(meleeVsMonsterNoCharge.antiNonMonsterVehicleTriggered)
        assertEquals(0, meleeVsMonsterNoCharge.sustainedHits)

        val chargedTitus = titusStationary.copy(hasCharged = true)
        val meleeVsMonsterCharged = TacticalRules.canTarget(chargedTitus, adjCarnifex, WeaponMode.MAIN, map, listOf(chargedTitus, adjCarnifex))!!
        assertEquals(1, meleeVsMonsterCharged.sustainedHits)

        // 3. Feel No Pain 5+: 6s ignore wounds, so Titus takes 0 wounds!
        val alwaysSixRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = 6
        }
        val remainingAfterFnp = TacticalRules.applyFeelNoPain(titusStationary, incomingDamage = 4, rng = alwaysSixRng)
        assertEquals(0, remainingAfterFnp)
    }

    @Test
    fun leaderBodyguardTargetingSimultaneousCombatZeroOverkillAndHonourOfUltramar() {
        val map = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val titusTpl = byId.getValue("captain_titus")
        val intercessorsTpl = byId.getValue("intercessors")
        val carnifexTpl = byId.getValue("carnifex")

        val titus = BattleUnit(
            uid = "leader_titus",
            template = titusTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 6,
            facing = Facing.EAST,
            totalWounds = 5,
            maxTotalWounds = 5,
            moveCmLeft = 15f,
            isHero = true,
            hasFeelNoPain = true,
            bodyguardUid = "bg_intercessors"
        )
        val bodyguard = BattleUnit(
            uid = "bg_intercessors",
            template = intercessorsTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 6,
            facing = Facing.EAST,
            totalWounds = 2, // last 2W model remaining!
            maxTotalWounds = intercessorsTpl.maxTotalWounds,
            moveCmLeft = 15f,
            attachedLeaderUid = "leader_titus"
        )
        val carnifex = BattleUnit(
            uid = "foe_carnifex",
            template = carnifexTpl.copy(attacksPerModel = 2, weaponSkill = 2, strength = 12, armorPen = 4, damage = 4),
            faction = Faction.XENOS,
            x = 6,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 20,
            maxTotalWounds = 20,
            moveCmLeft = 20f
        )

        val all = listOf(titus, bodyguard, carnifex)

        // 1. Simultaneous combat: triggering melee from Bodyguard resolves BOTH Bodyguard and Titus weapons
        val alwaysHitFailSave = object : Random() {
            private val seq = intArrayOf(5, 5, 1)
            private var idx = 0
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = seq[idx++ % seq.size]
        }
        val simulOutcome = TacticalRules.resolveAttack(
            attacker = bodyguard,
            primaryTarget = carnifex,
            allUnits = all,
            mode = WeaponMode.MAIN,
            map = map,
            rng = alwaysHitFailSave
        )
        assertTrue(simulOutcome.updatedTargets.first { it.uid == carnifex.uid }.totalWounds < 20)
        assertEquals(2, simulOutcome.logEntries.size) // Both Bodyguard and Titus logged

        // 2. Targeting Titus routes to Bodyguard first -> Bodyguard dies with huge overkill -> Titus takes 0 spillover and inherits Intercessors passive permanently
        val killBodyguardOutcome = TacticalRules.resolveAttack(
            attacker = carnifex,
            primaryTarget = titus,
            allUnits = all,
            mode = WeaponMode.MAIN,
            map = map,
            rng = object : Random() {
                private val seq = intArrayOf(6, 6, 1, 1) // Hit 6, Wound 6, Save 1, FNP 1
                private var idx = 0
                override fun nextBits(bitCount: Int): Int = 0
                override fun nextInt(from: Int, until: Int): Int = seq[idx++ % seq.size]
            }
        )
        val updatedBg = killBodyguardOutcome.updatedTargets.first { it.uid == bodyguard.uid }
        assertEquals(0, updatedBg.totalWounds)
        val detachedTitus = killBodyguardOutcome.updatedTargets.firstOrNull { it.uid == titus.uid }
        assertNotNull(detachedTitus)
        assertNull(detachedTitus!!.bodyguardUid)
        assertEquals(5, detachedTitus.totalWounds) // Zero spillover!
        assertTrue("intercessors" in detachedTitus.inheritedPassiveIds)

        // 3. Honour of Ultramar: Titus dying in Fight phase while !hasFought rolls 2+ to stay at 1W with honourOfUltramarPendingRemoval = true
        val soloTitus = detachedTitus.copy(hasFought = false, totalWounds = 1)
        val honourOut = TacticalRules.resolveAttack(
            attacker = carnifex,
            primaryTarget = soloTitus,
            allUnits = listOf(soloTitus, carnifex),
            mode = WeaponMode.MAIN,
            map = map,
            rng = object : Random() {
                // Atk 1: Hit 6, Wound 6, Save 1, FNP 1 (fails FNP 5+), Atk 2: Hit 1 (miss), Honour 5 (passes 2+!)
                private val seq = intArrayOf(6, 6, 1, 1, 1, 5)
                private var idx = 0
                override fun nextBits(bitCount: Int): Int = 0
                override fun nextInt(from: Int, until: Int): Int = seq[idx++ % seq.size]
            }
        )
        val standingTitus = honourOut.updatedTargets.first { it.uid == soloTitus.uid }
        assertTrue(standingTitus.isAlive)
        assertEquals(1, standingTitus.totalWounds)
        assertTrue(standingTitus.honourOfUltramarPendingRemoval)
    }

    @Test
    fun coopTurnOwnershipSyncRevisionAndAnimationLockChecks() {
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val bladeguardTpl = byId.getValue("bladeguard_veterans")
        val gauntTpl = byId.getValue("termagants")

        val p1Unit = BattleUnit(
            uid = "u_p1",
            template = bladeguardTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 5,
            facing = Facing.EAST,
            totalWounds = bladeguardTpl.maxTotalWounds,
            maxTotalWounds = bladeguardTpl.maxTotalWounds,
            moveCmLeft = bladeguardTpl.moveCm.toFloat(),
            ownerPlayerId = "p1",
            ownerPlayerName = "NEETMANTH"
        )
        val p3Unit = BattleUnit(
            uid = "u_p3",
            template = gauntTpl,
            faction = Faction.XENOS,
            x = 18,
            y = 5,
            facing = Facing.WEST,
            totalWounds = gauntTpl.maxTotalWounds,
            maxTotalWounds = gauntTpl.maxTotalWounds,
            moveCmLeft = gauntTpl.moveCm.toFloat(),
            ownerPlayerId = "p3",
            ownerPlayerName = "Guest"
        )

        val p1TurnOnP3Device = com.example.viewmodel.BattleUiState(
            active = true,
            round = 3,
            activeFaction = Faction.MARINES,
            playerFaction = Faction.MARINES,
            enemyFaction = Faction.XENOS,
            units = listOf(p1Unit, p3Unit),
            selectedUnitUid = p1Unit.uid,
            isCoopMode = true,
            coopTurnIndex = 0,
            activeCoopPlayerId = "p1",
            activeCoopPlayerName = "NEETMANTH",
            localControlledPlayerId = "p3",
            isAnimating = false,
            isAiThinking = false,
            syncRevision = 42L
        )
        assertFalse(p1TurnOnP3Device.isPlayerTurn)
        assertFalse(p1TurnOnP3Device.canAcceptInput(isRemoteClientAction = false))
        assertTrue(p1TurnOnP3Device.canAcceptInput(isRemoteClientAction = true))

        // After host clears animation and advances turn to p3 (Round 3), p3 controls their units immediately
        val p3TurnOnP3Device = p1TurnOnP3Device.copy(
            activeFaction = Faction.XENOS,
            selectedUnitUid = p3Unit.uid,
            coopTurnIndex = 1,
            activeCoopPlayerId = "p3",
            activeCoopPlayerName = "Guest",
            syncRevision = 43L
        )
        assertTrue(p3TurnOnP3Device.isPlayerTurn)
        assertTrue(p3TurnOnP3Device.canAcceptInput(isRemoteClientAction = false))
        assertTrue(p3TurnOnP3Device.canCommandUnit(p3Unit, isRemoteClientAction = false))
        assertFalse(p3TurnOnP3Device.canCommandUnit(p1Unit, isRemoteClientAction = false))

        // Stuck animation blocks both local and remote actions, reinforcing why finally/turn transitions must clear it
        val stuckAnimState = p3TurnOnP3Device.copy(isAnimating = true)
        assertFalse(stuckAnimState.canAcceptInput(isRemoteClientAction = false))
        assertFalse(stuckAnimState.canAcceptInput(isRemoteClientAction = true))
    }

    @Test
    fun tabletopCategoriesCoverAllDefaultUnitsAppropriately() {
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }

        // Heroes vs Characters (separate categories)
        assertEquals(com.example.model.UnitRoleCategory.HERO, byId["captain_titus"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.HERO, byId["malum_caedo"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.CHARACTER, byId["chaos_lord"]!!.category)

        // Battleline
        assertEquals(com.example.model.UnitRoleCategory.BATTLELINE, byId["intercessors"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.BATTLELINE, byId["assault_intercessors"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.BATTLELINE, byId["legionaries"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.BATTLELINE, byId["termagants"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.BATTLELINE, byId["hormagaunts"]!!.category)

        // Infantry
        assertEquals(com.example.model.UnitRoleCategory.INFANTRY, byId["incursors"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.INFANTRY, byId["hellblasters"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.INFANTRY, byId["bladeguard_veterans"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.INFANTRY, byId["terminators"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.INFANTRY, byId["chaos_terminator"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.INFANTRY, byId["genestealers"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.INFANTRY, byId["von_ryans_leaper"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.INFANTRY, byId["biovores"]!!.category)

        // Vehicles & Monsters
        assertEquals(com.example.model.UnitRoleCategory.VEHICLE_MONSTER, byId["dreadnought"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.VEHICLE_MONSTER, byId["brutalis_dreadnought"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.VEHICLE_MONSTER, byId["carnifex"]!!.category)
        assertEquals(com.example.model.UnitRoleCategory.VEHICLE_MONSTER, byId["spore_mine"]!!.category)

        // Allies Chaos
        assertEquals(com.example.model.UnitRoleCategory.ALLIES_CHAOS, byId["plaguebearers"]!!.category)

        // Every template resolves to a specific non-ALL category
        DefaultCatalog.defaultTemplates.forEach { tpl ->
            assertTrue(tpl.category != com.example.model.UnitRoleCategory.ALL)
        }
    }

    @Test
    fun onlineRoomPresenceAndAbandonedEmptyRoomDetection() {
        val now = 10_000L
        val hostUid = "host_1"
        val peerUid = "peer_2"

        // 1. FINISHED room is always marked abandoned when not currently active in it
        val finishedRoom = com.example.data.OnlineRoomSummary(
            roomCode = "100001",
            hostUid = hostUid,
            status = "FINISHED",
            memberUids = listOf(hostUid),
            heartbeatsSeconds = mapOf(hostUid to now - 5L),
            updatedAtMs = (now - 5L) * 1000L
        )
        assertTrue(com.example.data.isAbandonedEmptyRoom(finishedRoom, hostUid, activeRoomCode = null, nowSeconds = now))
        assertFalse(com.example.data.isAbandonedEmptyRoom(finishedRoom, hostUid, activeRoomCode = "100001", nowSeconds = now))

        // 2. Host's room WITH another real active player inside must be preserved
        val activeWithPeer = com.example.data.OnlineRoomSummary(
            roomCode = "100002",
            hostUid = hostUid,
            status = "LOBBY",
            memberUids = listOf(hostUid, peerUid),
            heartbeatsSeconds = mapOf(hostUid to now - 200L, peerUid to now - 30L),
            updatedAtMs = (now - 30L) * 1000L
        )
        assertEquals(1, activeWithPeer.aliveMembersCount(now))
        assertEquals(1, activeWithPeer.otherAliveMembersCount(hostUid, now))
        assertFalse(com.example.data.isAbandonedEmptyRoom(activeWithPeer, hostUid, activeRoomCode = null, nowSeconds = now))

        // 3. Host's solo idle room with no other live players and >= 90s idle is marked abandoned
        val abandonedSolo = com.example.data.OnlineRoomSummary(
            roomCode = "100003",
            hostUid = hostUid,
            status = "LOBBY",
            memberUids = listOf(hostUid, peerUid),
            heartbeatsSeconds = mapOf(hostUid to now - 95L, peerUid to now - 160L),
            updatedAtMs = (now - 95L) * 1000L
        )
        assertEquals(1, abandonedSolo.aliveMembersCount(now))
        assertEquals(0, abandonedSolo.otherAliveMembersCount(hostUid, now))
        assertTrue(com.example.data.isAbandonedEmptyRoom(abandonedSolo, hostUid, activeRoomCode = null, nowSeconds = now))

        // 4. Fresh solo room < 90s idle is kept briefly unless manually swept/replaced
        val freshSolo = abandonedSolo.copy(
            heartbeatsSeconds = mapOf(hostUid to now - 20L),
            memberUids = listOf(hostUid),
            updatedAtMs = (now - 20L) * 1000L
        )
        assertFalse(com.example.data.isAbandonedEmptyRoom(freshSolo, hostUid, activeRoomCode = null, nowSeconds = now))

        // 5. Non-host peer sees room with all players offline >= 195s -> abandoned
        val deadRoomForPeer = com.example.data.OnlineRoomSummary(
            roomCode = "100004",
            hostUid = hostUid,
            status = "ACTIVE",
            memberUids = listOf(hostUid, peerUid),
            heartbeatsSeconds = mapOf(hostUid to now - 210L, peerUid to now - 210L),
            updatedAtMs = (now - 210L) * 1000L
        )
        assertEquals(0, deadRoomForPeer.aliveMembersCount(now))
        assertTrue(com.example.data.isAbandonedEmptyRoom(deadRoomForPeer, peerUid, activeRoomCode = null, nowSeconds = now))
        assertFalse(com.example.data.isAbandonedEmptyRoom(activeWithPeer, peerUid, activeRoomCode = null, nowSeconds = now))
    }

    @Test
    fun deathCompanyAssaultIntercessorCatalogAndDatasheetStats() {
        val dc = DefaultCatalog.defaultTemplates.firstOrNull { it.id == "death_company_assault_intercessor" }
        assertNotNull(dc)
        dc!!
        assertEquals(Faction.MARINES, dc.faction)
        assertEquals(UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR, dc.archetype)
        assertEquals(125, dc.points)
        assertEquals(5, dc.squadSize)
        assertEquals(2, dc.woundsPerModel)
        assertEquals(5, dc.toughness)
        assertEquals(3, dc.save)
        assertNull(dc.invulnSave)
        assertEquals(15, dc.moveCm)
        assertEquals(6, dc.leadership)
        assertEquals(1, dc.objectiveControl)
        assertEquals(32, dc.baseDiameterMm)
        assertEquals(6, dc.feelNoPainTarget)
        assertEquals(0, dc.skillCooldown)
        assertEquals(com.example.model.UnitRoleCategory.ALLIANCE_IMPERIUM, dc.category)

        // Chainsword melee profile
        assertEquals("Chainsword", dc.mainWeaponName)
        assertEquals(1, dc.range)
        assertEquals(4, dc.attacksPerModel)
        assertEquals(3, dc.weaponSkill)
        assertEquals(5, dc.strength)
        assertEquals(1, dc.armorPen)
        assertEquals(1, dc.damage)

        // Bolt Pistol ranged/close-quarters profile
        assertEquals("Bolt Pistol", dc.pistolWeaponName)
        assertEquals(3, dc.pistolRange)
        assertEquals(1, dc.pistolAttacks)
        assertEquals(3, dc.ballisticSkill)
        assertEquals(5, dc.pistolStrength)
        assertEquals(1, dc.pistolArmorPen)
        assertEquals(1, dc.pistolDamage)
        assertTrue(dc.pistolIsPistol)

        // Default Marine starter roster includes Death Company
        val roster = DefaultCatalog.defaultMarineRoster()
        assertTrue(roster.any { it.templateId == "death_company_assault_intercessor" })
    }

    @Test
    fun anHonourableDeathInCombatSustainedHitsAndAlwaysActive() {
        val map = MapGenerator.generateSectorMap(1L)
        val dcTpl = DefaultCatalog.defaultTemplates.first { it.id == "death_company_assault_intercessor" }
        val targetTpl = DefaultCatalog.defaultTemplates.first { it.id == "termagants" }
        val target = BattleUnit("x1", targetTpl, Faction.XENOS, 5, 6, Facing.WEST, targetTpl.maxTotalWounds, targetTpl.maxTotalWounds, 15f)

        // 10W / 5 models (Starting Strength) -> 0 sustained hits
        val fullSquad = BattleUnit("dc_full", dcTpl, Faction.MARINES, 4, 6, Facing.EAST, 10, 10, 15f)
        assertEquals(0, TacticalRules.weaponSustainedHits(fullSquad, WeaponMode.MAIN, isMelee = true, defender = target))
        assertEquals(0, TacticalRules.weaponSustainedHits(fullSquad, WeaponMode.PISTOL, isMelee = false, defender = target))
        // Always-active passive ability -> no manual SKILL mode needed/allowed
        assertFalse(TacticalRules.canUseMode(fullSquad, WeaponMode.SKILL, listOf(fullSquad, target)))
        assertNull(TacticalRules.canTargetFromWorld(fullSquad, fullSquad.worldX, fullSquad.worldY, target, WeaponMode.SKILL, map, listOf(fullSquad, target)))

        // 9W / 5 models (all 5 models alive -> still at Starting Strength of 5 models) -> 0 sustained hits
        val woundedFrontModel = fullSquad.copy(totalWounds = 9)
        assertEquals(5, woundedFrontModel.aliveModels)
        assertEquals(0, TacticalRules.weaponSustainedHits(woundedFrontModel, WeaponMode.MAIN, isMelee = true, defender = target))

        // 8W / 4 models (Under Starting Strength, not Below Half) -> [SUSTAINED HITS 1]
        val fourModels = fullSquad.copy(totalWounds = 8)
        assertEquals(4, fourModels.aliveModels)
        assertEquals(1, TacticalRules.weaponSustainedHits(fourModels, WeaponMode.MAIN, isMelee = true, defender = target))
        assertEquals(1, TacticalRules.weaponSustainedHits(fourModels, WeaponMode.PISTOL, isMelee = false, defender = target))

        // 5W / 3 models (3 >= 2.5 half-strength) -> [SUSTAINED HITS 1]
        val threeModels = fullSquad.copy(totalWounds = 5)
        assertEquals(3, threeModels.aliveModels)
        assertEquals(1, TacticalRules.weaponSustainedHits(threeModels, WeaponMode.MAIN, isMelee = true, defender = target))

        // 4W / 2 models (Below Half-strength: 2 < 2.5) -> [SUSTAINED HITS 2] instead (not both)
        val twoModels = fullSquad.copy(totalWounds = 4)
        assertEquals(2, twoModels.aliveModels)
        assertEquals(2, TacticalRules.weaponSustainedHits(twoModels, WeaponMode.MAIN, isMelee = true, defender = target))
        assertEquals(2, TacticalRules.weaponSustainedHits(twoModels, WeaponMode.PISTOL, isMelee = false, defender = target))

        // 2W / 1 model -> [SUSTAINED HITS 2]
        val oneModel = fullSquad.copy(totalWounds = 2)
        assertEquals(1, oneModel.aliveModels)
        assertEquals(2, TacticalRules.weaponSustainedHits(oneModel, WeaponMode.MAIN, isMelee = true, defender = target))
    }

    @Test
    fun deathCompanyFeelNoPainSixPlusVsFivePlus() {
        val dcTpl = DefaultCatalog.defaultTemplates.first { it.id == "death_company_assault_intercessor" }
        val titusTpl = DefaultCatalog.defaultTemplates.first { it.id == "captain_titus" }

        val dc = BattleUnit("dc1", dcTpl, Faction.MARINES, 2, 6, Facing.EAST, dcTpl.maxTotalWounds, dcTpl.maxTotalWounds, 15f, hasFeelNoPain = true)
        val titus = BattleUnit("t1", titusTpl, Faction.MARINES, 2, 7, Facing.EAST, titusTpl.maxTotalWounds, titusTpl.maxTotalWounds, 15f, hasFeelNoPain = true)

        assertEquals(6, TacticalRules.feelNoPainTarget(dc))
        assertEquals(5, TacticalRules.feelNoPainTarget(titus))
        assertTrue(TacticalRules.unitHasFeelNoPain(dc))

        val always5Rng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = 5
        }
        val always6Rng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = 6
        }

        // Roll of 5 fails Death Company 6+ FNP, but passes Titus 5+ FNP
        assertEquals(2, TacticalRules.applyFeelNoPain(dc, 2, rng = always5Rng))
        assertEquals(0, TacticalRules.applyFeelNoPain(titus, 2, rng = always5Rng))

        // Roll of 6 ignores wounds on Death Company 6+ FNP
        assertEquals(0, TacticalRules.applyFeelNoPain(dc, 2, rng = always6Rng))
    }

    @Test
    fun captainTitusEightMeleeAttacksRollAllDiceAgainstTwoModelTermagants() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val titusTpl = DefaultCatalog.defaultTemplates.first { it.id == "captain_titus" }
        val gauntTpl = DefaultCatalog.defaultTemplates.first { it.id == "termagants" }

        val titus = BattleUnit(
            uid = "u_titus_8a",
            template = titusTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 10,
            facing = Facing.EAST,
            totalWounds = titusTpl.maxTotalWounds,
            maxTotalWounds = titusTpl.maxTotalWounds,
            moveCmLeft = titusTpl.moveCm.toFloat(),
            hasCharged = true
        )
        // Only 2 Termagant models remaining (2W total)
        val twoGaunts = BattleUnit(
            uid = "u_gaunts_2m",
            template = gauntTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 10,
            facing = Facing.WEST,
            totalWounds = 2,
            maxTotalWounds = gauntTpl.maxTotalWounds,
            moveCmLeft = 0f
        )
        assertEquals(2, twoGaunts.aliveModels)

        val preview = TacticalRules.canTarget(titus, twoGaunts, WeaponMode.MAIN, openMap, listOf(titus, twoGaunts))!!
        assertEquals(8, preview.attacksCount)
        assertEquals(1, preview.sustainedHits)
        assertEquals(2, preview.woundRollNeeded) // Anti-Non-Monster/Vehicle 2+

        // All 8 attacks roll Hit=6 (Sustained Hits 1 -> 16 hits), Wound=2 (Anti-Non-M/V 2+ passes), Save=1 (fails)
        val seq = intArrayOf(6, 2, 1, 2, 1)
        var idx = 0
        val rng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = seq[idx++ % seq.size]
        }

        val outcome = TacticalRules.resolveAttack(
            attacker = titus,
            primaryTarget = twoGaunts,
            allUnits = listOf(titus, twoGaunts),
            mode = WeaponMode.MAIN,
            map = openMap,
            rng = rng
        )

        val hitStep = outcome.logEntries.first().steps.first { it.phaseName == "HIT" }
        assertEquals(8, hitStep.rolled)
        assertEquals(8, hitStep.diceValues.size)
        assertEquals(16, outcome.hits)
        assertEquals(2, outcome.totalDamageDealt) // Damage capped at remaining 2W
        assertEquals(0, outcome.updatedTargets.first().totalWounds)
    }

    @Test
    fun twinLinkedWeaponsAndIncursorIgnoresCoverWorkAsExpected() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val mapWithCover = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }.apply {
            this[10][6] = TerrainType.CRATER
        }

        val termiTpl = DefaultCatalog.defaultTemplates.first { it.id == "terminators" }
        val clawsTpl = termiTpl.resolveWeaponOption(TerminatorWeaponChoice.LIGHTNING_CLAWS.name)
        assertTrue(clawsTpl.mainTwinLinked)
        assertTrue(termiTpl.terminatorClawsProfile?.twinLinked == true)

        val incursorTpl = DefaultCatalog.defaultTemplates.first { it.id == "incursors" }
        val targetTpl = DefaultCatalog.defaultTemplates.first { it.id == "termagants" }
        val incursors = BattleUnit(
            uid = "u_inc_cov",
            template = incursorTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 10,
            facing = Facing.EAST,
            totalWounds = incursorTpl.maxTotalWounds,
            maxTotalWounds = incursorTpl.maxTotalWounds,
            moveCmLeft = incursorTpl.moveCm.toFloat()
        )
        val targetInCover = BattleUnit(
            uid = "u_cov_tgt",
            template = targetTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 10,
            facing = Facing.WEST,
            totalWounds = targetTpl.maxTotalWounds,
            maxTotalWounds = targetTpl.maxTotalWounds,
            moveCmLeft = 0f
        )

        val preview = TacticalRules.canTarget(incursors, targetInCover, WeaponMode.MAIN, mapWithCover, listOf(incursors, targetInCover))!!
        assertEquals(CoverTag.OPEN, preview.coverTag)

        // Terminator Twin Lightning Claws melee Twin-Linked re-rolls failed Wound rolls
        val clawsUnit = BattleUnit(
            uid = "u_claws_tl",
            template = clawsTpl,
            faction = Faction.XENOS,
            x = 5,
            y = 10,
            facing = Facing.WEST,
            totalWounds = clawsTpl.maxTotalWounds,
            maxTotalWounds = clawsTpl.maxTotalWounds,
            moveCmLeft = 0f
        )
        val adjTarget = targetInCover.copy(x = 4, worldX = 4f, faction = Faction.MARINES)
        val wPreview = TacticalRules.canTarget(clawsUnit, adjTarget, WeaponMode.MAIN, openMap, listOf(clawsUnit, adjTarget))!!
        assertTrue(wPreview.twinLinked)
    }

    @Test
    fun diceLogRecordsRerollPassFailAndFeelNoPainStep() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val bgTpl = byId.getValue("bladeguard_veterans")
        val dcTpl = byId.getValue("death_company_assault_intercessor")
        val clawsTpl = byId.getValue("terminators").resolveWeaponOption(TerminatorWeaponChoice.LIGHTNING_CLAWS.name)

        // 1. Bladeguard (1 model left -> 4 attacks, Hit reroll 1s) vs Death Company (FNP 6+)
        val bg = BattleUnit(
            uid = "u_bg_log",
            template = bgTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 10,
            facing = Facing.EAST,
            totalWounds = 3, // 1 model -> 4 attacks
            maxTotalWounds = bgTpl.maxTotalWounds,
            moveCmLeft = 15f
        )
        val dc = BattleUnit(
            uid = "u_dc_log",
            template = dcTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 10,
            facing = Facing.WEST,
            totalWounds = dcTpl.maxTotalWounds,
            maxTotalWounds = dcTpl.maxTotalWounds,
            moveCmLeft = 0f,
            hasFeelNoPain = true
        )
        // Bladeguard WS 3+, S5 vs T4 (3+), AP-2 vs Sv3+ (5+), Damage 2 vs DC FNP 6+:
        // Atk 1: Hit 1 -> reroll 5 (PASS!), Wound 5 (pass), Save 1 (fail), FNP rolls 6 (ignore) & 3 (suffer 1W!)
        // Atk 2: Hit 1 -> reroll 2 (FAIL!)
        // Atk 3: Hit 2 (miss)
        // Atk 4: Hit 2 (miss)
        val seq = intArrayOf(1, 5, 5, 1, 6, 3, 1, 2, 2, 2)
        var idx = 0
        val rng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = seq[idx++ % seq.size]
        }
        val out = TacticalRules.resolveAttack(bg, dc, listOf(bg, dc), WeaponMode.MAIN, openMap, rng)
        val log = out.logEntries.first()

        val hitStep = log.steps.first { it.phaseName == "HIT" }
        assertEquals(3, hitStep.targetNeeded)
        assertEquals(2, hitStep.rerolls.size)
        assertEquals(0, hitStep.rerolls[0].dieIndex)
        assertEquals(1, hitStep.rerolls[0].originalValue)
        assertEquals(5, hitStep.rerolls[0].newValue)
        assertTrue(hitStep.rerolls[0].passed)
        assertEquals(1, hitStep.rerolls[1].dieIndex)
        assertEquals(1, hitStep.rerolls[1].originalValue)
        assertEquals(2, hitStep.rerolls[1].newValue)
        assertFalse(hitStep.rerolls[1].passed)
        assertTrue(hitStep.note.contains("1✓ 1✗"))

        val fnpStep = log.steps.firstOrNull { it.phaseName == "FNP" }
        assertNotNull("Expected FNP step in combat dice log", fnpStep)
        assertEquals(6, fnpStep!!.targetNeeded)
        assertEquals(2, fnpStep.rolled)
        assertEquals(1, fnpStep.passed) // 6 ignored 1 damage
        assertEquals(1, fnpStep.failed) // 3 suffered 1 damage
        assertEquals(listOf(6, 3), fnpStep.diceValues)
        assertEquals(1, out.totalDamageDealt)

        // 2. Twin-Linked wound reroll details on Twin Lightning Claws Terminator (1 model left -> 6 attacks, Twin-Linked)
        val clawsAttacker = BattleUnit(
            uid = "u_claws_rr",
            template = clawsTpl,
            faction = Faction.XENOS,
            x = 5,
            y = 10,
            facing = Facing.EAST,
            totalWounds = 3, // 1 model -> 6 attacks
            maxTotalWounds = clawsTpl.maxTotalWounds,
            moveCmLeft = 0f
        )
        // Claws WS 3+, S5 vs T5 (4+): Atk 1: Hit 4, Wound 2 -> Twin-Linked reroll 6 (PASS!), Save 6 (saved); rest miss (Hit 1)
        val wSeq = intArrayOf(4, 2, 6, 6, 1, 1, 1, 1, 1)
        var wIdx = 0
        val wRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = wSeq[wIdx++ % wSeq.size]
        }
        val marineDc = dc.copy(faction = Faction.MARINES)
        val wOut = TacticalRules.resolveAttack(clawsAttacker, marineDc, listOf(clawsAttacker, marineDc), WeaponMode.MAIN, openMap, wRng)
        val wWoundStep = wOut.logEntries.first().steps.first { it.phaseName == "WOUND" }
        assertEquals(4, wWoundStep.targetNeeded)
        assertEquals(1, wWoundStep.rerolls.size)
        assertEquals(2, wWoundStep.rerolls[0].originalValue)
        assertEquals(6, wWoundStep.rerolls[0].newValue)
        assertTrue(wWoundStep.rerolls[0].passed)
    }

    @Test
    fun feelNoPainMutuallySharedBetweenLeaderBodyguardAndSquad() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val titusTpl = byId.getValue("captain_titus")
        val interTpl = byId.getValue("intercessors")
        val dcTpl = byId.getValue("death_company_assault_intercessor")
        val captainTpl = interTpl.copy(id = "plain_leader", name = "Squad Leader", squadSize = 1, isHero = false, feelNoPainTarget = null)
        val carniTpl = byId.getValue("carnifex")

        // Case A: Leader (Captain Titus, FNP 5+) attached to Intercessors (no innate FNP) -> BOTH share FNP 5+
        val titus = BattleUnit(
            uid = "u_ldr_titus",
            template = titusTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 10,
            facing = Facing.EAST,
            totalWounds = titusTpl.maxTotalWounds,
            maxTotalWounds = titusTpl.maxTotalWounds,
            moveCmLeft = 15f,
            isHero = true,
            hasFeelNoPain = true,
            bodyguardUid = "u_bg_inter"
        )
        val interBg = BattleUnit(
            uid = "u_bg_inter",
            template = interTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 10,
            facing = Facing.EAST,
            totalWounds = interTpl.maxTotalWounds,
            maxTotalWounds = interTpl.maxTotalWounds,
            moveCmLeft = 15f,
            attachedLeaderUid = "u_ldr_titus"
        )
        val pairA = listOf(titus, interBg)
        assertEquals(5, TacticalRules.feelNoPainTarget(titus, pairA))
        assertEquals(5, TacticalRules.feelNoPainTarget(interBg, pairA))

        // Enemy hitting Bodyguard triggers FNP 5+ in combat & logs FNP step
        val enemy = BattleUnit(
            uid = "u_carni_fnp",
            template = carniTpl.copy(attacksPerModel = 1, weaponSkill = 2, strength = 12, armorPen = 5, damage = 2),
            faction = Faction.XENOS,
            x = 6,
            y = 10,
            facing = Facing.WEST,
            totalWounds = carniTpl.maxTotalWounds,
            maxTotalWounds = carniTpl.maxTotalWounds,
            moveCmLeft = 0f
        )
        // Hit 6, Wound 6, Save (7+ auto fail -> no roll), FNP rolls 5 & 5 (both pass 5+ -> 0 dmg!)
        val fnpSeq = intArrayOf(6, 6, 5, 5)
        var fIdx = 0
        val fnpRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = fnpSeq[fIdx++ % fnpSeq.size]
        }
        val fnpOut = TacticalRules.resolveAttack(enemy, interBg, listOf(titus, interBg, enemy), WeaponMode.MAIN, openMap, fnpRng)
        assertEquals(0, fnpOut.totalDamageDealt)
        val fnpLogStep = fnpOut.logEntries.first().steps.first { it.phaseName == "FNP" }
        assertEquals(5, fnpLogStep.targetNeeded)
        assertEquals(2, fnpLogStep.passed)
        assertEquals(0, fnpLogStep.failed)

        // Case B: Non-FNP Leader attached to Bodyguard Squad with FNP 6+ (Death Company) -> Leader ALSO gets FNP 6+ and keeps it if squad dies
        val plainLeader = BattleUnit(
            uid = "u_ldr_plain",
            template = captainTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 10,
            facing = Facing.EAST,
            totalWounds = captainTpl.maxTotalWounds,
            maxTotalWounds = captainTpl.maxTotalWounds,
            moveCmLeft = 15f,
            isHero = false,
            hasFeelNoPain = false,
            bodyguardUid = "u_bg_dc"
        )
        val dcBg = BattleUnit(
            uid = "u_bg_dc",
            template = dcTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 10,
            facing = Facing.EAST,
            totalWounds = 2, // 1 model left
            maxTotalWounds = dcTpl.maxTotalWounds,
            moveCmLeft = 15f,
            attachedLeaderUid = "u_ldr_plain",
            hasFeelNoPain = true
        )
        val pairB = listOf(plainLeader, dcBg)
        assertEquals(6, TacticalRules.feelNoPainTarget(plainLeader, pairB))
        assertEquals(6, TacticalRules.feelNoPainTarget(dcBg, pairB))

        // Killing DC squad detaches plainLeader and preserves FNP 6+ via inheritedPassiveIds
        val killSeq = intArrayOf(6, 6, 1, 1) // Hit 6, Wound 6, FNP 1, 1 -> 2W kills DC
        var kIdx = 0
        val killRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = killSeq[kIdx++ % killSeq.size]
        }
        val killDcOut = TacticalRules.resolveAttack(enemy, dcBg, listOf(plainLeader, dcBg, enemy), WeaponMode.MAIN, openMap, killRng)
        val detachedPlain = killDcOut.updatedTargets.first { it.uid == plainLeader.uid }
        assertNull(detachedPlain.bodyguardUid)
        assertTrue(dcTpl.id in detachedPlain.inheritedPassiveIds)
        assertEquals(6, TacticalRules.feelNoPainTarget(detachedPlain))
    }

    @Test
    fun legionariesMustChooseBoltgunOrChainswordExclusively() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val baseLeg = DefaultCatalog.defaultTemplates.first { it.id == "legionaries" }
        val marineTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }

        // 1. Default Boltgun squad cannot use Astartes Chainsword in melee -> falls back to Close combat weapon
        val boltgunTpl = baseLeg.resolveWeaponOption(com.example.model.LegionaryWeaponChoice.BOLTGUN.name)
        assertEquals(com.example.model.LegionaryWeaponChoice.BOLTGUN, boltgunTpl.legionaryWeapon)
        assertEquals("Boltgun", boltgunTpl.mainWeaponName)
        assertEquals(5, boltgunTpl.range)
        assertEquals("Close combat weapon", boltgunTpl.effectiveMeleeWeaponName)
        assertEquals(3, boltgunTpl.effectiveMeleeAttacks)
        assertEquals(4, boltgunTpl.effectiveMeleeStrength)
        assertEquals(0, boltgunTpl.effectiveMeleeArmorPen)

        // 2. Chainsword squad cannot use Boltgun -> range = 1, Astartes Chainsword A4 S5 AP-1 D1, ranged fallback Bolt Pistol only
        val chainswordTpl = baseLeg.resolveWeaponOption(com.example.model.LegionaryWeaponChoice.CHAINSWORD.name)
        assertEquals(com.example.model.LegionaryWeaponChoice.CHAINSWORD, chainswordTpl.legionaryWeapon)
        assertEquals("Astartes Chainsword", chainswordTpl.mainWeaponName)
        assertEquals(1, chainswordTpl.range)
        assertFalse(chainswordTpl.mainWeaponAssault)
        assertEquals(4, chainswordTpl.effectiveMeleeAttacks)
        assertEquals(5, chainswordTpl.effectiveMeleeStrength)
        assertEquals(1, chainswordTpl.effectiveMeleeArmorPen)

        // Boltgun squad shoots at range 4, Chainsword squad cannot shoot MAIN at range 4 (must use Bolt Pistol inside range 3)
        val uBolt = BattleUnit("bl_bolt", boltgunTpl, Faction.BLACK_LEGION, 2, 10, Facing.EAST, boltgunTpl.maxTotalWounds, boltgunTpl.maxTotalWounds, 15f)
        val uChain = BattleUnit("bl_chain", chainswordTpl, Faction.BLACK_LEGION, 2, 11, Facing.EAST, chainswordTpl.maxTotalWounds, chainswordTpl.maxTotalWounds, 15f)
        val farTarget = BattleUnit("m_far", marineTpl, Faction.MARINES, 6, 10, Facing.WEST, 10, 10, 15f)

        val boltPreview = TacticalRules.canTarget(uBolt, farTarget, WeaponMode.MAIN, openMap, listOf(uBolt, farTarget))
        val chainPreview = TacticalRules.canTarget(uChain, farTarget, WeaponMode.MAIN, openMap, listOf(uChain, farTarget))
        assertNotNull(boltPreview)
        assertTrue(boltPreview!!.inRange)
        assertEquals(false, chainPreview?.inRange ?: false)

        // Independent per-squad resolution on Terminators does not mutate base templates
        val termBase = DefaultCatalog.defaultTemplates.first { it.id == "terminators" }
        val termHammer = termBase.resolveWeaponOption(com.example.model.TerminatorWeaponChoice.THUNDER_HAMMER_SHIELD.name)
        val termClaws = termBase.resolveWeaponOption(com.example.model.TerminatorWeaponChoice.LIGHTNING_CLAWS.name)
        assertEquals("Thunder Hammer & Storm Shield", termHammer.mainWeaponName)
        assertEquals("Twin Lightning Claws", termClaws.mainWeaponName)
        assertEquals(4, termHammer.woundsPerModel)
        assertEquals(3, termClaws.woundsPerModel)
    }

    @Test
    fun legionaryChainsword3DMeshVariantDiffersFromBoltgunMesh() {
        val boltMesh = com.example.ui.battle.UnitMeshSculptor3D.build(UnitArchetype.LEGIONARY, "")
        val chainMesh = com.example.ui.battle.UnitMeshSculptor3D.build(UnitArchetype.LEGIONARY, "CHAINSWORD")
        assertTrue(boltMesh.vertexCount > 100)
        assertTrue(chainMesh.vertexCount > 100)
        assertNotEquals(boltMesh.vertexCount, chainMesh.vertexCount)

        val catalogBoltMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.LEGIONARY, "")
        val catalogChainMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(
            UnitArchetype.LEGIONARY,
            com.example.model.LegionaryWeaponChoice.CHAINSWORD.name
        )
        assertNotEquals(catalogBoltMesh.vertexCount, catalogChainMesh.vertexCount)

        fun assertValidLegionaryGlb(label: String, mesh: com.example.ui.battle.MeshGeometry) {
            assertTrue("Expected high-detail GLB mesh for $label", mesh.vertexCount > 100_000)
            assertNotNull("Expected embedded texture for $label", mesh.textureBytes)
            assertNotNull("Expected UV coordinates for $label", mesh.texCoords)
            assertEquals(0, mesh.data.size % 10)

            var minX = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var i = 0
            while (i < mesh.data.size) {
                val x = mesh.data[i]
                val y = mesh.data[i + 1]
                val z = mesh.data[i + 2]
                assertTrue(x.isFinite() && y.isFinite() && z.isFinite())
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                i += 10
            }
            val glbHeight = maxY - minY
            assertEquals(0f, minY, 0.005f)
            assertEquals(0.85f, glbHeight, 0.02f)

            var bMinX = Float.POSITIVE_INFINITY
            var bMaxX = Float.NEGATIVE_INFINITY
            var bMinZ = Float.POSITIVE_INFINITY
            var bMaxZ = Float.NEGATIVE_INFINITY
            i = 0
            while (i < mesh.data.size) {
                val y = mesh.data[i + 1]
                if (y <= glbHeight * 0.045f) {
                    val x = mesh.data[i]
                    val z = mesh.data[i + 2]
                    if (x < bMinX) bMinX = x
                    if (x > bMaxX) bMaxX = x
                    if (z < bMinZ) bMinZ = z
                    if (z > bMaxZ) bMaxZ = z
                }
                i += 10
            }
            assertEquals(0f, (bMinX + bMaxX) * 0.5f, 0.02f)
            assertEquals(0f, (bMinZ + bMaxZ) * 0.5f, 0.02f)
            assertTrue("$label forward weapon must extend along +X", maxX > 0.25f)
            assertTrue("$label backpack/base must extend along -X", minX < -0.15f)
        }

        assertValidLegionaryGlb("Legionaries BOLTGUN", catalogBoltMesh)
        assertValidLegionaryGlb("Legionaries CHAINSWORD", catalogChainMesh)
    }

    @Test
    fun allPhotoTabletopPropsBlockLineOfSightAndCannotBeWalkedThrough() {
        val propTypes = listOf(
            TerrainType.RUIN_WALL,
            TerrainType.PILLAR,
            TerrainType.BARRICADE,
            TerrainType.CONTAINER,
            TerrainType.CRATE
        )
        val marineTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val foeTpl = DefaultCatalog.defaultTemplates.first { it.id == "legionaries" }

        for (prop in propTypes) {
            assertTrue("$prop must be marked as prop", MapGenerator.isProp(prop))
            assertFalse("$prop must not be walkable", MapGenerator.isWalkable(prop))
            assertTrue("$prop must block LoS", MapGenerator.blocksLos(prop))

            val map = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
            map[10][6] = prop

            val shooter = BattleUnit("m1", marineTpl, Faction.MARINES, 4, 10, Facing.EAST, marineTpl.maxTotalWounds, marineTpl.maxTotalWounds, 15f)
            val target = BattleUnit("b1", foeTpl, Faction.BLACK_LEGION, 8, 10, Facing.WEST, foeTpl.maxTotalWounds, foeTpl.maxTotalWounds, 15f)

            assertFalse("$prop at (6,10) must block hasLineOfSight", TacticalRules.hasLineOfSight(4, 10, 8, 10, map))
            val preview = TacticalRules.canTarget(shooter, target, WeaponMode.MAIN, map, listOf(shooter, target))!!
            assertTrue(preview.inRange)
            assertFalse("$prop must block TargetPreview.hasLos", preview.hasLos)

            assertFalse("Cannot stand inside $prop", TacticalRules.isWorldWalkable(6f, 10f, shooter.uid, listOf(shooter), map))
            assertFalse("Cannot walk straight through $prop", TacticalRules.canWalkStraightCm(4f, 10f, 8f, 10f, shooter.uid, listOf(shooter), map))
            assertNull("Cannot move onto $prop tile", TacticalRules.computeCmMovePreview(shooter, 6f, 10f, listOf(shooter), map))
            val reachable = TacticalRules.computeReachableTiles(shooter, map, listOf(shooter))
            assertFalse("BFS reachable tiles must exclude $prop", GridPos(6, 10) in reachable.costs)
        }

        // Diagonal L-corner seam between two corner-touching props must also block LoS
        val cornerMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        cornerMap[10][6] = TerrainType.RUIN_WALL
        cornerMap[11][5] = TerrainType.CONTAINER
        assertFalse(TacticalRules.hasLineOfSight(5, 10, 6, 11, cornerMap))
    }

    @Test
    fun photoMapIncludesAllSignatureTerrainPropsAndValid3DMeshes() {
        val rows = MapGenerator.generateSectorMap(42L)
        val flat = rows.flatten()
        val present = flat.toSet()
        assertTrue(TerrainType.RUIN_WALL in present)
        assertTrue(TerrainType.PILLAR in present)
        assertTrue(TerrainType.BARRICADE in present)
        assertTrue(TerrainType.CONTAINER in present)
        assertTrue(TerrainType.CRATE in present)
        assertTrue(TerrainType.CRATER in present)
        assertTrue(TerrainType.OBJECTIVE in present)

        val propCount = flat.count { MapGenerator.isProp(it) }
        assertTrue("Expected rich tabletop prop density (>= 90), got $propCount", propCount >= 90)

        // Ensure units can still traverse from West deployment (1, 31) to Central Objective (35, 31)
        val tpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val scout = BattleUnit("scout", tpl, Faction.MARINES, 1, 31, Facing.EAST, tpl.maxTotalWounds, tpl.maxTotalWounds, 150f)
        val reach = TacticalRules.computeReachableTiles(scout, rows, listOf(scout), maxMpOverride = 60)
        assertTrue("Central objective must remain reachable around props", GridPos(35, 31) in reach.costs)

        val sectorMap = com.example.model.SectorMap(42L, rows)
        val (floorMesh, obstaclesMesh) = com.example.ui.battle.MeshCatalog3D.buildStaticMapBatches(sectorMap)
        assertTrue(floorMesh.vertexCount > 1000)
        assertTrue(obstaclesMesh.vertexCount > 1000)
        assertEquals(0, floorMesh.data.size % 10)
        assertEquals(0, obstaclesMesh.data.size % 10)
        for (v in obstaclesMesh.data) {
            assertTrue("Non-finite vertex in photo map obstacle batch", v.isFinite())
        }
    }

    @Test
    fun chaosLordSeparatesCharacterFromHeroAndEnforcesTwoWeaponLoadout() {
        val chaosLordBase = DefaultCatalog.defaultTemplates.first { it.id == "chaos_lord" }
        val titus = DefaultCatalog.defaultTemplates.first { it.id == "captain_titus" }
        assertEquals(com.example.model.UnitRoleCategory.CHARACTER, chaosLordBase.category)
        assertEquals(com.example.model.UnitRoleCategory.HERO, titus.category)
        assertFalse(chaosLordBase.isHero)
        assertEquals(5, chaosLordBase.toughness)
        assertEquals(2, chaosLordBase.skillCooldown)
        assertEquals("Dark Pacts", chaosLordBase.passiveName)
        assertEquals("Chance for Glory", chaosLordBase.skillName)
        assertEquals(listOf("legionaries", "traitor_guardsmen"), chaosLordBase.leadableIds)

        // Strictly 6 combinations: 3 Slot-1 options x 2 Slot-2 options = 2 weapons per loadout
        val choices = com.example.model.ChaosLordWeaponChoice.entries
        assertEquals(6, choices.size)
        for (choice in choices) {
            val resolved = chaosLordBase.resolveWeaponOption(choice.name)
            assertEquals(1, resolved.range) // Melee main, never treated as ranged main
            assertFalse(resolved.isRangedMain)
            assertEquals(2, resolved.chaosLordWeapons.size)
            assertEquals(listOf(choice.slot1, choice.slot2), resolved.chaosLordWeapons)
            if (choice.isDualMelee) {
                assertTrue(resolved.hasDualMelee)
                assertFalse(resolved.hasPistol)
                assertNotNull(resolved.auxMeleeProfile)
                assertEquals("Power fist", resolved.auxMeleeProfile!!.name)
            } else {
                assertFalse(resolved.hasDualMelee)
                assertTrue(resolved.hasPistol)
                assertNull(resolved.auxMeleeProfile)
                assertEquals("Plasma pistol", resolved.pistolWeaponName)
            }

            // Verify 3D mesh builds validly for every weapon loadout
            val mesh = UnitMeshSculptor3D.build(UnitArchetype.CHAOS_LORD, choice.name)
            assertTrue("Expected non-trivial mesh for ${choice.name}", mesh.vertexCount > 300)
            assertEquals(0, mesh.data.size % 10)
            for (v in mesh.data) {
                assertTrue("Non-finite vertex in Chaos Lord ${choice.name}", v.isFinite())
            }
        }

        // Verify ACCURSED_FIST loads the high-detail textured GLB while other loadouts keep procedural meshes
        val accursedFistGlbMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(
            UnitArchetype.CHAOS_LORD,
            com.example.model.ChaosLordWeaponChoice.ACCURSED_FIST.name
        )
        assertTrue("Expected high-detail GLB mesh for Chaos Lord ACCURSED_FIST", accursedFistGlbMesh.vertexCount > 100000)
        assertNotNull("Expected embedded 2048x2048 texture for Chaos Lord ACCURSED_FIST", accursedFistGlbMesh.textureBytes)
        assertNotNull("Expected UV coordinates for Chaos Lord ACCURSED_FIST", accursedFistGlbMesh.texCoords)
        assertEquals(1f, accursedFistGlbMesh.data[6], 0.001f)
        assertEquals(1f, accursedFistGlbMesh.data[7], 0.001f)
        assertEquals(1f, accursedFistGlbMesh.data[8], 0.001f)
        assertEquals(1f, accursedFistGlbMesh.data[9], 0.001f)
        for (v in accursedFistGlbMesh.data) {
            assertTrue("Non-finite vertex in Chaos Lord ACCURSED_FIST GLB", v.isFinite())
        }

        val hammerPistolMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(
            UnitArchetype.CHAOS_LORD,
            com.example.model.ChaosLordWeaponChoice.HAMMER_PISTOL.name
        )
        assertNull("Non-ACCURSED_FIST loadout should keep procedural mesh", hammerPistolMesh.textureBytes)
    }

    @Test
    fun chaosLordDualMeleeSwitchChanceForGloryDarkPactsAndLeadLegionaries() {
        val map = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val baseChaosLord = DefaultCatalog.defaultTemplates.first { it.id == "chaos_lord" }
        val dualMeleeTpl = baseChaosLord.resolveWeaponOption(com.example.model.ChaosLordWeaponChoice.CHAINBLADE_FIST.name)
        val legionariesTpl = DefaultCatalog.defaultTemplates.first { it.id == "legionaries" }
        val intercessorsTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }

        val lord = BattleUnit(
            uid = "cl_1",
            template = dualMeleeTpl,
            faction = Faction.BLACK_LEGION,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = dualMeleeTpl.maxTotalWounds,
            maxTotalWounds = dualMeleeTpl.maxTotalWounds,
            moveCmLeft = dualMeleeTpl.moveCm.toFloat(),
            chaosLordMeleeChoice = 0
        )
        val legionaries = BattleUnit(
            uid = "leg_1",
            template = legionariesTpl,
            faction = Faction.BLACK_LEGION,
            x = 5,
            y = 6,
            facing = Facing.EAST,
            totalWounds = legionariesTpl.maxTotalWounds,
            maxTotalWounds = legionariesTpl.maxTotalWounds,
            moveCmLeft = legionariesTpl.moveCm.toFloat()
        )
        val enemy = BattleUnit(
            uid = "m_1",
            template = intercessorsTpl,
            faction = Faction.MARINES,
            x = 6,
            y = 5,
            facing = Facing.WEST,
            totalWounds = intercessorsTpl.maxTotalWounds,
            maxTotalWounds = intercessorsTpl.maxTotalWounds,
            moveCmLeft = intercessorsTpl.moveCm.toFloat()
        )

        // Leader rules: CHARACTER (not EPIC HERO), can lead Legionaries, cannot lead Marines
        assertFalse(lord.isHeroLeader)
        assertTrue(lord.isCharacterLeader)
        assertTrue(lord.hasDualMelee)
        assertTrue(TacticalRules.canLeadSquad(lord, legionaries))
        assertFalse(TacticalRules.canLeadSquad(lord, enemy))

        // Slot 1: Astartes chainblade -> A7 WS2+ S5 AP-1 D1
        assertEquals(7, TacticalRules.attacksCount(lord, WeaponMode.MAIN))
        assertEquals(2, TacticalRules.computeHitRollNeeded(lord, WeaponMode.MAIN, CoverTag.OPEN, isMelee = true))
        assertEquals(5, TacticalRules.weaponStrength(lord, WeaponMode.MAIN, isMeleeOverride = true))
        assertEquals(1, TacticalRules.weaponAp(lord, WeaponMode.MAIN, isMeleeOverride = true))
        assertEquals(1, lord.effectiveDamage)

        // Switch to Slot 2: Power fist -> A5 WS3+ S8 AP-2 D2
        val lordFist = lord.copy(chaosLordMeleeChoice = 1)
        assertEquals(5, TacticalRules.attacksCount(lordFist, WeaponMode.MAIN))
        assertEquals(3, TacticalRules.computeHitRollNeeded(lordFist, WeaponMode.MAIN, CoverTag.OPEN, isMelee = true))
        assertEquals(8, TacticalRules.weaponStrength(lordFist, WeaponMode.MAIN, isMeleeOverride = true))
        assertEquals(2, TacticalRules.weaponAp(lordFist, WeaponMode.MAIN, isMeleeOverride = true))
        assertEquals(2, lordFist.effectiveDamage)

        // Chance for Glory (2T cooldown): +1 A, +1 S, +1 AP, +1 D on melee; NO +1 Hit!
        val gloryLord = TacticalRules.activateSelfSkillIfApplicable(lordFist, listOf(lordFist, enemy))!!
        assertTrue(gloryLord.chaosLordGloryBuffActive)
        assertEquals(2, gloryLord.skillCooldownLeft)
        assertFalse(TacticalRules.canUseMode(gloryLord, WeaponMode.SKILL, listOf(gloryLord, enemy)))
        assertEquals(6, TacticalRules.attacksCount(gloryLord, WeaponMode.MAIN))
        assertEquals(3, TacticalRules.computeHitRollNeeded(gloryLord, WeaponMode.MAIN, CoverTag.OPEN, isMelee = true)) // Still WS3+
        assertEquals(9, TacticalRules.weaponStrength(gloryLord, WeaponMode.MAIN, isMeleeOverride = true))
        assertEquals(3, TacticalRules.weaponAp(gloryLord, WeaponMode.MAIN, isMeleeOverride = true))
        assertEquals(3, gloryLord.effectiveDamage)

        // Dark Pacts: Lethal Hits & Sustained Hits 1 preview
        val lethalPreview = TacticalRules.canTarget(
            gloryLord,
            enemy,
            WeaponMode.MAIN,
            map,
            listOf(gloryLord, enemy),
            com.example.model.DarkPactChoice.LETHAL_HITS
        )!!
        assertTrue(lethalPreview.lethalHits)
        assertEquals(com.example.model.DarkPactChoice.LETHAL_HITS, lethalPreview.darkPactChoice)
        val sustPreview = TacticalRules.canTarget(
            gloryLord,
            enemy,
            WeaponMode.MAIN,
            map,
            listOf(gloryLord, enemy),
            com.example.model.DarkPactChoice.SUSTAINED_HITS_1
        )!!
        assertEquals(1, sustPreview.sustainedHits)
    }

    @Test
    fun malumCaedoPowerSwordExtraAttacksProfilesAndOrderingRule() {
        val map = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val caedoTpl = DefaultCatalog.defaultTemplates.first { it.id == "malum_caedo" }
        val titusTpl = DefaultCatalog.defaultTemplates.first { it.id == "captain_titus" }
        val termiTpl = DefaultCatalog.defaultTemplates.first { it.id == "terminators" }

        val caedo = BattleUnit(
            uid = "mc_1",
            template = caedoTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = caedoTpl.maxTotalWounds,
            maxTotalWounds = caedoTpl.maxTotalWounds,
            moveCmLeft = caedoTpl.moveCm.toFloat(),
            powerSwordProfile = com.example.model.PowerSwordProfile.STRIKE
        )
        val titus = BattleUnit(
            uid = "ct_1",
            template = titusTpl,
            faction = Faction.MARINES,
            x = 4,
            y = 5,
            facing = Facing.EAST,
            totalWounds = titusTpl.maxTotalWounds,
            maxTotalWounds = titusTpl.maxTotalWounds,
            moveCmLeft = titusTpl.moveCm.toFloat()
        )
        val enemyTermi = BattleUnit(
            uid = "et_1",
            template = termiTpl,
            faction = Faction.BLACK_LEGION,
            x = 6,
            y = 5,
            facing = Facing.WEST,
            totalWounds = termiTpl.maxTotalWounds,
            maxTotalWounds = termiTpl.maxTotalWounds,
            moveCmLeft = termiTpl.moveCm.toFloat()
        )
        val allUnits = listOf(caedo, enemyTermi)

        // Malum Caedo has Extra Attacks Power Sword, NOT Titus's Honour of Ultramar
        assertTrue(caedo.hasExtraMelee)
        assertTrue(caedo.hasMultiProfileExtraMelee)
        assertFalse(caedo.hasHonourOfUltramar)
        assertTrue(titus.hasHonourOfUltramar)
        assertFalse(titus.hasExtraMelee)
        assertFalse(TacticalRules.canUseMode(caedo, WeaponMode.SKILL, allUnits))

        // Profile 1: Power Sword (Strike) -> A3, WS2+, S7, AP-3, D3, Devastating Wounds
        assertEquals(3, TacticalRules.attacksCount(caedo, WeaponMode.EXTRA_MELEE))
        assertEquals(2, TacticalRules.computeHitRollNeeded(caedo, WeaponMode.EXTRA_MELEE, CoverTag.OPEN, isMelee = true))
        assertEquals(7, TacticalRules.weaponStrength(caedo, WeaponMode.EXTRA_MELEE, isMeleeOverride = true))
        assertEquals(3, TacticalRules.weaponAp(caedo, WeaponMode.EXTRA_MELEE, isMeleeOverride = true))
        assertTrue(TacticalRules.weaponDevastatingWounds(caedo, WeaponMode.EXTRA_MELEE))
        val strikePreview = TacticalRules.canTarget(caedo, enemyTermi, WeaponMode.EXTRA_MELEE, map, allUnits)!!
        assertTrue(strikePreview.isMelee)
        assertTrue(strikePreview.devastatingWounds)
        assertEquals("Power Sword (Strike) [EXTRA]", strikePreview.weaponName)

        // Profile 2: Power Sword (Sweep) -> A5, WS2+, S6, AP-2, D2, Sustained Hits 1
        val caedoSweep = caedo.copy(powerSwordProfile = com.example.model.PowerSwordProfile.SWEEP)
        assertEquals(5, TacticalRules.attacksCount(caedoSweep, WeaponMode.EXTRA_MELEE))
        assertEquals(2, TacticalRules.computeHitRollNeeded(caedoSweep, WeaponMode.EXTRA_MELEE, CoverTag.OPEN, isMelee = true))
        assertEquals(6, TacticalRules.weaponStrength(caedoSweep, WeaponMode.EXTRA_MELEE, isMeleeOverride = true))
        assertEquals(2, TacticalRules.weaponAp(caedoSweep, WeaponMode.EXTRA_MELEE, isMeleeOverride = true))
        assertEquals(1, TacticalRules.weaponSustainedHits(caedoSweep, WeaponMode.EXTRA_MELEE, isMelee = true))
        assertFalse(TacticalRules.weaponDevastatingWounds(caedoSweep, WeaponMode.EXTRA_MELEE))
        val sweepPreview = TacticalRules.canTarget(caedoSweep, enemyTermi, WeaponMode.EXTRA_MELEE, map, listOf(caedoSweep, enemyTermi))!!
        assertEquals("Power Sword (Sweep) [EXTRA]", sweepPreview.weaponName)
        assertEquals(1, sweepPreview.sustainedHits)
        assertFalse(sweepPreview.devastatingWounds)

        // Rule A: Using EXTRA_MELEE first allows MAIN Melee afterwards, and blocks a second EXTRA_MELEE
        assertTrue(TacticalRules.canUseMode(caedo, WeaponMode.EXTRA_MELEE, allUnits))
        assertTrue(TacticalRules.canUseMode(caedo, WeaponMode.MAIN, allUnits))
        val afterExtra = TacticalRules.resolveAttack(caedo, enemyTermi, allUnits, WeaponMode.EXTRA_MELEE, map, Random(11))
        assertTrue(afterExtra.updatedAttacker.hasUsedExtraMelee)
        assertFalse(afterExtra.updatedAttacker.hasFought)
        assertFalse(TacticalRules.canUseMode(afterExtra.updatedAttacker, WeaponMode.EXTRA_MELEE, allUnits))
        assertTrue(TacticalRules.canUseMode(afterExtra.updatedAttacker, WeaponMode.MAIN, allUnits))

        val nextTarget = afterExtra.updatedTargets.firstOrNull { it.uid == enemyTermi.uid } ?: enemyTermi
        val afterMainToo = TacticalRules.resolveAttack(
            afterExtra.updatedAttacker,
            nextTarget,
            listOf(afterExtra.updatedAttacker, nextTarget),
            WeaponMode.MAIN,
            map,
            Random(12)
        )
        assertTrue(afterMainToo.updatedAttacker.hasFought)
        assertFalse(TacticalRules.canUseMode(afterMainToo.updatedAttacker, WeaponMode.MAIN, allUnits))

        // Rule B: Using MAIN Melee first immediately locks EXTRA_MELEE
        val mainFirst = TacticalRules.resolveAttack(caedo, enemyTermi, allUnits, WeaponMode.MAIN, map, Random(13))
        assertTrue(mainFirst.updatedAttacker.hasFought)
        assertFalse(mainFirst.updatedAttacker.hasUsedExtraMelee)
        assertFalse(TacticalRules.canUseMode(mainFirst.updatedAttacker, WeaponMode.EXTRA_MELEE, allUnits))

        // AI chooses EXTRA_MELEE before MAIN for Malum Caedo in melee
        val aiDecision = AiController.decideNextAction(Faction.MARINES, allUnits, map)
        assertTrue("Expected AI Attack decision, got $aiDecision", aiDecision is AiDecision.Attack)
        assertEquals(WeaponMode.EXTRA_MELEE, (aiDecision as AiDecision.Attack).mode)
    }

    @Test
    fun devastatingWoundsBypassesInvulnerableSaveOnCriticalWoundSix() {
        val map = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val caedoTpl = DefaultCatalog.defaultTemplates.first { it.id == "malum_caedo" }
        val termiTpl = DefaultCatalog.defaultTemplates.first { it.id == "terminators" }
        val caedo = BattleUnit(
            uid = "mc_dw",
            template = caedoTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = caedoTpl.maxTotalWounds,
            maxTotalWounds = caedoTpl.maxTotalWounds,
            moveCmLeft = caedoTpl.moveCm.toFloat(),
            powerSwordProfile = com.example.model.PowerSwordProfile.STRIKE
        )
        val enemy = BattleUnit(
            uid = "et_dw",
            template = termiTpl,
            faction = Faction.BLACK_LEGION,
            x = 6,
            y = 5,
            facing = Facing.WEST,
            totalWounds = termiTpl.maxTotalWounds,
            maxTotalWounds = termiTpl.maxTotalWounds,
            moveCmLeft = termiTpl.moveCm.toFloat()
        )
        // Search deterministic seeds until we hit a seed that rolls at least one wound 6 (Devastating Wounds)
        var foundDevastating = false
        for (seed in 1..200) {
            val out = TacticalRules.resolveAttack(caedo, enemy, listOf(caedo, enemy), WeaponMode.EXTRA_MELEE, map, Random(seed))
            val hasDevLog = out.logEntries.any { entry -> entry.steps.any { it.note.contains("DEVASTATING WOUNDS") } }
            if (hasDevLog) {
                foundDevastating = true
                assertTrue(out.totalDamageDealt >= 3)
                assertTrue(out.floatingTexts.any { it.second.first.contains("DEV WOUNDS") })
                break
            }
        }
        assertTrue("Expected at least one Devastating Wounds trigger across seeds", foundDevastating)
    }

    @Test
    fun rtdbBattleCodecRoundTripPreservesLateTurnFieldsAndClearsRemoteLocks() {
        val caedoTpl = DefaultCatalog.defaultTemplates.first { it.id == "malum_caedo" }
        val gauntsTpl = DefaultCatalog.defaultTemplates.first { it.id == "hormagaunts" }
        val caedo = BattleUnit(
            uid = "p2_caedo",
            template = caedoTpl,
            faction = Faction.MARINES,
            x = 4,
            y = 5,
            facing = Facing.EAST,
            totalWounds = 5,
            maxTotalWounds = caedoTpl.maxTotalWounds,
            moveCmLeft = 10f,
            ownerPlayerId = "p2",
            ownerPlayerName = "Friend",
            hasUsedExtraMelee = true,
            powerSwordProfile = com.example.model.PowerSwordProfile.SWEEP,
            wrathNextTurnMoveBonusCm = 4,
            wrathChargeBonusDice = 1,
            attackedCountThisEnemyTurn = 2,
            wasChargedByEnemy = true
        )
        val enemy = BattleUnit(
            uid = "ai_gaunts",
            template = gauntsTpl,
            faction = Faction.XENOS,
            x = 5,
            y = 5,
            facing = Facing.WEST,
            totalWounds = 6,
            maxTotalWounds = gauntsTpl.maxTotalWounds,
            moveCmLeft = 0f,
            ownerPlayerId = "AI",
            ownerPlayerName = "AI Command"
        )
        val p1 = com.example.model.CoopPlayer("p1", "Host", Faction.MARINES, com.example.model.CoopSlotMode.HOST, connectedClient = true)
        val p2 = com.example.model.CoopPlayer("p2", "Friend", Faction.MARINES, com.example.model.CoopSlotMode.LAN_CLIENT, connectedClient = true)
        val preview = com.example.model.TargetPreview(
            targetUid = enemy.uid,
            targetName = gauntsTpl.name,
            hitChance = 83,
            hitRollNeeded = 2,
            woundRollNeeded = 3,
            saveRollNeeded = 6,
            usingInvuln = false,
            isMelee = true,
            weaponStrength = 6,
            weaponAp = 2,
            targetToughness = 3,
            expectedTotalDamage = 4,
            attacksCount = 4,
            coverTag = com.example.model.CoverTag.OPEN,
            weaponMode = WeaponMode.EXTRA_MELEE,
            weaponName = "Power Sword",
            devastatingWounds = true,
            inRange = true,
            hasLos = true
        )
        val templates = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val hostState = com.example.viewmodel.BattleUiState(
            active = true,
            round = 4,
            activeFaction = Faction.MARINES,
            playerFaction = Faction.MARINES,
            enemyFaction = Faction.XENOS,
            map = com.example.model.SectorMap(42L, MapGenerator.generateSectorMap(42L)),
            units = listOf(caedo, enemy),
            selectedUnitUid = caedo.uid,
            weaponMode = WeaponMode.EXTRA_MELEE,
            targetPreview = preview,
            isAnimating = true,
            isAiThinking = true,
            isCoopMode = true,
            coopTurnOrder = listOf(p1, p2),
            coopTurnIndex = 1,
            activeCoopPlayerId = "p2",
            activeCoopPlayerName = "Friend",
            localControlledPlayerId = "p1",
            syncRevision = 19L
        )

        val serialized = com.example.data.RtdbBattleCodec.serializeBattleToNativeMap(
            state = hostState,
            templates = templates,
            includeTemplates = true
        )
        val restored = com.example.data.RtdbBattleCodec.applyBattleMapToState(
            battleMap = serialized,
            current = com.example.viewmodel.BattleUiState(localControlledPlayerId = "p2"),
            fallbackTemplates = templates
        )
        assertNotNull(restored)
        restored!!

        // Remote snapshot MUST never inherit isAnimating=true or human isAiThinking=true
        assertFalse(restored.isAnimating)
        assertFalse(restored.isAiThinking)
        assertEquals(19L, restored.syncRevision)
        assertEquals(4, restored.round)
        assertEquals("p2", restored.activeCoopPlayerId)
        assertEquals(WeaponMode.EXTRA_MELEE, restored.weaponMode)
        assertTrue(restored.targetPreview?.devastatingWounds == true)

        val restoredCaedo = restored.units.first { it.uid == caedo.uid }
        assertTrue(restoredCaedo.hasUsedExtraMelee)
        assertEquals(com.example.model.PowerSwordProfile.SWEEP, restoredCaedo.powerSwordProfile)
        assertEquals(4, restoredCaedo.wrathNextTurnMoveBonusCm)
        assertEquals(1, restoredCaedo.wrathChargeBonusDice)
        assertEquals(2, restoredCaedo.attackedCountThisEnemyTurn)
        assertTrue(restoredCaedo.wasChargedByEnemy)
    }

    @Test
    fun rtdbBattleCodecAsListSafeHandlesNumericKeyedMaps() {
        val numericMap = mapOf("10" to "ten", "2" to "two", "0" to "zero", "1" to "one")
        val ordered = com.example.data.RtdbBattleCodec.asListSafe(numericMap)
        assertEquals(listOf("zero", "one", "two", "ten"), ordered)
        assertEquals(emptyList<Any?>(), com.example.data.RtdbBattleCodec.asListSafe(null))
    }

    @Test
    fun rtdbEndpointResolverRejectsBareHostAndGeneratesRegionCandidates() {
        assertFalse(com.example.data.RtdbEndpointResolver.isCompleteRtdbUrl(""))
        assertFalse(com.example.data.RtdbEndpointResolver.isCompleteRtdbUrl("https://firebasedatabase.app"))
        assertFalse(com.example.data.RtdbEndpointResolver.isCompleteRtdbUrl("https://firebaseio.com"))
        assertFalse(com.example.data.RtdbEndpointResolver.isCompleteRtdbUrl("http://gen-lang-client-0593646563-default-rtdb.firebaseio.com"))

        assertTrue(
            com.example.data.RtdbEndpointResolver.isCompleteRtdbUrl(
                "https://gen-lang-client-0593646563-default-rtdb.asia-southeast1.firebasedatabase.app/"
            )
        )
        assertTrue(
            com.example.data.RtdbEndpointResolver.isCompleteRtdbUrl(
                "https://gen-lang-client-0593646563-default-rtdb.firebaseio.com"
            )
        )

        val candidates = com.example.data.RtdbEndpointResolver.defaultRegionCandidates("gen-lang-client-0593646563")
        assertTrue(candidates.contains("https://gen-lang-client-0593646563-default-rtdb.asia-southeast1.firebasedatabase.app"))
        assertTrue(candidates.contains("https://gen-lang-client-0593646563-default-rtdb.firebaseio.com"))
        assertTrue(candidates.contains("https://gen-lang-client-0593646563-default-rtdb.europe-west1.firebasedatabase.app"))
    }

    @Test
    fun chaosSpawnCatalogRosterMeshAndSerialization() {
        val spawnTpl = DefaultCatalog.defaultTemplates.first { it.id == "chaos_spawn" }
        assertEquals(Faction.BLACK_LEGION, spawnTpl.faction)
        assertEquals(UnitArchetype.CHAOS_SPAWN, spawnTpl.archetype)
        assertEquals(50, spawnTpl.baseDiameterMm)
        assertEquals(5, spawnTpl.feelNoPainTarget)
        assertEquals(0, spawnTpl.skillCooldown)
        assertEquals(5, spawnTpl.strength)
        assertEquals(1, spawnTpl.armorPen)
        assertTrue(DefaultCatalog.defaultBlackLegionRoster().any { it.templateId == "chaos_spawn" })

        val mesh = UnitMeshSculptor3D.build(UnitArchetype.CHAOS_SPAWN)
        assertTrue("Expected sculpted Chaos Spawn mesh vertices", mesh.vertexCount > 500)
        assertEquals(0, mesh.data.size % 10)
        assertTrue(mesh.data.all { it.isFinite() })

        val glbMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.CHAOS_SPAWN, "")
        assertTrue("chaos_spawn.glb should load > 100000 vertices (got ${glbMesh.vertexCount})", glbMesh.vertexCount > 100_000)
        assertNotNull("chaos_spawn.glb texture should be embedded", glbMesh.textureBytes)
        assertNotNull("chaos_spawn.glb UV coords should be present", glbMesh.texCoords)
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var bodySumX = 0.0
        var bodyCount = 0
        var idx = 0
        while (idx < glbMesh.data.size) {
            val x = glbMesh.data[idx]
            val y = glbMesh.data[idx + 1]
            val z = glbMesh.data[idx + 2]
            assertTrue(x.isFinite() && y.isFinite() && z.isFinite())
            if (y < minY) minY = y
            if (y > maxY) maxY = y
            if (y in 0.15f..0.60f) {
                bodySumX += x
                bodyCount++
            }
            idx += 10
        }
        assertEquals(0f, minY, 0.005f)
        assertEquals(0.92f, maxY - minY, 0.02f)
        assertTrue("chaos_spawn.glb torso/claws should lean forward along +X", bodyCount > 0 && (bodySumX / bodyCount) > 0.04)

        val spawnUnit = BattleUnit(
            uid = "cs_ser",
            template = spawnTpl,
            faction = Faction.BLACK_LEGION,
            x = 4,
            y = 6,
            facing = Facing.EAST,
            totalWounds = spawnTpl.maxTotalWounds,
            maxTotalWounds = spawnTpl.maxTotalWounds,
            moveCmLeft = spawnTpl.moveCm.toFloat(),
            chaosSpawnBuffStacks = 2,
            chaosSpawnStackEarnedThisTurn = true
        )
        assertTrue(TacticalRules.hasDarkPactPassive(spawnUnit))

        val templatesById = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val hostState = com.example.viewmodel.BattleUiState(
            active = true,
            round = 2,
            activeFaction = Faction.BLACK_LEGION,
            playerFaction = Faction.BLACK_LEGION,
            enemyFaction = Faction.MARINES,
            map = com.example.model.SectorMap(42L, MapGenerator.generateSectorMap(42L)),
            units = listOf(spawnUnit)
        )
        val nativeMap = com.example.data.RtdbBattleCodec.serializeBattleToNativeMap(hostState, templatesById, includeTemplates = true)
        val restoredState = com.example.data.RtdbBattleCodec.applyBattleMapToState(
            battleMap = nativeMap,
            current = com.example.viewmodel.BattleUiState(),
            fallbackTemplates = templatesById
        )!!
        val restored = restoredState.units.first { it.uid == spawnUnit.uid }
        assertEquals(2, restored.chaosSpawnBuffStacks)
        assertTrue(restored.chaosSpawnStackEarnedThisTurn)
        assertEquals(7, restored.effectiveMainStrength)
        assertEquals(3, restored.effectiveMainArmorPen)
    }

    @Test
    fun chaosSpawnDarkPactAndAutoMutationStackOnBeingAttacked() {
        val spawnTpl = DefaultCatalog.defaultTemplates.first { it.id == "chaos_spawn" }
        val marineTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val map = Array(14) { Array(16) { TerrainType.OPEN } }

        val spawn = BattleUnit(
            uid = "cs1",
            template = spawnTpl,
            faction = Faction.BLACK_LEGION,
            x = 5,
            y = 6,
            facing = Facing.EAST,
            totalWounds = spawnTpl.maxTotalWounds,
            maxTotalWounds = spawnTpl.maxTotalWounds,
            moveCmLeft = spawnTpl.moveCm.toFloat()
        )
        val enemy = BattleUnit(
            uid = "m1",
            template = marineTpl,
            faction = Faction.MARINES,
            x = 6,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 15f
        )

        // Auto skill only — manual SKILL button mode is disabled
        assertFalse(TacticalRules.canUseMode(spawn, WeaponMode.SKILL, listOf(spawn, enemy)))
        assertEquals(5, spawn.effectiveMainStrength)
        assertEquals(1, spawn.effectiveMainArmorPen)

        // Dark Pacts (Lethal Hits / Sustained Hits 1) work on Chaos Spawn
        val lethalPreview = TacticalRules.canTarget(
            attacker = spawn,
            defender = enemy,
            mode = WeaponMode.MAIN,
            map = map,
            allUnits = listOf(spawn, enemy),
            darkPactChoice = com.example.model.DarkPactChoice.LETHAL_HITS
        )!!
        assertEquals(com.example.model.DarkPactChoice.LETHAL_HITS, lethalPreview.darkPactChoice)

        val sustainedOutcome = TacticalRules.resolveAttack(
            attacker = spawn,
            primaryTarget = enemy,
            allUnits = listOf(spawn, enemy),
            mode = WeaponMode.MAIN,
            map = map,
            rng = Random(42),
            darkPactChoice = com.example.model.DarkPactChoice.SUSTAINED_HITS_1
        )
        assertTrue(sustainedOutcome.logEntries.any { entry ->
            entry.steps.any { it.phaseName == "DARK PACT" }
        })

        // Low-roll RNG so attacking Intercessors does not kill Chaos Spawn (wounds/saves mostly fail or survive)
        val alwaysOneRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = 1
        }

        // 1. Enemy attacks Chaos Spawn -> Chaos Spawn survives and automatically gains Stack 1/2 (+1S, AP-1)
        val firstAttackOutcome = TacticalRules.resolveAttack(
            attacker = enemy,
            primaryTarget = spawn,
            allUnits = listOf(enemy, spawn),
            mode = WeaponMode.MAIN,
            map = map,
            rng = alwaysOneRng
        )
        val spawnAfterFirstHit = firstAttackOutcome.updatedTargets.first { it.uid == spawn.uid }
        assertTrue(spawnAfterFirstHit.isAlive)
        assertEquals(1, spawnAfterFirstHit.chaosSpawnBuffStacks)
        assertTrue(spawnAfterFirstHit.chaosSpawnStackEarnedThisTurn)
        assertEquals(6, spawnAfterFirstHit.effectiveMainStrength)
        assertEquals(2, spawnAfterFirstHit.effectiveMainArmorPen)
        val boostedPreview = TacticalRules.canTarget(
            spawnAfterFirstHit,
            enemy,
            WeaponMode.MAIN,
            map,
            listOf(spawnAfterFirstHit, enemy)
        )!!
        assertEquals(6, boostedPreview.weaponStrength)
        assertEquals(2, boostedPreview.weaponAp)

        // 2. Second attack against Chaos Spawn in the SAME turn must NOT grant another stack
        val secondAttackSameTurn = TacticalRules.resolveAttack(
            attacker = enemy.copy(hasShot = false, hasFought = false),
            primaryTarget = spawnAfterFirstHit,
            allUnits = listOf(enemy, spawnAfterFirstHit),
            mode = WeaponMode.MAIN,
            map = map,
            rng = alwaysOneRng
        )
        val spawnSameTurn = secondAttackSameTurn.updatedTargets.first { it.uid == spawn.uid }
        assertEquals(1, spawnSameTurn.chaosSpawnBuffStacks)

        // 3. Next turn reset allows melee counter-attack to trigger Stack 2/2 (S7, AP-3)
        val spawnNextTurn = spawnSameTurn.copy(chaosSpawnStackEarnedThisTurn = false)
        val counterOutcome = TacticalRules.resolveMeleeCounterAttack(
            counterAttacker = enemy,
            target = spawnNextTurn,
            map = map,
            rng = alwaysOneRng,
            allUnits = listOf(enemy, spawnNextTurn)
        )!!
        val spawnAfterSecondTurn = counterOutcome.updatedAttacker
        assertEquals(2, spawnAfterSecondTurn.chaosSpawnBuffStacks)
        assertTrue(spawnAfterSecondTurn.chaosSpawnStackEarnedThisTurn)
        assertEquals(7, spawnAfterSecondTurn.effectiveMainStrength)
        assertEquals(3, spawnAfterSecondTurn.effectiveMainArmorPen)

        // 4. Third turn attack caps stacks at 2
        val spawnTurn3 = spawnAfterSecondTurn.copy(chaosSpawnStackEarnedThisTurn = false)
        val thirdTurnOutcome = TacticalRules.resolveAttack(
            attacker = enemy.copy(hasShot = false, hasFought = false),
            primaryTarget = spawnTurn3,
            allUnits = listOf(enemy, spawnTurn3),
            mode = WeaponMode.MAIN,
            map = map,
            rng = alwaysOneRng
        )
        val spawnCapped = thirdTurnOutcome.updatedTargets.first { it.uid == spawn.uid }
        assertEquals(2, spawnCapped.chaosSpawnBuffStacks)
        assertEquals(7, spawnCapped.effectiveMainStrength)
        assertEquals(3, spawnCapped.effectiveMainArmorPen)
    }

    @Test
    fun chaosSpawnMaxTwoUnitsLimitValidation() {
        val validTwo = com.example.viewmodel.SetupUiState(
            playerFaction = Faction.BLACK_LEGION,
            enemyFaction = Faction.MARINES,
            p1Roster = listOf(
                RosterSlot("s1", "chaos_spawn"),
                RosterSlot("s2", "chaos_spawn")
            ),
            p3Roster = listOf(RosterSlot("m1", "intercessors")),
            pointLimit = 1000
        )
        assertNull(validTwo.validationWarning)
        assertTrue(validTwo.canDeploy)

        val invalidThreeTeam1 = validTwo.copy(
            p1Roster = listOf(
                RosterSlot("s1", "chaos_spawn"),
                RosterSlot("s2", "chaos_spawn"),
                RosterSlot("s3", "chaos_spawn")
            )
        )
        assertEquals("Team 1 can have at most 2 Chaos Spawn units.", invalidThreeTeam1.validationWarning)
        assertFalse(invalidThreeTeam1.canDeploy)

        val invalidThreeSplitP1P2 = validTwo.copy(
            p2Enabled = true,
            p1Roster = listOf(
                RosterSlot("s1", "chaos_spawn"),
                RosterSlot("s2", "chaos_spawn")
            ),
            p2Roster = listOf(RosterSlot("s3", "chaos_spawn"))
        )
        assertEquals("Team 1 can have at most 2 Chaos Spawn units.", invalidThreeSplitP1P2.validationWarning)
        assertFalse(invalidThreeSplitP1P2.canDeploy)

        val invalidThreeTeam2 = com.example.viewmodel.SetupUiState(
            playerFaction = Faction.MARINES,
            enemyFaction = Faction.BLACK_LEGION,
            p1Roster = listOf(RosterSlot("m1", "intercessors")),
            p3Roster = listOf(
                RosterSlot("s1", "chaos_spawn"),
                RosterSlot("s2", "chaos_spawn"),
                RosterSlot("s3", "chaos_spawn")
            ),
            pointLimit = 1000
        )
        assertEquals("Team 2 can have at most 2 Chaos Spawn units.", invalidThreeTeam2.validationWarning)
        assertFalse(invalidThreeTeam2.canDeploy)
    }

    @Test
    fun redemptorDreadnoughtLoadoutDutyEternalAndBigGunsNeverTire() {
        val dreadTpl = DefaultCatalog.defaultTemplates.first { it.id == "dreadnought" }
        val gauntsTpl = DefaultCatalog.defaultTemplates.first { it.id == "hormagaunts" }
        val map = Array(14) { Array(16) { TerrainType.OPEN } }

        // 1. Verify full Redemptor Dreadnought weapons & tags
        assertEquals("Heavy Onslaught Gatling Cannon", dreadTpl.mainWeaponName)
        assertEquals(12, dreadTpl.attacksPerModel)
        assertEquals(6, dreadTpl.strength)
        assertEquals(1, dreadTpl.armorPen)
        assertEquals(1, dreadTpl.damage)
        assertTrue(dreadTpl.mainDevastatingWounds)
        assertEquals(2, dreadTpl.mainSustainedHits)

        assertEquals("Onslaught Gatling Cannon", dreadTpl.pistolWeaponName)
        assertEquals(8, dreadTpl.pistolAttacks)
        assertEquals(5, dreadTpl.pistolStrength)
        assertEquals(1, dreadTpl.pistolArmorPen)
        assertEquals(1, dreadTpl.pistolDamage)
        assertTrue(dreadTpl.pistolDevastatingWounds)

        assertEquals("Icarus Rocket Pod", dreadTpl.auxRangedProfile?.name)
        assertEquals(3, dreadTpl.auxRangedProfile?.attacksPerModel)
        assertEquals(4, dreadTpl.auxRangedProfile?.antiFly)

        assertEquals("Fragstorm Grenade Launchers", dreadTpl.auxRangedProfile2?.name)
        assertEquals(4, dreadTpl.auxRangedProfile2?.attacksPerModel)
        assertEquals(4, dreadTpl.auxRangedProfile2?.strength)

        assertEquals("Redemptor Fist", dreadTpl.meleeWeaponName)
        assertEquals(5, dreadTpl.meleeAttacks)
        assertEquals(12, dreadTpl.meleeStrength)
        assertEquals(3, dreadTpl.meleeArmorPen)
        assertEquals(5, dreadTpl.meleeDamage)

        val redemptorMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.DREADNOUGHT)
        assertTrue("Redemptor GLB mesh should load > 50000 vertices", redemptorMesh.vertexCount > 50000)
        assertNotNull("Redemptor GLB texture should be present", redemptorMesh.textureBytes)
        assertNotNull("Redemptor GLB UV coords should be present", redemptorMesh.texCoords)
        assertEquals(1f, redemptorMesh.data[6], 0.001f)
        assertEquals(1f, redemptorMesh.data[7], 0.001f)
        assertEquals(1f, redemptorMesh.data[8], 0.001f)
        assertEquals(1f, redemptorMesh.data[9], 0.001f)
        for (v in redemptorMesh.data) {
            assertFalse(v.isNaN())
            assertFalse(v.isInfinite())
        }

        val dread = BattleUnit(
            uid = "d1",
            template = dreadTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 6,
            facing = Facing.EAST,
            totalWounds = dreadTpl.maxTotalWounds,
            maxTotalWounds = dreadTpl.maxTotalWounds,
            moveCmLeft = dreadTpl.moveCm.toFloat()
        )
        assertFalse("Duty Eternal is auto passive, not manual SKILL", TacticalRules.canUseMode(dread, WeaponMode.SKILL))

        // 2. Verify Duty Eternal: incoming S > T10 suffers -1 to Wound (needed + 1); S <= 10 unchanged; old -1 damage removed
        val highStrengthAttacker = BattleUnit(
            uid = "atk_s12",
            template = gauntsTpl.copy(squadSize = 1, strength = 12, damage = 5, armorPen = 6, attacksPerModel = 1, ballisticSkill = 2, range = 8),
            faction = Faction.XENOS,
            x = 6,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 15f
        )
        val equalStrengthAttacker = highStrengthAttacker.copy(
            uid = "atk_s10",
            template = highStrengthAttacker.template.copy(strength = 10)
        )
        assertEquals(4, TacticalRules.computeWoundRollNeeded(highStrengthAttacker, dread, WeaponMode.MAIN, CoverTag.OPEN)) // S12 > T10 normally 3+, Duty Eternal -> 4+
        assertEquals(4, TacticalRules.computeWoundRollNeeded(equalStrengthAttacker, dread, WeaponMode.MAIN, CoverTag.OPEN)) // S10 == T10 -> still 4+

        // Hit 4, Wound 4 (needs 4+ with Duty Eternal), Save 7+ auto-fail -> deals full 5 damage (no -1 damage reduction!)
        val detRng = object : Random() {
            private val seq = intArrayOf(4, 4)
            private var i = 0
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = seq[i++ % seq.size]
        }
        val dutyOut = TacticalRules.resolveAttack(highStrengthAttacker, dread, listOf(highStrengthAttacker, dread), WeaponMode.MAIN, map, rng = detRng)
        assertEquals(5, dutyOut.totalDamageDealt)
        assertEquals(7, dutyOut.updatedTargets.first().totalWounds)
        assertTrue(dutyOut.logEntries.first().steps.any { it.phaseName == "WOUND" && it.note.contains("DUTY ETERNAL") })

        // 3. Verify Big Guns Never Tire & firing ALL ranged weapons + Melee in one turn even while engaged
        val engagedEnemy = BattleUnit(
            uid = "e_adj",
            template = gauntsTpl.copy(woundsPerModel = 20, squadSize = 1, toughness = 5, save = 4),
            faction = Faction.XENOS,
            x = 3,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 20,
            maxTotalWounds = 20,
            moveCmLeft = 15f
        )
        val allEngaged = listOf(dread, engagedEnemy)
        assertTrue(TacticalRules.canUseMode(dread, WeaponMode.MAIN, allEngaged))
        assertTrue(TacticalRules.canUseMode(dread, WeaponMode.PISTOL, allEngaged))
        assertTrue(TacticalRules.canUseMode(dread, WeaponMode.AUX_RANGED, allEngaged))
        assertTrue(TacticalRules.canUseMode(dread, WeaponMode.AUX_RANGED_2, allEngaged))
        assertTrue(TacticalRules.canUseMode(dread, WeaponMode.MELEE, allEngaged))

        // Big Guns Never Tire applies -1 to Hit (BS 3+ -> 4+) when engaged in melee
        val engagedMainPreview = TacticalRules.canTarget(dread, engagedEnemy, WeaponMode.MAIN, map, allEngaged)!!
        assertFalse(engagedMainPreview.isMelee)
        assertEquals(4, engagedMainPreview.hitRollNeeded)

        val step1 = TacticalRules.resolveAttack(dread, engagedEnemy, allEngaged, WeaponMode.MAIN, map, Random(1)).updatedAttacker
        assertTrue(step1.hasFiredMain)
        assertFalse(step1.hasShot) // Still has Onslaught, Icarus, Fragstorm unfired!
        assertTrue(step1.canShoot)
        assertFalse(TacticalRules.canUseMode(step1, WeaponMode.MAIN, allEngaged))
        assertTrue(TacticalRules.canUseMode(step1, WeaponMode.PISTOL, allEngaged))

        val step2 = TacticalRules.resolveAttack(step1, engagedEnemy, listOf(step1, engagedEnemy), WeaponMode.PISTOL, map, Random(2)).updatedAttacker
        assertTrue(step2.hasFiredPistol)
        assertFalse(step2.hasShot)
        assertTrue(TacticalRules.canUseMode(step2, WeaponMode.AUX_RANGED, listOf(step2, engagedEnemy)))

        val step3 = TacticalRules.resolveAttack(step2, engagedEnemy, listOf(step2, engagedEnemy), WeaponMode.AUX_RANGED, map, Random(3)).updatedAttacker
        assertTrue(step3.hasFiredAux)
        assertFalse(step3.hasShot)
        assertTrue(TacticalRules.canUseMode(step3, WeaponMode.AUX_RANGED_2, listOf(step3, engagedEnemy)))

        val step4 = TacticalRules.resolveAttack(step3, engagedEnemy, listOf(step3, engagedEnemy), WeaponMode.AUX_RANGED_2, map, Random(4)).updatedAttacker
        assertTrue(step4.hasFiredAux2)
        assertTrue(step4.hasShot) // All 4 guns fired!
        assertFalse(step4.canShoot)
        assertTrue("Can still fight with Redemptor Fist after firing all guns", TacticalRules.canUseMode(step4, WeaponMode.MELEE, listOf(step4, engagedEnemy)))

        val step5 = TacticalRules.resolveAttack(step4, engagedEnemy, listOf(step4, engagedEnemy), WeaponMode.MELEE, map, Random(5)).updatedAttacker
        assertTrue(step5.hasFought)
        assertFalse(TacticalRules.canUseMode(step5, WeaponMode.MELEE, listOf(step5, engagedEnemy)))
    }

    @Test
    fun possessedCatalogMeshDarkPactUnholyBloodshedAndSerialization() {
        val possessedTpl = DefaultCatalog.defaultTemplates.first { it.id == "possessed" }
        assertEquals(Faction.BLACK_LEGION, possessedTpl.faction)
        assertEquals(UnitArchetype.POSSESSED, possessedTpl.archetype)
        assertEquals(40, possessedTpl.baseDiameterMm)
        assertEquals(5, possessedTpl.squadSize)
        assertEquals(3, possessedTpl.woundsPerModel)
        assertEquals(6, possessedTpl.toughness)
        assertEquals(3, possessedTpl.save)
        assertEquals(5, possessedTpl.invulnSave)
        assertEquals(23, possessedTpl.moveCm)
        assertEquals(5, possessedTpl.strength)
        assertEquals(1, possessedTpl.armorPen)
        assertEquals(2, possessedTpl.damage)
        assertEquals(4, possessedTpl.attacksPerModel)
        assertEquals(0, possessedTpl.skillCooldown)
        assertTrue(possessedTpl.skillName.contains("Unholy Bloodshed"))
        assertTrue(DefaultCatalog.defaultBlackLegionRoster().any { it.templateId == "possessed" })

        val mesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.POSSESSED, "")
        assertTrue("Possessed.glb should load > 100000 vertices (was ${mesh.vertexCount})", mesh.vertexCount > 100_000)
        assertNotNull("Possessed.glb texture should be present", mesh.textureBytes)
        assertNotNull("Possessed.glb UV coords should be present", mesh.texCoords)
        assertTrue(mesh.data.all { it.isFinite() })

        val map = Array(14) { Array(16) { TerrainType.OPEN } }
        val possessed = BattleUnit(
            uid = "pos1",
            template = possessedTpl,
            faction = Faction.BLACK_LEGION,
            x = 5,
            y = 6,
            facing = Facing.EAST,
            totalWounds = possessedTpl.maxTotalWounds,
            maxTotalWounds = possessedTpl.maxTotalWounds,
            moveCmLeft = possessedTpl.moveCm.toFloat()
        )
        val armoredTargetTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }.copy(
            save = 2,
            invulnSave = 2,
            woundsPerModel = 10,
            squadSize = 1
        )
        val armoredTarget = BattleUnit(
            uid = "arm1",
            template = armoredTargetTpl,
            faction = Faction.MARINES,
            x = 6,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 15f
        )

        assertTrue(TacticalRules.hasDarkPactPassive(possessed))
        assertFalse("Unholy Bloodshed is auto-passive, no manual SKILL mode", TacticalRules.canUseMode(possessed, WeaponMode.SKILL, listOf(possessed, armoredTarget)))

        // Without Dark Pact -> no Devastating Wounds
        val noPactPreview = TacticalRules.canTarget(
            possessed,
            armoredTarget,
            WeaponMode.MAIN,
            map,
            listOf(possessed, armoredTarget),
            com.example.model.DarkPactChoice.NONE
        )!!
        assertFalse(noPactPreview.devastatingWounds)

        // With Dark Pact selected -> Unholy Bloodshed grants Devastating Wounds preview
        val pactPreview = TacticalRules.canTarget(
            possessed,
            armoredTarget,
            WeaponMode.MAIN,
            map,
            listOf(possessed, armoredTarget),
            com.example.model.DarkPactChoice.SUSTAINED_HITS_1
        )!!
        assertTrue(pactPreview.devastatingWounds)

        // With unholyBloodshedActive already triggered in this phase -> stays active even with DarkPactChoice.NONE
        val activePhasePreview = TacticalRules.canTarget(
            possessed.copy(unholyBloodshedActive = true),
            armoredTarget,
            WeaponMode.MAIN,
            map,
            listOf(possessed, armoredTarget),
            com.example.model.DarkPactChoice.NONE
        )!!
        assertTrue(activePhasePreview.devastatingWounds)

        // Resolve attack taking Dark Pact:
        // First 2 rolls: Dark Pact 2D6 = 6, 6 (pass Ld 6+). Remaining rolls: Hit 5, Wound 6 (Devastating Wound -> no save even vs 2++!)
        val devWoundRng = object : Random() {
            private var call = 0
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                call++
                return when (call) {
                    1, 2 -> 6 // Dark Pact 2D6
                    else -> if ((call - 3) % 2 == 0) 5 else 6 // Hit=5, Wound=6 (crit dev wound!)
                }
            }
        }
        val singleAtkPossessed = possessed.copy(
            template = possessedTpl.copy(squadSize = 1, attacksPerModel = 1),
            totalWounds = 3,
            maxTotalWounds = 3
        )
        val outcome = TacticalRules.resolveAttack(
            attacker = singleAtkPossessed,
            primaryTarget = armoredTarget,
            allUnits = listOf(singleAtkPossessed, armoredTarget),
            mode = WeaponMode.MAIN,
            map = map,
            rng = devWoundRng,
            darkPactChoice = com.example.model.DarkPactChoice.SUSTAINED_HITS_1
        )
        assertTrue(outcome.updatedAttacker.unholyBloodshedActive)
        assertEquals(2, outcome.totalDamageDealt) // 6 to wound bypassed 2++ invuln save!
        assertEquals(8, outcome.updatedTargets.first().totalWounds)
        assertTrue(outcome.floatingTexts.any { it.second.first.contains("UNHOLY BLOODSHED") })
        assertTrue(outcome.logEntries.first().steps.any { it.note.contains("DEVASTATING") })

        // Verify RTDB codec preserves unholyBloodshedActive
        val templatesById = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val battleState = com.example.viewmodel.BattleUiState(
            active = true,
            round = 2,
            activeFaction = Faction.BLACK_LEGION,
            playerFaction = Faction.BLACK_LEGION,
            enemyFaction = Faction.MARINES,
            map = com.example.model.SectorMap(7L, MapGenerator.generateSectorMap(7L)),
            units = listOf(outcome.updatedAttacker)
        )
        val nativeMap = com.example.data.RtdbBattleCodec.serializeBattleToNativeMap(battleState, templatesById, includeTemplates = true)
        val restoredRtdb = com.example.data.RtdbBattleCodec.applyBattleMapToState(
            battleMap = nativeMap,
            current = com.example.viewmodel.BattleUiState(),
            fallbackTemplates = templatesById
        )!!
        assertTrue(restoredRtdb.units.first().unholyBloodshedActive)

        // Verify AI picks Dark Pact automatically for Possessed (preferring Sustained Hits 1 into Devastating Wounds)
        val aiDecision = AiController.decideNextAction(
            aiFaction = Faction.BLACK_LEGION,
            units = listOf(possessed, armoredTarget),
            map = map
        )
        assertTrue(aiDecision is AiDecision.Attack)
        val aiAttack = aiDecision as AiDecision.Attack
        assertEquals(com.example.model.DarkPactChoice.SUSTAINED_HITS_1, aiAttack.darkPactChoice)
    }

    @Test
    fun possessedChampionCatalogMeshLeaderMaxTwoDarkPactRerollAndApBuff() {
        val champTpl = DefaultCatalog.defaultTemplates.first { it.id == "possessed_champion" }
        assertEquals(Faction.BLACK_LEGION, champTpl.faction)
        assertEquals(UnitArchetype.POSSESSED_CHAMPION, champTpl.archetype)
        assertEquals(com.example.model.UnitRoleCategory.CHARACTER, champTpl.category)
        assertFalse(champTpl.isHero)
        assertEquals(1, champTpl.squadSize)
        assertEquals(23, champTpl.moveCm) // M 9"
        assertEquals(6, champTpl.toughness)
        assertEquals(3, champTpl.save)
        assertEquals(5, champTpl.woundsPerModel)
        assertEquals(6, champTpl.leadership)
        assertEquals(1, champTpl.objectiveControl)
        assertEquals(5, champTpl.invulnSave)
        assertEquals(40, champTpl.baseDiameterMm)
        assertEquals(listOf("possessed"), champTpl.leadableIds)

        // Main weapon: Hideous mutations (A5 WS3+ S6 AP-1 D2 Sustained Hits 1)
        assertEquals("Hideous mutations", champTpl.mainWeaponName)
        assertEquals(5, champTpl.attacksPerModel)
        assertEquals(3, champTpl.weaponSkill)
        assertEquals(6, champTpl.strength)
        assertEquals(1, champTpl.armorPen)
        assertEquals(2, champTpl.damage)
        assertEquals(1, champTpl.mainSustainedHits)

        // Extra weapon: Astartes chainblade (A7 WS3+ S5 AP-1 D1 Extra Attacks + Sustained Hits 1)
        val chainblade = champTpl.auxRangedProfile!!
        assertEquals("Astartes chainblade", chainblade.name)
        assertEquals(1, chainblade.range)
        assertEquals(7, chainblade.attacksPerModel)
        assertEquals(3, chainblade.skill)
        assertEquals(5, chainblade.strength)
        assertEquals(1, chainblade.armorPen)
        assertEquals(1, chainblade.damage)
        assertEquals(1, chainblade.sustainedHits)

        // Verify Possessed_Champion.glb loads cleanly on JVM
        val mesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.POSSESSED_CHAMPION, "")
        assertTrue(
            "Possessed_Champion.glb should have high-poly mesh (>100000 verts), got ${mesh.vertexCount}",
            mesh.vertexCount > 100_000
        )
        assertNotNull("Possessed_Champion.glb texture should be embedded", mesh.textureBytes)
        assertNotNull("Possessed_Champion.glb UV coords should be present", mesh.texCoords)
        assertTrue(mesh.data.all { it.isFinite() })

        val map = Array(14) { Array(16) { TerrainType.OPEN } }
        val champ = BattleUnit(
            uid = "pc1",
            template = champTpl,
            faction = Faction.BLACK_LEGION,
            x = 5,
            y = 6,
            facing = Facing.EAST,
            totalWounds = champTpl.maxTotalWounds,
            maxTotalWounds = champTpl.maxTotalWounds,
            moveCmLeft = champTpl.moveCm.toFloat()
        )
        val possessedTpl = DefaultCatalog.defaultTemplates.first { it.id == "possessed" }
        val possessed = BattleUnit(
            uid = "pos1",
            template = possessedTpl,
            faction = Faction.BLACK_LEGION,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = possessedTpl.maxTotalWounds,
            maxTotalWounds = possessedTpl.maxTotalWounds,
            moveCmLeft = possessedTpl.moveCm.toFloat()
        )
        val legionariesTpl = DefaultCatalog.defaultTemplates.first { it.id == "legionaries" }
        val legionaries = BattleUnit(
            uid = "leg1",
            template = legionariesTpl,
            faction = Faction.BLACK_LEGION,
            x = 4,
            y = 6,
            facing = Facing.EAST,
            totalWounds = legionariesTpl.maxTotalWounds,
            maxTotalWounds = legionariesTpl.maxTotalWounds,
            moveCmLeft = legionariesTpl.moveCm.toFloat()
        )
        val guardsmenTpl = DefaultCatalog.defaultTemplates.first { it.id == "traitor_guardsmen" }
        val guardsmen = BattleUnit(
            uid = "tg1",
            template = guardsmenTpl,
            faction = Faction.BLACK_LEGION,
            x = 4,
            y = 5,
            facing = Facing.EAST,
            totalWounds = guardsmenTpl.maxTotalWounds,
            maxTotalWounds = guardsmenTpl.maxTotalWounds,
            moveCmLeft = guardsmenTpl.moveCm.toFloat()
        )

        // Leader restriction: ONLY Possessed
        assertTrue(TacticalRules.canLeadSquad(champ, possessed))
        assertFalse(TacticalRules.canLeadSquad(champ, legionaries))
        assertFalse(TacticalRules.canLeadSquad(champ, guardsmen))

        // Max 2 Possessed Champions per team
        val templatesById = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val twoChampSetup = com.example.viewmodel.SetupUiState(
            playerFaction = Faction.BLACK_LEGION,
            enemyFaction = Faction.MARINES,
            templates = templatesById,
            p1Roster = listOf(
                com.example.model.RosterSlot("s1", "possessed_champion"),
                com.example.model.RosterSlot("s2", "possessed_champion")
            ),
            p2Enabled = false,
            p3Roster = listOf(com.example.model.RosterSlot("e1", "intercessors")),
            p4Enabled = false
        )
        assertNull(twoChampSetup.validationWarning)
        val threeChampSetup = twoChampSetup.copy(
            p1Roster = twoChampSetup.p1Roster + com.example.model.RosterSlot("s3", "possessed_champion")
        )
        assertNotNull(threeChampSetup.validationWarning)
        assertTrue(threeChampSetup.validationWarning!!.contains("Possessed Champion"))

        // Auto-skill + Extra Melee availability
        assertTrue(TacticalRules.hasDarkPactPassive(champ))
        assertTrue(champ.hasExtraMelee)
        assertFalse("Possessed Champion skill is auto-passive (no manual SKILL mode)", TacticalRules.canUseMode(champ, WeaponMode.SKILL, listOf(champ, possessed)))

        val targetTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }.copy(
            woundsPerModel = 20,
            squadSize = 1,
            save = 3,
            invulnSave = null
        )
        val target = BattleUnit(
            uid = "m1",
            template = targetTpl,
            faction = Faction.MARINES,
            x = 6,
            y = 6,
            facing = Facing.WEST,
            totalWounds = 20,
            maxTotalWounds = 20,
            moveCmLeft = 15f
        )

        // Attack 1 (EXTRA_MELEE = Astartes chainblade):
        // Initial Dark Pact 2D6 = 1+1 = 2 (FAIL Ld 6+) -> auto 1x reroll = 4+4 = 8 (PASS!) -> grants AP-1 on ALL weapons!
        val rerollPassRng = object : Random() {
            private var call = 0
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                call++
                return when (call) {
                    1, 2 -> 1 // initial Dark Pact 2D6 = 2 (fail)
                    3, 4 -> 4 // reroll Dark Pact 2D6 = 8 (pass!)
                    else -> 4 // hits/wounds/saves = 4
                }
            }
        }
        val singleAttackerChamp = champ.copy(
            attachedLeaderUid = null,
            bodyguardUid = possessed.uid
        )
        val partnerPossessed = possessed.copy(
            attachedLeaderUid = champ.uid
        )
        val outcome1 = TacticalRules.resolveAttack(
            attacker = singleAttackerChamp,
            primaryTarget = target,
            allUnits = listOf(singleAttackerChamp, partnerPossessed, target),
            mode = WeaponMode.EXTRA_MELEE,
            map = map,
            rng = rerollPassRng,
            darkPactChoice = com.example.model.DarkPactChoice.LETHAL_HITS
        )
        val buffedChamp = outcome1.updatedAttacker
        assertTrue("Dark Pact fail should consume 1x reroll", buffedChamp.darkPactRerollUsed)
        assertTrue("Passed Dark Pact should grant AP-1 buff on all weapons", buffedChamp.darkPactApBuffActive)
        assertTrue("Extra melee alone must not lock main melee", !buffedChamp.hasFought)
        assertTrue("Extra melee should mark hasUsedExtraMelee", buffedChamp.hasUsedExtraMelee)
        // Attached Possessed partner also gets the AP-1 buff and Unholy Bloodshed + reroll flag
        val updatedPossessed = outcome1.updatedTargets.firstOrNull { it.uid == partnerPossessed.uid }
        assertNotNull(updatedPossessed)
        assertTrue(updatedPossessed!!.darkPactApBuffActive)
        assertTrue(updatedPossessed.darkPactRerollUsed)
        assertTrue(updatedPossessed.unholyBloodshedActive)

        // Verify AP improved from -1 to -2 on BOTH Astartes chainblade and Hideous mutations
        assertEquals(2, TacticalRules.weaponAp(buffedChamp, WeaponMode.EXTRA_MELEE))
        assertEquals(2, TacticalRules.weaponAp(buffedChamp, WeaponMode.MAIN))
        assertEquals(2, buffedChamp.effectiveMainArmorPen)

        // Verify reroll step + floating text logged
        val pactStep = outcome1.logEntries.flatMap { it.steps }.first { it.phaseName == "DARK PACT" }
        assertEquals(2, pactStep.rerolls.size)
        assertTrue(outcome1.floatingTexts.any { it.second.first.contains("PACT REROLL") })
        assertTrue(outcome1.floatingTexts.any { it.second.first.contains("AP-1 ALL WEAPONS") })

        // Subsequent attack in same turn where Dark Pact fails again -> must NOT reroll a second time
        val failNoSecondRerollRng = object : Random() {
            private var call = 0
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                call++
                return when (call) {
                    1, 2 -> 1 // Dark Pact 2D6 = 2 (fail)
                    3 -> 1 // D3 mortal wound = 1
                    else -> 4
                }
            }
        }
        val outcome2 = TacticalRules.resolveAttack(
            attacker = buffedChamp,
            primaryTarget = target,
            allUnits = listOf(buffedChamp, updatedPossessed, target),
            mode = WeaponMode.MAIN,
            map = map,
            rng = failNoSecondRerollRng,
            darkPactChoice = com.example.model.DarkPactChoice.SUSTAINED_HITS_1
        )
        val pactStep2 = outcome2.logEntries.flatMap { it.steps }.first { it.phaseName == "DARK PACT" }
        assertTrue("Second failed Dark Pact in same turn must not reroll", pactStep2.rerolls.isEmpty())
        assertEquals(4, outcome2.updatedAttacker.totalWounds) // 5W - 1 MW

        // Verify RTDB codec preserves darkPactApBuffActive & darkPactRerollUsed
        val battleState = com.example.viewmodel.BattleUiState(
            active = true,
            round = 2,
            activeFaction = Faction.BLACK_LEGION,
            playerFaction = Faction.BLACK_LEGION,
            enemyFaction = Faction.MARINES,
            map = com.example.model.SectorMap(7L, MapGenerator.generateSectorMap(7L)),
            units = listOf(buffedChamp)
        )
        val nativeMap = com.example.data.RtdbBattleCodec.serializeBattleToNativeMap(battleState, templatesById, includeTemplates = true)
        val restoredRtdb = com.example.data.RtdbBattleCodec.applyBattleMapToState(
            battleMap = nativeMap,
            current = com.example.viewmodel.BattleUiState(),
            fallbackTemplates = templatesById
        )!!
        assertTrue(restoredRtdb.units.first().darkPactApBuffActive)
        assertTrue(restoredRtdb.units.first().darkPactRerollUsed)

        // Verify AI picks EXTRA_MELEE + LETHAL_HITS for Possessed Champion
        val aiDecision = AiController.decideNextAction(
            aiFaction = Faction.BLACK_LEGION,
            units = listOf(champ, target),
            map = map
        )
        assertTrue(aiDecision is AiDecision.Attack)
        val aiAttack = aiDecision as AiDecision.Attack
        assertEquals(WeaponMode.EXTRA_MELEE, aiAttack.mode)
        assertEquals(com.example.model.DarkPactChoice.LETHAL_HITS, aiAttack.darkPactChoice)
    }

    @Test
    fun intercessorAndAssaultIntercessorGlbOrientationAndMemoryRelease() {
        fun assertForwardFacingGlb(label: String, mesh: com.example.ui.battle.MeshGeometry) {
            assertTrue("$label should load high-poly GLB (>100k verts)", mesh.vertexCount > 100_000)
            assertTrue("$label should have CPU data initially", mesh.hasCpuData())

            var maxX = Float.NEGATIVE_INFINITY
            var minX = Float.POSITIVE_INFINITY
            var maxAbsZ = 0f
            var forwardArmCount = 0
            var sideArmCount = 0
            var i = 0
            while (i < mesh.data.size) {
                val x = mesh.data[i]
                val y = mesh.data[i + 1]
                val z = mesh.data[i + 2]
                if (x > maxX) maxX = x
                if (x < minX) minX = x
                val az = kotlin.math.abs(z)
                if (az > maxAbsZ) maxAbsZ = az
                if (y in 0.25f..0.75f) {
                    if (x > 0.22f) forwardArmCount++
                    if (z > 0.22f) sideArmCount++
                }
                i += 10
            }
            assertTrue("$label weapon/front must extend along +X (maxX=$maxX, minX=$minX)", maxX > 0.25f && minX < -0.10f)
            assertTrue(
                "$label upper-body/weapon vertices must extend forward (+X=$forwardArmCount) rather than sideways (+Z=$sideArmCount)",
                forwardArmCount > sideArmCount
            )
        }

        val intercessorMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.INTERCESSOR, "")
        val assaultMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.ASSAULT_INTERCESSOR, "")
        assertForwardFacingGlb("Intercessors GLB", intercessorMesh)
        assertForwardFacingGlb("Assault Intercessors GLB", assaultMesh)

        val dummy = com.example.ui.battle.MeshGeometry(FloatArray(30), FloatArray(6), byteArrayOf(1, 2, 3))
        assertEquals(3, dummy.vertexCount)
        assertTrue(dummy.hasCpuData())
        dummy.releaseCpuMemory()
        assertFalse(dummy.hasCpuData())
        assertEquals(3, dummy.vertexCount)
        assertEquals(0, dummy.data.size)
        assertNull(dummy.texCoords)
        assertNull(dummy.textureBytes)
    }

    @Test
    fun titusBlackshieldCatalogStatsWeaponsMeshAndOrientation() {
        val titus = DefaultCatalog.defaultTemplates.first { it.id == "titus_blackshield" }
        assertEquals("Titus with Blackshield", titus.name)
        assertEquals(Faction.MARINES, titus.faction)
        assertEquals(UnitArchetype.TITUS_BLACKSHIELD, titus.archetype)
        assertEquals(com.example.model.UnitRoleCategory.HERO, titus.category)
        assertTrue(titus.isHero)
        assertEquals(15, titus.moveCm) // M6" = 15 cm
        assertEquals(5, titus.toughness)
        assertEquals(3, titus.save)
        assertEquals(5, titus.woundsPerModel)
        assertEquals(1, titus.squadSize)
        assertEquals(5, titus.leadership)
        assertEquals(1, titus.objectiveControl)
        assertEquals(5, titus.invulnSave)
        assertEquals(40, titus.baseDiameterMm)
        assertEquals(1, titus.range)
        assertEquals(2, titus.mainCleave)
        assertEquals(1, titus.mainSustainedHits)
        assertEquals("Bolt Pistol", titus.pistolWeaponName)
        assertTrue(titus.hasPistol)
        assertEquals(5, titus.feelNoPainTarget)
        assertEquals(0, titus.skillCooldown)
        assertTrue("intercessors" in titus.leadableIds)
        assertTrue("assault_intercessors" in titus.leadableIds)
        assertTrue("bladeguard_veterans" in titus.leadableIds)

        val unit = BattleUnit(
            uid = "tbs_1",
            template = titus,
            faction = Faction.MARINES,
            x = 4,
            y = 4,
            facing = Facing.EAST,
            totalWounds = titus.maxTotalWounds,
            maxTotalWounds = titus.maxTotalWounds,
            moveCmLeft = titus.moveCm.toFloat(),
            isHero = true,
            hasFeelNoPain = true
        )
        assertTrue(unit.isTitusBlackshield)
        assertTrue(unit.isHeroLeader)
        assertTrue(unit.isCharacterLeader)
        assertFalse(TacticalRules.canUseMode(unit, WeaponMode.SKILL, listOf(unit)))

        // Verify sculpted fallback builds cleanly
        val sculpted = UnitMeshSculptor3D.build(UnitArchetype.TITUS_BLACKSHIELD)
        assertTrue(sculpted.vertexCount > 500)
        assertEquals(0, sculpted.data.size % 10)

        // Verify titus_blackshied.glb loads cleanly with texture and forward +X facing
        val glbMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.TITUS_BLACKSHIELD, "")
        assertTrue("titus_blackshied.glb should load > 100k vertices (got ${glbMesh.vertexCount})", glbMesh.vertexCount > 100_000)
        assertNotNull("titus_blackshied.glb texture should be embedded", glbMesh.textureBytes)
        assertNotNull("titus_blackshied.glb texCoords should exist", glbMesh.texCoords)
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var frontX = 0
        var backX = 0
        var idx = 0
        while (idx < glbMesh.data.size) {
            val x = glbMesh.data[idx]
            val y = glbMesh.data[idx + 1]
            val z = glbMesh.data[idx + 2]
            assertTrue(x.isFinite() && y.isFinite() && z.isFinite())
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
            if (y in 0.55f..0.92f) {
                if (x > 0.18f) frontX++
                if (x < -0.18f) backX++
            }
            idx += 10
        }
        assertEquals(0f, minY, 0.005f)
        assertEquals(1.02f, maxY - minY, 0.03f)
        assertTrue("titus_blackshied.glb should span front (+X=$maxX) and back (-X=$minX)", maxX > 0.25f && minX < -0.25f)
        assertTrue("titus_blackshied.glb backpack bulk should sit on -X ($backX) facing +X ($frontX)", backX > frontX)
    }

    @Test
    fun titusBlackshieldXenosBaneAuraFnpKillStacksAndSerialization() {
        val map = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val titusTpl = DefaultCatalog.defaultTemplates.first { it.id == "titus_blackshield" }
        val interTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val gauntTpl = DefaultCatalog.defaultTemplates.first { it.id == "hormagaunts" }
        val chaosTpl = DefaultCatalog.defaultTemplates.first { it.id == "legionaries" }

        val titus = BattleUnit(
            uid = "tbs_main",
            template = titusTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 6,
            facing = Facing.EAST,
            totalWounds = titusTpl.maxTotalWounds,
            maxTotalWounds = titusTpl.maxTotalWounds,
            moveCmLeft = titusTpl.moveCm.toFloat(),
            isHero = true,
            hasFeelNoPain = true
        )
        val nearAlly = BattleUnit(
            uid = "ally_near",
            template = interTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 4, // 2 tiles = 6 cm <= 12 cm
            facing = Facing.EAST,
            totalWounds = interTpl.maxTotalWounds,
            maxTotalWounds = interTpl.maxTotalWounds,
            moveCmLeft = interTpl.moveCm.toFloat()
        )
        val farAlly = BattleUnit(
            uid = "ally_far",
            template = interTpl,
            faction = Faction.MARINES,
            x = 0,
            y = 0, // > 12 cm
            facing = Facing.EAST,
            totalWounds = interTpl.maxTotalWounds,
            maxTotalWounds = interTpl.maxTotalWounds,
            moveCmLeft = interTpl.moveCm.toFloat()
        )
        val gaunt = BattleUnit(
            uid = "x_gaunt",
            template = gauntTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 6,
            facing = Facing.WEST,
            totalWounds = gauntTpl.maxTotalWounds,
            maxTotalWounds = gauntTpl.maxTotalWounds,
            moveCmLeft = gauntTpl.moveCm.toFloat()
        )
        val chaosEnemy = BattleUnit(
            uid = "c_leg",
            template = chaosTpl,
            faction = Faction.BLACK_LEGION,
            x = 9,
            y = 9,
            facing = Facing.WEST,
            totalWounds = chaosTpl.maxTotalWounds,
            maxTotalWounds = chaosTpl.maxTotalWounds,
            moveCmLeft = chaosTpl.moveCm.toFloat()
        )

        // FNP is 5+ normally / vs Chaos, and 4+ vs Xenos
        assertEquals(5, TacticalRules.feelNoPainTarget(titus, listOf(titus, chaosEnemy), chaosEnemy))
        assertEquals(4, TacticalRules.feelNoPainTarget(titus, listOf(titus, gaunt), gaunt))

        // Before fighting Xenos: Xenos Bane not active yet
        assertFalse(TacticalRules.hasTitusXenosBane(titus, null, listOf(titus, gaunt)))
        assertEquals(titusTpl.strength, TacticalRules.weaponStrength(titus, WeaponMode.MAIN, isMeleeOverride = true))
        assertEquals(titusTpl.armorPen, TacticalRules.weaponAp(titus, WeaponMode.MAIN, isMeleeOverride = true))

        // Attacking Xenos permanently activates Xenos Bane (+1 S, -1 AP) and earns Xenos Slayer stacks (+1A per Xenos model killed, max 2/turn)
        val highRollRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = until - 1
        }
        val attack1 = TacticalRules.resolveAttack(
            attacker = titus,
            primaryTarget = gaunt,
            allUnits = listOf(titus, nearAlly, farAlly, gaunt),
            mode = WeaponMode.MAIN,
            map = map,
            rng = highRollRng
        )
        val titusAfter1 = attack1.updatedAttacker
        assertTrue(titusAfter1.titusXenosBaneActive)
        assertEquals(2, titusAfter1.titusBlackshieldMeleeStacks) // Capped at 2 per turn
        assertEquals(2, titusAfter1.titusBlackshieldStacksThisTurn)
        assertEquals(titusTpl.attacksPerModel + 2, TacticalRules.attacksCount(titusAfter1, WeaponMode.MAIN))
        assertEquals(titusTpl.strength + 1, TacticalRules.weaponStrength(titusAfter1, WeaponMode.MAIN, isMeleeOverride = true))
        assertEquals(titusTpl.armorPen + 1, TacticalRules.weaponAp(titusAfter1, WeaponMode.MAIN, isMeleeOverride = true))
        // Bolt pistol also gets +1S and -1AP from Xenos Bane
        assertEquals(titusTpl.pistolStrength + 1, TacticalRules.weaponStrength(titusAfter1, WeaponMode.PISTOL, isMeleeOverride = false))
        assertEquals(titusTpl.pistolArmorPen + 1, TacticalRules.weaponAp(titusAfter1, WeaponMode.PISTOL, isMeleeOverride = false))

        // 12 cm Aura buffs nearAlly (+1S, -1AP) and ignores farAlly
        val auraUnits = TacticalRules.applyAuras(listOf(titusAfter1, nearAlly, farAlly, chaosEnemy))
        val auraNear = auraUnits.first { it.uid == nearAlly.uid }
        val auraFar = auraUnits.first { it.uid == farAlly.uid }
        assertTrue(auraNear.titusBlackshieldAuraActive)
        assertFalse(auraFar.titusBlackshieldAuraActive)
        assertEquals(interTpl.strength + 1, TacticalRules.weaponStrength(auraNear, WeaponMode.MAIN, allUnits = auraUnits))
        assertEquals(interTpl.armorPen + 1, TacticalRules.weaponAp(auraNear, WeaponMode.MAIN, allUnits = auraUnits))
        assertEquals(interTpl.strength, TacticalRules.weaponStrength(auraFar, WeaponMode.MAIN, allUnits = auraUnits))

        // Killing Chaos enemy does NOT add Xenos Slayer stacks
        val chaosAttack = TacticalRules.resolveAttack(
            attacker = titusAfter1.copy(x = 8, y = 9, worldX = 8f, worldY = 9f, hasFought = false, titusBlackshieldStacksThisTurn = 0),
            primaryTarget = chaosEnemy,
            allUnits = listOf(titusAfter1, chaosEnemy),
            mode = WeaponMode.MAIN,
            map = map,
            rng = highRollRng
        )
        assertEquals(2, chaosAttack.updatedAttacker.titusBlackshieldMeleeStacks)

        // Subsequent turns let stacks reach 5/5 (max total) and stop there
        val gaunt2 = gaunt.copy(uid = "x_gaunt2", totalWounds = 10, maxTotalWounds = 10)
        val titusTurn2 = titusAfter1.copy(hasFought = false, titusBlackshieldStacksThisTurn = 0)
        val attack2 = TacticalRules.resolveAttack(titusTurn2, gaunt2, listOf(titusTurn2, gaunt2), WeaponMode.MAIN, map, highRollRng)
        assertEquals(4, attack2.updatedAttacker.titusBlackshieldMeleeStacks)

        val gaunt3 = gaunt.copy(uid = "x_gaunt3", totalWounds = 10, maxTotalWounds = 10)
        val titusTurn3 = attack2.updatedAttacker.copy(hasFought = false, titusBlackshieldStacksThisTurn = 0)
        val attack3 = TacticalRules.resolveAttack(titusTurn3, gaunt3, listOf(titusTurn3, gaunt3), WeaponMode.MAIN, map, highRollRng)
        assertEquals(5, attack3.updatedAttacker.titusBlackshieldMeleeStacks)
        assertEquals(1, attack3.updatedAttacker.titusBlackshieldStacksThisTurn)
        assertEquals(titusTpl.attacksPerModel + 5, TacticalRules.attacksCount(attack3.updatedAttacker, WeaponMode.MAIN))

        // Round-trip through RtdbBattleCodec
        val templates = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val unitWithAura = attack3.updatedAttacker.copy(titusBlackshieldAuraActive = true)

        val hostState = com.example.viewmodel.BattleUiState(
            active = true,
            round = 3,
            activeFaction = Faction.MARINES,
            playerFaction = Faction.MARINES,
            enemyFaction = Faction.XENOS,
            map = com.example.model.SectorMap(12L, map),
            units = listOf(unitWithAura)
        )
        val rtdbMap = com.example.data.RtdbBattleCodec.serializeBattleToNativeMap(hostState, templates, includeTemplates = true)
        val restoredRtdb = com.example.data.RtdbBattleCodec.applyBattleMapToState(rtdbMap, com.example.viewmodel.BattleUiState(), templates)!!
        val restoredTitus = restoredRtdb.units.first()
        assertTrue(restoredTitus.titusXenosBaneActive)
        assertTrue(restoredTitus.titusBlackshieldAuraActive)
        assertEquals(5, restoredTitus.titusBlackshieldMeleeStacks)
        assertEquals(1, restoredTitus.titusBlackshieldStacksThisTurn)
    }

    @Test
    fun mutualLeaderBodyguardSkillSharingAcrossAllUnits() {
        val map = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val chaosLordTpl = DefaultCatalog.defaultTemplates.first { it.id == "chaos_lord" }
        val legTpl = DefaultCatalog.defaultTemplates.first { it.id == "legionaries" }
        val tgTpl = DefaultCatalog.defaultTemplates.first { it.id == "traitor_guardsmen" }
        val titusBsTpl = DefaultCatalog.defaultTemplates.first { it.id == "titus_blackshield" }
        val assaultTpl = DefaultCatalog.defaultTemplates.first { it.id == "assault_intercessors" }
        val gauntTpl = DefaultCatalog.defaultTemplates.first { it.id == "hormagaunts" }

        // 1. Chaos Lord leading Boltgun Legionaries:
        //    - Chaos Lord Chance for Glory (+1 A/S/AP/D) shares to Legionaries' Close combat melee!
        //    - Legionaries Veterans (reroll wound 1s) shares back to Chaos Lord!
        val lord = BattleUnit(
            uid = "cl_share",
            template = chaosLordTpl,
            faction = Faction.BLACK_LEGION,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = chaosLordTpl.maxTotalWounds,
            maxTotalWounds = chaosLordTpl.maxTotalWounds,
            moveCmLeft = chaosLordTpl.moveCm.toFloat(),
            ownerPlayerId = "p1",
            bodyguardUid = "leg_share"
        )
        val legionaries = BattleUnit(
            uid = "leg_share",
            template = legTpl,
            faction = Faction.BLACK_LEGION,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = legTpl.maxTotalWounds,
            maxTotalWounds = legTpl.maxTotalWounds,
            moveCmLeft = legTpl.moveCm.toFloat(),
            ownerPlayerId = "p1",
            attachedLeaderUid = "cl_share"
        )
        val xenosTarget = BattleUnit(
            uid = "x_tgt",
            template = gauntTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 5,
            facing = Facing.WEST,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 18f,
            ownerPlayerId = "AI"
        )

        val gloryPair = TacticalRules.activateSelfSkillWithPartner(lord, listOf(lord, legionaries, xenosTarget))!!
        val gLord = gloryPair.first
        val gLeg = gloryPair.second!!
        assertTrue(gLeg.chaosLordGloryBuffActive)
        // Boltgun Legionaries Close combat melee receives +1A, +1S, +1AP, +1D from Leader's Glory
        val gPairList = listOf(gLord, gLeg, xenosTarget)
        assertEquals((legTpl.effectiveMeleeAttacks + 1) * gLeg.aliveModels, TacticalRules.attacksCount(gLeg, WeaponMode.MAIN, isMelee = true, allUnits = gPairList))
        assertEquals(legTpl.effectiveMeleeStrength + 1, TacticalRules.weaponStrength(gLeg, WeaponMode.MAIN, isMeleeOverride = true, allUnits = gPairList))
        assertEquals(legTpl.effectiveMeleeArmorPen + 1, TacticalRules.weaponAp(gLeg, WeaponMode.MAIN, isMeleeOverride = true, allUnits = gPairList))
        val unbuffedPreview = TacticalRules.canTarget(legionaries, xenosTarget, WeaponMode.MAIN, map, listOf(lord, legionaries, xenosTarget))!!
        val gloryPreview = TacticalRules.canTarget(gLeg, xenosTarget, WeaponMode.MAIN, map, gPairList)!!
        assertTrue(gloryPreview.isMelee)
        assertTrue(gloryPreview.expectedTotalDamage > unbuffedPreview.expectedTotalDamage)
        val highHitRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = until - 1
        }
        val gLegMeleeOutcome = TacticalRules.resolveAttack(gLeg, xenosTarget, gPairList, WeaponMode.MAIN, map, highHitRng)
        assertTrue(gLegMeleeOutcome.totalDamageDealt >= 2)

        // Veterans activated on Legionaries shares wound-1 reroll flag to Chaos Lord
        val vetPair = TacticalRules.activateSelfSkillWithPartner(gLeg, gPairList)!!
        val vLeg = vetPair.first
        val vLord = vetPair.second!!
        assertTrue(TacticalRules.effectiveLegionaryWoundReroll(vLord, listOf(vLeg, vLord, xenosTarget)))

        // 2. Chaos Lord leading Traitor Guardsmen: Fanatical Zeal (<12cm +1 Save) shares to Chaos Lord
        val tgSquad = BattleUnit(
            uid = "tg_share",
            template = tgTpl,
            faction = Faction.BLACK_LEGION,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = tgTpl.maxTotalWounds,
            maxTotalWounds = tgTpl.maxTotalWounds,
            moveCmLeft = tgTpl.moveCm.toFloat(),
            ownerPlayerId = "p1",
            attachedLeaderUid = "cl_tg"
        )
        val lordWithTg = lord.copy(uid = "cl_tg", bodyguardUid = "tg_share")
        val saveNear = TacticalRules.computeEffectiveSave(lordWithTg, 1, CoverTag.OPEN, listOf(lordWithTg, tgSquad, xenosTarget))
        assertEquals(3, saveNear.first) // 3+ base -1 from Fanatical Zeal (+1 Save) +1 from AP-1 = 3+
        val farXenos = xenosTarget.copy(x = 14, y = 5, worldX = 14f, worldY = 5f)
        val saveFar = TacticalRules.computeEffectiveSave(lordWithTg, 1, CoverTag.OPEN, listOf(lordWithTg, tgSquad, farXenos))
        assertEquals(4, saveFar.first) // No Fanatical Zeal -> 3+ +1 AP = 4+

        // 3. Titus with Blackshield leading Assault Intercessors:
        //    - Assault Intercessors Targeted Intercession (+1S +1AP melee) shares to Titus Blackshield
        //    - Titus Blackshield FNP (5+ / 4+ vs Xenos), Xenos Bane (+1S -1AP), and Xenos Slayer (+XA) share to Assault Intercessors!
        val tbsLeader = BattleUnit(
            uid = "tbs_lead",
            template = titusBsTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = titusBsTpl.maxTotalWounds,
            maxTotalWounds = titusBsTpl.maxTotalWounds,
            moveCmLeft = titusBsTpl.moveCm.toFloat(),
            isHero = true,
            hasFeelNoPain = true,
            bodyguardUid = "ai_bg",
            hasCharged = true,
            titusXenosBaneActive = true,
            titusBlackshieldMeleeStacks = 3
        )
        val aiBg = BattleUnit(
            uid = "ai_bg",
            template = assaultTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = assaultTpl.maxTotalWounds,
            maxTotalWounds = assaultTpl.maxTotalWounds,
            moveCmLeft = assaultTpl.moveCm.toFloat(),
            attachedLeaderUid = "tbs_lead",
            hasCharged = true,
            hasFeelNoPain = true
        )
        val pairList = listOf(tbsLeader, aiBg, xenosTarget)
        assertEquals(5, TacticalRules.feelNoPainTarget(aiBg, pairList, attacker = null))
        assertEquals(4, TacticalRules.feelNoPainTarget(aiBg, pairList, attacker = xenosTarget))
        assertEquals((assaultTpl.attacksPerModel + 3) * aiBg.aliveModels, TacticalRules.attacksCount(aiBg, WeaponMode.MAIN, isMelee = true, allUnits = pairList))
        assertEquals(assaultTpl.strength + 1, TacticalRules.weaponStrength(aiBg, WeaponMode.MAIN, isMeleeOverride = true, allUnits = pairList))
        assertEquals(assaultTpl.armorPen + 1, TacticalRules.weaponAp(aiBg, WeaponMode.MAIN, isMeleeOverride = true, allUnits = pairList))

        val shockPair = TacticalRules.activateSelfSkillWithPartner(aiBg, pairList)!!
        val sAi = shockPair.first
        val sTbs = shockPair.second!!
        assertTrue(sTbs.meleeChargeBuffActive)
        assertEquals(titusBsTpl.strength + 2, TacticalRules.weaponStrength(sTbs, WeaponMode.MAIN, isMeleeOverride = true, allUnits = listOf(sTbs, sAi, xenosTarget)))
        assertEquals(titusBsTpl.armorPen + 2, TacticalRules.weaponAp(sTbs, WeaponMode.MAIN, isMeleeOverride = true, allUnits = listOf(sTbs, sAi, xenosTarget)))

        // If Assault Intercessors Bodyguard dies, Titus Blackshield inherits their passive too
        val highDmgRng = object : Random() {
            var rolls = 0
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                rolls++
                // 1 attack: hit (6), wound (6), then fail save & FNP rolls (1)
                return if (rolls <= 2) (until - 1) else from
            }
        }
        val loneXenos = xenosTarget.copy(
            totalWounds = 1,
            template = xenosTarget.template.copy(attacksPerModel = 1, damage = 2, armorPen = 4)
        )
        val lowBodyguard = sAi.copy(totalWounds = 2)
        val lethalHit = TacticalRules.resolveAttack(
            attacker = loneXenos,
            primaryTarget = lowBodyguard,
            allUnits = listOf(sTbs, lowBodyguard, loneXenos),
            mode = WeaponMode.MAIN,
            map = map,
            rng = highDmgRng
        )
        val survivingLeader = lethalHit.updatedTargets.first { it.uid == sTbs.uid }
        assertNull(survivingLeader.bodyguardUid)
        assertTrue("assault_intercessors" in survivingLeader.inheritedPassiveIds)
    }

    @Test
    fun titusBlackshieldHeroLimitAndChaosLordMaxTwoValidation() {
        // Max 1 Hero (Captain Titus + Titus with Blackshield cannot coexist on same team)
        val singleTitusBs = com.example.viewmodel.SetupUiState(
            playerFaction = Faction.MARINES,
            enemyFaction = Faction.BLACK_LEGION,
            p1Roster = listOf(RosterSlot("h1", "titus_blackshield"), RosterSlot("i1", "intercessors")),
            p3Roster = listOf(RosterSlot("cl1", "chaos_lord"), RosterSlot("cl2", "chaos_lord")),
            pointLimit = 1000
        )
        assertNull(singleTitusBs.validationWarning)
        assertTrue(singleTitusBs.canDeploy)

        val twoHeroesSameTeam = singleTitusBs.copy(
            p1Roster = listOf(RosterSlot("h1", "titus_blackshield"), RosterSlot("h2", "captain_titus"))
        )
        assertEquals("Team 1 can have at most 1 Hero (Epic Hero limit).", twoHeroesSameTeam.validationWarning)
        assertFalse(twoHeroesSameTeam.canDeploy)

        val twoChaosLordsValid = singleTitusBs
        assertTrue(twoChaosLordsValid.canDeploy)

        val threeChaosLordsSingle = singleTitusBs.copy(
            p3Roster = listOf(
                RosterSlot("cl1", "chaos_lord"),
                RosterSlot("cl2", "chaos_lord"),
                RosterSlot("cl3", "chaos_lord")
            )
        )
        assertEquals("Team 2 can have at most 2 Chaos Lord units.", threeChaosLordsSingle.validationWarning)
        assertFalse(threeChaosLordsSingle.canDeploy)

        val threeChaosLordsSplit = singleTitusBs.copy(
            p4Enabled = true,
            p3Roster = listOf(RosterSlot("cl1", "chaos_lord"), RosterSlot("cl2", "chaos_lord")),
            p4Roster = listOf(RosterSlot("cl3", "chaos_lord"))
        )
        assertEquals("Team 2 can have at most 2 Chaos Lord units.", threeChaosLordsSplit.validationWarning)
        assertFalse(threeChaosLordsSplit.canDeploy)
    }

    @Test
    fun deathwatchBlackshieldCatalogStatsMeshXenosPurgeAndLeaderSharing() {
        val tpl = DefaultCatalog.defaultTemplates.first { it.id == "deathwatch_blackshield" }
        assertEquals("Deathwatch Blackshield", tpl.name)
        assertEquals(Faction.MARINES, tpl.faction)
        assertEquals(UnitArchetype.DEATHWATCH_BLACKSHIELD, tpl.archetype)
        assertEquals(com.example.model.UnitRoleCategory.ALLIANCE_IMPERIUM, tpl.category)
        assertEquals(15, tpl.moveCm) // M6"
        assertEquals(5, tpl.toughness)
        assertEquals(3, tpl.save)
        assertEquals(6, tpl.leadership)
        assertEquals(1, tpl.objectiveControl)
        assertEquals(6, tpl.invulnSave)
        assertEquals(0, tpl.skillCooldown)
        assertFalse(tpl.isHero)

        // Weapons: Power Sword A4 WS3+ S5 AP-2 D1 & Bolt Pistol A1 BS3+ S5 AP-1 D1
        assertEquals("Power Sword", tpl.mainWeaponName)
        assertEquals(4, tpl.attacksPerModel)
        assertEquals(3, tpl.weaponSkill)
        assertEquals(5, tpl.strength)
        assertEquals(2, tpl.armorPen)
        assertEquals(1, tpl.damage)
        assertEquals("Bolt Pistol", tpl.pistolWeaponName)
        assertEquals(1, tpl.pistolAttacks)
        assertEquals(3, tpl.ballisticSkill)
        assertEquals(5, tpl.pistolStrength)
        assertEquals(1, tpl.pistolArmorPen)
        assertEquals(1, tpl.pistolDamage)

        // Sculpted fallback mesh + GLB asset via MeshCatalog3D
        val sculpted = UnitMeshSculptor3D.build(UnitArchetype.DEATHWATCH_BLACKSHIELD)
        assertTrue(sculpted.vertexCount > 0)
        val glbMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.DEATHWATCH_BLACKSHIELD, "")
        assertTrue("deathwatch_blackshields.glb should load > 50k vertices (got ${glbMesh.vertexCount})", glbMesh.vertexCount > 50_000)
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var idx = 0
        while (idx < glbMesh.data.size) {
            val x = glbMesh.data[idx]
            val y = glbMesh.data[idx + 1]
            val z = glbMesh.data[idx + 2]
            assertTrue(x.isFinite() && y.isFinite() && z.isFinite())
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
            idx += 10
        }
        assertEquals(0f, minY, 0.005f)
        assertEquals(0.85f, maxY - minY, 0.03f)
        assertTrue("deathwatch_blackshields.glb should span forward +X ($maxX) and back -X ($minX)", maxX > 0.18f && minX < -0.18f)

        // Leader eligibility: Titus with Blackshield CAN lead Deathwatch Blackshield; Captain Titus & Malum Caedo CANNOT
        val titusBsTpl = DefaultCatalog.defaultTemplates.first { it.id == "titus_blackshield" }
        val capTitusTpl = DefaultCatalog.defaultTemplates.first { it.id == "captain_titus" }
        val malumTpl = DefaultCatalog.defaultTemplates.first { it.id == "malum_caedo" }
        val dwUnit = BattleUnit(
            uid = "dw1",
            template = tpl,
            faction = Faction.MARINES,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = tpl.maxTotalWounds,
            maxTotalWounds = tpl.maxTotalWounds,
            moveCmLeft = tpl.moveCm.toFloat(),
            ownerPlayerId = "p1"
        )
        val titusBsUnit = BattleUnit(
            uid = "tbs1",
            template = titusBsTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = titusBsTpl.maxTotalWounds,
            maxTotalWounds = titusBsTpl.maxTotalWounds,
            moveCmLeft = titusBsTpl.moveCm.toFloat(),
            ownerPlayerId = "p1",
            isHero = true
        )
        val capTitusUnit = BattleUnit(
            uid = "ct1",
            template = capTitusTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = capTitusTpl.maxTotalWounds,
            maxTotalWounds = capTitusTpl.maxTotalWounds,
            moveCmLeft = capTitusTpl.moveCm.toFloat(),
            ownerPlayerId = "p1",
            isHero = true
        )
        val malumUnit = BattleUnit(
            uid = "mc1",
            template = malumTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = malumTpl.maxTotalWounds,
            maxTotalWounds = malumTpl.maxTotalWounds,
            moveCmLeft = malumTpl.moveCm.toFloat(),
            ownerPlayerId = "p1",
            isHero = true
        )
        assertTrue(TacticalRules.canLeadSquad(titusBsUnit, dwUnit))
        assertFalse(TacticalRules.canLeadSquad(capTitusUnit, dwUnit))
        assertFalse(TacticalRules.canLeadSquad(malumUnit, dwUnit))

        // Auto Leadership test vs Xenos (solo, Ld 6+)
        val map = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val gauntTpl = DefaultCatalog.defaultTemplates.first { it.id == "hormagaunts" }
        val legTpl = DefaultCatalog.defaultTemplates.first { it.id == "legionaries" }
        val xenosEnemy = BattleUnit(
            uid = "x1",
            template = gauntTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 5,
            facing = Facing.WEST,
            totalWounds = 20,
            maxTotalWounds = 20,
            moveCmLeft = 18f,
            ownerPlayerId = "AI"
        )
        val chaosEnemy = BattleUnit(
            uid = "c1",
            template = legTpl,
            faction = Faction.BLACK_LEGION,
            x = 5,
            y = 6,
            facing = Facing.NORTH,
            totalWounds = 10,
            maxTotalWounds = 10,
            moveCmLeft = 15f,
            ownerPlayerId = "AI"
        )

        // Failed LD roll (2 + 2 = 4 < 6): buff stays false
        val failLdRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = from + 1 // rolls 2
        }
        val failedOutcome = TacticalRules.resolveAttack(
            attacker = dwUnit,
            primaryTarget = xenosEnemy,
            allUnits = listOf(dwUnit, xenosEnemy),
            mode = WeaponMode.PISTOL,
            map = map,
            rng = failLdRng
        )
        assertFalse(failedOutcome.updatedAttacker.deathwatchXenosBuffActive)

        // Passed LD roll (6 + 6 = 12 >= 6): buff activates (+1A +1D to ALL weapons vs Xenos ONLY)
        val passLdRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = until - 1 // rolls 6
        }
        val passOutcome = TacticalRules.resolveAttack(
            attacker = dwUnit,
            primaryTarget = xenosEnemy,
            allUnits = listOf(dwUnit, xenosEnemy, chaosEnemy),
            mode = WeaponMode.PISTOL,
            map = map,
            rng = passLdRng
        )
        val buffedDw = passOutcome.updatedAttacker
        assertTrue(buffedDw.deathwatchXenosBuffActive)
        // Bolt Pistol had A2 (1 base + 1) and D2 (1 base + 1) on that attack
        assertEquals(2 * buffedDw.aliveModels, TacticalRules.attacksCount(buffedDw, WeaponMode.PISTOL, isMelee = false, defender = xenosEnemy, allUnits = listOf(buffedDw, xenosEnemy, chaosEnemy)))
        assertEquals(5 * buffedDw.aliveModels, TacticalRules.attacksCount(buffedDw, WeaponMode.MAIN, isMelee = true, defender = xenosEnemy, allUnits = listOf(buffedDw, xenosEnemy, chaosEnemy)))
        val xenosPreview = TacticalRules.canTarget(buffedDw, xenosEnemy, WeaponMode.MAIN, map, listOf(buffedDw, xenosEnemy, chaosEnemy))!!
        assertEquals(5 * buffedDw.aliveModels, xenosPreview.attacksCount)
        // Non-Xenos target does NOT receive +1A or +1D bonus
        assertEquals(4 * buffedDw.aliveModels, TacticalRules.attacksCount(buffedDw, WeaponMode.MAIN, isMelee = true, defender = chaosEnemy, allUnits = listOf(buffedDw, xenosEnemy, chaosEnemy)))
        val chaosPreview = TacticalRules.canTarget(buffedDw, chaosEnemy, WeaponMode.MAIN, map, listOf(buffedDw, xenosEnemy, chaosEnemy))!!
        assertEquals(4 * buffedDw.aliveModels, chaosPreview.attacksCount)

        // Mutual sharing when Titus with Blackshield leads Deathwatch Blackshield
        val pair = TacticalRules.syncPartnerSharedState(
            titusBsUnit.copy(bodyguardUid = buffedDw.uid, hasFeelNoPain = true),
            buffedDw.copy(attachedLeaderUid = titusBsUnit.uid)
        )
        val sharedTitus = pair.first
        val sharedDw = pair.second
        val teamList = listOf(sharedTitus, sharedDw, xenosEnemy)
        assertTrue(sharedTitus.deathwatchXenosBuffActive)
        assertEquals(4, TacticalRules.feelNoPainTarget(sharedDw, teamList, attacker = xenosEnemy))
        assertEquals(5, TacticalRules.feelNoPainTarget(sharedDw, teamList, attacker = chaosEnemy))
        // Titus's Chainsword gets +1A from Deathwatch Xenos Purge vs Xenos (plus Cleave 2 vs 10 Hormagaunts = 7 + 1 + 4 = 12)
        val titusCleaveBonus = (xenosEnemy.aliveModels / 5) * titusBsTpl.mainCleave
        assertEquals(titusBsTpl.attacksPerModel + 1 + titusCleaveBonus, TacticalRules.attacksCount(sharedTitus, WeaponMode.MAIN, isMelee = true, defender = xenosEnemy, allUnits = teamList))
        val chaosCleaveBonus = (chaosEnemy.aliveModels / 5) * titusBsTpl.mainCleave
        assertEquals(titusBsTpl.attacksPerModel + chaosCleaveBonus, TacticalRules.attacksCount(sharedTitus, WeaponMode.MAIN, isMelee = true, defender = chaosEnemy, allUnits = teamList + chaosEnemy))
        // Titus's Bolt Pistol also gets +1A vs Xenos
        assertEquals(titusBsTpl.pistolAttacks + 1, TacticalRules.attacksCount(sharedTitus, WeaponMode.PISTOL, isMelee = false, defender = xenosEnemy, allUnits = teamList))
        assertEquals(titusBsTpl.pistolAttacks, TacticalRules.attacksCount(sharedTitus, WeaponMode.PISTOL, isMelee = false, defender = chaosEnemy, allUnits = teamList + chaosEnemy))

        // RTDB serialization round-trip preserves deathwatchXenosBuffActive
        val templates = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val hostState = com.example.viewmodel.BattleUiState(
            active = true,
            round = 2,
            activeFaction = Faction.MARINES,
            playerFaction = Faction.MARINES,
            enemyFaction = Faction.XENOS,
            map = com.example.model.SectorMap(13L, map),
            units = listOf(sharedDw)
        )
        val rtdbMap = com.example.data.RtdbBattleCodec.serializeBattleToNativeMap(hostState, templates, includeTemplates = true)
        val restored = com.example.data.RtdbBattleCodec.applyBattleMapToState(rtdbMap, com.example.viewmodel.BattleUiState(), templates)!!
        assertTrue(restored.units.first().deathwatchXenosBuffActive)
    }

    @Test
    fun reconnectPromptBuilderTest() {
        val nowSec = 1_700_000_000L
        val activeSnap = com.example.data.OnlineRoomSnapshot(
            roomCode = "482915",
            hostUid = "uid_host",
            hostName = "Titus",
            status = "ACTIVE",
            memberUids = listOf("uid_host", "uid_guest"),
            heartbeatsSeconds = mapOf("uid_host" to nowSec - 10, "uid_guest" to nowSec - 300),
            playerUids = mapOf("p1" to "uid_host", "p2" to "uid_guest"),
            battleMap = mapOf("round" to 4)
        )

        val hostPrompt = com.example.data.buildReconnectPromptFromSnapshot("uid_host", activeSnap, nowSeconds = nowSec)
        assertNotNull(hostPrompt)
        assertEquals("482915", hostPrompt!!.roomCode)
        assertEquals("p1", hostPrompt.assignedSlotId)
        assertTrue(hostPrompt.isHost)
        assertEquals("ACTIVE", hostPrompt.status)
        assertEquals(4, hostPrompt.round)
        assertEquals(1, hostPrompt.aliveMembersCount)
        assertEquals(2, hostPrompt.totalMembersCount)

        val guestPrompt = com.example.data.buildReconnectPromptFromSnapshot("uid_guest", activeSnap, nowSeconds = nowSec)
        assertNotNull(guestPrompt)
        assertEquals("p2", guestPrompt!!.assignedSlotId)
        assertFalse(guestPrompt.isHost)
        assertEquals(4, guestPrompt.round)

        // Non-member cannot reconnect
        assertNull(com.example.data.buildReconnectPromptFromSnapshot("uid_stranger", activeSnap, nowSeconds = nowSec))

        // FINISHED room never triggers reconnect prompt
        val finishedSnap = activeSnap.copy(status = "FINISHED")
        assertNull(com.example.data.buildReconnectPromptFromSnapshot("uid_host", finishedSnap, nowSeconds = nowSec))
        assertNull(com.example.data.buildReconnectPromptFromSnapshot("uid_guest", finishedSnap, nowSeconds = nowSec))
    }

    @Test
    fun pistolMainInMeleeDoesNotLoopAfterShootingOrAdvancing() {
        val map = MapGenerator.generateSectorMap(12L)
        val baseTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }
        val pistolAssaultTpl = baseTpl.copy(
            range = 6,
            mainWeaponPistol = true,
            mainWeaponAssault = true,
            pistolIsPistol = false,
            pistolAttacks = 0
        )
        val enemyTpl = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" }

        val attacker = BattleUnit(
            uid = "m_pistol",
            template = pistolAssaultTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 5,
            facing = Facing.EAST,
            totalWounds = pistolAssaultTpl.maxTotalWounds,
            maxTotalWounds = pistolAssaultTpl.maxTotalWounds,
            moveCmLeft = 15f
        )
        val adjacentEnemy = BattleUnit(
            uid = "x_adj",
            template = enemyTpl,
            faction = Faction.XENOS,
            x = 6,
            y = 5,
            facing = Facing.WEST,
            totalWounds = enemyTpl.maxTotalWounds * 3,
            maxTotalWounds = enemyTpl.maxTotalWounds * 3,
            moveCmLeft = 15f
        )
        val distantEnemy = adjacentEnemy.copy(uid = "x_far", x = 9, y = 5, worldX = 9f, worldY = 5f)
        val units = listOf(attacker, adjacentEnemy, distantEnemy)

        // 1. Fresh unit in melee fires MAIN as pistol (ranged)
        assertTrue(TacticalRules.canUseMode(attacker, WeaponMode.MAIN, units))
        val firstShotPreview = TacticalRules.canTarget(attacker, adjacentEnemy, WeaponMode.MAIN, map, units)
        assertNotNull(firstShotPreview)
        assertFalse(firstShotPreview!!.isMelee)

        val shotOutcome = TacticalRules.resolveAttack(attacker, adjacentEnemy, units, WeaponMode.MAIN, map, Random(1))
        val afterShot = shotOutcome.updatedAttacker
        assertTrue(afterShot.hasFiredMain)
        assertTrue(afterShot.hasShot)
        assertFalse(afterShot.hasFought)

        // 2. Distant target must now be rejected (cannot abuse hasFought == false for ranged shots)
        val unitsAfterShot = listOf(afterShot, shotOutcome.updatedTargets.first(), distantEnemy)
        assertNull(TacticalRules.canTarget(afterShot, distantEnemy, WeaponMode.MAIN, map, unitsAfterShot))

        // 3. Adjacent target switches cleanly to melee once, then canUseMode(MAIN) becomes false
        val meleePreview = TacticalRules.canTarget(afterShot, unitsAfterShot[1], WeaponMode.MAIN, map, unitsAfterShot)
        assertNotNull(meleePreview)
        assertTrue(meleePreview!!.isMelee)
        val meleeOutcome = TacticalRules.resolveAttack(afterShot, unitsAfterShot[1], unitsAfterShot, WeaponMode.MAIN, map, Random(2))
        val afterFight = meleeOutcome.updatedAttacker
        assertTrue(afterFight.hasFought)
        assertFalse(TacticalRules.canUseMode(afterFight, WeaponMode.MAIN, listOf(afterFight, meleeOutcome.updatedTargets.first(), distantEnemy)))

        // 4. Advanced assault+pistol unit in melee fires once and stops (cannot convert to melee after Advance)
        val advanced = attacker.copy(hasAdvanced = true)
        assertTrue(TacticalRules.canUseMode(advanced, WeaponMode.MAIN, units))
        val advShot = TacticalRules.resolveAttack(advanced, adjacentEnemy, units, WeaponMode.MAIN, map, Random(3)).updatedAttacker
        assertTrue(advShot.hasFiredMain)
        assertTrue(advShot.hasShot)
        assertFalse(TacticalRules.canUseMode(advShot, WeaponMode.MAIN, listOf(advShot, adjacentEnemy, distantEnemy)))
    }

    @Test
    fun aiControllerFractionalWorldCoordsMatchResolveAttack() {
        val map = MapGenerator.generateSectorMap(21L)
        val termagantTpl = DefaultCatalog.defaultTemplates.first { it.id == "termagants" }
        val marineTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }

        // Integer distance is within 4.45 tiles (|4 - 8| = 4),
        // but world distance is 4.90 tiles (8.45 - 3.55 = 4.90 > range 4 + 0.45), so resolveAttack would reject.
        val aiUnit = BattleUnit(
            uid = "ai_gaunt",
            template = termagantTpl.copy(range = 4, squadSize = 1),
            faction = Faction.XENOS,
            x = 4,
            y = 5,
            worldX = 3.55f,
            worldY = 5.0f,
            facing = Facing.EAST,
            totalWounds = termagantTpl.woundsPerModel,
            maxTotalWounds = termagantTpl.woundsPerModel,
            moveCmLeft = 0f
        )
        val enemy = BattleUnit(
            uid = "m_target",
            template = marineTpl.copy(squadSize = 1),
            faction = Faction.MARINES,
            x = 8,
            y = 5,
            worldX = 8.45f,
            worldY = 5.0f,
            facing = Facing.WEST,
            totalWounds = marineTpl.woundsPerModel,
            maxTotalWounds = marineTpl.woundsPerModel,
            moveCmLeft = 0f
        )
        val units = listOf(aiUnit, enemy)
        val rawPreview = TacticalRules.canTarget(aiUnit, enemy, WeaponMode.MAIN, map, units)
        assertTrue(rawPreview == null || !rawPreview.inRange || !rawPreview.hasLos)

        val decision = AiController.decideNextAction(Faction.XENOS, units, map)
        assertFalse("AiController must not emit Attack when worldX/worldY is out of range", decision is AiDecision.Attack)
    }

    @Test
    fun selfSkillAndTeleportWithZeroCooldownDoNotLoop() {
        val map = MapGenerator.generateSectorMap(33L)
        val hormaTpl = DefaultCatalog.defaultTemplates.first { it.id == "hormagaunts" }.copy(skillCooldown = 0)
        val geneTpl = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" }.copy(skillCooldown = 0)
        val termiTpl = DefaultCatalog.defaultTemplates.first { it.id == "terminators" }.copy(skillCooldown = 0)
        val warriorTpl = DefaultCatalog.defaultTemplates.first { it.id == "genestealers" }

        val horma = BattleUnit("h1", hormaTpl, Faction.XENOS, 2, 5, Facing.EAST, hormaTpl.maxTotalWounds, hormaTpl.maxTotalWounds, 15f)
        val hormaAfter = TacticalRules.activateSelfSkillIfApplicable(horma, listOf(horma))
        assertNotNull(hormaAfter)
        assertNull("Hormagaunt self skill must not re-trigger in the same turn even if cooldown == 0", TacticalRules.activateSelfSkillIfApplicable(hormaAfter!!, listOf(hormaAfter)))

        val gene = BattleUnit("g1", geneTpl, Faction.XENOS, 2, 6, Facing.EAST, geneTpl.maxTotalWounds, geneTpl.maxTotalWounds, 15f)
        val geneAfter = TacticalRules.activateSelfSkillIfApplicable(gene, listOf(gene))
        assertNotNull(geneAfter)
        assertNull("Genestealer self skill must not re-trigger in the same turn even if cooldown == 0", TacticalRules.activateSelfSkillIfApplicable(geneAfter!!, listOf(geneAfter)))

        val enemy = BattleUnit("e1", warriorTpl, Faction.MARINES, 20, 5, Facing.WEST, warriorTpl.maxTotalWounds, warriorTpl.maxTotalWounds, 15f)
        val termiPostTeleport = BattleUnit("t1", termiTpl, Faction.XENOS, 2, 7, Facing.EAST, termiTpl.maxTotalWounds, termiTpl.maxTotalWounds, moveCmLeft = 0f, skillCooldownLeft = 0)
        assertFalse(TacticalRules.canUseMode(termiPostTeleport, WeaponMode.SKILL, listOf(termiPostTeleport, enemy)))
        val nextDecision = AiController.decideNextAction(Faction.XENOS, listOf(termiPostTeleport, enemy), map)
        assertFalse("Post-teleport Terminator with 0cm left must not loop Teleport", nextDecision is AiDecision.Teleport)
    }

    @Test
    fun devastatorCenturionCatalogStatsAnd11eSquadScaling() {
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val cent = byId.getValue("devastator_centurion")

        assertEquals(Faction.MARINES, cent.faction)
        assertEquals(UnitArchetype.DEVASTATOR_CENTURION, cent.archetype)
        assertEquals(10, cent.moveCm) // M4"
        assertEquals(7, cent.toughness)
        assertEquals(2, cent.save)
        assertEquals(4, cent.woundsPerModel)
        assertEquals(6, cent.leadership)
        assertEquals(2, cent.objectiveControl)
        assertEquals(3, cent.squadSize)
        assertEquals(175, cent.points)
        assertEquals(50, cent.baseDiameterMm)
        assertNull(cent.invulnSave) // Granted conditionally on Ld 6+ pass

        // Heavy Bolter (MAIN)
        assertEquals("Heavy Bolter", cent.mainWeaponName)
        assertEquals(6, cent.range)
        assertEquals(3, cent.attacksPerModel)
        assertEquals(3, cent.ballisticSkill)
        assertEquals(5, cent.strength)
        assertEquals(1, cent.armorPen)
        assertEquals(2, cent.damage)
        assertEquals(2, cent.mainRapidFire)
        assertEquals(1, cent.mainSustainedHits)
        assertTrue(cent.mainTwinLinked)

        // Centurion Bolters (AUX_RANGED)
        val bolters = cent.auxRangedProfile!!
        assertEquals("Centurion Bolters", bolters.name)
        assertEquals(5, bolters.range)
        assertEquals(4, bolters.attacksPerModel)
        assertEquals(3, bolters.skill)
        assertEquals(5, bolters.strength)
        assertEquals(1, bolters.armorPen)
        assertEquals(1, bolters.damage)
        assertEquals(4, bolters.rapidFire)
        assertEquals(2, bolters.sustainedHits)
        assertTrue(bolters.twinLinked)

        // Centurion Fists (MELEE)
        assertEquals("Centurion Fists", cent.meleeWeaponName)
        assertEquals(3, cent.meleeAttacks)
        assertEquals(3, cent.meleeWeaponSkill)
        assertEquals(5, cent.meleeStrength)
        assertEquals(1, cent.meleeArmorPen)
        assertEquals(2, cent.meleeDamage)

        // Tabletop 11e Squad Scaling: 3 models = 1x PT, 4..6 models = 2x PT
        assertTrue(cent.supportsReinforcedSquad)
        assertEquals(3, cent.startingSquadSize)
        assertEquals(6, cent.maxSquadSize)
        assertEquals(175, cent.pointsForSquadSize(3))
        assertEquals(350, cent.pointsForSquadSize(4))
        assertEquals(350, cent.pointsForSquadSize(5))
        assertEquals(350, cent.pointsForSquadSize(6))

        val reinforcedCent = cent.resolveSquadSize(5)
        assertEquals(5, reinforcedCent.squadSize)
        assertEquals(350, reinforcedCent.points)
        assertEquals(3, reinforcedCent.startingSquadSize)
        assertEquals(175, reinforcedCent.startingPoints)
        assertEquals(20, reinforcedCent.maxTotalWounds)
        // Idempotent resolve
        assertEquals(350, reinforcedCent.resolveSquadSize(6).points)
        assertEquals(175, reinforcedCent.resolveSquadSize(3).points)

        // 90pt / 3-model example rule check (e.g., Eliminators/Inceptors/Eradicators 3 -> 4..6 = 180pt)
        val ninetyBase = cent.copy(id = "test_90", squadSize = 3, points = 90, baseSquadSize = null, basePoints = null)
        assertEquals(90, ninetyBase.pointsForSquadSize(3))
        assertEquals(180, ninetyBase.pointsForSquadSize(4))
        assertEquals(180, ninetyBase.pointsForSquadSize(6))
    }

    @Test
    fun devastatorCenturionFiresAllRangedWeaponsTargetingSkillAndArmourPassive() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val centTpl = DefaultCatalog.defaultTemplates.first { it.id == "devastator_centurion" }
        val enemyTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }.copy(
            woundsPerModel = 4,
            squadSize = 5
        )
        val ap4Dmg2EnemyTpl = enemyTpl.copy(
            id = "ap4_tester",
            range = 6,
            attacksPerModel = 1,
            ballisticSkill = 2,
            strength = 10,
            armorPen = 4,
            damage = 2,
            mainWeaponAssault = false
        )

        val cent = BattleUnit(
            uid = "cent_1",
            template = centTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 10,
            facing = Facing.EAST,
            totalWounds = centTpl.maxTotalWounds,
            maxTotalWounds = centTpl.maxTotalWounds,
            moveCmLeft = centTpl.moveCm.toFloat(),
            ownerPlayerId = "p1"
        )
        val distantEnemy = BattleUnit(
            uid = "enemy_far",
            template = ap4Dmg2EnemyTpl,
            faction = Faction.BLACK_LEGION,
            x = 6,
            y = 10,
            facing = Facing.WEST,
            totalWounds = ap4Dmg2EnemyTpl.maxTotalWounds,
            maxTotalWounds = ap4Dmg2EnemyTpl.maxTotalWounds,
            moveCmLeft = 0f,
            ownerPlayerId = "p3"
        )

        // 1. Primary Skill (Targeting Protocols): activates 1-turn re-roll Hit 1s for ranged only
        assertTrue(TacticalRules.canUseMode(cent, WeaponMode.SKILL, listOf(cent, distantEnemy)))
        val buffedCent = TacticalRules.activateSelfSkillIfApplicable(cent, listOf(cent, distantEnemy))!!
        assertTrue(buffedCent.centurionRerollHit1sActive)
        assertEquals(1, buffedCent.skillCooldownLeft)

        val mainPreview = TacticalRules.canTarget(buffedCent, distantEnemy, WeaponMode.MAIN, openMap, listOf(buffedCent, distantEnemy))!!
        assertFalse(mainPreview.isMelee)
        val auxPreview = TacticalRules.canTarget(buffedCent, distantEnemy, WeaponMode.AUX_RANGED, openMap, listOf(buffedCent, distantEnemy))!!
        assertFalse(auxPreview.isMelee)

        // Deterministic Hit=1 -> rerolls into Hit=6 (with Sustained Hits 1) for Heavy Bolter
        val shot1Rolls = intArrayOf(
            1, 6, 4, 4, 1, 1 // Atk 1: Hit 1->6 (+1 Sust = 2 hits); remaining hits miss
        )
        var s1Idx = 0
        val shot1Rng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                val v = if (s1Idx < shot1Rolls.size) shot1Rolls[s1Idx] else 2
                s1Idx++
                return v.coerceIn(from, until - 1)
            }
        }
        val afterHeavyBolter = TacticalRules.resolveAttack(
            buffedCent, distantEnemy, listOf(buffedCent, distantEnemy), WeaponMode.MAIN, openMap, shot1Rng
        )
        val hbHitStep = afterHeavyBolter.logEntries.first().steps.first { it.phaseName == "HIT" }
        assertTrue(hbHitStep.rerolls.isNotEmpty())
        assertEquals(1, hbHitStep.rerolls.first().originalValue)
        assertEquals(6, hbHitStep.rerolls.first().newValue)
        assertTrue(afterHeavyBolter.updatedAttacker.hasFiredMain)
        assertFalse(afterHeavyBolter.updatedAttacker.hasFiredAux)
        assertFalse(afterHeavyBolter.updatedAttacker.hasShot)
        assertTrue(afterHeavyBolter.updatedAttacker.canShoot)
        assertFalse(TacticalRules.canUseMode(afterHeavyBolter.updatedAttacker, WeaponMode.MAIN, listOf(afterHeavyBolter.updatedAttacker, distantEnemy)))
        assertTrue(TacticalRules.canUseMode(afterHeavyBolter.updatedAttacker, WeaponMode.AUX_RANGED, listOf(afterHeavyBolter.updatedAttacker, distantEnemy)))

        // Fire Centurion Bolters (AUX_RANGED) in the same shooting phase
        val afterBothGuns = TacticalRules.resolveAttack(
            afterHeavyBolter.updatedAttacker,
            afterHeavyBolter.updatedTargets.first(),
            listOf(afterHeavyBolter.updatedAttacker, afterHeavyBolter.updatedTargets.first()),
            WeaponMode.AUX_RANGED,
            openMap,
            Random(5)
        )
        assertTrue(afterBothGuns.updatedAttacker.hasFiredAux)
        assertTrue(afterBothGuns.updatedAttacker.hasShot)
        assertFalse(afterBothGuns.updatedAttacker.canShoot)

        // 2. Engaged in melee: ranged shooting blocked, Centurion Fists work and DO NOT re-roll Hit 1s from ranged skill
        val engagedEnemy = distantEnemy.copy(x = 3, y = 10, worldX = 3f, worldY = 10f)
        assertNull(TacticalRules.canTarget(buffedCent, distantEnemy, WeaponMode.MAIN, openMap, listOf(buffedCent, engagedEnemy, distantEnemy)))
        assertFalse(TacticalRules.canUseMode(buffedCent, WeaponMode.AUX_RANGED, listOf(buffedCent, engagedEnemy)))
        val meleePreview = TacticalRules.canTarget(buffedCent, engagedEnemy, WeaponMode.MELEE, openMap, listOf(buffedCent, engagedEnemy))!!
        assertTrue(meleePreview.isMelee)
        val meleeHitOneRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = 1.coerceIn(from, until - 1)
        }
        val meleeOutcome = TacticalRules.resolveAttack(
            buffedCent, engagedEnemy, listOf(buffedCent, engagedEnemy), WeaponMode.MELEE, openMap, meleeHitOneRng
        )
        val meleeHitStep = meleeOutcome.logEntries.first().steps.first { it.phaseName == "HIT" }
        assertTrue("Targeting Protocols must NOT reroll Hit 1s in melee", meleeHitStep.rerolls.isEmpty())

        // 3. Defensive Passive (Centurion Armour Protocol):
        //    Enemy attacks Centurion (AP-4 D2; base Save 2+ becomes 6+, while 5++ Invuln succeeds on 5!)
        //    Pass Ld 6+ (3+4=7): grants 5++ invuln & -1D (min 1W)
        val passPassiveRolls = intArrayOf(
            3, 4, // Ld 2D6 = 7 >= 6 (PASS!)
            5,    // Enemy Attack 1 Hit = 5 (pass 2+)
            5,    // Enemy Attack 1 Wound = 5 (S10 vs T7 -> 3+ pass)
            5     // Centurion Save = 5 (SAVED via 5++ invuln, whereas regular 6+ save would fail!)
        )
        var pIdx = 0
        val passPassiveRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                val v = if (pIdx < passPassiveRolls.size) passPassiveRolls[pIdx] else 1
                pIdx++
                return v.coerceIn(from, until - 1)
            }
        }
        val singleShotEnemy = distantEnemy.copy(
            template = ap4Dmg2EnemyTpl.copy(squadSize = 1),
            totalWounds = 4,
            maxTotalWounds = 4
        )
        val savedOutcome = TacticalRules.resolveAttack(
            singleShotEnemy, cent, listOf(singleShotEnemy, cent), WeaponMode.MAIN, openMap, passPassiveRng
        )
        val savedLog = savedOutcome.logEntries.first()
        val passLdStep = savedLog.steps.first { it.phaseName == "LEADERSHIP" }
        assertEquals(2, passLdStep.passed)
        assertEquals(0, passLdStep.failed)
        assertEquals(1, savedLog.steps.first { it.phaseName == "SAVE" }.passed)
        assertEquals(cent.totalWounds, savedOutcome.updatedTargets.first().totalWounds)

        //    Now fail Save (roll 1) after passing Ld -> takes reduced damage (2W -> 1W)
        val reducedDmgRolls = intArrayOf(
            4, 2, // Ld 2D6 = 6 >= 6 (PASS!)
            5,    // Hit = 5
            5,    // Wound = 5
            1     // Save = 1 (FAIL) -> Damage 2 - 1 = 1W
        )
        var rIdx = 0
        val reducedDmgRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                val v = if (rIdx < reducedDmgRolls.size) reducedDmgRolls[rIdx] else 1
                rIdx++
                return v.coerceIn(from, until - 1)
            }
        }
        val reducedOutcome = TacticalRules.resolveAttack(
            singleShotEnemy, cent, listOf(singleShotEnemy, cent), WeaponMode.MAIN, openMap, reducedDmgRng
        )
        assertEquals(cent.totalWounds - 1, reducedOutcome.updatedTargets.first().totalWounds)

        //    Fail Ld (2+2=4 < 6) -> Save roll of 5 fails against AP-4 (no 5++), full 2W damage dealt!
        val failLdRolls = intArrayOf(
            2, 2, // Ld 2D6 = 4 < 6 (FAIL!)
            5,    // Hit = 5
            5,    // Wound = 5
            5     // Save = 5 (FAIL because regular 6+ needed without 5++) -> Full Damage 2W
        )
        var fIdx = 0
        val failLdRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                val v = if (fIdx < failLdRolls.size) failLdRolls[fIdx] else 1
                fIdx++
                return v.coerceIn(from, until - 1)
            }
        }
        val fullDmgOutcome = TacticalRules.resolveAttack(
            singleShotEnemy, cent, listOf(singleShotEnemy, cent), WeaponMode.MAIN, openMap, failLdRng
        )
        val failLdStep = fullDmgOutcome.logEntries.first().steps.first { it.phaseName == "LEADERSHIP" }
        assertEquals(0, failLdStep.passed)
        assertEquals(2, failLdStep.failed)
        assertEquals(cent.totalWounds - 2, fullDmgOutcome.updatedTargets.first().totalWounds)
    }

    @Test
    fun squadFormationRespectsTabletopBaseSizeAndNeverOverlapsBases() {
        val d28 = SquadFormation.effectiveBaseDiameterTiles(28)
        val d32 = SquadFormation.effectiveBaseDiameterTiles(32)
        val d40 = SquadFormation.effectiveBaseDiameterTiles(40)
        val d50 = SquadFormation.effectiveBaseDiameterTiles(50)
        assertTrue("Tabletop base diameters must increase strictly: 28 < 32 < 40 < 50", d28 < d32 && d32 < d40 && d40 < d50)

        // Check all squad sizes 2..20 across all common tabletop base sizes (regular & with leader)
        val baseSizesMm = listOf(28, 32, 40, 50)
        for (mm in baseSizesMm) {
            val baseDiam = SquadFormation.effectiveBaseDiameterTiles(mm)
            val leaderDiam = SquadFormation.effectiveBaseDiameterTiles(40)
            for (count in 2..20) {
                val regular = SquadFormation.computeOffsets(
                    count = count,
                    effectiveBaseDiamTiles = baseDiam,
                    hasAttachedLeader = false,
                    unitUid = "sq_${mm}_$count"
                )
                assertEquals(count, regular.size)
                for (i in 0 until regular.size) {
                    for (j in i + 1 until regular.size) {
                        val dist = hypot(regular[i].x - regular[j].x, regular[i].y - regular[j].y)
                        assertTrue(
                            "Bases overlap in ${mm}mm squad ($count models) between $i and $j: dist=$dist < baseDiam=$baseDiam",
                            dist >= baseDiam * 1.15f
                        )
                    }
                }

                val led = SquadFormation.computeOffsets(
                    count = count,
                    effectiveBaseDiamTiles = baseDiam,
                    hasAttachedLeader = true,
                    leaderBaseDiamTiles = leaderDiam,
                    unitUid = "led_${mm}_$count"
                )
                assertEquals(count, led.size)
                val minLeaderDist = (baseDiam + leaderDiam) * 0.5f * 1.15f
                for (i in 0 until led.size) {
                    val distToLeader = hypot(led[i].x, led[i].y)
                    assertTrue(
                        "Bodyguard $i overlaps attached leader in ${mm}mm squad ($count): dist=$distToLeader < $minLeaderDist",
                        distToLeader >= minLeaderDist
                    )
                    for (j in i + 1 until led.size) {
                        val dist = hypot(led[i].x - led[j].x, led[i].y - led[j].y)
                        assertTrue(
                            "Bodyguard bases overlap in led ${mm}mm squad ($count) between $i and $j: dist=$dist < baseDiam=$baseDiam",
                            dist >= baseDiam * 1.15f
                        )
                    }
                }
            }
        }

        // Verify actual GLB base footprint measurement prevents overlap for 6x Inner Circle Companions (40mm) & 6x Centurions (50mm)
        val iccMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.INNER_CIRCLE_COMPANION, "")
        assertTrue("Inner Circle Companion GLB should measure circular base footprint", iccMesh.baseFootprintDiameter > 0.25f)
        val iccVisualDiam = iccMesh.baseFootprintDiameter * 1.32f
        val iccEffDiam = SquadFormation.effectiveBaseDiameterTiles(40, iccVisualDiam)
        val iccOffsets = SquadFormation.computeOffsets(6, iccEffDiam, hasAttachedLeader = false, unitUid = "icc_6")
        for (i in 0 until iccOffsets.size) {
            for (j in i + 1 until iccOffsets.size) {
                val dist = hypot(iccOffsets[i].x - iccOffsets[j].x, iccOffsets[i].y - iccOffsets[j].y)
                assertTrue(
                    "6x Inner Circle Companion visual bases must not overlap: dist=$dist < visual=$iccVisualDiam",
                    dist >= iccVisualDiam * 1.10f
                )
            }
        }

        val centMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.DEVASTATOR_CENTURION, "")
        assertTrue("Devastator Centurion GLB should measure base footprint", centMesh.baseFootprintDiameter > 0.25f)
        val centVisualDiam = centMesh.baseFootprintDiameter * 1.20f
        val centEffDiam = SquadFormation.effectiveBaseDiameterTiles(50, centVisualDiam)
        assertTrue("50mm Centurion spacing base must exceed 40mm ICC spacing base", centEffDiam > d40)
        val centOffsets = SquadFormation.computeOffsets(6, centEffDiam, hasAttachedLeader = false, unitUid = "cent_6")
        for (i in 0 until centOffsets.size) {
            for (j in i + 1 until centOffsets.size) {
                val dist = hypot(centOffsets[i].x - centOffsets[j].x, centOffsets[i].y - centOffsets[j].y)
                assertTrue(
                    "6x Centurion bases must not overlap: dist=$dist < visual=$centVisualDiam",
                    dist >= centVisualDiam * 1.10f
                )
            }
        }
    }

    @Test
    fun invaderAtvMountedVehicleStatsWeaponsPassivesAndTabletopScale() {
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val atvTpl = byId.getValue("invader_atvs")
        assertEquals(65, atvTpl.points)
        assertEquals(1, atvTpl.squadSize)
        assertEquals(1, atvTpl.maxSquadSize)
        assertFalse(atvTpl.supportsReinforcedSquad)
        assertEquals(UnitRoleCategory.MOUNTED, atvTpl.category)
        assertEquals(80, atvTpl.baseDiameterMm)
        assertEquals(30, atvTpl.moveCm)
        assertEquals(6, atvTpl.toughness)
        assertEquals(3, atvTpl.save)
        assertEquals(8, atvTpl.woundsPerModel)

        val atv = BattleUnit(
            uid = "atv_1",
            template = atvTpl,
            faction = Faction.MARINES,
            x = 2,
            y = 5,
            facing = Facing.EAST,
            totalWounds = atvTpl.maxTotalWounds,
            maxTotalWounds = atvTpl.maxTotalWounds,
            moveCmLeft = atvTpl.moveCm.toFloat()
        )
        assertTrue(atv.canFireAllRanged)
        assertTrue(TacticalRules.isMonsterOrVehicle(atv))

        val marineTpl = byId.getValue("intercessors")
        val dreadTpl = byId.getValue("dreadnought")
        val enemyOutOfMelee = BattleUnit("e_open", marineTpl, Faction.BLACK_LEGION, 6, 5, Facing.WEST, marineTpl.maxTotalWounds, marineTpl.maxTotalWounds, 15f)
        val enemyInMelee = BattleUnit("e_melee", marineTpl, Faction.BLACK_LEGION, 12, 5, Facing.WEST, marineTpl.maxTotalWounds, marineTpl.maxTotalWounds, 15f)
        val friendlyEngager = BattleUnit("f_eng", marineTpl, Faction.MARINES, 13, 5, Facing.WEST, marineTpl.maxTotalWounds, marineTpl.maxTotalWounds, 15f)
        val enemyVehicle = BattleUnit("e_veh", dreadTpl, Faction.BLACK_LEGION, 6, 8, Facing.WEST, dreadTpl.maxTotalWounds, dreadTpl.maxTotalWounds, 20f)
        val all = listOf(atv, enemyOutOfMelee, enemyInMelee, friendlyEngager, enemyVehicle)

        // Shooting S5 vs T5 normally needs 4+, Invader ATV gains +1 wound roll (3+) only if target is not in melee
        assertEquals(3, TacticalRules.computeWoundRollNeeded(atv, enemyOutOfMelee, WeaponMode.MAIN, CoverTag.OPEN, false, all))
        assertEquals(4, TacticalRules.computeWoundRollNeeded(atv, enemyInMelee, WeaponMode.MAIN, CoverTag.OPEN, false, all))

        // Onslaught Gatling Cannon Devastating Wounds applies vs non-Monster/Vehicle, NOT vs Monster/Vehicle
        assertTrue(TacticalRules.weaponDevastatingWounds(atv, WeaponMode.MAIN, allUnits = all, target = enemyOutOfMelee))
        assertFalse(TacticalRules.weaponDevastatingWounds(atv, WeaponMode.MAIN, allUnits = all, target = enemyVehicle))

        // Melee without charge: AP0 D1; with successful charge: AP-2 D2
        assertEquals(0, TacticalRules.weaponAp(atv, WeaponMode.MELEE, isMeleeOverride = true, allUnits = all))
        val openMap = Array(16) { Array(16) { TerrainType.OPEN } }
        val adjacentEnemy = enemyOutOfMelee.copy(x = 3, y = 5)
        val chargedAtv = atv.copy(hasCharged = true)
        assertEquals(2, TacticalRules.weaponAp(chargedAtv, WeaponMode.MELEE, isMeleeOverride = true, allUnits = listOf(chargedAtv, adjacentEnemy)))
        val unchargedPreview = TacticalRules.canTarget(atv, adjacentEnemy, WeaponMode.MELEE, openMap, listOf(atv, adjacentEnemy))!!
        val chargedPreview = TacticalRules.canTarget(chargedAtv, adjacentEnemy, WeaponMode.MELEE, openMap, listOf(chargedAtv, adjacentEnemy))!!
        assertEquals(0, unchargedPreview.weaponAp)
        assertEquals(2, chargedPreview.weaponAp)
        assertTrue(chargedPreview.expectedTotalDamage > unchargedPreview.expectedTotalDamage)

        // Mesh loads cleanly from invaderatvs.glb with embedded texture and bounded triangle count
        val atvMesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.INVADER_ATV, "")
        assertTrue("Invader ATV mesh should have vertices", atvMesh.vertexCount > 0)
        assertTrue("Invader ATV GLB should load real high-poly geometry (not procedural fallback)", atvMesh.vertexCount > 50_000)
        assertTrue("Invader ATV GLB should cluster safely within mobile GPU budget", atvMesh.vertexCount <= 700_000)
        assertNotNull("Invader ATV GLB should preserve embedded texture", atvMesh.textureBytes)
        assertTrue("Invader ATV base footprint should be positive", atvMesh.baseFootprintDiameter > 0.5f)
    }

    @Test
    fun plaguebearersAlliesChaosStatsPassivesOcAuraAndArmyLimit() {
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val pbTpl = byId.getValue("plaguebearers")
        assertEquals(Faction.BLACK_LEGION, pbTpl.faction)
        assertEquals(UnitArchetype.PLAGUEBEARER, pbTpl.archetype)
        assertEquals(UnitRoleCategory.ALLIES_CHAOS, pbTpl.category)
        assertEquals(115, pbTpl.points)
        assertEquals(10, pbTpl.squadSize)
        assertEquals(12, pbTpl.moveCm) // M5"
        assertEquals(5, pbTpl.toughness)
        assertEquals(7, pbTpl.save)
        assertEquals(5, pbTpl.invulnSave)
        assertEquals(2, pbTpl.woundsPerModel)
        assertEquals(7, pbTpl.leadership)
        assertEquals(2, pbTpl.objectiveControl)
        assertEquals(32, pbTpl.baseDiameterMm)
        assertEquals(0, pbTpl.skillCooldown)
        assertEquals("Plaguesword", pbTpl.mainWeaponName)
        assertEquals(2, pbTpl.attacksPerModel)
        assertEquals(3, pbTpl.weaponSkill)
        assertEquals(4, pbTpl.strength)
        assertEquals(1, pbTpl.armorPen)
        assertEquals(1, pbTpl.damage)
        assertTrue(pbTpl.mainLethalHits)

        val pb = BattleUnit(
            uid = "pb_1",
            template = pbTpl,
            faction = Faction.BLACK_LEGION,
            x = 5,
            y = 5,
            facing = Facing.WEST,
            totalWounds = pbTpl.maxTotalWounds,
            maxTotalWounds = pbTpl.maxTotalWounds,
            moveCmLeft = pbTpl.moveCm.toFloat()
        )
        assertTrue(pb.isPlaguebearer)
        assertTrue(TacticalRules.weaponLethalHits(pb, WeaponMode.MAIN, isMelee = true))
        // 5++ invuln save takes priority over 7+ armor save even at AP0
        assertEquals(5 to true, TacticalRules.computeEffectiveSave(pb, 0, CoverTag.OPEN))
        // +1 Charge roll bonus
        assertEquals(1, TacticalRules.chargeRollBonus(pb, listOf(pb)))

        val marineTpl = byId.getValue("intercessors") // OC 2
        val enemyInMelee = BattleUnit("e_near", marineTpl, Faction.MARINES, 6, 5, Facing.EAST, marineTpl.maxTotalWounds, marineTpl.maxTotalWounds, 15f)
        val enemyOutOfMelee = BattleUnit("e_far", marineTpl, Faction.MARINES, 10, 5, Facing.EAST, marineTpl.maxTotalWounds, marineTpl.maxTotalWounds, 15f)
        val friendlyInMelee = BattleUnit("f_near", byId.getValue("legionaries"), Faction.BLACK_LEGION, 5, 6, Facing.WEST, 20, 20, 15f)
        val all = listOf(pb, enemyInMelee, enemyOutOfMelee, friendlyInMelee)

        // Plaguebearers reduce enemy OC by 1 only when in melee reach, and never reduce allies
        assertEquals(1, TacticalRules.ocReductionFromEnemyPlaguebearers(enemyInMelee, all))
        assertEquals(marineTpl.objectiveControl - 1, TacticalRules.effectiveObjectiveControl(enemyInMelee, all))
        assertEquals(0, TacticalRules.ocReductionFromEnemyPlaguebearers(enemyOutOfMelee, all))
        assertEquals(marineTpl.objectiveControl, TacticalRules.effectiveObjectiveControl(enemyOutOfMelee, all))
        assertEquals(0, TacticalRules.ocReductionFromEnemyPlaguebearers(friendlyInMelee, all))

        // Floor OC at 0 (never negative)
        val zeroOcTpl = byId.getValue("spore_mine")
        val zeroOcEnemy = BattleUnit("e_zero", zeroOcTpl, Faction.MARINES, 5, 4, Facing.EAST, zeroOcTpl.maxTotalWounds, zeroOcTpl.maxTotalWounds, 10f)
        assertEquals(0, TacticalRules.effectiveObjectiveControl(zeroOcEnemy, listOf(pb, zeroOcEnemy)))

        // Auto skill should not expose a manual active SKILL mode button
        assertFalse(TacticalRules.canUseMode(pb, WeaponMode.SKILL, all))

        // Max 3 Plaguebearers per army validation
        val validThree = com.example.viewmodel.SetupUiState(
            playerFaction = Faction.MARINES,
            enemyFaction = Faction.BLACK_LEGION,
            p1Roster = listOf(RosterSlot("m1", "intercessors")),
            p3Roster = listOf(
                RosterSlot("pb1", "plaguebearers"),
                RosterSlot("pb2", "plaguebearers"),
                RosterSlot("pb3", "plaguebearers")
            ),
            pointLimit = 1000
        )
        assertNull(validThree.validationWarning)
        assertTrue(validThree.canDeploy)

        val invalidFour = validThree.copy(
            p3Roster = validThree.p3Roster + RosterSlot("pb4", "plaguebearers")
        )
        assertNotNull(invalidFour.validationWarning)
        assertTrue(invalidFour.validationWarning!!.contains("Plaguebearers"))
        assertFalse(invalidFour.canDeploy)

        // Procedural fallback and GLB mesh check
        val sculpted = com.example.ui.battle.UnitMeshSculptor3D.build(UnitArchetype.PLAGUEBEARER)
        assertTrue("Procedural Plaguebearer fallback mesh should have vertices", sculpted.vertexCount > 0)
        val mesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.PLAGUEBEARER, "")
        assertTrue("Plaguebearer GLB should load real high-poly geometry", mesh.vertexCount > 50_000)
        assertNotNull("Plaguebearer GLB should preserve embedded texture", mesh.textureBytes)
    }

    @Test
    fun everyModelInUnitHas2CmMeleeReachAcrossSquadsAndLargeBases() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val titusTpl = byId.getValue("captain_titus") // 1 model, 40mm base (radius 0.50 tiles)
        val carnifexTpl = byId.getValue("carnifex") // 1 model, 105mm base (radius 1.3125 tiles)
        val pbTpl = byId.getValue("plaguebearers") // 10 models, 32mm base (radius 0.40 tiles)
        val marineTpl = byId.getValue("intercessors") // 5 models, 32mm base (radius 0.40 tiles)
        val atvTpl = byId.getValue("invader_atvs") // 1 model, 80mm base (radius 1.00 tile)

        // 1. Single-model exact 2.0 cm base-edge boundary (40mm vs 105mm base)
        val singleHero = BattleUnit("h1", titusTpl, Faction.MARINES, 5, 8, Facing.EAST, titusTpl.maxTotalWounds, titusTpl.maxTotalWounds, 15f)
        val carnifexCenterAt2Cm = 5.0f + 0.50f + 1.3125f + (2.0f / 3.0f) - 0.001f
        val carnifexIn = BattleUnit("c1", carnifexTpl, Faction.XENOS, 7, 8, Facing.WEST, carnifexTpl.maxTotalWounds, carnifexTpl.maxTotalWounds, 20f, worldX = carnifexCenterAt2Cm, worldY = 8.0f)
        val carnifexOut = carnifexIn.copy(worldX = carnifexCenterAt2Cm + 0.02f)

        assertTrue(TacticalRules.isWithinMeleeReach(singleHero, carnifexIn, listOf(singleHero, carnifexIn)))
        assertTrue(TacticalRules.isEngagedInMelee(singleHero, listOf(singleHero, carnifexIn)))
        assertTrue(TacticalRules.canTarget(singleHero, carnifexIn, WeaponMode.MELEE, openMap, listOf(singleHero, carnifexIn))!!.inRange)

        assertFalse(TacticalRules.isWithinMeleeReach(singleHero, carnifexOut, listOf(singleHero, carnifexOut)))
        assertFalse(TacticalRules.isEngagedInMelee(singleHero, listOf(singleHero, carnifexOut)))
        assertFalse(TacticalRules.canTarget(singleHero, carnifexOut, WeaponMode.MELEE, openMap, listOf(singleHero, carnifexOut))!!.inRange)

        // 2. Multi-model squad (10x Plaguebearers): center is far (> 3 tiles away), outer model reaches 2cm!
        val enemy = BattleUnit("m_tgt", marineTpl, Faction.MARINES, 12, 12, Facing.WEST, marineTpl.maxTotalWounds, marineTpl.maxTotalWounds, 15f)
        val pbBase = BattleUnit("pb_multi", pbTpl, Faction.BLACK_LEGION, 9, 12, Facing.EAST, pbTpl.maxTotalWounds, pbTpl.maxTotalWounds, 12f)
        val curGap = TacticalRules.minModelEdgeDistanceTiles(pbBase, pbBase.worldX, pbBase.worldY, enemy, listOf(pbBase, enemy))
        // Position Plaguebearers so min model edge gap is ~0.58 tiles (~1.74 cm <= 2.0 cm) while centers stay > 2.5 tiles apart
        val pbIn = pbBase.copy(worldX = pbBase.worldX + (curGap - 0.58f))
        assertTrue("Multi-model unit centers should be separated beyond single-model center reach", kotlin.math.hypot(pbIn.worldX - enemy.worldX, pbIn.worldY - enemy.worldY) > TacticalRules.MELEE_MAX_CENTER_TILES)
        assertTrue(TacticalRules.isWithinMeleeReach(pbIn, enemy, listOf(pbIn, enemy)))
        assertTrue(TacticalRules.isEngagedInMelee(enemy, listOf(pbIn, enemy)))
        assertEquals(enemy.template.objectiveControl - 1, TacticalRules.effectiveObjectiveControl(enemy, listOf(pbIn, enemy)))
        val pbAttackPreview = TacticalRules.canTarget(pbIn, enemy, WeaponMode.MAIN, openMap, listOf(pbIn, enemy))
        assertNotNull(pbAttackPreview)
        assertTrue(pbAttackPreview!!.inRange && pbAttackPreview.isMelee)
        val pbCounter = TacticalRules.resolveMeleeCounterAttack(pbIn, enemy, openMap, Random(5))
        assertNotNull(pbCounter)

        // Shift Plaguebearers 0.16 tiles further west (~2.22 cm > 2.0 cm) -> out of melee reach, no OC penalty, no melee target
        val pbOut = pbIn.copy(worldX = pbIn.worldX - 0.16f)
        assertFalse(TacticalRules.isWithinMeleeReach(pbOut, enemy, listOf(pbOut, enemy)))
        assertFalse(TacticalRules.isEngagedInMelee(enemy, listOf(pbOut, enemy)))
        assertEquals(enemy.template.objectiveControl, TacticalRules.effectiveObjectiveControl(enemy, listOf(pbOut, enemy)))
        assertFalse(TacticalRules.canTarget(pbOut, enemy, WeaponMode.MAIN, openMap, listOf(pbOut, enemy))?.inRange ?: false)

        // 3. Charge engagement spot for multi-model squad into 80mm Invader ATV lands within 2cm without overlapping bases
        val charger = BattleUnit("chg", marineTpl, Faction.MARINES, 2, 16, Facing.EAST, marineTpl.maxTotalWounds, marineTpl.maxTotalWounds, 0f)
        val atvTarget = BattleUnit("atv_t", atvTpl, Faction.BLACK_LEGION, 7, 16, Facing.WEST, atvTpl.maxTotalWounds, atvTpl.maxTotalWounds, 24f)
        val chargeSpot = TacticalRules.findChargeEngagementSpot(charger, atvTarget, listOf(charger, atvTarget), openMap)
        assertNotNull(chargeSpot)
        val endEdgeGap = TacticalRules.minModelEdgeDistanceTiles(charger, chargeSpot!!.destinationX, chargeSpot.destinationY, atvTarget, listOf(charger, atvTarget))
        assertTrue("Charge destination must place nearest model within 2cm", endEdgeGap <= TacticalRules.MELEE_REACH_TILES + 0.002f)
        assertTrue("Charge destination should not overlap model bases", endEdgeGap >= 0f)

        // 4. AI controller detects melee target from multi-model outer model reach
        val aiDecision = AiController.decideNextAction(Faction.BLACK_LEGION, listOf(pbIn, enemy), openMap)
        assertTrue("AI should attack from outer-model 2cm melee reach", aiDecision is AiDecision.Attack && aiDecision.targetUid == enemy.uid)
    }

    @Test
    fun multiModelSquadMoveAnchorsToLeadingModelInsteadOfCenter() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val centTpl = DefaultCatalog.defaultTemplates.first { it.id == "devastator_centurion" }.resolveSquadSize(6)
        val intercessorTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }

        // 6x Devastator Centurion has outer radius ~2.18 tiles (~6.5 cm) and M = 10 cm (3.33 tiles).
        // With 6.0 cm remaining (2.0 tiles), tapping 6.0 cm ahead of the frontmost model must succeed and advance the front model a full 6.0 cm!
        val centSquad = BattleUnit(
            uid = "cent_mv",
            template = centTpl,
            faction = Faction.MARINES,
            x = 6,
            y = 10,
            facing = Facing.EAST,
            totalWounds = centTpl.maxTotalWounds,
            maxTotalWounds = centTpl.maxTotalWounds,
            moveCmLeft = 6.0f
        )
        val frontLeadEast = TacticalRules.leadingModelProjectionTiles(centSquad, 1f, 0f, listOf(centSquad))
        assertTrue("6x Centurion formation must have significant leading offset (was $frontLeadEast)", frontLeadEast > 1.5f)

        val tapAhead6Cm = centSquad.worldX + frontLeadEast + 2.0f // 2.0 tiles = 6.0 cm past frontmost model
        val fullFrontPreview = TacticalRules.computeCmMovePreview(centSquad, tapAhead6Cm, centSquad.worldY, listOf(centSquad), openMap)
        assertNotNull("Tapping 6cm ahead of front model must succeed even when center-to-tap > moveCmLeft", fullFrontPreview)
        assertEquals(6.0f, fullFrontPreview!!.distanceCm, 0.05f)
        assertEquals(centSquad.worldX + 2.0f, fullFrontPreview.targetX, 0.05f)

        // Frontmost model at new center aligns with the tapped spot
        val newFrontX = fullFrontPreview.targetX + frontLeadEast
        assertEquals(tapAhead6Cm, newFrontX, 0.05f)

        // Tapping beyond moveCmLeft past the frontmost model is still rejected
        val tooFarPreview = TacticalRules.computeCmMovePreview(centSquad, tapAhead6Cm + 0.5f, centSquad.worldY, listOf(centSquad), openMap)
        assertNull("Moving frontmost model beyond moveCmLeft must still be blocked", tooFarPreview)

        // Small inward shift inside squad radius keeps center target behavior
        val tinyInward = TacticalRules.computeCmMovePreview(
            centSquad.copy(moveCmLeft = 10f),
            centSquad.worldX + 0.8f,
            centSquad.worldY,
            listOf(centSquad),
            openMap
        )
        assertNotNull(tinyInward)
        assertEquals(centSquad.worldX + 0.8f, tinyInward!!.targetX, 0.05f)

        // Single-model units still anchor from model center (leadProj == 0)
        val singleHero = BattleUnit(
            uid = "hero1",
            template = intercessorTpl.copy(squadSize = 1),
            faction = Faction.MARINES,
            x = 12,
            y = 12,
            facing = Facing.EAST,
            totalWounds = 5,
            maxTotalWounds = 5,
            moveCmLeft = 15f
        )
        assertEquals(0f, TacticalRules.leadingModelProjectionTiles(singleHero, 1f, 0f, listOf(singleHero)), 0.001f)
    }

    @Test
    fun perModelRangedAndHalfRangeUseNearestModelBaseEdge() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val intercessorTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" } // range = 5, Rapid Fire 1 at <= 2.5 edge tiles
        val pbTpl = DefaultCatalog.defaultTemplates.first { it.id == "plaguebearers" } // 10 models

        // Position 5x Intercessors (range 5) and 10x Plaguebearers so center-to-center is > 6.5 tiles (> range 5 + 0.45),
        // while nearest model base edges are 4.80 tiles apart (<= range 5).
        val shooters = BattleUnit(
            uid = "m_shoot",
            template = intercessorTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 12,
            facing = Facing.EAST,
            totalWounds = intercessorTpl.maxTotalWounds,
            maxTotalWounds = intercessorTpl.maxTotalWounds,
            moveCmLeft = 0f
        )
        val baseTargets = BattleUnit(
            uid = "pb_shoot",
            template = pbTpl,
            faction = Faction.BLACK_LEGION,
            x = 13,
            y = 12,
            facing = Facing.WEST,
            totalWounds = pbTpl.maxTotalWounds,
            maxTotalWounds = pbTpl.maxTotalWounds,
            moveCmLeft = 0f
        )
        val initialEdge = TacticalRules.minModelEdgeDistanceTiles(shooters, shooters.worldX, shooters.worldY, baseTargets, listOf(shooters, baseTargets))
        // Place Plaguebearers so nearest model edge is 4.80 tiles (<= 5.05) while center-to-center stays > 6.5 tiles
        val targetsInRange = baseTargets.copy(worldX = baseTargets.worldX + (4.80f - initialEdge))
        val centerDist = kotlin.math.hypot(shooters.worldX - targetsInRange.worldX, shooters.worldY - targetsInRange.worldY)
        assertTrue("Centers must be far beyond weapon range 5 ($centerDist)", centerDist > intercessorTpl.range + 1.5f)

        val rangedPreview = TacticalRules.canTarget(shooters, targetsInRange, WeaponMode.MAIN, openMap, listOf(shooters, targetsInRange))
        assertNotNull(rangedPreview)
        assertTrue("Shooting must succeed when any model base edge is within range", rangedPreview!!.inRange)
        assertTrue(rangedPreview.hasLos)

        // AI controller also finds and fires at outer-model ranged target
        val aiShot = AiController.decideNextAction(Faction.MARINES, listOf(shooters, targetsInRange), openMap)
        assertTrue("AI must shoot when nearest model edge is in range", aiShot is AiDecision.Attack && aiShot.targetUid == targetsInRange.uid)

        // Shift targets 0.40 tiles farther East -> nearest edge ~5.20 > 5.05 -> out of range
        val targetsOutOfRange = targetsInRange.copy(worldX = targetsInRange.worldX + 0.40f)
        val outPreview = TacticalRules.canTarget(shooters, targetsOutOfRange, WeaponMode.MAIN, openMap, listOf(shooters, targetsOutOfRange))
        assertFalse("Shooting beyond nearest model base edge must fail", outPreview!!.inRange)

        // Rapid Fire 2 (Centurion Heavy Bolter range 6 -> half-range <= 3.0) triggers from nearest model edge even if unit centers stay > 5 tiles apart
        val centTpl = DefaultCatalog.defaultTemplates.first { it.id == "devastator_centurion" }
        val centShooters = BattleUnit(
            uid = "cent_shoot",
            template = centTpl,
            faction = Faction.MARINES,
            x = 5,
            y = 12,
            facing = Facing.EAST,
            totalWounds = centTpl.maxTotalWounds,
            maxTotalWounds = centTpl.maxTotalWounds,
            moveCmLeft = 0f
        )
        val edgeToCent = TacticalRules.minModelEdgeDistanceTiles(centShooters, centShooters.worldX, centShooters.worldY, baseTargets, listOf(centShooters, baseTargets))
        val targetsHalfRange = baseTargets.copy(worldX = baseTargets.worldX + (2.75f - edgeToCent))
        assertTrue("Centers stay beyond half range 3.0", kotlin.math.hypot(centShooters.worldX - targetsHalfRange.worldX, centShooters.worldY - targetsHalfRange.worldY) > 4.5f)
        val halfPreview = TacticalRules.canTarget(centShooters, targetsHalfRange, WeaponMode.MAIN, openMap, listOf(centShooters, targetsHalfRange))!!
        assertTrue(halfPreview.inRange)
        assertEquals(2, halfPreview.rapidFireBonus)
        assertEquals(15, halfPreview.attacksCount) // 3 models * (3 base + 2 rapid fire)
    }

    @Test
    fun chaosBikersCatalogStatsLoadoutSwitchingAndMaxThreeLimit() {
        val bikers = DefaultCatalog.defaultTemplates.first { it.id == "chaos_bikers" }
        assertEquals(Faction.BLACK_LEGION, bikers.faction)
        assertEquals(UnitArchetype.CHAOS_BIKER, bikers.archetype)
        assertEquals(UnitRoleCategory.MOUNTED, bikers.category)
        assertEquals(30, bikers.moveCm) // M 12"
        assertEquals(6, bikers.toughness)
        assertEquals(3, bikers.save)
        assertEquals(3, bikers.woundsPerModel)
        assertEquals(6, bikers.leadership)
        assertEquals(2, bikers.objectiveControl)
        assertEquals(3, bikers.squadSize)
        assertEquals(3, bikers.startingSquadSize)
        assertEquals(6, bikers.maxSquadSize)
        assertEquals(75, bikers.baseDiameterMm)
        assertEquals(70, bikers.points)
        assertEquals("Dark Pacts", bikers.passiveName)
        assertEquals(0, bikers.skillCooldown)

        // Combi-bolter main weapon
        assertTrue(bikers.isRangedMain)
        assertEquals("Combi-bolter", bikers.mainWeaponName)
        assertEquals(8, bikers.range) // 24"
        assertEquals(2, bikers.attacksPerModel)
        assertEquals(3, bikers.ballisticSkill)
        assertEquals(5, bikers.strength)
        assertEquals(1, bikers.armorPen)
        assertEquals(1, bikers.damage)
        assertEquals(2, bikers.mainRapidFire)

        // Default loadout: Plasma gun + Bolt pistol + Close combat weapon
        assertEquals(com.example.model.ChaosBikerWeaponChoice.PLASMA_GUN, bikers.chaosBikerWeapon)
        val plasma = bikers.auxRangedProfile
        assertNotNull(plasma)
        assertEquals("Plasma gun", plasma!!.name)
        assertEquals(8, plasma.range)
        assertEquals(1, plasma.attacksPerModel)
        assertEquals(3, plasma.skill)
        assertEquals(7, plasma.strength)
        assertEquals(2, plasma.armorPen)
        assertEquals(1, plasma.damage)
        assertEquals(1, plasma.rapidFire)
        assertTrue(plasma.hasSupercharge)
        assertEquals(8, plasma.superchargeStrength)
        assertEquals(3, plasma.superchargeArmorPen)
        assertEquals(2, plasma.superchargeDamage)
        assertTrue(plasma.superchargeHazardous)

        assertEquals("Bolt pistol", bikers.pistolWeaponName)
        assertEquals(3, bikers.pistolRange) // 12"
        assertEquals(1, bikers.pistolAttacks)
        assertEquals(4, bikers.pistolStrength)
        assertEquals(0, bikers.pistolArmorPen)
        assertEquals(1, bikers.pistolDamage)

        assertEquals("Close combat weapon", bikers.meleeWeaponName)
        assertEquals(3, bikers.meleeAttacks)
        assertEquals(3, bikers.meleeWeaponSkill)
        assertEquals(4, bikers.meleeStrength)
        assertEquals(0, bikers.meleeArmorPen)
        assertEquals(1, bikers.meleeDamage)

        val defaultUnit = BattleUnit(
            uid = "cb_def",
            template = bikers,
            faction = Faction.BLACK_LEGION,
            x = 4,
            y = 10,
            facing = Facing.EAST,
            totalWounds = bikers.maxTotalWounds,
            maxTotalWounds = bikers.maxTotalWounds,
            moveCmLeft = bikers.moveCm.toFloat()
        )
        assertTrue(defaultUnit.canFireAllRanged)
        assertTrue(bikers.hasAnySuperchargeWeapon)

        // Switch loadout to Astartes chainsword
        val chainswordBikers = bikers.resolveWeaponOption(com.example.model.ChaosBikerWeaponChoice.CHAINSWORD.name)
        assertEquals(com.example.model.ChaosBikerWeaponChoice.CHAINSWORD, chainswordBikers.chaosBikerWeapon)
        assertNull(chainswordBikers.auxRangedProfile)
        assertEquals(0, chainswordBikers.pistolDamage)
        assertEquals(0, chainswordBikers.pistolRange)
        assertEquals("Astartes chainsword", chainswordBikers.meleeWeaponName)
        assertEquals(4, chainswordBikers.meleeAttacks)
        assertEquals(3, chainswordBikers.meleeWeaponSkill)
        assertEquals(5, chainswordBikers.meleeStrength)
        assertEquals(1, chainswordBikers.meleeArmorPen)
        assertEquals(1, chainswordBikers.meleeDamage)
        assertFalse(chainswordBikers.hasAnySuperchargeWeapon)

        // Max 3 Chaos Bikers per army in SetupUiState
        val validThree = com.example.viewmodel.SetupUiState(
            playerFaction = Faction.BLACK_LEGION,
            enemyFaction = Faction.MARINES,
            p1Roster = listOf(
                RosterSlot("cb1", "chaos_bikers"),
                RosterSlot("cb2", "chaos_bikers"),
                RosterSlot("cb3", "chaos_bikers")
            ),
            p3Roster = listOf(RosterSlot("m1", "intercessors")),
            pointLimit = 1000
        )
        assertNull(validThree.validationWarning)
        assertTrue(validThree.canDeploy)

        val invalidFour = validThree.copy(
            p1Roster = validThree.p1Roster + RosterSlot("cb4", "chaos_bikers")
        )
        assertNotNull(invalidFour.validationWarning)
        assertTrue(invalidFour.validationWarning!!.contains("Chaos Bikers"))
        assertFalse(invalidFour.canDeploy)

        // 3D fallback & GLB mesh load
        val sculpted = com.example.ui.battle.UnitMeshSculptor3D.build(UnitArchetype.CHAOS_BIKER)
        assertTrue("Procedural Chaos Biker mesh should have vertices", sculpted.vertexCount > 0)
        val mesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.CHAOS_BIKER, "")
        assertTrue("Chaos Bikers GLB should load real high-poly geometry", mesh.vertexCount > 10_000)
    }

    @Test
    fun chaosBikersAutoChargeStrengthAndDarkPactsWork() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val bikersTpl = DefaultCatalog.defaultTemplates.first { it.id == "chaos_bikers" }
        val chainswordTpl = bikersTpl.resolveWeaponOption(com.example.model.ChaosBikerWeaponChoice.CHAINSWORD.name)
        val targetTpl = DefaultCatalog.defaultTemplates.first { it.id == "intercessors" }

        val target = BattleUnit(
            uid = "m_cb_tgt",
            template = targetTpl,
            faction = Faction.MARINES,
            x = 6,
            y = 10,
            facing = Facing.WEST,
            totalWounds = 20,
            maxTotalWounds = 20,
            moveCmLeft = 0f
        )
        val uncharged = BattleUnit(
            uid = "cb_1",
            template = chainswordTpl,
            faction = Faction.BLACK_LEGION,
            x = 4,
            y = 10,
            facing = Facing.EAST,
            totalWounds = chainswordTpl.maxTotalWounds,
            maxTotalWounds = chainswordTpl.maxTotalWounds,
            moveCmLeft = chainswordTpl.moveCm.toFloat(),
            hasCharged = false
        )
        val edgeGap = TacticalRules.minModelEdgeDistanceTiles(uncharged, uncharged.worldX, uncharged.worldY, target, listOf(uncharged, target))
        val inMeleeNoCharge = uncharged.copy(worldX = uncharged.worldX + (edgeGap - 0.35f))

        assertTrue(TacticalRules.hasDarkPactPassive(inMeleeNoCharge))
        assertFalse(TacticalRules.canUseMode(inMeleeNoCharge, WeaponMode.SKILL, listOf(inMeleeNoCharge, target)))

        val basePreview = TacticalRules.canTarget(inMeleeNoCharge, target, WeaponMode.MAIN, openMap, listOf(inMeleeNoCharge, target))!!
        assertTrue(basePreview.isMelee)
        assertEquals(5, basePreview.weaponStrength) // Base Chainsword S5
        assertEquals(1, basePreview.weaponAp)

        val charged = inMeleeNoCharge.copy(hasCharged = true)
        val chargedPreview = TacticalRules.canTarget(charged, target, WeaponMode.MAIN, openMap, listOf(charged, target))!!
        assertTrue(chargedPreview.isMelee)
        assertEquals(6, chargedPreview.weaponStrength) // Auto +1S on Charge -> S6
        assertEquals(1, chargedPreview.weaponAp) // AP stays -1 (only +1S)
        assertEquals(6, TacticalRules.weaponStrength(charged, WeaponMode.MELEE))
        assertEquals(5, TacticalRules.weaponStrength(inMeleeNoCharge, WeaponMode.MAIN, isMeleeOverride = false)) // Uncharged ranged Combi-bolter S5
        assertEquals(6, TacticalRules.weaponStrength(charged, WeaponMode.MAIN)) // Charged MAIN routes to melee S6

        // Plasma Gun loadout: Close combat weapon S4 -> S5 on Charge (AP 0 unchanged)
        val plasmaUncharged = BattleUnit(
            uid = "cb_plasma",
            template = bikersTpl,
            faction = Faction.BLACK_LEGION,
            x = 4,
            y = 10,
            facing = Facing.EAST,
            totalWounds = bikersTpl.maxTotalWounds,
            maxTotalWounds = bikersTpl.maxTotalWounds,
            moveCmLeft = bikersTpl.moveCm.toFloat(),
            hasCharged = false
        )
        val plasmaEdgeGap = TacticalRules.minModelEdgeDistanceTiles(plasmaUncharged, plasmaUncharged.worldX, plasmaUncharged.worldY, target, listOf(plasmaUncharged, target))
        val plasmaInMelee = plasmaUncharged.copy(worldX = plasmaUncharged.worldX + (plasmaEdgeGap - 0.35f), hasCharged = true)
        val plasmaChargedPreview = TacticalRules.canTarget(plasmaInMelee, target, WeaponMode.MAIN, openMap, listOf(plasmaInMelee, target))!!
        assertTrue(plasmaChargedPreview.isMelee)
        assertEquals(5, plasmaChargedPreview.weaponStrength)
        assertEquals(0, plasmaChargedPreview.weaponAp)
    }

    @Test
    fun superchargeButtonBoostsStatsAndTriggersHazardousMortalWoundsAcrossAllUnits() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }

        val bikersTpl = byId.getValue("chaos_bikers")
        val hellblastersTpl = byId.getValue("hellblasters")
        val chaosLordTpl = byId.getValue("chaos_lord")
        val guardsmenTpl = byId.getValue("traitor_guardsmen").resolveWeaponOption("LASGUN|PLASMAGUN")
        val marineTarget = BattleUnit(
            uid = "m_sc_tgt",
            template = byId.getValue("carnifex"),
            faction = Faction.XENOS,
            x = 10,
            y = 10,
            facing = Facing.WEST,
            totalWounds = 30,
            maxTotalWounds = 30,
            moveCmLeft = 0f,
            ownerPlayerId = "AI"
        )

        val bikers = BattleUnit("cb_sc", bikersTpl, Faction.BLACK_LEGION, 4, 10, Facing.EAST, bikersTpl.maxTotalWounds, bikersTpl.maxTotalWounds, 30f, superchargeEnabled = true, ownerPlayerId = "p1")
        val hellblasters = BattleUnit("hb_sc", hellblastersTpl, Faction.MARINES, 4, 10, Facing.EAST, hellblastersTpl.maxTotalWounds, hellblastersTpl.maxTotalWounds, 15f, superchargeEnabled = true, ownerPlayerId = "p1")
        val chaosLord = BattleUnit("cl_sc", chaosLordTpl.resolveWeaponOption(com.example.model.ChaosLordWeaponChoice.HAMMER_PISTOL.name), Faction.BLACK_LEGION, 7, 10, Facing.EAST, chaosLordTpl.maxTotalWounds, chaosLordTpl.maxTotalWounds, 15f, superchargeEnabled = true, ownerPlayerId = "p1")
        val guardsmen = BattleUnit("tg_sc", guardsmenTpl, Faction.BLACK_LEGION, 4, 10, Facing.EAST, guardsmenTpl.maxTotalWounds, guardsmenTpl.maxTotalWounds, 15f, superchargeEnabled = true, ownerPlayerId = "p1")

        // Supercharge checks across all 4 units
        assertTrue(TacticalRules.weaponHasSupercharge(bikers, WeaponMode.AUX_RANGED))
        assertFalse(TacticalRules.weaponHasSupercharge(bikers, WeaponMode.MAIN))
        assertEquals(8, TacticalRules.weaponStrength(bikers, WeaponMode.AUX_RANGED))
        assertEquals(3, TacticalRules.weaponAp(bikers, WeaponMode.AUX_RANGED))
        assertTrue(TacticalRules.weaponHazardous(bikers, WeaponMode.AUX_RANGED))
        assertEquals(bikers.aliveModels, TacticalRules.hazardousWeaponCount(bikers, WeaponMode.AUX_RANGED))

        val bikerAuxPreview = TacticalRules.canTarget(bikers, marineTarget, WeaponMode.AUX_RANGED, openMap, listOf(bikers, marineTarget))!!
        assertEquals(6, bikerAuxPreview.attacksCount)
        assertTrue(bikerAuxPreview.superchargeApplied)
        assertTrue(bikerAuxPreview.hazardous)

        assertTrue(TacticalRules.weaponHasSupercharge(hellblasters, WeaponMode.MAIN))
        assertTrue(TacticalRules.weaponHasSupercharge(hellblasters, WeaponMode.PISTOL))
        assertEquals(8, TacticalRules.weaponStrength(hellblasters, WeaponMode.MAIN))
        assertEquals(3, TacticalRules.weaponAp(hellblasters, WeaponMode.MAIN))
        assertTrue(TacticalRules.weaponHazardous(hellblasters, WeaponMode.MAIN))

        assertTrue(TacticalRules.weaponHasSupercharge(chaosLord, WeaponMode.PISTOL))
        assertEquals(8, TacticalRules.weaponStrength(chaosLord, WeaponMode.PISTOL))
        assertEquals(3, TacticalRules.weaponAp(chaosLord, WeaponMode.PISTOL))
        assertTrue(TacticalRules.weaponHazardous(chaosLord, WeaponMode.PISTOL))
        val lordPistolPreview = TacticalRules.canTarget(chaosLord, marineTarget, WeaponMode.PISTOL, openMap, listOf(chaosLord, marineTarget))!!
        assertTrue(lordPistolPreview.superchargeApplied)
        assertTrue(lordPistolPreview.hazardous)

        assertTrue(TacticalRules.weaponHasSupercharge(guardsmen, WeaponMode.AUX_RANGED))
        assertEquals(8, TacticalRules.weaponStrength(guardsmen, WeaponMode.AUX_RANGED))
        assertEquals(3, TacticalRules.weaponAp(guardsmen, WeaponMode.AUX_RANGED))
        assertTrue(TacticalRules.weaponHazardous(guardsmen, WeaponMode.AUX_RANGED))
        assertEquals(1, TacticalRules.hazardousWeaponCount(guardsmen, WeaponMode.AUX_RANGED))
        val tgAuxPreview = TacticalRules.canTarget(guardsmen, marineTarget, WeaponMode.AUX_RANGED, openMap, listOf(guardsmen, marineTarget))!!
        assertTrue(tgAuxPreview.superchargeApplied)
        assertTrue(tgAuxPreview.hazardous)

        // Deterministic Supercharge D2 & Hazardous check: pass Dark Pact (4+3=7 >= 6),
        // shot 1 hits with 6 (Lethal auto-wound), target fails Save (1) -> deals 2 damage (D2 Supercharge!), shots 2-3 miss (2),
        // Hazardous D6 rolls [1, 4, 2] -> one 1 -> 3 Mortal Wounds (9W -> 6W)!
        val hazRolls = intArrayOf(
            4, 3, // Dark Pact 2D6 = 7 (pass 6+)
            6, 1, // Shot 1: Hit=6 (Lethal auto-wound), Save=1 (fail -> D2 = 2 damage)
            2, 2, 2, 2, 2, // Shots 2, 3, 4, 5, 6 miss (BS 3+)
            1, 4, 2  // 3 Hazardous D6 rolls: one 1 -> 3 MW!
        )
        var hazIdx = 0
        val hazRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                val v = if (hazIdx < hazRolls.size) hazRolls[hazIdx] else 4
                hazIdx++
                return v.coerceIn(from, until - 1)
            }
        }
        val hazOutcome = TacticalRules.resolveAttack(
            attacker = bikers,
            primaryTarget = marineTarget,
            allUnits = listOf(bikers, marineTarget),
            mode = WeaponMode.AUX_RANGED,
            map = openMap,
            rng = hazRng,
            darkPactChoice = com.example.model.DarkPactChoice.LETHAL_HITS
        )
        assertEquals(2, hazOutcome.totalDamageDealt) // D2 Supercharge damage!
        assertEquals(6, hazOutcome.updatedAttacker.totalWounds) // 9W - 3 MW = 6W
        val hazStep = hazOutcome.logEntries.first().steps.firstOrNull { it.phaseName == "HAZARDOUS" }
        assertNotNull(hazStep)
        assertEquals(3, hazStep!!.rolled)
        assertEquals(1, hazStep.failed)

        // When superchargeEnabled = false, Hazardous is NOT rolled and base D1 stats apply
        val stdBikers = bikers.copy(superchargeEnabled = false)
        assertFalse(TacticalRules.weaponHazardous(stdBikers, WeaponMode.AUX_RANGED))
        assertEquals(7, TacticalRules.weaponStrength(stdBikers, WeaponMode.AUX_RANGED))
        assertEquals(2, TacticalRules.weaponAp(stdBikers, WeaponMode.AUX_RANGED))
        val stdAuxPreview = TacticalRules.canTarget(stdBikers, marineTarget, WeaponMode.AUX_RANGED, openMap, listOf(stdBikers, marineTarget))!!
        assertFalse(stdAuxPreview.superchargeApplied)
        assertFalse(stdAuxPreview.hazardous)
        var stdIdx = 0
        val stdRolls = intArrayOf(4, 3, 6, 1, 2, 2)
        val stdRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                val v = if (stdIdx < stdRolls.size) stdRolls[stdIdx] else 4
                stdIdx++
                return v.coerceIn(from, until - 1)
            }
        }
        val stdOutcome = TacticalRules.resolveAttack(
            attacker = stdBikers,
            primaryTarget = marineTarget,
            allUnits = listOf(stdBikers, marineTarget),
            mode = WeaponMode.AUX_RANGED,
            map = openMap,
            rng = stdRng,
            darkPactChoice = com.example.model.DarkPactChoice.LETHAL_HITS
        )
        assertEquals(1, stdOutcome.totalDamageDealt) // Standard Plasma gun D1!
        assertEquals(9, stdOutcome.updatedAttacker.totalWounds) // No Hazardous damage!
        assertNull(stdOutcome.logEntries.first().steps.firstOrNull { it.phaseName == "HAZARDOUS" })
    }

    @Test
    fun bloodSlaughtererStatsSerializationAndMaxThreeCapWork() {
        val bs = DefaultCatalog.defaultTemplates.first { it.id == "blood_slaughterer" }
        assertEquals("Blood Slaughterer", bs.name)
        assertEquals(Faction.BLACK_LEGION, bs.faction)
        assertEquals(UnitArchetype.BLOOD_SLAUGHTERER, bs.archetype)
        assertEquals(UnitRoleCategory.VEHICLE_MONSTER, bs.category)
        assertEquals(160, bs.points)
        assertEquals(1, bs.squadSize)
        assertEquals(30, bs.moveCm) // M12"
        assertEquals(9, bs.toughness)
        assertEquals(3, bs.save)
        assertEquals(5, bs.invulnSave)
        assertEquals(10, bs.woundsPerModel)
        assertEquals(6, bs.leadership)
        assertEquals(3, bs.objectiveControl)
        assertEquals(100, bs.baseDiameterMm)
        assertEquals("Dark Pacts", bs.passiveName)

        // Ranged weapon: Impaler harpoon Range 12" (4 tiles), A1, BS3+, S12, AP-2, D3, Anti-MONSTER 2+, Anti-VEHICLE 2+, Impaled
        assertEquals("Impaler harpoon", bs.mainWeaponName)
        assertEquals(4, bs.range)
        assertEquals(1, bs.attacksPerModel)
        assertEquals(3, bs.ballisticSkill)
        assertEquals(12, bs.strength)
        assertEquals(2, bs.armorPen)
        assertEquals(3, bs.damage)
        assertEquals(2, bs.mainAntiMonster)
        assertEquals(2, bs.mainAntiVehicle)
        assertTrue(bs.mainImpaled)

        // Melee weapon: Slaughter blade A5, WS3+, S12, AP-3, D3
        assertEquals("Slaughter blade", bs.meleeWeaponName)
        assertEquals(5, bs.meleeAttacks)
        assertEquals(3, bs.meleeWeaponSkill)
        assertEquals(12, bs.meleeStrength)
        assertEquals(3, bs.meleeArmorPen)
        assertEquals(3, bs.meleeDamage)

        // Included in default Black Legion roster
        assertTrue(DefaultCatalog.defaultBlackLegionRoster().any { it.templateId == "blood_slaughterer" })

        // Max 3 Blood Slaughterers per army in SetupUiState
        val validThree = com.example.viewmodel.SetupUiState(
            playerFaction = Faction.BLACK_LEGION,
            enemyFaction = Faction.MARINES,
            p1Roster = listOf(
                RosterSlot("bs1", "blood_slaughterer"),
                RosterSlot("bs2", "blood_slaughterer"),
                RosterSlot("bs3", "blood_slaughterer")
            ),
            p3Roster = listOf(RosterSlot("m1", "intercessors")),
            pointLimit = 1000
        )
        assertNull(validThree.validationWarning)
        assertTrue(validThree.canDeploy)

        val invalidFour = validThree.copy(
            p1Roster = validThree.p1Roster + RosterSlot("bs4", "blood_slaughterer")
        )
        assertNotNull(invalidFour.validationWarning)
        assertTrue(invalidFour.validationWarning!!.contains("Blood Slaughterer"))
        assertFalse(invalidFour.canDeploy)

        // 3D GLB mesh load (decimated Blood.Slaughterer.glb with embedded texture & UVs, no fallback)
        com.example.ui.battle.MeshCatalog3D.evictUnitMesh(UnitArchetype.BLOOD_SLAUGHTERER, "")
        val mesh = com.example.ui.battle.MeshCatalog3D.getUnitMesh(UnitArchetype.BLOOD_SLAUGHTERER, "")
        assertTrue("Blood Slaughterer GLB should load real high-detail geometry (got ${mesh.vertexCount})", mesh.vertexCount > 200_000)
        assertNotNull("Blood.Slaughterer.glb embedded baseColorTexture should load", mesh.textureBytes)
        assertNotNull("Blood.Slaughterer.glb UV coordinates should load", mesh.texCoords)
        assertEquals(0, mesh.data.size % 10)
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var i = 0
        while (i < mesh.data.size) {
            val y = mesh.data[i + 1]
            assertTrue(mesh.data[i].isFinite() && y.isFinite() && mesh.data[i + 2].isFinite())
            if (y < minY) minY = y
            if (y > maxY) maxY = y
            i += 10
        }
        assertEquals(0f, minY, 0.005f)
        assertEquals(1.06f, maxY - minY, 0.02f)
    }

    @Test
    fun bloodSlaughtererAutoAdvanceImpalerHarpoonAntiTagsAndImpaledWork() {
        val openMap = Array(MapGenerator.GRID_H) { Array(MapGenerator.GRID_W) { TerrainType.OPEN } }
        val byId = DefaultCatalog.defaultTemplates.associateBy { it.id }
        val bsTpl = byId.getValue("blood_slaughterer")
        val carnifexTpl = byId.getValue("carnifex")
        val dreadTpl = byId.getValue("dreadnought")
        val marineTpl = byId.getValue("intercessors")

        val slaughterer = BattleUnit(
            uid = "bs_1",
            template = bsTpl,
            faction = Faction.BLACK_LEGION,
            x = 4,
            y = 10,
            facing = Facing.EAST,
            totalWounds = bsTpl.maxTotalWounds,
            maxTotalWounds = bsTpl.maxTotalWounds,
            moveCmLeft = bsTpl.moveCm.toFloat(),
            ownerPlayerId = "p1"
        )
        val carnifex = BattleUnit(
            uid = "mon_1",
            template = carnifexTpl,
            faction = Faction.XENOS,
            x = 7,
            y = 10,
            facing = Facing.WEST,
            totalWounds = carnifexTpl.maxTotalWounds,
            maxTotalWounds = carnifexTpl.maxTotalWounds,
            moveCmLeft = carnifexTpl.moveCm.toFloat(),
            ownerPlayerId = "AI"
        )
        val dread = BattleUnit(
            uid = "veh_1",
            template = dreadTpl,
            faction = Faction.MARINES,
            x = 7,
            y = 12,
            facing = Facing.WEST,
            totalWounds = dreadTpl.maxTotalWounds,
            maxTotalWounds = dreadTpl.maxTotalWounds,
            moveCmLeft = dreadTpl.moveCm.toFloat(),
            ownerPlayerId = "AI"
        )
        val infantry = BattleUnit(
            uid = "inf_1",
            template = marineTpl,
            faction = Faction.MARINES,
            x = 7,
            y = 8,
            facing = Facing.WEST,
            totalWounds = marineTpl.maxTotalWounds,
            maxTotalWounds = marineTpl.maxTotalWounds,
            moveCmLeft = marineTpl.moveCm.toFloat(),
            ownerPlayerId = "AI"
        )

        // Dark Pacts passive active; Relentless Slaughter is auto-only (no SKILL button)
        assertTrue(TacticalRules.hasDarkPactPassive(slaughterer))
        assertFalse(TacticalRules.canUseMode(slaughterer, WeaponMode.SKILL, listOf(slaughterer, carnifex)))

        // Auto Advance: no Advance roll, +6" (6f cm) even if impaled
        val autoAdv = TacticalRules.resolveAdvance(slaughterer, Random(1))
        assertTrue(autoAdv.isAutoNoRoll)
        assertEquals(6, autoAdv.roll)
        assertEquals(6f, autoAdv.bonusCm, 0.01f)
        val impaledSlaughterer = slaughterer.copy(impaledTurnsLeft = 1)
        val autoAdvWhileImpaled = TacticalRules.resolveAdvance(impaledSlaughterer, Random(1))
        assertTrue(autoAdvWhileImpaled.isAutoNoRoll)
        assertEquals(6f, autoAdvWhileImpaled.bonusCm, 0.01f)

        // Impaler harpoon TargetPreview: Anti-MONSTER 2+ & Anti-VEHICLE 2+ & Impaled vs Monster/Vehicle
        val vsMonster = TacticalRules.canTarget(slaughterer, carnifex, WeaponMode.MAIN, openMap, listOf(slaughterer, carnifex))!!
        assertEquals(2, vsMonster.woundRollNeeded)
        assertTrue(vsMonster.antiMonsterTriggered)
        assertFalse(vsMonster.antiVehicleTriggered)
        assertTrue(vsMonster.impaledTriggered)

        val vsVehicle = TacticalRules.canTarget(slaughterer, dread, WeaponMode.MAIN, openMap, listOf(slaughterer, dread))!!
        assertEquals(2, vsVehicle.woundRollNeeded)
        assertFalse(vsVehicle.antiMonsterTriggered)
        assertTrue(vsVehicle.antiVehicleTriggered)
        assertTrue(vsVehicle.impaledTriggered)

        val vsInfantry = TacticalRules.canTarget(slaughterer, infantry, WeaponMode.MAIN, openMap, listOf(slaughterer, infantry))!!
        assertEquals(2, vsInfantry.woundRollNeeded) // S12 vs T4 = 2+ normally
        assertFalse(vsInfantry.antiMonsterTriggered)
        assertFalse(vsInfantry.antiVehicleTriggered)
        assertFalse(vsInfantry.impaledTriggered)

        // Deterministic attack against Dreadnought (T10, Sv 2+):
        // Dark Pact (4+3=7 pass 6+), Hit=4 (pass BS3+), Wound=2 (Anti-VEHICLE 2+ triggers!), Save=5 (2+ + AP-2 = 4+, pass so 0 dmg, still HIT -> Impaled applies!)
        val rolls = intArrayOf(4, 3, 4, 2, 5)
        var idx = 0
        val detRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int {
                val v = if (idx < rolls.size) rolls[idx] else 4
                idx++
                return v.coerceIn(from, until - 1)
            }
        }
        val outcome = TacticalRules.resolveAttack(
            attacker = slaughterer,
            primaryTarget = dread,
            allUnits = listOf(slaughterer, dread),
            mode = WeaponMode.MAIN,
            map = openMap,
            rng = detRng,
            darkPactChoice = com.example.model.DarkPactChoice.SUSTAINED_HITS_1
        )
        assertEquals(1, outcome.hits)
        val updatedDread = outcome.updatedTargets.first { it.uid == dread.uid }
        assertEquals(1, updatedDread.impaledTurnsLeft)
        assertEquals(-2, TacticalRules.chargeRollBonus(updatedDread))
        assertNotNull(outcome.logEntries.first().steps.firstOrNull { it.phaseName == "IMPALED" })

        // Impaled penalizes normal unit's Advance roll by -2 (min 0) and serializes cleanly
        val impaledAdv = TacticalRules.resolveAdvance(updatedDread, object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(from: Int, until: Int): Int = 4
        })
        assertFalse(impaledAdv.isAutoNoRoll)
        assertTrue(impaledAdv.impaledPenalty)
        assertEquals(4, impaledAdv.rawRoll)
        assertEquals(2, impaledAdv.roll)
        assertEquals(2f, impaledAdv.bonusCm, 0.01f)

        // Verify RTDB round-trip for Blood Slaughterer template fields, impaledTurnsLeft, and TargetPreview flags
        val hostState = com.example.viewmodel.BattleUiState(
            units = listOf(slaughterer, updatedDread),
            targetPreview = vsVehicle,
            isCoopMode = true,
            activeCoopPlayerId = "p1",
            localControlledPlayerId = "p1"
        )
        val nativeMap = com.example.data.RtdbBattleCodec.serializeBattleToNativeMap(
            state = hostState,
            templates = byId,
            includeTemplates = true
        )
        val restored = com.example.data.RtdbBattleCodec.applyBattleMapToState(
            battleMap = nativeMap,
            current = com.example.viewmodel.BattleUiState(localControlledPlayerId = "p1"),
            fallbackTemplates = emptyMap()
        )!!
        val restoredBsTpl = restored.units.first { it.uid == slaughterer.uid }.template
        assertEquals(2, restoredBsTpl.mainAntiMonster)
        assertEquals(2, restoredBsTpl.mainAntiVehicle)
        assertTrue(restoredBsTpl.mainImpaled)
        assertEquals(1, restored.units.first { it.uid == dread.uid }.impaledTurnsLeft)
        assertTrue(restored.targetPreview?.antiVehicleTriggered == true)
        assertTrue(restored.targetPreview?.impaledTriggered == true)
    }
}



