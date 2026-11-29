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
import com.example.model.DiceStepDetail
import com.example.model.Facing
import com.example.model.Faction
import com.example.model.GridPos
import com.example.model.MovePreview
import com.example.model.SectorMap
import com.example.model.TargetPreview
import com.example.model.UnitArchetype
import com.example.model.UnitTemplate
import com.example.model.WarriorWeaponChoice
import com.example.model.WeaponMode
import com.example.model.WorldPos
import com.example.viewmodel.BattleUiState
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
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
    val updatedAt: Timestamp? = null,
    val memberUids: List<String> = emptyList(),
    val heartbeatsSeconds: Map<String, Long> = emptyMap()
) {
    fun aliveMemberUids(nowSeconds: Long = System.currentTimeMillis() / 1000L): List<String> {
        val candidates = if (memberUids.isNotEmpty()) memberUids else listOfNotNull(hostUid.takeIf { it.isNotBlank() })
        return candidates.filter { uid ->
            val hb = heartbeatsSeconds[uid]
            if (hb != null) {
                (nowSeconds - hb) <= RoomPresencePolicy.MEMBER_ALIVE_WINDOW_SEC
            } else {
                val upd = updatedAt?.seconds ?: 0L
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
        summary.updatedAt?.seconds ?: 0L,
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
    val wx: Float? = null,
    val wy: Float? = null,
    val cm: Float? = null,
    val mode: WeaponMode? = null,
    val left: Boolean? = null
)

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

class OnlineCoopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        try {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id).trim()
            if (dbId.isNotBlank() && dbId != "(default)") {
                FirebaseFirestore.getInstance(dbId)
            } else {
                FirebaseFirestore.getInstance()
            }
        } catch (_: Exception) {
            FirebaseFirestore.getInstance()
        }
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Must sign in with Google before using Online Co-op.")
    }

    fun observeMyRooms(userId: String): Flow<List<OnlineRoomSummary>> {
        val path = "coop_rooms"
        return db.collection(path)
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc -> parseRoomSummary(doc) }
                    .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val firestoreError = extractFirestoreRootError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeRoom(roomCode: String): Flow<OnlineRoomSnapshot?> {
        val path = "coop_rooms/$roomCode"
        return db.collection("coop_rooms")
            .document(roomCode)
            .snapshots()
            .map { doc -> if (doc.exists()) parseRoomSnapshot(doc) else null }
            .catch { error ->
                val firestoreError = extractFirestoreRootError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val uid = auth.currentUser?.uid
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && !uid.isNullOrBlank()) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, path)
                }
                throw error
            }
    }

    fun observeRoomActions(roomCode: String, hostUid: String): Flow<List<OnlineClientAction>> {
        val path = "coop_rooms/$roomCode/actions"
        return db.collection("coop_rooms")
            .document(roomCode)
            .collection("actions")
            .whereEqualTo("hostUid", hostUid)
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .sortedWith(
                        compareBy<DocumentSnapshot>(
                            { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.seconds ?: 0L },
                            { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.nanoseconds ?: 0 },
                            { it.id }
                        )
                    )
                    .mapNotNull { doc -> parseClientAction(doc) }
            }
            .catch { error ->
                val firestoreError = extractFirestoreRootError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == hostUid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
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
        var docPath = "coop_rooms"
        return try {
            val uid = requireUserId()
            // Clean up older empty/finished rooms hosted by this user asynchronously in background so room creation is instantaneous
            CoroutineScope(Dispatchers.IO).launch {
                sweepHostedEmptyRooms(uid)
            }

            val cleanHostName = hostName.trim().ifBlank { "Commander 1" }.take(24)
            val roomCode = Random.nextInt(100000, 999999).toString()
            val docRef = db.collection("coop_rooms").document(roomCode)
            docPath = docRef.path

            val playersList = initialPlayers.take(4).map { p ->
                val pUid = if (p.id == "p1") uid else ""
                val pName = if (p.id == "p1") cleanHostName else p.name.take(24)
                playerToMap(p.copy(name = pName), pUid)
            }
            val unitsList = initialUnits.take(40).map { rosterUnitToMap(it) }

            val payload = buildMap<String, Any> {
                put("roomCode", roomCode)
                put("hostUid", uid)
                put("hostName", cleanHostName)
                put("status", "LOBBY")
                put("openForJoin", true)
                put("memberUids", listOf(uid))
                put("spawnAiEnemyIfSameFaction", spawnAiIfSameFaction)
                put("pointLimit", pointLimit.coerceIn(500, 5000))
                put("players", playersList)
                put("assignedUnits", unitsList)
                put("heartbeats", mapOf(uid to FieldValue.serverTimestamp()))
                if (templates.isNotEmpty()) {
                    put("customTemplates", templatesToMapList(templates))
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(roomCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun sweepHostedEmptyRooms(uid: String) {
        try {
            val nowSec = System.currentTimeMillis() / 1000L
            val existing = db.collection("coop_rooms")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            for (doc in existing.documents) {
                val summary = parseRoomSummary(doc) ?: continue
                if (summary.hostUid == uid &&
                    (summary.status == "FINISHED" || summary.otherAliveMembersCount(uid, nowSec) == 0)
                ) {
                    deleteOnlineRoomInternal(summary.roomCode, isHostOwned = true, uid = uid)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("OnlineCoopRepo", "Pre-create empty room sweep skipped: ${e.message}")
        }
    }

    suspend fun joinOnlineRoomByCode(
        roomCode: String,
        preferredSlotId: String,
        joinerName: String
    ): Result<String> {
        val cleanCode = roomCode.trim()
        val docPath = "coop_rooms/$cleanCode"
        return try {
            val uid = requireUserId()
            require(cleanCode.length in 4..12 && cleanCode.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
                "Invalid room code format. Use 4-12 digits/letters."
            }
            val cleanName = joinerName.trim().ifBlank { "Commander" }.take(24)
            val docRef = db.collection("coop_rooms").document(cleanCode)

            val assignedSlotId = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    throw IllegalStateException("Room #$cleanCode not found. Check the room code.")
                }
                val data = snap.data ?: throw IllegalStateException("Room #$cleanCode data is empty.")
                val status = (data["status"] as? String) ?: "LOBBY"
                val openForJoin = (data["openForJoin"] as? Boolean) ?: false
                val members = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val rawPlayers = (data["players"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()

                if (uid in members) {
                    if (status == "FINISHED") {
                        throw IllegalStateException("Room #$cleanCode has already finished.")
                    }
                    val existingSlot = rawPlayers.firstOrNull { (it["uid"] as? String) == uid }
                    return@runTransaction (existingSlot?.get("id") as? String) ?: "p1"
                }

                if (status != "LOBBY" || !openForJoin) {
                    throw IllegalStateException("Room #$cleanCode has already started or is closed.")
                }
                if (members.size >= 4) {
                    throw IllegalStateException("Room #$cleanCode is full (4/4 players).")
                }

                // Pick preferred ONLINE slot if open, else first open non-host ONLINE slot
                val parsedMaps = rawPlayers.map { row ->
                    row.entries.associate { (k, v) -> k.toString() to v }.toMutableMap()
                }
                val candidate = parsedMaps.firstOrNull {
                    (it["id"] as? String) == preferredSlotId &&
                        ((it["uid"] as? String).isNullOrBlank()) &&
                        ((it["slotMode"] as? String) == CoopSlotMode.LAN_CLIENT.name)
                } ?: parsedMaps.firstOrNull {
                    val pid = it["id"] as? String
                    pid != "p1" &&
                        ((it["uid"] as? String).isNullOrBlank()) &&
                        ((it["slotMode"] as? String) == CoopSlotMode.LAN_CLIENT.name)
                } ?: parsedMaps.firstOrNull {
                    // Fallback: If host didn't explicitly toggle slotMode to LAN_CLIENT, claim any open non-host slot that isn't AI
                    val pid = it["id"] as? String
                    pid != "p1" &&
                        ((it["uid"] as? String).isNullOrBlank()) &&
                        ((it["slotMode"] as? String) != CoopSlotMode.AI_BOT.name)
                } ?: throw IllegalStateException("No open ONLINE slots left in Room #$cleanCode.")

                val claimedSlotId = (candidate["id"] as? String) ?: "p2"
                candidate["uid"] = uid
                candidate["name"] = cleanName
                candidate["slotMode"] = CoopSlotMode.LAN_CLIENT.name
                candidate["connectedClient"] = true
                candidate["ready"] = true

                tx.update(
                    docRef,
                    mapOf(
                        "memberUids" to (members + uid),
                        "players" to parsedMaps,
                        "heartbeats.$uid" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                claimedSlotId
            }.await()

            Result.success(assignedSlotId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendRoomHeartbeat(roomCode: String): Result<Unit> {
        val docPath = "coop_rooms/$roomCode"
        return try {
            val uid = requireUserId()
            if (roomCode.isBlank()) return Result.success(Unit)
            db.collection("coop_rooms").document(roomCode)
                .update(
                    mapOf(
                        "heartbeats.$uid" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fsErr = extractFirestoreRootError(e)
            if (fsErr?.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                Log.d("OnlineCoopRepo", "Heartbeat skipped for #$roomCode: ${e.message}")
            }
            Result.failure(e)
        }
    }

    suspend fun evictStaleGuestsInLobby(roomCode: String): Result<Boolean> {
        val docPath = "coop_rooms/$roomCode"
        return try {
            val uid = requireUserId()
            if (roomCode.isBlank()) return Result.success(false)
            val docRef = db.collection("coop_rooms").document(roomCode)
            val nowSec = System.currentTimeMillis() / 1000L

            val evicted = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction false
                val data = snap.data ?: return@runTransaction false
                val hostUid = (data["hostUid"] as? String) ?: ""
                val status = (data["status"] as? String) ?: "LOBBY"
                if (hostUid != uid || status != "LOBBY") return@runTransaction false

                val members = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val heartbeats = parseHeartbeats(snap, data["heartbeats"])
                val roomUpdatedSec = snap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.seconds ?: 0L
                val staleGuests = members.filter { memberUid ->
                    if (memberUid == hostUid) return@filter false
                    val hb = heartbeats[memberUid]
                    if (hb != null) {
                        (nowSec - hb) > RoomPresencePolicy.STALE_GUEST_EVICT_SEC
                    } else {
                        roomUpdatedSec > 0L && (nowSec - roomUpdatedSec) > RoomPresencePolicy.STALE_GUEST_EVICT_SEC
                    }
                }.toSet()
                if (staleGuests.isEmpty()) return@runTransaction false

                val rawPlayers = (data["players"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
                val updatedPlayers = rawPlayers.map { row ->
                    val m = row.entries.associate { (k, v) -> k.toString() to v }.toMutableMap()
                    val rowUid = (m["uid"] as? String).orEmpty()
                    if (rowUid in staleGuests) {
                        m["uid"] = ""
                        m["connectedClient"] = false
                    }
                    m
                }
                val updates = mutableMapOf<String, Any>(
                    "memberUids" to members.filterNot { it in staleGuests },
                    "players" to updatedPlayers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val rawHeartbeats = data["heartbeats"] as? Map<*, *>
                staleGuests.forEach { ghostUid ->
                    if (rawHeartbeats?.containsKey(ghostUid) == true) {
                        updates["heartbeats.$ghostUid"] = FieldValue.delete()
                    }
                }
                tx.update(docRef, updates)
                true
            }.await()

            Result.success(evicted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOnlineRoom(roomCode: String, isHostOwned: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (roomCode.isBlank()) return Result.success(Unit)
            deleteOnlineRoomInternal(roomCode, isHostOwned = isHostOwned, uid = uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "coop_rooms/$roomCode")
            Result.failure(e)
        }
    }

    private suspend fun deleteRoomActions(roomCode: String, hostUid: String) {
        val actionsSnap = runCatching {
            db.collection("coop_rooms").document(roomCode)
                .collection("actions")
                .whereEqualTo("hostUid", hostUid)
                .limit(50)
                .get()
                .await()
        }.getOrNull()
        if (actionsSnap != null && !actionsSnap.isEmpty) {
            val batch = db.batch()
            actionsSnap.documents.forEach { batch.delete(it.reference) }
            runCatching { batch.commit().await() }
        }
    }

    private suspend fun deleteOnlineRoomInternal(
        roomCode: String,
        isHostOwned: Boolean,
        uid: String
    ): Result<Unit> {
        val docPath = "coop_rooms/$roomCode"
        return try {
            if (isHostOwned) {
                deleteRoomActions(roomCode, uid)
            }
            db.collection("coop_rooms").document(roomCode).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fsErr = extractFirestoreRootError(e)
            if (!isHostOwned && fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                // If room is not yet past 3-minute rule for non-host delete, cleanly detach from it
                return leaveOnlineRoom(roomCode)
            }
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveOnlineRoom(roomCode: String): Result<Unit> {
        val docPath = "coop_rooms/$roomCode"
        return try {
            val uid = requireUserId()
            if (roomCode.isBlank()) return Result.success(Unit)
            val docRef = db.collection("coop_rooms").document(roomCode)
            val nowSec = System.currentTimeMillis() / 1000L

            val deletedByHost = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction false
                val data = snap.data ?: return@runTransaction false
                val hostUid = (data["hostUid"] as? String) ?: ""
                val status = (data["status"] as? String) ?: "LOBBY"
                val members = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

                if (hostUid == uid) {
                    val heartbeats = parseHeartbeats(snap, data["heartbeats"])
                    val otherAlive = members.count { memberUid ->
                        memberUid != uid && (heartbeats[memberUid]?.let { (nowSec - it) <= RoomPresencePolicy.MEMBER_ALIVE_WINDOW_SEC } == true)
                    }
                    if (status == "LOBBY" || status == "FINISHED" || otherAlive == 0) {
                        tx.delete(docRef)
                        return@runTransaction true
                    } else {
                        tx.update(
                            docRef,
                            mapOf(
                                "status" to "FINISHED",
                                "openForJoin" to false,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                } else if (uid in members) {
                    val rawPlayers = (data["players"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
                    val updatedPlayers = rawPlayers.map { row ->
                        val m = row.entries.associate { (k, v) -> k.toString() to v }.toMutableMap()
                        if ((m["uid"] as? String) == uid) {
                            m["uid"] = ""
                            m["connectedClient"] = false
                        }
                        m
                    }
                    val rawHeartbeats = data["heartbeats"] as? Map<*, *>
                    val updates = mutableMapOf<String, Any>(
                        "memberUids" to members.filterNot { it == uid },
                        "players" to updatedPlayers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (rawHeartbeats != null && rawHeartbeats.containsKey(uid)) {
                        updates["heartbeats.$uid"] = FieldValue.delete()
                    }
                    tx.update(docRef, updates)
                }
                false
            }.await()

            if (deletedByHost) {
                deleteRoomActions(roomCode, uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateHostLobby(
        roomCode: String,
        coopState: CoopState,
        playerUids: Map<String, String>,
        templates: Map<String, UnitTemplate> = emptyMap()
    ): Result<Unit> {
        val docPath = "coop_rooms/$roomCode"
        return try {
            requireUserId()
            require(roomCode.isNotBlank()) { "Room code missing." }
            val docRef = db.collection("coop_rooms").document(roomCode)
            val playersList = coopState.players.take(4).map { p ->
                playerToMap(p, playerUids[p.id] ?: "")
            }
            val unitsList = coopState.assignedUnits.take(40).map { rosterUnitToMap(it) }
            val updates = buildMap<String, Any> {
                put("players", playersList)
                put("assignedUnits", unitsList)
                put("spawnAiEnemyIfSameFaction", coopState.spawnAiEnemyIfSameFaction)
                put("pointLimit", coopState.pointLimit.coerceIn(500, 5000))
                if (templates.isNotEmpty()) {
                    put("customTemplates", templatesToMapList(templates))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemberLobby(
        roomCode: String,
        coopState: CoopState
    ): Result<Unit> {
        val docPath = "coop_rooms/$roomCode"
        return try {
            val uid = requireUserId()
            require(roomCode.isNotBlank()) { "Room code missing." }
            val docRef = db.collection("coop_rooms").document(roomCode)
            val localPid = coopState.localPlayerId
            val localPlayer = coopState.players.firstOrNull { it.id == localPid }
            val localUnits = coopState.assignedUnits.filter { it.ownerPlayerId == localPid }.map { rosterUnitToMap(it) }

            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val data = snap.data ?: throw IllegalStateException("Room #$roomCode not found.")
                val rawPlayers = (data["players"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
                val rawUnits = (data["assignedUnits"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()

                var resolvedPid = localPid
                val mergedPlayers = rawPlayers.map { row ->
                    val m = row.entries.associate { (k, v) -> k.toString() to v }.toMutableMap()
                    val rowUid = (m["uid"] as? String).orEmpty()
                    val rowId = (m["id"] as? String).orEmpty()
                    if (rowUid == uid || (rowUid.isBlank() && rowId == localPid)) {
                        resolvedPid = rowId.ifBlank { localPid }
                        if (localPlayer != null) {
                            m["faction"] = localPlayer.faction.name
                            m["name"] = localPlayer.name.take(24)
                            m["ready"] = localPlayer.ready
                        }
                    }
                    m
                }

                val otherUnits = rawUnits
                    .filter { (it["ownerPlayerId"] as? String) != resolvedPid }
                    .map { row -> row.entries.associate { (k, v) -> k.toString() to v } }
                val mergedUnits = (otherUnits + localUnits).take(40)

                tx.update(
                    docRef,
                    mapOf(
                        "players" to mergedPlayers,
                        "assignedUnits" to mergedUnits,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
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
        val docPath = "coop_rooms/$roomCode"
        return try {
            requireUserId()
            require(roomCode.isNotBlank()) { "Room code missing." }
            val docRef = db.collection("coop_rooms").document(roomCode)
            val battleMap = serializeBattleToNativeMap(battleState, templates, includeTemplates = includeTemplates)
            val updates = buildMap<String, Any> {
                put("status", status)
                put("openForJoin", false)
                if (includeTemplates && templates.isNotEmpty()) {
                    put("customTemplates", templatesToMapList(templates))
                }
                put("battleState", battleMap)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitClientAction(
        roomCode: String,
        hostUid: String,
        playerId: String,
        actionType: String,
        wx: Float? = null,
        wy: Float? = null,
        cm: Float? = null,
        mode: WeaponMode? = null,
        left: Boolean? = null
    ): Result<Unit> {
        val colPath = "coop_rooms/$roomCode/actions"
        return try {
            val uid = requireUserId()
            require(roomCode.isNotBlank() && hostUid.isNotBlank()) { "Room metadata missing." }
            val docRef = db.collection("coop_rooms").document(roomCode).collection("actions").document()
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("hostUid", hostUid)
                put("playerId", playerId)
                put("actionType", actionType)
                wx?.let { put("wx", it.toDouble()) }
                wy?.let { put("wy", it.toDouble()) }
                cm?.let { put("cm", it.toDouble()) }
                mode?.let { put("mode", it.name) }
                left?.let { put("left", it) }
                put("createdAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colPath)
            Result.failure(e)
        }
    }

    suspend fun consumeAction(roomCode: String, actionId: String): Result<Unit> {
        val docPath = "coop_rooms/$roomCode/actions/$actionId"
        return try {
            requireUserId()
            db.collection("coop_rooms").document(roomCode).collection("actions").document(actionId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun parseHeartbeats(doc: DocumentSnapshot, raw: Any?): Map<String, Long> {
        val rawMap = raw as? Map<*, *> ?: return emptyMap()
        val result = mutableMapOf<String, Long>()
        for ((k, v) in rawMap) {
            val uid = k as? String ?: continue
            val ts = (doc.get(FieldPath.of("heartbeats", uid), DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) as? Timestamp)
                ?: (v as? Timestamp)
            if (ts != null) {
                result[uid] = ts.seconds
            }
        }
        return result
    }

    private fun parseRoomSummary(doc: DocumentSnapshot): OnlineRoomSummary? {
        val data = doc.data ?: return null
        val members = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return OnlineRoomSummary(
            roomCode = (data["roomCode"] as? String) ?: doc.id,
            hostUid = (data["hostUid"] as? String) ?: "",
            hostName = (data["hostName"] as? String) ?: "Host",
            status = (data["status"] as? String) ?: "LOBBY",
            memberCount = members.size,
            openForJoin = (data["openForJoin"] as? Boolean) ?: true,
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            memberUids = members,
            heartbeatsSeconds = parseHeartbeats(doc, data["heartbeats"])
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseRoomSnapshot(doc: DocumentSnapshot): OnlineRoomSnapshot? {
        val data = doc.data ?: return null
        val members = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val rawPlayers = (data["players"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
        val uidsByPlayer = mutableMapOf<String, String>()
        val parsedPlayers = rawPlayers.mapNotNull { row ->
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
        val rawUnits = (data["assignedUnits"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
        val parsedUnits = rawUnits.mapNotNull { row ->
            val entryId = row["entryId"] as? String ?: return@mapNotNull null
            val ownerId = row["ownerPlayerId"] as? String ?: return@mapNotNull null
            val tplId = row["templateId"] as? String ?: return@mapNotNull null
            val wOpt = (row["weaponOption"] as? String).orEmpty()
            CoopRosterUnit(entryId = entryId, ownerPlayerId = ownerId, templateId = tplId, weaponOption = wOpt)
        }
        val battleRaw = data["battleState"] as? Map<*, *>
        val battleMap = battleRaw?.entries?.associate { (k, v) -> k.toString() to v }
        val customTplRaw = (data["customTemplates"] as? List<*>)?.takeIf { it.isNotEmpty() }
        val parsedCustomTemplates = customTplRaw?.let { parseTemplatesMapList(it) }?.takeIf { it.isNotEmpty() }

        return OnlineRoomSnapshot(
            roomCode = (data["roomCode"] as? String) ?: doc.id,
            hostUid = (data["hostUid"] as? String) ?: "",
            hostName = (data["hostName"] as? String) ?: "Host",
            status = (data["status"] as? String) ?: "LOBBY",
            openForJoin = (data["openForJoin"] as? Boolean) ?: true,
            memberUids = members,
            heartbeatsSeconds = parseHeartbeats(doc, data["heartbeats"]),
            spawnAiEnemyIfSameFaction = (data["spawnAiEnemyIfSameFaction"] as? Boolean) ?: true,
            pointLimit = ((data["pointLimit"] as? Number)?.toInt() ?: 1000).coerceIn(500, 5000),
            players = parsedPlayers,
            playerUids = uidsByPlayer,
            assignedUnits = parsedUnits,
            battleMap = battleMap,
            customTemplates = parsedCustomTemplates
        )
    }

    private fun parseClientAction(doc: DocumentSnapshot): OnlineClientAction? {
        val data = doc.data ?: return null
        val userId = (data["userId"] as? String) ?: return null
        val hostUid = (data["hostUid"] as? String) ?: return null
        val playerId = (data["playerId"] as? String) ?: return null
        val actionType = (data["actionType"] as? String) ?: return null
        val modeStr = data["mode"] as? String
        val mode = modeStr?.let { m -> enumValues<WeaponMode>().firstOrNull { it.name == m } }
        return OnlineClientAction(
            actionId = doc.id,
            userId = userId,
            hostUid = hostUid,
            playerId = playerId,
            actionType = actionType,
            wx = (data["wx"] as? Number)?.toFloat(),
            wy = (data["wy"] as? Number)?.toFloat(),
            cm = (data["cm"] as? Number)?.toFloat(),
            mode = mode,
            left = data["left"] as? Boolean
        )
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

    private fun rosterUnitToMap(u: CoopRosterUnit): Map<String, Any> = mapOf(
        "entryId" to u.entryId,
        "ownerPlayerId" to u.ownerPlayerId,
        "templateId" to u.templateId,
        "weaponOption" to u.weaponOption
    )

    private fun safeDouble(v: Float): Double = if (v.isFinite()) v.toDouble() else 0.0

    private fun unitToMap(u: BattleUnit): Map<String, Any> = mapOf(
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
        "brutalisChargeBuffActive" to u.brutalisChargeBuffActive,
        "brutalisAttackStacks" to u.brutalisAttackStacks,
        "brutalisStackEarnedThisTurn" to u.brutalisStackEarnedThisTurn,
        "attachedLeaderUid" to (u.attachedLeaderUid ?: ""),
        "bodyguardUid" to (u.bodyguardUid ?: ""),
        "isHero" to u.isHero,
        "hasFeelNoPain" to u.hasFeelNoPain,
        "inheritedPassiveIds" to u.inheritedPassiveIds,
        "honourOfUltramarPendingRemoval" to u.honourOfUltramarPendingRemoval,
        "powerSwordProfile" to u.powerSwordProfile.name,
        "chaosLordMeleeChoice" to u.chaosLordMeleeChoice,
        "chaosLordGloryBuffActive" to u.chaosLordGloryBuffActive
    )

    private fun serializeBattleToNativeMap(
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
                "antiNonMonsterVehicleTriggered" to tp.antiNonMonsterVehicleTriggered,
                "heavyApplied" to tp.heavyApplied,
                "cleaveBonus" to tp.cleaveBonus,
                "darkPactChoice" to tp.darkPactChoice.name,
                "markedBonusApplied" to tp.markedBonusApplied,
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
            put("isAnimating", state.isAnimating)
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
            put("combatLogs", combatLogsToMapList(state.combatLogs.take(15)))
            movePreviewMap?.let { put("movePreview", it) }
            chargePreviewMap?.let { put("chargePreview", it) }
            targetPreviewMap?.let { put("targetPreview", it) }
            summaryMap?.let { put("summary", it) }
        }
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

    private fun parseCombatLogs(rawList: List<*>?): List<CombatLogEntry> {
        if (rawList == null) return emptyList()
        return rawList.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val stepRows = (m["steps"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
            val steps = stepRows.map { s ->
                val rawDice = (s["diceValues"] as? List<*>) ?: emptyList<Any>()
                val dice = rawDice.mapNotNull { (it as? Number)?.toInt() }
                val rawRerolls = (s["rerolls"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
                val rerolls = rawRerolls.map { rr ->
                    com.example.model.DiceRerollDetail(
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

    private fun templatesToMapList(templates: Map<String, UnitTemplate>): List<Map<String, Any>> {
        return templates.values.take(30).map { t ->
            mapOf(
                "id" to t.id,
                "name" to t.name,
                "faction" to t.faction.name,
                "archetype" to t.archetype.name,
                "role" to t.role,
                "points" to t.points,
                "squadSize" to t.squadSize,
                "woundsPerModel" to t.woundsPerModel,
                "moveCm" to t.moveCm,
                "toughness" to t.toughness,
                "save" to t.save,
                "invulnSave" to (t.invulnSave ?: 0),
                "armorPen" to t.armorPen,
                "strength" to t.strength,
                "damage" to t.damage,
                "attacksPerModel" to t.attacksPerModel,
                "range" to t.range,
                "ballisticSkill" to t.ballisticSkill,
                "weaponSkill" to t.weaponSkill,
                "leadership" to t.leadership,
                "objectiveControl" to t.objectiveControl,
                "baseDiameterMm" to t.baseDiameterMm,
                "isFly" to t.isFly,
                "isHero" to t.isHero,
                "feelNoPainTarget" to (t.feelNoPainTarget ?: 0),
                "mainWeaponName" to t.mainWeaponName,
                "mainWeaponAssault" to t.mainWeaponAssault,
                "mainWeaponHeavy" to t.mainWeaponHeavy,
                "mainWeaponPistol" to t.mainWeaponPistol,
                "mainSustainedHits" to t.mainSustainedHits,
                "mainMelta" to t.mainMelta,
                "mainTwinLinked" to t.mainTwinLinked,
                "mainRapidFire" to t.mainRapidFire,
                "mainAntiFly" to t.mainAntiFly,
                "mainCleave" to t.mainCleave,
                "mainSustainedNonMonsterVehicle" to t.mainSustainedNonMonsterVehicle,
                "meleeWeaponName" to t.meleeWeaponName,
                "meleeAttacks" to t.meleeAttacks,
                "meleeWeaponSkill" to t.meleeWeaponSkill,
                "meleeStrength" to t.meleeStrength,
                "meleeArmorPen" to t.meleeArmorPen,
                "meleeDamage" to t.meleeDamage,
                "meleeSustainedHits" to t.meleeSustainedHits,
                "meleeTwinLinked" to t.meleeTwinLinked,
                "meleeAntiNonMonsterVehicle" to t.meleeAntiNonMonsterVehicle,
                "leadableIds" to t.leadableIds,
                "pistolWeaponName" to t.pistolWeaponName,
                "pistolAttacks" to t.pistolAttacks,
                "pistolDamage" to t.pistolDamage,
                "pistolStrength" to t.pistolStrength,
                "pistolArmorPen" to t.pistolArmorPen,
                "pistolRange" to t.pistolRange,
                "pistolCooldown" to t.pistolCooldown,
                "pistolSustainedHits" to t.pistolSustainedHits,
                "pistolIsPistol" to t.pistolIsPistol,
                "pistolMelta" to t.pistolMelta,
                "pistolTwinLinked" to t.pistolTwinLinked,
                "pistolRapidFire" to t.pistolRapidFire,
                "pistolAntiFly" to t.pistolAntiFly,
                "skillName" to t.skillName,
                "skillDesc" to t.skillDesc,
                "skillCooldown" to t.skillCooldown,
                "passiveName" to t.passiveName,
                "passiveDesc" to t.passiveDesc,
                "weaponChoice" to (t.weaponChoice?.name ?: ""),
                "terminatorWeapon" to (t.terminatorWeapon?.name ?: ""),
                "legionaryWeapon" to (t.legionaryWeapon?.name ?: ""),
                "chaosLordWeaponChoice" to (t.chaosLordWeaponChoice?.name ?: ""),
                "chaosLordWeapons" to t.chaosLordWeapons,
                "auxRangedProfile" to weaponProfileToMap(t.auxRangedProfile),
                "auxMeleeProfile" to weaponProfileToMap(t.auxMeleeProfile),
                "warriorMeleeProfile" to weaponProfileToMap(t.warriorMeleeProfile),
                "warriorRangedProfile" to weaponProfileToMap(t.warriorRangedProfile),
                "terminatorHammerProfile" to weaponProfileToMap(t.terminatorHammerProfile),
                "terminatorClawsProfile" to weaponProfileToMap(t.terminatorClawsProfile),
                "legionaryBoltgunProfile" to weaponProfileToMap(t.legionaryBoltgunProfile),
                "legionaryChainswordProfile" to weaponProfileToMap(t.legionaryChainswordProfile)
            )
        }
    }

    private fun weaponProfileToMap(p: com.example.model.WeaponProfile?): Map<String, Any> {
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
            "sustainedNonMonsterVehicle" to p.sustainedNonMonsterVehicle
        )
    }

    private fun parseWeaponProfile(raw: Any?): com.example.model.WeaponProfile? {
        val m = raw as? Map<*, *> ?: return null
        val name = (m["name"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        return com.example.model.WeaponProfile(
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
            sustainedNonMonsterVehicle = (m["sustainedNonMonsterVehicle"] as? Number)?.toInt() ?: 0
        )
    }

    private fun parseTemplatesMapList(rawList: List<*>): Map<String, UnitTemplate> {
        val baseTemplates = DefaultCatalog.defaultTemplates.associateBy { it.id }.toMutableMap()
        val tplRows = rawList.mapNotNull { it as? Map<*, *> }
        for (row in tplRows) {
            val id = row["id"] as? String ?: continue
            val base = baseTemplates[id] ?: DefaultCatalog.defaultTemplates.first()
            val inv = (row["invulnSave"] as? Number)?.toInt() ?: 0
            val factionRaw = (row["faction"] as? String) ?: base.faction.name
            val archRaw = (row["archetype"] as? String) ?: base.archetype.name
            val wwcRaw = (row["weaponChoice"] as? String).orEmpty()
            val parsedChoice = if (wwcRaw.isBlank()) base.weaponChoice else {
                enumValues<WarriorWeaponChoice>().firstOrNull { it.name == wwcRaw } ?: base.weaponChoice
            }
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
            val parsedChaosLordWeapons = (row["chaosLordWeapons"] as? List<*>)
                ?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } }
                ?.takeIf { it.isNotEmpty() }
                ?: base.chaosLordWeapons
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
                mainCleave = (row["mainCleave"] as? Number)?.toInt() ?: base.mainCleave,
                mainSustainedNonMonsterVehicle = (row["mainSustainedNonMonsterVehicle"] as? Number)?.toInt() ?: base.mainSustainedNonMonsterVehicle,
                meleeWeaponName = (row["meleeWeaponName"] as? String) ?: base.meleeWeaponName,
                meleeAttacks = (row["meleeAttacks"] as? Number)?.toInt() ?: base.meleeAttacks,
                meleeWeaponSkill = (row["meleeWeaponSkill"] as? Number)?.toInt() ?: base.meleeWeaponSkill,
                meleeStrength = (row["meleeStrength"] as? Number)?.toInt() ?: base.meleeStrength,
                meleeArmorPen = (row["meleeArmorPen"] as? Number)?.toInt() ?: base.meleeArmorPen,
                meleeDamage = (row["meleeDamage"] as? Number)?.toInt() ?: base.meleeDamage,
                meleeSustainedHits = (row["meleeSustainedHits"] as? Number)?.toInt() ?: base.meleeSustainedHits,
                meleeTwinLinked = (row["meleeTwinLinked"] as? Boolean) ?: base.meleeTwinLinked,
                meleeAntiNonMonsterVehicle = (row["meleeAntiNonMonsterVehicle"] as? Number)?.toInt() ?: base.meleeAntiNonMonsterVehicle,
                leadableIds = (row["leadableIds"] as? List<*>)?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } } ?: base.leadableIds,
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
                weaponChoice = parsedChoice,
                terminatorWeapon = parsedTermWeapon,
                legionaryWeapon = parsedLegWeapon,
                chaosLordWeaponChoice = parsedChaosLordChoice,
                chaosLordWeapons = parsedChaosLordWeapons,
                auxRangedProfile = parseWeaponProfile(row["auxRangedProfile"]) ?: base.auxRangedProfile,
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

    private fun parseBattleUnit(row: Map<*, *>, baseTemplates: Map<String, UnitTemplate>): BattleUnit? {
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
            brutalisChargeBuffActive = (row["brutalisChargeBuffActive"] as? Boolean) ?: false,
            brutalisAttackStacks = ((row["brutalisAttackStacks"] as? Number)?.toInt() ?: 0).coerceIn(0, 4),
            brutalisStackEarnedThisTurn = (row["brutalisStackEarnedThisTurn"] as? Boolean) ?: false,
            attachedLeaderUid = (row["attachedLeaderUid"] as? String)?.ifBlank { null },
            bodyguardUid = (row["bodyguardUid"] as? String)?.ifBlank { null },
            isHero = (row["isHero"] as? Boolean) ?: tpl.isHero,
            hasFeelNoPain = (row["hasFeelNoPain"] as? Boolean) ?: (tpl.isHero || tpl.archetype == UnitArchetype.CAPTAIN_TITUS || tpl.feelNoPainTarget != null),
            inheritedPassiveIds = (row["inheritedPassiveIds"] as? List<*>)?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } } ?: emptyList(),
            honourOfUltramarPendingRemoval = (row["honourOfUltramarPendingRemoval"] as? Boolean) ?: false,
            powerSwordProfile = (row["powerSwordProfile"] as? String)?.let { pName ->
                com.example.model.PowerSwordProfile.entries.firstOrNull { it.name == pName }
            } ?: com.example.model.PowerSwordProfile.STRIKE,
            chaosLordMeleeChoice = ((row["chaosLordMeleeChoice"] as? Number)?.toInt() ?: 0).coerceIn(0, 1),
            chaosLordGloryBuffActive = (row["chaosLordGloryBuffActive"] as? Boolean) ?: false
        )
    }

    fun applyBattleMapToState(
        battleMap: Map<String, Any?>,
        current: BattleUiState,
        fallbackTemplates: Map<String, UnitTemplate>? = null
    ): BattleUiState? {
        return try {
            val rawTemplates = (battleMap["templates"] as? List<*>) ?: emptyList<Any>()
            val baseTemplates = if (rawTemplates.isNotEmpty()) {
                parseTemplatesMapList(rawTemplates)
            } else {
                fallbackTemplates ?: DefaultCatalog.defaultTemplates.associateBy { it.id }
            }

            val mapId = (battleMap["mapId"] as? Number)?.toLong() ?: 1L
            val sectorMap = if (current.map.id == mapId) current.map else SectorMap(mapId, MapGenerator.generateSectorMap(mapId))

            val unitRows = (battleMap["units"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
            val units = unitRows.mapNotNull { parseBattleUnit(it, baseTemplates) }.filter { it.isAlive }

            val resRows = (battleMap["reserveUnits"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
            val reserveUnits = resRows.mapNotNull { parseBattleUnit(it, baseTemplates) }

            val orderRows = (battleMap["coopTurnOrder"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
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

            val parsedLogs = parseCombatLogs(battleMap["combatLogs"] as? List<*>)
            val weaponModeRaw = (battleMap["weaponMode"] as? String) ?: WeaponMode.MAIN.name
            val parsedWeaponMode = enumValues<WeaponMode>().firstOrNull { it.name == weaponModeRaw } ?: WeaponMode.MAIN
            val darkPactRaw = (battleMap["selectedDarkPact"] as? String) ?: DarkPactChoice.NONE.name
            val parsedDarkPact = enumValues<DarkPactChoice>().firstOrNull { it.name == darkPactRaw } ?: DarkPactChoice.NONE
            val parsedCmStepChoice = (battleMap["cmStepChoice"] as? Number)?.toFloat() ?: 3f
            val parsedMoveMode = (battleMap["moveModeActive"] as? Boolean) ?: false
            val parsedChargeMode = (battleMap["chargeModeActive"] as? Boolean) ?: false
            val parsedIsAnimating = (battleMap["isAnimating"] as? Boolean) ?: false
            val parsedMovePreview = (battleMap["movePreview"] as? Map<*, *>)?.let { mp ->
                val pathList = (mp["path"] as? List<*>)?.mapNotNull { node ->
                    val nm = node as? Map<*, *> ?: return@mapNotNull null
                    val px = (nm["x"] as? Number)?.toFloat() ?: return@mapNotNull null
                    val py = (nm["y"] as? Number)?.toFloat() ?: return@mapNotNull null
                    WorldPos(px, py)
                } ?: emptyList()
                MovePreview(
                    targetX = (mp["targetX"] as? Number)?.toFloat() ?: 0f,
                    targetY = (mp["targetY"] as? Number)?.toFloat() ?: 0f,
                    distanceCm = (mp["distanceCm"] as? Number)?.toFloat() ?: 0f,
                    path = pathList
                )
            }
            val parsedChargePreview = (battleMap["chargePreview"] as? Map<*, *>)?.let { cp ->
                val uid = (cp["targetUid"] as? String)?.takeIf { it.isNotBlank() } ?: return@let null
                val pathList = (cp["path"] as? List<*>)?.mapNotNull { node ->
                    val nm = node as? Map<*, *> ?: return@mapNotNull null
                    val px = (nm["x"] as? Number)?.toFloat() ?: return@mapNotNull null
                    val py = (nm["y"] as? Number)?.toFloat() ?: return@mapNotNull null
                    WorldPos(px, py)
                } ?: emptyList()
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
                    antiNonMonsterVehicleTriggered = (tp["antiNonMonsterVehicleTriggered"] as? Boolean) ?: false,
                    heavyApplied = (tp["heavyApplied"] as? Boolean) ?: false,
                    cleaveBonus = (tp["cleaveBonus"] as? Number)?.toInt() ?: 0,
                    darkPactChoice = enumValues<DarkPactChoice>().firstOrNull { it.name == dpRaw } ?: DarkPactChoice.NONE,
                    markedBonusApplied = (tp["markedBonusApplied"] as? Boolean) ?: false,
                    inRange = (tp["inRange"] as? Boolean) ?: true,
                    hasLos = (tp["hasLos"] as? Boolean) ?: true
                )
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
                isAnimating = parsedIsAnimating,
                isAiThinking = (battleMap["aiThinking"] as? Boolean) ?: false,
                isCoopMode = (battleMap["coopMode"] as? Boolean) ?: true,
                activeCoopPlayerId = activePid,
                activeCoopPlayerName = (battleMap["activeCoopPlayerName"] as? String) ?: "",
                coopTurnIndex = (battleMap["coopTurnIndex"] as? Number)?.toInt() ?: 0,
                playerKills = (battleMap["playerKills"] as? Number)?.toInt() ?: 0,
                enemyKills = (battleMap["enemyKills"] as? Number)?.toInt() ?: 0,
                coopTurnOrder = turnOrder,
                summary = parsedSummary,
                combatLogs = parsedLogs,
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
            Log.w("OnlineCoopRepo", "Failed to apply battle snapshot", e)
            null
        }
    }
}
