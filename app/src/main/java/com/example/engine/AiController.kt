package com.example.engine

import com.example.model.BattleUnit
import com.example.model.ChargePreview
import com.example.model.CoverTag
import com.example.model.DarkPactChoice
import com.example.model.Faction
import com.example.model.GridPos
import com.example.model.TerrainType
import com.example.model.UnitArchetype
import com.example.model.WeaponMode
import kotlin.math.abs

sealed interface AiDecision {
    data class Move(val unitUid: String, val path: List<GridPos>, val cost: Int) : AiDecision
    data class Advance(val unitUid: String) : AiDecision
    data class Charge(val unitUid: String, val preview: ChargePreview) : AiDecision
    data class SelfSkill(val unitUid: String) : AiDecision
    data class Teleport(val unitUid: String, val targetPos: GridPos) : AiDecision
    data class SeedSporeMine(val unitUid: String, val targetPos: GridPos) : AiDecision
    data class Attack(
        val attackerUid: String,
        val targetUid: String,
        val mode: WeaponMode,
        val darkPactChoice: DarkPactChoice = DarkPactChoice.NONE
    ) : AiDecision
    data object TurnComplete : AiDecision
}

object AiController {
    private val MODES = arrayOf(
        WeaponMode.SKILL,
        WeaponMode.EXTRA_MELEE,
        WeaponMode.MAIN,
        WeaponMode.AUX_RANGED,
        WeaponMode.AUX_RANGED_2,
        WeaponMode.PISTOL,
        WeaponMode.MELEE
    )

