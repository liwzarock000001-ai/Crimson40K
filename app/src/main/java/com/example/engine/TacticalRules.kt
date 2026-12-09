package com.example.engine

import com.example.model.BattleUnit
import com.example.model.ChargePreview
import com.example.model.CombatLogEntry
import com.example.model.CoverTag
import com.example.model.DarkPactChoice
import com.example.model.DiceRerollDetail
import com.example.model.DiceStepDetail
import com.example.model.Facing
import com.example.model.GridPos
import com.example.model.TargetPreview
import com.example.model.TerrainType
import com.example.model.UnitArchetype
import com.example.model.WeaponMode
import com.example.model.WorldPos
import com.example.model.MovePreview
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

data class MoveSearchResult(
    val costs: Map<GridPos, Int>,
    val parents: Map<GridPos, GridPos>
)

data class CombatOutcome(
    val updatedAttacker: BattleUnit,
    val updatedTargets: List<BattleUnit>,
    val hits: Int,
    val totalDamageDealt: Int,
    val killsCount: Int,
    val floatingTexts: List<Pair<GridPos, Pair<String, Long>>>,
    val isCritOrFlank: Boolean,
    val isMelee: Boolean = false,
    val logEntries: List<CombatLogEntry> = emptyList()
)

data class CounterAttackOutcome(
    val updatedDefender: BattleUnit,
    val updatedAttacker: BattleUnit,
    val hits: Int,
    val totalDamageDealt: Int,
    val modelsLost: Int,
    val floatingTexts: List<Pair<GridPos, Pair<String, Long>>>,
    val logEntry: CombatLogEntry? = null,
    val extraUpdatedUnits: List<BattleUnit> = emptyList()
)

data class AdvanceResult(
    val rawRoll: Int,
    val roll: Int,
    val bonusCm: Float,
    val isAutoNoRoll: Boolean = false,
    val impaledPenalty: Boolean = false
)

object TacticalRules {
    private const val W = MapGenerator.GRID_W
    private const val H = MapGenerator.GRID_H
    private const val TOTAL_CELLS = W * H
    private val DX = intArrayOf(0, 1, 0, -1)
    private val DY = intArrayOf(-1, 0, 1, 0)

    const val CM_PER_TILE = 3.0f
    const val BASE_SEPARATION_TILES = 0.78f
    const val MELEE_RANGE_CM = 2.0f
    const val MELEE_REACH_TILES = MELEE_RANGE_CM / CM_PER_TILE
    const val MELEE_MAX_CENTER_TILES = BASE_SEPARATION_TILES + MELEE_REACH_TILES
    private const val MELEE_EPSILON_TILES = 0.002f

    fun isWithinMeleeReach(ax: Float, ay: Float, bx: Float, by: Float): Boolean =
        hypot(ax - bx, ay - by) <= MELEE_MAX_CENTER_TILES

    fun modelBaseRadiusTiles(unit: BattleUnit): Float =
        SquadFormation.effectiveBaseDiameterTiles(unit.template.baseDiameterMm) * 0.5f

    fun unitFormationOuterRadiusTiles(unit: BattleUnit, allUnits: List<BattleUnit>? = null): Float {
        val count = unit.aliveModels.coerceIn(1, 20)
        val hasAttachedLeader = if (allUnits != null) {
            unit.attachedLeaderUid != null && allUnits.any { it.uid == unit.attachedLeaderUid && it.isAlive }
        } else {
            unit.attachedLeaderUid != null
        }
        val baseDiam = SquadFormation.effectiveBaseDiameterTiles(unit.template.baseDiameterMm)
        val leaderDiam = SquadFormation.tabletopBaseDiameterTiles(40)
        return SquadFormation.formationOuterRadius(
            count = count,
            effectiveBaseDiamTiles = baseDiam,
            hasAttachedLeader = hasAttachedLeader,
            leaderBaseDiamTiles = leaderDiam
        )
    }

    private fun appendModelsWithRadiusAt(
        unit: BattleUnit,
        atX: Float,
        atY: Float,
        allUnits: List<BattleUnit>?,
        outPos: MutableList<WorldPos>,
        outRadii: MutableList<Float>
    ) {
        val positions = modelWorldPositionsAt(unit, atX, atY, allUnits)
        val radius = modelBaseRadiusTiles(unit)
        for (i in positions.indices) {
            outPos.add(positions[i])
            outRadii.add(radius)
        }
    }

    fun minModelEdgeDistanceTiles(
        a: BattleUnit,
        ax: Float,
        ay: Float,
        b: BattleUnit,
        allUnits: List<BattleUnit>? = null
    ): Float {
        val posA = ArrayList<WorldPos>(a.aliveModels.coerceIn(1, 20) + 6)
        val radA = ArrayList<Float>(a.aliveModels.coerceIn(1, 20) + 6)
        appendModelsWithRadiusAt(a, ax, ay, allUnits, posA, radA)
        val partnerA = partnerOf(a, allUnits)
        if (partnerA != null && partnerA.uid != b.uid) {
            appendModelsWithRadiusAt(partnerA, ax, ay, allUnits, posA, radA)
        }

        val posB = ArrayList<WorldPos>(b.aliveModels.coerceIn(1, 20) + 6)
        val radB = ArrayList<Float>(b.aliveModels.coerceIn(1, 20) + 6)
        appendModelsWithRadiusAt(b, b.worldX, b.worldY, allUnits, posB, radB)
        val partnerB = partnerOf(b, allUnits)
        if (partnerB != null && partnerB.uid != a.uid) {
            appendModelsWithRadiusAt(partnerB, b.worldX, b.worldY, allUnits, posB, radB)
        }

        var minEdge = Float.POSITIVE_INFINITY
        for (i in posA.indices) {
            val pa = posA[i]
            val ra = radA[i]
            for (j in posB.indices) {
                val pb = posB[j]
                val edge = hypot(pa.x - pb.x, pa.y - pb.y) - (ra + radB[j])
                if (edge < minEdge) minEdge = edge
            }
        }
        return minEdge
    }

    fun isWithinMeleeReachAt(
        a: BattleUnit,
        ax: Float,
        ay: Float,
        b: BattleUnit,
        allUnits: List<BattleUnit>? = null
    ): Boolean = minModelEdgeDistanceTiles(a, ax, ay, b, allUnits) <= MELEE_REACH_TILES + MELEE_EPSILON_TILES

    fun isWithinMeleeReach(
        a: BattleUnit,
        b: BattleUnit,
        allUnits: List<BattleUnit>? = null
    ): Boolean = isWithinMeleeReachAt(a, a.worldX, a.worldY, b, allUnits)

    fun minPointToModelEdgeTiles(
        unit: BattleUnit,
        px: Float,
        py: Float,
        allUnits: List<BattleUnit>? = null
    ): Float {
        val positions = modelWorldPositions(unit, allUnits)
        val radius = modelBaseRadiusTiles(unit)
        var minEdge = Float.POSITIVE_INFINITY
        for (i in positions.indices) {
            val m = positions[i]
            val edge = hypot(m.x - px, m.y - py) - radius
            if (edge < minEdge) minEdge = edge
        }
        return minEdge
    }

    fun isAttachedPartner(a: BattleUnit, b: BattleUnit): Boolean =
        a.attachedLeaderUid == b.uid || a.bodyguardUid == b.uid ||
            b.attachedLeaderUid == a.uid || b.bodyguardUid == a.uid

    fun partnerOf(unit: BattleUnit, allUnits: List<BattleUnit>?): BattleUnit? {
        if (allUnits == null) return null
        val partnerUid = unit.attachedLeaderUid ?: unit.bodyguardUid ?: return null
        return allUnits.firstOrNull { it.uid == partnerUid && it.isAlive }
    }

    fun hasEffectivePassive(unit: BattleUnit, templateId: String, allUnits: List<BattleUnit>? = null): Boolean {
        if (unit.template.id == templateId || templateId in unit.inheritedPassiveIds) return true
        if (templateId == "captain_titus" && unit.isCaptainTitus) return true
        if (templateId == "titus_blackshield" && unit.isTitusBlackshield) return true
        if (templateId == "deathwatch_blackshield" && unit.isDeathwatchBlackshield) return true
        if (templateId == "malum_caedo" && unit.isMalumCaedo) return true
        if (templateId == "chaos_lord" && unit.isChaosLord) return true
        if (templateId == "possessed_champion" && unit.isPossessedChampion) return true
        if (templateId == "inner_circle_companion" && unit.isInnerCircleCompanion) return true
        if (templateId == "plaguebearers" && unit.isPlaguebearer) return true
        val partner = partnerOf(unit, allUnits) ?: return false
        if (partner.template.id == templateId || templateId in partner.inheritedPassiveIds) return true
        if (templateId == "captain_titus" && partner.isCaptainTitus) return true
        if (templateId == "titus_blackshield" && partner.isTitusBlackshield) return true
        if (templateId == "deathwatch_blackshield" && partner.isDeathwatchBlackshield) return true
        if (templateId == "malum_caedo" && partner.isMalumCaedo) return true
        if (templateId == "chaos_lord" && partner.isChaosLord) return true
        if (templateId == "possessed_champion" && partner.isPossessedChampion) return true
        if (templateId == "inner_circle_companion" && partner.isInnerCircleCompanion) return true
        if (templateId == "plaguebearers" && partner.isPlaguebearer) return true
        return false
    }

    fun chargeRollBonus(charger: BattleUnit, allUnits: List<BattleUnit>? = null): Int {
        val plagueBonus = if (hasEffectivePassive(charger, "plaguebearers", allUnits) || charger.isPlaguebearer) 1 else 0
        val impaledPenalty = if (charger.impaledTurnsLeft > 0) -2 else 0
        return plagueBonus + impaledPenalty
    }

    fun ocReductionFromEnemyPlaguebearers(unit: BattleUnit, allUnits: List<BattleUnit>?): Int {
        if (!unit.isAlive || allUnits == null) return 0
        val affected = allUnits.any { other ->
            other.isAlive &&
                other.isEnemyOf(unit) &&
                (other.isPlaguebearer || hasEffectivePassive(other, "plaguebearers", allUnits)) &&
                isWithinMeleeReach(unit, other, allUnits)
        }
        return if (affected) 1 else 0
    }

    fun effectiveObjectiveControl(unit: BattleUnit, allUnits: List<BattleUnit>?): Int =
        (unit.template.objectiveControl - ocReductionFromEnemyPlaguebearers(unit, allUnits)).coerceAtLeast(0)

    fun hasTitusXenosBane(
        attacker: BattleUnit,
        defender: BattleUnit? = null,
        allUnits: List<BattleUnit>? = null
    ): Boolean {
        if (attacker.titusXenosBaneActive || attacker.titusBlackshieldAuraActive) return true
        val partner = partnerOf(attacker, allUnits)
        if (partner != null && (partner.titusXenosBaneActive || partner.titusBlackshieldAuraActive)) return true
        if (defender?.faction == com.example.model.Faction.XENOS && hasEffectivePassive(attacker, "titus_blackshield", allUnits)) {
            return true
        }
        return false
    }

    fun titusMeleeAttackStackBonus(attacker: BattleUnit, allUnits: List<BattleUnit>? = null): Int {
        val partnerStacks = partnerOf(attacker, allUnits)?.titusBlackshieldMeleeStacks ?: 0
        return maxOf(attacker.titusBlackshieldMeleeStacks, partnerStacks).coerceIn(0, 5)
    }

    fun innerCircleMeleeAttackStackBonus(attacker: BattleUnit, allUnits: List<BattleUnit>? = null): Int {
        val partnerStacks = partnerOf(attacker, allUnits)?.innerCircleMeleeStacks ?: 0
        return maxOf(attacker.innerCircleMeleeStacks, partnerStacks).coerceIn(0, 2)
    }

    fun isCharacterOrHeroUnit(unit: BattleUnit, allUnits: List<BattleUnit>? = null): Boolean {
        if (unit.isHeroLeader || unit.isCharacterLeader ||
            unit.template.category == com.example.model.UnitRoleCategory.CHARACTER ||
            unit.template.category == com.example.model.UnitRoleCategory.HERO
        ) return true
        val partner = partnerOf(unit, allUnits) ?: return false
        return partner.isHeroLeader || partner.isCharacterLeader ||
            partner.template.category == com.example.model.UnitRoleCategory.CHARACTER ||
            partner.template.category == com.example.model.UnitRoleCategory.HERO
    }

    fun effectiveDeathwatchXenosBuff(attacker: BattleUnit, allUnits: List<BattleUnit>? = null): Boolean {
        if (attacker.deathwatchXenosBuffActive) return true
        return partnerOf(attacker, allUnits)?.deathwatchXenosBuffActive == true
    }

    fun effectiveLegionaryWoundReroll(attacker: BattleUnit, allUnits: List<BattleUnit>? = null): Boolean {
        if (attacker.legionaryWoundRerollBuffActive) return true
        return partnerOf(attacker, allUnits)?.legionaryWoundRerollBuffActive == true
    }

    fun effectiveMeleeChargeBuff(attacker: BattleUnit, allUnits: List<BattleUnit>? = null): Boolean {
        if (attacker.meleeChargeBuffActive) return true
        return partnerOf(attacker, allUnits)?.meleeChargeBuffActive == true
    }

    fun effectiveChaosLordGloryBuff(attacker: BattleUnit, allUnits: List<BattleUnit>? = null): Boolean {
        if (attacker.chaosLordGloryBuffActive) return true
        return partnerOf(attacker, allUnits)?.chaosLordGloryBuffActive == true
    }

    fun effectiveDarkPactApBuff(attacker: BattleUnit, allUnits: List<BattleUnit>? = null): Boolean {
        if (attacker.darkPactApBuffActive) return true
        return partnerOf(attacker, allUnits)?.darkPactApBuffActive == true
    }

    fun syncPartnerSharedState(a: BattleUnit, b: BattleUnit): Pair<BattleUnit, BattleUnit> {
        val sharedFnp = a.hasFeelNoPain || b.hasFeelNoPain ||
            feelNoPainTarget(a) != null || feelNoPainTarget(b) != null
        val sharedMeleeCharge = a.meleeChargeBuffActive || b.meleeChargeBuffActive
        val sharedBladeguardRr = a.bladeguardRerollBuffActive || b.bladeguardRerollBuffActive
        val sharedLegionaryRr = a.legionaryWoundRerollBuffActive || b.legionaryWoundRerollBuffActive
        val sharedUnholy = a.unholyBloodshedActive || b.unholyBloodshedActive
        val sharedPactAp = a.darkPactApBuffActive || b.darkPactApBuffActive
        val sharedPactRr = a.darkPactRerollUsed || b.darkPactRerollUsed
        val sharedGlory = a.chaosLordGloryBuffActive || b.chaosLordGloryBuffActive
        val sharedXenosBane = a.titusXenosBaneActive || b.titusXenosBaneActive
        val sharedBlackshieldAura = a.titusBlackshieldAuraActive || b.titusBlackshieldAuraActive
        val sharedDwBuff = a.deathwatchXenosBuffActive || b.deathwatchXenosBuffActive
        val sharedTitusStacks = maxOf(a.titusBlackshieldMeleeStacks, b.titusBlackshieldMeleeStacks).coerceIn(0, 5)
        val sharedTitusTurnStacks = maxOf(a.titusBlackshieldStacksThisTurn, b.titusBlackshieldStacksThisTurn).coerceIn(0, 2)
        val sharedInnerCircleStacks = maxOf(a.innerCircleMeleeStacks, b.innerCircleMeleeStacks).coerceIn(0, 2)
        val sharedBuffTurns = maxOf(a.buffTurnsLeft, b.buffTurnsLeft)
        val sharedDmgRed = maxOf(a.damageReductionTurns, b.damageReductionTurns)
        val sharedStealth = maxOf(a.stealthTurnsLeft, b.stealthTurnsLeft)
        val sharedWrathMove = maxOf(a.wrathNextTurnMoveBonusCm, b.wrathNextTurnMoveBonusCm)
        val sharedWrathDice = maxOf(a.wrathChargeBonusDice, b.wrathChargeBonusDice)

        val na = a.copy(
            hasFeelNoPain = sharedFnp,
            meleeChargeBuffActive = sharedMeleeCharge,
            bladeguardRerollBuffActive = sharedBladeguardRr,
            legionaryWoundRerollBuffActive = sharedLegionaryRr,
            unholyBloodshedActive = sharedUnholy,
            darkPactApBuffActive = sharedPactAp,
            darkPactRerollUsed = sharedPactRr,
            chaosLordGloryBuffActive = sharedGlory,
            titusXenosBaneActive = sharedXenosBane,
            titusBlackshieldAuraActive = sharedBlackshieldAura,
            titusBlackshieldMeleeStacks = sharedTitusStacks,
            titusBlackshieldStacksThisTurn = sharedTitusTurnStacks,
            deathwatchXenosBuffActive = sharedDwBuff,
            innerCircleMeleeStacks = sharedInnerCircleStacks,
            buffTurnsLeft = sharedBuffTurns,
            damageReductionTurns = sharedDmgRed,
            stealthTurnsLeft = sharedStealth,
            wrathNextTurnMoveBonusCm = sharedWrathMove,
            wrathChargeBonusDice = sharedWrathDice
        )
        val nb = b.copy(
            hasFeelNoPain = sharedFnp,
            meleeChargeBuffActive = sharedMeleeCharge,
            bladeguardRerollBuffActive = sharedBladeguardRr,
            legionaryWoundRerollBuffActive = sharedLegionaryRr,
            unholyBloodshedActive = sharedUnholy,
            darkPactApBuffActive = sharedPactAp,
            darkPactRerollUsed = sharedPactRr,
            chaosLordGloryBuffActive = sharedGlory,
            titusXenosBaneActive = sharedXenosBane,
            titusBlackshieldAuraActive = sharedBlackshieldAura,
            titusBlackshieldMeleeStacks = sharedTitusStacks,
            titusBlackshieldStacksThisTurn = sharedTitusTurnStacks,
            deathwatchXenosBuffActive = sharedDwBuff,
            innerCircleMeleeStacks = sharedInnerCircleStacks,
            buffTurnsLeft = sharedBuffTurns,
            damageReductionTurns = sharedDmgRed,
            stealthTurnsLeft = sharedStealth,
            wrathNextTurnMoveBonusCm = sharedWrathMove,
            wrathChargeBonusDice = sharedWrathDice
        )
        return na to nb
    }

    fun hasMalumCaedoTeamAura(unit: BattleUnit, allUnits: List<BattleUnit>?): Boolean {
        if (allUnits == null) return false
        if (unit.isMalumCaedo) return true
        val partner = partnerOf(unit, allUnits)
        if (partner?.isMalumCaedo == true) return true
        return allUnits.any { it.isAlive && it.isAllyOf(unit) && it.isMalumCaedo }
    }

    fun effectiveAttackedCountThisEnemyTurn(unit: BattleUnit, allUnits: List<BattleUnit>?): Int {
        var cnt = unit.attackedCountThisEnemyTurn
        val partner = partnerOf(unit, allUnits)
        if (partner != null) {
            cnt = maxOf(cnt, partner.attackedCountThisEnemyTurn)
        }
        return cnt
    }

    fun feelNoPainTarget(
        unit: BattleUnit,
        allUnits: List<BattleUnit>? = null,
        attacker: BattleUnit? = null
    ): Int? {
        var best: Int? = null
        fun consider(target: Int?) {
            val valid = target?.takeIf { it in 2..6 } ?: return
            val cur = best
            best = if (cur == null) valid else minOf(cur, valid)
        }
        if (unit.isCaptainTitus) {
            consider(5)
        }
        if (hasEffectivePassive(unit, "titus_blackshield", allUnits)) {
            consider(if (attacker?.faction == com.example.model.Faction.XENOS) 4 else 5)
        }
        if (unit.isMalumCaedo || unit.template.feelNoPainTarget == 4 || hasEffectivePassive(unit, "malum_caedo", allUnits)) {
            consider(4)
        }
        val selfTplFnp = unit.template.feelNoPainTarget?.takeIf { it in 2..6 }
        consider(selfTplFnp)
        for (pid in unit.inheritedPassiveIds) {
            when (pid) {
                "captain_titus" -> consider(5)
                "titus_blackshield" -> consider(if (attacker?.faction == com.example.model.Faction.XENOS) 4 else 5)
                "malum_caedo" -> consider(4)
                else -> DefaultCatalog.defaultTemplates.firstOrNull { it.id == pid }?.feelNoPainTarget?.let(::consider)
            }
        }
        // Mutually share Feel No Pain between Leader and attached Bodyguard Squad
        val partner = partnerOf(unit, allUnits)
        if (partner != null) {
            if (partner.isCaptainTitus) consider(5)
            if (partner.isTitusBlackshield) consider(if (attacker?.faction == com.example.model.Faction.XENOS) 4 else 5)
            if (partner.isMalumCaedo || partner.template.feelNoPainTarget == 4) consider(4)
            val partnerTplFnp = partner.template.feelNoPainTarget?.takeIf { it in 2..6 }
            consider(partnerTplFnp)
            if (partnerTplFnp == null && partner.hasFeelNoPain) {
                consider(if (partner.isMalumCaedo) 4 else 5)
            }
            for (pid in partner.inheritedPassiveIds) {
                when (pid) {
                    "captain_titus" -> consider(5)
                    "titus_blackshield" -> consider(if (attacker?.faction == com.example.model.Faction.XENOS) 4 else 5)
                    "malum_caedo" -> consider(4)
                    else -> DefaultCatalog.defaultTemplates.firstOrNull { it.id == pid }?.feelNoPainTarget?.let(::consider)
                }
            }
        }
        if (best == null && unit.hasFeelNoPain) {
            consider(if (unit.isMalumCaedo) 4 else 5)
        }
        return best
    }

    fun unitHasFeelNoPain(unit: BattleUnit, allUnits: List<BattleUnit>? = null, attacker: BattleUnit? = null): Boolean =
        feelNoPainTarget(unit, allUnits, attacker) != null

    fun unitHasBladeguardReroll(unit: BattleUnit, allUnits: List<BattleUnit>? = null): Boolean =
        unit.template.archetype == UnitArchetype.BLADEGUARD ||
            unit.bladeguardRerollBuffActive ||
            hasEffectivePassive(unit, "bladeguard_veterans", allUnits) ||
            (partnerOf(unit, allUnits)?.let {
                it.template.archetype == UnitArchetype.BLADEGUARD || it.bladeguardRerollBuffActive
            } == true)

    fun unitIsStationary(unit: BattleUnit, allUnits: List<BattleUnit>? = null): Boolean {
        val selfStationary = unit.moveCmLeft >= unit.template.moveCm - 0.1f && !unit.hasAdvanced
        if (!selfStationary) return false
        val partner = partnerOf(unit, allUnits) ?: return true
        return partner.moveCmLeft >= partner.template.moveCm - 0.1f && !partner.hasAdvanced
    }

    fun modelWorldPositionsAt(
        unit: BattleUnit,
        atX: Float,
        atY: Float,
        allUnits: List<BattleUnit>? = null
    ): List<WorldPos> {
        val count = unit.aliveModels.coerceIn(1, 20)
        val hasAttachedLeader = if (allUnits != null) {
            unit.attachedLeaderUid != null && allUnits.any { it.uid == unit.attachedLeaderUid && it.isAlive }
        } else {
            unit.attachedLeaderUid != null
        }
        if (count <= 1 && !hasAttachedLeader) {
            return listOf(WorldPos(atX, atY))
        }
        val baseDiam = SquadFormation.effectiveBaseDiameterTiles(unit.template.baseDiameterMm)
        val leaderDiam = if (allUnits != null && unit.attachedLeaderUid != null) {
            allUnits.firstOrNull { it.uid == unit.attachedLeaderUid && it.isAlive }
                ?.let { SquadFormation.effectiveBaseDiameterTiles(it.template.baseDiameterMm) }
                ?: SquadFormation.tabletopBaseDiameterTiles(40)
        } else {
            SquadFormation.tabletopBaseDiameterTiles(40)
        }
        val out = ArrayList<WorldPos>(count)
        val offsetBuf = FloatArray(2)
        for (mIdx in 0 until count) {
            SquadFormation.writeModelOffset(
                count = count,
                idx = mIdx,
                effectiveBaseDiamTiles = baseDiam,
                hasAttachedLeader = hasAttachedLeader,
                leaderBaseDiamTiles = leaderDiam,
                unitUid = unit.uid,
                outOffset = offsetBuf
            )
            out.add(WorldPos(atX + offsetBuf[0], atY + offsetBuf[1]))
        }
        return out
    }

    fun modelWorldPositions(unit: BattleUnit, allUnits: List<BattleUnit>? = null): List<WorldPos> =
        modelWorldPositionsAt(unit, unit.worldX, unit.worldY, allUnits)

    fun leadingModelProjectionTiles(
        unit: BattleUnit,
        dirX: Float,
        dirY: Float,
        allUnits: List<BattleUnit>? = null
    ): Float {
        var maxProj = 0f
        val own = modelWorldPositionsAt(unit, 0f, 0f, allUnits)
        for (i in own.indices) {
            val p = own[i].x * dirX + own[i].y * dirY
            if (p > maxProj) maxProj = p
        }
        val partner = partnerOf(unit, allUnits)
        if (partner != null) {
            val partnerModels = modelWorldPositionsAt(partner, 0f, 0f, allUnits)
            for (i in partnerModels.indices) {
                val p = partnerModels[i].x * dirX + partnerModels[i].y * dirY
                if (p > maxProj) maxProj = p
            }
        }
        return maxProj
    }

    fun isWorldWalkable(
        wx: Float,
        wy: Float,
        movingUnitUid: String,
        allUnits: List<BattleUnit>,
        map: Array<Array<TerrainType>>
    ): Boolean {
        if (wx < 0f || wx > (W - 1).toFloat() || wy < 0f || wy > (H - 1).toFloat()) return false
        val gx = wx.roundToInt().coerceIn(0, W - 1)
        val gy = wy.roundToInt().coerceIn(0, H - 1)
        if (!MapGenerator.isWalkable(map[gy][gx])) return false

        // Keep unit base clear of nearby solid rock/tree obstacles
        for (oy in -1..1) {
            for (ox in -1..1) {
                val tx = gx + ox
                val ty = gy + oy
                if (tx in 0 until W && ty in 0 until H && !MapGenerator.isWalkable(map[ty][tx])) {
                    if (abs(wx - tx) < 0.66f && abs(wy - ty) < 0.66f) return false
                }
            }
        }

        val movingUnit = allUnits.firstOrNull { it.uid == movingUnitUid }
        // Prevent overlapping other alive squads (excluding attached Leader/Bodyguard partner)
        for (i in allUnits.indices) {
            val u = allUnits[i]
            if (u.isAlive &&
                u.uid != movingUnitUid &&
                u.uid != movingUnit?.attachedLeaderUid &&
                u.uid != movingUnit?.bodyguardUid
            ) {
                if (hypot(wx - u.worldX, wy - u.worldY) < BASE_SEPARATION_TILES) return false
            }
        }
        return true
    }

    fun canWalkStraightCm(
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        movingUnitUid: String,
        allUnits: List<BattleUnit>,
        map: Array<Array<TerrainType>>
    ): Boolean {
        val dist = hypot(toX - fromX, toY - fromY)
        val steps = (dist / 0.18f).toInt().coerceAtLeast(1)
        for (s in 1..steps) {
            val t = s / steps.toFloat()
            val px = fromX + (toX - fromX) * t
            val py = fromY + (toY - fromY) * t
            if (!isWorldWalkable(px, py, movingUnitUid, allUnits, map)) return false
        }
        return true
    }

