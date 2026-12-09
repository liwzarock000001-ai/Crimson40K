package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.engine.DefaultCatalog
import com.example.engine.MapGenerator
import com.example.model.BattleSummary
import com.example.model.BattleUnit
import com.example.model.ChargePreview
import com.example.model.CombatLogEntry
import com.example.model.CoopPlayer
import com.example.model.CoopRosterUnit
import com.example.model.CoopSlotMode
import com.example.model.CoopState
import com.example.model.CoverTag
import com.example.model.DarkPactChoice
import com.example.model.DiceRerollDetail
import com.example.model.DiceStepDetail
import com.example.model.Facing
import com.example.model.Faction
import com.example.model.GridPos
import com.example.model.MovePreview
import com.example.model.OverheadDiceStep
import com.example.model.PowerSwordProfile
import com.example.model.SectorMap
import com.example.model.TargetPreview
import com.example.model.UnitArchetype
import com.example.model.UnitTemplate
import com.example.model.WeaponMode
import com.example.model.WeaponProfile
import com.example.model.WorldPos
import com.example.viewmodel.BattleUiState
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseException
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.random.Random

object RoomPresencePolicy {
    const val HEARTBEAT_INTERVAL_MS = 25_000L
    const val MEMBER_ALIVE_WINDOW_SEC = 120L
    const val STALE_GUEST_EVICT_SEC = 150L
    const val SOLO_IDLE_ABANDON_SEC = 90L
    const val ALL_OFFLINE_ABANDON_SEC = 195L
}

data class OnlineRoomSummary(
    val roomCode: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val status: String = "LOBBY",
    val memberCount: Int = 1,
    val openForJoin: Boolean = true,
    val updatedAtMs: Long = 0L,
    val memberUids: List<String> = emptyList(),
    val heartbeatsSeconds: Map<String, Long> = emptyMap()
) {
    val updatedAtSeconds: Long get() = updatedAtMs / 1000L

    fun aliveMemberUids(nowSeconds: Long = System.currentTimeMillis() / 1000L): List<String> {
        val candidates = if (memberUids.isNotEmpty()) memberUids else listOfNotNull(hostUid.takeIf { it.isNotBlank() })
        return candidates.filter { uid ->
            val hb = heartbeatsSeconds[uid]
            if (hb != null) {
                (nowSeconds - hb) <= RoomPresencePolicy.MEMBER_ALIVE_WINDOW_SEC
            } else {
                val upd = updatedAtSeconds
                uid == hostUid && upd > 0L && (nowSeconds - upd) <= RoomPresencePolicy.MEMBER_ALIVE_WINDOW_SEC
            }
        }
    }

    fun aliveMembersCount(nowSeconds: Long = System.currentTimeMillis() / 1000L): Int =
        aliveMemberUids(nowSeconds).size

    fun otherAliveMembersCount(currentUid: String, nowSeconds: Long = System.currentTimeMillis() / 1000L): Int =
        aliveMemberUids(nowSeconds).count { it != currentUid }
}

fun isAbandonedEmptyRoom(
    summary: OnlineRoomSummary,
    currentUid: String,
    activeRoomCode: String?,
    nowSeconds: Long = System.currentTimeMillis() / 1000L
): Boolean {
    if (summary.roomCode.isBlank()) return false
    if (activeRoomCode == summary.roomCode) return false
    if (summary.status == "FINISHED") return true

    val lastActivitySec = maxOf(
        summary.updatedAtSeconds,
        summary.heartbeatsSeconds.values.maxOrNull() ?: 0L
    )
    val ageSec = if (lastActivitySec > 0L) (nowSeconds - lastActivitySec).coerceAtLeast(0L) else 0L
    val isHost = summary.hostUid == currentUid
    val aliveCount = summary.aliveMembersCount(nowSeconds)
    val otherAlive = summary.otherAliveMembersCount(currentUid, nowSeconds)

    return if (isHost) {
        otherAlive == 0 && ageSec >= RoomPresencePolicy.SOLO_IDLE_ABANDON_SEC
    } else {
        aliveCount == 0 && ageSec >= RoomPresencePolicy.ALL_OFFLINE_ABANDON_SEC
    }
}

data class OnlineClientAction(
    val actionId: String = "",
    val userId: String = "",
    val hostUid: String = "",
    val playerId: String = "",
    val actionType: String = "",
    val unitUid: String? = null,
    val targetUid: String? = null,
    val wx: Float? = null,
    val wy: Float? = null,
    val cm: Float? = null,
    val mode: WeaponMode? = null,
    val left: Boolean? = null
)

data class ReconnectPromptInfo(
    val roomCode: String = "",
    val hostName: String = "",
    val status: String = "LOBBY",
    val assignedSlotId: String = "p1",
    val isHost: Boolean = false,
    val aliveMembersCount: Int = 1,
    val totalMembersCount: Int = 1,
    val round: Int = 0
)

data class SavedOnlineSession(
    val roomCode: String,
    val userId: String,
    val slotId: String,
    val isHost: Boolean,
    val hostName: String = "",
    val status: String = "LOBBY",
    val savedAtMs: Long = System.currentTimeMillis()
) {
    fun toJsonString(): String = org.json.JSONObject().apply {
        put("roomCode", roomCode)
        put("userId", userId)
        put("slotId", slotId)
        put("isHost", isHost)
        put("hostName", hostName)
        put("status", status)
        put("savedAtMs", savedAtMs)
    }.toString()

    companion object {
        const val MAX_AGE_MS = 12L * 60L * 60L * 1000L

        fun fromJsonString(raw: String?, nowMs: Long = System.currentTimeMillis()): SavedOnlineSession? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val obj = org.json.JSONObject(raw)
                val code = obj.optString("roomCode").trim()
                val uid = obj.optString("userId").trim()
                val slot = obj.optString("slotId").trim().ifBlank { "p1" }
                val savedAt = obj.optLong("savedAtMs", 0L)
                if (code.isBlank() || uid.isBlank()) return@runCatching null
                if (savedAt > 0L && (nowMs - savedAt) > MAX_AGE_MS) return@runCatching null
                SavedOnlineSession(
                    roomCode = code,
                    userId = uid,
                    slotId = slot,
                    isHost = obj.optBoolean("isHost", slot == "p1"),
                    hostName = obj.optString("hostName"),
                    status = obj.optString("status").ifBlank { "LOBBY" },
                    savedAtMs = savedAt
                )
            }.getOrNull()
        }
    }
}

object OnlineReconnectStore {
    private const val PREFS_NAME = "online_reconnect_session"
    private const val KEY_PREFIX = "session_"

    fun save(context: Context?, session: SavedOnlineSession) {
        val ctx = context?.applicationContext ?: return
        if (session.userId.isBlank() || session.roomCode.isBlank()) return
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PREFIX + session.userId, session.toJsonString())
            .apply()
    }

    fun load(context: Context?, userId: String, nowMs: Long = System.currentTimeMillis()): SavedOnlineSession? {
        val ctx = context?.applicationContext ?: return null
        if (userId.isBlank()) return null
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PREFIX + userId, null) ?: return null
        val parsed = SavedOnlineSession.fromJsonString(raw, nowMs)
        if (parsed == null) {
            prefs.edit().remove(KEY_PREFIX + userId).apply()
        }
        return parsed
    }

    fun clear(context: Context?, userId: String, onlyIfRoomCode: String? = null) {
        val ctx = context?.applicationContext ?: return
        if (userId.isBlank()) return
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (onlyIfRoomCode != null) {
            val current = load(ctx, userId)
            if (current != null && current.roomCode != onlyIfRoomCode) return
        }
        prefs.edit().remove(KEY_PREFIX + userId).apply()
    }
}

fun buildReconnectPromptFromSnapshot(
    userId: String,
    snap: OnlineRoomSnapshot,
    fallbackSlotId: String? = null,
    nowSeconds: Long = System.currentTimeMillis() / 1000L
): ReconnectPromptInfo? {
    if (userId.isBlank() || snap.roomCode.isBlank()) return null
    if (snap.status == "FINISHED") return null
    val slotOwner = snap.playerUids.entries.firstOrNull { it.value == userId }?.key
    val isMember = snap.hostUid == userId || userId in snap.memberUids || slotOwner != null
    if (!isMember) return null
    val isHost = snap.hostUid == userId
    val resolvedSlot = slotOwner ?: if (isHost) "p1" else (fallbackSlotId?.takeIf { it.isNotBlank() } ?: "p2")
    val summary = OnlineRoomSummary(
        roomCode = snap.roomCode,
        hostUid = snap.hostUid,
        hostName = snap.hostName,
        status = snap.status,
        memberCount = snap.memberUids.size,
        openForJoin = snap.openForJoin,
        updatedAtMs = 0L,
        memberUids = snap.memberUids,
        heartbeatsSeconds = snap.heartbeatsSeconds
    )
    val round = (snap.battleMap?.get("round") as? Number)?.toInt() ?: 0
    return ReconnectPromptInfo(
        roomCode = snap.roomCode,
        hostName = snap.hostName.ifBlank { "Host" },
        status = snap.status,
        assignedSlotId = resolvedSlot,
        isHost = isHost,
        aliveMembersCount = summary.aliveMembersCount(nowSeconds),
        totalMembersCount = snap.memberUids.size.coerceAtLeast(1),
        round = round
    )
}

data class OnlineRoomSnapshot(
    val roomCode: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val status: String = "LOBBY",
    val openForJoin: Boolean = true,
    val memberUids: List<String> = emptyList(),
    val heartbeatsSeconds: Map<String, Long> = emptyMap(),
    val spawnAiEnemyIfSameFaction: Boolean = true,
    val pointLimit: Int = 1000,
    val players: List<CoopPlayer> = emptyList(),
    val playerUids: Map<String, String> = emptyMap(),
    val assignedUnits: List<CoopRosterUnit> = emptyList(),
    val battleMap: Map<String, Any?>? = null,
    val customTemplates: Map<String, UnitTemplate>? = null
)

fun extractDatabaseRootError(error: Throwable): DatabaseException? =
    generateSequence(error) { it.cause }
        .filterIsInstance<DatabaseException>()
        .firstOrNull()

fun isDatabasePermissionDenied(error: Throwable?): Boolean {
    if (error == null) return false
    val msg = generateSequence(error) { it.cause }
        .mapNotNull { it.message }
        .joinToString(" ")
        .lowercase()
    return msg.contains("permission denied") || msg.contains("permission_denied")
}

object RtdbBattleCodec {

    private fun safeDouble(v: Float): Double = if (v.isFinite()) v.toDouble() else 0.0

    fun asListSafe(raw: Any?): List<Any?> = when (raw) {
        is List<*> -> raw
        is Map<*, *> -> raw.entries
            .sortedWith(compareBy({ it.key.toString().toIntOrNull() ?: Int.MAX_VALUE }, { it.key.toString() }))
            .map { it.value }
        else -> emptyList()
    }

    fun asMapSafe(raw: Any?): Map<String, Any?> {
        val m = raw as? Map<*, *> ?: return emptyMap()
        return m.entries.associate { (k, v) -> k.toString() to v }
    }

    fun parseEpochMillis(raw: Any?): Long {
        val n = (raw as? Number)?.toLong() ?: return 0L
        return if (n in 1L..9_999_999_999L) n * 1000L else n
    }

    fun parseEpochSeconds(raw: Any?): Long {
        val n = (raw as? Number)?.toLong() ?: return 0L
        return if (n > 9_999_999_999L) n / 1000L else n
    }

    fun unitToMap(u: BattleUnit): Map<String, Any> = mapOf(
        "uid" to u.uid,
        "templateId" to u.template.id,
        "weaponOption" to u.template.activeWeaponOptionKey(),
        "faction" to u.faction.name,
        "x" to u.x,
        "y" to u.y,
        "facing" to u.facing.name,
        "totalWounds" to u.totalWounds,
        "maxTotalWounds" to u.maxTotalWounds,
        "moveCmLeft" to safeDouble(u.moveCmLeft),
        "hasAdvanced" to u.hasAdvanced,
        "hasCharged" to u.hasCharged,
        "hasShot" to u.hasShot,
        "hasFought" to u.hasFought,
        "hasUsedExtraMelee" to u.hasUsedExtraMelee,
        "hasFiredMain" to u.hasFiredMain,
        "hasFiredPistol" to u.hasFiredPistol,
        "hasFiredAux" to u.hasFiredAux,
        "hasFiredAux2" to u.hasFiredAux2,
        "worldX" to safeDouble(u.worldX),
        "worldY" to safeDouble(u.worldY),
        "facingDeg" to safeDouble(u.facingDeg),
        "skillCooldownLeft" to u.skillCooldownLeft,
        "pistolCooldownLeft" to u.pistolCooldownLeft,
        "buffTurnsLeft" to u.buffTurnsLeft,
        "activeBuffLabel" to (u.activeBuffLabel ?: ""),
        "damageReductionTurns" to u.damageReductionTurns,
        "stealthTurnsLeft" to u.stealthTurnsLeft,
        "auraBuffed" to u.auraBuffed,
        "kills" to u.kills,
        "damageDealt" to u.damageDealt,
        "ownerPlayerId" to u.ownerPlayerId,
        "ownerPlayerName" to u.ownerPlayerName,
        "markedByTeam" to (u.markedByTeam ?: -1),
        "meleeChargeBuffActive" to u.meleeChargeBuffActive,
        "bladeguardRerollBuffActive" to u.bladeguardRerollBuffActive,
        "legionaryWoundRerollBuffActive" to u.legionaryWoundRerollBuffActive,
        "unholyBloodshedActive" to u.unholyBloodshedActive,
        "darkPactApBuffActive" to u.darkPactApBuffActive,
        "darkPactRerollUsed" to u.darkPactRerollUsed,
        "brutalisChargeBuffActive" to u.brutalisChargeBuffActive,
        "brutalisAttackStacks" to u.brutalisAttackStacks,
        "brutalisStackEarnedThisTurn" to u.brutalisStackEarnedThisTurn,
        "chaosSpawnBuffStacks" to u.chaosSpawnBuffStacks,
        "chaosSpawnStackEarnedThisTurn" to u.chaosSpawnStackEarnedThisTurn,
        "attachedLeaderUid" to (u.attachedLeaderUid ?: ""),
        "bodyguardUid" to (u.bodyguardUid ?: ""),
        "isHero" to u.isHero,
        "hasFeelNoPain" to u.hasFeelNoPain,
        "inheritedPassiveIds" to u.inheritedPassiveIds,
        "honourOfUltramarPendingRemoval" to u.honourOfUltramarPendingRemoval,
        "powerSwordProfile" to u.powerSwordProfile.name,
        "chaosLordMeleeChoice" to u.chaosLordMeleeChoice,
        "chaosLordGloryBuffActive" to u.chaosLordGloryBuffActive,
        "wrathNextTurnMoveBonusCm" to u.wrathNextTurnMoveBonusCm,
        "wrathChargeBonusDice" to u.wrathChargeBonusDice,
        "attackedCountThisEnemyTurn" to u.attackedCountThisEnemyTurn,
        "wasChargedByEnemy" to u.wasChargedByEnemy,
        "titusXenosBaneActive" to u.titusXenosBaneActive,
        "titusBlackshieldAuraActive" to u.titusBlackshieldAuraActive,
        "titusBlackshieldMeleeStacks" to u.titusBlackshieldMeleeStacks,
        "titusBlackshieldStacksThisTurn" to u.titusBlackshieldStacksThisTurn,
        "deathwatchXenosBuffActive" to u.deathwatchXenosBuffActive,
        "innerCircleMeleeStacks" to u.innerCircleMeleeStacks,
        "centurionRerollHit1sActive" to u.centurionRerollHit1sActive,
        "bioStimulusActiveThisTurn" to u.bioStimulusActiveThisTurn,
        "seededThisTurn" to u.seededThisTurn,
        "impaledTurnsLeft" to u.impaledTurnsLeft
    )

