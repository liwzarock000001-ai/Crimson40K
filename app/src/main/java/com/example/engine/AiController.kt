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
import kotlin.math.ceil
import kotlin.math.hypot

data class SporeMineMovePlan(
    val dest: GridPos,
    val path: List<GridPos>,
    val cost: Int,
    val label: String,
    val detonateTarget: BattleUnit? = null,
    val chargePreview: ChargePreview? = null
)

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
        val darkPactChoice: DarkPactChoice = DarkPactChoice.NONE,
        val supercharge: Boolean = false
    ) : AiDecision
    data object TurnComplete : AiDecision
}

private data class AiAttackCandidate(
    val target: BattleUnit,
    val mode: WeaponMode,
    val darkPactChoice: DarkPactChoice,
    val supercharge: Boolean = false
)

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
                    UnitArchetype.VON_RYANS_LEAPER ->
                        !isEngaged &&
                            !unit.isCloaked &&
                            !unit.hasFought &&
                            !unit.hasCharged &&
                            unit.moveCmLeft < 3.0f &&
                            distToNearest <= 7 &&
                            enemies.none { TacticalRules.findChargeEngagementSpot(unit, it, units, map) != null }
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
                    UnitArchetype.BLOOD_SLAUGHTERER -> false // Auto +6" Move when advancing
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
                        val bestTile = sTiles.maxByOrNull { sPos ->
                            var sScore = 0f
                            val nearestEnemy = enemies.minByOrNull { hypot((sPos.x - it.x).toDouble(), (sPos.y - it.y).toDouble()) }
                            if (nearestEnemy != null) {
                                val distTiles = hypot((sPos.x - nearestEnemy.x).toFloat(), (sPos.y - nearestEnemy.y).toFloat())
                                val distCm = distTiles * TacticalRules.CM_PER_TILE
                                sScore += scoreSporeMineTarget(nearestEnemy) * 0.4f - distCm * 18f
                                if (distCm <= 12.5f) sScore += 220f // Within immediate Charge range!
                            }
                            if (map[sPos.y][sPos.x] == TerrainType.OBJECTIVE) sScore += 90f
                            if (MapGenerator.isProp(map[sPos.y][sPos.x]) || map[sPos.y][sPos.x] == TerrainType.CRATER) sScore += 35f
                            sScore
                        }
                        if (bestTile != null) {
                            return AiDecision.SeedSporeMine(unit.uid, bestTile)
                        }
                    }
                }
            }

            // Dedicated cunning AI for Spore Mine
            if (unit.template.archetype == UnitArchetype.SPORE_MINE) {
                val adjTarget = pickBestSporeMineAdjacentTarget(unit, enemies, units, map)
                if (adjTarget != null) {
                    return AiDecision.Attack(unit.uid, adjTarget.uid, WeaponMode.MAIN)
                }
                if (isEngaged) continue

                if (!unit.seededThisTurn && unit.moveCmLeft >= 2.5f) {
                    val plan = pickCunningSporeMineMove(unit, enemies, units, map)
                    if (plan != null && plan.path.isNotEmpty()) {
                        return AiDecision.Move(unit.uid, plan.path, plan.cost)
                    }
                }
                if (unit.canCharge) {
                    val bestCharge = pickBestSporeMineCharge(unit, enemies, units, map, minProb = 0.25f)
                    if (bestCharge != null) {
                        return AiDecision.Charge(unit.uid, bestCharge.first)
                    }
                }
                if (!unit.seededThisTurn && unit.canAdvance) {
                    return AiDecision.Advance(unit.uid)
                }
                continue
            }

            // 2. Check best attack from current world position (matches TacticalRules.resolveAttack)
            val bestAttack = findBestAttackFromWorld(unit, unit.worldX, unit.worldY, enemies, units, map)
            if (bestAttack != null) {
                return AiDecision.Attack(
                    attackerUid = unit.uid,
                    targetUid = bestAttack.target.uid,
                    mode = bestAttack.mode,
                    darkPactChoice = bestAttack.darkPactChoice,
                    supercharge = bestAttack.supercharge
                )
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

            // 4. Advance if Assault shooter far from target or Blood Slaughterer closing long gap (Auto +6")
            if (unit.canAdvance && (
                    (unit.template.mainWeaponAssault && distToNearest > unit.template.range + 2) ||
                    (unit.template.archetype == UnitArchetype.BLOOD_SLAUGHTERER && distToNearest > 14)
                )
            ) {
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
                            val previewUnit = if (attackFromHere.supercharge != unit.superchargeEnabled) {
                                unit.copy(superchargeEnabled = attackFromHere.supercharge)
                            } else unit
                            val preview = TacticalRules.canTargetFrom(previewUnit, pos.x, pos.y, attackFromHere.target, attackFromHere.mode, map, units)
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
    ): AiAttackCandidate? =
        findBestAttackFromWorld(unit, atkX.toFloat(), atkY.toFloat(), enemies, allUnits, map)

    private fun findBestAttackFromWorld(
        unit: BattleUnit,
        atkX: Float,
        atkY: Float,
        enemies: List<BattleUnit>,
        allUnits: List<BattleUnit>,
        map: Array<Array<TerrainType>>
    ): AiAttackCandidate? {
        val engagedAtPos = TacticalRules.isEngagedInMeleeAt(unit, atkX, atkY, allUnits)
        if (!unit.canShoot && !unit.canFight && !engagedAtPos) return null
        var best: AiAttackCandidate? = null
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
            val canSuperchargeMode = TacticalRules.weaponHasSupercharge(unit, mode)
            for (eIdx in enemies.indices) {
                val enemy = enemies[eIdx]
                // Fast distance early-exit before LOS/cover math (accounts for formation spread + base radii for melee & ranged)
                val maxReachBuffer = TacticalRules.unitFormationOuterRadiusTiles(unit, allUnits) +
                    TacticalRules.unitFormationOuterRadiusTiles(enemy, allUnits) +
                    TacticalRules.modelBaseRadiusTiles(unit) +
                    TacticalRules.modelBaseRadiusTiles(enemy) +
                    range.toFloat() + 1.5f
                if (maxOf(abs(atkX - enemy.worldX), abs(atkY - enemy.worldY)) > maxReachBuffer) continue
                val shouldSupercharge = canSuperchargeMode &&
                    !unit.hasFought &&
                    unit.totalWounds > 3 &&
                    (enemy.template.toughness >= 4 || enemy.template.save <= 3 || enemy.template.woundsPerModel >= 2)
                val simUnit = if (shouldSupercharge != unit.superchargeEnabled) {
                    unit.copy(superchargeEnabled = shouldSupercharge)
                } else unit
                val basePreview = TacticalRules.canTargetFromWorld(simUnit, atkX, atkY, enemy, mode, map, allUnits) ?: continue
                if (!basePreview.inRange || !basePreview.hasLos) continue

                val pactChoice = chooseAiDarkPact(simUnit, enemy, mode, basePreview.isMelee, allUnits)
                val preview = if (pactChoice != DarkPactChoice.NONE) {
                    TacticalRules.canTargetFromWorld(simUnit, atkX, atkY, enemy, mode, map, allUnits, pactChoice) ?: basePreview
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
                    best = AiAttackCandidate(enemy, mode, pactChoice, shouldSupercharge)
                }
            }
        }
        return best
    }

    fun scoreSporeMineTarget(enemy: BattleUnit): Float {
        val aliveModels = enemy.aliveModels.coerceAtLeast(1)
        val expectedMw = aliveModels * 0.5f
        var score = aliveModels * 26f
        if (enemy.totalWounds <= ceil(expectedMw.toDouble()).toInt().coerceAtLeast(1)) {
            score += 130f
        }
        if (enemy.template.save <= 3 || (enemy.template.invulnSave ?: 7) <= 4 || enemy.template.toughness >= 7) {
            score += 40f
        }
        if (enemy.isHeroLeader || enemy.isCharacterLeader) {
            score += 35f
        }
        score += enemy.template.points * 0.2f
        return score
    }

    fun chargeSuccessProb2D6(requiredRoll: Int): Float = when {
        requiredRoll <= 2 -> 1.0f
        requiredRoll == 3 -> 35f / 36f
        requiredRoll == 4 -> 33f / 36f
        requiredRoll == 5 -> 30f / 36f
        requiredRoll == 6 -> 26f / 36f
        requiredRoll == 7 -> 21f / 36f
        requiredRoll == 8 -> 15f / 36f
        requiredRoll == 9 -> 10f / 36f
        requiredRoll == 10 -> 6f / 36f
        requiredRoll == 11 -> 3f / 36f
        requiredRoll == 12 -> 1f / 36f
        else -> 0f
    }

    fun pickBestSporeMineAdjacentTarget(
        mine: BattleUnit,
        enemies: List<BattleUnit>,
        allUnits: List<BattleUnit>,
        map: Array<Array<TerrainType>>
    ): BattleUnit? {
        if (!mine.isAlive) return null
        return enemies
            .filter { e ->
                e.isAlive && !e.isCloaked &&
                    TacticalRules.canTarget(mine, e, WeaponMode.MAIN, map, allUnits) != null
            }
            .maxByOrNull { scoreSporeMineTarget(it) }
    }

    fun pickBestSporeMineCharge(
        mine: BattleUnit,
        enemies: List<BattleUnit>,
        allUnits: List<BattleUnit>,
        map: Array<Array<TerrainType>>,
        minProb: Float = 0.0f
    ): Pair<ChargePreview, Float>? {
        if (!mine.canCharge || TacticalRules.isEngagedInMelee(mine, allUnits)) return null
        val chargeBonus = TacticalRules.chargeRollBonus(mine, allUnits)
        var best: Pair<ChargePreview, Float>? = null
        var bestScore = Float.NEGATIVE_INFINITY
        for (enemy in enemies) {
            if (!enemy.isAlive || enemy.isCloaked) continue
            val preview = TacticalRules.findChargeEngagementSpot(mine, enemy, allUnits, map) ?: continue
            val effNeeded = (preview.requiredRoll - chargeBonus).coerceAtLeast(2)
            val prob = chargeSuccessProb2D6(effNeeded)
            if (prob < minProb) continue
            val score = scoreSporeMineTarget(enemy) * prob - effNeeded * 2.0f
            if (score > bestScore) {
                bestScore = score
                best = preview to score
            }
        }
        return best
    }

    fun pickCunningSporeMineMove(
        mine: BattleUnit,
        enemies: List<BattleUnit>,
        allUnits: List<BattleUnit>,
        map: Array<Array<TerrainType>>
    ): SporeMineMovePlan? {
        if (!mine.isAlive || mine.seededThisTurn || mine.moveCmLeft < 2.0f) return null
        if (TacticalRules.isEngagedInMelee(mine, allUnits)) return null
        val aliveEnemies = enemies.filter { it.isAlive && !it.isCloaked }
        if (aliveEnemies.isEmpty()) return null

        val search = TacticalRules.computeReachableTiles(mine, map, allUnits)
        if (search.costs.isEmpty()) return null

        var bestPos: GridPos? = null
        var bestScore = Float.NEGATIVE_INFINITY
        var bestLabel = "AMBUSH"
        var bestDetonate: BattleUnit? = null
        var bestCharge: ChargePreview? = null

        val canDeclareChargeAfterMove = !mine.hasAdvanced && mine.canCharge
        val candidatePositions = ArrayList<Pair<GridPos, Int>>(search.costs.size + 1).apply {
            add(mine.pos to 0)
            for ((p, c) in search.costs) add(p to c)
        }

        for ((pos, cost) in candidatePositions) {
            val wx = pos.x.toFloat()
            val wy = pos.y.toFloat()

            // A) Direct melee reach -> guaranteed detonation!
            var directEnemy: BattleUnit? = null
            var directEnemyScore = Float.NEGATIVE_INFINITY
            for (e in aliveEnemies) {
                if (TacticalRules.isWithinMeleeReachAt(mine, wx, wy, e, allUnits)) {
                    val es = scoreSporeMineTarget(e)
                    if (es > directEnemyScore) {
                        directEnemyScore = es
                        directEnemy = e
                    }
                }
            }
            if (directEnemy != null) {
                val score = 10_000f + directEnemyScore - cost * 0.25f
                if (score > bestScore) {
                    bestScore = score
                    bestPos = pos
                    bestLabel = "STRIKE ${directEnemy.template.name.uppercase()}"
                    bestDetonate = directEnemy
                    bestCharge = null
                }
                continue
            }

            val inEnemyLosCount = aliveEnemies.count { e ->
                val eRangeTiles = e.template.range.coerceAtLeast(1) + 1.5f
                val distTiles = hypot(e.worldX - wx, e.worldY - wy)
                distTiles <= eRangeTiles && TacticalRules.hasLineOfSight(e.x, e.y, pos.x, pos.y, map)
            }
            val terrain = map[pos.y][pos.x]
            val hasCoverOrObstruction = terrain == TerrainType.CRATER ||
                (pos.x > 0 && MapGenerator.isProp(map[pos.y][pos.x - 1])) ||
                (pos.x + 1 < MapGenerator.GRID_W && MapGenerator.isProp(map[pos.y][pos.x + 1])) ||
                (pos.y > 0 && MapGenerator.isProp(map[pos.y - 1][pos.x])) ||
                (pos.y + 1 < MapGenerator.GRID_H && MapGenerator.isProp(map[pos.y + 1][pos.x]))

            // B) Charge staging from pos
            var stagedCharge: ChargePreview? = null
            var stagedChargeScore = Float.NEGATIVE_INFINITY
            if (canDeclareChargeAfterMove) {
                val nearEnemy = aliveEnemies.any { maxOf(abs(it.x - pos.x), abs(it.y - pos.y)) <= 7 }
                if (nearEnemy) {
                    val simMine = mine.copy(x = pos.x, y = pos.y, worldX = wx, worldY = wy)
                    val unitsWithSim = allUnits.map { if (it.uid == mine.uid) simMine else it }
                    val pick = pickBestSporeMineCharge(simMine, aliveEnemies, unitsWithSim, map)
                    if (pick != null) {
                        stagedCharge = pick.first
                        stagedChargeScore = pick.second
                    }
                }
            }

            if (stagedCharge != null) {
                var score = 2_000f + stagedChargeScore - cost * 0.4f
                if (inEnemyLosCount == 0) score += 45f
                if (hasCoverOrObstruction) score += 20f
                if (terrain == TerrainType.OBJECTIVE) score += 35f
                if (score > bestScore) {
                    bestScore = score
                    bestPos = pos
                    bestLabel = "CHARGE SETUP (${stagedCharge.requiredRoll}+)"
                    bestDetonate = null
                    bestCharge = stagedCharge
                }
                continue
            }

            // C) Stealth / Ambush / Objective Denial positioning
            if (pos == mine.pos) continue
            var nearestDistCm = Float.MAX_VALUE
            var bestThreatPull = Float.NEGATIVE_INFINITY
            for (e in aliveEnemies) {
                val distCm = hypot(e.worldX - wx, e.worldY - wy) * TacticalRules.CM_PER_TILE
                if (distCm < nearestDistCm) nearestDistCm = distCm
                val pull = scoreSporeMineTarget(e) * 0.25f - distCm * 6.5f
                if (pull > bestThreatPull) bestThreatPull = pull
            }
            var score = bestThreatPull
            score += when (inEnemyLosCount) {
                0 -> 130f
                1 -> 35f
                else -> -25f * inEnemyLosCount
            }
            if (hasCoverOrObstruction) score += 55f
            if (terrain == TerrainType.OBJECTIVE) score += 105f
            if (nearestDistCm in 8.0f..14.5f) score += 65f
            score -= cost * 0.35f

            if (score > bestScore) {
                bestScore = score
                bestPos = pos
                bestLabel = when {
                    terrain == TerrainType.OBJECTIVE -> "CONTEST OBJECTIVE"
                    inEnemyLosCount == 0 -> "STEALTH AMBUSH"
                    else -> "FLANK ADVANCE"
                }
                bestDetonate = null
                bestCharge = null
            }
        }

        val chosen = bestPos ?: return null
        if (chosen == mine.pos) {
            return if (bestDetonate != null || bestCharge != null) {
                SporeMineMovePlan(
                    dest = chosen,
                    path = emptyList(),
                    cost = 0,
                    label = bestLabel,
                    detonateTarget = bestDetonate,
                    chargePreview = bestCharge
                )
            } else null
        }

        val path = TacticalRules.reconstructPath(chosen, mine.pos, search.parents)
        val cost = search.costs[chosen] ?: return null
        if (path.isEmpty()) return null
        return SporeMineMovePlan(
            dest = chosen,
            path = path,
            cost = cost,
            label = bestLabel,
            detonateTarget = bestDetonate,
            chargePreview = bestCharge
        )
    }
}