    fun decideNextAction(
        aiFaction: Faction,
        units: List<BattleUnit>,
        map: Array<Array<TerrainType>>,
        aiOwnerId: String? = null
    ): AiDecision {
        val isAiUnit: (BattleUnit) -> Boolean = if (aiOwnerId != null) {
            { it.ownerPlayerId == aiOwnerId }
        } else {
            { it.faction == aiFaction }
        }
        val aiTeam = when (aiOwnerId) {
            "p1", "p2" -> 0
            "p3", "p4", "AI" -> 1
            else -> null
        }
        val enemies = units.filter {
            it.isAlive && if (aiTeam != null) it.effectiveTeam != aiTeam else it.faction != aiFaction
        }
        if (enemies.isEmpty()) return AiDecision.TurnComplete

        for (i in units.indices) {
            val unit = units[i]
            val isEngaged = TacticalRules.isEngagedInMelee(unit, units)
            val canAttackAny = unit.canShoot || unit.canFight || isEngaged
            if (!unit.isAlive || !isAiUnit(unit) || (!canAttackAny && unit.moveCmLeft < 3.0f)) continue

            // 1. Self-buff leap if melee far from enemy
            var distToNearest = Int.MAX_VALUE
            for (eIdx in enemies.indices) {
                val e = enemies[eIdx]
                val d = maxOf(abs(e.x - unit.x), abs(e.y - unit.y))
                if (d < distToNearest) distToNearest = d
            }
            if (unit.skillCooldownLeft == 0) {
                val selfSkill = TacticalRules.activateSelfSkillIfApplicable(unit, units)
                val shouldTriggerSelf = when (unit.template.archetype) {
                    UnitArchetype.VON_RYANS_LEAPER -> distToNearest <= 7 && !unit.isCloaked
                    UnitArchetype.ASSAULT_MARINE, UnitArchetype.GENESTEALER -> true
                    UnitArchetype.CHAOS_LORD -> isEngaged || distToNearest <= 4
                    UnitArchetype.BLADEGUARD -> false // Always-active Auto Passive
                    UnitArchetype.LEGIONARY -> false // Auto-activates when starting shooting/fighting
                    UnitArchetype.BRUTALIS_DREADNOUGHT, UnitArchetype.DREADNOUGHT -> false // Auto passive
                    UnitArchetype.CHAOS_SPAWN -> false // Auto passive when attacked
                    UnitArchetype.POSSESSED -> false // Auto passive on Dark Pact
                    UnitArchetype.POSSESSED_CHAMPION -> false // Auto passive on Dark Pact
                    UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR -> false // Always-active passive
                    UnitArchetype.TITUS_BLACKSHIELD -> false // Auto passive & Xenos Slayer
                    UnitArchetype.DEATHWATCH_BLACKSHIELD -> false // Auto passive on attacking Xenos
                    UnitArchetype.INNER_CIRCLE_COMPANION -> false // Auto passive & melee kill stacks
                    UnitArchetype.PLAGUEBEARER -> false // Auto passive -1 enemy OC aura in melee
                    UnitArchetype.DEVASTATOR_CENTURION -> !isEngaged && unit.canShoot
                    else -> distToNearest > 2
                }
                if (selfSkill != null && shouldTriggerSelf) {
                    return AiDecision.SelfSkill(unit.uid)
                }
                if (!isEngaged && (unit.template.archetype == UnitArchetype.TERMINATOR || unit.template.archetype == UnitArchetype.CHAOS_TERMINATOR) && unit.moveCmLeft > 0f && distToNearest > 4) {
                    val tTiles = TacticalRules.computeTeleportTiles(unit, map, units)
                    if (tTiles.isNotEmpty()) {
                        val bestTile = tTiles.minByOrNull { tPos ->
                            enemies.minOfOrNull { maxOf(abs(tPos.x - it.x), abs(tPos.y - it.y)) } ?: 99
                        }
                        if (bestTile != null) {
                            return AiDecision.Teleport(unit.uid, bestTile)
                        }
                    }
                }
                if (!isEngaged && unit.template.archetype == UnitArchetype.BIOVORE && !unit.hasShot) {
                    val sTiles = TacticalRules.computeSeedSporeMineTiles(unit, map, units)
                    if (sTiles.isNotEmpty()) {
                        val bestTile = sTiles.minByOrNull { sPos ->
                            enemies.minOfOrNull { maxOf(abs(sPos.x - it.x), abs(sPos.y - it.y)) } ?: 99
                        }
                        if (bestTile != null) {
                            return AiDecision.SeedSporeMine(unit.uid, bestTile)
                        }
                    }
                }
            }

            // 2. Check best attack from current world position (matches TacticalRules.resolveAttack)
            val bestAttack = findBestAttackFromWorld(unit, unit.worldX, unit.worldY, enemies, units, map)
            if (bestAttack != null) {
                return AiDecision.Attack(unit.uid, bestAttack.first.uid, bestAttack.second, bestAttack.third)
            }

            // Forced Melee Duel Lock: if engaged with living enemy, cannot Charge elsewhere, Advance, or Move away
            if (isEngaged) continue

            // 3. Melee / Charger unit within Charge range -> Charge!
            if (unit.canCharge && (unit.template.range <= 1 || unit.hasShot || unit.moveCmLeft < 3.0f)) {
                var bestCharge: ChargePreview? = null
                var bestReq = Int.MAX_VALUE
                val chargeBonus = TacticalRules.chargeRollBonus(unit, units)
                for (eIdx in enemies.indices) {
                    val preview = TacticalRules.findChargeEngagementSpot(unit, enemies[eIdx], units, map) ?: continue
                    val effNeeded = (preview.requiredRoll - chargeBonus).coerceAtLeast(2)
                    if (effNeeded <= 8 && effNeeded < bestReq) {
                        bestReq = effNeeded
                        bestCharge = preview
                    }
                }
                if (bestCharge != null) {
                    return AiDecision.Charge(unit.uid, bestCharge)
                }
            }

            // 4. Advance if Assault shooter far from target
            if (unit.canAdvance && unit.template.mainWeaponAssault && distToNearest > unit.template.range + 2) {
                return AiDecision.Advance(unit.uid)
            }

            // 4. Move closer to best firing/melee position if cm movement left (zero BattleUnit.copy allocation!)
            if (unit.moveCmLeft >= 3.0f) {
                val search = TacticalRules.computeReachableTiles(unit, map, units)
                if (search.costs.isNotEmpty()) {
                    val idealRange = unit.template.range
                    var bestTile: GridPos? = null
                    var bestScore = Float.NEGATIVE_INFINITY
                    var bestHasAttack = false

                    for ((pos, cost) in search.costs) {
                        val attackFromHere = findBestAttackFrom(unit, pos.x, pos.y, enemies, units, map)
                        var score = 0f
                        var tileHasAttack = false
                        if (attackFromHere != null) {
                            tileHasAttack = true
                            val preview = TacticalRules.canTargetFrom(unit, pos.x, pos.y, attackFromHere.first, attackFromHere.second, map, units)
                            score += 1000f + (preview?.expectedTotalDamage ?: 0) * 5f
                            if (preview?.coverTag == CoverTag.OPEN) score += 60f
                        }
                        var minEnemyDist = Int.MAX_VALUE
                        for (eIdx in enemies.indices) {
                            val e = enemies[eIdx]
                            val d = maxOf(abs(e.x - pos.x), abs(e.y - pos.y))
                            if (d < minEnemyDist) minEnemyDist = d
                        }
                        score -= abs(minEnemyDist - idealRange) * 25f
                        score -= minEnemyDist * 10f
                        val terrain = map[pos.y][pos.x]
                        if (terrain == TerrainType.OBJECTIVE) score += 45f
                        if (terrain == TerrainType.CRATER) score += 20f
                        if ((pos.x > 0 && MapGenerator.isProp(map[pos.y][pos.x - 1])) ||
                            (pos.x + 1 < MapGenerator.GRID_W && MapGenerator.isProp(map[pos.y][pos.x + 1]))
                        ) {
                            score += 12f
                        }
                        score -= cost * 1.5f

                        if (score > bestScore) {
                            bestScore = score
                            bestTile = pos
                            bestHasAttack = tileHasAttack
                        }
                    }

                    if (bestTile != null) {
                        var newMinDist = Int.MAX_VALUE
                        for (eIdx in enemies.indices) {
                            val e = enemies[eIdx]
                            val d = maxOf(abs(e.x - bestTile.x), abs(e.y - bestTile.y))
                            if (d < newMinDist) newMinDist = d
                        }
                        if (bestHasAttack || newMinDist < distToNearest) {
                            val path = TacticalRules.reconstructPath(bestTile, unit.pos, search.parents)
                            val cost = search.costs[bestTile] ?: 1
                            if (path.isNotEmpty()) {
                                return AiDecision.Move(unit.uid, path, cost)
                            }
                        }
                    }
                }
            }
        }

        return AiDecision.TurnComplete
    }