    fun computeCmMovePreview(
        unit: BattleUnit,
        destX: Float,
        destY: Float,
        allUnits: List<BattleUnit>,
        map: Array<Array<TerrainType>>
    ): MovePreview? {
        if (unit.moveCmLeft < 0.15f || unit.isCloaked || isEngagedInMelee(unit, allUnits)) return null
        val tx = destX.coerceIn(0f, (W - 1).toFloat())
        val ty = destY.coerceIn(0f, (H - 1).toFloat())
        if (!isWorldWalkable(tx, ty, unit.uid, allUnits, map)) return null
        val rawCenterDist = hypot(tx - unit.worldX, ty - unit.worldY)
        if (rawCenterDist < 0.05f) return null

        val dirX = (tx - unit.worldX) / rawCenterDist
        val dirY = (ty - unit.worldY) / rawCenterDist
        val leadProj = leadingModelProjectionTiles(unit, dirX, dirY, allUnits)
        val (targetX, targetY) = if (rawCenterDist > leadProj + 0.05f) {
            val moveTiles = rawCenterDist - leadProj
            (unit.worldX + dirX * moveTiles).coerceIn(0f, (W - 1).toFloat()) to
                (unit.worldY + dirY * moveTiles).coerceIn(0f, (H - 1).toFloat())
        } else {
            tx to ty
        }
        if (!isWorldWalkable(targetX, targetY, unit.uid, allUnits, map)) return null
        val straightDistTiles = hypot(targetX - unit.worldX, targetY - unit.worldY)
        if (straightDistTiles < 0.05f) return null

        if (canWalkStraightCm(unit.worldX, unit.worldY, targetX, targetY, unit.uid, allUnits, map)) {
            val distCm = straightDistTiles * CM_PER_TILE
            if (distCm <= unit.moveCmLeft + 0.05f) {
                return MovePreview(targetX, targetY, distCm, listOf(WorldPos(targetX, targetY)))
            }
            return null
        }

        // Obstacle avoidance via BFS grid waypoints + final continuous endpoint
        val destTile = GridPos(targetX.roundToInt().coerceIn(0, W - 1), targetY.roundToInt().coerceIn(0, H - 1))
        val search = computeReachableTiles(unit, map, allUnits, allowExtraBuffer = true)
        val tilePath = reconstructPath(destTile, unit.pos, search.parents)
        if (tilePath.isEmpty() && destTile != unit.pos) return null

        val worldPath = ArrayList<WorldPos>(tilePath.size + 1)
        var prevX = unit.worldX
        var prevY = unit.worldY
        var totalTiles = 0f
        for (i in tilePath.indices) {
            val p = tilePath[i]
            val wx = if (i == tilePath.lastIndex) targetX else p.x.toFloat()
            val wy = if (i == tilePath.lastIndex) targetY else p.y.toFloat()
            totalTiles += hypot(wx - prevX, wy - prevY)
            worldPath.add(WorldPos(wx, wy))
            prevX = wx
            prevY = wy
        }
        if (worldPath.isEmpty()) {
            totalTiles = straightDistTiles
            worldPath.add(WorldPos(targetX, targetY))
        }
        val distCm = totalTiles * CM_PER_TILE
        return if (distCm <= unit.moveCmLeft + 0.05f) {
            MovePreview(targetX, targetY, distCm, worldPath)
        } else null
    }

    fun computeForwardCmPreview(
        unit: BattleUnit,
        requestedCm: Float,
        allUnits: List<BattleUnit>,
        map: Array<Array<TerrainType>>
    ): MovePreview? {
        if (unit.isCloaked || isEngagedInMelee(unit, allUnits)) return null
        val targetCm = minOf(requestedCm, unit.moveCmLeft)
        if (targetCm < 0.15f) return null
        val rad = Math.toRadians(unit.facingDeg.toDouble())
        val dirX = cos(rad).toFloat()
        val dirY = -sin(rad).toFloat()

        val stepCm = 0.25f
        val maxSteps = (targetCm / stepCm).toInt().coerceAtLeast(1)
        var lastValidX = unit.worldX
        var lastValidY = unit.worldY
        var movedCm = 0f

        for (s in 1..maxSteps) {
            val tryCm = minOf(targetCm, s * stepCm)
            val tryTiles = tryCm / CM_PER_TILE
            val nx = unit.worldX + dirX * tryTiles
            val ny = unit.worldY + dirY * tryTiles
            if (!isWorldWalkable(nx, ny, unit.uid, allUnits, map)) break
            lastValidX = nx
            lastValidY = ny
            movedCm = tryCm
        }
        if (movedCm < 0.15f) return null
        return MovePreview(lastValidX, lastValidY, movedCm, listOf(WorldPos(lastValidX, lastValidY)))
    }

    /**
     * Zero-GC-overhead flat primitive BFS for weighted pathfinding on 16x14 grid.
     */
    fun computeReachableTiles(
        unit: BattleUnit,
        map: Array<Array<TerrainType>>,
        units: List<BattleUnit>,
        allowExtraBuffer: Boolean = false,
        maxMpOverride: Int? = null
    ): MoveSearchResult {
        if (unit.isCloaked || isEngagedInMelee(unit, units)) return MoveSearchResult(emptyMap(), emptyMap())
        val maxMp = maxMpOverride ?: ((unit.moveCmLeft / CM_PER_TILE).toInt() + if (allowExtraBuffer) 2 else 0)
        if (maxMp <= 0) return MoveSearchResult(emptyMap(), emptyMap())

        val occupied = BooleanArray(TOTAL_CELLS)
        for (gy in 0 until H) {
            for (gx in 0 until W) {
                val wx = gx.toFloat()
                val wy = gy.toFloat()
                for (i in units.indices) {
                    val u = units[i]
                    if (u.isAlive &&
                        u.uid != unit.uid &&
                        u.uid != unit.attachedLeaderUid &&
                        u.uid != unit.bodyguardUid
                    ) {
                        if (hypot(wx - u.worldX, wy - u.worldY) < BASE_SEPARATION_TILES) {
                            occupied[gy * W + gx] = true
                        }
                    }
                }
            }
        }

        val dist = IntArray(TOTAL_CELLS) { Int.MAX_VALUE }
        val parentIdx = IntArray(TOTAL_CELLS) { -1 }
        val queue = IntArray(TOTAL_CELLS * 2)
        var head = 0
        var tail = 0

        val startIdx = unit.y * W + unit.x
        dist[startIdx] = 0
        queue[tail++] = startIdx

        while (head < tail) {
            val currIdx = queue[head++]
            val cx = currIdx % W
            val cy = currIdx / W
            val currCost = dist[currIdx]

            for (dir in 0 until 4) {
                val nx = cx + DX[dir]
                val ny = cy + DY[dir]
                if (nx !in 0 until W || ny !in 0 until H) continue
                val nIdx = ny * W + nx
                if (occupied[nIdx]) continue
                val terrain = map[ny][nx]
                if (!MapGenerator.isWalkable(terrain)) continue

                val nextCost = currCost + MapGenerator.moveCost(terrain)
                if (nextCost <= maxMp && nextCost < dist[nIdx]) {
                    dist[nIdx] = nextCost
                    parentIdx[nIdx] = currIdx
                    if (tail < queue.size) {
                        queue[tail++] = nIdx
                    }
                }
            }
        }

        val costs = HashMap<GridPos, Int>(48)
        val parents = HashMap<GridPos, GridPos>(48)
        for (idx in 0 until TOTAL_CELLS) {
            val d = dist[idx]
            if (idx != startIdx && d <= maxMp) {
                val pos = GridPos(idx % W, idx / W)
                costs[pos] = d
                val pIdx = parentIdx[idx]
                if (pIdx >= 0) {
                    parents[pos] = GridPos(pIdx % W, pIdx / W)
                }
            }
        }
        return MoveSearchResult(costs, parents)
    }

    fun reconstructPath(target: GridPos, start: GridPos, parents: Map<GridPos, GridPos>): List<GridPos> {
        val path = mutableListOf<GridPos>()
        var curr: GridPos? = target
        while (curr != null && curr != start) {
            path.add(curr)
            curr = parents[curr]
        }
        return path.reversed()
    }

    fun hasLineOfSight(
        fromX: Int,
        fromY: Int,
        toX: Int,
        toY: Int,
        map: Array<Array<TerrainType>>
    ): Boolean {
        val dx = abs(toX - fromX)
        val dy = abs(toY - fromY)
        val sx = if (fromX < toX) 1 else -1
        val sy = if (fromY < toY) 1 else -1
        var err = dx - dy
        var cx = fromX
        var cy = fromY

        while (true) {
            if (cx == toX && cy == toY) return true
            if (!(cx == fromX && cy == fromY)) {
                if (MapGenerator.blocksLos(map[cy][cx])) return false
            }
            val e2 = 2 * err
            val stepX = e2 > -dy
            val stepY = e2 < dx
            if (stepX && stepY) {
                val nx = cx + sx
                val ny = cy + sy
                val blockX = nx in 0 until W && cy in 0 until H && MapGenerator.blocksLos(map[cy][nx])
                val blockY = cx in 0 until W && ny in 0 until H && MapGenerator.blocksLos(map[ny][cx])
                if (blockX && blockY) return false
            }
            if (stepX) {
                err -= dy
                cx += sx
            }
            if (stepY) {
                err += dx
                cy += sy
            }
        }
    }

    fun hasLineOfSight(from: GridPos, to: GridPos, map: Array<Array<TerrainType>>): Boolean =
        hasLineOfSight(from.x, from.y, to.x, to.y, map)

    fun hasCoverBetween(
        atkX: Int,
        atkY: Int,
        defX: Int,
        defY: Int,
        map: Array<Array<TerrainType>>
    ): Boolean {
        val defTerrain = map[defY][defX]
        if (defTerrain == TerrainType.CRATER || defTerrain == TerrainType.OBJECTIVE) {
            return true
        }
        val dirX = (atkX - defX).coerceIn(-1, 1)
        val dirY = (atkY - defY).coerceIn(-1, 1)
        val cx1 = defX + dirX
        if (cx1 in 0 until W && !(cx1 == atkX && defY == atkY)) {
            if (MapGenerator.isProp(map[defY][cx1])) return true
        }
        val cy2 = defY + dirY
        if (cy2 in 0 until H && !(defX == atkX && cy2 == atkY)) {
            if (MapGenerator.isProp(map[cy2][defX])) return true
        }
        return false
    }

    fun isWithinDeploymentZone(gx: Int, gy: Int, teamIndex: Int): Boolean {
        if (gx !in 0 until W || gy !in 0 until H) return false
        return if (teamIndex == 0) {
            gx in 0 until MapGenerator.DEPLOY_COLS
        } else {
            gx in (W - MapGenerator.DEPLOY_COLS) until W
        }
    }

    fun evaluateCoverTag(
        atkX: Float,
        atkY: Float,
        defender: BattleUnit,
        map: Array<Array<TerrainType>>,
        ignoreCover: Boolean = false
    ): CoverTag {
        val gx = atkX.roundToInt().coerceIn(0, W - 1)
        val gy = atkY.roundToInt().coerceIn(0, H - 1)
        return when {
            !ignoreCover && hasCoverBetween(gx, gy, defender.x, defender.y, map) -> CoverTag.COVER
            else -> CoverTag.OPEN
        }
    }

    fun evaluateCoverTag(
        atkX: Int,
        atkY: Int,
        defender: BattleUnit,
        map: Array<Array<TerrainType>>,
        ignoreCover: Boolean = false
    ): CoverTag = evaluateCoverTag(atkX.toFloat(), atkY.toFloat(), defender, map, ignoreCover)

    fun evaluateCoverTag(
        attacker: BattleUnit,
        defender: BattleUnit,
        map: Array<Array<TerrainType>>,
        ignoreCover: Boolean = false
    ): CoverTag = evaluateCoverTag(attacker.worldX, attacker.worldY, defender, map, ignoreCover)

    fun isWithinHalfRange(distTiles: Float?, range: Int): Boolean =
        distTiles != null && range > 1 && distTiles <= (range * 0.5f) + 0.05f

    fun weaponRange(attacker: BattleUnit, mode: WeaponMode): Int = when (mode) {
        WeaponMode.MAIN -> attacker.template.range
        WeaponMode.MELEE -> 1
        WeaponMode.EXTRA_MELEE -> attacker.activeExtraMeleeProfile()?.range ?: 1
        WeaponMode.PISTOL -> attacker.template.pistolRange
        WeaponMode.AUX_RANGED -> attacker.template.auxRangedProfile?.range ?: 1
        WeaponMode.AUX_RANGED_2 -> attacker.template.auxRangedProfile2?.range ?: 1
        WeaponMode.SKILL -> when (attacker.template.archetype) {
            UnitArchetype.CARNIFEX -> 3
            UnitArchetype.HIVE_TYRANT -> 4
            UnitArchetype.DREADNOUGHT -> 6
            else -> attacker.template.range
        }
    }

    fun weaponTwinLinked(attacker: BattleUnit, mode: WeaponMode, isMelee: Boolean): Boolean = when (mode) {
        WeaponMode.MAIN -> if (isMelee) attacker.template.effectiveMeleeTwinLinked else attacker.template.mainTwinLinked
        WeaponMode.MELEE -> attacker.template.effectiveMeleeTwinLinked
        WeaponMode.EXTRA_MELEE -> attacker.activeExtraMeleeProfile()?.twinLinked == true
        WeaponMode.PISTOL -> attacker.template.pistolTwinLinked
        WeaponMode.AUX_RANGED -> attacker.template.auxRangedProfile?.twinLinked == true
        WeaponMode.AUX_RANGED_2 -> attacker.template.auxRangedProfile2?.twinLinked == true
        WeaponMode.SKILL -> if (isMelee) attacker.template.effectiveMeleeTwinLinked else attacker.template.mainTwinLinked
    }

    fun weaponMelta(attacker: BattleUnit, mode: WeaponMode, isMelee: Boolean): Int = when (mode) {
        WeaponMode.MAIN -> if (isMelee) 0 else attacker.template.mainMelta
        WeaponMode.MELEE -> 0
        WeaponMode.EXTRA_MELEE -> attacker.activeExtraMeleeProfile()?.melta ?: 0
        WeaponMode.PISTOL -> attacker.template.pistolMelta
        WeaponMode.AUX_RANGED -> attacker.template.auxRangedProfile?.melta ?: 0
        WeaponMode.AUX_RANGED_2 -> attacker.template.auxRangedProfile2?.melta ?: 0
        WeaponMode.SKILL -> if (isMelee) 0 else attacker.template.mainMelta
    }.coerceAtLeast(0)

    fun weaponRapidFire(attacker: BattleUnit, mode: WeaponMode, isMelee: Boolean): Int = when (mode) {
        WeaponMode.MAIN -> if (isMelee) 0 else attacker.template.mainRapidFire
        WeaponMode.MELEE -> 0
        WeaponMode.EXTRA_MELEE -> 0
        WeaponMode.PISTOL -> attacker.template.pistolRapidFire
        WeaponMode.AUX_RANGED -> attacker.template.auxRangedProfile?.rapidFire ?: 0
        WeaponMode.AUX_RANGED_2 -> attacker.template.auxRangedProfile2?.rapidFire ?: 0
        WeaponMode.SKILL -> if (isMelee) 0 else attacker.template.mainRapidFire
    }.coerceAtLeast(0)

    fun weaponAntiFly(attacker: BattleUnit, mode: WeaponMode, isMelee: Boolean): Int = when (mode) {
        WeaponMode.MAIN -> if (isMelee) 0 else attacker.template.mainAntiFly
        WeaponMode.MELEE -> 0
        WeaponMode.EXTRA_MELEE -> attacker.activeExtraMeleeProfile()?.antiFly ?: 0
        WeaponMode.PISTOL -> attacker.template.pistolAntiFly
        WeaponMode.AUX_RANGED -> attacker.template.auxRangedProfile?.antiFly ?: 0
        WeaponMode.AUX_RANGED_2 -> attacker.template.auxRangedProfile2?.antiFly ?: 0
        WeaponMode.SKILL -> if (isMelee) 0 else attacker.template.mainAntiFly
    }

    fun weaponAntiMonster(attacker: BattleUnit, mode: WeaponMode, isMelee: Boolean): Int = when (mode) {
        WeaponMode.MAIN, WeaponMode.SKILL -> if (isMelee) 0 else attacker.template.mainAntiMonster
        else -> 0
    }

    fun weaponAntiVehicle(attacker: BattleUnit, mode: WeaponMode, isMelee: Boolean): Int = when (mode) {
        WeaponMode.MAIN, WeaponMode.SKILL -> if (isMelee) 0 else attacker.template.mainAntiVehicle
        else -> 0
    }

    fun weaponHasImpaled(attacker: BattleUnit, mode: WeaponMode, isMelee: Boolean): Boolean = when (mode) {
        WeaponMode.MAIN, WeaponMode.SKILL -> !isMelee && attacker.template.mainImpaled
        else -> false
    }

    fun weaponHasSupercharge(attacker: BattleUnit, mode: WeaponMode, isMeleeOverride: Boolean = false): Boolean {
        val isMelee = isMeleeOverride || modeUsesMelee(attacker, mode)
        if (isMelee) return false
        return when (mode) {
            WeaponMode.MAIN, WeaponMode.SKILL -> attacker.template.mainHasSupercharge
            WeaponMode.PISTOL -> attacker.template.pistolHasSupercharge
            WeaponMode.AUX_RANGED -> attacker.template.auxRangedProfile?.hasSupercharge == true
            WeaponMode.AUX_RANGED_2 -> attacker.template.auxRangedProfile2?.hasSupercharge == true
            else -> false
        }
    }

    fun isSuperchargeActive(attacker: BattleUnit, mode: WeaponMode, isMeleeOverride: Boolean = false): Boolean {
        val isMelee = isMeleeOverride || modeUsesMelee(attacker, mode)
        if (isMelee) return false
        if (attacker.template.archetype == UnitArchetype.HELLBLASTER && mode == WeaponMode.SKILL) return true
        return attacker.superchargeEnabled && weaponHasSupercharge(attacker, mode, isMeleeOverride)
    }

    fun weaponHazardous(attacker: BattleUnit, mode: WeaponMode, isMeleeOverride: Boolean = false): Boolean {
        val isMelee = isMeleeOverride || modeUsesMelee(attacker, mode)
        if (isMelee) return false
        val scActive = isSuperchargeActive(attacker, mode, isMeleeOverride)
        return when (mode) {
            WeaponMode.MAIN, WeaponMode.SKILL ->
                attacker.template.mainWeaponHazardous || (scActive && attacker.template.mainSuperchargeHazardous)
            WeaponMode.PISTOL ->
                attacker.template.pistolHazardous || (scActive && attacker.template.pistolSuperchargeHazardous)
            WeaponMode.AUX_RANGED -> {
                val aux = attacker.template.auxRangedProfile
                (aux?.hazardous == true) || (scActive && aux?.superchargeHazardous == true)
            }
            WeaponMode.AUX_RANGED_2 -> {
                val aux2 = attacker.template.auxRangedProfile2
                (aux2?.hazardous == true) || (scActive && aux2?.superchargeHazardous == true)
            }
            else -> false
        }
    }

    fun hazardousWeaponCount(attacker: BattleUnit, mode: WeaponMode): Int {
        if (!attacker.isAlive) return 0
        return when {
            attacker.template.squadSize <= 1 -> 1
            mode == WeaponMode.AUX_RANGED && attacker.template.archetype == UnitArchetype.TRAITOR_GUARDSMAN -> 1
            else -> attacker.aliveModels.coerceAtLeast(1)
        }
    }

    fun weaponLethalHits(
        attacker: BattleUnit,
        mode: WeaponMode,
        isMelee: Boolean,
        darkPactChoice: DarkPactChoice = DarkPactChoice.NONE
    ): Boolean {
        if (darkPactChoice == DarkPactChoice.LETHAL_HITS) return true
        return when (mode) {
            WeaponMode.MAIN, WeaponMode.MELEE, WeaponMode.SKILL -> {
                if ((attacker.isChaosLord || attacker.isInnerCircleCompanion) && isMelee) {
                    if (attacker.chaosLordMeleeChoice == 1 && attacker.template.auxMeleeProfile != null) {
                        attacker.template.auxMeleeProfile.lethalHits
                    } else {
                        attacker.template.mainLethalHits
                    }
                } else if (isMelee && attacker.template.isRangedMain) {
                    false
                } else {
                    attacker.template.mainLethalHits
                }
            }
            WeaponMode.EXTRA_MELEE -> attacker.activeExtraMeleeProfile()?.lethalHits == true
            else -> false
        }
    }

    fun weaponDevastatingWounds(
        attacker: BattleUnit,
        mode: WeaponMode,
        darkPactChoice: DarkPactChoice = DarkPactChoice.NONE,
        allUnits: List<BattleUnit>? = null,
        target: BattleUnit? = null
    ): Boolean {
        val hasPossessedPassive = hasEffectivePassive(attacker, "possessed", allUnits)
        val bloodshedActive = attacker.unholyBloodshedActive || partnerOf(attacker, allUnits)?.unholyBloodshedActive == true
        if (hasPossessedPassive && (darkPactChoice != DarkPactChoice.NONE || bloodshedActive)) {
            return true
        }
        if (bloodshedActive) {
            return true
        }
        val isInvaderAtv = attacker.template.archetype == UnitArchetype.INVADER_ATV || attacker.template.id == "invader_atvs"
        if (isInvaderAtv && mode == WeaponMode.MAIN && target != null && isMonsterOrVehicle(target)) {
            return false
        }
        return when (mode) {
            WeaponMode.MAIN -> attacker.template.mainDevastatingWounds
            WeaponMode.PISTOL -> attacker.template.pistolDevastatingWounds
            WeaponMode.AUX_RANGED -> attacker.template.auxRangedProfile?.devastatingWounds == true
            WeaponMode.AUX_RANGED_2 -> attacker.template.auxRangedProfile2?.devastatingWounds == true
            WeaponMode.EXTRA_MELEE -> attacker.activeExtraMeleeProfile()?.devastatingWounds == true
            else -> false
        }
    }

    fun weaponCleave(attacker: BattleUnit, mode: WeaponMode, isMelee: Boolean, allUnits: List<BattleUnit>? = null): Int {
        var base = when (mode) {
            WeaponMode.MAIN, WeaponMode.MELEE, WeaponMode.SKILL -> if (isMelee) attacker.template.mainCleave else 0
            WeaponMode.EXTRA_MELEE -> if (isMelee) attacker.activeExtraMeleeProfile()?.cleave ?: 0 else 0
            else -> 0
        }.coerceAtLeast(0)
        val partner = partnerOf(attacker, allUnits)
        val isChargingOrCharged = attacker.hasCharged || attacker.wasChargedByEnemy || partner?.hasCharged == true || partner?.wasChargedByEnemy == true
        if (isMelee && isChargingOrCharged && hasMalumCaedoTeamAura(attacker, allUnits)) {
            base += 1
        }
        return base
    }

    fun modeUsesMelee(attacker: BattleUnit, mode: WeaponMode): Boolean =
        mode == WeaponMode.MELEE ||
            mode == WeaponMode.EXTRA_MELEE ||
            weaponRange(attacker, mode) <= 1 ||
            (mode == WeaponMode.MAIN && attacker.hasCharged && !isMonsterOrVehicle(attacker))

    fun effectiveIsMelee(attacker: BattleUnit, mode: WeaponMode, distTiles: Float): Boolean =
        mode == WeaponMode.MELEE ||
            mode == WeaponMode.EXTRA_MELEE ||
            weaponRange(attacker, mode) <= 1 ||
            (mode == WeaponMode.MAIN && attacker.hasCharged && !isMonsterOrVehicle(attacker) && distTiles <= MELEE_MAX_CENTER_TILES) ||
            (mode == WeaponMode.MAIN && !attacker.hasAdvanced && distTiles <= MELEE_MAX_CENTER_TILES && !isMonsterOrVehicle(attacker) && (!attacker.template.mainWeaponPistol || attacker.hasShot || attacker.hasFiredMain)) ||
            (mode == WeaponMode.SKILL && modeUsesMelee(attacker, mode))

    fun effectiveIsMelee(
        attacker: BattleUnit,
        mode: WeaponMode,
        defender: BattleUnit,
        atkX: Float = attacker.worldX,
        atkY: Float = attacker.worldY,
        allUnits: List<BattleUnit>? = null
    ): Boolean =
        mode == WeaponMode.MELEE ||
            mode == WeaponMode.EXTRA_MELEE ||
            weaponRange(attacker, mode) <= 1 ||
            (mode == WeaponMode.MAIN && attacker.hasCharged && !isMonsterOrVehicle(attacker) && isWithinMeleeReachAt(attacker, atkX, atkY, defender, allUnits)) ||
            (mode == WeaponMode.MAIN && !attacker.hasAdvanced && !isMonsterOrVehicle(attacker) && (!attacker.template.mainWeaponPistol || attacker.hasShot || attacker.hasFiredMain) && isWithinMeleeReachAt(attacker, atkX, atkY, defender, allUnits)) ||
            (mode == WeaponMode.SKILL && modeUsesMelee(attacker, mode))

    fun isEngagedInMelee(unit: BattleUnit, allUnits: List<BattleUnit>?): Boolean {
        if (!unit.isAlive || allUnits == null) return false
        return allUnits.any { other ->
            other.isAlive && other.isEnemyOf(unit) &&
                isWithinMeleeReach(unit, other, allUnits)
        }
    }

    fun isEngagedInMeleeAt(unit: BattleUnit, atX: Float, atY: Float, allUnits: List<BattleUnit>?): Boolean {
        if (!unit.isAlive || allUnits == null) return false
        return allUnits.any { other ->
            other.isAlive && other.isEnemyOf(unit) &&
                isWithinMeleeReachAt(unit, atX, atY, other, allUnits)
        }
    }

    fun canAdvance(unit: BattleUnit, allUnits: List<BattleUnit>?): Boolean =
        unit.canAdvance && !isEngagedInMelee(unit, allUnits)

    fun canUseMode(
        attacker: BattleUnit,
        mode: WeaponMode,
        allUnits: List<BattleUnit>? = null
    ): Boolean {
        val inMelee = isEngagedInMelee(attacker, allUnits)
        val canShootInMelee = isMonsterOrVehicle(attacker)
        val canFireMultipleRanged = attacker.canFireAllRanged
        return when (mode) {
            WeaponMode.MAIN -> {
                val rangedMain = attacker.template.range > 1
                when {
                    attacker.hasCharged -> if (canShootInMelee && rangedMain) false else !attacker.hasFought
                    attacker.hasAdvanced -> rangedMain && attacker.template.mainWeaponAssault && !attacker.hasFiredMain && (if (canFireMultipleRanged) true else !attacker.hasShot) && (canShootInMelee || !inMelee || attacker.template.mainWeaponPistol)
                    canShootInMelee -> if (rangedMain) !attacker.hasFiredMain else !attacker.hasFought
                    inMelee -> if (rangedMain && attacker.template.mainWeaponPistol && !attacker.hasFiredMain && (if (canFireMultipleRanged) true else !attacker.hasShot)) true else !attacker.hasFought
                    else -> if (rangedMain) !attacker.hasFiredMain && (if (canFireMultipleRanged) true else !attacker.hasShot) else !attacker.hasFought
                }
            }
            WeaponMode.MELEE ->
                attacker.isAlive &&
                    !attacker.hasFought &&
                    !attacker.hasAdvanced &&
                    (attacker.template.meleeAttacks > 0 || !attacker.template.isRangedMain)
            WeaponMode.EXTRA_MELEE ->
                attacker.hasExtraMelee &&
                    !attacker.hasFought &&
                    !attacker.hasUsedExtraMelee &&
                    !attacker.hasAdvanced
            WeaponMode.PISTOL ->
                attacker.template.hasPistol &&
                    attacker.pistolCooldownLeft == 0 &&
                    (if (canFireMultipleRanged) !attacker.hasFiredPistol else !attacker.hasShot) &&
                    !attacker.hasAdvanced &&
                    !attacker.hasCharged &&
                    (canShootInMelee || !inMelee || attacker.template.pistolIsPistol)
            WeaponMode.AUX_RANGED -> {
                val aux = attacker.template.auxRangedProfile
                aux != null &&
                    (if (canFireMultipleRanged) !attacker.hasFiredAux else !attacker.hasShot) &&
                    !attacker.hasCharged &&
                    (canShootInMelee || !inMelee) &&
                    (!attacker.hasAdvanced || aux.assault)
            }
            WeaponMode.AUX_RANGED_2 -> {
                val aux2 = attacker.template.auxRangedProfile2
                aux2 != null &&
                    (if (canFireMultipleRanged) !attacker.hasFiredAux2 else !attacker.hasShot) &&
                    !attacker.hasCharged &&
                    (canShootInMelee || !inMelee) &&
                    (!attacker.hasAdvanced || aux2.assault)
            }
            WeaponMode.SKILL -> when (attacker.template.archetype) {
                UnitArchetype.TERMINATOR, UnitArchetype.CHAOS_TERMINATOR -> attacker.skillCooldownLeft == 0 && attacker.moveCmLeft > 0f && !attacker.hasAdvanced && !attacker.hasCharged && !inMelee
                UnitArchetype.BIOVORE -> attacker.skillCooldownLeft == 0 && !attacker.hasShot && !attacker.hasAdvanced && !attacker.hasCharged && !inMelee
                UnitArchetype.SPORE_MINE -> attacker.isAlive
                UnitArchetype.HORMAGAUNT -> attacker.skillCooldownLeft == 0 && attacker.buffTurnsLeft == 0 && !attacker.hasCharged && !attacker.hasFought
                UnitArchetype.VON_RYANS_LEAPER -> attacker.skillCooldownLeft == 0 && !attacker.isCloaked && !attacker.hasFought && !inMelee
                UnitArchetype.ASSAULT_MARINE ->
                    attacker.skillCooldownLeft == 0 &&
                        !attacker.hasFought &&
                        !attacker.hasAdvanced &&
                        attacker.hasCharged &&
                        !attacker.meleeChargeBuffActive &&
                        inMelee
                UnitArchetype.DEVASTATOR_CENTURION ->
                    attacker.skillCooldownLeft == 0 &&
                        !attacker.centurionRerollHit1sActive &&
                        !attacker.hasCharged &&
                        !inMelee
                UnitArchetype.BLADEGUARD,
                UnitArchetype.BRUTALIS_DREADNOUGHT,
                UnitArchetype.DREADNOUGHT,
                UnitArchetype.CHAOS_SPAWN,
                UnitArchetype.POSSESSED,
                UnitArchetype.POSSESSED_CHAMPION,
                UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR,
                UnitArchetype.MALUM_CAEDO,
                UnitArchetype.CAPTAIN_TITUS,
                UnitArchetype.TITUS_BLACKSHIELD,
                UnitArchetype.DEATHWATCH_BLACKSHIELD,
                UnitArchetype.INNER_CIRCLE_COMPANION,
                UnitArchetype.PLAGUEBEARER,
                UnitArchetype.CHAOS_BIKER,
                UnitArchetype.BLOOD_SLAUGHTERER -> false
                UnitArchetype.LEGIONARY ->
                    attacker.skillCooldownLeft == 0 && !effectiveLegionaryWoundReroll(attacker, allUnits)
                UnitArchetype.CHAOS_LORD ->
                    attacker.skillCooldownLeft == 0 && !effectiveChaosLordGloryBuff(attacker, allUnits)
                else -> {
                    val isMeleeSkill = weaponRange(attacker, mode) <= 1
                    if (isMeleeSkill) {
                        attacker.skillCooldownLeft == 0 && !attacker.hasFought && !attacker.hasAdvanced
                    } else {
                        if (inMelee && !attacker.template.mainWeaponPistol) false else {
                            attacker.skillCooldownLeft == 0 &&
                                !attacker.hasShot &&
                                !attacker.hasCharged &&
                                (!attacker.hasAdvanced || attacker.template.mainWeaponAssault)
                        }
                    }
                }
            }
        }
    }