    fun weaponProfileToMap(p: WeaponProfile?): Map<String, Any> {
        if (p == null) return emptyMap()
        return mapOf(
            "name" to p.name,
            "range" to p.range,
            "attacksPerModel" to p.attacksPerModel,
            "skill" to p.skill,
            "strength" to p.strength,
            "armorPen" to p.armorPen,
            "damage" to p.damage,
            "sustainedHits" to p.sustainedHits,
            "assault" to p.assault,
            "pistol" to p.pistol,
            "melta" to p.melta,
            "twinLinked" to p.twinLinked,
            "rapidFire" to p.rapidFire,
            "antiFly" to p.antiFly,
            "cleave" to p.cleave,
            "sustainedNonMonsterVehicle" to p.sustainedNonMonsterVehicle,
            "devastatingWounds" to p.devastatingWounds,
            "lethalHits" to p.lethalHits
        )
    }

    fun parseWeaponProfile(raw: Any?): WeaponProfile? {
        val m = raw as? Map<*, *> ?: return null
        val name = (m["name"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        return WeaponProfile(
            name = name,
            range = (m["range"] as? Number)?.toInt() ?: 1,
            attacksPerModel = (m["attacksPerModel"] as? Number)?.toInt() ?: 1,
            skill = (m["skill"] as? Number)?.toInt() ?: 3,
            strength = (m["strength"] as? Number)?.toInt() ?: 4,
            armorPen = (m["armorPen"] as? Number)?.toInt() ?: 0,
            damage = (m["damage"] as? Number)?.toInt() ?: 1,
            sustainedHits = (m["sustainedHits"] as? Number)?.toInt() ?: 0,
            assault = (m["assault"] as? Boolean) ?: false,
            pistol = (m["pistol"] as? Boolean) ?: false,
            melta = (m["melta"] as? Number)?.toInt() ?: 0,
            twinLinked = (m["twinLinked"] as? Boolean) ?: false,
            rapidFire = (m["rapidFire"] as? Number)?.toInt() ?: 0,
            antiFly = (m["antiFly"] as? Number)?.toInt() ?: 0,
            cleave = (m["cleave"] as? Number)?.toInt() ?: 0,
            sustainedNonMonsterVehicle = (m["sustainedNonMonsterVehicle"] as? Number)?.toInt() ?: 0,
            devastatingWounds = (m["devastatingWounds"] as? Boolean) ?: false,
            lethalHits = (m["lethalHits"] as? Boolean) ?: false
        )
    }

    fun templatesToMapList(templates: Map<String, UnitTemplate>): List<Map<String, Any>> {
        return templates.values.take(40).map { t ->
            buildMap {
                put("id", t.id)
                put("name", t.name)
                put("faction", t.faction.name)
                put("archetype", t.archetype.name)
                put("role", t.role)
                put("points", t.points)
                put("squadSize", t.squadSize)
                put("woundsPerModel", t.woundsPerModel)
                put("moveCm", t.moveCm)
                put("toughness", t.toughness)
                put("save", t.save)
                put("invulnSave", (t.invulnSave ?: 0))
                put("armorPen", t.armorPen)
                put("strength", t.strength)
                put("damage", t.damage)
                put("attacksPerModel", t.attacksPerModel)
                put("range", t.range)
                put("ballisticSkill", t.ballisticSkill)
                put("weaponSkill", t.weaponSkill)
                put("leadership", t.leadership)
                put("objectiveControl", t.objectiveControl)
                put("baseDiameterMm", t.baseDiameterMm)
                put("isFly", t.isFly)
                put("isHero", t.isHero)
                put("feelNoPainTarget", (t.feelNoPainTarget ?: 0))
                put("mainWeaponName", t.mainWeaponName)
                put("mainWeaponAssault", t.mainWeaponAssault)
                put("mainWeaponHeavy", t.mainWeaponHeavy)
                put("mainWeaponPistol", t.mainWeaponPistol)
                put("mainSustainedHits", t.mainSustainedHits)
                put("mainMelta", t.mainMelta)
                put("mainTwinLinked", t.mainTwinLinked)
                put("mainRapidFire", t.mainRapidFire)
                put("mainAntiFly", t.mainAntiFly)
                put("mainAntiMonster", t.mainAntiMonster)
                put("mainAntiVehicle", t.mainAntiVehicle)
                put("mainImpaled", t.mainImpaled)
                put("mainCleave", t.mainCleave)
                put("mainSustainedNonMonsterVehicle", t.mainSustainedNonMonsterVehicle)
                put("mainDevastatingWounds", t.mainDevastatingWounds)
                put("mainLethalHits", t.mainLethalHits)
                put("mainIgnoresCover", t.mainIgnoresCover)
                put("mainWeaponTorrent", t.mainWeaponTorrent)
                put("mainRandomAttacksDice", t.mainRandomAttacksDice)
                put("isPsyker", t.isPsyker)
                put("meleeWeaponName", t.meleeWeaponName)
                put("meleeAttacks", t.meleeAttacks)
                put("meleeWeaponSkill", t.meleeWeaponSkill)
                put("meleeStrength", t.meleeStrength)
                put("meleeArmorPen", t.meleeArmorPen)
                put("meleeDamage", t.meleeDamage)
                put("meleeSustainedHits", t.meleeSustainedHits)
                put("meleeTwinLinked", t.meleeTwinLinked)
                put("meleeAntiNonMonsterVehicle", t.meleeAntiNonMonsterVehicle)
                put("meleeAntiPsyker", t.meleeAntiPsyker)
                put("meleeDevastatingWounds", t.meleeDevastatingWounds)
                put("leadableIds", t.leadableIds)
                put("pistolWeaponName", t.pistolWeaponName)
                put("pistolAttacks", t.pistolAttacks)
                put("pistolDamage", t.pistolDamage)
                put("pistolStrength", t.pistolStrength)
                put("pistolArmorPen", t.pistolArmorPen)
                put("pistolRange", t.pistolRange)
                put("pistolCooldown", t.pistolCooldown)
                put("pistolSustainedHits", t.pistolSustainedHits)
                put("pistolIsPistol", t.pistolIsPistol)
                put("pistolMelta", t.pistolMelta)
                put("pistolTwinLinked", t.pistolTwinLinked)
                put("pistolRapidFire", t.pistolRapidFire)
                put("pistolAntiFly", t.pistolAntiFly)
                put("skillName", t.skillName)
                put("skillDesc", t.skillDesc)
                put("skillCooldown", t.skillCooldown)
                put("passiveName", t.passiveName)
                put("passiveDesc", t.passiveDesc)
                put("secondaryPassiveName", t.secondaryPassiveName)
                put("secondaryPassiveDesc", t.secondaryPassiveDesc)
                put("terminatorWeapon", (t.terminatorWeapon?.name ?: ""))
                put("legionaryWeapon", (t.legionaryWeapon?.name ?: ""))
                put("chaosLordWeaponChoice", (t.chaosLordWeaponChoice?.name ?: ""))
                put("chaosLordWeapons", t.chaosLordWeapons)
                val auxR = weaponProfileToMap(t.auxRangedProfile)
                if (auxR.isNotEmpty()) put("auxRangedProfile", auxR)
                val auxR2 = weaponProfileToMap(t.auxRangedProfile2)
                if (auxR2.isNotEmpty()) put("auxRangedProfile2", auxR2)
                val auxM = weaponProfileToMap(t.auxMeleeProfile)
                if (auxM.isNotEmpty()) put("auxMeleeProfile", auxM)
                val wM = weaponProfileToMap(t.warriorMeleeProfile)
                if (wM.isNotEmpty()) put("warriorMeleeProfile", wM)
                val wR = weaponProfileToMap(t.warriorRangedProfile)
                if (wR.isNotEmpty()) put("warriorRangedProfile", wR)
                val tH = weaponProfileToMap(t.terminatorHammerProfile)
                if (tH.isNotEmpty()) put("terminatorHammerProfile", tH)
                val tC = weaponProfileToMap(t.terminatorClawsProfile)
                if (tC.isNotEmpty()) put("terminatorClawsProfile", tC)
                val lB = weaponProfileToMap(t.legionaryBoltgunProfile)
                if (lB.isNotEmpty()) put("legionaryBoltgunProfile", lB)
                val lC = weaponProfileToMap(t.legionaryChainswordProfile)
                if (lC.isNotEmpty()) put("legionaryChainswordProfile", lC)
            }
        }
    }

    fun parseTemplatesMapList(raw: Any?): Map<String, UnitTemplate> {
        val baseTemplates = DefaultCatalog.defaultTemplates.associateBy { it.id }.toMutableMap()
        val tplRows = asListSafe(raw).mapNotNull { it as? Map<*, *> }
        for (row in tplRows) {
            val id = row["id"] as? String ?: continue
            val base = baseTemplates[id] ?: DefaultCatalog.defaultTemplates.first()
            val inv = (row["invulnSave"] as? Number)?.toInt() ?: 0
            val factionRaw = (row["faction"] as? String) ?: base.faction.name
            val archRaw = (row["archetype"] as? String) ?: base.archetype.name
            val twcRaw = (row["terminatorWeapon"] as? String).orEmpty()
            val parsedTermWeapon = if (twcRaw.isBlank()) base.terminatorWeapon else {
                com.example.model.TerminatorWeaponChoice.entries.firstOrNull { it.name == twcRaw } ?: base.terminatorWeapon
            }
            val lwcRaw = (row["legionaryWeapon"] as? String).orEmpty()
            val parsedLegWeapon = if (lwcRaw.isBlank()) base.legionaryWeapon else {
                com.example.model.LegionaryWeaponChoice.entries.firstOrNull { it.name == lwcRaw } ?: base.legionaryWeapon
            }
            val clwcRaw = (row["chaosLordWeaponChoice"] as? String).orEmpty()
            val parsedChaosLordChoice = if (clwcRaw.isBlank()) base.chaosLordWeaponChoice else {
                com.example.model.ChaosLordWeaponChoice.entries.firstOrNull { it.name == clwcRaw } ?: base.chaosLordWeaponChoice
            }
            val parsedChaosLordWeapons = asListSafe(row["chaosLordWeapons"])
                .mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } }
                .takeIf { it.isNotEmpty() }
                ?: base.chaosLordWeapons
            val parsedLeadables = asListSafe(row["leadableIds"])
                .mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } }
                .let { if (row.containsKey("leadableIds")) it else base.leadableIds }

