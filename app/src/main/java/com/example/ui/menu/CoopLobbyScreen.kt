package com.example.ui.menu

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.OnlineRoomSummary
import com.example.model.ChaosLordWeaponChoice
import com.example.model.CoopNetworkRole
import com.example.model.CoopPlayer
import com.example.model.CoopRosterUnit
import com.example.model.CoopSlotMode
import com.example.model.CoopState
import com.example.model.Faction
import com.example.model.UnitArchetype
import com.example.model.UnitRoleCategory
import com.example.model.UnitTemplate
import com.example.ui.setup.StatEditDialog
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.DividerIron
import com.example.ui.theme.DriftingEmbersBackdrop
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBuff
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.GrimdarkBevelPanel
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.InputDark
import com.example.ui.theme.MarineBright
import com.example.ui.theme.MarineSurface
import com.example.ui.theme.MarineText
import com.example.ui.theme.PanelCharcoal
import com.example.ui.theme.PanelIronBottom
import com.example.ui.theme.PanelIronTop
import com.example.ui.theme.RowSlate
import com.example.ui.theme.TabletopCategoryBadge
import com.example.ui.theme.TabletopCategoryFilterTabs
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidObsidian
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.XenosSurface
import com.example.ui.theme.XenosText
import com.example.ui.theme.XenosViolet
import com.example.ui.theme.factionPalette
import com.example.ui.theme.grimdarkBevelShape
import com.example.viewmodel.UiState
import kotlinx.coroutines.delay