    fun weaponDisplayName(
        attacker: BattleUnit,
        mode: WeaponMode,
        isMelee: Boolean,
        allUnits: List<BattleUnit>? = null,
        defender: BattleUnit? = null
    ): String {
        val scActive = isSuperchargeActive(attacker, mode, isMelee)
        val isHaz = weaponHazardous(attacker, mode, isMelee)
        val scTag = if (scActive) " [SUPERCHARGE]" else ""
        val hazTag = if (isHaz) " [HAZARDOUS]" else ""
        return when (mode) {
            WeaponMode.EXTRA_MELEE -> {
                val baseExtra = "${attacker.activeExtraMeleeProfile()?.name ?: "Power Sword"} [EXTRA]"
                val tags = buildList {
                    if (effectiveDarkPactApBuff(attacker, allUnits)) add("-1AP PACT")
                    if (hasTitusXenosBane(attacker, defender, allUnits)) add("+1S -1AP XENOS")
                }
                if (tags.isEmpty()) baseExtra else "$baseExtra (${tags.joinToString(" ")})"
            }
            WeaponMode.PISTOL -> "${attacker.template.pistolWeaponName}$scTag$hazTag"
            WeaponMode.AUX_RANGED -> "${attacker.template.auxRangedProfile?.name ?: "Auxiliary Weapon"}$scTag$hazTag"
            WeaponMode.AUX_RANGED_2 -> "${attacker.template.auxRangedProfile2?.name ?: "Auxiliary Weapon 2"}$scTag$hazTag"
            WeaponMode.SKILL -> when (attacker.template.archetype) {
                UnitArchetype.HELLBLASTER -> "${attacker.template.mainWeaponName} (Supercharge)$hazTag"
                UnitArchetype.INCURSOR -> "${attacker.template.mainWeaponName} (Mark)"
                UnitArchetype.CARNIFEX -> "Bio-Plasma Blast"
                UnitArchetype.HIVE_TYRANT -> "Psychic Scream"
                else -> "${attacker.template.mainWeaponName} (${attacker.template.skillName})"
            }
            WeaponMode.MAIN, WeaponMode.MELEE -> {
                val baseName = if ((attacker.template.archetype == UnitArchetype.CHAOS_LORD || attacker.template.archetype == UnitArchetype.INNER_CIRCLE_COMPANION) && isMelee) {
                    if (attacker.chaosLordMeleeChoice == 1 && attacker.template.auxMeleeProfile != null) {
                        attacker.template.auxMeleeProfile.name
                    } else {
                        attacker.template.meleeWeaponName
                    }
                } else if ((isMelee || mode == WeaponMode.MELEE) && attacker.template.isRangedMain) {
                    attacker.template.effectiveMeleeWeaponName
                } else {
                    attacker.template.mainWeaponName
                }
                val xenosBaneOn = hasTitusXenosBane(attacker, defender, allUnits)
                val pactApOn = effectiveDarkPactApBuff(attacker, allUnits)
                if (!isMelee && mode != WeaponMode.MELEE) {
                    val buffs = buildList {
                        if (scActive) add("SUPERCHARGE")
                        if (isHaz) add("HAZARDOUS")
                        if (pactApOn) add("-1AP PACT")
                        if (xenosBaneOn) add("+1S -1AP XENOS")
                    }
                    if (buffs.isEmpty()) baseName else "$baseName (${buffs.joinToString(" ")})"
                } else {
                    val titusStacks = titusMeleeAttackStackBonus(attacker, allUnits)
                    val innerCircleStacks = innerCircleMeleeAttackStackBonus(attacker, allUnits)
                    val bikerChargeOn = attacker.template.archetype == UnitArchetype.CHAOS_BIKER && attacker.hasCharged
                    val buffs = buildList {
                        if (bikerChargeOn) add("+1S CHG")
                        if (effectiveChaosLordGloryBuff(attacker, allUnits)) add("+1 ALL GLORY")
                        if (pactApOn) add("-1AP PACT")
                        if (effectiveMeleeChargeBuff(attacker, allUnits)) add("+1S +1AP")
                        if (xenosBaneOn) add("+1S -1AP XENOS")
                        if (titusStacks > 0) add("+${titusStacks}A SLAYER")
                        if (innerCircleStacks > 0) add("+${innerCircleStacks}A COMPANION")
                        if (attacker.brutalisChargeBuffActive) add("+2S +1AP")
                        if (attacker.template.archetype == UnitArchetype.BRUTALIS_DREADNOUGHT && attacker.brutalisAttackStacks > 0) {
                            add("+${attacker.brutalisAttackStacks}A")
                        }
                        if (attacker.template.archetype == UnitArchetype.CHAOS_SPAWN && attacker.chaosSpawnBuffStacks > 0) {
                            add("+${attacker.chaosSpawnBuffStacks}S -${attacker.chaosSpawnBuffStacks}AP")
                        }
                    }
                    if (buffs.isEmpty()) baseName else "$baseName (${buffs.joinToString(" ")})"
                }
            }
        }
    }

    fun rollAdvanceBonus(rng: Random = Random.Default): Pair<Int, Float> {
        val roll = rng.nextInt(1, 7)
        return roll to roll.toFloat()
    }

    fun resolveAdvance(unit: BattleUnit, rng: Random = Random.Default): AdvanceResult {
        if (unit.template.archetype == UnitArchetype.BLOOD_SLAUGHTERER || unit.isBloodSlaughterer) {
            return AdvanceResult(
                rawRoll = 6,
                roll = 6,
                bonusCm = 6f,
                isAutoNoRoll = true,
                impaledPenalty = false
            )
        }
        val rawRoll = rng.nextInt(1, 7)
        val impaledPenalty = unit.impaledTurnsLeft > 0
        val netRoll = if (impaledPenalty) (rawRoll - 2).coerceAtLeast(0) else rawRoll
        return AdvanceResult(
            rawRoll = rawRoll,
            roll = netRoll,
            bonusCm = netRoll.toFloat(),
            isAutoNoRoll = false,
            impaledPenalty = impaledPenalty
        )
    }

    fun findChargeEngagementSpot(
        charger: BattleUnit,
        target: BattleUnit,
        allUnits: List<BattleUnit>,
        map: Array<Array<TerrainType>>
    ): ChargePreview? {
        if (!charger.canCharge || isEngagedInMelee(charger, allUnits) || !target.isAlive || target.isCloaked || charger.isAllyOf(target) || isAttachedPartner(charger, target)) return null
        if (isWithinMeleeReach(charger, target, allUnits)) return null
        val curCenterDist = hypot(charger.worldX - target.worldX, charger.worldY - target.worldY)
        val hasWrathCharge = charger.wrathChargeBonusDice > 0 || (partnerOf(charger, allUnits)?.wrathChargeBonusDice ?: 0) > 0
        val maxChargeCmAllowed = 12.0f + (if (hasWrathCharge) 6.0f else 0f)
        val curMinEdgeDist = minModelEdgeDistanceTiles(charger, charger.worldX, charger.worldY, target, allUnits)
        val minNeededTiles = (curMinEdgeDist - MELEE_REACH_TILES).coerceAtLeast(0f)
        if (minNeededTiles * CM_PER_TILE > maxChargeCmAllowed + 0.05f) return null

        // Direct straight-line charge toward target: enter 2cm model-edge reach cleanly without base overlap
        if (curCenterDist > 0.001f) {
            val dirX = (charger.worldX - target.worldX) / curCenterDist
            val dirY = (charger.worldY - target.worldY) / curCenterDist
            val maxMoveTiles = minOf(curCenterDist - 0.10f, maxChargeCmAllowed / CM_PER_TILE)
            var bestX: Float? = null
            var bestY: Float? = null
            var bestMoveTiles = 0f
            var s = 0.10f
            while (s <= maxMoveTiles + 0.001f) {
                val moveDist = minOf(s, maxMoveTiles)
                val px = (charger.worldX - dirX * moveDist).coerceIn(0f, (W - 1).toFloat())
                val py = (charger.worldY - dirY * moveDist).coerceIn(0f, (H - 1).toFloat())
                if (!isWorldWalkable(px, py, charger.uid, allUnits, map)) {
                    break
                }
                val edgeDist = minModelEdgeDistanceTiles(charger, px, py, target, allUnits)
                if (edgeDist <= MELEE_REACH_TILES + MELEE_EPSILON_TILES) {
                    if (edgeDist >= 0.02f || bestX == null) {
                        bestX = px
                        bestY = py
                        bestMoveTiles = moveDist
                    }
                    // Stop cleanly once front bases sit ~0.36cm apart instead of overlapping
                    if (edgeDist <= 0.12f) {
                        break
                    }
                }
                if (moveDist >= maxMoveTiles - 0.001f) break
                s += 0.08f
            }
            if (bestX != null && bestY != null &&
                canWalkStraightCm(charger.worldX, charger.worldY, bestX, bestY, charger.uid, allUnits, map)
            ) {
                val dCm = bestMoveTiles * CM_PER_TILE
                if (dCm <= maxChargeCmAllowed + 0.05f) {
                    val reqRoll = ceil(dCm.toDouble()).toInt().coerceIn(2, if (hasWrathCharge) 18 else 12)
                    return ChargePreview(
                        targetUid = target.uid,
                        targetName = target.template.name,
                        distanceTiles = bestMoveTiles,
                        distanceCm = dCm,
                        requiredRoll = reqRoll,
                        destinationX = bestX,
                        destinationY = bestY,
                        path = listOf(WorldPos(bestX, bestY))
                    )
                }
            }
        }

        // Fallback BFS around obstacles to find closest walkable engagement tile within 2cm of any target model
        val maxChargeTilesBfs = ceil(maxChargeCmAllowed / CM_PER_TILE).toInt() + 1
        val search = computeReachableTiles(charger, map, allUnits, maxMpOverride = maxChargeTilesBfs)
        val maxTileRadius = ceil(
            unitFormationOuterRadiusTiles(charger, allUnits) +
                unitFormationOuterRadiusTiles(target, allUnits) +
                modelBaseRadiusTiles(charger) +
                modelBaseRadiusTiles(target) +
                MELEE_REACH_TILES + 1.0f
        ).toInt().coerceIn(1, 5)
        var bestTile: GridPos? = null
        var bestWorldDist = Float.MAX_VALUE
        var bestNonOverlapping = false
        for (dy in -maxTileRadius..maxTileRadius) {
            for (dx in -maxTileRadius..maxTileRadius) {
                if (dx == 0 && dy == 0) continue
                val tx = target.x + dx
                val ty = target.y + dy
                if (tx !in 0 until W || ty !in 0 until H) continue
                val gp = GridPos(tx, ty)
                if (gp in search.costs &&
                    isWithinMeleeReachAt(charger, tx.toFloat(), ty.toFloat(), target, allUnits) &&
                    isWorldWalkable(tx.toFloat(), ty.toFloat(), charger.uid, allUnits, map)
                ) {
                    val path = reconstructPath(gp, charger.pos, search.parents)
                    var pathLen = 0f
                    var px = charger.worldX
                    var py = charger.worldY
                    for (step in path) {
                        pathLen += hypot(step.x - px, step.y - py)
                        px = step.x.toFloat()
                        py = step.y.toFloat()
                    }
                    val pathCm = pathLen * CM_PER_TILE
                    if (pathCm <= maxChargeCmAllowed + 0.05f) {
                        val edgeGap = minModelEdgeDistanceTiles(charger, tx.toFloat(), ty.toFloat(), target, allUnits)
                        val nonOverlapping = edgeGap >= 0f
                        val isBetter = when {
                            nonOverlapping && !bestNonOverlapping -> true
                            nonOverlapping == bestNonOverlapping -> pathLen < bestWorldDist
                            else -> false
                        }
                        if (isBetter) {
                            bestWorldDist = pathLen
                            bestTile = gp
                            bestNonOverlapping = nonOverlapping
                        }
                    }
                }
            }
        }
        val dest = bestTile ?: return null
        val tilePath = reconstructPath(dest, charger.pos, search.parents)
        val worldPath = tilePath.map { WorldPos(it.x.toFloat(), it.y.toFloat()) }
        val distCm = bestWorldDist * CM_PER_TILE
        val reqRoll = ceil(distCm.toDouble()).toInt().coerceIn(2, if (hasWrathCharge) 18 else 12)
        return ChargePreview(
            targetUid = target.uid,
            targetName = target.template.name,
            distanceTiles = bestWorldDist,
            distanceCm = distCm,
            requiredRoll = reqRoll,
            destinationX = dest.x.toFloat(),
            destinationY = dest.y.toFloat(),
            path = worldPath
        )
    }

    fun computeChargeableTargets(
        charger: BattleUnit,
        allUnits: List<BattleUnit>,
        map: Array<Array<TerrainType>>
    ): Set<String> {
        if (!charger.canCharge || isEngagedInMelee(charger, allUnits)) return emptySet()
        val result = HashSet<String>(8)
        for (i in allUnits.indices) {
            val enemy = allUnits[i]
            if (enemy.isAlive && enemy.isEnemyOf(charger)) {
                if (findChargeEngagementSpot(charger, enemy, allUnits, map) != null) {
                    result.add(enemy.uid)
                }
            }
        }
        return result
    }

    fun d6SuccessProbability(needed: Int): Float = when {
        needed <= 2 -> 5f / 6f // Natural 1 always fails
        needed <= 6 -> (7 - needed) / 6f
        else -> 0f
    }

    fun woundRollNeeded(strength: Int, toughness: Int): Int = when {
        strength >= toughness * 2 -> 2
        strength > toughness -> 3
        strength == toughness -> 4
        strength * 2 <= toughness -> 6
        else -> 5
    }

    fun hasDarkPactPassive(unit: BattleUnit, allUnits: List<BattleUnit>? = null): Boolean {
        val selfHas = unit.template.archetype == UnitArchetype.LEGIONARY ||
            unit.template.archetype == UnitArchetype.CHAOS_LORD ||
            unit.template.archetype == UnitArchetype.CHAOS_BIKER ||
            unit.template.archetype == UnitArchetype.CHAOS_SPAWN ||
            unit.template.archetype == UnitArchetype.POSSESSED ||
            unit.template.archetype == UnitArchetype.POSSESSED_CHAMPION ||
            unit.template.archetype == UnitArchetype.TRAITOR_GUARDSMAN ||
            unit.template.archetype == UnitArchetype.BLOOD_SLAUGHTERER
        if (selfHas) return true
        return partnerOf(unit, allUnits)?.let { hasDarkPactPassive(it, null) } == true
    }

    fun weaponStrength(
        attacker: BattleUnit,
        mode: WeaponMode,
        isMeleeOverride: Boolean = false,
        defender: BattleUnit? = null,
        allUnits: List<BattleUnit>? = null
    ): Int {
        val isMeleeCtx = isMeleeOverride || modeUsesMelee(attacker, mode)
        val scActive = isSuperchargeActive(attacker, mode, isMeleeOverride)
        val gloryBonus = if (effectiveChaosLordGloryBuff(attacker, allUnits) && isMeleeCtx) 1 else 0
        val chargeBonus = if (effectiveMeleeChargeBuff(attacker, allUnits) && isMeleeCtx) 1 else 0
        val bikerChargeBonus = if (attacker.template.archetype == UnitArchetype.CHAOS_BIKER && attacker.hasCharged && isMeleeCtx) 1 else 0
        val titusBaneBonus = if (hasTitusXenosBane(attacker, defender, allUnits)) 1 else 0
        val spawnBonus = if (attacker.template.archetype == UnitArchetype.CHAOS_SPAWN) attacker.chaosSpawnBuffStacks.coerceIn(0, 2) else 0
        val meleeBonus = chargeBonus + bikerChargeBonus +
            (if (attacker.brutalisChargeBuffActive && isMeleeCtx) 2 else 0) + gloryBonus
        if (mode == WeaponMode.EXTRA_MELEE) {
            val extra = attacker.activeExtraMeleeProfile()
            return (extra?.strength ?: attacker.template.strength) + meleeBonus + titusBaneBonus
        }
        if (isMeleeCtx && (attacker.template.archetype == UnitArchetype.CHAOS_LORD || attacker.template.archetype == UnitArchetype.INNER_CIRCLE_COMPANION)) {
            val baseS = if (attacker.chaosLordMeleeChoice == 1 && attacker.template.auxMeleeProfile != null) {
                attacker.template.auxMeleeProfile.strength
            } else {
                attacker.template.effectiveMeleeStrength
            }
            return baseS + meleeBonus + titusBaneBonus
        }
        if (isMeleeCtx && attacker.template.isRangedMain) {
            return attacker.template.effectiveMeleeStrength + meleeBonus + titusBaneBonus
        }
        return when (mode) {
            WeaponMode.MAIN -> {
                val baseS = if (!isMeleeCtx && scActive && attacker.template.mainSuperchargeStrength > 0) {
                    attacker.template.mainSuperchargeStrength
                } else {
                    attacker.template.strength
                }
                baseS + meleeBonus + spawnBonus + titusBaneBonus
            }
            WeaponMode.MELEE -> attacker.template.effectiveMeleeStrength + meleeBonus + spawnBonus + titusBaneBonus
            WeaponMode.EXTRA_MELEE -> (attacker.activeExtraMeleeProfile()?.strength ?: attacker.template.strength) + meleeBonus + titusBaneBonus
            WeaponMode.PISTOL -> {
                val baseS = if (scActive && attacker.template.pistolSuperchargeStrength > 0) {
                    attacker.template.pistolSuperchargeStrength
                } else {
                    attacker.template.pistolStrength
                }
                baseS + titusBaneBonus
            }
            WeaponMode.AUX_RANGED -> {
                val aux = attacker.template.auxRangedProfile
                val baseS = if (scActive && (aux?.superchargeStrength ?: 0) > 0) {
                    aux!!.superchargeStrength
                } else {
                    aux?.strength ?: attacker.template.strength
                }
                baseS + titusBaneBonus
            }
            WeaponMode.AUX_RANGED_2 -> {
                val aux2 = attacker.template.auxRangedProfile2
                val baseS = if (scActive && (aux2?.superchargeStrength ?: 0) > 0) {
                    aux2!!.superchargeStrength
                } else {
                    aux2?.strength ?: attacker.template.strength
                }
                baseS + titusBaneBonus
            }
            WeaponMode.SKILL -> when (attacker.template.archetype) {
                UnitArchetype.HELLBLASTER -> (attacker.template.mainSuperchargeStrength.takeIf { it > 0 } ?: (attacker.template.strength + 1)) + titusBaneBonus
                UnitArchetype.CARNIFEX -> 7 + titusBaneBonus
                UnitArchetype.HIVE_TYRANT -> 9 + titusBaneBonus
                else -> attacker.template.strength + meleeBonus + spawnBonus + titusBaneBonus
            }
        }
    }