            baseTemplates[id] = base.copy(
                id = id,
                name = (row["name"] as? String) ?: base.name,
                faction = enumValues<Faction>().firstOrNull { it.name == factionRaw } ?: base.faction,
                archetype = enumValues<UnitArchetype>().firstOrNull { it.name == archRaw } ?: base.archetype,
                role = (row["role"] as? String) ?: base.role,
                points = (row["points"] as? Number)?.toInt() ?: base.points,
                squadSize = ((row["squadSize"] as? Number)?.toInt() ?: base.squadSize).coerceIn(1, 10),
                woundsPerModel = (row["woundsPerModel"] as? Number)?.toInt() ?: base.woundsPerModel,
                moveCm = (row["moveCm"] as? Number)?.toInt() ?: base.moveCm,
                toughness = (row["toughness"] as? Number)?.toInt() ?: base.toughness,
                save = (row["save"] as? Number)?.toInt() ?: base.save,
                invulnSave = if (inv > 0) inv else null,
                armorPen = (row["armorPen"] as? Number)?.toInt() ?: base.armorPen,
                strength = (row["strength"] as? Number)?.toInt() ?: base.strength,
                damage = (row["damage"] as? Number)?.toInt() ?: base.damage,
                attacksPerModel = (row["attacksPerModel"] as? Number)?.toInt() ?: base.attacksPerModel,
                range = (row["range"] as? Number)?.toInt() ?: base.range,
                ballisticSkill = (row["ballisticSkill"] as? Number)?.toInt() ?: base.ballisticSkill,
                weaponSkill = (row["weaponSkill"] as? Number)?.toInt() ?: base.weaponSkill,
                leadership = ((row["leadership"] as? Number)?.toInt() ?: base.leadership).coerceIn(4, 10),
                objectiveControl = ((row["objectiveControl"] as? Number)?.toInt() ?: base.objectiveControl).coerceIn(0, 8),
                baseDiameterMm = ((row["baseDiameterMm"] as? Number)?.toInt() ?: base.baseDiameterMm).coerceIn(25, 130),
                isFly = (row["isFly"] as? Boolean) ?: base.isFly,
                isHero = (row["isHero"] as? Boolean) ?: base.isHero,
                feelNoPainTarget = if (row.containsKey("feelNoPainTarget")) {
                    ((row["feelNoPainTarget"] as? Number)?.toInt() ?: 0).takeIf { it in 2..6 }
                } else base.feelNoPainTarget,
                mainWeaponName = (row["mainWeaponName"] as? String) ?: base.mainWeaponName,
                mainWeaponAssault = (row["mainWeaponAssault"] as? Boolean) ?: base.mainWeaponAssault,
                mainWeaponHeavy = (row["mainWeaponHeavy"] as? Boolean) ?: base.mainWeaponHeavy,
                mainWeaponPistol = (row["mainWeaponPistol"] as? Boolean) ?: base.mainWeaponPistol,
                mainSustainedHits = (row["mainSustainedHits"] as? Number)?.toInt() ?: base.mainSustainedHits,
                mainMelta = (row["mainMelta"] as? Number)?.toInt() ?: base.mainMelta,
                mainTwinLinked = (row["mainTwinLinked"] as? Boolean) ?: base.mainTwinLinked,
                mainRapidFire = (row["mainRapidFire"] as? Number)?.toInt() ?: base.mainRapidFire,
                mainAntiFly = (row["mainAntiFly"] as? Number)?.toInt() ?: base.mainAntiFly,
                mainAntiMonster = (row["mainAntiMonster"] as? Number)?.toInt() ?: base.mainAntiMonster,
                mainAntiVehicle = (row["mainAntiVehicle"] as? Number)?.toInt() ?: base.mainAntiVehicle,
                mainImpaled = (row["mainImpaled"] as? Boolean) ?: base.mainImpaled,
                mainCleave = (row["mainCleave"] as? Number)?.toInt() ?: base.mainCleave,
                mainSustainedNonMonsterVehicle = (row["mainSustainedNonMonsterVehicle"] as? Number)?.toInt() ?: base.mainSustainedNonMonsterVehicle,
                mainDevastatingWounds = (row["mainDevastatingWounds"] as? Boolean) ?: base.mainDevastatingWounds,
                mainLethalHits = (row["mainLethalHits"] as? Boolean) ?: base.mainLethalHits,
                mainIgnoresCover = (row["mainIgnoresCover"] as? Boolean) ?: base.mainIgnoresCover,
                mainWeaponTorrent = (row["mainWeaponTorrent"] as? Boolean) ?: base.mainWeaponTorrent,
                mainRandomAttacksDice = (row["mainRandomAttacksDice"] as? Number)?.toInt() ?: base.mainRandomAttacksDice,
                isPsyker = (row["isPsyker"] as? Boolean) ?: base.isPsyker,
                meleeWeaponName = (row["meleeWeaponName"] as? String) ?: base.meleeWeaponName,
                meleeAttacks = (row["meleeAttacks"] as? Number)?.toInt() ?: base.meleeAttacks,
                meleeWeaponSkill = (row["meleeWeaponSkill"] as? Number)?.toInt() ?: base.meleeWeaponSkill,
                meleeStrength = (row["meleeStrength"] as? Number)?.toInt() ?: base.meleeStrength,
                meleeArmorPen = (row["meleeArmorPen"] as? Number)?.toInt() ?: base.meleeArmorPen,
                meleeDamage = (row["meleeDamage"] as? Number)?.toInt() ?: base.meleeDamage,
                meleeSustainedHits = (row["meleeSustainedHits"] as? Number)?.toInt() ?: base.meleeSustainedHits,
                meleeTwinLinked = (row["meleeTwinLinked"] as? Boolean) ?: base.meleeTwinLinked,
                meleeAntiNonMonsterVehicle = (row["meleeAntiNonMonsterVehicle"] as? Number)?.toInt() ?: base.meleeAntiNonMonsterVehicle,
                meleeAntiPsyker = (row["meleeAntiPsyker"] as? Number)?.toInt() ?: base.meleeAntiPsyker,
                meleeDevastatingWounds = (row["meleeDevastatingWounds"] as? Boolean) ?: base.meleeDevastatingWounds,
                leadableIds = parsedLeadables,
                pistolWeaponName = (row["pistolWeaponName"] as? String) ?: base.pistolWeaponName,
                pistolAttacks = (row["pistolAttacks"] as? Number)?.toInt() ?: base.pistolAttacks,
                pistolDamage = (row["pistolDamage"] as? Number)?.toInt() ?: base.pistolDamage,
                pistolStrength = (row["pistolStrength"] as? Number)?.toInt() ?: base.pistolStrength,
                pistolArmorPen = (row["pistolArmorPen"] as? Number)?.toInt() ?: base.pistolArmorPen,
                pistolRange = (row["pistolRange"] as? Number)?.toInt() ?: base.pistolRange,
                pistolCooldown = (row["pistolCooldown"] as? Number)?.toInt() ?: base.pistolCooldown,
                pistolSustainedHits = (row["pistolSustainedHits"] as? Number)?.toInt() ?: base.pistolSustainedHits,
                pistolIsPistol = (row["pistolIsPistol"] as? Boolean) ?: base.pistolIsPistol,
                pistolMelta = (row["pistolMelta"] as? Number)?.toInt() ?: base.pistolMelta,
                pistolTwinLinked = (row["pistolTwinLinked"] as? Boolean) ?: base.pistolTwinLinked,
                pistolRapidFire = (row["pistolRapidFire"] as? Number)?.toInt() ?: base.pistolRapidFire,
                pistolAntiFly = (row["pistolAntiFly"] as? Number)?.toInt() ?: base.pistolAntiFly,
                skillName = (row["skillName"] as? String) ?: base.skillName,
                skillDesc = (row["skillDesc"] as? String) ?: base.skillDesc,
                skillCooldown = (row["skillCooldown"] as? Number)?.toInt() ?: base.skillCooldown,
                passiveName = (row["passiveName"] as? String) ?: base.passiveName,
                passiveDesc = (row["passiveDesc"] as? String) ?: base.passiveDesc,
                secondaryPassiveName = (row["secondaryPassiveName"] as? String) ?: base.secondaryPassiveName,
                secondaryPassiveDesc = (row["secondaryPassiveDesc"] as? String) ?: base.secondaryPassiveDesc,
                terminatorWeapon = parsedTermWeapon,
                legionaryWeapon = parsedLegWeapon,
                chaosLordWeaponChoice = parsedChaosLordChoice,
                chaosLordWeapons = parsedChaosLordWeapons,
                auxRangedProfile = parseWeaponProfile(row["auxRangedProfile"]) ?: base.auxRangedProfile,
                auxRangedProfile2 = parseWeaponProfile(row["auxRangedProfile2"]) ?: base.auxRangedProfile2,
                auxMeleeProfile = parseWeaponProfile(row["auxMeleeProfile"]) ?: base.auxMeleeProfile,
                warriorMeleeProfile = parseWeaponProfile(row["warriorMeleeProfile"]) ?: base.warriorMeleeProfile,
                warriorRangedProfile = parseWeaponProfile(row["warriorRangedProfile"]) ?: base.warriorRangedProfile,
                terminatorHammerProfile = parseWeaponProfile(row["terminatorHammerProfile"]) ?: base.terminatorHammerProfile,
                terminatorClawsProfile = parseWeaponProfile(row["terminatorClawsProfile"]) ?: base.terminatorClawsProfile,
                legionaryBoltgunProfile = parseWeaponProfile(row["legionaryBoltgunProfile"]) ?: base.legionaryBoltgunProfile,
                legionaryChainswordProfile = parseWeaponProfile(row["legionaryChainswordProfile"]) ?: base.legionaryChainswordProfile
            )
        }
        return baseTemplates
    }

    fun parseBattleUnit(row: Map<*, *>, baseTemplates: Map<String, UnitTemplate>): BattleUnit? {
        val uid = row["uid"] as? String ?: return null
        val tplId = row["templateId"] as? String ?: return null
        val rawTpl = baseTemplates[tplId] ?: DefaultCatalog.defaultTemplates.first()
        val wOpt = (row["weaponOption"] as? String).orEmpty()
        val tpl = if (wOpt.isNotBlank()) rawTpl.resolveWeaponOption(wOpt) else rawTpl
        val fRaw = (row["faction"] as? String) ?: tpl.faction.name
        val fac = enumValues<Faction>().firstOrNull { it.name == fRaw } ?: tpl.faction
        val faceRaw = (row["facing"] as? String) ?: Facing.EAST.name
        val facing = enumValues<Facing>().firstOrNull { it.name == faceRaw } ?: Facing.EAST
        val x = (row["x"] as? Number)?.toInt() ?: 1
        val y = (row["y"] as? Number)?.toInt() ?: 1
        val buffLabel = (row["activeBuffLabel"] as? String).orEmpty()
        return BattleUnit(
            uid = uid,
            template = tpl,
            faction = fac,
            x = x,
            y = y,
            facing = facing,
            totalWounds = (row["totalWounds"] as? Number)?.toInt() ?: tpl.maxTotalWounds,
            maxTotalWounds = (row["maxTotalWounds"] as? Number)?.toInt() ?: tpl.maxTotalWounds,
            moveCmLeft = (row["moveCmLeft"] as? Number)?.toFloat() ?: tpl.moveCm.toFloat(),
            hasAdvanced = (row["hasAdvanced"] as? Boolean) ?: false,
            hasCharged = (row["hasCharged"] as? Boolean) ?: false,
            hasShot = (row["hasShot"] as? Boolean) ?: false,
            hasFought = (row["hasFought"] as? Boolean) ?: false,
            hasUsedExtraMelee = (row["hasUsedExtraMelee"] as? Boolean) ?: false,
            hasFiredMain = (row["hasFiredMain"] as? Boolean) ?: false,
            hasFiredPistol = (row["hasFiredPistol"] as? Boolean) ?: false,
            hasFiredAux = (row["hasFiredAux"] as? Boolean) ?: false,
            hasFiredAux2 = (row["hasFiredAux2"] as? Boolean) ?: false,
            worldX = (row["worldX"] as? Number)?.toFloat() ?: x.toFloat(),
            worldY = (row["worldY"] as? Number)?.toFloat() ?: y.toFloat(),
            facingDeg = (row["facingDeg"] as? Number)?.toFloat() ?: facing.yawDegrees(),
            skillCooldownLeft = (row["skillCooldownLeft"] as? Number)?.toInt() ?: 0,
            pistolCooldownLeft = (row["pistolCooldownLeft"] as? Number)?.toInt() ?: 0,
            buffTurnsLeft = (row["buffTurnsLeft"] as? Number)?.toInt() ?: 0,
            activeBuffLabel = buffLabel.ifBlank { null },
            damageReductionTurns = (row["damageReductionTurns"] as? Number)?.toInt() ?: 0,
            stealthTurnsLeft = (row["stealthTurnsLeft"] as? Number)?.toInt() ?: 0,
            auraBuffed = (row["auraBuffed"] as? Boolean) ?: false,
            kills = (row["kills"] as? Number)?.toInt() ?: 0,
            damageDealt = (row["damageDealt"] as? Number)?.toInt() ?: 0,
            ownerPlayerId = (row["ownerPlayerId"] as? String) ?: "PLAYER",
            ownerPlayerName = (row["ownerPlayerName"] as? String) ?: "",
            markedByTeam = (row["markedByTeam"] as? Number)?.toInt()?.let { if (it >= 0) it else null },
            meleeChargeBuffActive = (row["meleeChargeBuffActive"] as? Boolean) ?: false,
            bladeguardRerollBuffActive = (row["bladeguardRerollBuffActive"] as? Boolean) ?: false,
            legionaryWoundRerollBuffActive = (row["legionaryWoundRerollBuffActive"] as? Boolean) ?: false,
            unholyBloodshedActive = (row["unholyBloodshedActive"] as? Boolean) ?: false,
            darkPactApBuffActive = (row["darkPactApBuffActive"] as? Boolean) ?: false,
            darkPactRerollUsed = (row["darkPactRerollUsed"] as? Boolean) ?: false,
            brutalisChargeBuffActive = (row["brutalisChargeBuffActive"] as? Boolean) ?: false,
            brutalisAttackStacks = ((row["brutalisAttackStacks"] as? Number)?.toInt() ?: 0).coerceIn(0, 4),
            brutalisStackEarnedThisTurn = (row["brutalisStackEarnedThisTurn"] as? Boolean) ?: false,
            chaosSpawnBuffStacks = ((row["chaosSpawnBuffStacks"] as? Number)?.toInt() ?: 0).coerceIn(0, 2),
            chaosSpawnStackEarnedThisTurn = (row["chaosSpawnStackEarnedThisTurn"] as? Boolean) ?: false,
            attachedLeaderUid = (row["attachedLeaderUid"] as? String)?.ifBlank { null },
            bodyguardUid = (row["bodyguardUid"] as? String)?.ifBlank { null },
            isHero = (row["isHero"] as? Boolean) ?: tpl.isHero,
            hasFeelNoPain = (row["hasFeelNoPain"] as? Boolean) ?: (tpl.isHero || tpl.archetype == UnitArchetype.CAPTAIN_TITUS || tpl.archetype == UnitArchetype.TITUS_BLACKSHIELD || tpl.feelNoPainTarget != null),
            inheritedPassiveIds = asListSafe(row["inheritedPassiveIds"]).mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } },
            honourOfUltramarPendingRemoval = (row["honourOfUltramarPendingRemoval"] as? Boolean) ?: false,
            powerSwordProfile = (row["powerSwordProfile"] as? String)?.let { pName ->
                PowerSwordProfile.entries.firstOrNull { it.name == pName }
            } ?: PowerSwordProfile.STRIKE,
            chaosLordMeleeChoice = ((row["chaosLordMeleeChoice"] as? Number)?.toInt() ?: 0).coerceIn(0, 1),
            chaosLordGloryBuffActive = (row["chaosLordGloryBuffActive"] as? Boolean) ?: false,
            wrathNextTurnMoveBonusCm = (row["wrathNextTurnMoveBonusCm"] as? Number)?.toInt() ?: 0,
            wrathChargeBonusDice = (row["wrathChargeBonusDice"] as? Number)?.toInt() ?: 0,
            attackedCountThisEnemyTurn = (row["attackedCountThisEnemyTurn"] as? Number)?.toInt() ?: 0,
            wasChargedByEnemy = (row["wasChargedByEnemy"] as? Boolean) ?: false,
            titusXenosBaneActive = (row["titusXenosBaneActive"] as? Boolean) ?: false,
            titusBlackshieldAuraActive = (row["titusBlackshieldAuraActive"] as? Boolean) ?: false,
            titusBlackshieldMeleeStacks = ((row["titusBlackshieldMeleeStacks"] as? Number)?.toInt() ?: 0).coerceIn(0, 5),
            titusBlackshieldStacksThisTurn = ((row["titusBlackshieldStacksThisTurn"] as? Number)?.toInt() ?: 0).coerceIn(0, 2),
            deathwatchXenosBuffActive = (row["deathwatchXenosBuffActive"] as? Boolean) ?: false,
            innerCircleMeleeStacks = ((row["innerCircleMeleeStacks"] as? Number)?.toInt() ?: 0).coerceIn(0, 2),
            centurionRerollHit1sActive = (row["centurionRerollHit1sActive"] as? Boolean) ?: false,
            bioStimulusActiveThisTurn = (row["bioStimulusActiveThisTurn"] as? Boolean) ?: false,
            seededThisTurn = (row["seededThisTurn"] as? Boolean) ?: false,
            impaledTurnsLeft = ((row["impaledTurnsLeft"] as? Number)?.toInt() ?: 0).coerceAtLeast(0)
        )
    }

    private fun combatLogsToMapList(logs: List<CombatLogEntry>): List<Map<String, Any>> {
        return logs.map { entry ->
            mapOf(
                "id" to entry.id,
                "round" to entry.round,
                "faction" to entry.faction.name,
                "title" to entry.title,
                "subtitle" to entry.subtitle,
                "resultSummary" to entry.resultSummary,
                "isCounterOrFightFirst" to entry.isCounterOrFightFirst,
                "isSuccess" to entry.isSuccess,
                "steps" to entry.steps.map { s ->
                    mapOf(
                        "phaseName" to s.phaseName,
                        "stepLabel" to s.stepLabel,
                        "targetNeeded" to s.targetNeeded,
                        "rolled" to s.rolled,
                        "passed" to s.passed,
                        "failed" to s.failed,
                        "diceValues" to s.diceValues.take(30),
                        "note" to s.note,
                        "rerolls" to s.rerolls.take(30).map { rr ->
                            mapOf(
                                "dieIndex" to rr.dieIndex,
                                "originalValue" to rr.originalValue,
                                "newValue" to rr.newValue,
                                "passed" to rr.passed
                            )
                        }
                    )
                }
            )
        }
    }

    private fun parseCombatLogs(raw: Any?): List<CombatLogEntry> {
        val rawList = asListSafe(raw)
        if (rawList.isEmpty()) return emptyList()
        return rawList.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val stepRows = asListSafe(m["steps"]).mapNotNull { it as? Map<*, *> }
            val steps = stepRows.map { s ->
                val dice = asListSafe(s["diceValues"]).mapNotNull { (it as? Number)?.toInt() }
                val rerolls = asListSafe(s["rerolls"]).mapNotNull { it as? Map<*, *> }.map { rr ->
                    DiceRerollDetail(
                        dieIndex = (rr["dieIndex"] as? Number)?.toInt() ?: 0,
                        originalValue = (rr["originalValue"] as? Number)?.toInt() ?: 1,
                        newValue = (rr["newValue"] as? Number)?.toInt() ?: 1,
                        passed = (rr["passed"] as? Boolean) ?: false
                    )
                }
                DiceStepDetail(
                    phaseName = (s["phaseName"] as? String) ?: "ROLL",
                    stepLabel = (s["stepLabel"] as? String) ?: "",
                    targetNeeded = (s["targetNeeded"] as? Number)?.toInt() ?: 1,
                    rolled = (s["rolled"] as? Number)?.toInt() ?: 0,
                    passed = (s["passed"] as? Number)?.toInt() ?: 0,
                    failed = (s["failed"] as? Number)?.toInt() ?: 0,
                    diceValues = dice,
                    note = (s["note"] as? String) ?: "",
                    rerolls = rerolls
                )
            }
            val facRaw = (m["faction"] as? String) ?: Faction.MARINES.name
            CombatLogEntry(
                id = (m["id"] as? Number)?.toLong() ?: 0L,
                round = (m["round"] as? Number)?.toInt() ?: 1,
                faction = enumValues<Faction>().firstOrNull { it.name == facRaw } ?: Faction.MARINES,
                title = (m["title"] as? String) ?: "",
                subtitle = (m["subtitle"] as? String) ?: "",
                steps = steps,
                resultSummary = (m["resultSummary"] as? String) ?: "",
                isCounterOrFightFirst = (m["isCounterOrFightFirst"] as? Boolean) ?: false,
                isSuccess = (m["isSuccess"] as? Boolean) ?: true
            )
        }
    }

    fun serializeBattleToNativeMap(
        state: BattleUiState,
        templates: Map<String, UnitTemplate>,
        includeTemplates: Boolean = true
    ): Map<String, Any> {
        val unitsList = state.units.map { u -> unitToMap(u) }
        val reserveList = state.reserveUnits.map { u -> unitToMap(u) }
        val orderList = state.coopTurnOrder.map { p ->
            mapOf(
                "id" to p.id,
                "name" to p.name,
                "faction" to p.faction.name,
                "slotMode" to p.slotMode.name,
                "connectedClient" to p.connectedClient
            )
        }
        val summaryMap = state.summary?.let { sum ->
            mapOf(
                "winner" to sum.winner.name,
                "winnerLabel" to sum.winnerLabel,
                "playerWon" to sum.playerWon,
                "rounds" to sum.rounds,
                "playerKills" to sum.playerKills,
                "enemyKills" to sum.enemyKills,
                "totalDamageDealt" to sum.totalDamageDealt
            )
        }
        val movePreviewMap = state.movePreview?.let { mp ->
            mapOf(
                "targetX" to safeDouble(mp.targetX),
                "targetY" to safeDouble(mp.targetY),
                "distanceCm" to safeDouble(mp.distanceCm),
                "path" to mp.path.map { wp ->
                    mapOf("x" to safeDouble(wp.x), "y" to safeDouble(wp.y))
                }
            )
        }
        val chargePreviewMap = state.chargePreview?.let { cp ->
            mapOf(
                "targetUid" to cp.targetUid,
                "targetName" to cp.targetName,
                "distanceTiles" to safeDouble(cp.distanceTiles),
                "distanceCm" to safeDouble(cp.distanceCm),
                "requiredRoll" to cp.requiredRoll,
                "destinationX" to safeDouble(cp.destinationX),
                "destinationY" to safeDouble(cp.destinationY),
                "path" to cp.path.map { wp ->
                    mapOf("x" to safeDouble(wp.x), "y" to safeDouble(wp.y))
                }
            )
        }
        val targetPreviewMap = state.targetPreview?.let { tp ->
            mapOf(
                "targetUid" to tp.targetUid,
                "targetName" to tp.targetName,
                "hitChance" to tp.hitChance,
                "hitRollNeeded" to tp.hitRollNeeded,
                "woundRollNeeded" to tp.woundRollNeeded,
                "saveRollNeeded" to tp.saveRollNeeded,
                "usingInvuln" to tp.usingInvuln,
                "isMelee" to tp.isMelee,
                "weaponStrength" to tp.weaponStrength,
                "weaponAp" to tp.weaponAp,
                "targetToughness" to tp.targetToughness,
                "expectedTotalDamage" to tp.expectedTotalDamage,
                "attacksCount" to tp.attacksCount,
                "coverTag" to tp.coverTag.name,
                "weaponMode" to tp.weaponMode.name,
                "weaponName" to tp.weaponName,
                "sustainedHits" to tp.sustainedHits,
                "lethalHits" to tp.lethalHits,
                "rerollWoundOnes" to tp.rerollWoundOnes,
                "twinLinked" to tp.twinLinked,
                "meltaBonus" to tp.meltaBonus,
                "rapidFireBonus" to tp.rapidFireBonus,
                "antiFlyTriggered" to tp.antiFlyTriggered,
                "antiMonsterTriggered" to tp.antiMonsterTriggered,
                "antiVehicleTriggered" to tp.antiVehicleTriggered,
                "impaledTriggered" to tp.impaledTriggered,
                "antiNonMonsterVehicleTriggered" to tp.antiNonMonsterVehicleTriggered,
                "heavyApplied" to tp.heavyApplied,
                "cleaveBonus" to tp.cleaveBonus,
                "darkPactChoice" to tp.darkPactChoice.name,
                "markedBonusApplied" to tp.markedBonusApplied,
                "devastatingWounds" to tp.devastatingWounds,
                "torrent" to tp.torrent,
                "randomAttacksDice" to tp.randomAttacksDice,
                "ignoresCover" to tp.ignoresCover,
                "antiPsykerTriggered" to tp.antiPsykerTriggered,
                "feedingFrenzyHitBonus" to tp.feedingFrenzyHitBonus,
                "feedingFrenzyWoundBonus" to tp.feedingFrenzyWoundBonus,
                "bioStimulusApBonus" to tp.bioStimulusApBonus,
                "inRange" to tp.inRange,
                "hasLos" to tp.hasLos
            )
        }
        return buildMap {
            put("syncRevision", state.syncRevision)
            put("active", state.active)
            put("round", state.round)
            put("activeFaction", state.activeFaction.name)
            put("playerFaction", state.playerFaction.name)
            put("enemyFaction", state.enemyFaction.name)
            put("mapId", state.map.id)
            put("selectedUnitUid", state.selectedUnitUid ?: "")
            put("weaponMode", state.weaponMode.name)
            put("selectedDarkPact", state.selectedDarkPact.name)
            put("cmStepChoice", safeDouble(state.cmStepChoice))
            put("moveModeActive", state.moveModeActive)
            put("chargeModeActive", state.chargeModeActive)
            // Remote clients do not run local actionJob coroutines; never lock client UI with isAnimating = true.
            put("isAnimating", false)
            put("aiThinking", state.isAiThinking)
            put("coopMode", state.isCoopMode)
            put("activeCoopPlayerId", state.activeCoopPlayerId ?: "")
            put("activeCoopPlayerName", state.activeCoopPlayerName)
            put("coopTurnIndex", state.coopTurnIndex)
            put("playerKills", state.playerKills)
            put("enemyKills", state.enemyKills)
            put("units", unitsList)
            put("reserveUnits", reserveList)
            put("isDeploymentPhase", state.isDeploymentPhase)
            put("deploymentTurnPlayerId", state.deploymentTurnPlayerId ?: "")
            put("deploymentTurnPlayerName", state.deploymentTurnPlayerName)
            put("deploymentTeamIndex", state.deploymentTeamIndex)
            put("coopTurnOrder", orderList)
            if (includeTemplates && templates.isNotEmpty()) {
                put("templates", templatesToMapList(templates))
            }
            val overheadDiceStepMap = state.overheadDiceStep?.let { ods ->
                mapOf(
                    "id" to ods.id,
                    "worldX" to safeDouble(ods.worldX),
                    "worldY" to safeDouble(ods.worldY),
                    "unitName" to ods.unitName,
                    "attackerName" to ods.attackerName,
                    "defenderName" to ods.defenderName,
                    "weaponName" to ods.weaponName,
                    "weaponStatsSummary" to ods.weaponStatsSummary,
                    "tagsAndRerollsSummary" to ods.tagsAndRerollsSummary,
                    "isDefenderRoll" to ods.isDefenderRoll,
                    "stepIndex" to ods.stepIndex,
                    "totalSteps" to ods.totalSteps,
                    "isCounterAttack" to ods.isCounterAttack,
                    "durationMs" to ods.durationMs,
                    "step" to mapOf(
                        "phaseName" to ods.step.phaseName,
                        "stepLabel" to ods.step.stepLabel,
                        "targetNeeded" to ods.step.targetNeeded,
                        "rolled" to ods.step.rolled,
                        "passed" to ods.step.passed,
                        "failed" to ods.step.failed,
                        "diceValues" to ods.step.diceValues.take(30),
                        "note" to ods.step.note,
                        "rerolls" to ods.step.rerolls.take(30).map { rr ->
                            mapOf(
                                "dieIndex" to rr.dieIndex,
                                "originalValue" to rr.originalValue,
                                "newValue" to rr.newValue,
                                "passed" to rr.passed
                            )
                        }
                    )
                )
            }
            put("combatLogs", combatLogsToMapList(state.combatLogs.take(15)))
            overheadDiceStepMap?.let { put("overheadDiceStep", it) }
            movePreviewMap?.let { put("movePreview", it) }
            chargePreviewMap?.let { put("chargePreview", it) }
            targetPreviewMap?.let { put("targetPreview", it) }
            summaryMap?.let { put("summary", it) }
        }
    }

    fun applyBattleMapToState(
        battleMap: Map<String, Any?>,
        current: BattleUiState,
        fallbackTemplates: Map<String, UnitTemplate>? = null
    ): BattleUiState? {
        return try {
            val rawTemplates = asListSafe(battleMap["templates"])
            val baseTemplates = if (rawTemplates.isNotEmpty()) {
                parseTemplatesMapList(rawTemplates)
            } else {
                fallbackTemplates ?: DefaultCatalog.defaultTemplates.associateBy { it.id }
            }

            val mapId = (battleMap["mapId"] as? Number)?.toLong() ?: 1L
            val sectorMap = if (current.map.id == mapId) current.map else SectorMap(mapId, MapGenerator.generateSectorMap(mapId))

            val unitRows = asListSafe(battleMap["units"]).mapNotNull { it as? Map<*, *> }
            val units = unitRows.mapNotNull { parseBattleUnit(it, baseTemplates) }.filter { it.isAlive }

            val resRows = asListSafe(battleMap["reserveUnits"]).mapNotNull { it as? Map<*, *> }
            val reserveUnits = resRows.mapNotNull { parseBattleUnit(it, baseTemplates) }

            val orderRows = asListSafe(battleMap["coopTurnOrder"]).mapNotNull { it as? Map<*, *> }
            val turnOrder = orderRows.mapNotNull { row ->
                val id = row["id"] as? String ?: return@mapNotNull null
                val fRaw = (row["faction"] as? String) ?: Faction.MARINES.name
                val mRaw = (row["slotMode"] as? String) ?: CoopSlotMode.LAN_CLIENT.name
                CoopPlayer(
                    id = id,
                    name = (row["name"] as? String) ?: "Commander",
                    faction = enumValues<Faction>().firstOrNull { it.name == fRaw } ?: Faction.MARINES,
                    slotMode = enumValues<CoopSlotMode>().firstOrNull { it.name == mRaw } ?: CoopSlotMode.LAN_CLIENT,
                    connectedClient = (row["connectedClient"] as? Boolean) ?: false
                )
            }

            val sumRaw = battleMap["summary"] as? Map<*, *>
            val parsedSummary = if (sumRaw != null) {
                val wRaw = (sumRaw["winner"] as? String) ?: Faction.MARINES.name
                BattleSummary(
                    winner = enumValues<Faction>().firstOrNull { it.name == wRaw } ?: Faction.MARINES,
                    playerWon = (sumRaw["playerWon"] as? Boolean) ?: true,
                    rounds = (sumRaw["rounds"] as? Number)?.toInt() ?: 1,
                    playerKills = (sumRaw["playerKills"] as? Number)?.toInt() ?: 0,
                    enemyKills = (sumRaw["enemyKills"] as? Number)?.toInt() ?: 0,
                    totalDamageDealt = (sumRaw["totalDamageDealt"] as? Number)?.toInt() ?: 0,
                    winnerLabel = (sumRaw["winnerLabel"] as? String).orEmpty()
                )
            } else null

            val activeFacRaw = (battleMap["activeFaction"] as? String) ?: Faction.MARINES.name
            val playerFacRaw = (battleMap["playerFaction"] as? String) ?: Faction.MARINES.name
            val enemyFacRaw = (battleMap["enemyFaction"] as? String) ?: Faction.XENOS.name
            val selUid = (battleMap["selectedUnitUid"] as? String)?.ifBlank { null }
            val activePid = (battleMap["activeCoopPlayerId"] as? String)?.ifBlank { null }
            val selPos = units.firstOrNull { it.uid == selUid }?.pos

            val isDeploy = (battleMap["isDeploymentPhase"] as? Boolean) ?: false
            val deployPid = (battleMap["deploymentTurnPlayerId"] as? String)?.ifBlank { null }
            val deployPName = (battleMap["deploymentTurnPlayerName"] as? String).orEmpty()
            val deployTeam = (battleMap["deploymentTeamIndex"] as? Number)?.toInt() ?: 0
            val preservedReserveUid = if (isDeploy) {
                current.selectedReserveUnitUid?.takeIf { uid ->
                    reserveUnits.any { it.uid == uid && (deployPid == null || it.ownerPlayerId == deployPid) }
                } ?: reserveUnits.firstOrNull { deployPid == null || it.ownerPlayerId == deployPid }?.uid
            } else null
            val deployFocus = if (isDeploy) {
                GridPos(if (deployTeam == 0) 1 else MapGenerator.GRID_W - 2, MapGenerator.GRID_H / 2)
            } else null

            val parsedLogs = parseCombatLogs(battleMap["combatLogs"])
            val weaponModeRaw = (battleMap["weaponMode"] as? String) ?: WeaponMode.MAIN.name
            val parsedWeaponMode = enumValues<WeaponMode>().firstOrNull { it.name == weaponModeRaw } ?: WeaponMode.MAIN
            val darkPactRaw = (battleMap["selectedDarkPact"] as? String) ?: DarkPactChoice.NONE.name
            val parsedDarkPact = enumValues<DarkPactChoice>().firstOrNull { it.name == darkPactRaw } ?: DarkPactChoice.NONE
            val parsedCmStepChoice = (battleMap["cmStepChoice"] as? Number)?.toFloat() ?: 3f
            val parsedMoveMode = (battleMap["moveModeActive"] as? Boolean) ?: false
            val parsedChargeMode = (battleMap["chargeModeActive"] as? Boolean) ?: false

            // Guard human players against stale aiThinking flags
            val rawAiThinking = (battleMap["aiThinking"] as? Boolean) ?: false
            val activePlayerObj = turnOrder.firstOrNull { it.id == activePid }
            val parsedIsAiThinking = if (activePid != null && activePid != "AI" && activePlayerObj?.isAi == false) {
                false
            } else {
                rawAiThinking
            }

            val parsedMovePreview = (battleMap["movePreview"] as? Map<*, *>)?.let { mp ->
                val pathList = asListSafe(mp["path"]).mapNotNull { node ->
                    val nm = node as? Map<*, *> ?: return@mapNotNull null
                    val px = (nm["x"] as? Number)?.toFloat() ?: return@mapNotNull null
                    val py = (nm["y"] as? Number)?.toFloat() ?: return@mapNotNull null
                    WorldPos(px, py)
                }
                MovePreview(
                    targetX = (mp["targetX"] as? Number)?.toFloat() ?: 0f,
                    targetY = (mp["targetY"] as? Number)?.toFloat() ?: 0f,
                    distanceCm = (mp["distanceCm"] as? Number)?.toFloat() ?: 0f,
                    path = pathList
                )
            }
            val parsedChargePreview = (battleMap["chargePreview"] as? Map<*, *>)?.let { cp ->
                val uid = (cp["targetUid"] as? String)?.takeIf { it.isNotBlank() } ?: return@let null
                val pathList = asListSafe(cp["path"]).mapNotNull { node ->
                    val nm = node as? Map<*, *> ?: return@mapNotNull null
                    val px = (nm["x"] as? Number)?.toFloat() ?: return@mapNotNull null
                    val py = (nm["y"] as? Number)?.toFloat() ?: return@mapNotNull null
                    WorldPos(px, py)
                }
                ChargePreview(
                    targetUid = uid,
                    targetName = (cp["targetName"] as? String) ?: "",
                    distanceTiles = (cp["distanceTiles"] as? Number)?.toFloat() ?: 0f,
                    distanceCm = (cp["distanceCm"] as? Number)?.toFloat() ?: 0f,
                    requiredRoll = (cp["requiredRoll"] as? Number)?.toInt() ?: 2,
                    destinationX = (cp["destinationX"] as? Number)?.toFloat() ?: 0f,
                    destinationY = (cp["destinationY"] as? Number)?.toFloat() ?: 0f,
                    path = pathList
                )
            }
            val parsedTargetPreview = (battleMap["targetPreview"] as? Map<*, *>)?.let { tp ->
                val uid = (tp["targetUid"] as? String)?.takeIf { it.isNotBlank() } ?: return@let null
                val cRaw = (tp["coverTag"] as? String) ?: CoverTag.OPEN.name
                val mRaw = (tp["weaponMode"] as? String) ?: WeaponMode.MAIN.name
                val dpRaw = (tp["darkPactChoice"] as? String) ?: DarkPactChoice.NONE.name
                TargetPreview(
                    targetUid = uid,
                    targetName = (tp["targetName"] as? String) ?: "",
                    hitChance = (tp["hitChance"] as? Number)?.toInt() ?: 0,
                    hitRollNeeded = (tp["hitRollNeeded"] as? Number)?.toInt() ?: 3,
                    woundRollNeeded = (tp["woundRollNeeded"] as? Number)?.toInt() ?: 4,
                    saveRollNeeded = (tp["saveRollNeeded"] as? Number)?.toInt() ?: 4,
                    usingInvuln = (tp["usingInvuln"] as? Boolean) ?: false,
                    isMelee = (tp["isMelee"] as? Boolean) ?: false,
                    weaponStrength = (tp["weaponStrength"] as? Number)?.toInt() ?: 4,
                    weaponAp = (tp["weaponAp"] as? Number)?.toInt() ?: 0,
                    targetToughness = (tp["targetToughness"] as? Number)?.toInt() ?: 4,
                    expectedTotalDamage = (tp["expectedTotalDamage"] as? Number)?.toInt() ?: 0,
                    attacksCount = (tp["attacksCount"] as? Number)?.toInt() ?: 1,
                    coverTag = enumValues<CoverTag>().firstOrNull { it.name == cRaw } ?: CoverTag.OPEN,
                    weaponMode = enumValues<WeaponMode>().firstOrNull { it.name == mRaw } ?: WeaponMode.MAIN,
                    weaponName = (tp["weaponName"] as? String) ?: "",
                    sustainedHits = (tp["sustainedHits"] as? Number)?.toInt() ?: 0,
                    lethalHits = (tp["lethalHits"] as? Boolean) ?: false,
                    rerollWoundOnes = (tp["rerollWoundOnes"] as? Boolean) ?: false,
                    twinLinked = (tp["twinLinked"] as? Boolean) ?: false,
                    meltaBonus = (tp["meltaBonus"] as? Number)?.toInt() ?: 0,
                    rapidFireBonus = (tp["rapidFireBonus"] as? Number)?.toInt() ?: 0,
                    antiFlyTriggered = (tp["antiFlyTriggered"] as? Boolean) ?: false,
                    antiMonsterTriggered = (tp["antiMonsterTriggered"] as? Boolean) ?: false,
                    antiVehicleTriggered = (tp["antiVehicleTriggered"] as? Boolean) ?: false,
                    impaledTriggered = (tp["impaledTriggered"] as? Boolean) ?: false,
                    antiNonMonsterVehicleTriggered = (tp["antiNonMonsterVehicleTriggered"] as? Boolean) ?: false,
                    heavyApplied = (tp["heavyApplied"] as? Boolean) ?: false,
                    cleaveBonus = (tp["cleaveBonus"] as? Number)?.toInt() ?: 0,
                    darkPactChoice = enumValues<DarkPactChoice>().firstOrNull { it.name == dpRaw } ?: DarkPactChoice.NONE,
                    markedBonusApplied = (tp["markedBonusApplied"] as? Boolean) ?: false,
                    devastatingWounds = (tp["devastatingWounds"] as? Boolean) ?: false,
                    torrent = (tp["torrent"] as? Boolean) ?: false,
                    randomAttacksDice = (tp["randomAttacksDice"] as? Number)?.toInt() ?: 0,
                    ignoresCover = (tp["ignoresCover"] as? Boolean) ?: false,
                    antiPsykerTriggered = (tp["antiPsykerTriggered"] as? Boolean) ?: false,
                    feedingFrenzyHitBonus = (tp["feedingFrenzyHitBonus"] as? Boolean) ?: false,
                    feedingFrenzyWoundBonus = (tp["feedingFrenzyWoundBonus"] as? Boolean) ?: false,
                    bioStimulusApBonus = (tp["bioStimulusApBonus"] as? Boolean) ?: false,
                    inRange = (tp["inRange"] as? Boolean) ?: true,
                    hasLos = (tp["hasLos"] as? Boolean) ?: true
                )
            }

            val parsedOverheadDiceStep = (battleMap["overheadDiceStep"] as? Map<*, *>)?.let { om ->
                val sm = om["step"] as? Map<*, *>
                if (sm == null) null else {
                    val dice = asListSafe(sm["diceValues"]).mapNotNull { (it as? Number)?.toInt() }
                    val rerolls = asListSafe(sm["rerolls"]).mapNotNull { it as? Map<*, *> }.map { rr ->
                        DiceRerollDetail(
                            dieIndex = (rr["dieIndex"] as? Number)?.toInt() ?: 0,
                            originalValue = (rr["originalValue"] as? Number)?.toInt() ?: 1,
                            newValue = (rr["newValue"] as? Number)?.toInt() ?: 1,
                            passed = (rr["passed"] as? Boolean) ?: false
                        )
                    }
                    OverheadDiceStep(
                        id = (om["id"] as? Number)?.toLong() ?: 0L,
                        worldX = (om["worldX"] as? Number)?.toFloat() ?: 0f,
                        worldY = (om["worldY"] as? Number)?.toFloat() ?: 0f,
                        unitName = (om["unitName"] as? String) ?: "",
                        attackerName = (om["attackerName"] as? String) ?: "",
                        defenderName = (om["defenderName"] as? String) ?: "",
                        weaponName = (om["weaponName"] as? String) ?: "",
                        weaponStatsSummary = (om["weaponStatsSummary"] as? String) ?: "",
                        tagsAndRerollsSummary = (om["tagsAndRerollsSummary"] as? String) ?: "",
                        isDefenderRoll = (om["isDefenderRoll"] as? Boolean) ?: false,
                        step = DiceStepDetail(
                            phaseName = (sm["phaseName"] as? String) ?: "ROLL",
                            stepLabel = (sm["stepLabel"] as? String) ?: "",
                            targetNeeded = (sm["targetNeeded"] as? Number)?.toInt() ?: 1,
                            rolled = (sm["rolled"] as? Number)?.toInt() ?: 0,
                            passed = (sm["passed"] as? Number)?.toInt() ?: 0,
                            failed = (sm["failed"] as? Number)?.toInt() ?: 0,
                            diceValues = dice,
                            note = (sm["note"] as? String) ?: "",
                            rerolls = rerolls
                        ),
                        stepIndex = (om["stepIndex"] as? Number)?.toInt() ?: 1,
                        totalSteps = (om["totalSteps"] as? Number)?.toInt() ?: 1,
                        isCounterAttack = (om["isCounterAttack"] as? Boolean) ?: false,
                        durationMs = (om["durationMs"] as? Number)?.toLong() ?: 3000L
                    )
                }
            }

            current.copy(
                active = (battleMap["active"] as? Boolean) ?: true,
                round = (battleMap["round"] as? Number)?.toInt() ?: 1,
                activeFaction = enumValues<Faction>().firstOrNull { it.name == activeFacRaw } ?: Faction.MARINES,
                playerFaction = enumValues<Faction>().firstOrNull { it.name == playerFacRaw } ?: Faction.MARINES,
                enemyFaction = enumValues<Faction>().firstOrNull { it.name == enemyFacRaw } ?: Faction.XENOS,
                map = sectorMap,
                units = units,
                reserveUnits = reserveUnits,
                isDeploymentPhase = isDeploy,
                deploymentTurnPlayerId = deployPid,
                deploymentTurnPlayerName = deployPName,
                deploymentTeamIndex = deployTeam,
                selectedReserveUnitUid = preservedReserveUid,
                selectedUnitUid = selUid,
                weaponMode = parsedWeaponMode,
                selectedDarkPact = parsedDarkPact,
                cmStepChoice = parsedCmStepChoice,
                // Always keep client controls unlocked; host serializes action execution via remoteActionQueue.
                isAnimating = false,
                isAiThinking = parsedIsAiThinking,
                isCoopMode = (battleMap["coopMode"] as? Boolean) ?: true,
                activeCoopPlayerId = activePid,
                activeCoopPlayerName = (battleMap["activeCoopPlayerName"] as? String) ?: "",
                coopTurnIndex = (battleMap["coopTurnIndex"] as? Number)?.toInt() ?: 0,
                playerKills = (battleMap["playerKills"] as? Number)?.toInt() ?: 0,
                enemyKills = (battleMap["enemyKills"] as? Number)?.toInt() ?: 0,
                coopTurnOrder = turnOrder,
                summary = parsedSummary,
                combatLogs = parsedLogs,
                overheadDiceStep = parsedOverheadDiceStep,
                focusGridPos = when {
                    isDeploy && (!current.isDeploymentPhase || current.deploymentTeamIndex != deployTeam) -> deployFocus
                    current.autoFocusCamera && selPos != null -> selPos
                    else -> current.focusGridPos
                },
                moveModeActive = parsedMoveMode,
                movePreview = parsedMovePreview,
                chargeModeActive = parsedChargeMode,
                chargePreview = parsedChargePreview,
                targetPreview = parsedTargetPreview,
                syncRevision = (battleMap["syncRevision"] as? Number)?.toLong() ?: 0L
            )
        } catch (e: Exception) {
            Log.w("OnlineCoopRepo", "Failed to apply RTDB battle snapshot", e)
            null
        }
    }
}

