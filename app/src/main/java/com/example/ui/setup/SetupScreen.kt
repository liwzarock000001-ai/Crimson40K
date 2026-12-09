package com.example.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ChaosLordWeaponChoice
import com.example.model.Faction
import com.example.model.RosterSlot
import com.example.model.UnitArchetype
import com.example.model.UnitRoleCategory
import com.example.model.UnitTemplate
import com.example.ui.menu.AllFactionStatsDialog
import com.example.ui.theme.*
import com.example.viewmodel.SetupUiState

@Composable
fun SetupScreen(
    state: SetupUiState,
    onBackToMenu: () -> Unit,
    onSelectPlayerFaction: (Faction) -> Unit,
    onSelectEnemyFaction: (Faction) -> Unit,
    onToggleP2Enabled: () -> Unit,
    onToggleP4Enabled: () -> Unit,
    onPointLimitChange: (Int) -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
    onRandomize: (String) -> Unit,
    onAddUnit: (String, String) -> Unit,
    onRemoveSlot: (String, String) -> Unit,
    onSetSlotWeapon: (String, String, String) -> Unit = { _, _, _ -> },
    onSetSlotSquadSize: (String, String, Int) -> Unit = { _, _, _ -> },
    onEditTemplate: (String) -> Unit,
    onCloseEditor: () -> Unit,
    onSaveTemplate: (UnitTemplate) -> Unit,
    onDeploy: () -> Unit
) {
    BackHandler { onBackToMenu() }
    val editingTemplate = state.editingTemplateId?.let { state.templates[it] }
    var selectedCommanderId by remember { mutableStateOf("p1") }
    var showStatsManager by remember { mutableStateOf(false) }

    // Keep selected commander valid if a bot gets disabled
    LaunchedEffect(state.p2Enabled, state.p4Enabled) {
        if (selectedCommanderId == "p2" && !state.p2Enabled) selectedCommanderId = "p1"
        if (selectedCommanderId == "p4" && !state.p4Enabled) selectedCommanderId = "p3"
    }

    val commanders = listOf(
        SkirmishCommanderInfo("p1", "P1 Commander (You)", state.playerFaction, state.rosterForPlayer("p1"), enabled = true, isBot = false, teamIndex = 0),
        SkirmishCommanderInfo("p2", "P2 Ally Bot", state.playerFaction, state.rosterForPlayer("p2"), enabled = state.p2Enabled, isBot = true, teamIndex = 0),
        SkirmishCommanderInfo("p3", "P3 Enemy Commander", state.enemyFaction, state.rosterForPlayer("p3"), enabled = true, isBot = false, teamIndex = 1),
        SkirmishCommanderInfo("p4", "P4 Enemy Bot", state.enemyFaction, state.rosterForPlayer("p4"), enabled = state.p4Enabled, isBot = true, teamIndex = 1)
    )
    val selectedCommander = commanders.firstOrNull { it.id == selectedCommanderId } ?: commanders.first()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF141820), VoidObsidian),
                    radius = 1250f
                )
            )
    ) {
        DriftingEmbersBackdrop(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SkirmishHeaderBar(
                canDeploy = state.canDeploy,
                onBackToMenu = onBackToMenu,
                onOpenStatsManager = { showStatsManager = true },
                onSave = onSave,
                onReset = onReset,
                onDeploy = onDeploy
            )

            SkirmishPointsControlBar(
                pointLimit = state.pointLimit,
                team1Points = state.team1Points,
                team2Points = state.team2Points,
                playerFaction = state.playerFaction,
                enemyFaction = state.enemyFaction,
                onPointLimitChange = onPointLimitChange
            )

            // Status / Validation Banner
            val bannerText = state.validationWarning ?: state.statusMessage
            if (!bannerText.isNullOrBlank()) {
                val isErrorBanner = state.validationWarning != null || state.statusIsError
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(4.dp))
                        .background((if (isErrorBanner) CrimsonSurface else EmeraldSurface).copy(alpha = 0.88f))
                        .border(1.dp, if (isErrorBanner) CrimsonSoft else EmeraldBorder, CutCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isErrorBanner) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (isErrorBanner) CrimsonSoft else EmeraldBuff,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isErrorBanner) CrimsonSoft else EmeraldBuff,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Modern Two-Pane Roster & Loadout Workspace (matches Co-op Lobby)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val isWide = maxWidth >= 600.dp
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SkirmishTeamsPane(
                            state = state,
                            commanders = commanders,
                            selectedCommanderId = selectedCommander.id,
                            onSelectCommander = { selectedCommanderId = it },
                            onSelectPlayerFaction = onSelectPlayerFaction,
                            onSelectEnemyFaction = onSelectEnemyFaction,
                            onToggleP2Enabled = onToggleP2Enabled,
                            onToggleP4Enabled = onToggleP4Enabled,
                            modifier = Modifier
                                .weight(0.43f)
                                .fillMaxHeight()
                        )
                        SkirmishLoadoutPane(
                            commander = selectedCommander,
                            state = state,
                            onRandomize = { onRandomize(selectedCommander.id) },
                            onAddUnit = { tplId -> onAddUnit(selectedCommander.id, tplId) },
                            onRemoveSlot = { slotId -> onRemoveSlot(selectedCommander.id, slotId) },
                            onSetSlotWeapon = { slotId, weaponOpt -> onSetSlotWeapon(selectedCommander.id, slotId, weaponOpt) },
                            onSetSlotSquadSize = { slotId, models -> onSetSlotSquadSize(selectedCommander.id, slotId, models) },
                            onEditTemplate = onEditTemplate,
                            modifier = Modifier
                                .weight(0.57f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SkirmishTeamsPane(
                            state = state,
                            commanders = commanders,
                            selectedCommanderId = selectedCommander.id,
                            onSelectCommander = { selectedCommanderId = it },
                            onSelectPlayerFaction = onSelectPlayerFaction,
                            onSelectEnemyFaction = onSelectEnemyFaction,
                            onToggleP2Enabled = onToggleP2Enabled,
                            onToggleP4Enabled = onToggleP4Enabled,
                            modifier = Modifier
                                .weight(0.44f)
                                .fillMaxWidth()
                        )
                        SkirmishLoadoutPane(
                            commander = selectedCommander,
                            state = state,
                            onRandomize = { onRandomize(selectedCommander.id) },
                            onAddUnit = { tplId -> onAddUnit(selectedCommander.id, tplId) },
                            onRemoveSlot = { slotId -> onRemoveSlot(selectedCommander.id, slotId) },
                            onSetSlotWeapon = { slotId, weaponOpt -> onSetSlotWeapon(selectedCommander.id, slotId, weaponOpt) },
                            onSetSlotSquadSize = { slotId, models -> onSetSlotSquadSize(selectedCommander.id, slotId, models) },
                            onEditTemplate = onEditTemplate,
                            modifier = Modifier
                                .weight(0.56f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (showStatsManager) {
        AllFactionStatsDialog(
            templates = state.templates,
            statusMessage = if (!state.statusIsError) state.statusMessage else null,
            onEditTemplate = onEditTemplate,
            onSaveForFuture = onSave,
            onResetDefaults = onReset,
            onDismiss = { showStatsManager = false }
        )
    }

    if (editingTemplate != null) {
        StatEditDialog(
            template = editingTemplate,
            onDismiss = onCloseEditor,
            onSave = onSaveTemplate
        )
    }
}

private data class SkirmishCommanderInfo(
    val id: String,
    val name: String,
    val faction: Faction,
    val roster: List<RosterSlot>,
    val enabled: Boolean,
    val isBot: Boolean,
    val teamIndex: Int
)

@Composable
private fun SkirmishHeaderBar(
    canDeploy: Boolean,
    onBackToMenu: () -> Unit,
    onOpenStatsManager: () -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
    onDeploy: () -> Unit
) {
    GrimdarkBevelPanel(
        cut = 6.dp,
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
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onBackToMenu,
                shape = grimdarkBevelShape(4.dp),
                border = BorderStroke(1.dp, BorderSteel),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = InputDark,
                    contentColor = TextPrimary
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Menu", modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text("MENU", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SKIRMISH COMMAND",
                    style = MaterialTheme.typography.titleSmall,
                    color = ImperialGold,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Tap any commander to customize squads & edit unit stats",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenStatsManager,
                    shape = grimdarkBevelShape(4.dp),
                    border = BorderStroke(1.dp, ImperialGold.copy(alpha = 0.85f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = PanelIronBottom,
                        contentColor = ImperialGold
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("skirmish_unit_stats_button")
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "Unit Stats", modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("UNIT STATS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                OutlinedButton(
                    onClick = onSave,
                    shape = grimdarkBevelShape(4.dp),
                    border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.85f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = InputDark,
                        contentColor = TacticalCyan
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("skirmish_save_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = "Save Setup", modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("SAVE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                OutlinedButton(
                    onClick = onReset,
                    shape = grimdarkBevelShape(4.dp),
                    border = BorderStroke(1.dp, BorderSteel),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = InputDark,
                        contentColor = TextMuted
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("RESET", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                Button(
                    onClick = onDeploy,
                    enabled = canDeploy,
                    shape = grimdarkBevelShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSurface,
                        contentColor = EmeraldBuff
                    ),
                    border = BorderStroke(1.4.dp, if (canDeploy) EmeraldBorder else BorderSteel),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("deploy_top_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("DEPLOY", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun SkirmishPointsControlBar(
    pointLimit: Int,
    team1Points: Int,
    team2Points: Int,
    playerFaction: Faction,
    enemyFaction: Faction,
    onPointLimitChange: (Int) -> Unit
) {
    val presets = listOf(1000, 1500, 2000, 3000)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(4.dp))
            .background(InputDark)
            .border(1.dp, DividerIron, CutCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "LIMIT:",
                style = MaterialTheme.typography.labelSmall,
                color = ImperialGold,
                fontWeight = FontWeight.Bold
            )
            presets.forEach { pts ->
                val selected = pointLimit == pts
                Surface(
                    shape = CutCornerShape(3.dp),
                    color = if (selected) ImperialGold.copy(alpha = 0.2f) else PanelIronBottom,
                    border = BorderStroke(1.dp, if (selected) ImperialGold else BorderSteel),
                    modifier = Modifier
                        .height(24.dp)
                        .clickable { onPointLimitChange(pts) }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 7.dp)) {
                        Text(
                            text = "$pts",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) ImperialGold else TextMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "T1: $team1Points/$pointLimit",
                style = MaterialTheme.typography.labelSmall,
                color = if (team1Points > pointLimit) CrimsonSoft else factionPalette(playerFaction).headerText,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "T2: $team2Points/$pointLimit",
                style = MaterialTheme.typography.labelSmall,
                color = if (team2Points > pointLimit) CrimsonSoft else factionPalette(enemyFaction).headerText,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SkirmishTeamsPane(
    state: SetupUiState,
    commanders: List<SkirmishCommanderInfo>,
    selectedCommanderId: String,
    onSelectCommander: (String) -> Unit,
    onSelectPlayerFaction: (Faction) -> Unit,
    onSelectEnemyFaction: (Faction) -> Unit,
    onToggleP2Enabled: () -> Unit,
    onToggleP4Enabled: () -> Unit,
    modifier: Modifier = Modifier
) {
    val team1Commanders = commanders.filter { it.teamIndex == 0 }
    val team2Commanders = commanders.filter { it.teamIndex == 1 }

    GrimdarkBevelPanel(
        cut = 6.dp,
        borderColor = BorderSteel,
        topColor = PanelIronTop,
        bottomColor = VoidObsidian,
        showRivets = false,
        modifier = modifier
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                TeamSectionHeader(
                    title = "TEAM 1 (FRIENDLY)",
                    selectedFaction = state.playerFaction,
                    onSelectFaction = onSelectPlayerFaction
                )
            }
            items(team1Commanders, key = { it.id }) { cmd ->
                CommanderSelectCard(
                    commander = cmd,
                    templates = state.templates,
                    selected = cmd.id == selectedCommanderId,
                    onClick = { if (cmd.enabled) onSelectCommander(cmd.id) },
                    onToggleBot = if (cmd.id == "p2") onToggleP2Enabled else null
                )
            }

            item {
                Spacer(Modifier.height(2.dp))
                HorizontalDivider(color = DividerIron)
                Spacer(Modifier.height(2.dp))
                TeamSectionHeader(
                    title = "TEAM 2 (HOSTILE)",
                    selectedFaction = state.enemyFaction,
                    onSelectFaction = onSelectEnemyFaction
                )
            }
            items(team2Commanders, key = { it.id }) { cmd ->
                CommanderSelectCard(
                    commander = cmd,
                    templates = state.templates,
                    selected = cmd.id == selectedCommanderId,
                    onClick = { if (cmd.enabled) onSelectCommander(cmd.id) },
                    onToggleBot = if (cmd.id == "p4") onToggleP4Enabled else null
                )
            }
        }
    }
}

@Composable
private fun TeamSectionHeader(
    title: String,
    selectedFaction: Faction,
    onSelectFaction: (Faction) -> Unit
) {
    val pal = factionPalette(selectedFaction)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = pal.headerText,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Faction.entries.forEach { f ->
                val isSelected = f == selectedFaction
                val fPal = factionPalette(f)
                Surface(
                    shape = CutCornerShape(3.dp),
                    color = if (isSelected) fPal.buttonSurface else InputDark,
                    border = BorderStroke(1.dp, if (isSelected) ImperialGold else BorderSteel),
                    modifier = Modifier
                        .height(26.dp)
                        .clickable { onSelectFaction(f) }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = f.displayName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) ImperialGold else TextMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommanderSelectCard(
    commander: SkirmishCommanderInfo,
    templates: Map<String, UnitTemplate>,
    selected: Boolean,
    onClick: () -> Unit,
    onToggleBot: (() -> Unit)?
) {
    val pal = factionPalette(commander.faction)
    val points = commander.roster.sumOf { slot ->
        val t = templates[slot.templateId] ?: return@sumOf 0
        t.pointsForSquadSize(slot.squadSizeOverride ?: t.startingSquadSize)
    }
    val borderColor = when {
        selected -> ImperialGold
        commander.enabled -> pal.trimMuted
        else -> DividerIron
    }
    val bgColor = when {
        selected -> pal.panelTop.copy(alpha = 0.72f)
        commander.enabled -> InputDark
        else -> VoidObsidian
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(5.dp))
            .background(bgColor)
            .border(if (selected) 1.4.dp else 1.dp, borderColor, CutCornerShape(5.dp))
            .clickable(enabled = commander.enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (commander.isBot) Icons.Default.SmartToy else Icons.Default.Person,
            contentDescription = null,
            tint = if (commander.enabled) (if (selected) ImperialGold else pal.headerText) else TextMuted,
            modifier = Modifier.size(16.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = commander.name.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (commander.enabled) TextPrimary else TextMuted,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (selected) {
                    Text(
                        text = "ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = ImperialGold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = if (commander.enabled) {
                    "${commander.faction.displayName} • ${commander.roster.size} squads • $points PT"
                } else {
                    "Ally Bot Disabled (toggle to enable)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (commander.enabled) TextMuted else CrimsonSoft.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onToggleBot != null) {
            Switch(
                checked = commander.enabled,
                onCheckedChange = { onToggleBot() },
                modifier = Modifier
                    .scale(0.75f)
                    .height(24.dp)
            )
        }
    }
}

@Composable
private fun SkirmishLoadoutPane(
    commander: SkirmishCommanderInfo,
    state: SetupUiState,
    onRandomize: () -> Unit,
    onAddUnit: (String) -> Unit,
    onRemoveSlot: (String) -> Unit,
    onSetSlotWeapon: (String, String) -> Unit = { _, _ -> },
    onSetSlotSquadSize: (String, Int) -> Unit = { _, _ -> },
    onEditTemplate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = factionPalette(commander.faction)
    val accent = pal.primaryAccent
    val teamPoints = if (commander.teamIndex == 0) state.team1Points else state.team2Points
    val commanderPoints = commander.roster.sumOf { slot ->
        val t = state.templates[slot.templateId] ?: return@sumOf 0
        t.pointsForSquadSize(slot.squadSizeOverride ?: t.startingSquadSize)
    }
    val teamRosters = remember(state.p1Roster, state.p2Roster, state.p3Roster, state.p4Roster, state.p2Enabled, state.p4Enabled, commander.teamIndex) {
        if (commander.teamIndex == 0) {
            state.rosterForPlayer("p1") + (if (state.p2Enabled) state.rosterForPlayer("p2") else emptyList())
        } else {
            state.rosterForPlayer("p3") + (if (state.p4Enabled) state.rosterForPlayer("p4") else emptyList())
        }
    }
    val teamHasHero = remember(teamRosters, state.templates) {
        teamRosters.any { slot ->
            val t = state.templates[slot.templateId]
            t != null && (t.isHero || t.archetype == UnitArchetype.CAPTAIN_TITUS || t.archetype == UnitArchetype.TITUS_BLACKSHIELD || t.id == "captain_titus" || t.id == "titus_blackshield")
        }
    }
    val teamChaosSpawnCount = remember(teamRosters, state.templates) {
        teamRosters.count { slot ->
            val t = state.templates[slot.templateId]
            t != null && (t.archetype == UnitArchetype.CHAOS_SPAWN || t.id == "chaos_spawn")
        }
    }
    val teamPossessedChampCount = remember(teamRosters, state.templates) {
        teamRosters.count { slot ->
            val t = state.templates[slot.templateId]
            t != null && (t.archetype == UnitArchetype.POSSESSED_CHAMPION || t.id == "possessed_champion")
        }
    }
    val teamChaosLordCount = remember(teamRosters, state.templates) {
        teamRosters.count { slot ->
            val t = state.templates[slot.templateId]
            t != null && (t.archetype == UnitArchetype.CHAOS_LORD || t.id == "chaos_lord")
        }
    }
    val teamInnerCircleCount = remember(teamRosters, state.templates) {
        teamRosters.count { slot ->
            val t = state.templates[slot.templateId]
            t != null && (t.archetype == UnitArchetype.INNER_CIRCLE_COMPANION || t.id == "inner_circle_companion")
        }
    }
    val teamDevCenturionCount = remember(teamRosters, state.templates) {
        teamRosters.count { slot ->
            val t = state.templates[slot.templateId]
            t != null && (t.archetype == UnitArchetype.DEVASTATOR_CENTURION || t.id == "devastator_centurion")
        }
    }
    val teamInvaderAtvCount = remember(teamRosters, state.templates) {
        teamRosters.count { slot ->
            val t = state.templates[slot.templateId]
            t != null && (t.archetype == UnitArchetype.INVADER_ATV || t.id == "invader_atvs")
        }
    }
    val teamPlaguebearerCount = remember(teamRosters, state.templates) {
        teamRosters.count { slot ->
            val t = state.templates[slot.templateId]
            t != null && (t.archetype == UnitArchetype.PLAGUEBEARER || t.id == "plaguebearers")
        }
    }
    val teamChaosBikerCount = remember(teamRosters, state.templates) {
        teamRosters.count { slot ->
            val t = state.templates[slot.templateId]
            t != null && (t.archetype == UnitArchetype.CHAOS_BIKER || t.id == "chaos_bikers")
        }
    }
    val teamBloodSlaughtererCount = remember(teamRosters, state.templates) {
        teamRosters.count { slot ->
            val t = state.templates[slot.templateId]
            t != null && (t.archetype == UnitArchetype.BLOOD_SLAUGHTERER || t.id == "blood_slaughterer")
        }
    }

    val availableTemplates = remember(state.templates, commander.faction) {
        state.templates.values
            .filter { it.faction == commander.faction }
            .sortedWith(compareBy<UnitTemplate> { it.category.sortOrder }.thenBy { it.startingPoints })
    }
    var selectedCategory by remember(commander.id, commander.faction) { mutableStateOf(UnitRoleCategory.ALL) }
    val categoryCounts = remember(availableTemplates) {
        buildMap {
            put(UnitRoleCategory.ALL, availableTemplates.size)
            UnitRoleCategory.entries.filter { it != UnitRoleCategory.ALL }.forEach { cat ->
                put(cat, availableTemplates.count { it.category == cat })
            }
        }
    }
    val filteredAvailable = remember(availableTemplates, selectedCategory) {
        if (selectedCategory == UnitRoleCategory.ALL) availableTemplates
        else availableTemplates.filter { it.category == selectedCategory }
    }
    val groupedAvailable = remember(filteredAvailable) {
        filteredAvailable.groupBy { it.category }.toSortedMap(compareBy { it.sortOrder })
    }

    GrimdarkBevelPanel(
        cut = 6.dp,
        borderColor = accent.copy(alpha = 0.7f),
        topColor = PanelIronTop,
        bottomColor = VoidObsidian,
        accentBarColor = accent,
        showRivets = false,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Selected Commander Header + Budget Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${commander.name.uppercase()} • ${commander.faction.displayName.uppercase()}",
                        style = MaterialTheme.typography.titleSmall,
                        color = pal.headerText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Commander: $commanderPoints PT • Team Total: $teamPoints / ${state.pointLimit} PT",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (teamPoints > state.pointLimit) CrimsonSoft else ImperialGold,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onRandomize,
                    shape = grimdarkBevelShape(4.dp),
                    border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.8f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = InputDark,
                        contentColor = TacticalCyan
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(30.dp)
                ) {
                    Icon(Icons.Default.Casino, contentDescription = "Randomize", modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("AUTO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            // Team Budget Bar
            val ratio = (teamPoints.toFloat() / state.pointLimit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            val budgetColor = when {
                teamPoints > state.pointLimit -> CrimsonSoft
                ratio > 0.85f -> ImperialGold
                else -> EmeraldBuff
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CutCornerShape(2.dp))
                    .background(InputDark)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .fillMaxHeight()
                        .background(budgetColor)
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                item {
                    Text(
                        text = "DEPLOYED SQUADS (${commander.roster.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldBuff,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (commander.roster.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(5.dp))
                                .background(InputDark)
                                .border(1.dp, WarmAmber.copy(alpha = 0.6f), CutCornerShape(5.dp))
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "No squads assigned yet. Choose a category & tap + ADD below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmAmber
                            )
                        }
                    }
                } else {
                    items(commander.roster, key = { it.slotId }) { slot ->
                        val baseTpl = state.templates[slot.templateId]
                        val tpl = baseTpl?.resolveForSlot(slot.weaponOption, slot.squadSizeOverride)
                        val weaponOptions = tpl?.availableWeaponOptions().orEmpty()
                        val activeWeaponKey = tpl?.activeWeaponOptionKey().orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(5.dp))
                                .background(PanelIronTop)
                                .border(1.dp, accent.copy(alpha = 0.55f), CutCornerShape(5.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(
                                        text = tpl?.name ?: slot.templateId,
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
                                    } else if (isInnerCircle || isDevCenturion || (tpl != null && (tpl.archetype == UnitArchetype.INVADER_ATV || tpl.id == "invader_atvs" || tpl.archetype == UnitArchetype.PLAGUEBEARER || tpl.id == "plaguebearers" || tpl.archetype == UnitArchetype.BIOVORE || tpl.id == "biovores" || tpl.archetype == UnitArchetype.CHAOS_BIKER || tpl.id == "chaos_bikers" || tpl.archetype == UnitArchetype.BLOOD_SLAUGHTERER || tpl.id == "blood_slaughterer"))) {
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
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (tpl?.archetype == UnitArchetype.CHAOS_LORD) {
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
                                                        .clickable { onSetSlotWeapon(slot.slotId, targetChoice.name) }
                                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                                        .testTag("skirmish_weapon_${slot.slotId}_s1_$s1Key")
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
                                                        .clickable { onSetSlotWeapon(slot.slotId, targetChoice.name) }
                                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                                        .testTag("skirmish_weapon_${slot.slotId}_s2_$s2Key")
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
                                } else if (tpl?.archetype == UnitArchetype.TRAITOR_GUARDSMAN) {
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
                                                         .clickable { onSetSlotWeapon(slot.slotId, newKey) }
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
                                                         .clickable { onSetSlotWeapon(slot.slotId, newKey) }
                                                         .padding(horizontal = 7.dp, vertical = 3.dp)
                                                 ) {
                                                     Text(text = if (isSel) "✓ ${sgtOpt.shortLabel}" else sgtOpt.shortLabel, style = MaterialTheme.typography.labelSmall, color = if (isSel) ImperialGold else TextMuted)
                                                 }
                                             }
                                         }
                                     }
                                } else if (weaponOptions.isNotEmpty()) {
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
                                                    .clickable { onSetSlotWeapon(slot.slotId, opt.key) }
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                                    .testTag("skirmish_weapon_${slot.slotId}_${opt.key}")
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
                                if (baseTpl != null && baseTpl.supportsReinforcedSquad) {
                                    val startSize = baseTpl.startingSquadSize
                                    val maxSize = baseTpl.maxSquadSize
                                    val currentSize = (slot.squadSizeOverride ?: startSize).coerceIn(startSize, maxSize)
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
                                                .clickable(enabled = decEnabled) { onSetSlotSquadSize(slot.slotId, currentSize - 1) }
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                                .testTag("skirmish_squad_dec_${slot.slotId}")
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
                                                .clickable(enabled = incEnabled) { onSetSlotSquadSize(slot.slotId, currentSize + 1) }
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                                .testTag("skirmish_squad_inc_${slot.slotId}")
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
                            if (tpl != null) {
                                OutlinedButton(
                                    onClick = { onEditTemplate(tpl.id) },
                                    shape = grimdarkBevelShape(4.dp),
                                    border = BorderStroke(1.dp, BorderSteel),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = PanelIronBottom,
                                        contentColor = TacticalCyan
                                    ),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .height(28.dp)
                                        .testTag("skirmish_edit_assigned_${tpl.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit ${tpl.name}", modifier = Modifier.size(13.dp))
                                }
                            }
                            OutlinedButton(
                                onClick = { onRemoveSlot(slot.slotId) },
                                shape = grimdarkBevelShape(4.dp),
                                border = BorderStroke(1.dp, CrimsonSoft.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = CrimsonDeep.copy(alpha = 0.6f),
                                    contentColor = CrimsonSoft
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(2.dp))
                    HorizontalDivider(color = DividerIron)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "REINFORCEMENT POOL (${commander.faction.displayName.uppercase()}) • ED11",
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
                    item(key = "skirmish_cat_hdr_${cat.id}") {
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
                        val canAfford = teamPoints + tpl.startingPoints <= state.pointLimit
                        val heroLocked = isHero && teamHasHero
                        val spawnLocked = isChaosSpawn && teamChaosSpawnCount >= 2
                        val champLocked = isPossessedChamp && teamPossessedChampCount >= 2
                        val lordLocked = isChaosLord && teamChaosLordCount >= 2
                        val innerCircleLocked = isInnerCircle && teamInnerCircleCount >= 3
                        val devCenturionLocked = isDevCenturion && teamDevCenturionCount >= 3
                        val invaderAtvLocked = isInvaderAtv && teamInvaderAtvCount >= 3
                        val plaguebearerLocked = isPlaguebearer && teamPlaguebearerCount >= 3
                        val chaosBikerLocked = isChaosBiker && teamChaosBikerCount >= 3
                        val bloodSlaughtererLocked = isBloodSlaughterer && teamBloodSlaughtererCount >= 3
                        val limitLocked = heroLocked || spawnLocked || champLocked || lordLocked || innerCircleLocked || devCenturionLocked || invaderAtvLocked || plaguebearerLocked || chaosBikerLocked || bloodSlaughtererLocked
                        val canAdd = canAfford && !limitLocked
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
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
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

                            OutlinedButton(
                                onClick = { onEditTemplate(tpl.id) },
                                shape = grimdarkBevelShape(4.dp),
                                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = PanelIronTop,
                                    contentColor = TacticalCyan
                                ),
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .height(30.dp)
                                    .testTag("skirmish_edit_stat_${tpl.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit ${tpl.name}", modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("EDIT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .height(30.dp)
                                    .testTag("skirmish_add_${tpl.id}")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add ${tpl.name}", modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = if (limitLocked) "MAX" else "ADD",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