    private fun chooseAiDarkPact(
        unit: BattleUnit,
        enemy: BattleUnit,
        mode: WeaponMode,
        isMelee: Boolean,
        allUnits: List<BattleUnit>
    ): DarkPactChoice {
        if (!TacticalRules.hasDarkPactPassive(unit, allUnits)) return DarkPactChoice.NONE
        if (TacticalRules.hasEffectivePassive(unit, "possessed_champion", allUnits)) {
            return if (unit.totalWounds <= 2) DarkPactChoice.NONE else DarkPactChoice.LETHAL_HITS
        }
        if (unit.totalWounds <= 3) return DarkPactChoice.NONE
        val strength = TacticalRules.weaponStrength(unit, mode, isMeleeOverride = isMelee, allUnits = allUnits)
        if (TacticalRules.hasEffectivePassive(unit, "possessed", allUnits)) {
            return if (enemy.template.toughness >= strength * 2) DarkPactChoice.LETHAL_HITS else DarkPactChoice.SUSTAINED_HITS_1
        }
        return if (enemy.template.toughness >= strength) DarkPactChoice.LETHAL_HITS else DarkPactChoice.SUSTAINED_HITS_1
    }

    private fun findBestAttackFrom(
        unit: BattleUnit,
        atkX: Int,
        atkY: Int,
        enemies: List<BattleUnit>,
        allUnits: List<BattleUnit>,
        map: Array<Array<TerrainType>>
    ): Triple<BattleUnit, WeaponMode, DarkPactChoice>? =
        findBestAttackFromWorld(unit, atkX.toFloat(), atkY.toFloat(), enemies, allUnits, map)