object RtdbEndpointResolver {
    enum class ProbeStatus { ALIVE, NOT_FOUND, NETWORK_ERROR }

    fun normalizeRtdbUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun isCompleteRtdbUrl(raw: String): Boolean {
        val normalized = normalizeRtdbUrl(raw)
        if (!normalized.startsWith("https://", ignoreCase = true)) return false
        val host = normalized.removePrefix("https://")
            .substringBefore('/')
            .substringBefore(':')
            .lowercase()
        if (host.isBlank()) return false
        val labels = host.split('.').filter { it.isNotBlank() }
        return when {
            host == "firebasedatabase.app" || host == "firebaseio.com" -> false
            host.endsWith(".firebasedatabase.app") -> labels.size >= 4
            host.endsWith(".firebaseio.com") -> labels.size >= 3
            else -> labels.size >= 3
        }
    }

    fun defaultRegionCandidates(projectId: String): List<String> {
        val cleanId = projectId.trim()
        if (cleanId.isBlank()) return emptyList()
        return listOf(
            "https://$cleanId-default-rtdb.asia-southeast1.firebasedatabase.app",
            "https://$cleanId-default-rtdb.firebaseio.com",
            "https://$cleanId-default-rtdb.europe-west1.firebasedatabase.app",
            "https://$cleanId.firebaseio.com"
        )
    }