@Composable
fun CoopLobbyScreen(
    state: CoopState,
    templates: Map<String, UnitTemplate>,
    allTemplates: Map<String, UnitTemplate> = templates,
    editingTemplateId: String? = null,
    statStatusMessage: String? = null,
    myRoomsState: UiState<List<OnlineRoomSummary>>,
    isBusy: Boolean,
    signedInName: String,
    currentUserId: String = "",
    onlineErrorMessage: String? = null,
    createErrorMessage: String? = null,
    joinErrorMessage: String? = null,
    onDismissError: () -> Unit = {},
    onBackToMenu: () -> Unit,
    onSignOut: () -> Unit,
    onLeaveRoom: () -> Unit,
    onUpdateHostName: (String) -> Unit,
    onUpdateJoinName: (String) -> Unit,
    onUpdateRoomCodeInput: (String) -> Unit,
    onCreateOnlineRoom: () -> Unit,
    onJoinByRoomCode: () -> Unit,
    onRejoinRoom: (OnlineRoomSummary) -> Unit,
    onDeleteRoom: (OnlineRoomSummary) -> Unit = {},
    onCleanupUnusedRooms: () -> Unit = {},
    onAutoSweepRooms: () -> Unit = {},
    onUpdatePlayerFaction: (String, Faction) -> Unit,
    onCycleSlotMode: (String) -> Unit,
    onSelectConfigPlayer: (String) -> Unit,
    onSetPointLimit: (Int) -> Unit = {},
    onAddUnitForPlayer: (String, String) -> Unit,
    onRemoveCoopUnit: (String) -> Unit,
    onSetCoopUnitWeapon: (String, String) -> Unit = { _, _ -> },
    onSetCoopUnitSquadSize: (String, Int) -> Unit = { _, _ -> },
    onToggleAiOpposition: () -> Unit,
    onSelectLocalClientSlot: (String) -> Unit,
    onOpenStatEditor: (String) -> Unit = {},
    onCloseStatEditor: () -> Unit = {},
    onSaveEditedTemplate: (UnitTemplate) -> Unit = {},
    onSaveSetup: () -> Unit = {},
    onResetSetup: () -> Unit = {},
    onStartCoopMatch: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF171D28), VoidObsidian),
                    radius = 1400f
                )
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_setup_banner),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.14f,
            modifier = Modifier.matchParentSize()
        )
        DriftingEmbersBackdrop(modifier = Modifier.fillMaxSize())

        if (!state.inRoom) {
            BackHandler { onBackToMenu() }
            CoopRoomGateway(
                state = state,
                myRoomsState = myRoomsState,
                isBusy = isBusy,
                signedInName = signedInName,
                currentUserId = currentUserId,
                errorMessage = onlineErrorMessage,
                createErrorMessage = createErrorMessage,
                joinErrorMessage = joinErrorMessage,
                onDismissError = onDismissError,
                onBackToMenu = onBackToMenu,
                onSignOut = onSignOut,
                onUpdateHostName = onUpdateHostName,
                onUpdateJoinName = onUpdateJoinName,
                onUpdateRoomCodeInput = onUpdateRoomCodeInput,
                onSelectClientSlot = onSelectLocalClientSlot,
                onCreateOnlineRoom = onCreateOnlineRoom,
                onJoinByRoomCode = onJoinByRoomCode,
                onRejoinRoom = onRejoinRoom,
                onDeleteRoom = onDeleteRoom,
                onCleanupUnusedRooms = onCleanupUnusedRooms,
                onAutoSweepRooms = onAutoSweepRooms
            )
            return
        }

        BackHandler { onLeaveRoom() }

        var showInviteModal by remember { mutableStateOf(false) }
        var showStatsManager by remember { mutableStateOf(false) }
        var copiedRecently by remember { mutableStateOf(false) }
        val clipboard = LocalClipboardManager.current

        LaunchedEffect(copiedRecently) {
            if (copiedRecently) {
                delay(1800)
                copiedRecently = false
            }
        }

        val isClient = state.networkRole == CoopNetworkRole.CLIENT
        val activePlayers = state.players.filter { it.isActive }
        val battleReadyPlayers = state.players.filter {
            it.slotMode == CoopSlotMode.HOST ||
                it.slotMode == CoopSlotMode.AI_BOT ||
                (it.slotMode == CoopSlotMode.LAN_CLIENT && it.connectedClient)
        }
        val selectedPlayer = state.players.firstOrNull { it.id == state.selectedConfigPlayerId } ?: state.players.first()
        val canEditSelectedPlayer = if (isClient) {
            selectedPlayer.id == state.localPlayerId
        } else {
            selectedPlayer.id == "p1" || selectedPlayer.isAi
        }
        val assignedForSelected = state.assignedUnits.filter { it.ownerPlayerId == selectedPlayer.id }
        val selectedUsedPts = assignedForSelected.sumOf { u ->
            val t = templates[u.templateId] ?: return@sumOf 0
            t.pointsForSquadSize(u.squadSizeOverride ?: t.startingSquadSize)
        }
        val availableTemplatesForSelected = templates.values.filter { it.faction == selectedPlayer.faction }
        val team1HasUnits = battleReadyPlayers
            .filter { it.id in listOf("p1", "p2") }
            .any { p -> state.assignedUnits.any { it.ownerPlayerId == p.id } }
        val team2HasUnits = battleReadyPlayers
            .filter { it.id in listOf("p3", "p4") }
            .any { p -> state.assignedUnits.any { it.ownerPlayerId == p.id } }
        val overLimitPlayer = battleReadyPlayers.firstOrNull { p ->
            val pPts = state.assignedUnits
                .filter { it.ownerPlayerId == p.id }
                .sumOf { u ->
                    val t = templates[u.templateId] ?: return@sumOf 0
                    t.pointsForSquadSize(u.squadSizeOverride ?: t.startingSquadSize)
                }
            pPts > state.pointLimit
        }
        val canStart = !isClient &&
            overLimitPlayer == null &&
            team1HasUnits &&
            (team2HasUnits || state.spawnAiEnemyIfSameFaction)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Dow3LobbyHeader(
                state = state,
                isClient = isClient,
                canStart = canStart,
                copiedRecently = copiedRecently,
                onLeaveRoom = onLeaveRoom,
                onCopyRoomCode = {
                    clipboard.setText(AnnotatedString(state.roomCode))
                    copiedRecently = true
                },
                onOpenRoomModal = { showInviteModal = true },
                onOpenStatsManager = { showStatsManager = true },
                onSaveStats = onSaveSetup,
                onStartCoopMatch = onStartCoopMatch
            )

            CoopPointsControlBar(
                pointLimit = state.pointLimit,
                selectedPlayer = selectedPlayer,
                selectedUsedPts = selectedUsedPts,
                isClient = isClient,
                onSetPointLimit = onSetPointLimit
            )

            val dismissibleError = state.lobbyError?.takeIf { it.isNotBlank() }
                ?: onlineErrorMessage?.takeIf { it.isNotBlank() }
            val budgetWarning = dismissibleError ?: overLimitPlayer?.let {
                "${it.name} exceeds ${state.pointLimit} PT limit — remove squads or raise Point Limit"
            }
            if (!budgetWarning.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(4.dp))
                        .background(CrimsonSurface.copy(alpha = 0.85f))
                        .border(1.dp, CrimsonSoft, CutCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CrimsonSoft, modifier = Modifier.size(14.dp))
                    Text(
                        text = budgetWarning,
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonSoft,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (dismissibleError != null) {
                        IconButton(
                            onClick = onDismissError,
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("dismiss_lobby_error")
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Dismiss lobby warning",
                                tint = CrimsonSoft,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            } else if (!isClient && !statStatusMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(4.dp))
                        .background(EmeraldSurface.copy(alpha = 0.85f))
                        .border(1.dp, EmeraldBorder, CutCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = EmeraldBuff, modifier = Modifier.size(14.dp))
                    Text(
                        text = statStatusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldBuff,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val isWide = maxWidth >= 620.dp
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlayerSlotsPane(
                            state = state,
                            templates = templates,
                            isReadOnly = isClient,
                            team2HasUnits = team2HasUnits,
                            onSelectPlayer = onSelectConfigPlayer,
                            onToggleFaction = { pid, next ->
                                val target = state.players.firstOrNull { it.id == pid }
                                val allowed = if (isClient) pid == state.localPlayerId else (pid == "p1" || target?.isAi == true)
                                if (allowed) onUpdatePlayerFaction(pid, next)
                            },
                            onCycleSlotMode = { pid -> if (!isClient) onCycleSlotMode(pid) },
                            onToggleAiOpposition = { if (!isClient) onToggleAiOpposition() },
                            modifier = Modifier
                                .weight(0.52f)
                                .fillMaxHeight()
                        )

                        CommanderLoadoutPane(
                            player = selectedPlayer,
                            pointLimit = state.pointLimit,
                            isReadOnly = !canEditSelectedPlayer,
                            canEditStats = !isClient,
                            assignedUnits = assignedForSelected,
                            availableTemplates = availableTemplatesForSelected,
                            templates = templates,
                            onAddUnit = { tplId -> if (canEditSelectedPlayer) onAddUnitForPlayer(selectedPlayer.id, tplId) },
                            onRemoveUnit = { entryId -> if (canEditSelectedPlayer) onRemoveCoopUnit(entryId) },
                            onSetUnitWeapon = { entryId, weaponOpt -> if (canEditSelectedPlayer) onSetCoopUnitWeapon(entryId, weaponOpt) },
                            onSetUnitSquadSize = { entryId, models -> if (canEditSelectedPlayer) onSetCoopUnitSquadSize(entryId, models) },
                            onEditTemplate = { tplId -> if (!isClient) onOpenStatEditor(tplId) },
                            modifier = Modifier
                                .weight(0.48f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlayerSlotsPane(
                            state = state,
                            templates = templates,
                            isReadOnly = isClient,
                            team2HasUnits = team2HasUnits,
                            onSelectPlayer = onSelectConfigPlayer,
                            onToggleFaction = { pid, next ->
                                val target = state.players.firstOrNull { it.id == pid }
                                val allowed = if (isClient) pid == state.localPlayerId else (pid == "p1" || target?.isAi == true)
                                if (allowed) onUpdatePlayerFaction(pid, next)
                            },
                            onCycleSlotMode = { pid -> if (!isClient) onCycleSlotMode(pid) },
                            onToggleAiOpposition = { if (!isClient) onToggleAiOpposition() },
                            modifier = Modifier
                                .weight(0.48f)
                                .fillMaxWidth()
                        )
                        CommanderLoadoutPane(
                            player = selectedPlayer,
                            pointLimit = state.pointLimit,
                            isReadOnly = !canEditSelectedPlayer,
                            canEditStats = !isClient,
                            assignedUnits = assignedForSelected,
                            availableTemplates = availableTemplatesForSelected,
                            templates = templates,
                            onAddUnit = { tplId -> if (canEditSelectedPlayer) onAddUnitForPlayer(selectedPlayer.id, tplId) },
                            onRemoveUnit = { entryId -> if (canEditSelectedPlayer) onRemoveCoopUnit(entryId) },
                            onSetUnitWeapon = { entryId, weaponOpt -> if (canEditSelectedPlayer) onSetCoopUnitWeapon(entryId, weaponOpt) },
                            onSetUnitSquadSize = { entryId, models -> if (canEditSelectedPlayer) onSetCoopUnitSquadSize(entryId, models) },
                            onEditTemplate = { tplId -> if (!isClient) onOpenStatEditor(tplId) },
                            modifier = Modifier
                                .weight(0.52f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }

        if (showInviteModal) {
            RoomInviteModal(
                state = state,
                copiedRecently = copiedRecently,
                onCopyCode = {
                    clipboard.setText(AnnotatedString(state.roomCode))
                    copiedRecently = true
                },
                onLeaveRoom = {
                    showInviteModal = false
                    onLeaveRoom()
                },
                onDismiss = { showInviteModal = false }
            )
        }

        if (showStatsManager && !isClient) {
            AllFactionStatsDialog(
                templates = allTemplates,
                statusMessage = statStatusMessage,
                onEditTemplate = onOpenStatEditor,
                onSaveForFuture = onSaveSetup,
                onResetDefaults = onResetSetup,
                onDismiss = { showStatsManager = false }
            )
        }

        if (!isClient) {
            editingTemplateId?.let { editId ->
                allTemplates[editId]?.let { tpl ->
                    StatEditDialog(
                        template = tpl,
                        onDismiss = onCloseStatEditor,
                        onSave = onSaveEditedTemplate
                    )
                }
            }
        }
    }
}

@Composable
private fun CoopPointsControlBar(
    pointLimit: Int,
    selectedPlayer: CoopPlayer,
    selectedUsedPts: Int,
    isClient: Boolean,
    onSetPointLimit: (Int) -> Unit
) {
    val overBudget = selectedUsedPts > pointLimit
    val remaining = (pointLimit - selectedUsedPts).coerceAtLeast(0)
    val fillRatio = (selectedUsedPts.toFloat() / pointLimit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val meterColor = when {
        overBudget -> CrimsonSoft
        fillRatio >= 0.85f -> WarmAmber
        else -> EmeraldBuff
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(6.dp))
            .background(Brush.horizontalGradient(listOf(PanelIronTop, VoidObsidian)))
            .border(1.dp, if (overBudget) CrimsonSoft else ImperialGold.copy(alpha = 0.65f), CutCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Left: Host Point Limit Control (or Synced Limit pill for Client)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "POINT LIMIT:",
                style = MaterialTheme.typography.labelSmall,
                color = ImperialGold,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            if (!isClient) {
                Box(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(CutCornerShape(4.dp))
                        .background(InputDark)
                        .border(1.dp, if (pointLimit > 500) BorderSteel else DividerIron, CutCornerShape(4.dp))
                        .clickable(enabled = pointLimit > 500) { onSetPointLimit((pointLimit - 100).coerceAtLeast(500)) }
                        .padding(horizontal = 8.dp)
                        .testTag("coop_point_minus"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("-100", style = MaterialTheme.typography.labelSmall, color = if (pointLimit > 500) TextPrimary else TextMuted, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(CutCornerShape(4.dp))
                    .background(InputDark)
                    .border(1.dp, ImperialGold, CutCornerShape(4.dp))
                    .padding(horizontal = 8.dp)
                    .testTag("coop_point_limit_value"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$pointLimit PT",
                    style = MaterialTheme.typography.labelSmall,
                    color = ImperialGold,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (!isClient) {
                Box(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(CutCornerShape(4.dp))
                        .background(InputDark)
                        .border(1.dp, if (pointLimit < 5000) BorderSteel else DividerIron, CutCornerShape(4.dp))
                        .clickable(enabled = pointLimit < 5000) { onSetPointLimit((pointLimit + 100).coerceAtMost(5000)) }
                        .padding(horizontal = 8.dp)
                        .testTag("coop_point_plus"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+100", style = MaterialTheme.typography.labelSmall, color = if (pointLimit < 5000) TextPrimary else TextMuted, fontWeight = FontWeight.Bold)
                }
                val presets = listOf(500, 1000, 1500, 2000, 3000)
                presets.forEach { preset ->
                    val active = pointLimit == preset
                    val label = if (preset >= 1000 && preset % 1000 == 0) "${preset / 1000}K" else "$preset"
                    Box(
                        modifier = Modifier
                            .height(26.dp)
                            .clip(CutCornerShape(4.dp))
                            .background(if (active) ImperialGold.copy(alpha = 0.22f) else InputDark)
                            .border(1.dp, if (active) ImperialGold else DividerIron, CutCornerShape(4.dp))
                            .clickable { onSetPointLimit(preset) }
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) ImperialGold else TextMuted,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Right: Active Commander's Current Points Progress Bar
        Column(
            modifier = Modifier
                .weight(1f)
                .testTag("coop_points_progress_bar"),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedPlayer.name.uppercase()}: $selectedUsedPts / $pointLimit PT",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (overBudget) CrimsonSoft else TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (overBudget) "OVER ${selectedUsedPts - pointLimit} PT" else "$remaining PT LEFT",
                    style = MaterialTheme.typography.labelSmall,
                    color = meterColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CutCornerShape(2.dp))
                    .background(InputDark)
                    .border(0.8.dp, BorderSteel, CutCornerShape(2.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fillRatio)
                        .background(meterColor)
                )
            }
        }
    }
}

@Composable
private fun Dow3LobbyHeader(
    state: CoopState,
    isClient: Boolean,
    canStart: Boolean,
    copiedRecently: Boolean,
    onLeaveRoom: () -> Unit,
    onCopyRoomCode: () -> Unit,
    onOpenRoomModal: () -> Unit,
    onOpenStatsManager: () -> Unit,
    onSaveStats: () -> Unit,
    onStartCoopMatch: () -> Unit
) {
    GrimdarkBevelPanel(
        cut = 7.dp,
        borderColor = ImperialGold.copy(alpha = 0.7f),
        topColor = PanelIronTop,
        bottomColor = VoidObsidian,
        accentBarColor = ImperialGold,
        showRivets = false,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onLeaveRoom,
                shape = grimdarkBevelShape(4.dp),
                border = BorderStroke(1.dp, BorderSteel),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = InputDark,
                    contentColor = TextPrimary
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier
                    .height(38.dp)
                    .testTag("coop_leave_room")
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Leave Room", modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("LEAVE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CO-OP LOBBY",
                        style = MaterialTheme.typography.titleMedium,
                        color = ImperialGold,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Prominent Copyable Room Code Chip
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .background(InputDark)
                            .border(1.dp, if (copiedRecently) EmeraldBorder else TacticalCyan.copy(alpha = 0.8f), CutCornerShape(4.dp))
                            .clickable(onClick = onCopyRoomCode)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("coop_room_code_badge")
                    ) {
                        Text(
                            text = if (copiedRecently) "COPIED #${state.roomCode}" else "ROOM #${state.roomCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (copiedRecently) EmeraldBuff else TacticalCyan,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = if (copiedRecently) Icons.Default.Check else Icons.Default.ContentCopy,
                            contentDescription = "Copy Room Code",
                            tint = if (copiedRecently) EmeraldBuff else TacticalCyan,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    if (isClient && state.remoteTemplates != null) {
                        SlotStatusPill(text = "HOST STATS", bg = TacticalCyan, fg = VoidObsidian)
                    }
                }
                Text(
                    text = if (isClient) {
                        "Joined as ${state.localPlayerId.uppercase()} • Tap your slot to customize your faction & squads"
                    } else {
                        "Share #${state.roomCode} • Tap P2–P4 mode to set ONLINE / AI BOT / CLOSED"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isClient) {
                    OutlinedButton(
                        onClick = onOpenStatsManager,
                        shape = grimdarkBevelShape(4.dp),
                        border = BorderStroke(1.dp, ImperialGold.copy(alpha = 0.85f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PanelIronBottom,
                            contentColor = ImperialGold
                        ),
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("coop_unit_stats_button")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = "Edit All Unit Stats", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "UNIT STATS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    OutlinedButton(
                        onClick = onSaveStats,
                        shape = grimdarkBevelShape(4.dp),
                        border = BorderStroke(1.dp, EmeraldBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = EmeraldSurface,
                            contentColor = EmeraldBuff
                        ),
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("coop_header_save_stat_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "Save Stat", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "SAVE STAT",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Room Status & Invite Modal Button
                val netActive = state.serverRunning || state.clientConnected
                OutlinedButton(
                    onClick = onOpenRoomModal,
                    shape = grimdarkBevelShape(4.dp),
                    border = BorderStroke(1.dp, if (netActive) EmeraldBorder else TacticalCyan.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (netActive) EmeraldSurface else InputDark,
                        contentColor = if (netActive) EmeraldBuff else TacticalCyan
                    ),
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("coop_room_info_button")
                ) {
                    Icon(Icons.Default.Hub, contentDescription = "Room Info", modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (state.serverRunning) "ROOM" else "CLOUD",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (isClient) {
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(CutCornerShape(5.dp))
                            .background(PanelIronTop)
                            .border(1.dp, TacticalCyan.copy(alpha = 0.6f), CutCornerShape(5.dp))
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "WAIT HOST",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalCyan,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Button(
                        onClick = onStartCoopMatch,
                        enabled = canStart,
                        shape = grimdarkBevelShape(5.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldSurface,
                            contentColor = EmeraldBuff
                        ),
                        border = BorderStroke(1.5.dp, if (canStart) EmeraldBorder else BorderSteel),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("start_coop_match_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("START", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerSlotsPane(
    state: CoopState,
    templates: Map<String, UnitTemplate>,
    isReadOnly: Boolean,
    team2HasUnits: Boolean,
    onSelectPlayer: (String) -> Unit,
    onToggleFaction: (String, Faction) -> Unit,
    onCycleSlotMode: (String) -> Unit,
    onToggleAiOpposition: () -> Unit,
    modifier: Modifier = Modifier
) {
    val team1Players = state.players.filter { it.id in listOf("p1", "p2") }
    val team2Players = state.players.filter { it.id in listOf("p3", "p4") }
    val team1Pts = state.assignedUnits.filter { it.ownerPlayerId in listOf("p1", "p2") }.sumOf { templates[it.templateId]?.points ?: 0 }
    val team2Pts = state.assignedUnits.filter { it.ownerPlayerId in listOf("p3", "p4") }.sumOf { templates[it.templateId]?.points ?: 0 }

    GrimdarkBevelPanel(
        cut = 8.dp,
        borderColor = BorderSteel,
        topColor = CardSlate,
        bottomColor = VoidObsidian,
        accentBarColor = TacticalCyan,
        showRivets = false,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "2V2 TEAMS & COMMANDERS",
                    style = MaterialTheme.typography.labelMedium,
                    color = TacticalCyan,
                    fontWeight = FontWeight.Bold
                )
                val activeCount = state.players.count { it.isActive }
                Text(
                    text = "$activeCount / 4 READY",
                    style = MaterialTheme.typography.labelSmall,
                    color = ImperialGold
                )
            }

            HorizontalDivider(color = DividerIron)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                item {
                    TeamHeaderRow(
                        title = "TEAM 1 — WEST ZONE (P1 & P2)",
                        totalPts = team1Pts,
                        accent = TacticalCyan
                    )
                }
                items(team1Players.size) { idx ->
                    val player = team1Players[idx]
                    val turnNumber = state.players.indexOfFirst { it.id == player.id } + 1
                    val playerUnits = state.assignedUnits.filter { it.ownerPlayerId == player.id }
                    val canEditSlotFaction = if (isReadOnly) state.localPlayerId == player.id else (player.id == "p1" || player.isAi)
                    Dow3PlayerSlotCard(
                        turnIndex = turnNumber,
                        player = player,
                        pointLimit = state.pointLimit,
                        isYou = state.localPlayerId == player.id,
                        canToggleFaction = canEditSlotFaction,
                        canCycleMode = !isReadOnly && player.id != "p1" && !player.connectedClient,
                        assignedUnits = playerUnits,
                        templates = templates,
                        isSelected = state.selectedConfigPlayerId == player.id,
                        onSelect = { onSelectPlayer(player.id) },
                        onToggleFaction = {
                            val all = Faction.entries
                            val next = all[(all.indexOf(player.faction) + 1) % all.size]
                            onToggleFaction(player.id, next)
                        },
                        onCycleMode = { onCycleSlotMode(player.id) }
                    )
                }

                item {
                    TeamHeaderRow(
                        title = "TEAM 2 — EAST ZONE (P3 & P4)",
                        totalPts = team2Pts,
                        accent = CrimsonSoft
                    )
                }
                items(team2Players.size) { idx ->
                    val player = team2Players[idx]
                    val turnNumber = state.players.indexOfFirst { it.id == player.id } + 1
                    val playerUnits = state.assignedUnits.filter { it.ownerPlayerId == player.id }
                    val canEditSlotFaction = if (isReadOnly) state.localPlayerId == player.id else player.isAi
                    Dow3PlayerSlotCard(
                        turnIndex = turnNumber,
                        player = player,
                        pointLimit = state.pointLimit,
                        isYou = state.localPlayerId == player.id,
                        canToggleFaction = canEditSlotFaction,
                        canCycleMode = !isReadOnly && player.id != "p1" && !player.connectedClient,
                        assignedUnits = playerUnits,
                        templates = templates,
                        isSelected = state.selectedConfigPlayerId == player.id,
                        onSelect = { onSelectPlayer(player.id) },
                        onToggleFaction = {
                            val all = Faction.entries
                            val next = all[(all.indexOf(player.faction) + 1) % all.size]
                            onToggleFaction(player.id, next)
                        },
                        onCycleMode = { onCycleSlotMode(player.id) }
                    )
                }

                item {
                    val team1Primary = team1Players.firstOrNull { it.isActive }?.faction ?: Faction.MARINES
                    val aiFaction = when (team1Primary) {
                        Faction.MARINES -> Faction.XENOS
                        Faction.BLACK_LEGION, Faction.XENOS -> Faction.MARINES
                    }
                    if (!team2HasUnits) {
                        val aiCrestRes = when (aiFaction) {
                            Faction.MARINES -> R.drawable.img_marine_crest
                            Faction.BLACK_LEGION -> R.drawable.img_black_legion_crest
                            Faction.XENOS -> R.drawable.img_xenos_crest
                        }
                        val aiAccent = factionPalette(aiFaction).primaryAccent
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(6.dp))
                                .background(
                                    if (state.spawnAiEnemyIfSameFaction) CrimsonSurface.copy(alpha = 0.55f) else InputDark
                                )
                                .border(
                                    1.dp,
                                    if (state.spawnAiEnemyIfSameFaction) CrimsonSoft.copy(alpha = 0.8f) else BorderSteel,
                                    CutCornerShape(6.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = aiCrestRes),
                                contentDescription = "AI Faction Crest",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CutCornerShape(4.dp))
                                    .border(1.dp, aiAccent, CutCornerShape(4.dp))
                                    .alpha(if (state.spawnAiEnemyIfSameFaction) 1f else 0.4f)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.SmartToy, contentDescription = null, tint = CrimsonSoft, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "TEAM 2 AI OPPOSITION (${aiFaction.displayName.uppercase()})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = if (state.spawnAiEnemyIfSameFaction) {
                                        "Team 2 has no squads — AI will defend East Zone"
                                    } else {
                                        "AI Opposition disabled"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            Switch(
                                checked = state.spawnAiEnemyIfSameFaction,
                                enabled = !isReadOnly,
                                onCheckedChange = { onToggleAiOpposition() },
                                colors = SwitchDefaults.colors(checkedThumbColor = EmeraldBuff)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(5.dp))
                                .background(InputDark)
                                .border(1.dp, ImperialGold.copy(alpha = 0.55f), CutCornerShape(5.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "2v2 TEAM BATTLE READY: Team 1 (West) vs Team 2 (East) • Alternating Tabletop Deployment.",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamHeaderRow(title: String, totalPts: Int, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(4.dp))
            .background(InputDark)
            .border(1.dp, accent.copy(alpha = 0.5f), CutCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "$totalPts PT TOTAL",
            style = MaterialTheme.typography.labelSmall,
            color = ImperialGold,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun Dow3PlayerSlotCard(
    turnIndex: Int,
    player: CoopPlayer,
    pointLimit: Int,
    isYou: Boolean,
    canToggleFaction: Boolean,
    canCycleMode: Boolean,
    assignedUnits: List<CoopRosterUnit>,
    templates: Map<String, UnitTemplate>,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onToggleFaction: () -> Unit,
    onCycleMode: () -> Unit
) {
    val pal = factionPalette(player.faction)
    val factionColor = pal.primaryAccent
    val factionBg = pal.buttonSurface
    val factionText = pal.badgeText
    val crestRes = when (player.faction) {
        Faction.MARINES -> R.drawable.img_marine_crest
        Faction.BLACK_LEGION -> R.drawable.img_black_legion_crest
        Faction.XENOS -> R.drawable.img_xenos_crest
    }
    val totalPts = assignedUnits.sumOf { u ->
        val t = templates[u.templateId] ?: return@sumOf 0
        t.pointsForSquadSize(u.squadSizeOverride ?: t.startingSquadSize)
    }
    val overLimit = totalPts > pointLimit
    val ptRatio = (totalPts.toFloat() / pointLimit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val ptBarColor = when {
        overLimit -> CrimsonSoft
        ptRatio >= 0.85f -> WarmAmber
        else -> factionColor
    }

    val cardBorder = when {
        overLimit && player.isActive -> CrimsonSoft
        isSelected -> ImperialGold
        !player.isActive -> DividerIron
        else -> factionColor.copy(alpha = 0.65f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(6.dp))
            .background(
                Brush.horizontalGradient(
                    colors = if (!player.isActive) {
                        listOf(InputDark, VoidObsidian)
                    } else if (isSelected) {
                        listOf(factionBg.copy(alpha = 0.85f), PanelIronTop)
                    } else {
                        listOf(RowSlate, PanelIronBottom)
                    }
                )
            )
            .border(if (isSelected) 1.8.dp else 1.dp, cardBorder, CutCornerShape(6.dp))
            .clickable(onClick = onSelect)
            .padding(horizontal = 9.dp, vertical = 8.dp)
            .alpha(if (player.isActive) 1f else 0.55f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Image(
                painter = painterResource(id = crestRes),
                contentDescription = player.faction.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CutCornerShape(5.dp))
                    .border(1.2.dp, factionColor, CutCornerShape(5.dp))
            )
            Box(
                modifier = Modifier
                    .background(VoidObsidian.copy(alpha = 0.9f), CutCornerShape(2.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text("P$turnIndex", style = MaterialTheme.typography.labelSmall, color = ImperialGold, fontWeight = FontWeight.Bold)
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = player.name.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) ImperialGold else TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (player.isHost) {
                    SlotStatusPill(text = "HOST", bg = ImperialGold, fg = VoidObsidian)
                } else if (player.isAi) {
                    SlotStatusPill(text = "AI", bg = WarmAmber, fg = VoidObsidian)
                } else if (isYou) {
                    SlotStatusPill(text = "YOU", bg = TacticalCyan, fg = VoidObsidian)
                } else if (player.connectedClient && player.slotMode == CoopSlotMode.LAN_CLIENT) {
                    SlotStatusPill(text = "JOINED", bg = EmeraldBuff, fg = VoidObsidian)
                } else if (player.slotMode == CoopSlotMode.LAN_CLIENT) {
                    SlotStatusPill(text = "OPEN", bg = BorderSteel, fg = TextPrimary)
                }
            }

            val unitNames = assignedUnits.mapNotNull { templates[it.templateId]?.name }
            val summaryText = when {
                !player.isActive -> "Slot Closed (Tap pill to enable AI / Online)"
                player.slotMode == CoopSlotMode.LAN_CLIENT && !player.connectedClient && !isYou ->
                    "Waiting for friend to join online..."
                unitNames.isEmpty() && player.isAi -> "AI Bot • Tap to assign squads"
                unitNames.isEmpty() -> "No squads assigned yet"
                else -> "${unitNames.size} Squads: ${unitNames.joinToString(", ")}"
            }
            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelSmall,
                color = if (unitNames.isEmpty() && player.isActive) WarmAmber else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (player.isActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CutCornerShape(2.dp))
                            .background(InputDark)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(ptRatio)
                                .background(ptBarColor)
                        )
                    }
                    Text(
                        text = "$totalPts/$pointLimit PT",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (overLimit) CrimsonSoft else ptBarColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(CutCornerShape(4.dp))
                    .background(factionBg)
                    .border(1.dp, factionColor, CutCornerShape(4.dp))
                    .clickable(enabled = canToggleFaction, onClick = onToggleFaction)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (player.faction) {
                        Faction.MARINES -> "MARINES"
                        Faction.BLACK_LEGION -> "BLACK LEGION"
                        Faction.XENOS -> "TYRANIDS"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = factionText,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            val modeColor = when (player.slotMode) {
                CoopSlotMode.HOST -> ImperialGold
                CoopSlotMode.AI_BOT -> WarmAmber
                CoopSlotMode.LAN_CLIENT -> EmeraldBuff
                CoopSlotMode.OFF -> TextMuted
            }
            Box(
                modifier = Modifier
                    .height(26.dp)
                    .clip(CutCornerShape(4.dp))
                    .background(InputDark)
                    .border(1.dp, modeColor.copy(alpha = 0.7f), CutCornerShape(4.dp))
                    .clickable(enabled = canCycleMode, onClick = onCycleMode)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (player.slotMode == CoopSlotMode.AI_BOT) {
                        Icon(Icons.Default.SmartToy, contentDescription = null, tint = modeColor, modifier = Modifier.size(12.dp))
                    }
                    Text(
                        text = player.slotMode.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = modeColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun SlotStatusPill(text: String, bg: Color, fg: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = fg,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(CutCornerShape(3.dp))
            .background(bg)
            .padding(horizontal = 4.dp, vertical = 1.dp)
    )
}

@Composable
private fun CommanderLoadoutPane(
    player: CoopPlayer,
    pointLimit: Int,
    isReadOnly: Boolean,
    canEditStats: Boolean,
    assignedUnits: List<CoopRosterUnit>,
    availableTemplates: List<UnitTemplate>,
    templates: Map<String, UnitTemplate>,
    onAddUnit: (String) -> Unit,
    onRemoveUnit: (String) -> Unit,
    onSetUnitWeapon: (String, String) -> Unit = { _, _ -> },
    onSetUnitSquadSize: (String, Int) -> Unit = { _, _ -> },
    onEditTemplate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = factionPalette(player.faction).primaryAccent
    val crestRes = when (player.faction) {
        Faction.MARINES -> R.drawable.img_marine_crest
        Faction.BLACK_LEGION -> R.drawable.img_black_legion_crest
        Faction.XENOS -> R.drawable.img_xenos_crest
    }
    val totalPts = assignedUnits.sumOf { u ->
        val t = templates[u.templateId] ?: return@sumOf 0
        t.pointsForSquadSize(u.squadSizeOverride ?: t.startingSquadSize)
    }
    val overLimit = totalPts > pointLimit
    val remainingPts = (pointLimit - totalPts).coerceAtLeast(0)
    val budgetRatio = (totalPts.toFloat() / pointLimit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val budgetColor = when {
        overLimit -> CrimsonSoft
        budgetRatio >= 0.85f -> WarmAmber
        else -> EmeraldBuff
    }

    GrimdarkBevelPanel(
        cut = 8.dp,
        borderColor = accent,
        topColor = PanelCharcoal,
        bottomColor = VoidObsidian,
        accentBarColor = accent,
        showRivets = false,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = crestRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CutCornerShape(4.dp))
                        .border(1.dp, accent, CutCornerShape(4.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${player.name.uppercase()} • LOADOUT",
                        style = MaterialTheme.typography.labelMedium,
                        color = ImperialGold,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${player.faction.displayName} • ${assignedUnits.size} Squads${if (isReadOnly) " (Managed by this player)" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(4.dp))
                        .background(InputDark)
                        .border(1.dp, if (overLimit) CrimsonSoft else accent, CutCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "$totalPts / $pointLimit PT",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (overLimit) CrimsonSoft else accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Visible Commander Point Budget Progress Strip
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ARMY BUDGET: $totalPts / $pointLimit PT",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (overLimit) "EXCEEDS LIMIT BY ${totalPts - pointLimit} PT" else "$remainingPts PT AVAILABLE",
                        style = MaterialTheme.typography.labelSmall,
                        color = budgetColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CutCornerShape(2.dp))
                        .background(InputDark)
                        .border(0.8.dp, BorderSteel, CutCornerShape(2.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(budgetRatio)
                            .background(budgetColor)
                    )
                }
            }

            HorizontalDivider(color = DividerIron)

            val hasHero = remember(assignedUnits, templates) {
                assignedUnits.any { entry ->
                    val t = templates[entry.templateId]
                    t != null && (t.isHero || t.archetype == UnitArchetype.CAPTAIN_TITUS || t.archetype == UnitArchetype.TITUS_BLACKSHIELD || t.id == "captain_titus" || t.id == "titus_blackshield")
                }
            }
            val chaosSpawnCount = remember(assignedUnits, templates) {
                assignedUnits.count { entry ->
                    val t = templates[entry.templateId]
                    t != null && (t.archetype == UnitArchetype.CHAOS_SPAWN || t.id == "chaos_spawn")
                }
            }
            val possessedChampCount = remember(assignedUnits, templates) {
                assignedUnits.count { entry ->
                    val t = templates[entry.templateId]
                    t != null && (t.archetype == UnitArchetype.POSSESSED_CHAMPION || t.id == "possessed_champion")
                }
            }
            val chaosLordCount = remember(assignedUnits, templates) {
                assignedUnits.count { entry ->
                    val t = templates[entry.templateId]
                    t != null && (t.archetype == UnitArchetype.CHAOS_LORD || t.id == "chaos_lord")
                }
            }
            val innerCircleCount = remember(assignedUnits, templates) {
                assignedUnits.count { entry ->
                    val t = templates[entry.templateId]
                    t != null && (t.archetype == UnitArchetype.INNER_CIRCLE_COMPANION || t.id == "inner_circle_companion")
                }
            }
            val devCenturionCount = remember(assignedUnits, templates) {
                assignedUnits.count { entry ->
                    val t = templates[entry.templateId]
                    t != null && (t.archetype == UnitArchetype.DEVASTATOR_CENTURION || t.id == "devastator_centurion")
                }
            }
            val invaderAtvCount = remember(assignedUnits, templates) {
                assignedUnits.count { entry ->
                    val t = templates[entry.templateId]
                    t != null && (t.archetype == UnitArchetype.INVADER_ATV || t.id == "invader_atvs")
                }
            }
            val plaguebearerCount = remember(assignedUnits, templates) {
                assignedUnits.count { entry ->
                    val t = templates[entry.templateId]
                    t != null && (t.archetype == UnitArchetype.PLAGUEBEARER || t.id == "plaguebearers")
                }
            }
            val chaosBikerCount = remember(assignedUnits, templates) {
                assignedUnits.count { entry ->
                    val t = templates[entry.templateId]
                    t != null && (t.archetype == UnitArchetype.CHAOS_BIKER || t.id == "chaos_bikers")
                }
            }
            val bloodSlaughtererCount = remember(assignedUnits, templates) {
                assignedUnits.count { entry ->
                    val t = templates[entry.templateId]
                    t != null && (t.archetype == UnitArchetype.BLOOD_SLAUGHTERER || t.id == "blood_slaughterer")
                }
            }
            var selectedCategory by remember(player.id, player.faction) { mutableStateOf(UnitRoleCategory.ALL) }
            val sortedAvailable = remember(availableTemplates) {
                availableTemplates.sortedWith(compareBy<UnitTemplate> { it.category.sortOrder }.thenBy { it.startingPoints })
            }
            val categoryCounts = remember(sortedAvailable) {
                buildMap {
                    put(UnitRoleCategory.ALL, sortedAvailable.size)
                    UnitRoleCategory.entries.filter { it != UnitRoleCategory.ALL }.forEach { cat ->
                        put(cat, sortedAvailable.count { it.category == cat })
                    }
                }
            }
            val filteredAvailable = remember(sortedAvailable, selectedCategory) {
                if (selectedCategory == UnitRoleCategory.ALL) sortedAvailable
                else sortedAvailable.filter { it.category == selectedCategory }
            }
            val groupedAvailable = remember(filteredAvailable) {
                filteredAvailable.groupBy { it.category }.toSortedMap(compareBy { it.sortOrder })
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    Text(
                        text = "DEPLOYED SQUADS (${assignedUnits.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldBuff,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (assignedUnits.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(5.dp))
                                .background(InputDark)
                                .border(1.dp, WarmAmber.copy(alpha = 0.6f), CutCornerShape(5.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = when {
                                    isReadOnly && player.slotMode == CoopSlotMode.LAN_CLIENT && !player.connectedClient ->
                                        "Waiting for a friend to join this online slot and build their own army."
                                    isReadOnly ->
                                        "${player.name} manages this army from their own device."
                                    else ->
                                        "No squads assigned yet. Tap + ADD below."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmAmber
                            )
                        }
                    }
                } else {
                    items(assignedUnits, key = { it.entryId }) { entry ->
                        val baseTpl = templates[entry.templateId]
                        val tpl = baseTpl?.resolveForSlot(entry.weaponOption, entry.squadSizeOverride)
                        val weaponOptions = tpl?.availableWeaponOptions().orEmpty()
                        val activeWeaponKey = tpl?.activeWeaponOptionKey().orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(5.dp))
                                .background(PanelIronTop)
                                .border(1.dp, accent.copy(alpha = 0.6f), CutCornerShape(5.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                val isHero = tpl != null && (tpl.isHero || tpl.archetype == UnitArchetype.CAPTAIN_TITUS || tpl.archetype == UnitArchetype.TITUS_BLACKSHIELD || tpl.id == "captain_titus" || tpl.id == "titus_blackshield")
                                val isChaosSpawn = tpl != null && (tpl.archetype == UnitArchetype.CHAOS_SPAWN || tpl.id == "chaos_spawn")
                                val isPossessedChamp = tpl != null && (tpl.archetype == UnitArchetype.POSSESSED_CHAMPION || tpl.id == "possessed_champion")
                                val isChaosLord = tpl != null && (tpl.archetype == UnitArchetype.CHAOS_LORD || tpl.id == "chaos_lord")
                                val isInnerCircle = tpl != null && (tpl.archetype == UnitArchetype.INNER_CIRCLE_COMPANION || tpl.id == "inner_circle_companion")
                                val isDevCenturion = tpl != null && (tpl.archetype == UnitArchetype.DEVASTATOR_CENTURION || tpl.id == "devastator_centurion")
                                val isInvaderAtv = tpl != null && (tpl.archetype == UnitArchetype.INVADER_ATV || tpl.id == "invader_atvs")
                                val isPlaguebearer = tpl != null && (tpl.archetype == UnitArchetype.PLAGUEBEARER || tpl.id == "plaguebearers")
                                val isChaosBiker = tpl != null && (tpl.archetype == UnitArchetype.CHAOS_BIKER || tpl.id == "chaos_bikers")
                                val isBloodSlaughterer = tpl != null && (tpl.archetype == UnitArchetype.BLOOD_SLAUGHTERER || tpl.id == "blood_slaughterer")
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(
                                        text = tpl?.name ?: entry.templateId,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (tpl != null) {
                                        TabletopCategoryBadge(category = tpl.category)
                                    }
                                    if (isHero) {
                                        Text(
                                            text = "MAX 1",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ImperialGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else if (isChaosSpawn || isPossessedChamp || isChaosLord) {
                                        Text(
                                            text = "MAX 2",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ImperialGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else if (isInnerCircle || isDevCenturion || isInvaderAtv || isPlaguebearer || isChaosBiker || isBloodSlaughterer) {
                                        Text(
                                            text = "MAX 3",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ImperialGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (tpl != null) {
                                    val weaponSummary = if (tpl.archetype == UnitArchetype.CHAOS_LORD) {
                                        val secondName = tpl.auxMeleeProfile?.name ?: tpl.pistolWeaponName
                                        "${tpl.mainWeaponName} + $secondName"
                                    } else if (tpl.archetype == UnitArchetype.CHAOS_BIKER) {
                                        if (tpl.auxRangedProfile != null) {
                                            "${tpl.mainWeaponName} + ${tpl.auxRangedProfile.name} + ${tpl.pistolWeaponName}"
                                        } else {
                                            "${tpl.mainWeaponName} + ${tpl.meleeWeaponName}"
                                        }
                                    } else if (tpl.archetype == UnitArchetype.BLOOD_SLAUGHTERER) {
                                        "${tpl.mainWeaponName} + ${tpl.meleeWeaponName}"
                                    } else if ((tpl.archetype == UnitArchetype.POSSESSED_CHAMPION || tpl.archetype == UnitArchetype.DEVASTATOR_CENTURION || tpl.archetype == UnitArchetype.INVADER_ATV) && tpl.auxRangedProfile != null) {
                                        "${tpl.mainWeaponName} + ${tpl.auxRangedProfile.name}"
                                    } else {
                                        tpl.mainWeaponName
                                    }
                                    Text(
                                        text = "$weaponSummary • ${tpl.squadSize} models • ${tpl.points} pt",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                                if (!isReadOnly && tpl?.archetype == UnitArchetype.CHAOS_LORD) {
                                    val curChoice = tpl.chaosLordWeaponChoice ?: ChaosLordWeaponChoice.HAMMER_PISTOL
                                    val slot1Choices = listOf(
                                        "daemon_hammer" to "Hammer",
                                        "accursed_weapon" to "Accursed",
                                        "astartes_chainblade" to "Chainblade"
                                    )
                                    val slot2Choices = listOf(
                                        "plasma_pistol" to "Plasma Pistol",
                                        "power_fist" to "Power Fist (Dual Melee)"
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "WARGEAR (2/2) — PICK 1 + 1",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ImperialGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "SLOT 1:",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                            slot1Choices.forEach { (s1Key, s1Label) ->
                                                val isSel = curChoice.slot1 == s1Key
                                                val targetChoice = ChaosLordWeaponChoice.entries.first {
                                                    it.slot1 == s1Key && it.slot2 == curChoice.slot2
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CutCornerShape(4.dp))
                                                        .background(if (isSel) accent.copy(alpha = 0.25f) else InputDark)
                                                        .border(1.dp, if (isSel) ImperialGold else BorderSteel, CutCornerShape(4.dp))
                                                        .clickable { onSetUnitWeapon(entry.entryId, targetChoice.name) }
                                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                                        .testTag("coop_weapon_${entry.entryId}_s1_$s1Key")
                                                ) {
                                                    Text(
                                                        text = if (isSel) "✓ $s1Label" else s1Label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isSel) ImperialGold else TextMuted,
                                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "SLOT 2:",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                            slot2Choices.forEach { (s2Key, s2Label) ->
                                                val isSel = curChoice.slot2 == s2Key
                                                val targetChoice = ChaosLordWeaponChoice.entries.first {
                                                    it.slot1 == curChoice.slot1 && it.slot2 == s2Key
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CutCornerShape(4.dp))
                                                        .background(if (isSel) accent.copy(alpha = 0.25f) else InputDark)
                                                        .border(1.dp, if (isSel) ImperialGold else BorderSteel, CutCornerShape(4.dp))
                                                        .clickable { onSetUnitWeapon(entry.entryId, targetChoice.name) }
                                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                                        .testTag("coop_weapon_${entry.entryId}_s2_$s2Key")
                                                ) {
                                                    Text(
                                                        text = if (isSel) "✓ $s2Label" else s2Label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isSel) ImperialGold else TextMuted,
                                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else if (!isReadOnly && tpl?.archetype == UnitArchetype.TRAITOR_GUARDSMAN) {
                                     val squadChoice = tpl.traitorSquadWeapon ?: com.example.model.TraitorSquadWeaponChoice.LASGUN
                                     val sgtChoice = tpl.traitorSergeantWeapon ?: com.example.model.TraitorSergeantWeaponChoice.CHAINSWORD
                                     Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                         Text(
                                             text = "TRAITOR WARGEAR — SQUAD + SERGEANT",
                                             style = MaterialTheme.typography.labelSmall,
                                             color = ImperialGold,
                                             fontWeight = FontWeight.Bold
                                         )
                                         Row(
                                             modifier = Modifier.horizontalScroll(rememberScrollState()),
                                             horizontalArrangement = Arrangement.spacedBy(5.dp),
                                             verticalAlignment = Alignment.CenterVertically
                                         ) {
                                             Text(text = "SQUAD:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                             com.example.model.TraitorSquadWeaponChoice.entries.forEach { sqOpt ->
                                                 val isSel = squadChoice == sqOpt
                                                 val newKey = "${sqOpt.name}|$sgtChoice"
                                                 Box(
                                                     modifier = Modifier
                                                         .clip(CutCornerShape(4.dp))
                                                         .background(if (isSel) accent.copy(alpha = 0.25f) else InputDark)
                                                         .border(1.dp, if (isSel) ImperialGold else BorderSteel, CutCornerShape(4.dp))
                                                         .clickable { onSetUnitWeapon(entry.entryId, newKey) }
                                                         .padding(horizontal = 7.dp, vertical = 3.dp)
                                                 ) {
                                                     Text(text = if (isSel) "✓ ${sqOpt.shortLabel}" else sqOpt.shortLabel, style = MaterialTheme.typography.labelSmall, color = if (isSel) ImperialGold else TextMuted)
                                                 }
                                             }
                                         }
                                         Row(
                                             modifier = Modifier.horizontalScroll(rememberScrollState()),
                                             horizontalArrangement = Arrangement.spacedBy(5.dp),
                                             verticalAlignment = Alignment.CenterVertically
                                         ) {
                                             Text(text = "SERGEANT:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                             com.example.model.TraitorSergeantWeaponChoice.entries.forEach { sgtOpt ->
                                                 val isSel = sgtChoice == sgtOpt
                                                 val newKey = "$squadChoice|${sgtOpt.name}"
                                                 Box(
                                                     modifier = Modifier
                                                         .clip(CutCornerShape(4.dp))
                                                         .background(if (isSel) accent.copy(alpha = 0.25f) else InputDark)
                                                         .border(1.dp, if (isSel) ImperialGold else BorderSteel, CutCornerShape(4.dp))
                                                         .clickable { onSetUnitWeapon(entry.entryId, newKey) }
                                                         .padding(horizontal = 7.dp, vertical = 3.dp)
                                                 ) {
                                                     Text(text = if (isSel) "✓ ${sgtOpt.shortLabel}" else sgtOpt.shortLabel, style = MaterialTheme.typography.labelSmall, color = if (isSel) ImperialGold else TextMuted)
                                                 }
                                             }
                                         }
                                     }
                                } else if (!isReadOnly && weaponOptions.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        weaponOptions.forEach { opt ->
                                            val isSelectedOpt = opt.key == activeWeaponKey
                                            Box(
                                                modifier = Modifier
                                                    .clip(CutCornerShape(4.dp))
                                                    .background(if (isSelectedOpt) accent.copy(alpha = 0.25f) else InputDark)
                                                    .border(
                                                        1.dp,
                                                        if (isSelectedOpt) ImperialGold else BorderSteel,
                                                        CutCornerShape(4.dp)
                                                    )
                                                    .clickable { onSetUnitWeapon(entry.entryId, opt.key) }
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                                    .testTag("coop_weapon_${entry.entryId}_${opt.key}")
                                            ) {
                                                Text(
                                                    text = if (isSelectedOpt) "✓ ${opt.shortLabel}" else opt.shortLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSelectedOpt) ImperialGold else TextMuted,
                                                    fontWeight = if (isSelectedOpt) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                                if (!isReadOnly && baseTpl != null && baseTpl.supportsReinforcedSquad) {
                                    val startSize = baseTpl.startingSquadSize
                                    val maxSize = baseTpl.maxSquadSize
                                    val currentSize = (entry.squadSizeOverride ?: startSize).coerceIn(startSize, maxSize)
                                    val isReinforced = currentSize > startSize
                                    val currentPts = baseTpl.pointsForSquadSize(currentSize)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "SQUAD (11E):",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                        val decEnabled = currentSize > startSize
                                        Box(
                                            modifier = Modifier
                                                .clip(CutCornerShape(4.dp))
                                                .background(if (decEnabled) PanelIronBottom else VoidObsidian)
                                                .border(1.dp, if (decEnabled) BorderSteel else DividerIron, CutCornerShape(4.dp))
                                                .clickable(enabled = decEnabled) { onSetUnitSquadSize(entry.entryId, currentSize - 1) }
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                                .testTag("coop_squad_dec_${entry.entryId}")
                                        ) {
                                            Text(
                                                text = "−",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (decEnabled) TextPrimary else TextMuted,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "$currentSize/$maxSize",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isReinforced) ImperialGold else TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        val incEnabled = currentSize < maxSize
                                        Box(
                                            modifier = Modifier
                                                .clip(CutCornerShape(4.dp))
                                                .background(if (incEnabled) accent.copy(alpha = 0.25f) else VoidObsidian)
                                                .border(1.dp, if (incEnabled) ImperialGold.copy(alpha = 0.8f) else DividerIron, CutCornerShape(4.dp))
                                                .clickable(enabled = incEnabled) { onSetUnitSquadSize(entry.entryId, currentSize + 1) }
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                                .testTag("coop_squad_inc_${entry.entryId}")
                                        ) {
                                            Text(
                                                text = "+",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (incEnabled) ImperialGold else TextMuted,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(CutCornerShape(4.dp))
                                                .background(if (isReinforced) WarmAmber.copy(alpha = 0.18f) else InputDark)
                                                .border(1.dp, if (isReinforced) WarmAmber else DividerIron, CutCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (isReinforced) "2x PTS • $currentPts PT" else "1x PTS • $currentPts PT",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isReinforced) WarmAmber else EmeraldBuff,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                            if (!isReadOnly) {
                                if (tpl != null && canEditStats) {
                                    OutlinedButton(
                                        onClick = { onEditTemplate(tpl.id) },
                                        shape = grimdarkBevelShape(4.dp),
                                        border = BorderStroke(1.dp, BorderSteel),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = PanelIronBottom,
                                            contentColor = TacticalCyan
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit ${tpl.name}", modifier = Modifier.size(13.dp))
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onRemoveUnit(entry.entryId) },
                                    shape = grimdarkBevelShape(4.dp),
                                    border = BorderStroke(1.dp, CrimsonSoft.copy(alpha = 0.7f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = CrimsonDeep.copy(alpha = 0.6f),
                                        contentColor = CrimsonSoft
                                    ),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }

                if (!isReadOnly) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        HorizontalDivider(color = DividerIron)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "REINFORCEMENT POOL (${player.faction.displayName.uppercase()}) • ED11",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalCyan,
                            fontWeight = FontWeight.Bold
                        )
                        TabletopCategoryFilterTabs(
                            selectedCategory = selectedCategory,
                            onSelectCategory = { selectedCategory = it },
                            categoryCounts = categoryCounts,
                            accentColor = accent
                        )
                    }

                    groupedAvailable.forEach { (cat, catTemplates) ->
                        item(key = "cat_hdr_${cat.id}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${cat.emoji} ${cat.title.uppercase()} (${catTemplates.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ImperialGold,
                                    fontWeight = FontWeight.Bold
                                )
                                HorizontalDivider(
                                    color = DividerIron.copy(alpha = 0.7f),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        items(catTemplates, key = { it.id }) { tpl ->
                            val isHero = tpl.isHero || tpl.archetype == UnitArchetype.CAPTAIN_TITUS || tpl.archetype == UnitArchetype.TITUS_BLACKSHIELD || tpl.id == "captain_titus" || tpl.id == "titus_blackshield"
                            val isChaosSpawn = tpl.archetype == UnitArchetype.CHAOS_SPAWN || tpl.id == "chaos_spawn"
                            val isPossessedChamp = tpl.archetype == UnitArchetype.POSSESSED_CHAMPION || tpl.id == "possessed_champion"
                            val isChaosLord = tpl.archetype == UnitArchetype.CHAOS_LORD || tpl.id == "chaos_lord"
                            val isInnerCircle = tpl.archetype == UnitArchetype.INNER_CIRCLE_COMPANION || tpl.id == "inner_circle_companion"
                            val isDevCenturion = tpl.archetype == UnitArchetype.DEVASTATOR_CENTURION || tpl.id == "devastator_centurion"
                            val isInvaderAtv = tpl.archetype == UnitArchetype.INVADER_ATV || tpl.id == "invader_atvs"
                            val isPlaguebearer = tpl.archetype == UnitArchetype.PLAGUEBEARER || tpl.id == "plaguebearers"
                            val isChaosBiker = tpl.archetype == UnitArchetype.CHAOS_BIKER || tpl.id == "chaos_bikers"
                            val isBloodSlaughterer = tpl.archetype == UnitArchetype.BLOOD_SLAUGHTERER || tpl.id == "blood_slaughterer"
                            val canAfford = totalPts + tpl.startingPoints <= pointLimit
                            val heroLocked = isHero && hasHero
                            val spawnLocked = isChaosSpawn && chaosSpawnCount >= 2
                            val champLocked = isPossessedChamp && possessedChampCount >= 2
                            val lordLocked = isChaosLord && chaosLordCount >= 2
                            val innerCircleLocked = isInnerCircle && innerCircleCount >= 3
                            val devCenturionLocked = isDevCenturion && devCenturionCount >= 3
                            val invaderAtvLocked = isInvaderAtv && invaderAtvCount >= 3
                            val plaguebearerLocked = isPlaguebearer && plaguebearerCount >= 3
                            val chaosBikerLocked = isChaosBiker && chaosBikerCount >= 3
                            val bloodSlaughtererLocked = isBloodSlaughterer && bloodSlaughtererCount >= 3
                            val canAdd = canAfford && !heroLocked && !spawnLocked && !champLocked && !lordLocked && !innerCircleLocked && !devCenturionLocked && !invaderAtvLocked && !plaguebearerLocked && !chaosBikerLocked && !bloodSlaughtererLocked
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CutCornerShape(5.dp))
                                    .background(RowSlate)
                                    .border(
                                        1.dp,
                                        if (isHero || isChaosSpawn || isPossessedChamp || isChaosLord || isInnerCircle || isDevCenturion || isInvaderAtv || isPlaguebearer || isChaosBiker || isBloodSlaughterer) ImperialGold.copy(alpha = 0.6f) else if (canAdd) BorderSteel else DividerIron,
                                        CutCornerShape(5.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(
                                            text = tpl.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (canAdd) TextPrimary else TextMuted,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        TabletopCategoryBadge(category = tpl.category)
                                        if (isHero) {
                                            Text(
                                                text = "MAX 1",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ImperialGold,
                                                fontWeight = FontWeight.Bold
                                            )
                                        } else if (isChaosSpawn || isPossessedChamp || isChaosLord) {
                                            Text(
                                                text = "MAX 2",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ImperialGold,
                                                fontWeight = FontWeight.Bold
                                            )
                                        } else if (isInnerCircle || isDevCenturion || isInvaderAtv || isPlaguebearer || isChaosBiker || isBloodSlaughterer) {
                                            Text(
                                                text = "MAX 3",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ImperialGold,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "${tpl.startingPoints} PT",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (canAfford) ImperialGold else CrimsonSoft,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "${tpl.role} • ${tpl.mainWeaponName} • M${tpl.moveCm}cm • T${tpl.toughness} • ${tpl.save}+",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            if (canEditStats) {
                                OutlinedButton(
                                    onClick = { onEditTemplate(tpl.id) },
                                    shape = grimdarkBevelShape(4.dp),
                                    border = BorderStroke(1.dp, BorderSteel),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = PanelIronTop,
                                        contentColor = TacticalCyan
                                    ),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit ${tpl.name}", modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("EDIT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            OutlinedButton(
                                onClick = { onAddUnit(tpl.id) },
                                enabled = canAdd,
                                shape = grimdarkBevelShape(4.dp),
                                border = BorderStroke(1.dp, if (canAdd) EmeraldBorder else DividerIron),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (canAdd) EmeraldSurface else InputDark,
                                    contentColor = if (canAdd) EmeraldBuff else TextMuted,
                                    disabledContainerColor = InputDark,
                                    disabledContentColor = TextMuted
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                if (canAdd) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("ADD", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                } else if (heroLocked) {
                                    Text("1 HERO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                } else if (spawnLocked || champLocked || lordLocked) {
                                    Text("MAX 2", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                } else if (innerCircleLocked || devCenturionLocked || invaderAtvLocked || plaguebearerLocked || chaosBikerLocked || bloodSlaughtererLocked) {
                                    Text("MAX 3", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                } else {
                                    Text("LIMIT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomInviteModal(
    state: CoopState,
    copiedRecently: Boolean,
    onCopyCode: () -> Unit,
    onLeaveRoom: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = grimdarkBevelShape(8.dp),
        containerColor = CardSlate,
        titleContentColor = ImperialGold,
        textContentColor = TextPrimary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Hub, contentDescription = null, tint = TacticalCyan)
                Text("ONLINE ROOM INVITE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(6.dp))
                        .background(InputDark)
                        .border(1.dp, ImperialGold, CutCornerShape(6.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("ROOM CODE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = state.roomCode,
                            style = MaterialTheme.typography.headlineSmall,
                            color = ImperialGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Cloud Multiplayer • Share this code with friends anywhere",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                Text(
                    text = "Status: ${state.networkStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.serverRunning || state.clientConnected) EmeraldBuff else WarmAmber
                )

                Button(
                    onClick = onCopyCode,
                    shape = grimdarkBevelShape(5.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PanelIronTop, contentColor = TacticalCyan),
                    border = BorderStroke(1.dp, TacticalCyan),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(if (copiedRecently) Icons.Default.Check else Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (copiedRecently) "COPIED ROOM CODE!" else "COPY ROOM CODE", style = MaterialTheme.typography.labelSmall)
                }

                Button(
                    onClick = onLeaveRoom,
                    shape = grimdarkBevelShape(5.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = TextPrimary),
                    border = BorderStroke(1.dp, CrimsonSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("LEAVE ONLINE ROOM", style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = grimdarkBevelShape(4.dp),
                border = BorderStroke(1.dp, BorderSteel)
            ) {
                Text("CLOSE", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            }
        }
    )
}

@Composable
fun AllFactionStatsDialog(
    templates: Map<String, UnitTemplate>,
    statusMessage: String?,
    onEditTemplate: (String) -> Unit,
    onSaveForFuture: () -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    var filterFaction by remember { mutableStateOf<Faction?>(null) }
    var filterCategory by remember { mutableStateOf(UnitRoleCategory.ALL) }
    val factionTemplates = remember(templates, filterFaction) {
        templates.values.filter { filterFaction == null || it.faction == filterFaction }
    }
    val categoryCounts = remember(factionTemplates) {
        buildMap {
            put(UnitRoleCategory.ALL, factionTemplates.size)
            UnitRoleCategory.entries.filter { it != UnitRoleCategory.ALL }.forEach { cat ->
                put(cat, factionTemplates.count { it.category == cat })
            }
        }
    }
    val filteredUnits = remember(factionTemplates, filterCategory) {
        factionTemplates
            .filter { filterCategory == UnitRoleCategory.ALL || it.category == filterCategory }
            .sortedWith(compareBy({ it.faction.ordinal }, { it.category.sortOrder }, { it.points }))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GrimdarkBevelPanel(
            cut = 10.dp,
            borderColor = ImperialGold,
            topColor = PanelIronTop,
            bottomColor = VoidObsidian,
            accentBarColor = ImperialGold,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .fillMaxHeight(0.92f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HOST UNIT STATS & SAVE STAT",
                            style = MaterialTheme.typography.titleMedium,
                            color = ImperialGold,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Edits apply to all players in this room & save for next game",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = grimdarkBevelShape(4.dp),
                        border = BorderStroke(1.dp, BorderSteel),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("CLOSE", style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1, softWrap = false)
                    }
                }

                // Faction Filter Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatsFilterChip("ALL", filterFaction == null, ImperialGold, { filterFaction = null }, Modifier.widthIn(min = 52.dp))
                    StatsFilterChip("MARINES", filterFaction == Faction.MARINES, MarineBright, { filterFaction = Faction.MARINES }, Modifier.widthIn(min = 72.dp))
                    StatsFilterChip("BLACK LEGION", filterFaction == Faction.BLACK_LEGION, ImperialGold, { filterFaction = Faction.BLACK_LEGION }, Modifier.widthIn(min = 96.dp))
                    StatsFilterChip("TYRANIDS", filterFaction == Faction.XENOS, XenosViolet, { filterFaction = Faction.XENOS }, Modifier.widthIn(min = 76.dp))
                }

                TabletopCategoryFilterTabs(
                    selectedCategory = filterCategory,
                    onSelectCategory = { filterCategory = it },
                    categoryCounts = categoryCounts,
                    accentColor = ImperialGold
                )

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldBuff,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredUnits, key = { it.id }) { tpl ->
                        val facColor = factionPalette(tpl.faction).primaryAccent
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(5.dp))
                                .background(RowSlate)
                                .border(1.dp, facColor.copy(alpha = 0.55f), CutCornerShape(5.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = tpl.name.uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    TabletopCategoryBadge(category = tpl.category)
                                    Text(
                                        text = "${tpl.points} PT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ImperialGold
                                    )
                                }
                                val invStr = tpl.invulnSave?.let { "/${it}++" } ?: ""
                                Text(
                                    text = "${tpl.faction.displayName} • ${tpl.squadSize}x ${tpl.woundsPerModel}W • M${tpl.moveCm} T${tpl.toughness} SV${tpl.save}+$invStr LD${tpl.leadership}+ OC${tpl.objectiveControl} • S${tpl.strength} AP-${tpl.armorPen} D${tpl.damage}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { onEditTemplate(tpl.id) },
                                shape = grimdarkBevelShape(4.dp),
                                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.8f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = PanelIronBottom,
                                    contentColor = TacticalCyan
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .height(32.dp)
                                    .testTag("coop_edit_stat_${tpl.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit ${tpl.name}", modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("EDIT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                HorizontalDivider(color = DividerIron)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onResetDefaults,
                        shape = grimdarkBevelShape(5.dp),
                        border = BorderStroke(1.dp, BorderSteel),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = InputDark,
                            contentColor = CrimsonSoft
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("coop_stats_reset_button")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("RESET DEFAULTS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = onSaveForFuture,
                        shape = grimdarkBevelShape(5.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldSurface,
                            contentColor = EmeraldBuff
                        ),
                        border = BorderStroke(1.2.dp, EmeraldBorder),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(40.dp)
                            .testTag("coop_stats_save_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("SAVE STAT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(30.dp)
            .clip(CutCornerShape(4.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else InputDark)
            .border(1.dp, if (selected) accent else BorderSteel, CutCornerShape(4.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) accent else TextMuted,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}