    private fun findBestAttackFromWorld(
        unit: BattleUnit,
        atkX: Float,
        atkY: Float,
        enemies: List<BattleUnit>,
        allUnits: List<BattleUnit>,
        map: Array<Array<TerrainType>>
    ): Triple<BattleUnit, WeaponMode, DarkPactChoice>? {
        val engagedAtPos = TacticalRules.isEngagedInMeleeAt(unit, atkX, atkY, allUnits)
        if (!unit.canShoot && !unit.canFight && !engagedAtPos) return null
        var best: Triple<BattleUnit, WeaponMode, DarkPactChoice>? = null
        var bestScore = Float.NEGATIVE_INFINITY

        for (mIdx in MODES.indices) {
            val mode = MODES[mIdx]
            if (!TacticalRules.canUseMode(unit, mode, allUnits)) continue
            if (engagedAtPos) {
                val isEngagedMelee = mode == WeaponMode.MELEE ||
                    mode == WeaponMode.EXTRA_MELEE ||
                    (mode == WeaponMode.MAIN && !unit.template.mainWeaponPistol && !TacticalRules.isMonsterOrVehicle(unit)) ||
                    (mode == WeaponMode.MAIN && !unit.template.isRangedMain)
                val isEngagedPistol = (mode == WeaponMode.MAIN && unit.template.mainWeaponPistol) ||
                    (mode == WeaponMode.PISTOL && unit.template.pistolIsPistol) ||
                    (mode == WeaponMode.AUX_RANGED && unit.template.auxRangedProfile?.pistol == true)
                val isMonsterBigGuns = TacticalRules.isMonsterOrVehicle(unit) &&
                    mode in setOf(WeaponMode.MAIN, WeaponMode.PISTOL, WeaponMode.AUX_RANGED, WeaponMode.AUX_RANGED_2)
                if (!isEngagedMelee && !isEngagedPistol && !isMonsterBigGuns) continue
            }

            val range = if (mode == WeaponMode.MELEE ||
                mode == WeaponMode.EXTRA_MELEE ||
                (engagedAtPos && mode == WeaponMode.MAIN && !unit.template.mainWeaponPistol && !TacticalRules.isMonsterOrVehicle(unit)) ||
                (mode == WeaponMode.MAIN && !unit.template.isRangedMain)
            ) {
                1
            } else {
                TacticalRules.weaponRange(unit, mode)
            }
            for (eIdx in enemies.indices) {
                val enemy = enemies[eIdx]
                // Fast distance early-exit before LOS/cover math (accounts for formation spread + base radii in melee)
                val maxReachBuffer = if (range <= 1) {
                    TacticalRules.unitFormationOuterRadiusTiles(unit, allUnits) +
                        TacticalRules.unitFormationOuterRadiusTiles(enemy, allUnits) +
                        TacticalRules.modelBaseRadiusTiles(unit) +
                        TacticalRules.modelBaseRadiusTiles(enemy) + 1.5f
                } else {
                    range + 1.5f
                }
                if (maxOf(abs(atkX - enemy.worldX), abs(atkY - enemy.worldY)) > maxReachBuffer) continue
                val basePreview = TacticalRules.canTargetFromWorld(unit, atkX, atkY, enemy, mode, map, allUnits) ?: continue
                if (!basePreview.inRange || !basePreview.hasLos) continue

                val pactChoice = chooseAiDarkPact(unit, enemy, mode, basePreview.isMelee, allUnits)
                val preview = if (pactChoice != DarkPactChoice.NONE) {
                    TacticalRules.canTargetFromWorld(unit, atkX, atkY, enemy, mode, map, allUnits, pactChoice) ?: basePreview
                } else basePreview

                var score = preview.expectedTotalDamage.toFloat()
                if (preview.expectedTotalDamage >= enemy.totalWounds) score += 250f
                if (mode == WeaponMode.EXTRA_MELEE) score += 150f
                if (mode == WeaponMode.SKILL) score += 25f
                if (mode == WeaponMode.SKILL &&
                    unit.template.archetype == UnitArchetype.INCURSOR &&
                    enemy.markedByTeam != unit.effectiveTeam
                ) {
                    score += 40f
                }
                if (enemy.markedByTeam == unit.effectiveTeam && !preview.isMelee) {
                    score += 20f
                }
                if (score > bestScore) {
                    bestScore = score
                    best = Triple(enemy, mode, pactChoice)
                }
            }
        }
        return best
    }
}