    suspend fun probeEndpoint(baseUrl: String): ProbeStatus = withContext(Dispatchers.IO) {
        val clean = normalizeRtdbUrl(baseUrl)
        if (!isCompleteRtdbUrl(clean)) return@withContext ProbeStatus.NOT_FOUND
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("$clean/.json?shallow=true").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
                instanceFollowRedirects = false
            }
            when (conn.responseCode) {
                200, 401, 403 -> ProbeStatus.ALIVE
                404, 410, 423 -> ProbeStatus.NOT_FOUND
                else -> ProbeStatus.NETWORK_ERROR
            }
        } catch (_: Exception) {
            ProbeStatus.NETWORK_ERROR
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}

class OnlineCoopRepository private constructor(
    private val appContext: Context?,
    injectedRtdb: FirebaseDatabase?,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(context.applicationContext, null, Firebase.auth)
    constructor(rtdb: FirebaseDatabase, auth: FirebaseAuth = Firebase.auth) : this(null, rtdb, auth)

    companion object {
        private const val TAG = "OnlineCoopRepo"
        private const val ROOT_ROOMS = "rooms"
        private const val ROOT_USER_ROOMS = "userRooms"
        private const val PREFS_RTDB_DISCOVERY = "rtdb_discovery_cache"

        fun resolveRealtimeDatabase(context: Context): FirebaseDatabase {
            val appCtx = context.applicationContext
            val configuredUrl = runCatching {
                appCtx.getString(R.string.firebase_rtdb_url).trim()
            }.getOrDefault("")
            if (RtdbEndpointResolver.isCompleteRtdbUrl(configuredUrl)) {
                return FirebaseDatabase.getInstance(RtdbEndpointResolver.normalizeRtdbUrl(configuredUrl))
            }
            val options = runCatching { FirebaseApp.getInstance().options }.getOrNull()
            val optionUrl = options?.databaseUrl?.trim().orEmpty()
            if (RtdbEndpointResolver.isCompleteRtdbUrl(optionUrl)) {
                return FirebaseDatabase.getInstance(RtdbEndpointResolver.normalizeRtdbUrl(optionUrl))
            }
            val projectId = options?.projectId?.trim().orEmpty()
            if (projectId.isNotBlank()) {
                val cachedUrl = appCtx.getSharedPreferences(PREFS_RTDB_DISCOVERY, Context.MODE_PRIVATE)
                    .getString("url_$projectId", null)
                    .orEmpty()
                if (RtdbEndpointResolver.isCompleteRtdbUrl(cachedUrl)) {
                    return FirebaseDatabase.getInstance(cachedUrl)
                }
                return FirebaseDatabase.getInstance("https://$projectId-default-rtdb.asia-southeast1.firebasedatabase.app")
            }
            return Firebase.database
        }
    }

    private val resolveMutex = Mutex()
    @Volatile
    private var resolvedDb: FirebaseDatabase? = injectedRtdb

    private suspend fun ensureDatabase(): FirebaseDatabase {
        resolvedDb?.let { return it }
        return resolveMutex.withLock {
            resolvedDb?.let { return@withLock it }
            val ctx = appContext ?: return@withLock Firebase.database.also { resolvedDb = it }
            val configuredRaw = runCatching { ctx.getString(R.string.firebase_rtdb_url).trim() }.getOrDefault("")
            val options = runCatching { FirebaseApp.getInstance().options }.getOrNull()
            val optionRaw = options?.databaseUrl?.trim().orEmpty()
            val projectId = options?.projectId?.trim().orEmpty()
            val prefs = ctx.getSharedPreferences(PREFS_RTDB_DISCOVERY, Context.MODE_PRIVATE)

            val explicitUrl = when {
                RtdbEndpointResolver.isCompleteRtdbUrl(configuredRaw) -> RtdbEndpointResolver.normalizeRtdbUrl(configuredRaw)
                RtdbEndpointResolver.isCompleteRtdbUrl(optionRaw) -> RtdbEndpointResolver.normalizeRtdbUrl(optionRaw)
                else -> ""
            }
            if (explicitUrl.isNotBlank()) {
                when (RtdbEndpointResolver.probeEndpoint(explicitUrl)) {
                    RtdbEndpointResolver.ProbeStatus.ALIVE,
                    RtdbEndpointResolver.ProbeStatus.NETWORK_ERROR -> {
                        val db = FirebaseDatabase.getInstance(explicitUrl)
                        resolvedDb = db
                        return@withLock db
                    }
                    RtdbEndpointResolver.ProbeStatus.NOT_FOUND -> {
                        throw IllegalStateException(
                            "ไม่พบ Firebase Realtime Database ที่ $explicitUrl (404) กรุณาตรวจสอบ URL เต็มใน Firebase Console"
                        )
                    }
                }
            }

            // Check cached discovered URL first
            if (projectId.isNotBlank()) {
                val cachedUrl = prefs.getString("url_$projectId", null).orEmpty()
                if (RtdbEndpointResolver.isCompleteRtdbUrl(cachedUrl)) {
                    when (RtdbEndpointResolver.probeEndpoint(cachedUrl)) {
                        RtdbEndpointResolver.ProbeStatus.ALIVE,
                        RtdbEndpointResolver.ProbeStatus.NETWORK_ERROR -> {
                            val db = FirebaseDatabase.getInstance(cachedUrl)
                            resolvedDb = db
                            return@withLock db
                        }
                        RtdbEndpointResolver.ProbeStatus.NOT_FOUND -> {
                            prefs.edit().remove("url_$projectId").apply()
                        }
                    }
                }
            }

            val candidates = RtdbEndpointResolver.defaultRegionCandidates(projectId)
            if (candidates.isEmpty()) {
                val db = Firebase.database
                resolvedDb = db
                return@withLock db
            }

            val probes = coroutineScope {
                candidates.map { url ->
                    async(Dispatchers.IO) { url to RtdbEndpointResolver.probeEndpoint(url) }
                }.awaitAll()
            }
            val liveUrl = probes.firstOrNull { it.second == RtdbEndpointResolver.ProbeStatus.ALIVE }?.first
            if (liveUrl != null) {
                prefs.edit().putString("url_$projectId", liveUrl).apply()
                Log.i(TAG, "Auto-discovered live RTDB endpoint: $liveUrl")
                val db = FirebaseDatabase.getInstance(liveUrl)
                resolvedDb = db
                return@withLock db
            }

            val anyNetworkError = probes.any { it.second == RtdbEndpointResolver.ProbeStatus.NETWORK_ERROR }
            if (anyNetworkError) {
                throw IllegalStateException(
                    "ไม่สามารถเชื่อมต่อ Firebase Realtime Database ได้ กรุณาตรวจสอบอินเทอร์เน็ตแล้วลองอีกครั้ง"
                )
            }

            val bareHint = if (configuredRaw.isNotBlank() && !RtdbEndpointResolver.isCompleteRtdbUrl(configuredRaw)) {
                "ค่า firebase_rtdb_url ($configuredRaw) ไม่มีชื่อฐานข้อมูลและโซนนำหน้า "
            } else {
                ""
            }
            throw IllegalStateException(
                "${bareHint}ไม่พบ Realtime Database ในโปรเจกต์ $projectId (404) กรุณาสร้าง Realtime Database ใน Firebase Console และใส่ URL เต็ม (เช่น https://$projectId-default-rtdb.asia-southeast1.firebasedatabase.app)"
            )
        }
    }

    private val rtdb: FirebaseDatabase
        get() = resolvedDb ?: error("RTDB not yet initialized")

    private fun roomsRoot(db: FirebaseDatabase): DatabaseReference = db.getReference(ROOT_ROOMS)
    private fun userRoomsRoot(db: FirebaseDatabase): DatabaseReference = db.getReference(ROOT_USER_ROOMS)
    private fun roomRef(db: FirebaseDatabase, roomCode: String): DatabaseReference = roomsRoot(db).child(roomCode)
    private fun userRoomRef(db: FirebaseDatabase, uid: String, roomCode: String): DatabaseReference = userRoomsRoot(db).child(uid).child(roomCode)

    private fun roomRef(roomCode: String): DatabaseReference = roomsRoot(rtdb).child(roomCode)
    private fun userRoomRef(uid: String, roomCode: String): DatabaseReference = userRoomsRoot(rtdb).child(uid).child(roomCode)

    private var activeDisconnectCode: String? = null
    private var activeDisconnectUid: String? = null
    private var activeDisconnectSlot: String? = null
    private var activeDisconnectHost: Boolean = false
    private var activeDisconnectIsLobby: Boolean = true
    private var connectedListener: ValueEventListener? = null

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Must sign in before using Online Co-op.")
    }

    fun attachDisconnectCleanup(
        roomCode: String,
        slotId: String,
        isHost: Boolean,
        isLobby: Boolean
    ) {
        val db = resolvedDb ?: return
        val uid = auth.currentUser?.uid ?: return
        if (roomCode.isBlank()) return
        val unchanged = activeDisconnectCode == roomCode &&
            activeDisconnectUid == uid &&
            activeDisconnectSlot == slotId &&
            activeDisconnectHost == isHost &&
            activeDisconnectIsLobby == isLobby &&
            connectedListener != null
        if (unchanged) return

        detachDisconnectCleanup(cancelRemote = false)
        activeDisconnectCode = roomCode
        activeDisconnectUid = uid
        activeDisconnectSlot = slotId
        activeDisconnectHost = isHost
        activeDisconnectIsLobby = isLobby

        val connRef = db.getReference(".info/connected")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) ?: false
                if (!connected || activeDisconnectCode != roomCode) return
                registerOnDisconnectHandlers(
                    db = db,
                    roomCode = roomCode,
                    uid = uid,
                    slotId = slotId,
                    isHost = isHost,
                    isLobby = isLobby
                )
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, ".info/connected listener cancelled: ${error.message}")
            }
        }
        connectedListener = listener
        connRef.addValueEventListener(listener)
    }

    fun saveLocalSession(session: SavedOnlineSession) {
        OnlineReconnectStore.save(appContext, session)
    }

    fun loadLocalSession(userId: String): SavedOnlineSession? =
        OnlineReconnectStore.load(appContext, userId)

    fun clearLocalSession(userId: String, onlyIfRoomCode: String? = null) {
        OnlineReconnectStore.clear(appContext, userId, onlyIfRoomCode)
    }

    fun observeConnectionStatus(): Flow<Boolean> = callbackFlow {
        var ref: DatabaseReference? = null
        var listener: ValueEventListener? = null
        val initJob = launch {
            val db = try {
                ensureDatabase()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                trySend(false)
                return@launch
            }
            val connRef = db.getReference(".info/connected")
            ref = connRef
            val vListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    trySend(snapshot.getValue(Boolean::class.java) ?: false)
                }

                override fun onCancelled(error: DatabaseError) {
                    trySend(false)
                }
            }
            listener = vListener
            connRef.addValueEventListener(vListener)
        }
        awaitClose {
            initJob.cancel()
            listener?.let { l -> ref?.removeEventListener(l) }
        }
    }

    suspend fun findReconnectCandidate(
        userId: String,
        savedSession: SavedOnlineSession? = loadLocalSession(userId)
    ): ReconnectPromptInfo? {
        if (userId.isBlank()) return null
        return try {
            val db = ensureDatabase()
            val candidateCodes = linkedSetOf<String>()
            savedSession?.takeIf { it.userId == userId && it.roomCode.isNotBlank() }?.let {
                candidateCodes.add(it.roomCode)
            }
            val userSnap = runCatching { userRoomsRoot(db).child(userId).get().await() }.getOrNull()
            if (userSnap != null) {
                for (child in userSnap.children) {
                    child.key?.takeIf { it.isNotBlank() }?.let { candidateCodes.add(it) }
                }
            }
            val nowSec = System.currentTimeMillis() / 1000L
            val candidates = mutableListOf<Pair<Long, ReconnectPromptInfo>>()
            for (code in candidateCodes) {
                val roomSnap = runCatching { roomRef(db, code).get().await() }.getOrNull() ?: continue
                if (!roomSnap.exists()) {
                    runCatching { userRoomRef(db, userId, code).removeValue() }
                    clearLocalSession(userId, onlyIfRoomCode = code)
                    continue
                }
                val parsed = parseRoomSnapshot(roomSnap) ?: continue
                val fallbackSlot = savedSession?.takeIf { it.roomCode == code }?.slotId
                val prompt = buildReconnectPromptFromSnapshot(
                    userId = userId,
                    snap = parsed,
                    fallbackSlotId = fallbackSlot,
                    nowSeconds = nowSec
                )
                if (prompt == null) {
                    if (parsed.status == "FINISHED" ||
                        (parsed.hostUid != userId && userId !in parsed.memberUids && parsed.playerUids.values.none { it == userId })
                    ) {
                        clearLocalSession(userId, onlyIfRoomCode = code)
                    }
                    continue
                }
                val updatedMs = RtdbBattleCodec.parseEpochMillis(roomSnap.child("updatedAt").value)
                candidates.add(updatedMs to prompt)
            }
            // Prefer ACTIVE battles first, then saved room code, then most recently updated
            candidates.sortedWith(
                compareByDescending<Pair<Long, ReconnectPromptInfo>> { it.second.status == "ACTIVE" }
                    .thenByDescending { savedSession != null && it.second.roomCode == savedSession.roomCode }
                    .thenByDescending { it.first }
            ).firstOrNull()?.second
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "findReconnectCandidate skipped: ${e.message}")
            null
        }
    }

    private fun registerOnDisconnectHandlers(
        db: FirebaseDatabase,
        roomCode: String,
        uid: String,
        slotId: String,
        isHost: Boolean,
        isLobby: Boolean
    ) {
        val rRef = roomRef(db, roomCode)
        val uRef = userRoomRef(db, uid, roomCode)
        // Cancel any destructive whole-room / userRooms removals so players can always reconnect after unexpected drops.
        rRef.onDisconnect().cancel()
        uRef.onDisconnect().cancel()
        rRef.child("members").child(uid).onDisconnect().cancel()
        rRef.child("memberUids").child(uid).onDisconnect().cancel()
        if (slotId.isNotBlank()) {
            rRef.child("players").child(slotId).child("uid").onDisconnect().cancel()
        }

        // On unexpected socket disconnect, mark player offline & clear heartbeat while keeping slot/room intact for Reconnect.
        rRef.child("members").child(uid).child("online").onDisconnect().setValue(false)
        rRef.child("heartbeats").child(uid).onDisconnect().removeValue()
        if (slotId.isNotBlank()) {
            rRef.child("players").child(slotId).child("connectedClient").onDisconnect().setValue(false)
        }

        // Refresh live online markers immediately when socket connects / reconnects.
        rRef.child("members").child(uid).updateChildren(
            mapOf(
                "uid" to uid,
                "playerId" to slotId.ifBlank { if (isHost) "p1" else "p2" },
                "isHost" to isHost,
                "online" to true,
                "lastSeen" to ServerValue.TIMESTAMP
            )
        )
        rRef.child("memberUids").child(uid).setValue(true)
        rRef.child("heartbeats").child(uid).setValue(ServerValue.TIMESTAMP)
        uRef.setValue(true)
        if (slotId.isNotBlank()) {
            rRef.child("players").child(slotId).child("connectedClient").setValue(true)
        }
    }

    fun detachDisconnectCleanup(cancelRemote: Boolean = true) {
        val db = resolvedDb
        connectedListener?.let { listener ->
            if (db != null) {
                runCatching { db.getReference(".info/connected").removeEventListener(listener) }
            }
        }
        connectedListener = null

        val code = activeDisconnectCode
        val uid = activeDisconnectUid
        val slot = activeDisconnectSlot
        activeDisconnectCode = null
        activeDisconnectUid = null
        activeDisconnectSlot = null
        activeDisconnectHost = false

        if (cancelRemote && db != null && !code.isNullOrBlank() && !uid.isNullOrBlank()) {
            val rRef = roomRef(db, code)
            val uRef = userRoomRef(db, uid, code)
            runCatching { rRef.onDisconnect().cancel() }
            runCatching { uRef.onDisconnect().cancel() }
            runCatching { rRef.child("members").child(uid).onDisconnect().cancel() }
            runCatching { rRef.child("members").child(uid).child("online").onDisconnect().cancel() }
            runCatching { rRef.child("memberUids").child(uid).onDisconnect().cancel() }
            runCatching { rRef.child("heartbeats").child(uid).onDisconnect().cancel() }
            if (!slot.isNullOrBlank()) {
                runCatching { rRef.child("players").child(slot).child("connectedClient").onDisconnect().cancel() }
                runCatching { rRef.child("players").child(slot).child("uid").onDisconnect().cancel() }
            }
        }
    }

    fun observeMyRooms(userId: String): Flow<List<OnlineRoomSummary>> = callbackFlow {
        var indexRef: DatabaseReference? = null
        var indexListener: ValueEventListener? = null
        val roomListeners = mutableMapOf<String, ValueEventListener>()
        val summariesByCode = mutableMapOf<String, OnlineRoomSummary>()

        fun emitCurrent() {
            val sorted = summariesByCode.values
                .sortedByDescending { it.updatedAtMs }
            trySend(sorted)
        }

        val initJob = launch {
            val db = try {
                ensureDatabase()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                close(e)
                return@launch
            }

            val ref = userRoomsRoot(db).child(userId)
            indexRef = ref
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val desiredCodes = snapshot.children.mapNotNull { it.key }.toSet()

                    // Remove listeners for rooms no longer in userRooms/{uid}
                    val removed = roomListeners.keys.filterNot { it in desiredCodes }
                    for (code in removed) {
                        roomListeners.remove(code)?.let { roomListener ->
                            roomRef(db, code).removeEventListener(roomListener)
                        }
                        summariesByCode.remove(code)
                    }

                    // Attach ValueEventListener (onValue) for each roomCode
                    for (code in desiredCodes) {
                        if (code in roomListeners) continue
                        val roomListener = object : ValueEventListener {
                            override fun onDataChange(roomSnap: DataSnapshot) {
                                if (!roomSnap.exists()) {
                                    summariesByCode.remove(code)
                                    emitCurrent()
                                    runCatching { userRoomRef(db, userId, code).removeValue() }
                                    return
                                }
                                val parsed = parseRoomSummary(roomSnap)
                                if (parsed != null && userId in parsed.memberUids) {
                                    summariesByCode[code] = parsed
                                } else {
                                    summariesByCode.remove(code)
                                    if (parsed != null && userId !in parsed.memberUids) {
                                        runCatching { userRoomRef(db, userId, code).removeValue() }
                                    }
                                }
                                emitCurrent()
                            }

                            override fun onCancelled(error: DatabaseError) {
                                Log.w(TAG, "Room summary listener cancelled for #$code: ${error.message}")
                                summariesByCode.remove(code)
                                emitCurrent()
                            }
                        }
                        roomListeners[code] = roomListener
                        roomRef(db, code).addValueEventListener(roomListener)
                    }

                    if (desiredCodes.isEmpty()) {
                        emitCurrent()
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    if (auth.currentUser?.uid == userId) {
                        close(error.toException())
                    } else {
                        trySend(emptyList())
                    }
                }
            }
            indexListener = listener
            ref.addValueEventListener(listener)
        }

        awaitClose {
            initJob.cancel()
            val db = resolvedDb
            indexListener?.let { listener ->
                indexRef?.removeEventListener(listener)
            }
            if (db != null) {
                roomListeners.forEach { (code, listener) ->
                    roomRef(db, code).removeEventListener(listener)
                }
            }
            roomListeners.clear()
            summariesByCode.clear()
        }
    }

    fun observeRoom(roomCode: String): Flow<OnlineRoomSnapshot?> = callbackFlow {
        var ref: DatabaseReference? = null
        var valueListener: ValueEventListener? = null
        var memberListener: ChildEventListener? = null

        val initJob = launch {
            val db = try {
                ensureDatabase()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                close(e)
                return@launch
            }
            val rRef = roomRef(db, roomCode)
            ref = rRef
            runCatching { rRef.keepSynced(true) }

            val vListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) {
                        trySend(null)
                    } else {
                        trySend(parseRoomSnapshot(snapshot))
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.w(TAG, "observeRoom(#$roomCode) cancelled: ${error.message}")
                    close(error.toException())
                }
            }
            val mListener = object : ChildEventListener {
                override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                    Log.d(TAG, "Room #$roomCode member joined/online: ${snapshot.key}")
                }

                override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                    Log.d(TAG, "Room #$roomCode member updated: ${snapshot.key}")
                }

                override fun onChildRemoved(snapshot: DataSnapshot) {
                    Log.d(TAG, "Room #$roomCode member disconnected/removed: ${snapshot.key}")
                }

                override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit

                override fun onCancelled(error: DatabaseError) = Unit
            }
            valueListener = vListener
            memberListener = mListener
            rRef.addValueEventListener(vListener)
            rRef.child("members").addChildEventListener(mListener)
        }

        awaitClose {
            initJob.cancel()
            val rRef = ref
            if (rRef != null) {
                valueListener?.let { rRef.removeEventListener(it) }
                memberListener?.let { rRef.child("members").removeEventListener(it) }
                runCatching { rRef.keepSynced(false) }
            }
        }
    }

    fun observeRoomActions(roomCode: String, hostUid: String): Flow<List<OnlineClientAction>> = callbackFlow {
        var actionsQuery: com.google.firebase.database.Query? = null
        var childListener: ChildEventListener? = null
        val actionsMap = linkedMapOf<String, Pair<Long, OnlineClientAction>>()

        fun emitSorted() {
            val sorted = actionsMap.entries
                .sortedWith(compareBy({ it.value.first }, { it.key }))
                .map { it.value.second }
            trySend(sorted)
        }

        val initJob = launch {
            val db = try {
                ensureDatabase()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                close(e)
                return@launch
            }
            val query = roomRef(db, roomCode).child("actions").orderByChild("createdAt")
            actionsQuery = query
            val cListener = object : ChildEventListener {
                override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                    val parsed = parseClientAction(snapshot) ?: return
                    if (parsed.hostUid == hostUid) {
                        val createdMs = RtdbBattleCodec.parseEpochMillis(snapshot.child("createdAt").value)
                        actionsMap[parsed.actionId] = createdMs to parsed
                        emitSorted()
                    }
                }

                override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                    val parsed = parseClientAction(snapshot) ?: return
                    if (parsed.hostUid == hostUid) {
                        val createdMs = RtdbBattleCodec.parseEpochMillis(snapshot.child("createdAt").value)
                        actionsMap[parsed.actionId] = createdMs to parsed
                        emitSorted()
                    }
                }

                override fun onChildRemoved(snapshot: DataSnapshot) {
                    val id = snapshot.key ?: return
                    if (actionsMap.remove(id) != null) {
                        emitSorted()
                    }
                }

                override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit

                override fun onCancelled(error: DatabaseError) {
                    if (auth.currentUser?.uid == hostUid) {
                        close(error.toException())
                    }
                }
            }
            childListener = cListener
            query.addChildEventListener(cListener)
        }

        awaitClose {
            initJob.cancel()
            childListener?.let { actionsQuery?.removeEventListener(it) }
            actionsMap.clear()
        }
    }

    suspend fun createOnlineRoom(
        hostName: String,
        initialPlayers: List<CoopPlayer>,
        initialUnits: List<CoopRosterUnit>,
        spawnAiIfSameFaction: Boolean,
        pointLimit: Int = 1000,
        templates: Map<String, UnitTemplate> = emptyMap()
    ): Result<String> {
        return try {
            val db = ensureDatabase()
            val uid = requireUserId()
            CoroutineScope(Dispatchers.IO).launch {
                sweepHostedEmptyRooms(db, uid)
            }

            val cleanHostName = hostName.trim().ifBlank { "Commander 1" }.take(24)
            val roomCode = Random.nextInt(100000, 999999).toString()

            val playersMap = playersToRtdbMap(
                players = initialPlayers.take(4).map { p ->
                    val pName = if (p.id == "p1") cleanHostName else p.name.take(24)
                    p.copy(name = pName)
                },
                playerUids = mapOf("p1" to uid)
            )
            val unitsMap = assignedUnitsToRtdbMap(initialUnits.take(40))

            val roomPayload = buildMap<String, Any> {
                put("roomCode", roomCode)
                put("hostUid", uid)
                put("hostName", cleanHostName)
                put("status", "LOBBY")
                put("openForJoin", true)
                put("memberUids", mapOf(uid to true))
                put(
                    "members",
                    mapOf(
                        uid to mapOf(
                            "uid" to uid,
                            "playerId" to "p1",
                            "name" to cleanHostName,
                            "isHost" to true,
                            "online" to true,
                            "lastSeen" to ServerValue.TIMESTAMP
                        )
                    )
                )
                put("spawnAiEnemyIfSameFaction", spawnAiIfSameFaction)
                put("pointLimit", pointLimit.coerceIn(500, 5000))
                put("players", playersMap)
                if (unitsMap.isNotEmpty()) {
                    put("assignedUnits", unitsMap)
                }
                put("heartbeats", mapOf(uid to ServerValue.TIMESTAMP))
                if (templates.isNotEmpty()) {
                    put("customTemplates", RtdbBattleCodec.templatesToMapList(templates))
                }
                put("createdAt", ServerValue.TIMESTAMP)
                put("updatedAt", ServerValue.TIMESTAMP)
            }

            val multiPath = mapOf(
                "/$ROOT_ROOMS/$roomCode" to roomPayload,
                "/$ROOT_USER_ROOMS/$uid/$roomCode" to true
            )
            db.reference.updateChildren(multiPath).await()
            attachDisconnectCleanup(roomCode = roomCode, slotId = "p1", isHost = true, isLobby = true)
            Result.success(roomCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "createOnlineRoom failed", e)
            Result.failure(e)
        }
    }

    private suspend fun sweepHostedEmptyRooms(db: FirebaseDatabase, uid: String) {
        try {
            val nowSec = System.currentTimeMillis() / 1000L
            val userSnap = userRoomsRoot(db).child(uid).get().await()
            for (child in userSnap.children) {
                val code = child.key ?: continue
                val roomSnap = roomRef(db, code).get().await()
                if (!roomSnap.exists()) {
                    runCatching { userRoomRef(db, uid, code).removeValue() }
                    continue
                }
                val summary = parseRoomSummary(roomSnap) ?: continue
                if (summary.hostUid == uid &&
                    summary.status != "ACTIVE" &&
                    (summary.status == "FINISHED" || summary.otherAliveMembersCount(uid, nowSec) == 0)
                ) {
                    deleteOnlineRoomInternal(db, summary.roomCode, isHostOwned = true, uid = uid)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Pre-create empty room sweep skipped: ${e.message}")
        }
    }

    suspend fun joinOnlineRoomByCode(
        roomCode: String,
        preferredSlotId: String,
        joinerName: String
    ): Result<String> {
        val cleanCode = roomCode.trim()
        return try {
            val db = ensureDatabase()
            val uid = requireUserId()
            require(cleanCode.length in 4..12 && cleanCode.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
                "Invalid room code format. Use 4-12 digits/letters."
            }
            val cleanName = joinerName.trim().ifBlank { "Commander" }.take(24)
            val rRef = roomRef(db, cleanCode)
            val roomSnap = rRef.get().await()
            if (!roomSnap.exists()) {
                throw IllegalStateException("Room #$cleanCode not found. Check the room code.")
            }

            val parsed = parseRoomSnapshot(roomSnap)
                ?: throw IllegalStateException("Room #$cleanCode data is empty.")

            // Rejoin case if host, already a member, or owner of an assigned slot
            val existingSlot = parsed.playerUids.entries.firstOrNull { it.value == uid }?.key
            if (parsed.hostUid == uid || uid in parsed.memberUids || existingSlot != null) {
                if (parsed.status == "FINISHED") {
                    throw IllegalStateException("Room #$cleanCode has already finished.")
                }
                val resolvedSlot = existingSlot ?: if (parsed.hostUid == uid) "p1" else "p2"
                val isHost = parsed.hostUid == uid
                val rejoinUpdates = buildMap<String, Any> {
                    put("/$ROOT_ROOMS/$cleanCode/memberUids/$uid", true)
                    put(
                        "/$ROOT_ROOMS/$cleanCode/members/$uid",
                        mapOf(
                            "uid" to uid,
                            "playerId" to resolvedSlot,
                            "name" to cleanName,
                            "isHost" to isHost,
                            "online" to true,
                            "lastSeen" to ServerValue.TIMESTAMP
                        )
                    )
                    put("/$ROOT_ROOMS/$cleanCode/heartbeats/$uid", ServerValue.TIMESTAMP)
                    put("/$ROOT_ROOMS/$cleanCode/updatedAt", ServerValue.TIMESTAMP)
                    put("/$ROOT_ROOMS/$cleanCode/players/$resolvedSlot/connectedClient", true)
                    if (existingSlot == null) {
                        put("/$ROOT_ROOMS/$cleanCode/players/$resolvedSlot/uid", uid)
                    }
                    put("/$ROOT_USER_ROOMS/$uid/$cleanCode", true)
                }
                db.reference.updateChildren(rejoinUpdates).await()
                attachDisconnectCleanup(
                    roomCode = cleanCode,
                    slotId = resolvedSlot,
                    isHost = isHost,
                    isLobby = parsed.status == "LOBBY"
                )
                return Result.success(resolvedSlot)
            }

            if (parsed.status != "LOBBY" || !parsed.openForJoin) {
                throw IllegalStateException("Room #$cleanCode has already started or is closed.")
            }
            if (parsed.memberUids.size >= 4) {
                throw IllegalStateException("Room #$cleanCode is full (4/4 players).")
            }

            // Pick preferred open ONLINE slot, or any open non-host non-AI slot
            val slotCandidates = buildList {
                parsed.players.firstOrNull { p ->
                    p.id == preferredSlotId &&
                        p.id != "p1" &&
                        parsed.playerUids[p.id].isNullOrBlank() &&
                        p.slotMode == CoopSlotMode.LAN_CLIENT
                }?.let { add(it.id) }

                parsed.players.filter { p ->
                    p.id != "p1" &&
                        parsed.playerUids[p.id].isNullOrBlank() &&
                        p.slotMode == CoopSlotMode.LAN_CLIENT &&
                        p.id !in this
                }.forEach { add(it.id) }

                parsed.players.filter { p ->
                    p.id != "p1" &&
                        parsed.playerUids[p.id].isNullOrBlank() &&
                        p.slotMode != CoopSlotMode.AI_BOT &&
                        p.id !in this
                }.forEach { add(it.id) }
            }

            if (slotCandidates.isEmpty()) {
                throw IllegalStateException("No open ONLINE slots left in Room #$cleanCode.")
            }

            var claimedSlot: String? = null
            for (slotId in slotCandidates) {
                val claimed = claimSlotTransaction(
                    slotRef = rRef.child("players").child(slotId),
                    uid = uid,
                    joinerName = cleanName
                )
                if (claimed) {
                    claimedSlot = slotId
                    break
                }
            }
            val finalSlot = claimedSlot
                ?: throw IllegalStateException("Slot was just claimed by another player. Please try joining again.")

            val joinUpdates = mapOf(
                "/$ROOT_ROOMS/$cleanCode/memberUids/$uid" to true,
                "/$ROOT_ROOMS/$cleanCode/members/$uid" to mapOf(
                    "uid" to uid,
                    "playerId" to finalSlot,
                    "name" to cleanName,
                    "isHost" to false,
                    "online" to true,
                    "lastSeen" to ServerValue.TIMESTAMP
                ),
                "/$ROOT_ROOMS/$cleanCode/heartbeats/$uid" to ServerValue.TIMESTAMP,
                "/$ROOT_ROOMS/$cleanCode/updatedAt" to ServerValue.TIMESTAMP,
                "/$ROOT_USER_ROOMS/$uid/$cleanCode" to true
            )
            db.reference.updateChildren(joinUpdates).await()
            attachDisconnectCleanup(
                roomCode = cleanCode,
                slotId = finalSlot,
                isHost = false,
                isLobby = true
            )
            Result.success(finalSlot)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "joinOnlineRoomByCode(#$cleanCode) failed", e)
            Result.failure(e)
        }
    }

    private suspend fun claimSlotTransaction(
        slotRef: DatabaseReference,
        uid: String,
        joinerName: String
    ): Boolean = suspendCancellableCoroutine { cont ->
        slotRef.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val rawMap = RtdbBattleCodec.asMapSafe(currentData.value).toMutableMap()
                if (rawMap.isEmpty()) return Transaction.abort()
                val existingUid = (rawMap["uid"] as? String).orEmpty()
                val slotModeRaw = (rawMap["slotMode"] as? String).orEmpty()
                if (existingUid.isNotBlank() && existingUid != uid) {
                    return Transaction.abort()
                }
                if (slotModeRaw == CoopSlotMode.AI_BOT.name || slotModeRaw == CoopSlotMode.HOST.name) {
                    return Transaction.abort()
                }
                rawMap["uid"] = uid
                rawMap["name"] = joinerName
                rawMap["slotMode"] = CoopSlotMode.LAN_CLIENT.name
                rawMap["connectedClient"] = true
                rawMap["ready"] = true
                currentData.value = rawMap
                return Transaction.success(currentData)
            }

            override fun onComplete(
                error: DatabaseError?,
                committed: Boolean,
                currentData: DataSnapshot?
            ) {
                if (!cont.isActive) return
                if (error != null) {
                    cont.resumeWithException(error.toException())
                } else {
                    cont.resume(committed)
                }
            }
        })
    }

    suspend fun sendRoomHeartbeat(roomCode: String): Result<Unit> {
        return try {
            val db = ensureDatabase()
            val uid = requireUserId()
            if (roomCode.isBlank()) return Result.success(Unit)
            val updates = mapOf(
                "/$ROOT_ROOMS/$roomCode/heartbeats/$uid" to ServerValue.TIMESTAMP,
                "/$ROOT_ROOMS/$roomCode/members/$uid/online" to true,
                "/$ROOT_ROOMS/$roomCode/members/$uid/lastSeen" to ServerValue.TIMESTAMP,
                "/$ROOT_ROOMS/$roomCode/updatedAt" to ServerValue.TIMESTAMP
            )
            db.reference.updateChildren(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Heartbeat skipped for #$roomCode: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun evictStaleGuestsInLobby(roomCode: String): Result<Boolean> {
        return try {
            val db = ensureDatabase()
            val uid = requireUserId()
            if (roomCode.isBlank()) return Result.success(false)
            val rRef = roomRef(db, roomCode)
            val snap = rRef.get().await()
            if (!snap.exists()) return Result.success(false)
            val parsed = parseRoomSnapshot(snap) ?: return Result.success(false)
            if (parsed.hostUid != uid || parsed.status != "LOBBY") return Result.success(false)

            val nowSec = System.currentTimeMillis() / 1000L
            val roomUpdatedSec = RtdbBattleCodec.parseEpochSeconds(snap.child("updatedAt").value)
            val staleGuests = parsed.memberUids.filter { memberUid ->
                if (memberUid == parsed.hostUid) return@filter false
                val hb = parsed.heartbeatsSeconds[memberUid]
                if (hb != null) {
                    (nowSec - hb) > RoomPresencePolicy.STALE_GUEST_EVICT_SEC
                } else {
                    roomUpdatedSec > 0L && (nowSec - roomUpdatedSec) > RoomPresencePolicy.STALE_GUEST_EVICT_SEC
                }
            }.toSet()
            if (staleGuests.isEmpty()) return Result.success(false)

            val updates = mutableMapOf<String, Any?>()
            staleGuests.forEach { ghostUid ->
                updates["memberUids/$ghostUid"] = null
                updates["members/$ghostUid"] = null
                updates["heartbeats/$ghostUid"] = null
            }
            parsed.playerUids.forEach { (slotId, slotUid) ->
                if (slotUid in staleGuests) {
                    updates["players/$slotId/uid"] = ""
                    updates["players/$slotId/connectedClient"] = false
                }
            }
            updates["updatedAt"] = ServerValue.TIMESTAMP
            rRef.updateChildren(updates).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "evictStaleGuestsInLobby(#$roomCode) failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteOnlineRoom(roomCode: String, isHostOwned: Boolean): Result<Unit> {
        return try {
            val db = ensureDatabase()
            val uid = requireUserId()
            if (roomCode.isBlank()) return Result.success(Unit)
            if (activeDisconnectCode == roomCode) {
                detachDisconnectCleanup(cancelRemote = true)
            }
            deleteOnlineRoomInternal(db, roomCode, isHostOwned = isHostOwned, uid = uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun deleteOnlineRoomInternal(
        db: FirebaseDatabase,
        roomCode: String,
        isHostOwned: Boolean,
        uid: String
    ): Result<Unit> {
        return try {
            val multi = mapOf<String, Any?>(
                "/$ROOT_ROOMS/$roomCode" to null,
                "/$ROOT_USER_ROOMS/$uid/$roomCode" to null
            )
            db.reference.updateChildren(multi).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isHostOwned && isDatabasePermissionDenied(e)) {
                return leaveOnlineRoom(roomCode)
            }
            Result.failure(e)
        }
    }

    suspend fun leaveOnlineRoom(roomCode: String): Result<Unit> {
        return try {
            val db = ensureDatabase()
            val uid = requireUserId()
            if (roomCode.isBlank()) return Result.success(Unit)
            if (activeDisconnectCode == roomCode) {
                detachDisconnectCleanup(cancelRemote = true)
            }
            val rRef = roomRef(db, roomCode)
            val snap = rRef.get().await()
            if (!snap.exists()) {
                runCatching { userRoomRef(db, uid, roomCode).removeValue().await() }
                return Result.success(Unit)
            }

            val parsed = parseRoomSnapshot(snap) ?: return Result.success(Unit)
            val nowSec = System.currentTimeMillis() / 1000L

            if (parsed.hostUid == uid) {
                val otherAlive = parsed.memberUids.count { memberUid ->
                    memberUid != uid && (parsed.heartbeatsSeconds[memberUid]?.let { (nowSec - it) <= RoomPresencePolicy.MEMBER_ALIVE_WINDOW_SEC } == true)
                }
                if (parsed.status == "LOBBY" || parsed.status == "FINISHED" || otherAlive == 0) {
                    db.reference.updateChildren(
                        mapOf<String, Any?>(
                            "/$ROOT_ROOMS/$roomCode" to null,
                            "/$ROOT_USER_ROOMS/$uid/$roomCode" to null
                        )
                    ).await()
                } else {
                    db.reference.updateChildren(
                        mapOf<String, Any?>(
                            "/$ROOT_ROOMS/$roomCode/status" to "FINISHED",
                            "/$ROOT_ROOMS/$roomCode/openForJoin" to false,
                            "/$ROOT_ROOMS/$roomCode/updatedAt" to ServerValue.TIMESTAMP,
                            "/$ROOT_USER_ROOMS/$uid/$roomCode" to null
                        )
                    ).await()
                }
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "/$ROOT_ROOMS/$roomCode/memberUids/$uid" to null,
                    "/$ROOT_ROOMS/$roomCode/members/$uid" to null,
                    "/$ROOT_ROOMS/$roomCode/heartbeats/$uid" to null,
                    "/$ROOT_ROOMS/$roomCode/updatedAt" to ServerValue.TIMESTAMP,
                    "/$ROOT_USER_ROOMS/$uid/$roomCode" to null
                )
                parsed.playerUids.forEach { (slotId, slotUid) ->
                    if (slotUid == uid) {
                        updates["/$ROOT_ROOMS/$roomCode/players/$slotId/uid"] = ""
                        updates["/$ROOT_ROOMS/$roomCode/players/$slotId/connectedClient"] = false
                    }
                }
                db.reference.updateChildren(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "leaveOnlineRoom(#$roomCode) failed", e)
            Result.failure(e)
        }
    }

    suspend fun updateHostLobby(
        roomCode: String,
        coopState: CoopState,
        playerUids: Map<String, String>,
        templates: Map<String, UnitTemplate> = emptyMap()
    ): Result<Unit> {
        return try {
            val db = ensureDatabase()
            requireUserId()
            require(roomCode.isNotBlank()) { "Room code missing." }
            val playersMap = playersToRtdbMap(coopState.players.take(4), playerUids)
            val unitsMap = assignedUnitsToRtdbMap(coopState.assignedUnits.take(40))
            val updates = buildMap<String, Any?> {
                put("players", playersMap)
                put("assignedUnits", unitsMap.ifEmpty { null })
                put("spawnAiEnemyIfSameFaction", coopState.spawnAiEnemyIfSameFaction)
                put("pointLimit", coopState.pointLimit.coerceIn(500, 5000))
                if (templates.isNotEmpty()) {
                    put("customTemplates", RtdbBattleCodec.templatesToMapList(templates))
                }
                put("updatedAt", ServerValue.TIMESTAMP)
            }
            roomRef(db, roomCode).updateChildren(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "updateHostLobby(#$roomCode) failed", e)
            Result.failure(e)
        }
    }

    suspend fun updateMemberLobby(
        roomCode: String,
        coopState: CoopState
    ): Result<Unit> {
        return try {
            val db = ensureDatabase()
            val uid = requireUserId()
            require(roomCode.isNotBlank()) { "Room code missing." }
            val rRef = roomRef(db, roomCode)
            val snap = rRef.get().await()
            if (!snap.exists()) throw IllegalStateException("Room #$roomCode not found.")
            val parsed = parseRoomSnapshot(snap) ?: throw IllegalStateException("Room #$roomCode is empty.")

            val resolvedPid = parsed.playerUids.entries.firstOrNull { it.value == uid }?.key
                ?: coopState.localPlayerId
            val localPlayer = coopState.players.firstOrNull { it.id == resolvedPid }
            val localUnitsMap = coopState.assignedUnits
                .filter { it.ownerPlayerId == resolvedPid }
                .take(20)
                .associate { u -> u.entryId to rosterUnitToMap(u) }

            val updates = mutableMapOf<String, Any?>()
            if (localPlayer != null) {
                updates["players/$resolvedPid/faction"] = localPlayer.faction.name
                updates["players/$resolvedPid/name"] = localPlayer.name.take(24)
                updates["players/$resolvedPid/ready"] = localPlayer.ready
            }
            updates["assignedUnits/$resolvedPid"] = localUnitsMap.ifEmpty { null }
            updates["updatedAt"] = ServerValue.TIMESTAMP

            rRef.updateChildren(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "updateMemberLobby(#$roomCode) failed", e)
            Result.failure(e)
        }
    }

    suspend fun publishBattleSnapshot(
        roomCode: String,
        battleState: BattleUiState,
        templates: Map<String, UnitTemplate>,
        status: String,
        includeTemplates: Boolean = true
    ): Result<Unit> {
        return try {
            val db = ensureDatabase()
            requireUserId()
            require(roomCode.isNotBlank()) { "Room code missing." }
            val battleMap = RtdbBattleCodec.serializeBattleToNativeMap(
                state = battleState,
                templates = templates,
                includeTemplates = includeTemplates
            )
            val updates = buildMap<String, Any> {
                put("status", status)
                put("openForJoin", false)
                if (includeTemplates && templates.isNotEmpty()) {
                    put("customTemplates", RtdbBattleCodec.templatesToMapList(templates))
                }
                put("battleState", battleMap)
                put("updatedAt", ServerValue.TIMESTAMP)
            }
            roomRef(db, roomCode).updateChildren(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "publishBattleSnapshot(#$roomCode) failed", e)
            Result.failure(e)
        }
    }

    suspend fun submitClientAction(
        roomCode: String,
        hostUid: String,
        playerId: String,
        actionType: String,
        unitUid: String? = null,
        targetUid: String? = null,
        wx: Float? = null,
        wy: Float? = null,
        cm: Float? = null,
        mode: WeaponMode? = null,
        left: Boolean? = null
    ): Result<Unit> {
        return try {
            val db = ensureDatabase()
            val uid = requireUserId()
            require(roomCode.isNotBlank() && hostUid.isNotBlank()) { "Room metadata missing." }
            val actionRef = roomRef(db, roomCode).child("actions").push()
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("hostUid", hostUid)
                put("playerId", playerId)
                put("actionType", actionType)
                unitUid?.takeIf { it.isNotBlank() }?.let { put("unitUid", it) }
                targetUid?.takeIf { it.isNotBlank() }?.let { put("targetUid", it) }
                wx?.let { put("wx", it.toDouble()) }
                wy?.let { put("wy", it.toDouble()) }
                cm?.let { put("cm", it.toDouble()) }
                mode?.let { put("mode", it.name) }
                left?.let { put("left", it) }
                put("createdAt", ServerValue.TIMESTAMP)
            }
            actionRef.setValue(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "submitClientAction(#$roomCode, $actionType) failed", e)
            Result.failure(e)
        }
    }

    suspend fun consumeAction(roomCode: String, actionId: String): Result<Unit> {
        return try {
            val db = ensureDatabase()
            requireUserId()
            roomRef(db, roomCode).child("actions").child(actionId).removeValue().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun applyBattleMapToState(
        battleMap: Map<String, Any?>,
        current: BattleUiState,
        fallbackTemplates: Map<String, UnitTemplate>? = null
    ): BattleUiState? = RtdbBattleCodec.applyBattleMapToState(battleMap, current, fallbackTemplates)

    private fun parseMemberUids(snapshot: DataSnapshot): List<String> {
        val raw = snapshot.child("memberUids").value
        return when (raw) {
            is Map<*, *> -> raw.entries.mapNotNull { (k, v) ->
                if (v == true || v == null) k?.toString()?.takeIf { it.isNotBlank() } else null
            }
            is List<*> -> raw.mapNotNull { it as? String }
            else -> snapshot.child("members").children.mapNotNull { it.key }
        }
    }

    private fun parseHeartbeats(snapshot: DataSnapshot): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        for (child in snapshot.child("heartbeats").children) {
            val uid = child.key ?: continue
            val sec = RtdbBattleCodec.parseEpochSeconds(child.value)
            if (sec > 0L) result[uid] = sec
        }
        // Fallback to members/{uid}/lastSeen if heartbeats entry is missing
        for (memberChild in snapshot.child("members").children) {
            val uid = memberChild.key ?: continue
            if (uid !in result) {
                val sec = RtdbBattleCodec.parseEpochSeconds(memberChild.child("lastSeen").value)
                if (sec > 0L) result[uid] = sec
            }
        }
        return result
    }

    private fun parseRoomSummary(snapshot: DataSnapshot): OnlineRoomSummary? {
        if (!snapshot.exists()) return null
        val members = parseMemberUids(snapshot)
        return OnlineRoomSummary(
            roomCode = (snapshot.child("roomCode").value as? String) ?: (snapshot.key ?: ""),
            hostUid = (snapshot.child("hostUid").value as? String) ?: "",
            hostName = (snapshot.child("hostName").value as? String) ?: "Host",
            status = (snapshot.child("status").value as? String) ?: "LOBBY",
            memberCount = members.size,
            openForJoin = (snapshot.child("openForJoin").value as? Boolean) ?: true,
            updatedAtMs = RtdbBattleCodec.parseEpochMillis(snapshot.child("updatedAt").value),
            memberUids = members,
            heartbeatsSeconds = parseHeartbeats(snapshot)
        )
    }

    private fun parsePlayers(raw: Any?): Pair<List<CoopPlayer>, Map<String, String>> {
        val slotOrder = listOf("p1", "p2", "p3", "p4")
        val rows = when (raw) {
            is Map<*, *> -> raw.entries
                .mapNotNull { (_, v) -> v as? Map<*, *> }
                .sortedBy { row ->
                    val id = row["id"] as? String ?: ""
                    val idx = slotOrder.indexOf(id)
                    if (idx >= 0) idx else 99
                }
            is List<*> -> raw.mapNotNull { it as? Map<*, *> }
            else -> emptyList()
        }
        val uidsByPlayer = mutableMapOf<String, String>()
        val parsed = rows.mapNotNull { row ->
            val id = row["id"] as? String ?: return@mapNotNull null
            val name = (row["name"] as? String) ?: "Commander"
            val factionRaw = (row["faction"] as? String) ?: Faction.MARINES.name
            val faction = enumValues<Faction>().firstOrNull { it.name == factionRaw } ?: Faction.MARINES
            val modeRaw = (row["slotMode"] as? String) ?: CoopSlotMode.LAN_CLIENT.name
            val slotMode = enumValues<CoopSlotMode>().firstOrNull { it.name == modeRaw } ?: CoopSlotMode.LAN_CLIENT
            val ready = (row["ready"] as? Boolean) ?: true
            val connected = (row["connectedClient"] as? Boolean) ?: false
            val pUid = (row["uid"] as? String) ?: ""
            if (pUid.isNotBlank()) uidsByPlayer[id] = pUid
            CoopPlayer(id = id, name = name, faction = faction, slotMode = slotMode, ready = ready, connectedClient = connected)
        }
        return parsed to uidsByPlayer
    }

    private fun parseAssignedUnits(raw: Any?): List<CoopRosterUnit> {
        val rows = mutableListOf<Map<*, *>>()
        when (raw) {
            is List<*> -> raw.mapNotNullTo(rows) { it as? Map<*, *> }
            is Map<*, *> -> {
                for ((_, value) in raw) {
                    val asMap = value as? Map<*, *> ?: continue
                    if (asMap.containsKey("entryId") && asMap.containsKey("templateId")) {
                        rows.add(asMap)
                    } else {
                        // Nested by ownerPlayerId -> { entryId -> unitMap }
                        for ((_, innerVal) in asMap) {
                            (innerVal as? Map<*, *>)?.let { rows.add(it) }
                        }
                    }
                }
            }
        }
        return rows.mapNotNull { row ->
            val entryId = row["entryId"] as? String ?: return@mapNotNull null
            val ownerId = row["ownerPlayerId"] as? String ?: return@mapNotNull null
            val tplId = row["templateId"] as? String ?: return@mapNotNull null
            val wOpt = (row["weaponOption"] as? String).orEmpty()
            val sqOverride = (row["squadSizeOverride"] as? Number)?.toInt()?.takeIf { it > 0 }
            CoopRosterUnit(
                entryId = entryId,
                ownerPlayerId = ownerId,
                templateId = tplId,
                weaponOption = wOpt,
                squadSizeOverride = sqOverride
            )
        }.sortedWith(
            compareBy<CoopRosterUnit>(
                { it.ownerPlayerId },
                { it.entryId.substringAfterLast('_').toLongOrNull() ?: Long.MAX_VALUE },
                { it.entryId }
            )
        )
    }

    private fun parseRoomSnapshot(snapshot: DataSnapshot): OnlineRoomSnapshot? {
        if (!snapshot.exists()) return null
        val members = parseMemberUids(snapshot)
        val (parsedPlayers, uidsByPlayer) = parsePlayers(snapshot.child("players").value)
        val parsedUnits = parseAssignedUnits(snapshot.child("assignedUnits").value)
        val battleMap = RtdbBattleCodec.asMapSafe(snapshot.child("battleState").value).takeIf { it.isNotEmpty() }
        val customTplRaw = snapshot.child("customTemplates").value
        val parsedCustomTemplates = if (customTplRaw != null) {
            RtdbBattleCodec.parseTemplatesMapList(customTplRaw).takeIf { it.isNotEmpty() }
        } else null

        return OnlineRoomSnapshot(
            roomCode = (snapshot.child("roomCode").value as? String) ?: (snapshot.key ?: ""),
            hostUid = (snapshot.child("hostUid").value as? String) ?: "",
            hostName = (snapshot.child("hostName").value as? String) ?: "Host",
            status = (snapshot.child("status").value as? String) ?: "LOBBY",
            openForJoin = (snapshot.child("openForJoin").value as? Boolean) ?: true,
            memberUids = members,
            heartbeatsSeconds = parseHeartbeats(snapshot),
            spawnAiEnemyIfSameFaction = (snapshot.child("spawnAiEnemyIfSameFaction").value as? Boolean) ?: true,
            pointLimit = ((snapshot.child("pointLimit").value as? Number)?.toInt() ?: 1000).coerceIn(500, 5000),
            players = parsedPlayers,
            playerUids = uidsByPlayer,
            assignedUnits = parsedUnits,
            battleMap = battleMap,
            customTemplates = parsedCustomTemplates
        )
    }

    private fun parseClientAction(snapshot: DataSnapshot): OnlineClientAction? {
        val data = RtdbBattleCodec.asMapSafe(snapshot.value)
        if (data.isEmpty()) return null
        val userId = (data["userId"] as? String) ?: return null
        val hostUid = (data["hostUid"] as? String) ?: return null
        val playerId = (data["playerId"] as? String) ?: return null
        val actionType = (data["actionType"] as? String) ?: return null
        val modeStr = data["mode"] as? String
        val mode = modeStr?.let { m -> enumValues<WeaponMode>().firstOrNull { it.name == m } }
        return OnlineClientAction(
            actionId = snapshot.key ?: return null,
            userId = userId,
            hostUid = hostUid,
            playerId = playerId,
            actionType = actionType,
            unitUid = data["unitUid"] as? String,
            targetUid = data["targetUid"] as? String,
            wx = (data["wx"] as? Number)?.toFloat(),
            wy = (data["wy"] as? Number)?.toFloat(),
            cm = (data["cm"] as? Number)?.toFloat(),
            mode = mode,
            left = data["left"] as? Boolean
        )
    }

    private fun playersToRtdbMap(players: List<CoopPlayer>, playerUids: Map<String, String>): Map<String, Map<String, Any>> {
        return players.associate { p ->
            p.id to playerToMap(p, playerUids[p.id] ?: "")
        }
    }

    private fun assignedUnitsToRtdbMap(units: List<CoopRosterUnit>): Map<String, Map<String, Map<String, Any>>> {
        if (units.isEmpty()) return emptyMap()
        return units.groupBy { it.ownerPlayerId }.mapValues { (_, list) ->
            list.associate { u -> u.entryId to rosterUnitToMap(u) }
        }
    }

    private fun playerToMap(p: CoopPlayer, uid: String): Map<String, Any> = mapOf(
        "id" to p.id,
        "name" to p.name.take(24),
        "faction" to p.faction.name,
        "slotMode" to p.slotMode.name,
        "ready" to p.ready,
        "connectedClient" to p.connectedClient,
        "uid" to uid
    )

    private fun rosterUnitToMap(u: CoopRosterUnit): Map<String, Any> = buildMap {
        put("entryId", u.entryId)
        put("ownerPlayerId", u.ownerPlayerId)
        put("templateId", u.templateId)
        put("weaponOption", u.weaponOption)
        u.squadSizeOverride?.let { put("squadSizeOverride", it) }
    }
}
