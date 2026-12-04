package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OnlineClientAction
import com.example.data.OnlineCoopRepository
import com.example.data.OnlineRoomSnapshot
import com.example.data.OnlineRoomSummary
import com.example.data.ReconnectPromptInfo
import com.example.data.RoomPresencePolicy
import com.example.data.SavedOnlineSession
import com.example.data.buildReconnectPromptFromSnapshot
import com.example.data.extractDatabaseRootError
import com.example.data.isAbandonedEmptyRoom
import com.example.data.isDatabasePermissionDenied
import com.example.model.CoopPlayer
import com.example.model.CoopRosterUnit
import com.example.model.CoopState
import com.example.model.UnitTemplate
import com.example.model.WeaponMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class OnlineCoopViewModel(
    private val repository: OnlineCoopRepository,
    val currentUserId: String,
    val displayName: String
) : ViewModel() {

    private companion object {
        const val TAG = "OnlineCoopVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private var currentRoomCode: String? = null
    private val deletingRoomCodes = HashSet<String>()
    private var declinedReconnectCode: String? = null
    private var initialReconnectCheckDone = false

    private val _reconnectPrompt = MutableStateFlow<ReconnectPromptInfo?>(null)
    val reconnectPrompt: StateFlow<ReconnectPromptInfo?> = _reconnectPrompt.asStateFlow()

    private val _inRoomReconnectPrompt = MutableStateFlow<ReconnectPromptInfo?>(null)
    val inRoomReconnectPrompt: StateFlow<ReconnectPromptInfo?> = _inRoomReconnectPrompt.asStateFlow()

    private val _isConnectionLost = MutableStateFlow(false)
    val isConnectionLost: StateFlow<Boolean> = _isConnectionLost.asStateFlow()

    val myRoomsState: StateFlow<UiState<List<OnlineRoomSummary>>> = repository.observeMyRooms(currentUserId)
        .onEach { rooms ->
            if (currentRoomCode == null) {
                sweepAbandonedRooms(rooms)
                maybeProposeReconnectFromRooms(rooms)
            }
        }
        .map<List<OnlineRoomSummary>, UiState<List<OnlineRoomSummary>>> { UiState.Success(it) }
        .catch { error ->
            val dbError = extractDatabaseRootError(error)
            if (dbError == null && error is CancellationException) throw error
            val rootError = dbError ?: error
            Log.w(TAG, "Error observing online rooms", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load online rooms"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _activeRoom = MutableStateFlow<OnlineRoomSnapshot?>(null)
    val activeRoom: StateFlow<OnlineRoomSnapshot?> = _activeRoom.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _createError = MutableStateFlow<String?>(null)
    val createError: StateFlow<String?> = _createError.asStateFlow()

    private val _joinError = MutableStateFlow<String?>(null)
    val joinError: StateFlow<String?> = _joinError.asStateFlow()

    private val incomingActionsChannel = Channel<OnlineClientAction>(Channel.UNLIMITED)
    val incomingActions = incomingActionsChannel.receiveAsFlow()

    private val roomClosedChannel = Channel<String>(Channel.CONFLATED)
    val roomClosedEvents = roomClosedChannel.receiveAsFlow()

    private data class BattlePublishRequest(
        val roomCode: String,
        val state: BattleUiState,
        val templates: Map<String, UnitTemplate>,
        val status: String
    )

    private var roomObserverJob: Job? = null
    private var actionsObserverJob: Job? = null
    private var heartbeatJob: Job? = null
    private var connectionObserverJob: Job? = null
    private var currentPlayerSlotId: String = "p1"
    private val processedActionIds = HashSet<String>()
    private val battlePublishChannel = Channel<BattlePublishRequest>(Channel.CONFLATED)
    private var publishedTemplatesForRoom: String? = null
    private var publishedTemplatesHash: Int = 0

    init {
        viewModelScope.launch {
            checkReconnectOnEntry()
        }
        viewModelScope.launch {
            for (initialReq in battlePublishChannel) {
                var currentReq = initialReq
                var attempt = 0
                var showedSyncWarning = false
                while (currentRoomCode == currentReq.roomCode || currentReq.status == "FINISHED") {
                    // Coalesce to newest pending snapshot if one arrived while waiting/retrying
                    while (true) {
                        val newer = battlePublishChannel.tryReceive().getOrNull() ?: break
                        if (newer.status == "FINISHED" ||
                            newer.roomCode != currentReq.roomCode ||
                            newer.state.syncRevision >= currentReq.state.syncRevision
                        ) {
                            currentReq = newer
                            attempt = 0
                        }
                    }
                    val needTemplates = currentReq.roomCode != publishedTemplatesForRoom ||
                        currentReq.templates.hashCode() != publishedTemplatesHash
                    val result = repository.publishBattleSnapshot(
                        roomCode = currentReq.roomCode,
                        battleState = currentReq.state,
                        templates = currentReq.templates,
                        status = currentReq.status,
                        includeTemplates = needTemplates
                    )
                    if (result.isSuccess) {
                        publishedTemplatesForRoom = currentReq.roomCode
                        publishedTemplatesHash = currentReq.templates.hashCode()
                        if (showedSyncWarning && _errorMessage.value?.startsWith("Cloud sync delayed") == true) {
                            _errorMessage.value = null
                        }
                        break
                    }
                    val err = result.exceptionOrNull()
                    if (err is CancellationException) throw err
                    Log.w(TAG, "Failed to sync battle state to RTDB (attempt ${attempt + 1})", err)
                    val dbErr = err?.let { extractDatabaseRootError(it) }
                    if (isDatabasePermissionDenied(err)) {
                        _errorMessage.value = dbErr?.message ?: err?.message ?: "Cloud sync rejected by room rules."
                        break
                    }
                    attempt++
                    val delayMs = when (attempt) {
                        1 -> 350L
                        2 -> 800L
                        3 -> 1500L
                        else -> {
                            showedSyncWarning = true
                            _errorMessage.value = "Cloud sync delayed — retrying..."
                            3000L
                        }
                    }
                    delay(delayMs)
                    if (currentReq.status == "FINISHED" && attempt >= 3) break
                }
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
        _createError.value = null
        _joinError.value = null
    }

    fun clearCreateError() {
        _createError.value = null
    }

    fun clearJoinError() {
        _joinError.value = null
    }

    fun createOnlineRoom(
        hostName: String,
        initialPlayers: List<CoopPlayer>,
        initialUnits: List<CoopRosterUnit>,
        spawnAiIfSameFaction: Boolean,
        pointLimit: Int = 1000,
        templates: Map<String, UnitTemplate> = emptyMap(),
        onRoomReady: (roomCode: String, assignedSlot: String, isHost: Boolean) -> Unit
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _createError.value = null
            _errorMessage.value = null
            try {
                val res = kotlinx.coroutines.withTimeoutOrNull(25000L) {
                    repository.createOnlineRoom(
                        hostName = hostName.ifBlank { displayName },
                        initialPlayers = initialPlayers,
                        initialUnits = initialUnits,
                        spawnAiIfSameFaction = spawnAiIfSameFaction,
                        pointLimit = pointLimit,
                        templates = templates
                    )
                } ?: Result.failure(Exception("Room creation timed out. Please check your network connection."))

                res.onSuccess { code ->
                    currentPlayerSlotId = "p1"
                    declinedReconnectCode = null
                    _reconnectPrompt.value = null
                    _inRoomReconnectPrompt.value = null
                    _isConnectionLost.value = false
                    repository.saveLocalSession(
                        SavedOnlineSession(
                            roomCode = code,
                            userId = currentUserId,
                            slotId = "p1",
                            isHost = true,
                            hostName = hostName.ifBlank { displayName },
                            status = "LOBBY"
                        )
                    )
                    startObservingRoom(code, asHost = true)
                    onRoomReady(code, "p1", true)
                }.onFailure { err ->
                    val msg = err.message ?: "Unable to create online room."
                    _createError.value = msg
                    _errorMessage.value = msg
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun joinRoomByCode(
        roomCode: String,
        preferredSlotId: String,
        joinerName: String,
        onRoomReady: (roomCode: String, assignedSlot: String, isHost: Boolean) -> Unit
    ) {
        if (_isBusy.value) return
        val cleanCode = roomCode.trim()
        if (cleanCode.isBlank()) {
            _joinError.value = "Please enter the 6-digit Room Code."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _joinError.value = null
            _errorMessage.value = null
            try {
                val res = kotlinx.coroutines.withTimeoutOrNull(25000L) {
                    repository.joinOnlineRoomByCode(
                        roomCode = cleanCode,
                        preferredSlotId = preferredSlotId,
                        joinerName = joinerName.ifBlank { displayName }
                    )
                } ?: Result.failure(Exception("Joining room timed out. Please check your network connection."))

                res.onSuccess { assignedSlot ->
                    currentPlayerSlotId = assignedSlot
                    val isHost = assignedSlot == "p1"
                    declinedReconnectCode = null
                    _reconnectPrompt.value = null
                    _inRoomReconnectPrompt.value = null
                    _isConnectionLost.value = false
                    repository.saveLocalSession(
                        SavedOnlineSession(
                            roomCode = cleanCode,
                            userId = currentUserId,
                            slotId = assignedSlot,
                            isHost = isHost,
                            hostName = displayName,
                            status = "LOBBY"
                        )
                    )
                    startObservingRoom(cleanCode, asHost = isHost)
                    onRoomReady(cleanCode, assignedSlot, isHost)
                }.onFailure { err ->
                    val msg = err.message ?: "Could not join Room #$cleanCode."
                    _joinError.value = msg
                    _errorMessage.value = msg
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun rejoinExistingRoom(
        summary: OnlineRoomSummary,
        onRoomReady: (roomCode: String, assignedSlot: String, isHost: Boolean) -> Unit
    ) {
        val isHost = summary.hostUid == currentUserId
        joinRoomByCode(
            roomCode = summary.roomCode,
            preferredSlotId = if (isHost) "p1" else "p2",
            joinerName = displayName,
            onRoomReady = onRoomReady
        )
    }

    fun markDeclinedReconnectRoom(roomCode: String) {
        declinedReconnectCode = roomCode
        if (_reconnectPrompt.value?.roomCode == roomCode) {
            _reconnectPrompt.value = null
        }
    }

    fun refreshReconnectCandidateIfIdle() {
        if (currentRoomCode != null) return
        viewModelScope.launch {
            checkReconnectOnEntry()
        }
    }

    private suspend fun checkReconnectOnEntry() {
        if (currentRoomCode != null) return
        val saved = repository.loadLocalSession(currentUserId)
        val candidate = repository.findReconnectCandidate(currentUserId, saved)
        initialReconnectCheckDone = true
        if (candidate != null &&
            currentRoomCode == null &&
            candidate.roomCode != declinedReconnectCode &&
            candidate.roomCode !in deletingRoomCodes
        ) {
            _reconnectPrompt.value = candidate
        }
    }

    private fun maybeProposeReconnectFromRooms(rooms: List<OnlineRoomSummary>) {
        if (currentRoomCode != null || _reconnectPrompt.value != null) return
        if (!initialReconnectCheckDone) return
        val savedCode = repository.loadLocalSession(currentUserId)?.roomCode
        val candidateSummary = rooms
            .filter { room ->
                room.status != "FINISHED" &&
                    room.roomCode != declinedReconnectCode &&
                    room.roomCode !in deletingRoomCodes &&
                    (room.status == "ACTIVE" || room.roomCode == savedCode)
            }
            .sortedWith(
                compareByDescending<OnlineRoomSummary> { it.status == "ACTIVE" }
                    .thenByDescending { it.roomCode == savedCode }
                    .thenByDescending { it.updatedAtMs }
            )
            .firstOrNull() ?: return

        viewModelScope.launch {
            val found = repository.findReconnectCandidate(
                userId = currentUserId,
                savedSession = SavedOnlineSession(
                    roomCode = candidateSummary.roomCode,
                    userId = currentUserId,
                    slotId = if (candidateSummary.hostUid == currentUserId) "p1" else "p2",
                    isHost = candidateSummary.hostUid == currentUserId,
                    hostName = candidateSummary.hostName,
                    status = candidateSummary.status
                )
            )
            if (found != null &&
                currentRoomCode == null &&
                found.roomCode != declinedReconnectCode &&
                found.roomCode !in deletingRoomCodes
            ) {
                _reconnectPrompt.value = found
            }
        }
    }

    fun confirmReconnect(
        targetRoomCode: String? = null,
        onRoomReady: (roomCode: String, assignedSlot: String, isHost: Boolean) -> Unit
    ) {
        val activePrompt = _inRoomReconnectPrompt.value ?: _reconnectPrompt.value
        val code = targetRoomCode?.trim()?.takeIf { it.isNotBlank() }
            ?: activePrompt?.roomCode
            ?: currentRoomCode
            ?: repository.loadLocalSession(currentUserId)?.roomCode
            ?: return
        val preferredSlot = activePrompt?.takeIf { it.roomCode == code }?.assignedSlotId
            ?: repository.loadLocalSession(currentUserId)?.takeIf { it.roomCode == code }?.slotId
            ?: currentPlayerSlotId.ifBlank { "p2" }

        if (currentRoomCode == code) {
            if (_isBusy.value) return
            viewModelScope.launch {
                _isBusy.value = true
                _errorMessage.value = null
                _inRoomReconnectPrompt.value = null
                try {
                    val res = kotlinx.coroutines.withTimeoutOrNull(25000L) {
                        repository.joinOnlineRoomByCode(
                            roomCode = code,
                            preferredSlotId = preferredSlot,
                            joinerName = displayName
                        )
                    } ?: Result.failure(Exception("Reconnect timed out. Please check your network connection."))

                    res.onSuccess { assignedSlot ->
                        currentPlayerSlotId = assignedSlot
                        val isHost = assignedSlot == "p1"
                        _isConnectionLost.value = false
                        startObservingRoom(code, asHost = isHost)
                        onRoomReady(code, assignedSlot, isHost)
                    }.onFailure { err ->
                        _errorMessage.value = err.message ?: "Reconnect to Room #$code failed."
                    }
                } finally {
                    _isBusy.value = false
                }
            }
        } else {
            _reconnectPrompt.value = null
            _inRoomReconnectPrompt.value = null
            joinRoomByCode(
                roomCode = code,
                preferredSlotId = preferredSlot,
                joinerName = displayName,
                onRoomReady = onRoomReady
            )
        }
    }

    fun requestInRoomReconnectConfirm() {
        val code = currentRoomCode ?: return
        val snap = _activeRoom.value
        val saved = repository.loadLocalSession(currentUserId)
        val isHost = snap?.hostUid == currentUserId || (saved?.isHost == true)
        val round = (snap?.battleMap?.get("round") as? Number)?.toInt() ?: 0
        _inRoomReconnectPrompt.value = ReconnectPromptInfo(
            roomCode = code,
            hostName = snap?.hostName ?: saved?.hostName.orEmpty(),
            status = snap?.status ?: saved?.status ?: "ACTIVE",
            assignedSlotId = currentPlayerSlotId,
            isHost = isHost,
            aliveMembersCount = snap?.memberUids?.size ?: 1,
            totalMembersCount = snap?.memberUids?.size ?: 1,
            round = round
        )
    }

    fun declineReconnect(leaveRemoteRoom: Boolean = true) {
        val prompt = _reconnectPrompt.value ?: return
        declinedReconnectCode = prompt.roomCode
        _reconnectPrompt.value = null
        repository.clearLocalSession(currentUserId, onlyIfRoomCode = prompt.roomCode)
        if (leaveRemoteRoom) {
            viewModelScope.launch {
                if (prompt.isHost) {
                    repository.deleteOnlineRoom(prompt.roomCode, isHostOwned = true)
                } else {
                    repository.leaveOnlineRoom(prompt.roomCode)
                }
            }
        }
    }

    fun dismissInRoomReconnectPrompt(
        leaveRoomInstead: Boolean = false,
        finalInactiveBattle: BattleUiState? = null,
        templates: Map<String, UnitTemplate> = emptyMap()
    ) {
        _inRoomReconnectPrompt.value = null
        if (leaveRoomInstead) {
            leaveActiveRoom(finalInactiveBattle = finalInactiveBattle, templates = templates)
        }
    }

    fun sweepAbandonedRoomsIfNeeded() {
        val rooms = (myRoomsState.value as? UiState.Success)?.data ?: return
        sweepAbandonedRooms(rooms)
    }

    private fun sweepAbandonedRooms(rooms: List<OnlineRoomSummary>) {
        if (currentRoomCode != null) return
        val protectedPromptCode = _reconnectPrompt.value?.roomCode
        val protectedSavedCode = repository.loadLocalSession(currentUserId)?.roomCode
        val nowSec = System.currentTimeMillis() / 1000L
        val targets = rooms.filter { summary ->
            summary.roomCode !in deletingRoomCodes &&
                summary.roomCode != protectedPromptCode &&
                summary.roomCode != protectedSavedCode &&
                !(summary.status == "ACTIVE" && summary.roomCode != declinedReconnectCode) &&
                isAbandonedEmptyRoom(
                    summary = summary,
                    currentUid = currentUserId,
                    activeRoomCode = currentRoomCode,
                    nowSeconds = nowSec
                )
        }
        if (targets.isEmpty()) return
        deleteRoomSummaries(targets)
    }

    fun cleanupUnusedRooms() {
        if (_isBusy.value || currentRoomCode != null) return
        val rooms = (myRoomsState.value as? UiState.Success)?.data ?: return
        val nowSec = System.currentTimeMillis() / 1000L
        val targets = rooms.filter { room ->
            room.roomCode !in deletingRoomCodes && (
                room.status == "FINISHED" ||
                    (room.hostUid == currentUserId && room.otherAliveMembersCount(currentUserId, nowSec) == 0) ||
                    (room.hostUid != currentUserId && room.aliveMembersCount(nowSec) == 0)
                )
        }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                kotlinx.coroutines.withTimeoutOrNull(15000L) {
                    for (room in targets) {
                        if (!deletingRoomCodes.add(room.roomCode)) continue
                        try {
                            repository.deleteOnlineRoom(
                                roomCode = room.roomCode,
                                isHostOwned = room.hostUid == currentUserId
                            )
                        } finally {
                            deletingRoomCodes.remove(room.roomCode)
                        }
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteRoom(summary: OnlineRoomSummary) {
        if (_isBusy.value || summary.roomCode.isBlank()) return
        if (currentRoomCode == summary.roomCode) return
        viewModelScope.launch {
            _isBusy.value = true
            _joinError.value = null
            _errorMessage.value = null
            try {
                val res = kotlinx.coroutines.withTimeoutOrNull(15000L) {
                    if (deletingRoomCodes.add(summary.roomCode)) {
                        try {
                            repository.deleteOnlineRoom(
                                roomCode = summary.roomCode,
                                isHostOwned = summary.hostUid == currentUserId
                            )
                        } finally {
                            deletingRoomCodes.remove(summary.roomCode)
                        }
                    } else {
                        Result.success(Unit)
                    }
                } ?: Result.failure(Exception("Room deletion timed out."))

                res.onFailure { err ->
                    val msg = err.message ?: "Could not delete Room #${summary.roomCode}."
                    _joinError.value = msg
                    _errorMessage.value = msg
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun deleteRoomSummaries(targets: List<OnlineRoomSummary>) {
        viewModelScope.launch {
            for (room in targets) {
                if (!deletingRoomCodes.add(room.roomCode)) continue
                try {
                    repository.deleteOnlineRoom(
                        roomCode = room.roomCode,
                        isHostOwned = room.hostUid == currentUserId
                    )
                } finally {
                    deletingRoomCodes.remove(room.roomCode)
                }
            }
        }
    }

    private fun startObservingRoom(roomCode: String, asHost: Boolean) {
        stopRoomListeners()
        currentRoomCode = roomCode
        processedActionIds.clear()

        repository.attachDisconnectCleanup(
            roomCode = roomCode,
            slotId = currentPlayerSlotId,
            isHost = asHost,
            isLobby = (_activeRoom.value?.status ?: "LOBBY") == "LOBBY"
        )

        roomObserverJob = viewModelScope.launch {
            var sawNonNullSnapshot = false
            repository.observeRoom(roomCode)
                .retryWhen { cause, attempt ->
                    if (cause is CancellationException) return@retryWhen false
                    if (isDatabasePermissionDenied(cause)) return@retryWhen false
                    val dbErr = extractDatabaseRootError(cause)
                    Log.w(TAG, "Room listener error (retrying attempt ${attempt + 1})", dbErr ?: cause)
                    delay(((attempt + 1) * 750L).coerceAtMost(5000L))
                    currentRoomCode == roomCode
                }
                .catch { error ->
                    val dbError = extractDatabaseRootError(error)
                    if (dbError == null && error is CancellationException) throw error
                    _errorMessage.value = (dbError ?: error).message ?: "Connection lost to Room #$roomCode"
                }
                .collect { snap ->
                    _activeRoom.value = snap
                    if (snap != null) {
                        sawNonNullSnapshot = true
                        val resolvedSlot = snap.playerUids.entries.firstOrNull { it.value == currentUserId }?.key
                        if (resolvedSlot != null) {
                            currentPlayerSlotId = resolvedSlot
                        }
                        val resolvedIsHost = snap.hostUid == currentUserId
                        if (snap.status == "FINISHED") {
                            repository.detachDisconnectCleanup(cancelRemote = true)
                            repository.clearLocalSession(currentUserId, onlyIfRoomCode = roomCode)
                            _inRoomReconnectPrompt.value = null
                            _isConnectionLost.value = false
                        } else {
                            repository.saveLocalSession(
                                SavedOnlineSession(
                                    roomCode = roomCode,
                                    userId = currentUserId,
                                    slotId = currentPlayerSlotId,
                                    isHost = resolvedIsHost,
                                    hostName = snap.hostName,
                                    status = snap.status
                                )
                            )
                            repository.attachDisconnectCleanup(
                                roomCode = roomCode,
                                slotId = currentPlayerSlotId,
                                isHost = resolvedIsHost,
                                isLobby = snap.status == "LOBBY"
                            )
                        }
                        if (resolvedIsHost && actionsObserverJob?.isActive != true) {
                            startObservingHostActions(roomCode)
                        }
                    } else if (sawNonNullSnapshot && currentRoomCode == roomCode) {
                        repository.clearLocalSession(currentUserId, onlyIfRoomCode = roomCode)
                        stopRoomListeners()
                        roomClosedChannel.trySend("Room #$roomCode was closed.")
                    }
                }
        }
        if (asHost) {
            startObservingHostActions(roomCode)
        }
        startRoomHeartbeat(roomCode, asHost)
        startConnectionMonitor(roomCode)
    }

    private fun startConnectionMonitor(roomCode: String) {
        connectionObserverJob?.cancel()
        connectionObserverJob = viewModelScope.launch {
            var sawConnected = false
            var pendingDisconnectJob: Job? = null
            repository.observeConnectionStatus().collect { connected ->
                if (currentRoomCode != roomCode) return@collect
                if (connected) {
                    pendingDisconnectJob?.cancel()
                    pendingDisconnectJob = null
                    if (!sawConnected) {
                        sawConnected = true
                    } else if (_isConnectionLost.value) {
                        _isConnectionLost.value = false
                        val snap = _activeRoom.value
                        if (snap == null || snap.status != "FINISHED") {
                            requestInRoomReconnectConfirm()
                        }
                    }
                } else if (sawConnected && _activeRoom.value?.status != "FINISHED") {
                    if (pendingDisconnectJob?.isActive != true && !_isConnectionLost.value) {
                        pendingDisconnectJob = launch {
                            delay(2500L)
                            if (currentRoomCode == roomCode && _activeRoom.value?.status != "FINISHED") {
                                _isConnectionLost.value = true
                                _errorMessage.value = "Connection lost to Room #$roomCode — waiting to reconnect..."
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startRoomHeartbeat(roomCode: String, asHost: Boolean) {
        heartbeatJob?.cancel()
        heartbeatJob = viewModelScope.launch {
            while (currentRoomCode == roomCode) {
                val snap = _activeRoom.value
                if (snap?.status == "FINISHED") break
                repository.sendRoomHeartbeat(roomCode)
                val currentSnap = _activeRoom.value
                if ((asHost || currentSnap?.hostUid == currentUserId) &&
                    currentSnap != null &&
                    currentSnap.status == "LOBBY" &&
                    currentSnap.hostUid == currentUserId
                ) {
                    val nowSec = System.currentTimeMillis() / 1000L
                    val hasStaleGuest = currentSnap.memberUids.any { memberUid ->
                        memberUid != currentUserId &&
                            (currentSnap.heartbeatsSeconds[memberUid]?.let { (nowSec - it) > RoomPresencePolicy.STALE_GUEST_EVICT_SEC } == true)
                    }
                    if (hasStaleGuest) {
                        repository.evictStaleGuestsInLobby(roomCode)
                    }
                }
                delay(RoomPresencePolicy.HEARTBEAT_INTERVAL_MS)
            }
        }
    }

    private fun startObservingHostActions(roomCode: String) {
        actionsObserverJob?.cancel()
        actionsObserverJob = viewModelScope.launch {
            repository.observeRoomActions(roomCode, currentUserId)
                .retryWhen { cause, attempt ->
                    if (cause is CancellationException) return@retryWhen false
                    if (isDatabasePermissionDenied(cause)) return@retryWhen false
                    val dbErr = extractDatabaseRootError(cause)
                    Log.w(TAG, "Actions listener error (retrying attempt ${attempt + 1})", dbErr ?: cause)
                    delay(((attempt + 1) * 750L).coerceAtMost(5000L))
                    currentRoomCode == roomCode
                }
                .catch { error ->
                    val dbError = extractDatabaseRootError(error)
                    if (dbError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing client actions", dbError ?: error)
                }
                .onCompletion {
                    actionsObserverJob = null
                }
                .collect { actions ->
                    for (action in actions) {
                        if (processedActionIds.add(action.actionId)) {
                            incomingActionsChannel.trySend(action)
                            launch {
                                repository.consumeAction(roomCode, action.actionId)
                            }
                        }
                    }
                }
        }
    }

    fun syncHostLobby(coopState: CoopState, templates: Map<String, UnitTemplate> = emptyMap()) {
        val code = currentRoomCode ?: coopState.roomCode
        val snap = _activeRoom.value
        if (code.isBlank()) return
        val uidMap = snap?.playerUids ?: mapOf("p1" to currentUserId)
        viewModelScope.launch {
            if (snap != null && snap.hostUid != currentUserId) {
                repository.updateMemberLobby(code, coopState).onFailure { err ->
                    _errorMessage.value = err.message ?: "Failed to sync roster changes."
                }
            } else {
                repository.updateHostLobby(code, coopState, uidMap, templates).onFailure { err ->
                    _errorMessage.value = err.message ?: "Failed to sync room changes."
                }
            }
        }
    }

    fun publishBattleState(state: BattleUiState, templates: Map<String, UnitTemplate>) {
        val code = currentRoomCode ?: return
        val snap = _activeRoom.value
        if (snap != null && (snap.hostUid != currentUserId || snap.status == "FINISHED")) return
        val nextStatus = if (state.summary != null || !state.active) "FINISHED" else "ACTIVE"
        battlePublishChannel.trySend(BattlePublishRequest(code, state, templates, nextStatus))
    }

    fun submitClientAction(
        actionType: String,
        unitUid: String? = null,
        targetUid: String? = null,
        wx: Float? = null,
        wy: Float? = null,
        cm: Float? = null,
        mode: WeaponMode? = null,
        left: Boolean? = null
    ) {
        val snap = _activeRoom.value ?: return
        val code = snap.roomCode.ifBlank { currentRoomCode ?: return }
        if (snap.hostUid.isBlank() || snap.status != "ACTIVE") return
        viewModelScope.launch {
            var res = repository.submitClientAction(
                roomCode = code,
                hostUid = snap.hostUid,
                playerId = currentPlayerSlotId,
                actionType = actionType,
                unitUid = unitUid,
                targetUid = targetUid,
                wx = wx,
                wy = wy,
                cm = cm,
                mode = mode,
                left = left
            )
            if (res.isFailure) {
                val err = res.exceptionOrNull()
                if (!isDatabasePermissionDenied(err)) {
                    delay(350L)
                    res = repository.submitClientAction(
                        roomCode = code,
                        hostUid = snap.hostUid,
                        playerId = currentPlayerSlotId,
                        actionType = actionType,
                        unitUid = unitUid,
                        targetUid = targetUid,
                        wx = wx,
                        wy = wy,
                        cm = cm,
                        mode = mode,
                        left = left
                    )
                }
            }
            res.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to send command to Host."
            }
        }
    }

    fun leaveActiveRoom(
        finalInactiveBattle: BattleUiState? = null,
        templates: Map<String, UnitTemplate> = emptyMap()
    ) {
        val code = currentRoomCode
        val snap = _activeRoom.value
        val isHost = snap != null && snap.hostUid == currentUserId
        val alreadyFinished = snap?.status == "FINISHED"
        val nowSec = System.currentTimeMillis() / 1000L
        val otherAlivePeers = if (snap != null) {
            snap.memberUids.count { memberUid ->
                memberUid != currentUserId &&
                    (snap.heartbeatsSeconds[memberUid]?.let { (nowSec - it) <= RoomPresencePolicy.MEMBER_ALIVE_WINDOW_SEC } == true)
            }
        } else 0

        stopRoomListeners()
        if (!code.isNullOrBlank()) {
            declinedReconnectCode = code
            repository.clearLocalSession(currentUserId, onlyIfRoomCode = code)
            _reconnectPrompt.value = null
            viewModelScope.launch {
                when {
                    isHost && (alreadyFinished || finalInactiveBattle == null || otherAlivePeers == 0) -> {
                        repository.deleteOnlineRoom(code, isHostOwned = true)
                    }
                    isHost && finalInactiveBattle != null && otherAlivePeers > 0 -> {
                        repository.publishBattleSnapshot(code, finalInactiveBattle, templates, "FINISHED")
                    }
                    else -> {
                        repository.leaveOnlineRoom(code)
                    }
                }
            }
        }
    }

    fun applyRemoteBattleSnapshot(
        battleMap: Map<String, Any?>,
        current: BattleUiState,
        fallbackTemplates: Map<String, UnitTemplate>? = null
    ): BattleUiState? = repository.applyBattleMapToState(battleMap, current, fallbackTemplates)

    fun stopRoomListeners() {
        connectionObserverJob?.cancel()
        connectionObserverJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        roomObserverJob?.cancel()
        roomObserverJob = null
        actionsObserverJob?.cancel()
        actionsObserverJob = null
        repository.detachDisconnectCleanup(cancelRemote = true)
        currentRoomCode = null
        publishedTemplatesForRoom = null
        publishedTemplatesHash = 0
        _activeRoom.value = null
        _inRoomReconnectPrompt.value = null
        _isConnectionLost.value = false
        processedActionIds.clear()
    }

    override fun onCleared() {
        super.onCleared()
        stopRoomListeners()
    }
}