    fun weaponAp(
        attacker: BattleUnit,
        mode: WeaponMode,
        isMeleeOverride: Boolean = false,
        defender: BattleUnit? = null,
        allUnits: List<BattleUnit>? = null
    ): Int {
        val isMeleeCtx = isMeleeOverride || modeUsesMelee(attacker, mode)
        val scActive = isSuperchargeActive(attacker, mode, isMeleeOverride)
        val isInvaderAtv = hasEffectivePassive(attacker, "invader_atvs", allUnits) || attacker.isInvaderAtv
        val invaderApBonus = if (isInvaderAtv && attacker.hasCharged && isMeleeCtx) 2 else 0
        val gloryBonus = if (effectiveChaosLordGloryBuff(attacker, allUnits) && isMeleeCtx) 1 else 0
        val chargeBonus = if (effectiveMeleeChargeBuff(attacker, allUnits) && isMeleeCtx) 1 else 0
        val darkPactApBonus = if (effectiveDarkPactApBuff(attacker, allUnits)) 1 else 0
        val titusBaneBonus = if (hasTitusXenosBane(attacker, defender, allUnits)) 1 else 0
        val spawnBonus = if (attacker.template.archetype == UnitArchetype.CHAOS_SPAWN) attacker.chaosSpawnBuffStacks.coerceIn(0, 2) else 0
        val meleeBonus = chargeBonus +
            (if (attacker.brutalisChargeBuffActive && isMeleeCtx) 1 else 0) + gloryBonus + invaderApBonus
        if (mode == WeaponMode.EXTRA_MELEE) {
            val extra = attacker.activeExtraMeleeProfile()
            return ((extra?.armorPen ?: attacker.template.armorPen) + meleeBonus + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
        }
        if (isMeleeCtx && (attacker.template.archetype == UnitArchetype.CHAOS_LORD || attacker.template.archetype == UnitArchetype.INNER_CIRCLE_COMPANION)) {
            val baseAp = if (attacker.chaosLordMeleeChoice == 1 && attacker.template.auxMeleeProfile != null) {
                attacker.template.auxMeleeProfile.armorPen
            } else {
                attacker.template.effectiveMeleeArmorPen
            }
            return (baseAp + meleeBonus + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
        }
        if (isMeleeCtx && attacker.template.isRangedMain) {
            return (attacker.template.effectiveMeleeArmorPen + meleeBonus + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
        }
        return when (mode) {
            WeaponMode.MAIN -> {
                val baseAp = if (!isMeleeCtx && scActive && attacker.template.mainSuperchargeArmorPen > 0) {
                    attacker.template.mainSuperchargeArmorPen
                } else {
                    attacker.template.armorPen
                }
                (baseAp + meleeBonus + spawnBonus + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
            }
            WeaponMode.MELEE -> (attacker.template.effectiveMeleeArmorPen + meleeBonus + spawnBonus + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
            WeaponMode.EXTRA_MELEE -> ((attacker.activeExtraMeleeProfile()?.armorPen ?: attacker.template.armorPen) + meleeBonus + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
            WeaponMode.PISTOL -> {
                val baseAp = if (scActive && attacker.template.pistolSuperchargeArmorPen > 0) {
                    attacker.template.pistolSuperchargeArmorPen
                } else {
                    attacker.template.pistolArmorPen
                }
                (baseAp + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
            }
            WeaponMode.AUX_RANGED -> {
                val aux = attacker.template.auxRangedProfile
                val baseAp = if (scActive && (aux?.superchargeArmorPen ?: 0) > 0) {
                    aux!!.superchargeArmorPen
                } else {
                    aux?.armorPen ?: attacker.template.armorPen
                }
                (baseAp + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
            }
            WeaponMode.AUX_RANGED_2 -> {
                val aux2 = attacker.template.auxRangedProfile2
                val baseAp = if (scActive && (aux2?.superchargeArmorPen ?: 0) > 0) {
                    aux2!!.superchargeArmorPen
                } else {
                    aux2?.armorPen ?: attacker.template.armorPen
                }
                (baseAp + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
            }
            WeaponMode.SKILL -> when (attacker.template.archetype) {
                UnitArchetype.HELLBLASTER -> ((attacker.template.mainSuperchargeArmorPen.takeIf { it > 0 } ?: (attacker.template.armorPen + 1)) + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
                UnitArchetype.CARNIFEX -> (2 + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
                UnitArchetype.HIVE_TYRANT -> (3 + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
                else -> (attacker.template.armorPen + meleeBonus + spawnBonus + darkPactApBonus + titusBaneBonus).coerceAtMost(6)
            }
        }
    }

    fun isMonster(unit: BattleUnit): Boolean {
        val arch = unit.template.archetype
        return arch == UnitArchetype.CARNIFEX ||
            arch == UnitArchetype.HIVE_TYRANT ||
            arch == UnitArchetype.PSYCHOPHAGE
    }

    fun isVehicle(unit: BattleUnit): Boolean {
        val arch = unit.template.archetype
        return arch == UnitArchetype.DREADNOUGHT ||
            arch == UnitArchetype.BRUTALIS_DREADNOUGHT ||
            arch == UnitArchetype.INVADER_ATV ||
            arch == UnitArchetype.BLOOD_SLAUGHTERER
    }

    fun isMonsterOrVehicle(unit: BattleUnit): Boolean =
        isMonster(unit) || isVehicle(unit)

    fun weaponSustainedHits(
        attacker: BattleUnit,
        mode: WeaponMode,
        isMelee: Boolean,
        defender: BattleUnit? = null,
        allUnits: List<BattleUnit>? = null
    ): Int {
        var result = when (mode) {
            WeaponMode.EXTRA_MELEE -> attacker.activeExtraMeleeProfile()?.sustainedHits?.coerceAtLeast(0) ?: 0
            WeaponMode.PISTOL -> attacker.template.pistolSustainedHits.coerceAtLeast(0)
            WeaponMode.AUX_RANGED -> attacker.template.auxRangedProfile?.sustainedHits?.coerceAtLeast(0) ?: 0
            WeaponMode.AUX_RANGED_2 -> attacker.template.auxRangedProfile2?.sustainedHits?.coerceAtLeast(0) ?: 0
            WeaponMode.MELEE -> attacker.template.effectiveMeleeSustainedHits
            WeaponMode.SKILL, WeaponMode.MAIN -> if (isMelee) {
                if ((attacker.isChaosLord || attacker.isInnerCircleCompanion) &&
                    attacker.chaosLordMeleeChoice == 1 &&
                    attacker.template.auxMeleeProfile != null
                ) {
                    attacker.template.auxMeleeProfile.sustainedHits.coerceAtLeast(0)
                } else {
                    attacker.template.effectiveMeleeSustainedHits
                }
            } else {
                attacker.template.mainSustainedHits.coerceAtLeast(0)
            }
        }
        if (isMelee &&
            (mode == WeaponMode.MAIN || mode == WeaponMode.SKILL) &&
            !attacker.template.isRangedMain &&
            attacker.template.mainSustainedNonMonsterVehicle > 0 &&
            defender != null &&
            !isMonsterOrVehicle(defender)
        ) {
            result = maxOf(result, attacker.template.mainSustainedNonMonsterVehicle)
        }
        // Press the Attack (Captain Titus & attached Bodyguard share passives, or inherited permanently)
        if (isMelee &&
            (mode == WeaponMode.MAIN || mode == WeaponMode.SKILL) &&
            hasEffectivePassive(attacker, "captain_titus", allUnits)
        ) {
            val partner = partnerOf(attacker, allUnits)
            val assaultDoctrineActive = attacker.hasCharged ||
                attacker.meleeChargeBuffActive ||
                (partner?.hasCharged == true) ||
                (partner?.meleeChargeBuffActive == true)
            if (assaultDoctrineActive) {
                result = maxOf(result, 1)
            } else if (defender != null && !isMonsterOrVehicle(defender)) {
                result = maxOf(result, 1)
            }
        }
        if (attacker.template.archetype == UnitArchetype.TERMINATOR && attacker.hasCharged && defender != null && isMelee) {
            val isClaws = attacker.template.terminatorWeapon == com.example.model.TerminatorWeaponChoice.LIGHTNING_CLAWS ||
                (attacker.template.terminatorWeapon == null && attacker.template.mainWeaponName.contains("claw", ignoreCase = true))
            val targetIsMV = isMonsterOrVehicle(defender)
            if (!isClaws && targetIsMV) result = maxOf(result, 1)
            if (isClaws && !targetIsMV) result = maxOf(result, 1)
        }
        // An Honourable Death in Combat (Death Company Assault Intercessor — always active on all attacks)
        if (attacker.template.archetype == UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR) {
            val startingModels = attacker.template.squadSize.coerceAtLeast(1)
            val isBelowHalfStrength = if (startingModels > 1) {
                attacker.aliveModels * 2 < startingModels
            } else {
                attacker.totalWounds * 2 < attacker.maxTotalWounds.coerceAtLeast(1)
            }
            val isUnderStartingStrength = if (startingModels > 1) {
                attacker.aliveModels < startingModels
            } else {
                attacker.totalWounds < attacker.maxTotalWounds.coerceAtLeast(1)
            }
            val dcSustained = when {
                isBelowHalfStrength -> 2
                isUnderStartingStrength -> 1
                else -> 0
            }
            result = maxOf(result, dcSustained)
        }
        return result
    }

    fun computeHitRollNeeded(
        attacker: BattleUnit,
        mode: WeaponMode,
        coverTag: CoverTag,
        isMelee: Boolean,
        defender: BattleUnit? = null,
        allUnits: List<BattleUnit>? = null
    ): Int {
        var needed = if (mode == WeaponMode.EXTRA_MELEE) {
            val baseExtraSkill = attacker.activeExtraMeleeProfile()?.skill ?: attacker.template.weaponSkill
            (baseExtraSkill - attacker.effectiveHitBonus).coerceIn(2, 6)
        } else if (isMelee) {
            if ((attacker.template.archetype == UnitArchetype.CHAOS_LORD || attacker.template.archetype == UnitArchetype.INNER_CIRCLE_COMPANION) && attacker.chaosLordMeleeChoice == 1 && attacker.template.auxMeleeProfile != null) {
                (attacker.template.auxMeleeProfile.skill - attacker.effectiveHitBonus).coerceIn(2, 6)
            } else if (attacker.template.isRangedMain) {
                attacker.effectiveMeleeWeaponSkill
            } else {
                attacker.effectiveWeaponSkill
            }
        } else {
            if (mode == WeaponMode.AUX_RANGED) {
                val baseAuxSkill = attacker.template.auxRangedProfile?.skill ?: attacker.template.ballisticSkill
                (baseAuxSkill - attacker.effectiveHitBonus).coerceIn(2, 6)
            } else if (mode == WeaponMode.AUX_RANGED_2) {
                val baseAuxSkill = attacker.template.auxRangedProfile2?.skill ?: attacker.template.ballisticSkill
                (baseAuxSkill - attacker.effectiveHitBonus).coerceIn(2, 6)
            } else {
                attacker.effectiveBallisticSkill
            }
        }
        val isEngagedMonsterShooting = !isMelee && isEngagedInMelee(attacker, allUnits) && isMonsterOrVehicle(attacker)
        if (isEngagedMonsterShooting) {
            needed += 1
        }
        val stationary = unitIsStationary(attacker, allUnits)
        val hasHeavy = !isMelee && (mode == WeaponMode.MAIN || mode == WeaponMode.SKILL) && attacker.template.mainWeaponHeavy && stationary
        val hasBolterDiscipline = !isMelee && hasEffectivePassive(attacker, "intercessors", allUnits) && stationary
        if (hasHeavy) {
            needed -= 1
        }
        if (hasBolterDiscipline && !hasHeavy) {
            needed -= 1
        }
        if (mode == WeaponMode.SKILL &&
            attacker.template.archetype == UnitArchetype.INTERCESSOR
        ) {
            needed -= 1
        }
        val markBonus = !isMelee && defender?.markedByTeam == attacker.effectiveTeam
        if (markBonus) {
            needed -= 1
        }
        val innerCircleHuntBonus = defender != null &&
            hasEffectivePassive(attacker, "inner_circle_companion", allUnits) &&
            isCharacterOrHeroUnit(defender, allUnits)
        if (innerCircleHuntBonus) {
            needed -= 1
        }
        val leaperBsPenalty = !isMelee && defender?.template?.archetype == UnitArchetype.VON_RYANS_LEAPER
        if (leaperBsPenalty) {
            needed += 1
        }
        val innerCircleStealthPenalty = defender != null &&
            hasEffectivePassive(defender, "inner_circle_companion", allUnits)
        if (innerCircleStealthPenalty) {
            needed += 1
        }
        return needed.coerceIn(2, if (leaperBsPenalty) 7 else 6)
    }

    fun computeWoundRollNeeded(
        attacker: BattleUnit,
        defender: BattleUnit,
        mode: WeaponMode,
        coverTag: CoverTag,
        isMeleeOverride: Boolean = false,
        allUnits: List<BattleUnit>? = null
    ): Int {
        val s = weaponStrength(attacker, mode, isMeleeOverride, defender, allUnits)
        var needed = woundRollNeeded(s, defender.template.toughness)
        if (defender.template.archetype == UnitArchetype.DREADNOUGHT && s > defender.template.toughness) {
            needed += 1
        }
        val antiFly = weaponAntiFly(attacker, mode, isMeleeOverride)
        if (antiFly in 2..6 && defender.template.isFly) {
            needed = minOf(needed, antiFly)
        }
        val antiMonster = weaponAntiMonster(attacker, mode, isMeleeOverride)
        if (antiMonster in 2..6 && isMonster(defender)) {
            needed = minOf(needed, antiMonster)
        }
        val antiVehicle = weaponAntiVehicle(attacker, mode, isMeleeOverride)
        if (antiVehicle in 2..6 && isVehicle(defender)) {
            needed = minOf(needed, antiVehicle)
        }
        val isMeleeCtx = isMeleeOverride || modeUsesMelee(attacker, mode)
        val isInvaderAtv = hasEffectivePassive(attacker, "invader_atvs", allUnits) || attacker.isInvaderAtv
        val targetInMelee = isEngagedInMelee(defender, allUnits)
        if (isInvaderAtv && !isMeleeCtx && !targetInMelee) {
            needed = (needed - 1).coerceAtLeast(2)
        }
        val antiNonMV = if (isMeleeCtx && (mode == WeaponMode.MAIN || mode == WeaponMode.SKILL)) {
            attacker.template.meleeAntiNonMonsterVehicle
        } else 0
        if (antiNonMV in 2..6 && !isMonsterOrVehicle(defender)) {
            needed = minOf(needed, antiNonMV)
        }
        return needed.coerceIn(2, 6)
    }

    fun isEnemyWithin12Cm(unit: BattleUnit, allUnits: List<BattleUnit>?): Boolean {
        if (allUnits == null) return false
        val thresholdTiles = 12.0f / CM_PER_TILE
        return allUnits.any { u -> u.isAlive && u.isEnemyOf(unit) && hypot(u.worldX - unit.worldX, u.worldY - unit.worldY) < thresholdTiles }
    }

    fun computeEffectiveSave(
        defender: BattleUnit,
        ap: Int,
        coverTag: CoverTag,
        allUnits: List<BattleUnit>? = null,
        invulnOverride: Int? = null
    ): Pair<Int, Boolean> {
        var modifiedArmorSv = defender.template.save + ap
        if (hasEffectivePassive(defender, "traitor_guardsmen", allUnits) && allUnits != null && isEnemyWithin12Cm(defender, allUnits)) {
            modifiedArmorSv -= 1
        }
        if (coverTag == CoverTag.COVER) {
            val isTermagant = defender.template.archetype == UnitArchetype.TERMAGANT
            if (ap > 0 || defender.template.save > 3 || isTermagant) {
                val coverBonus = if (isTermagant) 2 else 1
                modifiedArmorSv = (modifiedArmorSv - coverBonus).coerceAtLeast(2)
            }
        }
        val armorClamped = modifiedArmorSv.coerceIn(2, 7)
        val inv = listOfNotNull(defender.template.invulnSave, invulnOverride)
            .filter { it in 2..6 }
            .minOrNull()
        return if (inv != null && inv < armorClamped) {
            inv to true
        } else {
            armorClamped to false
        }
    }

    fun canTargetFromWorld(
        attacker: BattleUnit,
        atkX: Float,
        atkY: Float,
        defender: BattleUnit,
        mode: WeaponMode,
        map: Array<Array<TerrainType>>,
        allUnits: List<BattleUnit>? = null,
        darkPactChoice: DarkPactChoice = DarkPactChoice.NONE
    ): TargetPreview? {
        if (!attacker.isAlive || !defender.isAlive || defender.isCloaked || attacker.isAllyOf(defender) || isAttachedPartner(attacker, defender)) return null
        if (mode == WeaponMode.SKILL && (
                attacker.template.archetype == UnitArchetype.TERMINATOR ||
                attacker.template.archetype == UnitArchetype.CHAOS_TERMINATOR ||
                attacker.template.archetype == UnitArchetype.BIOVORE ||
                attacker.template.archetype == UnitArchetype.BLADEGUARD ||
                attacker.template.archetype == UnitArchetype.LEGIONARY ||
                attacker.template.archetype == UnitArchetype.BRUTALIS_DREADNOUGHT ||
                attacker.template.archetype == UnitArchetype.CHAOS_SPAWN ||
                attacker.template.archetype == UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR ||
                attacker.template.archetype == UnitArchetype.CAPTAIN_TITUS ||
                attacker.template.archetype == UnitArchetype.TITUS_BLACKSHIELD ||
                attacker.template.archetype == UnitArchetype.DEATHWATCH_BLACKSHIELD ||
                attacker.template.archetype == UnitArchetype.MALUM_CAEDO ||
                attacker.template.archetype == UnitArchetype.CHAOS_LORD ||
                attacker.template.archetype == UnitArchetype.POSSESSED ||
                attacker.template.archetype == UnitArchetype.POSSESSED_CHAMPION ||
                attacker.template.archetype == UnitArchetype.TRAITOR_GUARDSMAN ||
                attacker.template.archetype == UnitArchetype.PLAGUEBEARER ||
                attacker.template.archetype == UnitArchetype.INNER_CIRCLE_COMPANION ||
                attacker.template.archetype == UnitArchetype.DEVASTATOR_CENTURION ||
                attacker.template.archetype == UnitArchetype.CHAOS_BIKER ||
                attacker.template.archetype == UnitArchetype.BLOOD_SLAUGHTERER
            )
        ) return null
        if (!canUseMode(attacker, mode, allUnits)) return null

        // Tabletop Bodyguard rule: if targeting an attached Leader whose Bodyguard is alive, wounds go to Bodyguard
        val effectiveDefender = if (defender.bodyguardUid != null && allUnits != null) {
            allUnits.firstOrNull { it.uid == defender.bodyguardUid && it.isAlive } ?: defender
        } else defender

        if (attacker.uid == effectiveDefender.uid || attacker.isAllyOf(effectiveDefender) || isAttachedPartner(attacker, effectiveDefender)) return null

        if (attacker.template.archetype == UnitArchetype.SPORE_MINE) {
            if (!isWithinMeleeReachAt(attacker, atkX, atkY, effectiveDefender, allUnits)) return null
            val hitProb = 3f / 6f
            val expectedTotal = (effectiveDefender.aliveModels * hitProb).roundToInt().coerceAtLeast(1)
            return TargetPreview(
                targetUid = defender.uid,
                targetName = effectiveDefender.template.name,
                hitChance = (hitProb * 100f).roundToInt(),
                hitRollNeeded = 3,
                woundRollNeeded = 1,
                saveRollNeeded = 7,
                usingInvuln = false,
                isMelee = true,
                weaponStrength = 1,
                weaponAp = 0,
                targetToughness = effectiveDefender.template.toughness,
                expectedTotalDamage = expectedTotal,
                attacksCount = effectiveDefender.aliveModels,
                coverTag = CoverTag.OPEN,
                weaponMode = mode,
                weaponName = "Bio-Self Destruct (1D6/model, <4 = 1W)",
                sustainedHits = 0,
                markedBonusApplied = false,
                inRange = true,
                hasLos = true
            )
        }

        val edgeDistTiles = minModelEdgeDistanceTiles(attacker, atkX, atkY, effectiveDefender, allUnits).coerceAtLeast(0f)
        val isMelee = effectiveIsMelee(attacker, mode, effectiveDefender, atkX, atkY, allUnits)
        if (attacker.hasCharged && !isMelee) return null
        if (!isMelee && !attacker.canFireAllRanged && (attacker.hasShot || (mode == WeaponMode.MAIN && attacker.hasFiredMain))) return null

        val isAttackerEngaged = isEngagedInMeleeAt(attacker, atkX, atkY, allUnits)
        val hasPistolPrivilege = (mode == WeaponMode.PISTOL && attacker.template.pistolIsPistol) ||
            (mode == WeaponMode.MAIN && attacker.template.mainWeaponPistol && !attacker.hasFiredMain && !attacker.hasShot) ||
            (mode == WeaponMode.AUX_RANGED && attacker.template.auxRangedProfile?.pistol == true)
        val canShootWhileEngaged = hasPistolPrivilege || isMonsterOrVehicle(attacker)
        // Rule: If in close combat range, cannot use shooting weapons unless it is a pistol or Monster/Vehicle (Big Guns Never Tire)
        if (isAttackerEngaged && !isMelee && !canShootWhileEngaged) return null

        val range = if (isMelee) 1 else weaponRange(attacker, mode)
        val inRange = if (isMelee) {
            isWithinMeleeReachAt(attacker, atkX, atkY, effectiveDefender, allUnits)
        } else {
            edgeDistTiles <= range.toFloat() + 0.05f
        }
        val needsLos = range > 1 && attacker.template.archetype != UnitArchetype.HIVE_TYRANT
        val los = if (!inRange) false else if (!needsLos) true else hasLineOfSight(
            atkX.roundToInt().coerceIn(0, W - 1),
            atkY.roundToInt().coerceIn(0, H - 1),
            effectiveDefender.x,
            effectiveDefender.y,
            map
        )

        val ignoreCover = (mode == WeaponMode.SKILL && attacker.template.archetype == UnitArchetype.GENESTEALER) ||
            (!isMelee && attacker.template.archetype == UnitArchetype.INCURSOR)
        val coverTag = evaluateCoverTag(atkX, atkY, effectiveDefender, map, ignoreCover)

        val hitRollNeeded = computeHitRollNeeded(attacker, mode, coverTag, isMelee, effectiveDefender, allUnits)
        val woundRollNeeded = computeWoundRollNeeded(attacker, effectiveDefender, mode, coverTag, isMelee, allUnits)
        val s = weaponStrength(attacker, mode, isMelee, effectiveDefender, allUnits)
        val ap = weaponAp(attacker, mode, isMelee, effectiveDefender, allUnits)
        val (saveRollNeeded, usingInvuln) = computeEffectiveSave(effectiveDefender, ap, coverTag, allUnits)
        val displayWeaponName = weaponDisplayName(attacker, mode, isMelee, allUnits, effectiveDefender)

        val hitProb = d6SuccessProbability(hitRollNeeded)
        val woundProb = d6SuccessProbability(woundRollNeeded)
        val failSaveProb = 1f - d6SuccessProbability(saveRollNeeded)

        val effectiveDarkPact = if (hasDarkPactPassive(attacker, allUnits)) {
            darkPactChoice
        } else DarkPactChoice.NONE
        val lethalHits = weaponLethalHits(attacker, mode, isMelee, effectiveDarkPact)
        val legOwner = listOfNotNull(attacker, partnerOf(attacker, allUnits))
            .firstOrNull { it.template.archetype == UnitArchetype.LEGIONARY }
        val rerollWoundOnes = attacker.template.archetype == UnitArchetype.GENESTEALER ||
            (hasEffectivePassive(attacker, "legionaries", allUnits) &&
                (effectiveLegionaryWoundReroll(attacker, allUnits) || (legOwner?.skillCooldownLeft ?: attacker.skillCooldownLeft) == 0))

        val isHalfRange = !isMelee && isWithinHalfRange(edgeDistTiles, range)
        val meltaBonus = if (isHalfRange) weaponMelta(attacker, mode, false) else 0
        val rapidFireBonus = if (isHalfRange) weaponRapidFire(attacker, mode, false) else 0
        val isTwinLinked = weaponTwinLinked(attacker, mode, isMelee)
        val antiFlyTriggered = !isMelee && weaponAntiFly(attacker, mode, false) in 2..6 && effectiveDefender.template.isFly
        val antiMonsterTriggered = !isMelee && weaponAntiMonster(attacker, mode, false) in 2..6 && isMonster(effectiveDefender)
        val antiVehicleTriggered = !isMelee && weaponAntiVehicle(attacker, mode, false) in 2..6 && isVehicle(effectiveDefender)
        val impaledTriggered = !isMelee && weaponHasImpaled(attacker, mode, false) && isMonsterOrVehicle(effectiveDefender)
        val antiNonMVTriggered = isMelee && (mode == WeaponMode.MAIN || mode == WeaponMode.SKILL) &&
            attacker.template.meleeAntiNonMonsterVehicle in 2..6 && !isMonsterOrVehicle(effectiveDefender)
        val heavyApplied = !isMelee && (mode == WeaponMode.MAIN || mode == WeaponMode.SKILL) &&
            attacker.template.mainWeaponHeavy && unitIsStationary(attacker, allUnits)

        val perUnsavedDmg = damagePerUnsavedWound(attacker, effectiveDefender, mode, isMelee, edgeDistTiles, allUnits)
        val effectiveWoundsPerHit = minOf(perUnsavedDmg.toFloat(), effectiveDefender.template.woundsPerModel.toFloat())
        val cleaveX = if (isMelee) weaponCleave(attacker, mode, true, allUnits) else 0
        val cleaveBonus = if (cleaveX > 0) (effectiveDefender.aliveModels / 5) * cleaveX else 0
        val attacks = attacksCount(attacker, mode, isMelee, edgeDistTiles, effectiveDefender, allUnits)
        val baseSustained = weaponSustainedHits(attacker, mode, isMelee, effectiveDefender, allUnits)
        val sustainedX = maxOf(baseSustained, if (effectiveDarkPact == DarkPactChoice.SUSTAINED_HITS_1) 1 else 0)
        val critRate = 1f / 6f
        val effectiveWoundProb = when {
            isTwinLinked -> woundProb + (1f - woundProb) * woundProb
            rerollWoundOnes -> minOf(1f, woundProb * (7f / 6f))
            else -> woundProb
        }
        val hasDevWounds = weaponDevastatingWounds(attacker, mode, effectiveDarkPact, allUnits, effectiveDefender)
        val critSustainedExtra = if (sustainedX > 0) critRate * sustainedX else 0f
        val normalHitRate = (hitProb - critRate).coerceAtLeast(0f)
        val nonLethalHitsPerAttack = if (lethalHits) (normalHitRate + critSustainedExtra) else (hitProb + critSustainedExtra)
        val expectedUnsavedWoundsPerAttack = if (hasDevWounds) {
            val devWoundChance = critRate
            val normalWoundChance = (effectiveWoundProb - critRate).coerceAtLeast(0f)
            val lethalPart = if (lethalHits) critRate * failSaveProb else 0f
            lethalPart + nonLethalHitsPerAttack * (devWoundChance + normalWoundChance * failSaveProb)
        } else {
            val woundsPerAttack = (if (lethalHits) critRate else 0f) + nonLethalHitsPerAttack * effectiveWoundProb
            woundsPerAttack * failSaveProb
        }
        val expectedTotal = (attacks * expectedUnsavedWoundsPerAttack * effectiveWoundsPerHit)
            .roundToInt()
            .coerceAtLeast(if (failSaveProb > 0f || hasDevWounds) 1 else 0)
        val markedBonusApplied = !isMelee && effectiveDefender.markedByTeam == attacker.effectiveTeam

        return TargetPreview(
            targetUid = defender.uid,
            targetName = if (effectiveDefender.uid != defender.uid) "${effectiveDefender.template.name} (Guard)" else effectiveDefender.template.name,
            hitChance = (hitProb * 100f).roundToInt(),
            hitRollNeeded = hitRollNeeded,
            woundRollNeeded = woundRollNeeded,
            saveRollNeeded = saveRollNeeded,
            usingInvuln = usingInvuln,
            isMelee = isMelee,
            weaponStrength = s,
            weaponAp = ap,
            targetToughness = effectiveDefender.template.toughness,
            expectedTotalDamage = expectedTotal,
            attacksCount = attacks,
            coverTag = coverTag,
            weaponMode = mode,
            weaponName = displayWeaponName,
            sustainedHits = sustainedX,
            lethalHits = lethalHits,
            rerollWoundOnes = rerollWoundOnes,
            twinLinked = isTwinLinked,
            meltaBonus = meltaBonus,
            rapidFireBonus = rapidFireBonus,
            antiFlyTriggered = antiFlyTriggered,
            antiMonsterTriggered = antiMonsterTriggered,
            antiVehicleTriggered = antiVehicleTriggered,
            impaledTriggered = impaledTriggered,
            antiNonMonsterVehicleTriggered = antiNonMVTriggered,
            heavyApplied = heavyApplied,
            cleaveBonus = cleaveBonus,
            darkPactChoice = effectiveDarkPact,
            markedBonusApplied = markedBonusApplied,
            devastatingWounds = hasDevWounds,
            hazardous = weaponHazardous(attacker, mode, isMelee),
            superchargeApplied = isSuperchargeActive(attacker, mode, isMelee),
            inRange = inRange,
            hasLos = los
        )
    }

    fun canTargetFrom(
        attacker: BattleUnit,
        atkX: Int,
        atkY: Int,
        defender: BattleUnit,
        mode: WeaponMode,
        map: Array<Array<TerrainType>>,
        allUnits: List<BattleUnit>? = null,
        darkPactChoice: DarkPactChoice = DarkPactChoice.NONE
    ): TargetPreview? = canTargetFromWorld(attacker, atkX.toFloat(), atkY.toFloat(), defender, mode, map, allUnits, darkPactChoice)

    fun canTarget(
        attacker: BattleUnit,
        defender: BattleUnit,
        mode: WeaponMode,
        map: Array<Array<TerrainType>>,
        allUnits: List<BattleUnit>? = null,
        darkPactChoice: DarkPactChoice = DarkPactChoice.NONE
    ): TargetPreview? = canTargetFromWorld(attacker, attacker.worldX, attacker.worldY, defender, mode, map, allUnits, darkPactChoice)

    fun attacksCount(
        attacker: BattleUnit,
        mode: WeaponMode,
        isMelee: Boolean = false,
        distTiles: Float? = null,
        defender: BattleUnit? = null,
        allUnits: List<BattleUnit>? = null
    ): Int {
        val effectiveMelee = isMelee || modeUsesMelee(attacker, mode)
        val rapidBonusPerModel = if (!effectiveMelee && isWithinHalfRange(distTiles, weaponRange(attacker, mode))) {
            weaponRapidFire(attacker, mode, false)
        } else 0
        val cleaveX = if (effectiveMelee) weaponCleave(attacker, mode, true, allUnits) else 0
        val cleaveBonus = if (cleaveX > 0 && defender != null) (defender.aliveModels / 5) * cleaveX else 0
        val hasGlory = effectiveChaosLordGloryBuff(attacker, allUnits)
        val gloryAttackBonus = if (hasGlory && effectiveMelee) 1 else 0
        val titusMeleeBonus = if (effectiveMelee) titusMeleeAttackStackBonus(attacker, allUnits) else 0
        val innerCircleMeleeBonus = if (effectiveMelee) innerCircleMeleeAttackStackBonus(attacker, allUnits) else 0
        val dwAttackBonus = if (defender?.faction == com.example.model.Faction.XENOS && effectiveDeathwatchXenosBuff(attacker, allUnits)) 1 else 0
        val selfChaosGloryAlreadyInEffectiveMain = if (attacker.chaosLordGloryBuffActive && !attacker.template.isRangedMain) 1 else 0
        val partnerExtraGloryForEffectiveMain = (gloryAttackBonus - selfChaosGloryAlreadyInEffectiveMain).coerceAtLeast(0)
        val selfTitusAlreadyInEffectiveMain = if (!attacker.template.isRangedMain) attacker.titusBlackshieldMeleeStacks.coerceIn(0, 5) else 0
        val partnerExtraTitusForEffectiveMain = (titusMeleeBonus - selfTitusAlreadyInEffectiveMain).coerceAtLeast(0)
        val selfInnerCircleAlreadyInEffectiveMain = if (!attacker.template.isRangedMain) attacker.innerCircleMeleeStacks.coerceIn(0, 2) else 0
        val partnerExtraInnerCircleForEffectiveMain = (innerCircleMeleeBonus - selfInnerCircleAlreadyInEffectiveMain).coerceAtLeast(0)
        val base = when (mode) {
            WeaponMode.MAIN -> {
                val firingModels = if (attacker.template.archetype == UnitArchetype.TRAITOR_GUARDSMAN && attacker.template.hasAuxRanged) {
                    (attacker.aliveModels - 1).coerceAtLeast(0)
                } else attacker.aliveModels
                firingModels * (
                    if (effectiveMelee && (attacker.template.archetype == UnitArchetype.CHAOS_LORD || attacker.template.archetype == UnitArchetype.INNER_CIRCLE_COMPANION)) {
                        val baseA = if (attacker.chaosLordMeleeChoice == 1 && attacker.template.auxMeleeProfile != null) {
                            attacker.template.auxMeleeProfile.attacksPerModel
                        } else {
                            attacker.template.attacksPerModel
                        }
                        baseA + gloryAttackBonus + titusMeleeBonus + innerCircleMeleeBonus + dwAttackBonus
                    } else if (effectiveMelee && attacker.template.isRangedMain) {
                        attacker.template.effectiveMeleeAttacks + gloryAttackBonus + titusMeleeBonus + innerCircleMeleeBonus + dwAttackBonus
                    } else if (effectiveMelee) {
                        attacker.effectiveMainAttacksPerModel + partnerExtraGloryForEffectiveMain + partnerExtraTitusForEffectiveMain + partnerExtraInnerCircleForEffectiveMain + dwAttackBonus
                    } else {
                        attacker.template.attacksPerModel + rapidBonusPerModel + dwAttackBonus
                    }
                )
            }
            WeaponMode.MELEE -> attacker.aliveModels * (attacker.template.effectiveMeleeAttacks + gloryAttackBonus + titusMeleeBonus + innerCircleMeleeBonus + dwAttackBonus)
            WeaponMode.EXTRA_MELEE -> attacker.aliveModels * ((attacker.activeExtraMeleeProfile()?.attacksPerModel ?: 3) + gloryAttackBonus + titusMeleeBonus + innerCircleMeleeBonus + dwAttackBonus)
            WeaponMode.PISTOL -> attacker.aliveModels * (attacker.template.pistolAttacks + rapidBonusPerModel + dwAttackBonus)
            WeaponMode.AUX_RANGED -> {
                val auxModels = if (attacker.template.archetype == UnitArchetype.TRAITOR_GUARDSMAN) 1 else attacker.aliveModels
                auxModels * ((attacker.template.auxRangedProfile?.attacksPerModel ?: 1) + rapidBonusPerModel + dwAttackBonus)
            }
            WeaponMode.AUX_RANGED_2 -> {
                attacker.aliveModels * ((attacker.template.auxRangedProfile2?.attacksPerModel ?: 1) + rapidBonusPerModel + dwAttackBonus)
            }
            WeaponMode.SKILL -> when (attacker.template.archetype) {
                UnitArchetype.INTERCESSOR, UnitArchetype.TERMAGANT ->
                    attacker.aliveModels * (attacker.template.attacksPerModel + 1 + rapidBonusPerModel + (if (effectiveMelee) gloryAttackBonus + titusMeleeBonus + innerCircleMeleeBonus else 0) + dwAttackBonus)
                else -> attacker.aliveModels * (attacker.template.attacksPerModel + rapidBonusPerModel + (if (effectiveMelee) gloryAttackBonus + titusMeleeBonus + innerCircleMeleeBonus else 0) + dwAttackBonus)
            }
        }
        return (base + cleaveBonus).coerceAtLeast(1)
    }

    fun canLeadSquad(hero: BattleUnit, squad: BattleUnit): Boolean {
        if (!hero.isAlive || !squad.isAlive || !hero.isAllyOf(squad) || hero.uid == squad.uid) return false
        if (!hero.isCharacterLeader) return false
        val allowed = hero.template.leadableIds.ifEmpty {
            listOf("intercessors", "assault_intercessors", "hellblasters", "bladeguard_veterans")
        }
        val isEligibleSquad = when (hero.template.archetype) {
            UnitArchetype.POSSESSED_CHAMPION ->
                squad.template.archetype == UnitArchetype.POSSESSED || squad.template.id == "possessed"
            UnitArchetype.CHAOS_LORD ->
                squad.template.id in allowed ||
                    squad.template.archetype == UnitArchetype.LEGIONARY ||
                    squad.template.archetype == UnitArchetype.TRAITOR_GUARDSMAN
            UnitArchetype.TITUS_BLACKSHIELD ->
                squad.template.id in allowed ||
                    squad.template.archetype in setOf(
                        UnitArchetype.INTERCESSOR,
                        UnitArchetype.ASSAULT_MARINE,
                        UnitArchetype.HELLBLASTER,
                        UnitArchetype.BLADEGUARD,
                        UnitArchetype.DEATHWATCH_BLACKSHIELD
                    )
            else ->
                squad.template.id in allowed ||
                    squad.template.archetype in setOf(
                        UnitArchetype.INTERCESSOR,
                        UnitArchetype.ASSAULT_MARINE,
                        UnitArchetype.HELLBLASTER,
                        UnitArchetype.BLADEGUARD
                    )
        }
        return isEligibleSquad && squad.attachedLeaderUid == null && hero.bodyguardUid == null && squad.bodyguardUid == null
    }

    fun isWithinJoiningReach(a: BattleUnit, b: BattleUnit): Boolean {
        if (!a.isAlive || !b.isAlive || a.uid == b.uid) return false
        val posA = modelWorldPositions(a)
        val posB = modelWorldPositions(b)
        val reachLimit = modelBaseRadiusTiles(a) + modelBaseRadiusTiles(b) + MELEE_REACH_TILES + 0.08f
        for (i in posA.indices) {
            val pa = posA[i]
            for (j in posB.indices) {
                val pb = posB[j]
                if (hypot(pa.x - pb.x, pa.y - pb.y) <= reachLimit) return true
            }
        }
        return false
    }

    fun applyFeelNoPain(
        unit: BattleUnit,
        incomingDamage: Int,
        rng: Random = Random,
        hasFnpOverride: Boolean? = null,
        allUnits: List<BattleUnit>? = null,
        attacker: BattleUnit? = null
    ): Int {
        val fnpTarget = feelNoPainTarget(unit, allUnits, attacker)
        val activeFnp = hasFnpOverride ?: (fnpTarget != null)
        if (!activeFnp || incomingDamage <= 0) return incomingDamage
        val rollNeeded = fnpTarget ?: 5
        var ignored = 0
        repeat(incomingDamage) {
            val roll = rng.nextInt(1, 7)
            if (roll >= rollNeeded) {
                ignored++
            }
        }
        return (incomingDamage - ignored).coerceAtLeast(0)
    }

    fun allocateWoundDamage(
        currentTotalWounds: Int,
        woundsPerModel: Int,
        rawAttackDamage: Int
    ): Int {
        if (currentTotalWounds <= 0 || rawAttackDamage <= 0) return 0
        val wPer = woundsPerModel.coerceAtLeast(1)
        val mod = currentTotalWounds % wPer
        val frontModelWounds = if (mod == 0) wPer else mod
        return minOf(rawAttackDamage, frontModelWounds)
    }

    private fun damagePerUnsavedWound(
        attacker: BattleUnit,
        defender: BattleUnit,
        mode: WeaponMode,
        isMeleeOverride: Boolean = false,
        distTiles: Float? = null,
        allUnits: List<BattleUnit>? = null
    ): Int {
        val meltaBonus = if (!isMeleeOverride && isWithinHalfRange(distTiles, weaponRange(attacker, mode))) {
            weaponMelta(attacker, mode, false)
        } else 0
        val isMeleeCtx = isMeleeOverride || modeUsesMelee(attacker, mode)
        val scActive = isSuperchargeActive(attacker, mode, isMeleeOverride)
        val hasGlory = effectiveChaosLordGloryBuff(attacker, allUnits)
        val gloryDamageBonus = if (hasGlory && isMeleeCtx) 1 else 0
        val selfGloryAlreadyInEffectiveDmg = if (attacker.chaosLordGloryBuffActive && !attacker.template.isRangedMain) 1 else 0
        val partnerExtraGloryForEffectiveDmg = (gloryDamageBonus - selfGloryAlreadyInEffectiveDmg).coerceAtLeast(0)
        val sharedBuffDmgBonus = if (maxOf(attacker.buffTurnsLeft, partnerOf(attacker, allUnits)?.buffTurnsLeft ?: 0) > 0) 1 else 0
        val selfBuffAlreadyInEffectiveDmg = if (attacker.buffTurnsLeft > 0) 1 else 0
        val partnerExtraBuffDmg = (sharedBuffDmgBonus - selfBuffAlreadyInEffectiveDmg).coerceAtLeast(0)
        val isInvaderAtv = hasEffectivePassive(attacker, "invader_atvs", allUnits) || attacker.isInvaderAtv
        val invaderDmgBonus = if (isInvaderAtv && isMeleeCtx && attacker.hasCharged) 1 else 0
        var dmg = if (mode == WeaponMode.EXTRA_MELEE) {
            (attacker.activeExtraMeleeProfile()?.damage ?: 2) +
                sharedBuffDmgBonus +
                gloryDamageBonus +
                invaderDmgBonus
        } else if (isMeleeCtx && (attacker.template.archetype == UnitArchetype.CHAOS_LORD || attacker.template.archetype == UnitArchetype.INNER_CIRCLE_COMPANION)) {
            val baseD = if (attacker.chaosLordMeleeChoice == 1 && attacker.template.auxMeleeProfile != null) {
                attacker.template.auxMeleeProfile.damage
            } else {
                attacker.template.effectiveMeleeDamage
            }
            baseD + gloryDamageBonus + sharedBuffDmgBonus + invaderDmgBonus
        } else if (isMeleeOverride && attacker.template.isRangedMain) {
            attacker.template.effectiveMeleeDamage + sharedBuffDmgBonus + gloryDamageBonus + invaderDmgBonus
        } else {
            when (mode) {
                WeaponMode.MAIN -> {
                    val baseD = if (!isMeleeCtx && scActive && attacker.template.mainSuperchargeDamage > 0) {
                        attacker.template.mainSuperchargeDamage + sharedBuffDmgBonus
                    } else {
                        attacker.effectiveDamage + partnerExtraBuffDmg + (if (isMeleeCtx) partnerExtraGloryForEffectiveDmg + invaderDmgBonus else 0)
                    }
                    baseD
                }
                WeaponMode.MELEE -> attacker.template.effectiveMeleeDamage + sharedBuffDmgBonus + gloryDamageBonus + invaderDmgBonus
                WeaponMode.EXTRA_MELEE -> (attacker.activeExtraMeleeProfile()?.damage ?: 2) + gloryDamageBonus + sharedBuffDmgBonus
                WeaponMode.PISTOL -> if (scActive && attacker.template.pistolSuperchargeDamage > 0) {
                    attacker.template.pistolSuperchargeDamage
                } else {
                    attacker.template.pistolDamage
                }
                WeaponMode.AUX_RANGED -> {
                    val aux = attacker.template.auxRangedProfile
                    if (scActive && (aux?.superchargeDamage ?: 0) > 0) aux!!.superchargeDamage else (aux?.damage ?: 1)
                }
                WeaponMode.AUX_RANGED_2 -> {
                    val aux2 = attacker.template.auxRangedProfile2
                    if (scActive && (aux2?.superchargeDamage ?: 0) > 0) aux2!!.superchargeDamage else (aux2?.damage ?: 1)
                }
                WeaponMode.SKILL -> when (attacker.template.archetype) {
                    UnitArchetype.HELLBLASTER -> (attacker.template.mainSuperchargeDamage.takeIf { it > 0 } ?: attacker.effectiveDamage) + partnerExtraBuffDmg
                    UnitArchetype.CARNIFEX -> 1
                    UnitArchetype.HIVE_TYRANT -> 2
                    else -> attacker.effectiveDamage + partnerExtraBuffDmg + (if (isMeleeCtx) partnerExtraGloryForEffectiveDmg else 0)
                }
            }
        } + meltaBonus

        val dwDamageBonus = if (defender.faction == com.example.model.Faction.XENOS && effectiveDeathwatchXenosBuff(attacker, allUnits)) 1 else 0
        dmg += dwDamageBonus

        val defenderDmgRed = maxOf(defender.damageReductionTurns, partnerOf(defender, allUnits)?.damageReductionTurns ?: 0)
        if (defenderDmgRed > 0) {
            dmg = (dmg / 2).coerceAtLeast(1)
        }
        return dmg.coerceAtLeast(1)
    }

    fun applyAuras(units: List<BattleUnit>): List<BattleUnit> {
        val commanders = units.filter {
            it.isAlive && (it.template.archetype == UnitArchetype.CAPTAIN ||
                it.template.archetype == UnitArchetype.HIVE_TYRANT)
        }
        // Latch permanent Titus Blackshield Xenos Bane whenever Titus/Bodyguard is engaged with Xenos or partner already has it
        val baneLatched = units.map { u ->
            if (!u.isAlive) u
            else {
                val p = partnerOf(u, units)
                val hasBlackshield = hasEffectivePassive(u, "titus_blackshield", units)
                val engagedXenos = hasBlackshield && units.any { other ->
                    other.isAlive &&
                        other.faction == com.example.model.Faction.XENOS &&
                        other.isEnemyOf(u) &&
                        isWithinMeleeReach(u, other, units)
                }
                val partnerBane = p?.titusXenosBaneActive == true
                val nextBane = u.titusXenosBaneActive || engagedXenos || partnerBane
                if (nextBane == u.titusXenosBaneActive) u else u.copy(titusXenosBaneActive = true)
            }
        }
        val titusBaneSources = baneLatched.filter {
            it.isAlive && it.titusXenosBaneActive && hasEffectivePassive(it, "titus_blackshield", baneLatched)
        }
        val blackshieldAuraThresholdTiles = (12.0f / CM_PER_TILE) + 0.05f
        return baneLatched.map { u ->
            if (!u.isAlive) u
            else {
                var hasAura = false
                for (i in commanders.indices) {
                    val cmd = commanders[i]
                    if (cmd.isAllyOf(u) && hypot(cmd.worldX - u.worldX, cmd.worldY - u.worldY) <= 3.5f) {
                        hasAura = true
                        break
                    }
                }
                var hasTitusAura = false
                for (i in titusBaneSources.indices) {
                    val src = titusBaneSources[i]
                    if (src.isAllyOf(u) && hypot(src.worldX - u.worldX, src.worldY - u.worldY) <= blackshieldAuraThresholdTiles) {
                        hasTitusAura = true
                        break
                    }
                }
                if (u.auraBuffed == hasAura && u.titusBlackshieldAuraActive == hasTitusAura) u
                else u.copy(auraBuffed = hasAura, titusBlackshieldAuraActive = hasTitusAura)
            }
        }
    }

    fun angleDegToward(fromX: Float, fromY: Float, toX: Float, toY: Float): Float =
        (atan2(-(toY - fromY), toX - fromX) * 180.0 / Math.PI).toFloat()

    fun nearestFacingFromDeg(deg: Float): Facing {
        val norm = ((deg % 360f) + 360f) % 360f
        return when {
            norm >= 315f || norm < 45f -> Facing.EAST
            norm < 135f -> Facing.NORTH
            norm < 225f -> Facing.WEST
            else -> Facing.SOUTH
        }
    }

    fun facingToward(from: GridPos, to: GridPos): Facing = facingToward(from.x, from.y, to.x, to.y)

    fun facingToward(fromX: Int, fromY: Int, toX: Int, toY: Int): Facing {
        val dx = toX - fromX
        val dy = toY - fromY
        return if (abs(dx) >= abs(dy)) {
            if (dx >= 0) Facing.EAST else Facing.WEST
        } else {
            if (dy >= 0) Facing.SOUTH else Facing.NORTH
        }
    }

    fun resolveAttack(
        attacker: BattleUnit,
        primaryTarget: BattleUnit,
        allUnits: List<BattleUnit>,
        mode: WeaponMode,
        map: Array<Array<TerrainType>>,
        rng: Random = Random.Default,
        darkPactChoice: DarkPactChoice = DarkPactChoice.NONE
    ): CombatOutcome {
        val initialPartnerPre = partnerOf(attacker, allUnits)
        val initialPreview = canTarget(attacker, primaryTarget, mode, map, allUnits, darkPactChoice)
            ?: return CombatOutcome(attacker, emptyList(), 0, 0, 0, emptyList(), false, false)

        val legOwnerUnit = listOfNotNull(attacker, initialPartnerPre)
            .firstOrNull { it.template.archetype == UnitArchetype.LEGIONARY }
        val shouldAutoActivateVeterans = hasEffectivePassive(attacker, "legionaries", allUnits) &&
            !effectiveLegionaryWoundReroll(attacker, allUnits) &&
            (legOwnerUnit?.skillCooldownLeft ?: attacker.skillCooldownLeft) == 0

        val activatedXenosBane = primaryTarget.faction == com.example.model.Faction.XENOS &&
            hasEffectivePassive(attacker, "titus_blackshield", allUnits) &&
            !attacker.titusXenosBaneActive &&
            initialPartnerPre?.titusXenosBaneActive != true

        var autoActivatedAttacker = attacker
        var autoActivatedPartner = initialPartnerPre
        if (shouldAutoActivateVeterans) {
            val atkCd = if (attacker.template.archetype == UnitArchetype.LEGIONARY || legOwnerUnit == null) {
                attacker.template.skillCooldown
            } else attacker.skillCooldownLeft
            autoActivatedAttacker = autoActivatedAttacker.copy(
                skillCooldownLeft = atkCd,
                legionaryWoundRerollBuffActive = true,
                activeBuffLabel = autoActivatedAttacker.activeBuffLabel ?: "REROLL WOUND 1s (1T)"
            )
            if (autoActivatedPartner != null) {
                val pCd = if (autoActivatedPartner.template.archetype == UnitArchetype.LEGIONARY) {
                    autoActivatedPartner.template.skillCooldown
                } else autoActivatedPartner.skillCooldownLeft
                autoActivatedPartner = autoActivatedPartner.copy(
                    skillCooldownLeft = pCd,
                    legionaryWoundRerollBuffActive = true,
                    activeBuffLabel = autoActivatedPartner.activeBuffLabel ?: "REROLL WOUND 1s (1T)"
                )
            }
        }
        if (activatedXenosBane) {
            autoActivatedAttacker = autoActivatedAttacker.copy(
                titusXenosBaneActive = true,
                titusBlackshieldAuraActive = true
            )
            if (autoActivatedPartner != null) {
                autoActivatedPartner = autoActivatedPartner.copy(
                    titusXenosBaneActive = true,
                    titusBlackshieldAuraActive = true
                )
            }
        }

        if (attacker.template.archetype == UnitArchetype.SPORE_MINE) {
            val updatedAttacker = attacker.copy(
                totalWounds = 0,
                moveCmLeft = 0f,
                hasFought = true,
                hasShot = true
            )
            val modelsCount = primaryTarget.aliveModels
            val detonateDice = ArrayList<Int>(modelsCount)
            var mortalWounds = 0
            repeat(modelsCount) {
                val roll = rng.nextInt(1, 7)
                detonateDice.add(roll)
                if (roll < 4) {
                    mortalWounds++
                }
            }
            var runningWounds = primaryTarget.totalWounds
            var dmgDealt = 0
            repeat(mortalWounds) {
                if (runningWounds > 0) {
                    val applied = allocateWoundDamage(runningWounds, primaryTarget.template.woundsPerModel, 1)
                    runningWounds = (runningWounds - applied).coerceAtLeast(0)
                    dmgDealt += applied
                }
            }
            val updatedTarget = primaryTarget.copy(totalWounds = runningWounds)
            val killed = runningWounds == 0
            val detonateStep = DiceStepDetail(
                phaseName = "DETONATE",
                stepLabel = "Self-Destruct (1D6/model vs <4)",
                targetNeeded = 3,
                rolled = modelsCount,
                passed = mortalWounds,
                failed = modelsCount - mortalWounds,
                diceValues = detonateDice,
                note = "$mortalWounds Mortal Wounds inflicted on rolls < 4 (${detonateDice.count { it < 4 }}/$modelsCount)"
            )
            val log = CombatLogEntry(
                id = 0L,
                round = 1,
                faction = attacker.faction,
                title = "💥 ${attacker.template.name} Detonates on ${primaryTarget.template.name}",
                subtitle = "SELF-DESTRUCT • 1D6 per model (<4 = 1W)",
                steps = listOf(detonateStep),
                resultSummary = if (dmgDealt > 0) {
                    "Dealt ${dmgDealt}W mortal damage! ${primaryTarget.template.name} has ${runningWounds}W remaining (${updatedTarget.aliveModels} models)"
                } else {
                    "Detonation failed to inflict wounds (no rolls < 4)"
                },
                isCounterOrFightFirst = false,
                isSuccess = dmgDealt > 0
            )
            val floats = ArrayList<Pair<GridPos, Pair<String, Long>>>()
            floats.add(attacker.pos to Pair("💥 SELF-DESTRUCT!", 0xFFFF7B00L))
            if (dmgDealt > 0) {
                floats.add(primaryTarget.pos to Pair("-${dmgDealt}W MORTAL!", 0xFFFF4D58L))
            } else {
                floats.add(primaryTarget.pos to Pair("BLAST RESISTED", 0xFFFFD166L))
            }
            return CombatOutcome(
                updatedAttacker = updatedAttacker,
                updatedTargets = listOf(updatedTarget),
                hits = mortalWounds,
                totalDamageDealt = dmgDealt,
                killsCount = if (killed) 1 else 0,
                floatingTexts = floats,
                isCritOrFlank = false,
                isMelee = true,
                logEntries = listOf(log)
            )
        }

        val appliedDarkPact = if (hasDarkPactPassive(autoActivatedAttacker, allUnits)) {
            darkPactChoice
        } else DarkPactChoice.NONE

        var effectiveAttacker = autoActivatedAttacker
        val initialPartner = initialPartnerPre
        var effectivePartner = autoActivatedPartner
        val hasPossessedChampionSkill = effectiveAttacker.isPossessedChampion ||
            initialPartner?.isPossessedChampion == true ||
            "possessed_champion" in effectiveAttacker.inheritedPassiveIds ||
            (initialPartner != null && "possessed_champion" in initialPartner.inheritedPassiveIds)
        val hasPossessedBloodshedSkill = hasEffectivePassive(effectiveAttacker, "possessed", allUnits)
        var darkPactStep: DiceStepDetail? = null
        val pactFloats = ArrayList<Pair<GridPos, Pair<String, Long>>>()
        if (activatedXenosBane) {
            pactFloats.add(effectiveAttacker.pos to ("⚔️ XENOS BANE: +1S -1AP (12cm AURA)" to 0xFFFFD166L))
        }

        if (appliedDarkPact != DarkPactChoice.NONE) {
            val ld1 = rng.nextInt(1, 7)
            val ld2 = rng.nextInt(1, 7)
            val origLdSum = ld1 + ld2
            val ldTarget = effectiveAttacker.template.leadership
            var finalLd1 = ld1
            var finalLd2 = ld2
            var ldSum = origLdSum
            var ldPassed = ldSum >= ldTarget
            var pactRerollDetails = emptyList<DiceRerollDetail>()
            var didRerollPact = false

            if (!ldPassed &&
                hasPossessedChampionSkill &&
                !effectiveAttacker.darkPactRerollUsed &&
                effectivePartner?.darkPactRerollUsed != true
            ) {
                didRerollPact = true
                finalLd1 = rng.nextInt(1, 7)
                finalLd2 = rng.nextInt(1, 7)
                ldSum = finalLd1 + finalLd2
                ldPassed = ldSum >= ldTarget
                pactRerollDetails = listOf(
                    DiceRerollDetail(dieIndex = 0, originalValue = ld1, newValue = finalLd1, passed = ldPassed),
                    DiceRerollDetail(dieIndex = 1, originalValue = ld2, newValue = finalLd2, passed = ldPassed)
                )
                effectiveAttacker = effectiveAttacker.copy(darkPactRerollUsed = true)
                if (effectivePartner != null) {
                    effectivePartner = effectivePartner.copy(darkPactRerollUsed = true)
                }
                pactFloats.add(effectiveAttacker.pos to ("🎲 PACT REROLL ($origLdSum → $ldSum)" to 0xFFFFD166L))
            }

            var mwInflicted = 0
            var grantedChampApBuff = false
            if (!ldPassed) {
                val d3 = rng.nextInt(1, 4) // D3 mortal wounds (1..3)
                var runningSelfWounds = effectiveAttacker.totalWounds
                repeat(d3) {
                    if (runningSelfWounds > 0) {
                        val applied = allocateWoundDamage(runningSelfWounds, effectiveAttacker.template.woundsPerModel, 1)
                        runningSelfWounds = (runningSelfWounds - applied).coerceAtLeast(0)
                        mwInflicted += applied
                    }
                }
                effectiveAttacker = effectiveAttacker.copy(totalWounds = runningSelfWounds)
                pactFloats.add(effectiveAttacker.pos to ("💀 PACT FAIL -${mwInflicted}W (LD $ldSum/$ldTarget)" to 0xFFFF4D58L))
            } else {
                val pactIcon = if (appliedDarkPact == DarkPactChoice.LETHAL_HITS) {
                    "☠️ DARK PACT: LETHAL HITS"
                } else {
                    "⛧ DARK PACT: SUSTAINED 1"
                }
                pactFloats.add(effectiveAttacker.pos to (pactIcon to 0xFFFFB703L))
                if (hasPossessedChampionSkill) {
                    grantedChampApBuff = true
                    if (!effectiveAttacker.darkPactApBuffActive) {
                        effectiveAttacker = effectiveAttacker.copy(
                            darkPactApBuffActive = true,
                            activeBuffLabel = effectiveAttacker.activeBuffLabel ?: "DARK PACT: AP-1 ALL"
                        )
                        pactFloats.add(effectiveAttacker.pos to ("⚔️ DARK PACT PASS: AP-1 ALL WEAPONS!" to 0xFFFFD166L))
                    }
                    if (effectivePartner != null && !effectivePartner.darkPactApBuffActive) {
                        effectivePartner = effectivePartner.copy(
                            darkPactApBuffActive = true,
                            activeBuffLabel = effectivePartner.activeBuffLabel ?: "DARK PACT: AP-1 ALL"
                        )
                    }
                }
            }
            val rrPrefix = if (didRerollPact) "RR 1/1 ($origLdSum→$ldSum) • " else ""
            val apSuffix = if (grantedChampApBuff) " • AP-1 ALL WEAPONS" else ""
            darkPactStep = DiceStepDetail(
                phaseName = "DARK PACT",
                stepLabel = if (didRerollPact) {
                    "LD $ldTarget+ (2D6=$origLdSum → RR $ldSum) • ${appliedDarkPact.label}"
                } else {
                    "LD $ldTarget+ (2D6=$ldSum) • ${appliedDarkPact.label}"
                },
                targetNeeded = ldTarget,
                rolled = 2,
                passed = if (ldPassed) 1 else 0,
                failed = if (ldPassed) 0 else 1,
                diceValues = listOf(finalLd1, finalLd2),
                note = if (ldPassed) {
                    "${rrPrefix}PASSED (${appliedDarkPact.label})$apSuffix"
                } else {
                    "${rrPrefix}FAILED (-${mwInflicted} MW)"
                },
                rerolls = pactRerollDetails
            )

            if (!effectiveAttacker.isAlive) {
                val isMeleePact = initialPreview.isMelee
                val nextFacingDeg = angleDegToward(effectiveAttacker.worldX, effectiveAttacker.worldY, primaryTarget.worldX, primaryTarget.worldY)
                val deadAttacker = effectiveAttacker.copy(
                    facing = nearestFacingFromDeg(nextFacingDeg),
                    facingDeg = nextFacingDeg,
                    hasShot = effectiveAttacker.hasShot || !isMeleePact,
                    hasFought = effectiveAttacker.hasFought || isMeleePact
                )
                val failLog = CombatLogEntry(
                    faction = effectiveAttacker.faction,
                    title = "${effectiveAttacker.template.name.uppercase()} ▸ DARK PACT",
                    subtitle = "${initialPreview.weaponName.uppercase()} • ${if (isMeleePact) "MELEE" else "RANGED"}",
                    steps = listOf(darkPactStep),
                    resultSummary = "DARK PACT FAILED • UNIT DESTROYED (-${mwInflicted} MW)",
                    isCounterOrFightFirst = false,
                    isSuccess = false
                )
                pactFloats.add(effectiveAttacker.pos to ("ELIMINATED BY DARK PACT!" to 0xFFFF384AL))
                return CombatOutcome(
                    updatedAttacker = deadAttacker,
                    updatedTargets = listOfNotNull(effectivePartner?.takeIf { it != initialPartner }),
                    hits = 0,
                    totalDamageDealt = 0,
                    killsCount = 0,
                    floatingTexts = pactFloats,
                    isCritOrFlank = false,
                    isMelee = isMeleePact,
                    logEntries = listOf(failLog)
                )
            }

            if (hasPossessedBloodshedSkill && !effectiveAttacker.unholyBloodshedActive) {
                val bloodshedLabel = if (effectiveAttacker.darkPactApBuffActive) {
                    "UNHOLY BLOODSHED + AP-1"
                } else {
                    "UNHOLY BLOODSHED (DEV WOUNDS)"
                }
                effectiveAttacker = effectiveAttacker.copy(
                    unholyBloodshedActive = true,
                    activeBuffLabel = bloodshedLabel
                )
                pactFloats.add(effectiveAttacker.pos to ("🩸 UNHOLY BLOODSHED: DEV WOUNDS!" to 0xFFFF5A5FL))
            }
            if (hasPossessedBloodshedSkill && effectivePartner != null && !effectivePartner.unholyBloodshedActive) {
                val pBloodshedLabel = if (effectivePartner.darkPactApBuffActive) {
                    "UNHOLY BLOODSHED + AP-1"
                } else {
                    "UNHOLY BLOODSHED (DEV WOUNDS)"
                }
                effectivePartner = effectivePartner.copy(
                    unholyBloodshedActive = true,
                    activeBuffLabel = pBloodshedLabel
                )
            }
        }

        val actualPrimaryTargetPre = if (primaryTarget.bodyguardUid != null) {
            allUnits.firstOrNull { it.uid == primaryTarget.bodyguardUid && it.isAlive } ?: primaryTarget
        } else primaryTarget

        val hasDeathwatchXenosPurge = (primaryTarget.faction == com.example.model.Faction.XENOS || actualPrimaryTargetPre.faction == com.example.model.Faction.XENOS) &&
            hasEffectivePassive(effectiveAttacker, "deathwatch_blackshield", allUnits) &&
            !effectiveAttacker.deathwatchXenosBuffActive &&
            effectivePartner?.deathwatchXenosBuffActive != true

        var dwLdStep: DiceStepDetail? = null
        if (hasDeathwatchXenosPurge) {
            val ld1 = rng.nextInt(1, 7)
            val ld2 = rng.nextInt(1, 7)
            val ldSum = ld1 + ld2
            val ldTarget = minOf(
                effectiveAttacker.template.leadership,
                effectivePartner?.template?.leadership ?: effectiveAttacker.template.leadership
            )
            val ldPassed = ldSum >= ldTarget
            dwLdStep = DiceStepDetail(
                phaseName = "LEADERSHIP",
                stepLabel = "Deathwatch Xenos Purge (2D6 vs LD $ldTarget+)",
                targetNeeded = ldTarget,
                rolled = 2,
                passed = if (ldPassed) 2 else 0,
                failed = if (ldPassed) 0 else 2,
                diceValues = listOf(ld1, ld2),
                note = if (ldPassed) "PASSED (2D6=$ldSum vs Ld $ldTarget+): +1 Attack & +1 Damage to ALL weapons vs Xenos this turn!"
                else "FAILED (2D6=$ldSum vs Ld $ldTarget+): Xenos Purge not triggered this attack."
            )
            if (ldPassed) {
                effectiveAttacker = effectiveAttacker.copy(
                    deathwatchXenosBuffActive = true,
                    activeBuffLabel = effectiveAttacker.activeBuffLabel ?: "+1A +1D vs XENOS"
                )
                if (effectivePartner != null) {
                    effectivePartner = effectivePartner.copy(
                        deathwatchXenosBuffActive = true,
                        activeBuffLabel = effectivePartner.activeBuffLabel ?: "+1A +1D vs XENOS"
                    )
                }
                pactFloats.add(effectiveAttacker.pos to ("⚔️ XENOS PURGE PASS: +1A +1D (LD $ldSum/$ldTarget)" to 0xFFFFD166L))
            } else {
                pactFloats.add(effectiveAttacker.pos to ("LD TEST FAILED ($ldSum/$ldTarget)" to 0xFFFF70A6L))
            }
        }

        val actualPrimaryTarget = actualPrimaryTargetPre
        val preview = canTarget(effectiveAttacker, actualPrimaryTarget, mode, map, allUnits, appliedDarkPact) ?: initialPreview

        val targetsToHit = mutableListOf(actualPrimaryTarget)
        if (mode == WeaponMode.SKILL) {
            when (effectiveAttacker.template.archetype) {
                UnitArchetype.DREADNOUGHT, UnitArchetype.CARNIFEX, UnitArchetype.HIVE_TYRANT -> {
                    allUnits.filterTo(targetsToHit) {
                        it.isAlive && it.isEnemyOf(effectiveAttacker) &&
                            it.uid != primaryTarget.uid && maxOf(abs(primaryTarget.x - it.x), abs(primaryTarget.y - it.y)) <= 1
                    }
                }
                else -> Unit
            }
        }

        val updatedTargets = ArrayList<BattleUnit>(targetsToHit.size + 3)
        val floats = ArrayList<Pair<GridPos, Pair<String, Long>>>(targetsToHit.size * 2 + pactFloats.size + 6)
        floats.addAll(pactFloats)
        val combatLogs = ArrayList<CombatLogEntry>(targetsToHit.size * 2)
        var totalHits = 0
        var totalDmg = 0
        var totalKills = 0
        var totalEnemyModelsLost = 0
        var totalXenosModelsLost = 0
        var anyFlank = false

        val rerollWoundOnes = effectiveAttacker.template.archetype == UnitArchetype.GENESTEALER ||
            (hasEffectivePassive(effectiveAttacker, "legionaries", allUnits) && effectiveLegionaryWoundReroll(effectiveAttacker, allUnits))

        var partnerUnitUpdated: BattleUnit? = null
        val partner = effectivePartner

        targetsToHit.forEachIndexed { idx, tgt ->
            val tgtPreview = if (idx == 0) preview else canTarget(effectiveAttacker, tgt, mode, map, allUnits, appliedDarkPact) ?: preview
            val lethalHitsEnabled = weaponLethalHits(effectiveAttacker, mode, tgtPreview.isMelee, appliedDarkPact)
            val tgtDist = minModelEdgeDistanceTiles(
                effectiveAttacker,
                effectiveAttacker.worldX,
                effectiveAttacker.worldY,
                tgt,
                allUnits
            ).coerceAtLeast(0f)
            val attacks = if (idx == 0) tgtPreview.attacksCount else (tgtPreview.attacksCount / 2).coerceAtLeast(1)
            val hasCenturionArmour = hasEffectivePassive(tgt, "devastator_centurion", allUnits)
            var centurionLdStep: DiceStepDetail? = null
            var centurionArmorPassed = false
            if (hasCenturionArmour) {
                val ld1 = rng.nextInt(1, 7)
                val ld2 = rng.nextInt(1, 7)
                val ldSum = ld1 + ld2
                val ldTarget = tgt.template.leadership
                val ldPassed = ldSum >= ldTarget
                centurionArmorPassed = ldPassed
                centurionLdStep = DiceStepDetail(
                    phaseName = "LEADERSHIP",
                    stepLabel = "Centurion Armour Protocol (2D6 vs LD $ldTarget+)",
                    targetNeeded = ldTarget,
                    rolled = 2,
                    passed = if (ldPassed) 2 else 0,
                    failed = if (ldPassed) 0 else 2,
                    diceValues = listOf(ld1, ld2),
                    note = if (ldPassed) "PASSED (2D6=$ldSum vs Ld $ldTarget+): -1 Damage (min 1) & 5++ Invuln Save!"
                    else "FAILED (2D6=$ldSum vs Ld $ldTarget+): Centurion Armour passive missed."
                )
                floats.add(
                    tgt.pos to (
                        if (ldPassed) ("🛡 LD $ldSum/${ldTarget}+: -1D & 5++" to 0xFF4CC9F0L)
                        else ("LD $ldSum/${ldTarget}+ FAIL" to 0xFF9AA3B2L)
                    )
                )
            }
            val rawPerUnsavedDmg = damagePerUnsavedWound(effectiveAttacker, tgt, mode, tgtPreview.isMelee, tgtDist, allUnits)
            val perUnsavedDmg = if (centurionArmorPassed) (rawPerUnsavedDmg - 1).coerceAtLeast(1) else rawPerUnsavedDmg
            val (effSaveNeeded, effUsingInvuln) = if (centurionArmorPassed) {
                computeEffectiveSave(tgt, tgtPreview.weaponAp, tgtPreview.coverTag, allUnits, invulnOverride = 5)
            } else {
                tgtPreview.saveRollNeeded to tgtPreview.usingInvuln
            }
            val isTwinLinked = weaponTwinLinked(effectiveAttacker, mode, tgtPreview.isMelee)
            val sustainedX = maxOf(
                weaponSustainedHits(effectiveAttacker, mode, tgtPreview.isMelee, tgt, allUnits),
                if (appliedDarkPact == DarkPactChoice.SUSTAINED_HITS_1) 1 else 0
            )

            var baseHits = 0
            var tgtHits = 0
            var sustainedBonusHits = 0
            var lethalWounds = 0
            var devastatingWoundsCount = 0
            var hitRerolls = 0
            var tgtWounds = 0
            var woundRerolls = 0
            var tgtSaved = 0
            var tgtSaveRerolls = 0
            var tgtDmg = 0
            var runningWounds = tgt.totalWounds
            val hitDice = ArrayList<Int>(attacks)
            val woundDice = ArrayList<Int>(attacks)
            val saveDice = ArrayList<Int>(attacks)
            val hitRerollDetails = ArrayList<DiceRerollDetail>()
            val woundRerollDetails = ArrayList<DiceRerollDetail>()
            val saveRerollDetails = ArrayList<DiceRerollDetail>()
            val fnpDice = ArrayList<Int>()
            var fnpIgnored = 0

            val hasDevastatingWounds = weaponDevastatingWounds(effectiveAttacker, mode, appliedDarkPact, allUnits, tgt)
            val rerollHitOnes = effectiveAttacker.template.archetype == UnitArchetype.GENESTEALER ||
                unitHasBladeguardReroll(effectiveAttacker, allUnits) ||
                (!tgtPreview.isMelee && effectiveAttacker.centurionRerollHit1sActive)
            val rerollSaveOnes = unitHasBladeguardReroll(tgt, allUnits)
            val fnpTargetNeeded = feelNoPainTarget(tgt, allUnits, effectiveAttacker)

            repeat(attacks) {
                // Step 1: Hit Roll (d6 vs BS / WS; 1 always misses; 6 triggers Sustained Hits [X] / Lethal Hits)
                var hitRoll = rng.nextInt(1, 7)
                if (rerollHitOnes && hitRoll == 1) {
                    val origHit = hitRoll
                    hitRerolls++
                    hitRoll = rng.nextInt(1, 7)
                    hitRerollDetails.add(
                        DiceRerollDetail(
                            dieIndex = hitDice.size,
                            originalValue = origHit,
                            newValue = hitRoll,
                            passed = hitRoll > 1 && hitRoll >= tgtPreview.hitRollNeeded
                        )
                    )
                }
                hitDice.add(hitRoll)
                if (hitRoll > 1 && hitRoll >= tgtPreview.hitRollNeeded) {
                    baseHits++
                    val isLethalHit = lethalHitsEnabled && hitRoll == 6
                    val extraHits = if (hitRoll == 6 && sustainedX > 0) sustainedX else 0
                    sustainedBonusHits += extraHits
                    val hitsFromAttack = 1 + extraHits
                    tgtHits += hitsFromAttack
                    repeat(hitsFromAttack) { hitIdx ->
                        val autoWound = isLethalHit && hitIdx == 0
                        var isCritDevastating = false
                        val wounded = if (autoWound) {
                            lethalWounds++
                            true
                        } else {
                            // Step 2: Wound Roll (d6 comparing S vs T; 1 always fails unless re-rolled; Twin-Linked re-rolls all failed wounds)
                            var woundRoll = rng.nextInt(1, 7)
                            val firstSucceeded = woundRoll > 1 && woundRoll >= tgtPreview.woundRollNeeded
                            if (!firstSucceeded && (isTwinLinked || (rerollWoundOnes && woundRoll == 1))) {
                                val origWound = woundRoll
                                woundRerolls++
                                woundRoll = rng.nextInt(1, 7)
                                woundRerollDetails.add(
                                    DiceRerollDetail(
                                        dieIndex = woundDice.size,
                                        originalValue = origWound,
                                        newValue = woundRoll,
                                        passed = woundRoll > 1 && woundRoll >= tgtPreview.woundRollNeeded
                                    )
                                )
                            }
                            woundDice.add(woundRoll)
                            val woundOk = woundRoll > 1 && woundRoll >= tgtPreview.woundRollNeeded
                            if (woundOk && hasDevastatingWounds && woundRoll == 6) {
                                isCritDevastating = true
                                devastatingWoundsCount++
                            }
                            woundOk
                        }
                        if (wounded) {
                            tgtWounds++
                            // Step 3: Saving Throw (skipped on Devastating Wounds crit 6; d6 vs Sv+AP or Invuln; 1 always fails; 7+ auto-fails)
                            val isSaved = if (isCritDevastating) {
                                false
                            } else if (effSaveNeeded <= 6) {
                                var saveRoll = rng.nextInt(1, 7)
                                if (rerollSaveOnes && saveRoll == 1) {
                                    val origSave = saveRoll
                                    tgtSaveRerolls++
                                    saveRoll = rng.nextInt(1, 7)
                                    saveRerollDetails.add(
                                        DiceRerollDetail(
                                            dieIndex = saveDice.size,
                                            originalValue = origSave,
                                            newValue = saveRoll,
                                            passed = saveRoll > 1 && saveRoll >= effSaveNeeded
                                        )
                                    )
                                }
                                saveDice.add(saveRoll)
                                saveRoll > 1 && saveRoll >= effSaveNeeded
                            } else {
                                false
                            }
                            if (isSaved) {
                                tgtSaved++
                            } else if (runningWounds > 0) {
                                // Step 4: Model-by-Model Wound Allocation (no excess damage spillover) + Feel No Pain
                                val applied = allocateWoundDamage(runningWounds, tgt.template.woundsPerModel, perUnsavedDmg)
                                val finalApplied = if (fnpTargetNeeded != null && applied > 0) {
                                    var ignoredThis = 0
                                    repeat(applied) {
                                        val fnpRoll = rng.nextInt(1, 7)
                                        fnpDice.add(fnpRoll)
                                        if (fnpRoll >= fnpTargetNeeded) {
                                            ignoredThis++
                                            fnpIgnored++
                                        }
                                    }
                                    (applied - ignoredThis).coerceAtLeast(0)
                                } else applied
                                runningWounds -= finalApplied
                                tgtDmg += finalApplied
                            }
                        }
                    }
                }
            }

            // Attached Leader or Bodyguard simultaneous attack (skipped during EXTRA_MELEE so squad fights together on MAIN melee)
            if (idx == 0 && mode != WeaponMode.EXTRA_MELEE && partner != null && runningWounds > 0) {
                val pIsMelee = tgtPreview.isMelee
                val pCanAct = if (pIsMelee) !partner.hasFought else !partner.hasShot
                val pMode = when {
                    !pCanAct -> null
                    pIsMelee -> WeaponMode.MAIN
                    mode == WeaponMode.PISTOL && partner.template.hasPistol -> WeaponMode.PISTOL
                    !partner.template.isRangedMain && partner.template.hasPistol -> WeaponMode.PISTOL
                    partner.template.isRangedMain -> WeaponMode.MAIN
                    else -> null
                }
                val pCanFireRanged = pIsMelee || (pMode != null && run {
                    val pRange = weaponRange(partner, pMode)
                    val pMaxTiles = pRange.toFloat() + 0.45f
                    val engaged = isEngagedInMelee(partner, allUnits)
                    val pistolPriv = (pMode == WeaponMode.PISTOL && partner.template.pistolIsPistol) || partner.template.mainWeaponPistol
                    val advanceOk = !partner.hasAdvanced || (pMode == WeaponMode.MAIN && partner.template.mainWeaponAssault)
                    !partner.hasCharged && advanceOk && (!engaged || pistolPriv) && tgtDist <= pMaxTiles
                })
                if (pMode != null && pCanFireRanged) {
                    val pAttacks = attacksCount(partner, pMode, pIsMelee, tgtDist, tgt, allUnits)
                    val pS = weaponStrength(partner, pMode, pIsMelee, tgt, allUnits)
                    val pAp = weaponAp(partner, pMode, pIsMelee, tgt, allUnits)
                    val pRawD = damagePerUnsavedWound(partner, tgt, pMode, pIsMelee, tgtDist, allUnits)
                    val pD = if (centurionArmorPassed) (pRawD - 1).coerceAtLeast(1) else pRawD
                    val pSustained = maxOf(
                        weaponSustainedHits(partner, pMode, pIsMelee, tgt, allUnits),
                        if (appliedDarkPact == DarkPactChoice.SUSTAINED_HITS_1) 1 else 0
                    )
                    val pLethalEnabled = weaponLethalHits(partner, pMode, pIsMelee, appliedDarkPact)
                    val pHasDevWounds = weaponDevastatingWounds(partner, pMode, appliedDarkPact, allUnits)
                    val pTwinLinked = weaponTwinLinked(partner, pMode, pIsMelee)
                    val pHitRollNeeded = computeHitRollNeeded(partner, pMode, tgtPreview.coverTag, pIsMelee, tgt, allUnits)
                    val pWoundRollNeeded = computeWoundRollNeeded(partner, tgt, pMode, tgtPreview.coverTag, pIsMelee, allUnits)
                    val (pSaveRollNeeded, pUsingInvuln) = computeEffectiveSave(
                        tgt,
                        pAp,
                        tgtPreview.coverTag,
                        allUnits,
                        invulnOverride = if (centurionArmorPassed) 5 else null
                    )
                    val pRerollHitOnes = partner.template.archetype == UnitArchetype.GENESTEALER ||
                        unitHasBladeguardReroll(partner, allUnits) ||
                        (!pIsMelee && partner.centurionRerollHit1sActive)
                    val pRerollWoundOnes = partner.template.archetype == UnitArchetype.GENESTEALER ||
                        (hasEffectivePassive(partner, "legionaries", allUnits) && effectiveLegionaryWoundReroll(partner, allUnits))

                    var pBaseHits = 0
                    var pTotalHits = 0
                    var pSustainedBonus = 0
                    var pLethalWounds = 0
                    var pDevWoundsCount = 0
                    var pHitRerolls = 0
                    var pWounds = 0
                    var pWoundRerolls = 0
                    var pSaved = 0
                    var pSaveRerolls = 0
                    var pDmg = 0
                    val pHitDice = ArrayList<Int>(pAttacks)
                    val pWoundDice = ArrayList<Int>(pAttacks)
                    val pSaveDice = ArrayList<Int>(pAttacks)
                    val pHitRerollDetails = ArrayList<DiceRerollDetail>()
                    val pWoundRerollDetails = ArrayList<DiceRerollDetail>()
                    val pSaveRerollDetails = ArrayList<DiceRerollDetail>()
                    val pFnpDice = ArrayList<Int>()
                    var pFnpIgnored = 0
                    val pModelsBefore = tgt.copy(totalWounds = runningWounds).aliveModels

                    repeat(pAttacks) {
                        var pHitRoll = rng.nextInt(1, 7)
                        if (pRerollHitOnes && pHitRoll == 1) {
                            val origHit = pHitRoll
                            pHitRerolls++
                            pHitRoll = rng.nextInt(1, 7)
                            pHitRerollDetails.add(
                                DiceRerollDetail(
                                    dieIndex = pHitDice.size,
                                    originalValue = origHit,
                                    newValue = pHitRoll,
                                    passed = pHitRoll > 1 && pHitRoll >= pHitRollNeeded
                                )
                            )
                        }
                        pHitDice.add(pHitRoll)
                        if (pHitRoll > 1 && pHitRoll >= pHitRollNeeded) {
                            pBaseHits++
                            val pIsLethal = pLethalEnabled && pHitRoll == 6
                            val pExtra = if (pHitRoll == 6 && pSustained > 0) pSustained else 0
                            pSustainedBonus += pExtra
                            val hitsFromP = 1 + pExtra
                            pTotalHits += hitsFromP
                            repeat(hitsFromP) { pHitIdx ->
                                val pAutoWound = pIsLethal && pHitIdx == 0
                                var pCritDev = false
                                val pWounded = if (pAutoWound) {
                                    pLethalWounds++
                                    true
                                } else {
                                    var pWoundRoll = rng.nextInt(1, 7)
                                    val pFirstWound = pWoundRoll > 1 && pWoundRoll >= pWoundRollNeeded
                                    if (!pFirstWound && (pTwinLinked || (pRerollWoundOnes && pWoundRoll == 1))) {
                                        val origWound = pWoundRoll
                                        pWoundRerolls++
                                        pWoundRoll = rng.nextInt(1, 7)
                                        pWoundRerollDetails.add(
                                            DiceRerollDetail(
                                                dieIndex = pWoundDice.size,
                                                originalValue = origWound,
                                                newValue = pWoundRoll,
                                                passed = pWoundRoll > 1 && pWoundRoll >= pWoundRollNeeded
                                            )
                                        )
                                    }
                                    pWoundDice.add(pWoundRoll)
                                    val ok = pWoundRoll > 1 && pWoundRoll >= pWoundRollNeeded
                                    if (ok && pHasDevWounds && pWoundRoll == 6) {
                                        pCritDev = true
                                        pDevWoundsCount++
                                    }
                                    ok
                                }
                                if (pWounded) {
                                    pWounds++
                                    val pSavedRoll = if (pCritDev) {
                                        false
                                    } else if (pSaveRollNeeded <= 6) {
                                        var sr = rng.nextInt(1, 7)
                                        if (rerollSaveOnes && sr == 1) {
                                            val origSave = sr
                                            pSaveRerolls++
                                            sr = rng.nextInt(1, 7)
                                            pSaveRerollDetails.add(
                                                DiceRerollDetail(
                                                    dieIndex = pSaveDice.size,
                                                    originalValue = origSave,
                                                    newValue = sr,
                                                    passed = sr > 1 && sr >= pSaveRollNeeded
                                                )
                                            )
                                        }
                                        pSaveDice.add(sr)
                                        sr > 1 && sr >= pSaveRollNeeded
                                    } else false
                                    if (pSavedRoll) {
                                        pSaved++
                                    } else if (runningWounds > 0) {
                                        val pApp = allocateWoundDamage(runningWounds, tgt.template.woundsPerModel, pD)
                                        val pFinalApp = if (fnpTargetNeeded != null && pApp > 0) {
                                            var ignoredThis = 0
                                            repeat(pApp) {
                                                val fnpRoll = rng.nextInt(1, 7)
                                                pFnpDice.add(fnpRoll)
                                                if (fnpRoll >= fnpTargetNeeded) {
                                                    ignoredThis++
                                                    pFnpIgnored++
                                                }
                                            }
                                            (pApp - ignoredThis).coerceAtLeast(0)
                                        } else pApp
                                        runningWounds -= pFinalApp
                                        pDmg += pFinalApp
                                    }
                                }
                            }
                        }
                    }

                    val pModelsLost = (pModelsBefore - tgt.copy(totalWounds = runningWounds.coerceAtLeast(0)).aliveModels).coerceAtLeast(0)
                    val pWeaponName = weaponDisplayName(partner, pMode, pIsMelee)
                    val pFacingDeg = angleDegToward(partner.worldX, partner.worldY, tgt.worldX, tgt.worldY)
                    partnerUnitUpdated = partner.copy(
                        facing = nearestFacingFromDeg(pFacingDeg),
                        facingDeg = pFacingDeg,
                        hasShot = partner.hasShot || !pIsMelee,
                        hasFought = partner.hasFought || pIsMelee,
                        kills = partner.kills + (if (runningWounds <= 0) 1 else 0),
                        damageDealt = partner.damageDealt + pDmg
                    )
                    if (pDmg > 0) {
                        floats.add(tgt.pos to ("${partner.template.name.uppercase()}: +${pDmg}W" to 0xFF51CF66L))
                        tgtDmg += pDmg
                    }
                    tgtHits += pTotalHits
                    val pSteps = buildCombatLogSteps(
                        hitSkillLabel = if (pIsMelee) "WS" else "BS",
                        hitRollNeeded = pHitRollNeeded,
                        hitDice = pHitDice,
                        baseHits = pBaseHits,
                        sustainedBonusHits = pSustainedBonus,
                        totalHits = pTotalHits,
                        hitRerolls = pHitRerolls,
                        weaponStrength = pS,
                        targetToughness = tgt.template.toughness,
                        woundRollNeeded = pWoundRollNeeded,
                        woundDice = pWoundDice,
                        woundsSucceeded = pWounds,
                        woundRerolls = pWoundRerolls,
                        saveRollNeeded = pSaveRollNeeded,
                        usingInvuln = pUsingInvuln,
                        weaponAp = pAp,
                        coverTag = tgtPreview.coverTag,
                        saveDice = pSaveDice,
                        savesSucceeded = pSaved,
                        saveRerolls = pSaveRerolls,
                        lethalWounds = pLethalWounds,
                        twinLinked = pTwinLinked,
                        hitRerollDetails = pHitRerollDetails,
                        woundRerollDetails = pWoundRerollDetails,
                        saveRerollDetails = pSaveRerollDetails,
                        fnpTargetNeeded = fnpTargetNeeded,
                        fnpDice = pFnpDice,
                        fnpIgnored = pFnpIgnored,
                        devastatingWoundsCount = pDevWoundsCount
                    )
                    combatLogs.add(
                        CombatLogEntry(
                            faction = partner.faction,
                            title = "${partner.template.name.uppercase()} (CO-OP) ▸ ${tgt.template.name.uppercase()}",
                            subtitle = "${pWeaponName.uppercase()} • ${if (pIsMelee) "MELEE" else "RANGED"}",
                            steps = pSteps,
                            resultSummary = formatCombatResultSummary(
                                hits = pTotalHits,
                                wounds = pWounds,
                                saved = pSaved,
                                dmg = pDmg,
                                modelsLost = pModelsLost,
                                eliminated = runningWounds <= 0,
                                fnpIgnored = pFnpIgnored
                            ),
                            isCounterOrFightFirst = false,
                            isSuccess = pDmg > 0 || runningWounds <= 0
                        )
                    )
                } else {
                    val pFacingDeg = angleDegToward(partner.worldX, partner.worldY, tgt.worldX, tgt.worldY)
                    partnerUnitUpdated = partner.copy(
                        facing = nearestFacingFromDeg(pFacingDeg),
                        facingDeg = pFacingDeg,
                        hasShot = partner.hasShot || !pIsMelee,
                        hasFought = partner.hasFought || pIsMelee
                    )
                }
            }

            // Honour of Ultramar: If Captain Titus dies in Fight phase without having fought, roll 1D6: 2+ stays until unit finishes fighting / phase closes
            val isTitusDyingInMelee = tgt.hasHonourOfUltramar &&
                tgtPreview.isMelee && runningWounds <= 0 && !tgt.hasFought
            var houSurvived = false
            if (isTitusDyingInMelee) {
                val houRoll = rng.nextInt(1, 7)
                if (houRoll >= 2) {
                    runningWounds = 1
                    houSurvived = true
                    floats.add(tgt.pos to ("HONOUR OF ULTRAMAR ($houRoll): TITUS STANDS!" to 0xFFFFD166L))
                }
            }

            val modelsBefore = tgt.aliveModels
            val newWounds = runningWounds.coerceAtLeast(0)
            val drainedMoveCm = if (mode == WeaponMode.SKILL && effectiveAttacker.template.archetype == UnitArchetype.HIVE_TYRANT && tgtHits > 0) {
                (tgt.moveCmLeft - 6f).coerceAtLeast(0f)
            } else tgt.moveCmLeft

            val shouldMark = mode == WeaponMode.SKILL && effectiveAttacker.template.archetype == UnitArchetype.INCURSOR && newWounds > 0
            val nextMarkedByTeam = when {
                newWounds <= 0 -> null
                shouldMark -> effectiveAttacker.effectiveTeam
                else -> tgt.markedByTeam
            }

            val earnedSpawnStack = tgt.template.archetype == UnitArchetype.CHAOS_SPAWN &&
                newWounds > 0 &&
                !tgt.chaosSpawnStackEarnedThisTurn &&
                tgt.chaosSpawnBuffStacks < 2
            val nextSpawnStacks = if (earnedSpawnStack) {
                (tgt.chaosSpawnBuffStacks + 1).coerceAtMost(2)
            } else tgt.chaosSpawnBuffStacks
            val nextSpawnEarnedThisTurn = tgt.chaosSpawnStackEarnedThisTurn || earnedSpawnStack
            val nextSpawnBuffLabel = if (earnedSpawnStack) {
                "MUTATION +${nextSpawnStacks}S AP-${tgt.template.armorPen + nextSpawnStacks} ($nextSpawnStacks/2)"
            } else tgt.activeBuffLabel

            val appliedImpaled = weaponHasImpaled(effectiveAttacker, mode, tgtPreview.isMelee) &&
                tgtHits > 0 &&
                newWounds > 0 &&
                isMonsterOrVehicle(tgt)
            val nextImpaledTurnsLeft = if (appliedImpaled) maxOf(tgt.impaledTurnsLeft, 1) else tgt.impaledTurnsLeft

            val tgtActivatedXenosBane = newWounds > 0 &&
                effectiveAttacker.faction == com.example.model.Faction.XENOS &&
                hasEffectivePassive(tgt, "titus_blackshield", allUnits) &&
                !tgt.titusXenosBaneActive
            val updatedTgt = tgt.copy(
                totalWounds = newWounds,
                moveCmLeft = drainedMoveCm,
                markedByTeam = nextMarkedByTeam,
                honourOfUltramarPendingRemoval = tgt.honourOfUltramarPendingRemoval || houSurvived,
                chaosSpawnBuffStacks = nextSpawnStacks,
                chaosSpawnStackEarnedThisTurn = nextSpawnEarnedThisTurn,
                activeBuffLabel = nextSpawnBuffLabel,
                titusXenosBaneActive = tgt.titusXenosBaneActive || tgtActivatedXenosBane,
                impaledTurnsLeft = nextImpaledTurnsLeft
            )
            updatedTargets.add(updatedTgt)
            if (appliedImpaled) {
                floats.add(tgt.pos to ("⚓ IMPALED (-2\" M, -2 ADV/CHG)" to 0xFFFF5A5FL))
            }
            if (earnedSpawnStack) {
                floats.add(tgt.pos to ("🧬 MUTATION $nextSpawnStacks/2 (+1S AP-1)" to 0xFFFF70A6L))
            }
            if (tgtActivatedXenosBane) {
                floats.add(tgt.pos to ("⚔️ XENOS BANE: +1S -1AP (12cm AURA)" to 0xFFFFD166L))
            }

            // Detach leader if bodyguard squad is completely destroyed; inherit Bodyguard passive permanently
            if (updatedTgt.attachedLeaderUid != null && newWounds == 0) {
                val leader = allUnits.firstOrNull { it.uid == updatedTgt.attachedLeaderUid && it.isAlive }
                if (leader != null) {
                    val inherited = (leader.inheritedPassiveIds + updatedTgt.template.id).distinct()
                    val keepsFnp = leader.hasFeelNoPain || updatedTgt.hasFeelNoPain ||
                        feelNoPainTarget(leader, allUnits) != null || updatedTgt.template.feelNoPainTarget != null
                    val detachedLeader = leader.copy(
                        bodyguardUid = null,
                        hasFeelNoPain = keepsFnp,
                        inheritedPassiveIds = inherited,
                        titusXenosBaneActive = leader.titusXenosBaneActive || updatedTgt.titusXenosBaneActive,
                        deathwatchXenosBuffActive = leader.deathwatchXenosBuffActive || updatedTgt.deathwatchXenosBuffActive,
                        titusBlackshieldMeleeStacks = maxOf(leader.titusBlackshieldMeleeStacks, updatedTgt.titusBlackshieldMeleeStacks).coerceIn(0, 5),
                        titusBlackshieldStacksThisTurn = maxOf(leader.titusBlackshieldStacksThisTurn, updatedTgt.titusBlackshieldStacksThisTurn).coerceIn(0, 2),
                        innerCircleMeleeStacks = maxOf(leader.innerCircleMeleeStacks, updatedTgt.innerCircleMeleeStacks).coerceIn(0, 2)
                    )
                    updatedTargets.add(detachedLeader)
                    floats.add(detachedLeader.pos to ("PASSIVE INHERITED • ${leader.template.name.uppercase()} DETACHED" to 0xFFFFD166L))
                }
            }

            val modelsLost = (modelsBefore - updatedTgt.aliveModels).coerceAtLeast(0)
            totalEnemyModelsLost += modelsLost
            if (tgt.faction == com.example.model.Faction.XENOS) {
                totalXenosModelsLost += modelsLost
            }
            totalKills += if (newWounds == 0) 1 else 0
            totalHits += tgtHits
            totalDmg += tgtDmg

            val dutyEternalActive = tgt.template.archetype == UnitArchetype.DREADNOUGHT &&
                tgtPreview.weaponStrength > tgt.template.toughness
            val baseSteps = buildCombatLogSteps(
                hitSkillLabel = if (tgtPreview.isMelee) "WS" else "BS",
                hitRollNeeded = tgtPreview.hitRollNeeded,
                hitDice = hitDice,
                baseHits = baseHits,
                sustainedBonusHits = sustainedBonusHits,
                totalHits = tgtHits,
                hitRerolls = hitRerolls,
                weaponStrength = tgtPreview.weaponStrength,
                targetToughness = tgt.template.toughness,
                woundRollNeeded = tgtPreview.woundRollNeeded,
                woundDice = woundDice,
                woundsSucceeded = tgtWounds,
                woundRerolls = woundRerolls,
                saveRollNeeded = effSaveNeeded,
                usingInvuln = effUsingInvuln,
                weaponAp = tgtPreview.weaponAp,
                coverTag = tgtPreview.coverTag,
                saveDice = saveDice,
                savesSucceeded = tgtSaved,
                saveRerolls = tgtSaveRerolls,
                lethalWounds = lethalWounds,
                twinLinked = isTwinLinked,
                darkPactStep = if (idx == 0) darkPactStep else null,
                hitRerollDetails = hitRerollDetails,
                woundRerollDetails = woundRerollDetails,
                saveRerollDetails = saveRerollDetails,
                fnpTargetNeeded = fnpTargetNeeded,
                fnpDice = fnpDice,
                fnpIgnored = fnpIgnored,
                devastatingWoundsCount = devastatingWoundsCount
            ).let { rawSteps ->
                val withCenturionLd = if (centurionLdStep != null) listOf(centurionLdStep) + rawSteps else rawSteps
                val stepsWithLd = if (idx == 0 && dwLdStep != null) listOf(dwLdStep) + withCenturionLd else withCenturionLd
                stepsWithLd.map { step ->
                    when {
                        step.phaseName == "WOUND" -> {
                            val notes = buildList {
                                if (step.note.isNotBlank()) add(step.note)
                                if (tgtPreview.antiMonsterTriggered) {
                                    add("ANTI-MONSTER ${weaponAntiMonster(effectiveAttacker, mode, tgtPreview.isMelee)}+")
                                }
                                if (tgtPreview.antiVehicleTriggered) {
                                    add("ANTI-VEHICLE ${weaponAntiVehicle(effectiveAttacker, mode, tgtPreview.isMelee)}+")
                                }
                                if (dutyEternalActive) {
                                    add("DUTY ETERNAL (-1 WOUND: S${tgtPreview.weaponStrength} > T${tgt.template.toughness})")
                                }
                            }
                            step.copy(note = notes.joinToString(" • "))
                        }
                        centurionArmorPassed && step.phaseName == "SAVE" -> {
                            val extraNote = "CENTURION ARMOUR (-1 DMG, MIN 1 • 5++)"
                            step.copy(note = if (step.note.isBlank()) extraNote else "${step.note} • $extraNote")
                        }
                        else -> step
                    }
                }
            }
            val steps = buildList {
                addAll(baseSteps)
                if (appliedImpaled) {
                    add(
                        DiceStepDetail(
                            phaseName = "IMPALED",
                            stepLabel = "Impaler Harpoon Hit",
                            targetNeeded = 1,
                            rolled = 1,
                            passed = 1,
                            failed = 0,
                            diceValues = emptyList(),
                            note = "${tgt.template.name} is Impaled until end of next turn (-2\" Move, -2 Advance & Charge rolls)"
                        )
                    )
                }
                if (earnedSpawnStack) {
                    add(
                        DiceStepDetail(
                            phaseName = "MUTATION",
                            stepLabel = "Writhing Mutations (Auto)",
                            targetNeeded = 1,
                            rolled = 1,
                            passed = 1,
                            failed = 0,
                            diceValues = emptyList(),
                            note = "${tgt.template.name} attacked -> Stack $nextSpawnStacks/2 (S${tgt.template.strength + nextSpawnStacks}, AP-${tgt.template.armorPen + nextSpawnStacks})"
                        )
                    )
                }
            }
            val resultSummary = formatCombatResultSummary(
                hits = tgtHits,
                wounds = tgtWounds,
                saved = tgtSaved,
                dmg = tgtDmg,
                modelsLost = modelsLost,
                eliminated = newWounds == 0,
                fnpIgnored = fnpIgnored
            )
            combatLogs.add(
                CombatLogEntry(
                    faction = effectiveAttacker.faction,
                    title = "${effectiveAttacker.template.name.uppercase()} ▸ ${tgt.template.name.uppercase()}",
                    subtitle = "${tgtPreview.weaponName.uppercase()} • ${if (tgtPreview.isMelee) "MELEE" else "RANGED"}",
                    steps = steps,
                    resultSummary = resultSummary,
                    isCounterOrFightFirst = false,
                    isSuccess = tgtDmg > 0 || newWounds == 0
                )
            )

            val tagPrefix = when {
                tgtHits == 0 -> "MISS"
                tgtWounds == 0 -> "NO WOUND"
                tgtDmg == 0 && tgtSaved > 0 -> if (effUsingInvuln) "INVULN SAVED!" else "ARMOR SAVED!"
                tgtDmg == 0 -> "MISS"
                else -> "-${tgtDmg}W"
            }
            val color = when {
                tgtHits == 0 || tgtWounds == 0 -> 0xFF9AA3B2L
                tgtDmg == 0 && tgtSaved > 0 -> 0xFF4CC9F0L
                else -> 0xFFFF4D58L
            }
            floats.add(tgt.pos to (tagPrefix to color))
            if (dutyEternalActive && tgtHits > 0) {
                floats.add(tgt.pos to ("🛡 DUTY ETERNAL (-1 WOUND)" to 0xFF4CC9F0L))
            }
            if (tgtPreview.cleaveBonus > 0) {
                floats.add(effectiveAttacker.pos to ("⚔️ CLEAVE +${tgtPreview.cleaveBonus}A" to 0xFF4CC9F0L))
            }
            if (lethalWounds > 0) {
                floats.add(tgt.pos to ("☠️ LETHAL x$lethalWounds!" to 0xFFFF9E2CL))
            }
            if (devastatingWoundsCount > 0) {
                floats.add(tgt.pos to ("💥 DEV WOUNDS x$devastatingWoundsCount!" to 0xFFFF7B00L))
            }
            if (sustainedBonusHits > 0) {
                floats.add(tgt.pos to ("SUSTAINED +$sustainedBonusHits HITS!" to 0xFFFFD166L))
            }
            if (shouldMark) {
                floats.add(tgt.pos to ("◎ MARKED (+1 HIT)" to 0xFFFFB703L))
            }
            if (tgtDmg > 0 && tgtSaved > 0) {
                val saveTag = if (effUsingInvuln) "${tgtSaved}x INV SAVED" else "${tgtSaved}x SAVED"
                floats.add(tgt.pos to (saveTag to 0xFF4CC9F0L))
            }
            if (modelsLost > 0 && newWounds > 0) {
                floats.add(tgt.pos to ("-$modelsLost MODEL" to 0xFFFF8866L))
            } else if (newWounds == 0) {
                floats.add(tgt.pos to ("ELIMINATED!" to 0xFFFF384AL))
            }
        }

        val isMelee = preview.isMelee
        val isExtraMelee = mode == WeaponMode.EXTRA_MELEE

        val newSkillCd = if (mode == WeaponMode.SKILL) effectiveAttacker.template.skillCooldown else effectiveAttacker.skillCooldownLeft
        val newPistolCd = if (mode == WeaponMode.PISTOL) effectiveAttacker.template.pistolCooldown else effectiveAttacker.pistolCooldownLeft
        val newBuffTurns = if (mode == WeaponMode.SKILL &&
            effectiveAttacker.template.archetype == UnitArchetype.CAPTAIN
        ) 2 else effectiveAttacker.buffTurnsLeft

        val earnedBrutalisStack = effectiveAttacker.template.archetype == UnitArchetype.BRUTALIS_DREADNOUGHT &&
            isMelee &&
            effectiveAttacker.brutalisChargeBuffActive &&
            totalEnemyModelsLost > 0 &&
            !effectiveAttacker.brutalisStackEarnedThisTurn &&
            effectiveAttacker.brutalisAttackStacks < 4

        val nextBrutalisStacks = if (earnedBrutalisStack) {
            (effectiveAttacker.brutalisAttackStacks + 1).coerceAtMost(4)
        } else effectiveAttacker.brutalisAttackStacks
        val nextBrutalisStackEarnedThisTurn = effectiveAttacker.brutalisStackEarnedThisTurn || earnedBrutalisStack

        if (earnedBrutalisStack) {
            floats.add(effectiveAttacker.pos to ("⚔️ BRUTALIS STACK $nextBrutalisStacks/4 (+1A)" to 0xFFFFD166L))
        }

        val newBuffLabel = when {
            earnedBrutalisStack -> "BRUTALIS +2S +1AP • STK $nextBrutalisStacks/4"
            newBuffTurns > effectiveAttacker.buffTurnsLeft -> effectiveAttacker.template.skillName
            else -> effectiveAttacker.activeBuffLabel
        }

        val canFireAll = effectiveAttacker.canFireAllRanged
        val firedMain = effectiveAttacker.hasFiredMain || (mode == WeaponMode.MAIN && !isMelee)
        val firedPistol = effectiveAttacker.hasFiredPistol || mode == WeaponMode.PISTOL
        val firedAux = effectiveAttacker.hasFiredAux || mode == WeaponMode.AUX_RANGED
        val firedAux2 = effectiveAttacker.hasFiredAux2 || mode == WeaponMode.AUX_RANGED_2
        val allGunsFired = (!effectiveAttacker.template.isRangedMain || firedMain) &&
            (!effectiveAttacker.template.hasPistol || firedPistol) &&
            (!effectiveAttacker.template.hasAuxRanged || firedAux) &&
            (effectiveAttacker.template.auxRangedProfile2 == null || firedAux2)
        val nextHasShot = if (isMelee) {
            effectiveAttacker.hasShot
        } else if (canFireAll) {
            allGunsFired
        } else {
            true
        }

        val curTitusStacks = maxOf(
            effectiveAttacker.titusBlackshieldMeleeStacks,
            (partnerUnitUpdated ?: effectivePartner)?.titusBlackshieldMeleeStacks ?: 0
        ).coerceIn(0, 5)
        val curTitusThisTurn = maxOf(
            effectiveAttacker.titusBlackshieldStacksThisTurn,
            (partnerUnitUpdated ?: effectivePartner)?.titusBlackshieldStacksThisTurn ?: 0
        ).coerceIn(0, 2)
        val gainedTitusStacks = if (
            totalXenosModelsLost > 0 &&
            hasEffectivePassive(effectiveAttacker, "titus_blackshield", allUnits)
        ) {
            minOf(
                totalXenosModelsLost,
                (2 - curTitusThisTurn).coerceAtLeast(0),
                (5 - curTitusStacks).coerceAtLeast(0)
            )
        } else 0
        val nextTitusStacks = (curTitusStacks + gainedTitusStacks).coerceIn(0, 5)
        val nextTitusThisTurn = (curTitusThisTurn + gainedTitusStacks).coerceIn(0, 2)

        if (gainedTitusStacks > 0) {
            floats.add(effectiveAttacker.pos to ("⚔️ XENOS SLAYER +${gainedTitusStacks}A ($nextTitusStacks/5 MELEE)" to 0xFFFFD166L))
        }

        val curIcStacks = maxOf(
            effectiveAttacker.innerCircleMeleeStacks,
            (partnerUnitUpdated ?: effectivePartner)?.innerCircleMeleeStacks ?: 0
        ).coerceIn(0, 2)
        val gainedIcStacks = if (
            totalEnemyModelsLost > 0 &&
            hasEffectivePassive(effectiveAttacker, "inner_circle_companion", allUnits) &&
            curIcStacks < 2
        ) 1 else 0
        val nextIcStacks = (curIcStacks + gainedIcStacks).coerceIn(0, 2)
        if (gainedIcStacks > 0) {
            floats.add(effectiveAttacker.pos to ("⚔️ INNER CIRCLE +${gainedIcStacks}A ($nextIcStacks/2 MELEE)" to 0xFFFFD166L))
        }

        if (weaponHazardous(effectiveAttacker, mode, isMelee) && effectiveAttacker.isAlive) {
            val hazDiceCount = hazardousWeaponCount(effectiveAttacker, mode)
            val hazDice = ArrayList<Int>(hazDiceCount)
            var hazFailures = 0
            repeat(hazDiceCount) {
                val roll = rng.nextInt(1, 7)
                hazDice.add(roll)
                if (roll == 1) hazFailures++
            }
            val atkFnpTarget = feelNoPainTarget(effectiveAttacker, allUnits)
            var hazRunningWounds = effectiveAttacker.totalWounds
            var hazAppliedMw = 0
            var hazFnpIgnored = 0
            if (hazFailures > 0) {
                repeat(hazFailures * 3) {
                    if (hazRunningWounds > 0) {
                        val applied = allocateWoundDamage(hazRunningWounds, effectiveAttacker.template.woundsPerModel, 1)
                        val finalApp = if (atkFnpTarget != null && applied > 0) {
                            val fnpRoll = rng.nextInt(1, 7)
                            if (fnpRoll >= atkFnpTarget) {
                                hazFnpIgnored++
                                0
                            } else applied
                        } else applied
                        hazRunningWounds = (hazRunningWounds - finalApp).coerceAtLeast(0)
                        hazAppliedMw += finalApp
                    }
                }
                effectiveAttacker = effectiveAttacker.copy(totalWounds = hazRunningWounds)
            }
            val hazStep = DiceStepDetail(
                phaseName = "HAZARDOUS",
                stepLabel = "Hazardous Test (${hazDiceCount}x 1D6 • Roll 1 = 3 MW)",
                targetNeeded = 2,
                rolled = hazDiceCount,
                passed = hazDiceCount - hazFailures,
                failed = hazFailures,
                diceValues = hazDice,
                note = when {
                    hazFailures == 0 -> "PASSED ($hazDiceCount/$hazDiceCount SAFE • 0 MW)"
                    atkFnpTarget != null && hazFnpIgnored > 0 ->
                        "FAILED ($hazFailures x 1 → ${hazFailures * 3} MW • FNP ${atkFnpTarget}+ IGNORED $hazFnpIgnored → -${hazAppliedMw}W)"
                    else -> "FAILED ($hazFailures x 1 → -${hazAppliedMw} MW TO SELF!)"
                }
            )
            if (combatLogs.isNotEmpty()) {
                val firstLog = combatLogs[0]
                combatLogs[0] = firstLog.copy(
                    steps = firstLog.steps + hazStep,
                    resultSummary = if (hazAppliedMw > 0) {
                        "${firstLog.resultSummary} • ☢️ HAZ -${hazAppliedMw}W"
                    } else firstLog.resultSummary
                )
            }
            when {
                !effectiveAttacker.isAlive ->
                    floats.add(effectiveAttacker.pos to ("☢️ HAZARDOUS -${hazAppliedMw}W (DESTROYED!)" to 0xFFFF384AL))
                hazAppliedMw > 0 ->
                    floats.add(effectiveAttacker.pos to ("☢️ HAZARDOUS -${hazAppliedMw}W!" to 0xFFFF4D58L))
                hazFailures > 0 ->
                    floats.add(effectiveAttacker.pos to ("☢️ HAZARDOUS FNP SAVED!" to 0xFF4CC9F0L))
                else ->
                    floats.add(effectiveAttacker.pos to ("☢️ HAZARDOUS SAFE" to 0xFF51CF66L))
            }
        }

        val nextFacingDeg = angleDegToward(effectiveAttacker.worldX, effectiveAttacker.worldY, primaryTarget.worldX, primaryTarget.worldY)
        val preSyncAttacker = effectiveAttacker.copy(
            facing = nearestFacingFromDeg(nextFacingDeg),
            facingDeg = nextFacingDeg,
            hasShot = nextHasShot,
            hasFiredMain = firedMain,
            hasFiredPistol = firedPistol,
            hasFiredAux = firedAux,
            hasFiredAux2 = firedAux2,
            hasFought = effectiveAttacker.hasFought || (isMelee && !isExtraMelee),
            hasUsedExtraMelee = effectiveAttacker.hasUsedExtraMelee || isExtraMelee,
            skillCooldownLeft = newSkillCd,
            pistolCooldownLeft = newPistolCd,
            buffTurnsLeft = newBuffTurns,
            activeBuffLabel = newBuffLabel,
            kills = effectiveAttacker.kills + totalKills,
            damageDealt = effectiveAttacker.damageDealt + totalDmg,
            brutalisAttackStacks = nextBrutalisStacks,
            brutalisStackEarnedThisTurn = nextBrutalisStackEarnedThisTurn,
            titusBlackshieldMeleeStacks = nextTitusStacks,
            titusBlackshieldStacksThisTurn = nextTitusThisTurn,
            innerCircleMeleeStacks = nextIcStacks
        )
        val rawPartner = partnerUnitUpdated ?: effectivePartner
        val (updatedAttacker, syncedPartner) = if (rawPartner != null) {
            syncPartnerSharedState(
                preSyncAttacker,
                rawPartner.copy(
                    titusBlackshieldMeleeStacks = nextTitusStacks,
                    titusBlackshieldStacksThisTurn = nextTitusThisTurn,
                    innerCircleMeleeStacks = nextIcStacks,
                    bodyguardUid = if (preSyncAttacker.isAlive) rawPartner.bodyguardUid else null
                )
            )
        } else {
            preSyncAttacker to null
        }

        val finalPartner = syncedPartner?.takeIf { partnerUnitUpdated != null || it != initialPartner }
        if (finalPartner != null && updatedTargets.none { it.uid == finalPartner.uid }) {
            updatedTargets.add(finalPartner)
        }

        return CombatOutcome(
            updatedAttacker = updatedAttacker,
            updatedTargets = updatedTargets,
            hits = totalHits,
            totalDamageDealt = totalDmg,
            killsCount = totalKills,
            floatingTexts = floats,
            isCritOrFlank = anyFlank,
            isMelee = isMelee,
            logEntries = combatLogs
        )
    }

    fun resolveMeleeCounterAttack(
        counterAttacker: BattleUnit,
        target: BattleUnit,
        map: Array<Array<TerrainType>>,
        rng: Random = Random.Default,
        allUnits: List<BattleUnit> = emptyList()
    ): CounterAttackOutcome? {
        if (!counterAttacker.isAlive || counterAttacker.aliveModels <= 0) return null
        if (!target.isAlive || target.aliveModels <= 0 || target.isCloaked) return null
        if (counterAttacker.isAllyOf(target) || isAttachedPartner(counterAttacker, target) || counterAttacker.uid == target.uid) return null
        val allCtx = if (allUnits.isEmpty()) listOf(counterAttacker, target) else allUnits
        if (!isWithinMeleeReach(counterAttacker, target, allCtx)) return null
        val actualTarget = if (target.bodyguardUid != null) {
            allCtx.firstOrNull { it.uid == target.bodyguardUid && it.isAlive } ?: target
        } else target
        if (counterAttacker.isAllyOf(actualTarget) || isAttachedPartner(counterAttacker, actualTarget) || counterAttacker.uid == actualTarget.uid) return null

        val counterPartner = partnerOf(counterAttacker, allCtx)
        val counterActivatedBane = actualTarget.faction == com.example.model.Faction.XENOS &&
            hasEffectivePassive(counterAttacker, "titus_blackshield", allCtx) &&
            !counterAttacker.titusXenosBaneActive &&
            counterPartner?.titusXenosBaneActive != true
        val effectiveCounterAttacker = if (counterActivatedBane) {
            counterAttacker.copy(titusXenosBaneActive = true, titusBlackshieldAuraActive = true)
        } else counterAttacker

        val isRangedMain = effectiveCounterAttacker.template.isRangedMain
        val ws = when {
            (effectiveCounterAttacker.isChaosLord || effectiveCounterAttacker.isInnerCircleCompanion) && effectiveCounterAttacker.chaosLordMeleeChoice == 1 && effectiveCounterAttacker.template.auxMeleeProfile != null ->
                (effectiveCounterAttacker.template.auxMeleeProfile.skill - effectiveCounterAttacker.effectiveHitBonus).coerceIn(2, 6)
            isRangedMain -> effectiveCounterAttacker.effectiveMeleeWeaponSkill
            else -> effectiveCounterAttacker.effectiveWeaponSkill
        }
        val s = weaponStrength(effectiveCounterAttacker, WeaponMode.MAIN, isMeleeOverride = true, actualTarget, allCtx)
        val ap = weaponAp(effectiveCounterAttacker, WeaponMode.MAIN, isMeleeOverride = true, actualTarget, allCtx)
        val rawD = damagePerUnsavedWound(effectiveCounterAttacker, actualTarget, WeaponMode.MAIN, isMeleeOverride = true, allUnits = allCtx)
        val floats = ArrayList<Pair<GridPos, Pair<String, Long>>>(8)
        val hasCenturionArmour = hasEffectivePassive(actualTarget, "devastator_centurion", allCtx)
        var centurionCounterLdStep: DiceStepDetail? = null
        var centurionCounterPassed = false
        if (hasCenturionArmour) {
            val ld1 = rng.nextInt(1, 7)
            val ld2 = rng.nextInt(1, 7)
            val ldSum = ld1 + ld2
            val ldTarget = actualTarget.template.leadership
            val ldPassed = ldSum >= ldTarget
            centurionCounterPassed = ldPassed
            centurionCounterLdStep = DiceStepDetail(
                phaseName = "LEADERSHIP",
                stepLabel = "Centurion Armour Protocol (2D6 vs LD $ldTarget+)",
                targetNeeded = ldTarget,
                rolled = 2,
                passed = if (ldPassed) 2 else 0,
                failed = if (ldPassed) 0 else 2,
                diceValues = listOf(ld1, ld2),
                note = if (ldPassed) "PASSED (2D6=$ldSum vs Ld $ldTarget+): -1 Damage (min 1) & 5++ Invuln Save!"
                else "FAILED (2D6=$ldSum vs Ld $ldTarget+): Centurion Armour passive missed."
            )
            floats.add(
                actualTarget.pos to (
                    if (ldPassed) ("🛡 LD $ldSum/${ldTarget}+: -1D & 5++" to 0xFF4CC9F0L)
                    else ("LD $ldSum/${ldTarget}+ FAIL" to 0xFF9AA3B2L)
                )
            )
        }
        val d = if (centurionCounterPassed) (rawD - 1).coerceAtLeast(1) else rawD
        val sustainedX = weaponSustainedHits(effectiveCounterAttacker, WeaponMode.MAIN, isMelee = true, actualTarget, allCtx)
        val isTwinLinked = weaponTwinLinked(effectiveCounterAttacker, WeaponMode.MAIN, isMelee = true)

        var counterHitNeeded = ws
        if (hasEffectivePassive(effectiveCounterAttacker, "inner_circle_companion", allCtx) &&
            isCharacterOrHeroUnit(actualTarget, allCtx)
        ) {
            counterHitNeeded -= 1
        }
        if (hasEffectivePassive(actualTarget, "inner_circle_companion", allCtx)) {
            counterHitNeeded += 1
        }
        val hitRollNeeded = counterHitNeeded.coerceIn(2, 6)
        val woundRollNeeded = computeWoundRollNeeded(effectiveCounterAttacker, actualTarget, WeaponMode.MAIN, CoverTag.OPEN, isMeleeOverride = true, allCtx)
        val (saveRollNeeded, usingInvuln) = computeEffectiveSave(
            actualTarget,
            ap,
            CoverTag.OPEN,
            allCtx,
            invulnOverride = if (centurionCounterPassed) 5 else null
        )

        val attacks = attacksCount(effectiveCounterAttacker, WeaponMode.MAIN, isMelee = true, defender = actualTarget, allUnits = allCtx)

        var baseHits = 0
        var tgtHits = 0
        var sustainedBonusHits = 0
        var lethalWounds = 0
        var hitRerolls = 0
        var tgtWounds = 0
        var woundRerolls = 0
        var tgtSaved = 0
        var saveRerolls = 0
        var tgtDmg = 0
        var runningWounds = actualTarget.totalWounds
        val hitDice = ArrayList<Int>(attacks)
        val woundDice = ArrayList<Int>(attacks)
        val saveDice = ArrayList<Int>(attacks)
        val hitRerollDetails = ArrayList<DiceRerollDetail>()
        val woundRerollDetails = ArrayList<DiceRerollDetail>()
        val saveRerollDetails = ArrayList<DiceRerollDetail>()
        val fnpDice = ArrayList<Int>()
        var fnpIgnored = 0
        if (counterActivatedBane) {
            floats.add(counterAttacker.pos to ("⚔️ XENOS BANE: +1S -1AP (12cm AURA)" to 0xFFFFD166L))
        }

        val rerollCounterHitOnes = effectiveCounterAttacker.template.archetype == UnitArchetype.GENESTEALER ||
            unitHasBladeguardReroll(effectiveCounterAttacker, allCtx)
        val rerollCounterWoundOnes = effectiveCounterAttacker.template.archetype == UnitArchetype.GENESTEALER ||
            (hasEffectivePassive(effectiveCounterAttacker, "legionaries", allCtx) && effectiveLegionaryWoundReroll(effectiveCounterAttacker, allCtx))
        val rerollTargetSaveOnes = unitHasBladeguardReroll(actualTarget, allCtx)
        val fnpTargetNeeded = feelNoPainTarget(actualTarget, allCtx, effectiveCounterAttacker)

        val hasCounterDevWounds = weaponDevastatingWounds(effectiveCounterAttacker, WeaponMode.MAIN, allUnits = allCtx)
        val hasCounterLethalHits = weaponLethalHits(effectiveCounterAttacker, WeaponMode.MAIN, isMelee = true)

        repeat(attacks) {
            var hitRoll = rng.nextInt(1, 7)
            if (rerollCounterHitOnes && hitRoll == 1) {
                val origHit = hitRoll
                hitRerolls++
                hitRoll = rng.nextInt(1, 7)
                hitRerollDetails.add(
                    DiceRerollDetail(
                        dieIndex = hitDice.size,
                        originalValue = origHit,
                        newValue = hitRoll,
                        passed = hitRoll > 1 && hitRoll >= hitRollNeeded
                    )
                )
            }
            hitDice.add(hitRoll)
            if (hitRoll > 1 && hitRoll >= hitRollNeeded) {
                baseHits++
                val isLethalHit = hasCounterLethalHits && hitRoll == 6
                val extraHits = if (hitRoll == 6 && sustainedX > 0) sustainedX else 0
                sustainedBonusHits += extraHits
                val hitsFromAttack = 1 + extraHits
                tgtHits += hitsFromAttack
                repeat(hitsFromAttack) { hitIdx ->
                    val autoWound = isLethalHit && hitIdx == 0
                    var isCritDevastating = false
                    val woundOk = if (autoWound) {
                        lethalWounds++
                        true
                    } else {
                        var woundRoll = rng.nextInt(1, 7)
                        val firstSucceeded = woundRoll > 1 && woundRoll >= woundRollNeeded
                        if (!firstSucceeded && (isTwinLinked || (rerollCounterWoundOnes && woundRoll == 1))) {
                            val origWound = woundRoll
                            woundRerolls++
                            woundRoll = rng.nextInt(1, 7)
                            woundRerollDetails.add(
                                DiceRerollDetail(
                                    dieIndex = woundDice.size,
                                    originalValue = origWound,
                                    newValue = woundRoll,
                                    passed = woundRoll > 1 && woundRoll >= woundRollNeeded
                                )
                            )
                        }
                        woundDice.add(woundRoll)
                        val rolledOk = woundRoll > 1 && woundRoll >= woundRollNeeded
                        if (rolledOk && hasCounterDevWounds && woundRoll == 6) {
                            isCritDevastating = true
                        }
                        rolledOk
                    }
                    if (woundOk) {
                        tgtWounds++
                        val isSaved = if (isCritDevastating) {
                            false
                        } else if (saveRollNeeded <= 6) {
                            var saveRoll = rng.nextInt(1, 7)
                            if (rerollTargetSaveOnes && saveRoll == 1) {
                                val origSave = saveRoll
                                saveRerolls++
                                saveRoll = rng.nextInt(1, 7)
                                saveRerollDetails.add(
                                    DiceRerollDetail(
                                        dieIndex = saveDice.size,
                                        originalValue = origSave,
                                        newValue = saveRoll,
                                        passed = saveRoll > 1 && saveRoll >= saveRollNeeded
                                    )
                                )
                            }
                            saveDice.add(saveRoll)
                            saveRoll > 1 && saveRoll >= saveRollNeeded
                        } else {
                            false
                        }
                        if (isSaved) {
                            tgtSaved++
                        } else if (runningWounds > 0) {
                            val applied = allocateWoundDamage(runningWounds, actualTarget.template.woundsPerModel, d)
                            val finalApplied = if (fnpTargetNeeded != null && applied > 0) {
                                var ignoredThis = 0
                                repeat(applied) {
                                    val fnpRoll = rng.nextInt(1, 7)
                                    fnpDice.add(fnpRoll)
                                    if (fnpRoll >= fnpTargetNeeded) {
                                        ignoredThis++
                                        fnpIgnored++
                                    }
                                }
                                (applied - ignoredThis).coerceAtLeast(0)
                            } else applied
                            runningWounds -= finalApplied
                            tgtDmg += finalApplied
                        }
                    }
                }
            }
        }

        // Honour of Ultramar in melee counter-attack
        val isTitusDyingInCounter = actualTarget.hasHonourOfUltramar && runningWounds <= 0 && !actualTarget.hasFought
        var houSurvived = false
        if (isTitusDyingInCounter) {
            val houRoll = rng.nextInt(1, 7)
            if (houRoll >= 2) {
                runningWounds = 1
                houSurvived = true
                floats.add(actualTarget.pos to ("HONOUR OF ULTRAMAR ($houRoll): TITUS STANDS!" to 0xFFFFD166L))
            }
        }

        val modelsBefore = actualTarget.aliveModels
        val newWounds = runningWounds.coerceAtLeast(0)
        val earnedSpawnStack = actualTarget.template.archetype == UnitArchetype.CHAOS_SPAWN &&
            newWounds > 0 &&
            !actualTarget.chaosSpawnStackEarnedThisTurn &&
            actualTarget.chaosSpawnBuffStacks < 2
        val nextSpawnStacks = if (earnedSpawnStack) {
            (actualTarget.chaosSpawnBuffStacks + 1).coerceAtMost(2)
        } else actualTarget.chaosSpawnBuffStacks
        val nextSpawnEarnedThisTurn = actualTarget.chaosSpawnStackEarnedThisTurn || earnedSpawnStack
        val nextSpawnBuffLabel = if (earnedSpawnStack) {
            "MUTATION +${nextSpawnStacks}S AP-${actualTarget.template.armorPen + nextSpawnStacks} ($nextSpawnStacks/2)"
        } else actualTarget.activeBuffLabel

        val tgtActivatedBane = newWounds > 0 &&
            effectiveCounterAttacker.faction == com.example.model.Faction.XENOS &&
            hasEffectivePassive(actualTarget, "titus_blackshield", allCtx) &&
            !actualTarget.titusXenosBaneActive
        val updatedTarget = actualTarget.copy(
            totalWounds = newWounds,
            markedByTeam = if (newWounds > 0) actualTarget.markedByTeam else null,
            honourOfUltramarPendingRemoval = actualTarget.honourOfUltramarPendingRemoval || houSurvived,
            chaosSpawnBuffStacks = nextSpawnStacks,
            chaosSpawnStackEarnedThisTurn = nextSpawnEarnedThisTurn,
            activeBuffLabel = nextSpawnBuffLabel,
            titusXenosBaneActive = actualTarget.titusXenosBaneActive || tgtActivatedBane
        )
        if (earnedSpawnStack) {
            floats.add(actualTarget.pos to ("🧬 MUTATION $nextSpawnStacks/2 (+1S AP-1)" to 0xFFFF70A6L))
        }
        if (tgtActivatedBane) {
            floats.add(actualTarget.pos to ("⚔️ XENOS BANE: +1S -1AP (12cm AURA)" to 0xFFFFD166L))
        }
        val extraUpdates = mutableListOf<BattleUnit>()
        if (updatedTarget.attachedLeaderUid != null && newWounds == 0) {
            val leader = allCtx.firstOrNull { it.uid == updatedTarget.attachedLeaderUid && it.isAlive }
            if (leader != null) {
                val inherited = (leader.inheritedPassiveIds + updatedTarget.template.id).distinct()
                val keepsFnp = leader.hasFeelNoPain || updatedTarget.hasFeelNoPain ||
                    feelNoPainTarget(leader, allCtx) != null || updatedTarget.template.feelNoPainTarget != null
                val detachedLeader = leader.copy(
                    bodyguardUid = null,
                    hasFeelNoPain = keepsFnp,
                    inheritedPassiveIds = inherited,
                    titusXenosBaneActive = leader.titusXenosBaneActive || updatedTarget.titusXenosBaneActive,
                    deathwatchXenosBuffActive = leader.deathwatchXenosBuffActive || updatedTarget.deathwatchXenosBuffActive,
                    titusBlackshieldMeleeStacks = maxOf(leader.titusBlackshieldMeleeStacks, updatedTarget.titusBlackshieldMeleeStacks).coerceIn(0, 5),
                    titusBlackshieldStacksThisTurn = maxOf(leader.titusBlackshieldStacksThisTurn, updatedTarget.titusBlackshieldStacksThisTurn).coerceIn(0, 2),
                    innerCircleMeleeStacks = maxOf(leader.innerCircleMeleeStacks, updatedTarget.innerCircleMeleeStacks).coerceIn(0, 2)
                )
                extraUpdates.add(detachedLeader)
                floats.add(detachedLeader.pos to ("PASSIVE INHERITED • ${leader.template.name.uppercase()} DETACHED" to 0xFFFFD166L))
            }
        }
        val modelsLost = (modelsBefore - updatedTarget.aliveModels).coerceAtLeast(0)

        val weaponName = weaponDisplayName(effectiveCounterAttacker, WeaponMode.MAIN, isMelee = true, allCtx, actualTarget)
        val rawSteps = buildCombatLogSteps(
            hitSkillLabel = "WS",
            hitRollNeeded = hitRollNeeded,
            hitDice = hitDice,
            baseHits = baseHits,
            sustainedBonusHits = sustainedBonusHits,
            totalHits = tgtHits,
            hitRerolls = hitRerolls,
            weaponStrength = s,
            targetToughness = actualTarget.template.toughness,
            woundRollNeeded = woundRollNeeded,
            woundDice = woundDice,
            woundsSucceeded = tgtWounds,
            woundRerolls = woundRerolls,
            saveRollNeeded = saveRollNeeded,
            usingInvuln = usingInvuln,
            weaponAp = ap,
            coverTag = CoverTag.OPEN,
            saveDice = saveDice,
            savesSucceeded = tgtSaved,
            saveRerolls = saveRerolls,
            lethalWounds = lethalWounds,
            twinLinked = isTwinLinked,
            hitRerollDetails = hitRerollDetails,
            woundRerollDetails = woundRerollDetails,
            saveRerollDetails = saveRerollDetails,
            fnpTargetNeeded = fnpTargetNeeded,
            fnpDice = fnpDice,
            fnpIgnored = fnpIgnored
        )
        val baseSteps = (if (centurionCounterLdStep != null) listOf(centurionCounterLdStep) + rawSteps else rawSteps).let { list ->
            if (!centurionCounterPassed) list else list.map { step ->
                if (step.phaseName == "SAVE") {
                    val extraNote = "CENTURION ARMOUR (-1 DMG, MIN 1 • 5++)"
                    step.copy(note = if (step.note.isBlank()) extraNote else "${step.note} • $extraNote")
                } else step
            }
        }
        val steps = if (earnedSpawnStack) {
            baseSteps + DiceStepDetail(
                phaseName = "MUTATION",
                stepLabel = "Writhing Mutations (Auto)",
                targetNeeded = 1,
                rolled = 1,
                passed = 1,
                failed = 0,
                diceValues = emptyList(),
                note = "${actualTarget.template.name} attacked -> Stack $nextSpawnStacks/2 (S${actualTarget.template.strength + nextSpawnStacks}, AP-${actualTarget.template.armorPen + nextSpawnStacks})"
            )
        } else baseSteps
        val counterLog = CombatLogEntry(
            faction = effectiveCounterAttacker.faction,
            title = "${effectiveCounterAttacker.template.name.uppercase()} ▸ ${actualTarget.template.name.uppercase()}",
            subtitle = "⚔️ COUNTER-ATTACK • ${weaponName.uppercase()}",
            steps = steps,
            resultSummary = formatCombatResultSummary(
                hits = tgtHits,
                wounds = tgtWounds,
                saved = tgtSaved,
                dmg = tgtDmg,
                modelsLost = modelsLost,
                eliminated = newWounds == 0,
                fnpIgnored = fnpIgnored
            ),
            isCounterOrFightFirst = true,
            isSuccess = tgtDmg > 0 || newWounds == 0
        )

        val tag = when {
            tgtHits == 0 -> "COUNTER MISS"
            tgtWounds == 0 -> "COUNTER NO WOUND"
            tgtDmg == 0 && tgtSaved > 0 -> if (usingInvuln) "COUNTER INV SAVED" else "COUNTER SAVED"
            tgtDmg == 0 -> "COUNTER MISS"
            else -> "⚔️ COUNTER -${tgtDmg}W"
        }
        val col = when {
            tgtHits == 0 || tgtWounds == 0 -> 0xFF9AA3B2L
            tgtDmg == 0 && tgtSaved > 0 -> 0xFF4CC9F0L
            else -> 0xFFFF8866L
        }
        floats.add(actualTarget.pos to (tag to col))
        if (sustainedBonusHits > 0) {
            floats.add(actualTarget.pos to ("SUSTAINED +$sustainedBonusHits HITS!" to 0xFFFFD166L))
        }
        if (lethalWounds > 0) {
            floats.add(actualTarget.pos to ("☠️ LETHAL x$lethalWounds!" to 0xFFFF9E2CL))
        }
        if (modelsLost > 0 && newWounds > 0) {
            floats.add(actualTarget.pos to ("-$modelsLost MODEL" to 0xFFFF4D58L))
        } else if (newWounds == 0) {
            floats.add(actualTarget.pos to ("ELIMINATED!" to 0xFFFF384AL))
        }

        val curCounterStacks = maxOf(
            effectiveCounterAttacker.titusBlackshieldMeleeStacks,
            counterPartner?.titusBlackshieldMeleeStacks ?: 0
        ).coerceIn(0, 5)
        val curCounterTurnStacks = maxOf(
            effectiveCounterAttacker.titusBlackshieldStacksThisTurn,
            counterPartner?.titusBlackshieldStacksThisTurn ?: 0
        ).coerceIn(0, 2)
        val counterGainedTitus = if (
            modelsLost > 0 &&
            actualTarget.faction == com.example.model.Faction.XENOS &&
            hasEffectivePassive(effectiveCounterAttacker, "titus_blackshield", allCtx)
        ) {
            minOf(modelsLost, (2 - curCounterTurnStacks).coerceAtLeast(0), (5 - curCounterStacks).coerceAtLeast(0))
        } else 0
        val nextCounterStacks = (curCounterStacks + counterGainedTitus).coerceIn(0, 5)
        val nextCounterTurnStacks = (curCounterTurnStacks + counterGainedTitus).coerceIn(0, 2)
        if (counterGainedTitus > 0) {
            floats.add(effectiveCounterAttacker.pos to ("⚔️ XENOS SLAYER +${counterGainedTitus}A ($nextCounterStacks/5 MELEE)" to 0xFFFFD166L))
        }

        val curCounterIcStacks = maxOf(
            effectiveCounterAttacker.innerCircleMeleeStacks,
            counterPartner?.innerCircleMeleeStacks ?: 0
        ).coerceIn(0, 2)
        val counterGainedIc = if (
            modelsLost > 0 &&
            hasEffectivePassive(effectiveCounterAttacker, "inner_circle_companion", allCtx) &&
            curCounterIcStacks < 2
        ) 1 else 0
        val nextCounterIcStacks = (curCounterIcStacks + counterGainedIc).coerceIn(0, 2)
        if (counterGainedIc > 0) {
            floats.add(effectiveCounterAttacker.pos to ("⚔️ INNER CIRCLE +${counterGainedIc}A ($nextCounterIcStacks/2 MELEE)" to 0xFFFFD166L))
        }

        val preCounterSync = effectiveCounterAttacker.copy(
            kills = effectiveCounterAttacker.kills + (if (newWounds == 0) 1 else 0),
            damageDealt = effectiveCounterAttacker.damageDealt + tgtDmg,
            titusBlackshieldMeleeStacks = nextCounterStacks,
            titusBlackshieldStacksThisTurn = nextCounterTurnStacks,
            innerCircleMeleeStacks = nextCounterIcStacks
        )
        val (updatedCounterAttacker, syncedCounterPartner) = if (counterPartner != null) {
            syncPartnerSharedState(
                preCounterSync,
                counterPartner.copy(
                    titusBlackshieldMeleeStacks = nextCounterStacks,
                    titusBlackshieldStacksThisTurn = nextCounterTurnStacks,
                    innerCircleMeleeStacks = nextCounterIcStacks
                )
            )
        } else {
            preCounterSync to null
        }
        if (syncedCounterPartner != null && syncedCounterPartner != counterPartner && extraUpdates.none { it.uid == syncedCounterPartner.uid }) {
            extraUpdates.add(syncedCounterPartner)
        }

        return CounterAttackOutcome(
            updatedDefender = updatedCounterAttacker,
            updatedAttacker = updatedTarget,
            hits = tgtHits,
            totalDamageDealt = tgtDmg,
            modelsLost = modelsLost,
            floatingTexts = floats,
            logEntry = counterLog,
            extraUpdatedUnits = extraUpdates
        )
    }

    private fun buildCombatLogSteps(
        hitSkillLabel: String,
        hitRollNeeded: Int,
        hitDice: List<Int>,
        baseHits: Int,
        sustainedBonusHits: Int,
        totalHits: Int,
        hitRerolls: Int,
        weaponStrength: Int,
        targetToughness: Int,
        woundRollNeeded: Int,
        woundDice: List<Int>,
        woundsSucceeded: Int,
        woundRerolls: Int,
        saveRollNeeded: Int,
        usingInvuln: Boolean,
        weaponAp: Int,
        coverTag: CoverTag,
        saveDice: List<Int>,
        savesSucceeded: Int,
        saveRerolls: Int = 0,
        lethalWounds: Int = 0,
        twinLinked: Boolean = false,
        darkPactStep: DiceStepDetail? = null,
        hitRerollDetails: List<DiceRerollDetail> = emptyList(),
        woundRerollDetails: List<DiceRerollDetail> = emptyList(),
        saveRerollDetails: List<DiceRerollDetail> = emptyList(),
        fnpTargetNeeded: Int? = null,
        fnpDice: List<Int> = emptyList(),
        fnpIgnored: Int = 0,
        devastatingWoundsCount: Int = 0
    ): List<DiceStepDetail> {
        val steps = ArrayList<DiceStepDetail>(5)
        if (darkPactStep != null) {
            steps.add(darkPactStep)
        }
        val hitNote = buildList {
            if (lethalWounds > 0) add("LETHAL HITS (${lethalWounds}x AUTO-WOUND)")
            if (sustainedBonusHits > 0) add("SUSTAINED +$sustainedBonusHits → $totalHits HITS")
            if (hitRerolls > 0) {
                val rrPass = hitRerollDetails.count { it.passed }
                val rrFail = (hitRerollDetails.size - rrPass).coerceAtLeast(0)
                add(if (hitRerollDetails.isNotEmpty()) "RE-ROLL 1s (${hitRerolls}x: ${rrPass}✓ ${rrFail}✗)" else "RE-ROLL 1s (${hitRerolls}x)")
            }
        }.joinToString(" • ")
        steps.add(
            DiceStepDetail(
                phaseName = "HIT",
                stepLabel = "$hitSkillLabel ${hitRollNeeded}+",
                targetNeeded = hitRollNeeded,
                rolled = hitDice.size,
                passed = baseHits,
                failed = (hitDice.size - baseHits).coerceAtLeast(0),
                diceValues = hitDice,
                note = hitNote,
                rerolls = hitRerollDetails
            )
        )

        if (woundDice.isNotEmpty() || lethalWounds > 0) {
            val rolledWoundsPassed = (woundsSucceeded - lethalWounds).coerceAtLeast(0)
            val woundNote = buildList {
                if (lethalWounds > 0) add("+$lethalWounds AUTO (LETHAL)")
                if (devastatingWoundsCount > 0) add("DEVASTATING WOUNDS (${devastatingWoundsCount}x NO SAVE)")
                if (woundRerolls > 0) {
                    val rrPass = woundRerollDetails.count { it.passed }
                    val rrFail = (woundRerollDetails.size - rrPass).coerceAtLeast(0)
                    val summary = if (woundRerollDetails.isNotEmpty()) "(${woundRerolls}x: ${rrPass}✓ ${rrFail}✗)" else "(${woundRerolls}x)"
                    if (twinLinked) add("TWIN-LINKED RE-ROLL $summary")
                    else add("RE-ROLL 1s $summary")
                }
            }.joinToString(" • ")
            steps.add(
                DiceStepDetail(
                    phaseName = "WOUND",
                    stepLabel = "S$weaponStrength vs T$targetToughness (${woundRollNeeded}+)",
                    targetNeeded = woundRollNeeded,
                    rolled = woundDice.size,
                    passed = rolledWoundsPassed,
                    failed = (woundDice.size - rolledWoundsPassed).coerceAtLeast(0),
                    diceValues = woundDice,
                    note = woundNote,
                    rerolls = woundRerollDetails
                )
            )
        }

        val saveableWounds = (woundsSucceeded - devastatingWoundsCount).coerceAtLeast(0)
        if (woundsSucceeded > 0) {
            val svLabel = when {
                saveableWounds == 0 && devastatingWoundsCount > 0 -> "NO SAVE (DEV WOUNDS)"
                saveRollNeeded > 6 -> "NO SAVE (7+)"
                usingInvuln -> "INV ${saveRollNeeded}++"
                else -> "SV ${saveRollNeeded}+"
            }
            val saveRolled = if (saveableWounds == 0) 0 else if (saveRollNeeded > 6) saveableWounds else saveDice.size
            val svNote = buildList {
                if (devastatingWoundsCount > 0) {
                    add("${devastatingWoundsCount}x BYPASSED SAVE (DEV WOUNDS)")
                }
                if (saveableWounds > 0) {
                    if (saveRollNeeded > 6) {
                        if (weaponAp > 0) add("AP-$weaponAp OVERWHELMED") else add("AUTO-FAIL")
                    } else {
                        if (!usingInvuln && weaponAp > 0) add("AP-$weaponAp")
                        if (!usingInvuln && coverTag == CoverTag.COVER) add("COVER")
                        if (saveRerolls > 0) {
                            val rrPass = saveRerollDetails.count { it.passed }
                            val rrFail = (saveRerollDetails.size - rrPass).coerceAtLeast(0)
                            add(if (saveRerollDetails.isNotEmpty()) "RE-ROLL 1s (${saveRerolls}x: ${rrPass}✓ ${rrFail}✗)" else "RE-ROLL 1s (${saveRerolls}x)")
                        }
                    }
                }
            }.joinToString(" • ")
            steps.add(
                DiceStepDetail(
                    phaseName = "SAVE",
                    stepLabel = svLabel,
                    targetNeeded = saveRollNeeded,
                    rolled = saveRolled,
                    passed = savesSucceeded,
                    failed = (saveRolled - savesSucceeded).coerceAtLeast(0),
                    diceValues = saveDice,
                    note = svNote,
                    rerolls = saveRerollDetails
                )
            )
        }

        if (fnpDice.isNotEmpty() && fnpTargetNeeded != null) {
            val fnpSuffered = (fnpDice.size - fnpIgnored).coerceAtLeast(0)
            steps.add(
                DiceStepDetail(
                    phaseName = "FNP",
                    stepLabel = "FNP ${fnpTargetNeeded}+ (IGNORE DMG)",
                    targetNeeded = fnpTargetNeeded,
                    rolled = fnpDice.size,
                    passed = fnpIgnored,
                    failed = fnpSuffered,
                    diceValues = fnpDice,
                    note = "NEED ${fnpTargetNeeded}+ TO IGNORE • IGNORED $fnpIgnored • TOOK ${fnpSuffered}W"
                )
            )
        }
        return steps
    }

    private fun formatCombatResultSummary(
        hits: Int,
        wounds: Int,
        saved: Int,
        dmg: Int,
        modelsLost: Int,
        eliminated: Boolean,
        fnpIgnored: Int = 0
    ): String = when {
        eliminated -> "-${dmg}W • ELIMINATED!"
        hits == 0 -> "ALL MISSED • 0 DMG"
        wounds == 0 -> "0 WOUNDS • 0 DMG"
        dmg == 0 && fnpIgnored > 0 -> "FNP IGNORED ($fnpIgnored) • 0 DMG"
        dmg == 0 && saved > 0 -> "ALL SAVED ($saved/$wounds) • 0 DMG"
        modelsLost > 0 -> "-${dmg}W • -$modelsLost MODEL${if (modelsLost > 1) "S" else ""}"
        else -> "-${dmg}W APPLIED"
    }

    fun activateSelfSkillIfApplicable(unit: BattleUnit, allUnits: List<BattleUnit>? = null): BattleUnit? {
        if (unit.skillCooldownLeft > 0) return null
        return when (unit.template.archetype) {
            UnitArchetype.HORMAGAUNT -> {
                if (unit.buffTurnsLeft > 0 || unit.hasCharged || unit.hasFought) null
                else unit.copy(
                    moveCmLeft = unit.moveCmLeft + 9f,
                    skillCooldownLeft = unit.template.skillCooldown.coerceAtLeast(1),
                    buffTurnsLeft = 1,
                    activeBuffLabel = "LEAP +9 cm"
                )
            }
            UnitArchetype.VON_RYANS_LEAPER -> {
                if (unit.isCloaked || unit.hasFought || isEngagedInMelee(unit, allUnits)) null
                else unit.copy(
                    stealthTurnsLeft = 1,
                    skillCooldownLeft = unit.template.skillCooldown.coerceAtLeast(1),
                    buffTurnsLeft = maxOf(unit.buffTurnsLeft, 1),
                    activeBuffLabel = "CLOAKED (INVISIBLE 1T)"
                )
            }
            UnitArchetype.ASSAULT_MARINE -> {
                if (!unit.hasCharged || unit.hasFought || unit.hasAdvanced || effectiveMeleeChargeBuff(unit, allUnits) || !isEngagedInMelee(unit, allUnits)) {
                    null
                } else {
                    unit.copy(
                        skillCooldownLeft = unit.template.skillCooldown,
                        meleeChargeBuffActive = true,
                        activeBuffLabel = "+1S +1AP MELEE"
                    )
                }
            }
            UnitArchetype.BLADEGUARD -> null
            UnitArchetype.GENESTEALER -> {
                if (unit.skillCooldownLeft > 0 || unit.buffTurnsLeft > 0) null
                else unit.copy(
                    skillCooldownLeft = unit.template.skillCooldown.coerceAtLeast(1),
                    buffTurnsLeft = 1,
                    activeBuffLabel = "BROOD TELEPATHY (1T)"
                )
            }
            UnitArchetype.LEGIONARY -> {
                if (effectiveLegionaryWoundReroll(unit, allUnits)) {
                    null
                } else {
                    unit.copy(
                        skillCooldownLeft = unit.template.skillCooldown,
                        legionaryWoundRerollBuffActive = true,
                        activeBuffLabel = "REROLL WOUND 1s (1T)"
                    )
                }
            }
            UnitArchetype.CHAOS_LORD -> {
                if (effectiveChaosLordGloryBuff(unit, allUnits)) {
                    null
                } else {
                    unit.copy(
                        skillCooldownLeft = unit.template.skillCooldown,
                        chaosLordGloryBuffActive = true,
                        activeBuffLabel = "CHANCE FOR GLORY (+1 ALL)"
                    )
                }
            }
            UnitArchetype.DEVASTATOR_CENTURION -> {
                if (unit.centurionRerollHit1sActive || unit.hasCharged) {
                    null
                } else {
                    unit.copy(
                        skillCooldownLeft = unit.template.skillCooldown.coerceAtLeast(1),
                        centurionRerollHit1sActive = true,
                        activeBuffLabel = "REROLL HIT 1s (RANGED)"
                    )
                }
            }
            else -> null
        }
    }

    /**
     * Activates [skillSource]'s self-skill and propagates all shared buffs (Glory, Targeted Intercession,
     * Veterans rerolls, Stealth, Buff turns) identically to its attached Leader/Bodyguard partner if present.
     */
    fun activateSelfSkillWithPartner(
        skillSource: BattleUnit,
        allUnits: List<BattleUnit>
    ): Pair<BattleUnit, BattleUnit?>? {
        val updatedSource = activateSelfSkillIfApplicable(skillSource, allUnits) ?: return null
        val partner = partnerOf(updatedSource, allUnits) ?: return updatedSource to null
        val updatedPartner = when (skillSource.template.archetype) {
            UnitArchetype.ASSAULT_MARINE -> partner.copy(
                meleeChargeBuffActive = true,
                activeBuffLabel = partner.activeBuffLabel ?: "+1S +1AP MELEE"
            )
            UnitArchetype.LEGIONARY -> partner.copy(
                legionaryWoundRerollBuffActive = true,
                activeBuffLabel = partner.activeBuffLabel ?: "REROLL WOUND 1s (1T)"
            )
            UnitArchetype.CHAOS_LORD -> partner.copy(
                chaosLordGloryBuffActive = true,
                activeBuffLabel = partner.activeBuffLabel ?: "CHANCE FOR GLORY (+1 ALL)"
            )
            else -> syncPartnerSharedState(updatedSource, partner).second
        }
        return updatedSource to updatedPartner
    }

    /**
     * Assault Terminator Teleport Strike:
     * - Warp anywhere on the map
     * - Must be at least 8 cm away from all alive enemy models
     * - Destination must be walkable and unoccupied
     */
    fun computeTeleportTiles(
        unit: BattleUnit,
        map: Array<Array<TerrainType>>,
        allUnits: List<BattleUnit>,
        minEnemyDistCm: Float = 8.0f
    ): Set<GridPos> {
        if (!unit.isAlive || unit.skillCooldownLeft > 0 || isEngagedInMelee(unit, allUnits)) return emptySet()
        val valid = mutableSetOf<GridPos>()
        val enemies = allUnits.filter { it.isAlive && it.isEnemyOf(unit) }
        val occupied = allUnits.filter {
            it.isAlive && it.uid != unit.uid && it.uid != unit.attachedLeaderUid && it.uid != unit.bodyguardUid
        }.map { it.pos }.toSet()

        val h = map.size
        val w = map[0].size
        for (y in 0 until h) {
            for (x in 0 until w) {
                val pos = GridPos(x, y)
                if (pos == unit.pos) continue
                if (!MapGenerator.isWalkable(map[y][x])) continue
                if (pos in occupied) continue

                var tooCloseToEnemy = false
                for (i in enemies.indices) {
                    val e = enemies[i]
                    val distCm = hypot(x - e.worldX, y - e.worldY) * CM_PER_TILE
                    if (distCm < minEnemyDistCm - 0.05f) {
                        tooCloseToEnemy = true
                        break
                    }
                }
                if (!tooCloseToEnemy) {
                    valid.add(pos)
                }
            }
        }
        return valid
    }

    /**
     * Biovore Seed Spore Mine:
     * - Launches a living Spore Mine onto a selected tile up to 8 tiles away
     * - Must be at least 8 cm away from all alive enemy models
     * - Destination must be walkable and unoccupied
     */
    fun computeSeedSporeMineTiles(
        biovore: BattleUnit,
        map: Array<Array<TerrainType>>,
        allUnits: List<BattleUnit>,
        maxDist: Int = 8,
        minEnemyDistCm: Float = 8.0f
    ): Set<GridPos> {
        if (!biovore.isAlive || biovore.skillCooldownLeft > 0 || isEngagedInMelee(biovore, allUnits)) return emptySet()
        val valid = mutableSetOf<GridPos>()
        val enemies = allUnits.filter { it.isAlive && it.isEnemyOf(biovore) }
        val occupied = allUnits.filter { it.isAlive }.map { it.pos }.toSet()

        val h = map.size
        val w = map[0].size
        for (y in 0 until h) {
            for (x in 0 until w) {
                val pos = GridPos(x, y)
                if (pos == biovore.pos) continue
                val dist = maxOf(abs(x - biovore.x), abs(y - biovore.y))
                if (dist > maxDist) continue
                if (!MapGenerator.isWalkable(map[y][x])) continue
                if (pos in occupied) continue

                var tooCloseToEnemy = false
                for (i in enemies.indices) {
                    val e = enemies[i]
                    val distCm = hypot(x - e.worldX, y - e.worldY) * CM_PER_TILE
                    if (distCm < minEnemyDistCm - 0.05f) {
                        tooCloseToEnemy = true
                        break
                    }
                }
                if (!tooCloseToEnemy) {
                    valid.add(pos)
                }
            }
        }
        return valid
    }

    fun computeLinePath(x0: Int, y0: Int, x1: Int, y1: Int): List<GridPos> {
        val points = mutableListOf<GridPos>()
        var x = x0
        var y = y0
        val dx = abs(x1 - x0)
        val dy = abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1
        var err = dx - dy
        while (true) {
            points.add(GridPos(x, y))
            if (x == x1 && y == y1) break
            val e2 = 2 * err
            if (e2 > -dy) {
                err -= dy
                x += sx
            }
            if (e2 < dx) {
                err += dx
                y += sy
            }
        }
        return points
    }
}
