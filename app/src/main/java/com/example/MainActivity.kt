package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.OnlineCoopRepository
import com.example.data.ReconnectPromptInfo
import com.example.model.AppScreen
import com.example.model.CoopSlotMode
import com.example.model.CoopState
import com.example.ui.battle.BattleScreen
import com.example.ui.menu.CoopGoogleAuthScreen
import com.example.ui.menu.CoopLobbyScreen
import com.example.ui.menu.LoadGameScreen
import com.example.ui.menu.MainMenuScreen
import com.example.ui.menu.ReconnectConfirmDialog
import com.example.ui.menu.SettingsScreen
import com.example.ui.menu.authStateFlow
import com.example.ui.menu.resolveSignedInCommanderName
import com.example.ui.menu.signOutGoogleAccount
import com.example.ui.setup.SetupScreen
import com.example.ui.theme.CrimsonSectorTheme
import com.example.viewmodel.BattleUiState
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.OnlineCoopViewModel
import com.example.viewmodel.SetupUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            CrimsonSectorTheme {
                val vm: GameViewModel = viewModel()
                val setupState by vm.setupState.collectAsStateWithLifecycle()
                val battleState by vm.battleState.collectAsStateWithLifecycle()
                val currentScreen by vm.currentScreen.collectAsStateWithLifecycle()
                val coopState by vm.coopState.collectAsStateWithLifecycle()
                val settingsState by vm.settingsState.collectAsStateWithLifecycle()
                val savedConfig by vm.savedConfig.collectAsStateWithLifecycle()
                val savedSkirmishBattle by vm.savedSkirmishBattle.collectAsStateWithLifecycle()

                val context = LocalContext.current
                val menuScope = rememberCoroutineScope()
                val topAuth = remember { runCatching { Firebase.auth }.getOrNull() }
                val topUser by remember(topAuth) {
                    topAuth?.authStateFlow() ?: flowOf(null)
                }.collectAsStateWithLifecycle(initialValue = topAuth?.currentUser)
                val menuOnlineRepo = remember(context) { OnlineCoopRepository(context.applicationContext) }
                var pendingAutoReconnectRoomCode by remember { mutableStateOf<String?>(null) }
                var declinedRoomCodes by remember { mutableStateOf<Set<String>>(emptySet()) }
                var menuReconnectPrompt by remember { mutableStateOf<ReconnectPromptInfo?>(null) }

                LaunchedEffect(currentScreen, topUser?.uid, coopState.inRoom, declinedRoomCodes) {
                    val uid = topUser?.uid
                    if (currentScreen == AppScreen.MAIN_MENU &&
                        uid != null &&
                        !coopState.inRoom &&
                        pendingAutoReconnectRoomCode == null
                    ) {
                        val saved = menuOnlineRepo.loadLocalSession(uid)
                        val candidate = menuOnlineRepo.findReconnectCandidate(uid, saved)
                        menuReconnectPrompt = candidate?.takeIf { it.roomCode !in declinedRoomCodes }
                    } else if (currentScreen != AppScreen.MAIN_MENU) {
                        menuReconnectPrompt = null
                    }
                }

                // Apply screen brightness from Settings to window attributes safely
                LaunchedEffect(settingsState.screenBrightness) {
                    runCatching {
                        val lp = window.attributes
                        lp.screenBrightness = (settingsState.screenBrightness - 0.35f).coerceIn(0.15f, 1.0f)
                        window.attributes = lp
                    }
                }

                val isCoopScreen = currentScreen == AppScreen.COOP_LOBBY || currentScreen == AppScreen.COOP_BATTLE

                if (isCoopScreen) {
                    CoopFlowHost(
                        currentScreen = currentScreen,
                        coopState = coopState,
                        battleState = battleState,
                        setupState = setupState,
                        vm = vm,
                        pendingAutoReconnectRoomCode = pendingAutoReconnectRoomCode,
                        onConsumePendingAutoReconnect = { pendingAutoReconnectRoomCode = null },
                        declinedRoomCodes = declinedRoomCodes,
                        onDeclineRoomCode = { code -> declinedRoomCodes = declinedRoomCodes + code }
                    )
                } else {
                    Crossfade(targetState = currentScreen, label = "main_navigation") { screen ->
                        when (screen) {
                            AppScreen.MAIN_MENU -> MainMenuScreen(
                                onNavigate = vm::setScreen
                            )
                            AppScreen.LOAD_GAME -> LoadGameScreen(
                                savedBattle = savedSkirmishBattle,
                                savedConfig = savedConfig,
                                onBack = { vm.setScreen(AppScreen.MAIN_MENU) },
                                onLoadBattle = vm::loadSavedSkirmishBattle,
                                onLoadRoster = vm::loadSavedSetupAndOpen
                            )
                            AppScreen.SKIRMISH_SETUP -> SetupScreen(
                                state = setupState,
                                onBackToMenu = { vm.setScreen(AppScreen.MAIN_MENU) },
                                onSelectPlayerFaction = vm::selectPlayerFaction,
                                onSelectEnemyFaction = vm::selectEnemyFaction,
                                onToggleP2Enabled = vm::toggleP2Enabled,
                                onToggleP4Enabled = vm::toggleP4Enabled,
                                onPointLimitChange = vm::setPointLimit,
                                onSave = vm::saveSetupToDatabase,
                                onReset = vm::resetSetupToDefaults,
                                onRandomize = vm::randomizeRosterForPlayer,
                                onAddUnit = vm::addRosterUnitForPlayer,
                                onRemoveSlot = vm::removeRosterSlotForPlayer,
                                onSetSlotWeapon = vm::setRosterSlotWeapon,
                                onSetSlotSquadSize = vm::setRosterSlotSquadSize,
                                onEditTemplate = vm::openStatEditor,
                                onCloseEditor = vm::closeStatEditor,
                                onSaveTemplate = vm::saveEditedTemplate,
                                onDeploy = vm::deployToBattle
                            )
                            AppScreen.SKIRMISH_BATTLE -> BattleScreen(
                                state = battleState,
                                onWorldTap = vm::onWorldTapped,
                                onToggleMoveMode = vm::toggleMoveMode,
                                onAdvanceMove = vm::advanceMove,
                                onSetCmStep = vm::setCmStep,
                                onWalkForwardCm = vm::walkForwardCm,
                                onConfirmMove = vm::confirmMovePreview,
                                onCancelMove = vm::cancelMovePreview,
                                onToggleChargeMode = vm::toggleChargeMode,
                                onConfirmCharge = vm::confirmChargeRoll,
                                onCancelCharge = vm::cancelChargePreview,
                                onConfirmStrike = vm::confirmStrike,
                                onSelectDarkPact = vm::selectDarkPact,
                                onSelectWeaponMode = vm::selectWeaponMode,
                                onSwitchPowerSwordProfile = vm::switchPowerSwordProfile,
                                onSwitchChaosLordMelee = vm::switchChaosLordMelee,
                                onActivatePartnerSkill = vm::activateAttachedPartnerSkill,
                                onRotateUnit = vm::rotateSelectedUnit,
                                onFightFirst = vm::triggerFightFirst,
                                onEndTurn = vm::endPlayerTurn,
                                onToggleAutoFocus = vm::toggleAutoFocus,
                                onCenterCamera = vm::centerCamera,
                                onToggleSound = vm::toggleSound,
                                onToggleUnitCard = vm::toggleUnitCardCollapsed,
                                onDismissTurnSplash = vm::dismissTurnSplash,
                                onSelectReserveUnit = vm::selectReserveUnit,
                                onSaveBattle = vm::saveSkirmishBattleToDatabase,
                                onJoinSquad = vm::joinSquad,
                                onExecuteSporeMineAi = vm::executeSporeMineAi,
                                onToggleSupercharge = vm::toggleSupercharge,
                                onExitToSetup = vm::returnToSetup
                            )
                            AppScreen.SETTINGS -> SettingsScreen(
                                state = settingsState,
                                onBack = { vm.setScreen(AppScreen.MAIN_MENU) },
                                onUpdateSettings = vm::updateSettings
                            )
                            AppScreen.COOP_LOBBY, AppScreen.COOP_BATTLE -> Unit
                        }
                    }

                    val activeMenuPrompt = menuReconnectPrompt
                    if (currentScreen == AppScreen.MAIN_MENU && activeMenuPrompt != null) {
                        ReconnectConfirmDialog(
                            prompt = activeMenuPrompt,
                            isBusy = false,
                            onConfirmReconnect = {
                                pendingAutoReconnectRoomCode = activeMenuPrompt.roomCode
                                menuReconnectPrompt = null
                                vm.setScreen(AppScreen.COOP_LOBBY)
                            },
                            onDeclineReconnect = {
                                val declined = activeMenuPrompt
                                declinedRoomCodes = declinedRoomCodes + declined.roomCode
                                menuReconnectPrompt = null
                                topUser?.uid?.let { uid ->
                                    menuOnlineRepo.clearLocalSession(uid, onlyIfRoomCode = declined.roomCode)
                                }
                                menuScope.launch {
                                    if (declined.isHost) {
                                        menuOnlineRepo.deleteOnlineRoom(declined.roomCode, isHostOwned = true)
                                    } else {
                                        menuOnlineRepo.leaveOnlineRoom(declined.roomCode)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoopFlowHost(
    currentScreen: AppScreen,
    coopState: CoopState,
    battleState: BattleUiState,
    setupState: SetupUiState,
    vm: GameViewModel,
    pendingAutoReconnectRoomCode: String? = null,
    onConsumePendingAutoReconnect: () -> Unit = {},
    declinedRoomCodes: Set<String> = emptySet(),
    onDeclineRoomCode: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val authScope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    val auth = remember {
        runCatching { Firebase.auth }.getOrNull()
    }
    val currentUser by remember(auth) {
        auth?.authStateFlow() ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = auth?.currentUser)

    val user = currentUser
    if (user == null) {
        LaunchedEffect(currentScreen) {
            vm.onlineLobbySyncPublisher = null
            vm.onlineHostStatePublisher = null
            vm.onlineClientActionSender = null
            if (currentScreen == AppScreen.COOP_BATTLE) {
                vm.setScreen(AppScreen.COOP_LOBBY)
            }
        }
        CoopGoogleAuthScreen(
            onBackToMenu = {
                vm.resetOnlineCoopState()
                vm.setScreen(AppScreen.MAIN_MENU)
            },
            onAuthSuccess = {}
        )
    } else {
        key(user.uid) {
            val onlineDisplayName = remember(user.uid, user.displayName, user.email) {
                resolveSignedInCommanderName(context, user)
            }

            val onlineVm: OnlineCoopViewModel = viewModel(
                key = "online_${user.uid}",
                factory = viewModelFactory {
                    initializer {
                        OnlineCoopViewModel(
                            repository = OnlineCoopRepository(context.applicationContext),
                            currentUserId = user.uid,
                            displayName = onlineDisplayName
                        )
                    }
                }
            )

            val myRoomsState by onlineVm.myRoomsState.collectAsStateWithLifecycle()
            val activeRoom by onlineVm.activeRoom.collectAsStateWithLifecycle()
            val isOnlineBusy by onlineVm.isBusy.collectAsStateWithLifecycle()
            val onlineError by onlineVm.errorMessage.collectAsStateWithLifecycle()
            val onlineCreateError by onlineVm.createError.collectAsStateWithLifecycle()
            val onlineJoinError by onlineVm.joinError.collectAsStateWithLifecycle()
            val reconnectPrompt by onlineVm.reconnectPrompt.collectAsStateWithLifecycle()
            val inRoomReconnectPrompt by onlineVm.inRoomReconnectPrompt.collectAsStateWithLifecycle()
            val isConnectionLost by onlineVm.isConnectionLost.collectAsStateWithLifecycle()

            LaunchedEffect(declinedRoomCodes) {
                declinedRoomCodes.forEach { onlineVm.markDeclinedReconnectRoom(it) }
            }

            LaunchedEffect(pendingAutoReconnectRoomCode, user.uid) {
                val targetCode = pendingAutoReconnectRoomCode ?: return@LaunchedEffect
                onConsumePendingAutoReconnect()
                onlineVm.confirmReconnect(targetRoomCode = targetCode) { roomCode, assignedSlot, isHost ->
                    vm.enterOnlineRoom(roomCode, assignedSlot, isHost)
                }
            }

            LaunchedEffect(user.uid, onlineDisplayName) {
                if (coopState.hostCommanderName == "Commander 1") {
                    vm.updateHostCommanderName(onlineDisplayName)
                }
                if (coopState.joinCommanderName == "Commander 2") {
                    vm.updateJoinCommanderName(onlineDisplayName)
                }
            }

            val remoteSyncTracker = remember(user.uid) {
                object {
                    var roomCode: String = ""
                    var lastAppliedRevision: Long = 0L
                }
            }

            DisposableEffect(onlineVm, vm) {
                vm.onlineLobbySyncPublisher = { st, templates ->
                    onlineVm.syncHostLobby(st, templates)
                }
                vm.onlineHostStatePublisher = { st, templates ->
                    onlineVm.publishBattleState(st, templates)
                }
                vm.onlineClientActionSender = { actionType, unitUid, targetUid, wx, wy, cm, mode, left ->
                    onlineVm.submitClientAction(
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
                onDispose {
                    vm.onlineLobbySyncPublisher = null
                    vm.onlineHostStatePublisher = null
                    vm.onlineClientActionSender = null
                }
            }

            LaunchedEffect(activeRoom) {
                val room = activeRoom ?: return@LaunchedEffect
                if (remoteSyncTracker.roomCode != room.roomCode) {
                    remoteSyncTracker.roomCode = room.roomCode
                    remoteSyncTracker.lastAppliedRevision = 0L
                }
                val mySlot = room.playerUids.entries.firstOrNull { it.value == user.uid }?.key
                val isHost = room.hostUid == user.uid
                vm.applyOnlineRoomSnapshot(
                    roomCode = room.roomCode,
                    hostName = room.hostName,
                    players = room.players,
                    assignedUnits = room.assignedUnits,
                    spawnAi = room.spawnAiEnemyIfSameFaction,
                    status = room.status,
                    customTemplates = room.customTemplates,
                    pointLimit = room.pointLimit,
                    localSlotId = mySlot,
                    isHost = isHost
                )
                val bMap = room.battleMap
                if (bMap != null && (room.status == "ACTIVE" || room.status == "FINISHED")) {
                    val incomingRev = (bMap["syncRevision"] as? Number)?.toLong() ?: 0L
                    val curBattle = vm.battleState.value
                    if (isHost) {
                        if (!curBattle.active || !curBattle.isCoopMode) {
                            val synced = onlineVm.applyRemoteBattleSnapshot(
                                battleMap = bMap,
                                current = curBattle,
                                fallbackTemplates = room.customTemplates ?: setupState.templates
                            )
                            if (synced != null) {
                                vm.restoreOnlineBattleState(synced, room.status, isHost = true)
                                if (incomingRev > 0L) {
                                    remoteSyncTracker.lastAppliedRevision = maxOf(remoteSyncTracker.lastAppliedRevision, incomingRev)
                                }
                            }
                        }
                    } else {
                        val isDuplicateHeartbeat = room.status == "ACTIVE" &&
                            incomingRev > 0L &&
                            incomingRev <= remoteSyncTracker.lastAppliedRevision &&
                            curBattle.active &&
                            curBattle.isCoopMode &&
                            currentScreen == AppScreen.COOP_BATTLE
                        if (!isDuplicateHeartbeat) {
                            val synced = onlineVm.applyRemoteBattleSnapshot(
                                battleMap = bMap,
                                current = curBattle,
                                fallbackTemplates = room.customTemplates
                            )
                            if (synced != null) {
                                vm.restoreOnlineBattleState(synced, room.status, isHost = false)
                                if (incomingRev > 0L) {
                                    remoteSyncTracker.lastAppliedRevision = maxOf(remoteSyncTracker.lastAppliedRevision, incomingRev)
                                }
                            }
                        }
                    }
                }
                if (!isHost && room.status == "FINISHED" && !vm.coopState.value.inRoom) {
                    onlineVm.stopRoomListeners()
                }
            }

            LaunchedEffect(onlineVm) {
                onlineVm.incomingActions.collect { act ->
                    vm.executeRemoteCoopAction(
                        senderPlayerId = act.playerId,
                        actionType = act.actionType,
                        unitUid = act.unitUid,
                        targetUid = act.targetUid,
                        wx = act.wx,
                        wy = act.wy,
                        cm = act.cm,
                        mode = act.mode,
                        left = act.left
                    )
                }
            }

            LaunchedEffect(onlineVm) {
                onlineVm.roomClosedEvents.collect { notice ->
                    if (vm.coopState.value.inRoom) {
                        vm.resetOnlineCoopState(notice)
                    }
                }
            }

            val activeCoopTemplates = if (coopState.networkRole == com.example.model.CoopNetworkRole.CLIENT) {
                coopState.remoteTemplates ?: setupState.templates
            } else {
                setupState.templates
            }

            Crossfade(targetState = currentScreen, label = "coop_navigation") { coopScreen ->
                if (coopScreen == AppScreen.COOP_BATTLE) {
                    BattleScreen(
                        state = battleState,
                        networkAlertMessage = onlineError,
                        showReconnectAction = isConnectionLost || (!onlineError.isNullOrBlank() && coopState.inRoom),
                        onRequestReconnect = { onlineVm.requestInRoomReconnectConfirm() },
                        onDismissNetworkAlert = { onlineVm.clearError() },
                        onWorldTap = vm::onWorldTapped,
                        onToggleMoveMode = vm::toggleMoveMode,
                        onAdvanceMove = vm::advanceMove,
                        onSetCmStep = vm::setCmStep,
                        onWalkForwardCm = vm::walkForwardCm,
                        onConfirmMove = vm::confirmMovePreview,
                        onCancelMove = vm::cancelMovePreview,
                        onToggleChargeMode = vm::toggleChargeMode,
                        onConfirmCharge = vm::confirmChargeRoll,
                        onCancelCharge = vm::cancelChargePreview,
                        onConfirmStrike = vm::confirmStrike,
                        onSelectDarkPact = vm::selectDarkPact,
                        onSelectWeaponMode = vm::selectWeaponMode,
                        onSwitchPowerSwordProfile = vm::switchPowerSwordProfile,
                        onSwitchChaosLordMelee = vm::switchChaosLordMelee,
                        onActivatePartnerSkill = vm::activateAttachedPartnerSkill,
                        onRotateUnit = vm::rotateSelectedUnit,
                        onFightFirst = vm::triggerFightFirst,
                        onEndTurn = vm::endPlayerTurn,
                        onToggleAutoFocus = vm::toggleAutoFocus,
                        onCenterCamera = vm::centerCamera,
                        onToggleSound = vm::toggleSound,
                        onToggleUnitCard = vm::toggleUnitCardCollapsed,
                        onDismissTurnSplash = vm::dismissTurnSplash,
                        onSelectReserveUnit = vm::selectReserveUnit,
                        onSaveBattle = vm::saveSkirmishBattleToDatabase,
                        onJoinSquad = vm::joinSquad,
                        onExecuteSporeMineAi = vm::executeSporeMineAi,
                        onToggleSupercharge = vm::toggleSupercharge,
                        onExitToSetup = {
                            coopState.roomCode.takeIf { it.isNotBlank() }?.let(onDeclineRoomCode)
                            val inactiveBattle = battleState.copy(
                                active = false,
                                summary = null,
                                isAiThinking = false,
                                isAnimating = false
                            )
                            onlineVm.leaveActiveRoom(
                                finalInactiveBattle = inactiveBattle,
                                templates = activeCoopTemplates
                            )
                            vm.returnToSetup()
                        }
                    )
                } else {
                    CoopLobbyScreen(
                        state = coopState,
                        templates = activeCoopTemplates,
                        allTemplates = setupState.templates,
                        editingTemplateId = setupState.editingTemplateId,
                        statStatusMessage = setupState.statusMessage?.takeIf { !setupState.statusIsError },
                        myRoomsState = myRoomsState,
                        isBusy = isOnlineBusy,
                        signedInName = onlineDisplayName,
                        currentUserId = user.uid,
                        onlineErrorMessage = onlineError,
                        createErrorMessage = onlineCreateError,
                        joinErrorMessage = onlineJoinError,
                        onDismissError = {
                            onlineVm.clearError()
                            vm.dismissCoopLobbyError()
                        },
                        onBackToMenu = {
                            coopState.roomCode.takeIf { it.isNotBlank() }?.let(onDeclineRoomCode)
                            onlineVm.clearError()
                            onlineVm.leaveActiveRoom()
                            vm.leaveCoopRoom()
                            vm.setScreen(AppScreen.MAIN_MENU)
                        },
                        onSignOut = {
                            coopState.roomCode.takeIf { it.isNotBlank() }?.let(onDeclineRoomCode)
                            if (credentialManager != null) {
                                signOutGoogleAccount(
                                    credentialManager = credentialManager,
                                    scope = authScope,
                                    onCleanupBeforeSignOut = {
                                        onlineVm.clearError()
                                        onlineVm.leaveActiveRoom()
                                        onlineVm.stopRoomListeners()
                                        vm.resetOnlineCoopState()
                                    }
                                )
                            } else {
                                authScope.launch {
                                    runCatching {
                                        onlineVm.clearError()
                                        onlineVm.leaveActiveRoom()
                                        onlineVm.stopRoomListeners()
                                        vm.resetOnlineCoopState()
                                        auth?.signOut()
                                    }
                                }
                            }
                        },
                        onLeaveRoom = {
                            coopState.roomCode.takeIf { it.isNotBlank() }?.let(onDeclineRoomCode)
                            onlineVm.clearError()
                            onlineVm.leaveActiveRoom()
                            vm.leaveCoopRoom()
                        },
                        onUpdateHostName = { name ->
                            onlineVm.clearCreateError()
                            vm.updateHostCommanderName(name)
                        },
                        onUpdateJoinName = { name ->
                            onlineVm.clearJoinError()
                            vm.updateJoinCommanderName(name)
                        },
                        onUpdateRoomCodeInput = { code ->
                            onlineVm.clearError()
                            vm.updateJoinRoomCode(code)
                        },
                        onCreateOnlineRoom = {
                            onlineVm.clearError()
                            val preparedPlayers = coopState.players.map { p ->
                                when (p.id) {
                                    "p1" -> p.copy(
                                        name = coopState.hostCommanderName.trim().ifBlank { onlineDisplayName },
                                        slotMode = CoopSlotMode.HOST,
                                        connectedClient = true
                                    )
                                    else -> p.copy(
                                        slotMode = when (p.slotMode) {
                                            CoopSlotMode.OFF -> CoopSlotMode.OFF
                                            CoopSlotMode.AI_BOT -> CoopSlotMode.AI_BOT
                                            CoopSlotMode.HOST, CoopSlotMode.LAN_CLIENT -> CoopSlotMode.LAN_CLIENT
                                        },
                                        connectedClient = false
                                    )
                                }
                            }
                            onlineVm.createOnlineRoom(
                                hostName = coopState.hostCommanderName.ifBlank { onlineDisplayName },
                                initialPlayers = preparedPlayers,
                                initialUnits = coopState.assignedUnits,
                                spawnAiIfSameFaction = coopState.spawnAiEnemyIfSameFaction,
                                pointLimit = coopState.pointLimit,
                                templates = setupState.templates
                            ) { roomCode, slot, isHost ->
                                vm.enterOnlineRoom(roomCode, slot, isHost)
                            }
                        },
                        onJoinByRoomCode = {
                            onlineVm.clearError()
                            val preferredSlot = if (coopState.localPlayerId == "p1") "p2" else coopState.localPlayerId
                            onlineVm.joinRoomByCode(
                                roomCode = coopState.joinRoomCodeInput,
                                preferredSlotId = preferredSlot,
                                joinerName = coopState.joinCommanderName.ifBlank { onlineDisplayName }
                            ) { roomCode, slot, isHost ->
                                vm.enterOnlineRoom(roomCode, slot, isHost)
                            }
                        },
                        onRejoinRoom = { summary ->
                            onlineVm.clearError()
                            onlineVm.rejoinExistingRoom(summary) { roomCode, slot, isHost ->
                                vm.enterOnlineRoom(roomCode, slot, isHost)
                            }
                        },
                        onDeleteRoom = onlineVm::deleteRoom,
                        onCleanupUnusedRooms = onlineVm::cleanupUnusedRooms,
                        onAutoSweepRooms = onlineVm::sweepAbandonedRoomsIfNeeded,
                        onUpdatePlayerFaction = vm::updateCoopPlayerFaction,
                        onCycleSlotMode = vm::cycleCoopPlayerSlotMode,
                        onSelectConfigPlayer = vm::selectCoopConfigPlayer,
                        onSetPointLimit = vm::setCoopPointLimit,
                        onAddUnitForPlayer = vm::addCoopUnitForPlayer,
                        onRemoveCoopUnit = vm::removeCoopUnit,
                        onSetCoopUnitWeapon = vm::setCoopUnitWeapon,
                        onSetCoopUnitSquadSize = vm::setCoopUnitSquadSize,
                        onToggleAiOpposition = vm::toggleCoopAiOpposition,
                        onSelectLocalClientSlot = { slot ->
                            onlineVm.clearJoinError()
                            vm.selectLocalClientPlayerId(slot)
                        },
                        onOpenStatEditor = vm::openStatEditor,
                        onCloseStatEditor = vm::closeStatEditor,
                        onSaveEditedTemplate = vm::saveEditedTemplate,
                        onSaveSetup = vm::saveSetupToDatabase,
                        onResetSetup = vm::resetSetupToDefaults,
                        onStartCoopMatch = vm::startCoopMatch
                    )
                }
            }

            val activeReconnectPrompt = inRoomReconnectPrompt
                ?: reconnectPrompt.takeIf { !coopState.inRoom && pendingAutoReconnectRoomCode == null }
            if (activeReconnectPrompt != null) {
                ReconnectConfirmDialog(
                    prompt = activeReconnectPrompt,
                    isBusy = isOnlineBusy,
                    onConfirmReconnect = {
                        remoteSyncTracker.lastAppliedRevision = 0L
                        onlineVm.confirmReconnect(targetRoomCode = activeReconnectPrompt.roomCode) { roomCode, slot, isHost ->
                            vm.enterOnlineRoom(roomCode, slot, isHost)
                            if (isHost && vm.battleState.value.active && vm.battleState.value.isCoopMode) {
                                vm.republishActiveCoopBattleState()
                            }
                        }
                    },
                    onDeclineReconnect = {
                        onDeclineRoomCode(activeReconnectPrompt.roomCode)
                        if (inRoomReconnectPrompt != null) {
                            val inactiveBattle = if (currentScreen == AppScreen.COOP_BATTLE) {
                                battleState.copy(
                                    active = false,
                                    summary = null,
                                    isAiThinking = false,
                                    isAnimating = false
                                )
                            } else null
                            onlineVm.dismissInRoomReconnectPrompt(
                                leaveRoomInstead = true,
                                finalInactiveBattle = inactiveBattle,
                                templates = activeCoopTemplates
                            )
                            if (currentScreen == AppScreen.COOP_BATTLE) {
                                vm.returnToSetup()
                            } else {
                                vm.leaveCoopRoom()
                            }
                        } else {
                            onlineVm.declineReconnect(leaveRemoteRoom = true)
                        }
                    }
                )
            }
        }
    }
}

