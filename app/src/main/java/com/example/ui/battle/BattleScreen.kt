package com.example.ui.battle

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoubleArrow
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Rotate90DegreesCcw
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.engine.MapGenerator
import com.example.engine.TacticalRules
import com.example.model.BattleSummary
import com.example.model.BattleUnit
import com.example.model.ChargePreview
import com.example.model.CoverTag
import com.example.model.DarkPactChoice
import com.example.model.Faction
import com.example.model.MovePreview
import com.example.model.TargetPreview
import com.example.model.TurnSplashData
import com.example.model.UnitArchetype
import com.example.model.UnitTemplate
import com.example.model.WeaponMode
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.CardSlate
import com.example.ui.theme.ColorTokens
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.DividerIron
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBuff
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.GrimdarkBevelPanel
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.InputDark
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MarineBright
import com.example.ui.theme.MarineText
import com.example.ui.theme.PanelIronBottom
import com.example.ui.theme.PanelIronTop
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TarnishedBrass
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidObsidian
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.XenosText
import com.example.ui.theme.XenosViolet
import com.example.ui.theme.factionPalette
import com.example.ui.theme.grimdarkBevelShape
import com.example.viewmodel.BattleUiState
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun BattleScreen(
    state: BattleUiState,
    networkAlertMessage: String? = null,
    showReconnectAction: Boolean = false,
    onRequestReconnect: () -> Unit = {},
    onDismissNetworkAlert: () -> Unit = {},
    onWorldTap: (Float, Float) -> Unit,
    onToggleMoveMode: () -> Unit,
    onAdvanceMove: () -> Unit,
    onSetCmStep: (Float) -> Unit,
    onWalkForwardCm: () -> Unit,
    onConfirmMove: () -> Unit,
    onCancelMove: () -> Unit,
    onToggleChargeMode: () -> Unit,
    onConfirmCharge: () -> Unit,
    onCancelCharge: () -> Unit,
    onConfirmStrike: () -> Unit,
    onSelectDarkPact: (DarkPactChoice) -> Unit = {},
    onSelectWeaponMode: (WeaponMode) -> Unit,
    onSwitchPowerSwordProfile: () -> Unit = {},
    onSwitchChaosLordMelee: () -> Unit = {},
    onActivatePartnerSkill: () -> Unit = {},
    onRotateUnit: (Boolean) -> Unit,
    onFightFirst: () -> Unit = {},
    onEndTurn: () -> Unit,
    onToggleAutoFocus: () -> Unit,
    onCenterCamera: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleUnitCard: () -> Unit,
    onDismissTurnSplash: () -> Unit,
    onSelectReserveUnit: (String) -> Unit = {},
    onSaveBattle: () -> Unit = {},
    onJoinSquad: (String, String) -> Unit = { _, _ -> },
    onExecuteSporeMineAi: (String) -> Unit = {},
    onToggleSupercharge: () -> Unit = {},
    onExitToSetup: () -> Unit
) {
    var showConfirmExit by remember { mutableStateOf(false) }
    var cameraYawDeltaTrigger by remember { mutableIntStateOf(0) }
    var cameraYawDeltaDeg by remember { mutableFloatStateOf(0f) }
    var cameraPitchMode by remember { mutableIntStateOf(0) } // 0 = Top (46f), 1 = Angled (30f), 2 = Side (16f)
    var zoomStepTrigger by remember { mutableIntStateOf(0) }
    var zoomStepDirection by remember { mutableIntStateOf(0) }
    var viewingSkillInfoTemplate by remember { mutableStateOf<UnitTemplate?>(null) }
    var diceLogExpanded by remember { mutableStateOf(true) }
    var diceLogOffset by remember { mutableStateOf(IntOffset.Zero) }

    val targetCameraPitch = when (cameraPitchMode) {
        1 -> 30f
        2 -> 16f
        else -> 46f
    }

    BackHandler {
        showConfirmExit = true
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
    ) {
        val density = LocalDensity.current
        val maxLogBodyHeight = (maxHeight * 0.22f).coerceIn(68.dp, 136.dp)
        val logPanelWidth = (maxWidth * 0.26f).coerceIn(170.dp, 218.dp)
        val maxLeftDragPx = with(density) { (maxWidth - logPanelWidth - 16.dp).coerceAtLeast(0.dp).toPx() }
        val maxDownDragPx = with(density) { (maxHeight - 160.dp).coerceAtLeast(0.dp).toPx() }
        viewingSkillInfoTemplate?.let { template ->
            SkillInfoDialog(
                template = template,
                onDismiss = { viewingSkillInfoTemplate = null }
            )
        }
        // Full-bleed OpenGL ES 2.0 Grimdark 3D Battlefield
        Battlefield3DView(
            state = state,
            cameraYawDeltaTrigger = cameraYawDeltaTrigger,
            cameraYawDeltaDeg = cameraYawDeltaDeg,
            cameraPitchDeg = targetCameraPitch,
            zoomStepTrigger = zoomStepTrigger,
            zoomStepDirection = zoomStepDirection,
            onWorldTap = onWorldTap,
            onJoinSquad = onJoinSquad,
            modifier = Modifier.fillMaxSize()
        )



        // Subtle atmospheric vignette along screen perimeter
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0x55040507)),
                        radius = 1350f
                    )
                )
        )

        // Top HUD Stack: Slim Deployment Banner (topmost edge) + Top-Left Command Header & Top-Right Camera Controls (zero overlap)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 8.dp, vertical = if (state.isDeploymentPhase) 2.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (state.isDeploymentPhase) {
                DeploymentPhaseBanner(
                    turnPlayerName = state.deploymentTurnPlayerName,
                    teamIndex = state.deploymentTeamIndex,
                    isLocalTurn = state.isPlayerTurn,
                    remainingReserves = state.reserveUnits.size,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("deployment_phase_banner")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Top-Left Relic Command Header & Army Counters (themed by active faction)
                TopHudOverlay(
                    round = state.round,
                    activeFaction = state.activeFaction,
                    isPlayerTurn = state.isPlayerTurn,
                    isCoopMode = state.isCoopMode,
                    isDeploymentPhase = state.isDeploymentPhase,
                    activeCoopPlayerName = if (state.isDeploymentPhase) state.deploymentTurnPlayerName else state.activeCoopPlayerName,
                    autoFocusCamera = state.autoFocusCamera,
                    soundEnabled = state.soundEnabled,
                    playerFaction = state.playerFaction,
                    enemyFaction = state.resolvedEnemyFaction,
                    playerAliveModels = state.playerAliveModels,
                    enemyAliveModels = state.enemyAliveModels,
                    onToggleAutoFocus = onToggleAutoFocus,
                    onCenterCamera = onCenterCamera,
                    onRotateCamera = remember {
                        {
                            cameraYawDeltaDeg = -45f
                            cameraYawDeltaTrigger++
                        }
                    },
                    onZoomIn = remember {
                        {
                            zoomStepDirection = 1
                            zoomStepTrigger++
                        }
                    },
                    onZoomOut = remember {
                        {
                            zoomStepDirection = -1
                            zoomStepTrigger++
                        }
                    },
                    onToggleSound = onToggleSound,
                    onSaveBattle = onSaveBattle,
                    onRequestSetup = remember { { showConfirmExit = true } },
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = 6.dp)
                )

                // Top-Right Camera Orbit & Side-Angle Controls + Turn Splash Banner
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val camPal = factionPalette(state.activeFaction)
                    GrimdarkBevelPanel(
                        cut = 6.dp,
                        borderColor = camPal.trimBorder,
                        topColor = camPal.panelTop,
                        bottomColor = camPal.panelBottom,
                        showRivets = false
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            HudIconButton(
                                icon = Icons.AutoMirrored.Filled.RotateLeft,
                                contentDesc = "Orbit Camera Left",
                                onClick = {
                                    cameraYawDeltaDeg = -45f
                                    cameraYawDeltaTrigger++
                                },
                                testTag = "cam_orbit_left_button"
                            )
                            HudChipButton(
                                label = when (cameraPitchMode) {
                                    1 -> "3/4"
                                    2 -> "Side"
                                    else -> "Top"
                                },
                                icon = Icons.Default.Videocam,
                                tint = if (cameraPitchMode != 0) TacticalCyan else camPal.headerText,
                                borderColor = if (cameraPitchMode != 0) TacticalCyan.copy(alpha = 0.75f) else BorderSteel,
                                onClick = { cameraPitchMode = (cameraPitchMode + 1) % 3 },
                                testTag = "cam_pitch_toggle_button"
                            )
                            HudIconButton(
                                icon = Icons.AutoMirrored.Filled.RotateRight,
                                contentDesc = "Orbit Camera Right",
                                onClick = {
                                    cameraYawDeltaDeg = 45f
                                    cameraYawDeltaTrigger++
                                },
                                testTag = "cam_orbit_right_button"
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = state.saveBannerMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        state.saveBannerMessage?.let { msg ->
                            GrimdarkBevelPanel(
                                cut = 6.dp,
                                borderColor = EmeraldBorder,
                                topColor = EmeraldSurface,
                                bottomColor = VoidObsidian,
                                showRivets = false
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldBuff,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    val bannerAlert = networkAlertMessage?.takeIf { it.isNotBlank() }
                        ?: if (showReconnectAction) "Connection interrupted — tap RECONNECT" else null
                    AnimatedVisibility(
                        visible = bannerAlert != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        bannerAlert?.let { err ->
                            GrimdarkBevelPanel(
                                cut = 6.dp,
                                borderColor = CrimsonSoft,
                                topColor = CrimsonSurface,
                                bottomColor = VoidObsidian,
                                showRivets = false
                            ) {
                                Row(
                                    modifier = Modifier
                                        .widthIn(max = 360.dp)
                                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = CrimsonSoft,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (showReconnectAction) {
                                        OutlinedButton(
                                            onClick = onRequestReconnect,
                                            shape = grimdarkBevelShape(4.dp),
                                            border = BorderStroke(1.dp, EmeraldBorder),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = EmeraldSurface,
                                                contentColor = EmeraldBuff
                                            ),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.testTag("battle_reconnect_button")
                                        ) {
                                            Text(
                                                text = "RECONNECT",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onDismissNetworkAlert,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("dismiss_battle_network_alert")
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Dismiss network alert",
                                            tint = TextMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!state.isDeploymentPhase) {
                        CombatDiceLogPanel(
                            logs = state.combatLogs,
                            activeFaction = state.activeFaction,
                            expanded = diceLogExpanded,
                            onToggleExpanded = { diceLogExpanded = !diceLogExpanded },
                            maxBodyHeight = maxLogBodyHeight,
                            modifier = Modifier
                                .width(logPanelWidth)
                                .offset { diceLogOffset }
                                .pointerInput(maxLeftDragPx, maxDownDragPx) {
                                    detectDragGestures { _, dragAmount ->
                                        diceLogOffset = IntOffset(
                                            (diceLogOffset.x + dragAmount.x)
                                                .coerceIn(-maxLeftDragPx, 0f)
                                                .roundToInt(),
                                            (diceLogOffset.y + dragAmount.y)
                                                .coerceIn(0f, maxDownDragPx)
                                                .roundToInt()
                                        )
                                    }
                                }
                        )
                    }
                }
            }
        }

        // Independent Center Turn Splash Overlay (never shifts CombatDiceLogPanel)
        AnimatedVisibility(
            visible = state.turnSplash != null,
            enter = fadeIn() + scaleIn(initialScale = 0.94f),
            exit = fadeOut() + scaleOut(targetScale = 0.96f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = if (state.isDeploymentPhase) 96.dp else 72.dp, start = 16.dp, end = 16.dp)
        ) {
            state.turnSplash?.let { splash ->
                TurnSplashCard(splash = splash, onClick = onDismissTurnSplash)
            }
        }

        // Bottom HUD: Deployment Tray OR Target Preview cleanly docked above Unit Dossier + Command Dock
        val selectedUnit = state.selectedUnit
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            if (state.isDeploymentPhase) {
                DeploymentTrayBar(
                    state = state,
                    onSelectReserveUnit = onSelectReserveUnit
                )
            } else {
            AnimatedVisibility(visible = state.targetPreview != null) {
                state.targetPreview?.let { preview ->
                    val hasChampSkill = selectedUnit?.let { u ->
                        u.isPossessedChampion ||
                            "possessed_champion" in u.inheritedPassiveIds ||
                            TacticalRules.partnerOf(u, state.units)?.isPossessedChampion == true
                    } == true
                    val hasPossessedSkill = selectedUnit?.let { u ->
                        u.template.archetype == UnitArchetype.POSSESSED ||
                            "possessed" in u.inheritedPassiveIds ||
                            TacticalRules.partnerOf(u, state.units)?.template?.archetype == UnitArchetype.POSSESSED
                    } == true
                    TargetPreviewBanner(
                        preview = preview,
                        canChooseDarkPact = selectedUnit?.let { TacticalRules.hasDarkPactPassive(it, state.units) } == true,
                        isPossessed = hasPossessedSkill,
                        isPossessedChampion = hasChampSkill,
                        leadershipNeeded = selectedUnit?.template?.leadership ?: 6,
                        selectedDarkPact = state.selectedDarkPact,
                        onSelectDarkPact = onSelectDarkPact,
                        onStrike = onConfirmStrike
                    )
                }
            }

            val canMoveControls = selectedUnit != null &&
                state.canCommandUnit(selectedUnit) &&
                !state.isAnimating

            AnimatedVisibility(visible = canMoveControls && state.chargePreview != null) {
                val cPreview = state.chargePreview
                if (cPreview != null) {
                    ChargePreviewBanner(
                        preview = cPreview,
                        chargeBonus = selectedUnit?.let { TacticalRules.chargeRollBonus(it, state.units) } ?: 0,
                        onConfirmCharge = onConfirmCharge,
                        onCancelCharge = onCancelCharge
                    )
                }
            }

            AnimatedVisibility(visible = canMoveControls && state.chargeModeActive && state.chargePreview == null) {
                GrimdarkBevelPanel(
                    cut = 6.dp,
                    borderColor = WarmAmber,
                    topColor = Color(0xF0251208),
                    bottomColor = Color(0xF0120804),
                    accentBarColor = WarmAmber,
                    showRivets = false
                ) {
                    Text(
                        text = "CHARGE DECLARATION: TAP ENEMY WITHIN 12 CM (ROLL 2D6)",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmAmber,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            AnimatedVisibility(visible = canMoveControls && state.movePreview != null) {
                val preview = state.movePreview
                val unit = selectedUnit
                if (preview != null && unit != null) {
                    MovePreviewBanner(
                        preview = preview,
                        remainingAfterCm = (unit.moveCmLeft - preview.distanceCm).coerceAtLeast(0f),
                        onConfirmMove = onConfirmMove,
                        onCancelMove = onCancelMove
                    )
                }
            }

            val isSelectedEngaged = selectedUnit != null &&
                TacticalRules.isEngagedInMelee(selectedUnit, state.units)

            AnimatedVisibility(visible = canMoveControls && isSelectedEngaged) {
                GrimdarkBevelPanel(
                    cut = 6.dp,
                    borderColor = CrimsonBright,
                    topColor = Color(0xF0250D12),
                    bottomColor = Color(0xF014070A),
                    accentBarColor = CrimsonBright,
                    showRivets = false
                ) {
                    Text(
                        text = "MELEE DUEL LOCK • ELIMINATE ENGAGED ENEMY TO MOVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonSoft,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }

            AnimatedVisibility(visible = canMoveControls && state.moveModeActive && !isSelectedEngaged && selectedUnit?.isCloaked != true) {
                selectedUnit?.let { unit ->
                    CmMovementControlBar(
                        unit = unit,
                        cmStepChoice = state.cmStepChoice,
                        onSetCmStep = onSetCmStep,
                        onWalkForwardCm = onWalkForwardCm
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                selectedUnit?.let { unit ->
                    UnitStatusCard(
                        unit = unit,
                        allUnits = state.units,
                        isEngagedInMelee = isSelectedEngaged,
                        collapsed = state.unitCardCollapsed,
                        onToggleCollapse = onToggleUnitCard,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(min = 160.dp, max = 320.dp)
                    )
                } ?: Spacer(Modifier.width(1.dp))

                Spacer(Modifier.width(10.dp))

                ActionDock(
                    modifier = Modifier.weight(1.4f, fill = false),
                    selected = selectedUnit,
                    canCommandSelected = selectedUnit != null && state.canCommandUnit(selectedUnit),
                    allUnits = state.units,
                    activeFaction = state.activeFaction,
                    isPlayerTurn = state.isPlayerTurn,
                    isAnimating = state.isAnimating,
                    isCoopMode = state.isCoopMode,
                    weaponMode = state.weaponMode,
                    moveModeActive = state.moveModeActive,
                    chargeModeActive = state.chargeModeActive,
                    onToggleMoveMode = onToggleMoveMode,
                    onAdvanceMove = onAdvanceMove,
                    onToggleChargeMode = onToggleChargeMode,
                    onRotateUnit = onRotateUnit,
                    onFightFirst = onFightFirst,
                    onSelectWeaponMode = onSelectWeaponMode,
                    onSwitchPowerSwordProfile = onSwitchPowerSwordProfile,
                    onSwitchChaosLordMelee = onSwitchChaosLordMelee,
                    onActivatePartnerSkill = onActivatePartnerSkill,
                    onEndTurn = onEndTurn,
                    onJoinSquad = onJoinSquad,
                    onExecuteSporeMineAi = onExecuteSporeMineAi,
                    onToggleSupercharge = onToggleSupercharge,
                    onInspectSkill = { template -> viewingSkillInfoTemplate = template }
                )
            }
            }
        }

        // Confirm Return to Setup Dialog
        if (showConfirmExit) {
            AlertDialog(
                onDismissRequest = { showConfirmExit = false },
                shape = grimdarkBevelShape(10.dp),
                containerColor = CardSlate,
                titleContentColor = ImperialGold,
                textContentColor = TextMuted,
                title = {
                    Text(stringResource(R.string.confirm_setup_title), style = MaterialTheme.typography.titleMedium)
                },
                text = {
                    Text(stringResource(R.string.confirm_setup_msg), style = MaterialTheme.typography.bodyMedium)
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showConfirmExit = false
                            onExitToSetup()
                        },
                        shape = grimdarkBevelShape(5.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSurface, contentColor = TextPrimary),
                        border = BorderStroke(1.dp, EmeraldBorder)
                    ) {
                        Text("Confirm")
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = { showConfirmExit = false },
                        shape = grimdarkBevelShape(5.dp),
                        border = BorderStroke(1.dp, BorderSteel)
                    ) {
                        Text("Cancel", color = TextPrimary)
                    }
                }
            )
        }

        // Victory / Defeat Modal
        state.summary?.let { summary ->
            BattleSummaryDialog(summary = summary, onReturnToSetup = onExitToSetup)
        }
    }
}

@Composable
private fun TopHudOverlay(
    round: Int,
    activeFaction: Faction,
    isPlayerTurn: Boolean,
    isCoopMode: Boolean,
    isDeploymentPhase: Boolean,
    activeCoopPlayerName: String,
    autoFocusCamera: Boolean,
    soundEnabled: Boolean,
    playerFaction: Faction,
    enemyFaction: Faction,
    playerAliveModels: Int,
    enemyAliveModels: Int,
    onToggleAutoFocus: () -> Unit,
    onCenterCamera: () -> Unit,
    onRotateCamera: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onToggleSound: () -> Unit,
    onSaveBattle: () -> Unit,
    onRequestSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = factionPalette(activeFaction)
    var collapsed by remember { mutableStateOf(false) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        GrimdarkBevelPanel(
            cut = 6.dp,
            borderColor = pal.trimBorder,
            topColor = pal.panelTop,
            bottomColor = pal.panelBottom,
            accentBarColor = pal.primaryAccent
        ) {
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(if (collapsed) 44.dp else 74.dp)
                    .clickable { collapsed = !collapsed },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (collapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = if (collapsed) "Expand HUD" else "Collapse HUD",
                        tint = pal.headerText,
                        modifier = Modifier.size(18.dp)
                    )
                    if (collapsed) {
                        Text(
                            text = "HUD",
                            style = MaterialTheme.typography.labelSmall,
                            color = pal.trimBorder
                        )
                    }
                }
            }
        }

        if (!collapsed) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                GrimdarkBevelPanel(
                    cut = 7.dp,
                    borderColor = pal.trimBorder,
                    topColor = pal.panelTop,
                    bottomColor = pal.panelBottom,
                    accentBarColor = pal.primaryAccent
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(28.dp)
                                .background(pal.primaryAccent)
                        )
                        Column(modifier = Modifier.padding(end = 4.dp)) {
                            Text(
                                text = when {
                                    isDeploymentPhase -> "DEPLOY • CO-OP"
                                    isCoopMode -> "R$round • CO-OP"
                                    else -> "ROUND $round"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = pal.trimBorder
                            )
                            Text(
                                text = when {
                                    isCoopMode && activeCoopPlayerName.isNotBlank() -> activeCoopPlayerName.uppercase()
                                    isPlayerTurn -> "YOUR TURN"
                                    else -> "ENEMY TURN..."
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = pal.headerText
                            )
                        }

                        HudChipButton(
                            label = if (autoFocusCamera) "Focus" else "Free",
                            icon = Icons.Default.Videocam,
                            tint = if (autoFocusCamera) TacticalCyan else TextMuted,
                            borderColor = if (autoFocusCamera) TacticalCyan.copy(alpha = 0.7f) else BorderSteel,
                            onClick = onToggleAutoFocus,
                            testTag = "focus_toggle_button"
                        )
                        HudIconButton(
                            icon = Icons.Default.CenterFocusStrong,
                            contentDesc = "Center View",
                            onClick = onCenterCamera,
                            testTag = "center_view_button"
                        )
                        HudIconButton(
                            icon = Icons.Default.Rotate90DegreesCcw,
                            contentDesc = "Rotate 3D Camera",
                            onClick = onRotateCamera,
                            testTag = "rotate_cam_button"
                        )
                        HudIconButton(
                            icon = Icons.Default.ZoomIn,
                            contentDesc = "Zoom In Close",
                            onClick = onZoomIn,
                            testTag = "zoom_in_button"
                        )
                        HudIconButton(
                            icon = Icons.Default.ZoomOut,
                            contentDesc = "Zoom Out",
                            onClick = onZoomOut,
                            testTag = "zoom_out_button"
                        )
                        HudIconButton(
                            icon = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDesc = "Toggle Sound",
                            onClick = onToggleSound,
                            testTag = "sound_toggle_button"
                        )
                        if (!isCoopMode) {
                            HudChipButton(
                                label = "Save",
                                icon = Icons.Default.Save,
                                tint = EmeraldBuff,
                                borderColor = EmeraldBorder,
                                onClick = onSaveBattle,
                                testTag = "save_battle_button"
                            )
                        }
                        HudChipButton(
                            label = if (isCoopMode) "Lobby" else "Setup",
                            icon = Icons.Default.Settings,
                            tint = pal.headerText,
                            borderColor = pal.trimMuted,
                            onClick = onRequestSetup,
                            testTag = "exit_setup_button"
                        )
                    }
                }

                // Slim Army Force Telemetry Bar
                GrimdarkBevelPanel(
                    cut = 5.dp,
                    borderColor = pal.trimMuted,
                    topColor = pal.panelTop,
                    bottomColor = pal.panelBottom,
                    showRivets = false
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val pPal = factionPalette(playerFaction)
                        val ePal = factionPalette(enemyFaction)
                        Text(
                            text = "${playerFaction.displayName.uppercase()}: $playerAliveModels",
                            style = MaterialTheme.typography.labelSmall,
                            color = pPal.headerText
                        )
                        Text("|", style = MaterialTheme.typography.labelSmall, color = pal.trimMuted)
                        Text(
                            text = "${enemyFaction.displayName.uppercase()}: $enemyAliveModels",
                            style = MaterialTheme.typography.labelSmall,
                            color = ePal.headerText
                        )
                        Text("|", style = MaterialTheme.typography.labelSmall, color = pal.trimMuted)
                        Text(
                            text = activeFaction.badgeTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = pal.headerText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HudChipButton(
    label: String,
    icon: ImageVector,
    tint: Color,
    borderColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = remember { CutCornerShape(5.dp) }
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(PanelIronTop, InputDark)))
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(14.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun HudIconButton(
    icon: ImageVector,
    contentDesc: String,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = remember { CutCornerShape(5.dp) }
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(PanelIronTop, InputDark)))
            .border(1.dp, BorderSteel, shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDesc, tint = TextPrimary, modifier = Modifier.size(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TargetPreviewBanner(
    preview: TargetPreview,
    canChooseDarkPact: Boolean,
    isPossessed: Boolean = false,
    isPossessedChampion: Boolean = false,
    leadershipNeeded: Int,
    selectedDarkPact: DarkPactChoice,
    onSelectDarkPact: (DarkPactChoice) -> Unit,
    onStrike: () -> Unit
) {
    val tagBg = when (preview.coverTag) {
        CoverTag.OPEN -> Color(0xFF1F232B)
        CoverTag.COVER -> Color(0xFF3E3012)
    }
    val tagFg = when (preview.coverTag) {
        CoverTag.OPEN -> TextMuted
        CoverTag.COVER -> WarmAmber
    }
    val isSporeDetonate = preview.weaponName.contains("Destruct") || preview.saveRollNeeded > 6

    GrimdarkBevelPanel(
        cut = 8.dp,
        borderColor = CrimsonBright,
        topColor = Color(0xF5211014),
        bottomColor = Color(0xF511090C),
        accentBarColor = ImperialGold,
        modifier = Modifier.widthIn(max = 460.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = preview.targetName.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(3.dp))
                            .background(tagBg)
                            .border(1.dp, tagFg.copy(alpha = 0.45f), CutCornerShape(3.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(preview.coverTag.label, style = MaterialTheme.typography.labelSmall, color = tagFg)
                    }
                }
                val hitSkillLabel = if (preview.isMelee) "WS" else "BS"
                val apText = if (preview.weaponAp == 0) "AP 0" else "AP -${preview.weaponAp}"
                val saveText = when {
                    preview.saveRollNeeded > 6 -> "NO SV"
                    preview.usingInvuln -> "INV ${preview.saveRollNeeded}++"
                    else -> "SV ${preview.saveRollNeeded}+"
                }
                Text(
                    text = "WEAPON: ${preview.weaponName.uppercase()} (${if (preview.isMelee) "MELEE" else "RANGED"})",
                    style = MaterialTheme.typography.labelSmall,
                    color = ImperialGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (preview.markedBonusApplied ||
                    preview.heavyApplied ||
                    preview.superchargeApplied ||
                    preview.hazardous ||
                    preview.sustainedHits > 0 ||
                    preview.lethalHits ||
                    preview.rerollWoundOnes ||
                    preview.twinLinked ||
                    preview.meltaBonus > 0 ||
                    preview.rapidFireBonus > 0 ||
                    preview.antiFlyTriggered ||
                    preview.antiMonsterTriggered ||
                    preview.antiVehicleTriggered ||
                    preview.impaledTriggered ||
                    preview.antiNonMonsterVehicleTriggered ||
                    preview.cleaveBonus > 0 ||
                    preview.devastatingWounds
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (preview.superchargeApplied) {
                            Text(
                                text = "[⚡ SUPERCHARGE]",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.hazardous) {
                            Text(
                                text = "[☢ HAZARDOUS: 1 = 3 MW]",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonSoft,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.markedBonusApplied) {
                            Text(
                                text = "◎ MARKED (+1 HIT)",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.heavyApplied) {
                            Text(
                                text = "[HEAVY +1 HIT]",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBuff,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.cleaveBonus > 0) {
                            Text(
                                text = "[CLEAVE +${preview.cleaveBonus}A]",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.twinLinked) {
                            Text(
                                text = "[TWIN-LINKED]",
                                style = MaterialTheme.typography.labelSmall,
                                color = ImperialGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.meltaBonus > 0) {
                            Text(
                                text = "[MELTA +${preview.meltaBonus}D]",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonSoft,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.rapidFireBonus > 0) {
                            Text(
                                text = "[RAPID FIRE +${preview.rapidFireBonus}A]",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBuff,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.antiFlyTriggered) {
                            Text(
                                text = "[ANTI-FLY]",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.antiMonsterTriggered) {
                            Text(
                                text = "[ANTI-MONSTER 2+]",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonSoft,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.antiVehicleTriggered) {
                            Text(
                                text = "[ANTI-VEHICLE 2+]",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonSoft,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.impaledTriggered) {
                            Text(
                                text = "[IMPALED: -2\" M / -2 ADV&CHG]",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.antiNonMonsterVehicleTriggered) {
                            Text(
                                text = "[ANTI-NON-M/V 2+]",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonSoft,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.rerollWoundOnes) {
                            Text(
                                text = "[REROLL WOUND 1s]",
                                style = MaterialTheme.typography.labelSmall,
                                color = ImperialGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.lethalHits) {
                            Text(
                                text = "[LETHAL HITS]",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.sustainedHits > 0) {
                            Text(
                                text = "[SUSTAINED HITS ${preview.sustainedHits}]",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBuff,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.devastatingWounds) {
                            Text(
                                text = "[DEVASTATING WOUNDS]",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(
                    text = "$hitSkillLabel ${preview.hitRollNeeded}+ (${preview.hitChance}%) • S${preview.weaponStrength} vs T${preview.targetToughness} (${preview.woundRollNeeded}+) • $apText • $saveText",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalCyan,
                    maxLines = 2
                )
                Text(
                    text = if (isSporeDetonate) {
                        "💥 1D6/MODEL • <4 = 1W • EST: ${preview.expectedTotalDamage}W"
                    } else {
                        "${preview.attacksCount}x ATK • EST DMG: ${preview.expectedTotalDamage}W"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmAmber
                )
                if (canChooseDarkPact) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            isPossessed && isPossessedChampion ->
                                "DARK PACT • UNHOLY BLOODSHED (+DEV) & PACT MASTERY (1x RR, PASS: AP-1 ALL) • LD $leadershipNeeded+"
                            isPossessedChampion ->
                                "DARK PACT • PACT MASTERY (1x REROLL FAIL • PASS: AP-1 ALL WEAPONS) • LD $leadershipNeeded+"
                            isPossessed ->
                                "DARK PACT • UNHOLY BLOODSHED (+DEV WOUNDS) • LD $leadershipNeeded+ (FAIL: D3 MW)"
                            else ->
                                "DARK PACT (OPTIONAL) • LD $leadershipNeeded+ (FAIL: D3 MW)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ImperialGold
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        DarkPactChoice.entries.forEach { choice ->
                            val isSelected = selectedDarkPact == choice
                            val chipColor = when (choice) {
                                DarkPactChoice.NONE -> TextMuted
                                DarkPactChoice.LETHAL_HITS -> WarmAmber
                                DarkPactChoice.SUSTAINED_HITS_1 -> EmeraldBuff
                            }
                            val chipBg = if (isSelected) {
                                when (choice) {
                                    DarkPactChoice.NONE -> PanelIronTop
                                    DarkPactChoice.LETHAL_HITS -> Color(0xFF3A1A0AL)
                                    DarkPactChoice.SUSTAINED_HITS_1 -> EmeraldSurface
                                }
                            } else InputDark
                            val chipShape = CutCornerShape(4.dp)
                            Box(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(chipShape)
                                    .background(chipBg)
                                    .border(
                                        width = if (isSelected) 1.3.dp else 0.8.dp,
                                        color = if (isSelected) chipColor else BorderSteel,
                                        shape = chipShape
                                    )
                                    .clickable { onSelectDarkPact(choice) }
                                    .padding(horizontal = 7.dp)
                                    .testTag("dark_pact_${choice.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = choice.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) chipColor else TextMuted,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onStrike,
                shape = grimdarkBevelShape(6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = TextPrimary),
                border = BorderStroke(1.2.dp, ImperialGold),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("confirm_strike_button")
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isSporeDetonate) "DETONATE" else stringResource(R.string.btn_strike),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnitStatusCard(
    unit: BattleUnit,
    allUnits: List<BattleUnit> = emptyList(),
    isEngagedInMelee: Boolean,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = factionPalette(unit.faction)
    val attachedPartner = remember(unit, allUnits) {
        (unit.attachedLeaderUid ?: unit.bodyguardUid)?.let { pid ->
            allUnits.firstOrNull { it.uid == pid && it.isAlive }
        }
    }

    GrimdarkBevelPanel(
        cut = 8.dp,
        borderColor = pal.trimBorder,
        topColor = pal.panelTop,
        bottomColor = pal.panelBottom,
        accentBarColor = pal.primaryAccent,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCollapse),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = unit.template.name.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = pal.headerText,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${unit.aliveModels}/${unit.template.squadSize}",
                        style = MaterialTheme.typography.labelSmall,
                        color = pal.trimBorder,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (unit.ownerPlayerName.isNotBlank()) {
                        Text(
                            text = "[${unit.ownerPlayerName.uppercase()}]",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (collapsed) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Toggle Unit Card",
                    tint = pal.trimBorder,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (!collapsed) {
                Spacer(Modifier.height(5.dp))
                ProgressStatBar(
                    label = "WOUNDS (W)",
                    valueText = "${unit.totalWounds}/${unit.maxTotalWounds}",
                    progress = (unit.totalWounds.toFloat() / unit.maxTotalWounds.coerceAtLeast(1)).coerceIn(0f, 1f),
                    barColor = CrimsonBright,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "UNIT PROFILE",
                    style = MaterialTheme.typography.labelSmall,
                    color = pal.trimBorder
                )
                Spacer(Modifier.height(3.dp))
                val hasProximitySaveBonus = unit.template.archetype == UnitArchetype.TRAITOR_GUARDSMAN && TacticalRules.isEnemyWithin12Cm(unit, allUnits)
                val effectiveSv = if (hasProximitySaveBonus) unit.template.save - 1 else unit.template.save
                val svLabel = "${effectiveSv}+" + (if (hasProximitySaveBonus) " (<12cm)" else "") + (unit.template.invulnSave?.let { "/${it}++" } ?: "")
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatPill("M", "${"%.1f".format(unit.moveCmLeft)}cm", TacticalCyan)
                    StatPill("T", "${unit.template.toughness}", TextPrimary)
                    StatPill("SV", svLabel, if (hasProximitySaveBonus) EmeraldBuff else if (unit.template.invulnSave != null) TacticalCyan else TextPrimary)
                    StatPill("W", "${unit.template.woundsPerModel}", TextPrimary)
                    val effOc = TacticalRules.effectiveObjectiveControl(unit, allUnits)
                    val ocPenalty = TacticalRules.ocReductionFromEnemyPlaguebearers(unit, allUnits)
                    StatPill("LD", "${unit.template.leadership}+", TextPrimary)
                    StatPill(
                        "OC",
                        if (ocPenalty > 0) "$effOc (-$ocPenalty)" else "$effOc",
                        if (ocPenalty > 0) CrimsonSoft else TextPrimary
                    )
                    StatPill("FACE", unit.facing.label, pal.trimBorder)
                    if (unit.hasRangedProfile) {
                        val shootLabel = when {
                            unit.hasCharged -> "LOCKED"
                            unit.hasAdvanced && !unit.template.mainWeaponAssault -> "NO ADV"
                            unit.hasShot -> "DONE"
                            else -> "READY"
                        }
                        val shootCol = if (shootLabel == "READY") EmeraldBuff else TextMuted
                        StatPill("SHOOT", shootLabel, shootCol)
                    }
                    if (unit.hasMeleeProfile) {
                        StatPill("MELEE", if (unit.hasFought) "DONE" else "READY", if (unit.hasFought) TextMuted else CrimsonSoft)
                    }
                    if (unit.hasExtraMelee) {
                        val extraLabel = when {
                            unit.hasUsedExtraMelee -> "USED"
                            unit.hasFought -> "LOCKED"
                            else -> "READY"
                        }
                        val extraCol = when (extraLabel) {
                            "READY" -> WarmAmber
                            else -> TextMuted
                        }
                        StatPill("EXTRA", extraLabel, extraCol)
                    }
                    if (unit.hasAdvanced) {
                        StatPill("ADV", "ON", EmeraldBuff)
                    }
                    if (unit.hasCharged) {
                        StatPill("CHRG", "ON", WarmAmber)
                    }
                    if (isEngagedInMelee) {
                        StatPill("DUEL", "MELEE LOCK", CrimsonBright)
                    }
                    if (unit.isCloaked) {
                        StatPill("STEALTH", "CLOAKED 1T", TacticalCyan)
                    }
                    if (unit.isMarked) {
                        StatPill("MARKED", "+1 RANGED HIT", WarmAmber)
                    }
                    if (unit.legionaryWoundRerollBuffActive) {
                        StatPill("VETERANS", "REROLL W1 (1T)", WarmAmber)
                    }
                    if (unit.unholyBloodshedActive) {
                        StatPill("BLOODSHED", "DEV WOUNDS", Color(0xFFFF5A5FL))
                    }
                    if (unit.darkPactApBuffActive) {
                        StatPill("DARK PACT", "AP-1 ALL", WarmAmber)
                    }
                    if (unit.isDevastatorCenturion) {
                        StatPill("ARMOUR", "LD6+: -1D & 5++", ImperialGold)
                    }
                    if (unit.centurionRerollHit1sActive) {
                        StatPill("TARGETING", "RR HIT 1s (RANGED)", TacticalCyan)
                    }
                    if (unit.template.baseDiameterMm > 32) {
                        StatPill("BASE", "${unit.template.baseDiameterMm}mm", ImperialGold)
                    }
                    if (unit.template.isFly) {
                        StatPill("TAG", "FLY", TacticalCyan)
                    }
                    if (unit.brutalisChargeBuffActive) {
                        StatPill("CHARGE", "+2S +1AP", WarmAmber)
                    }
                    if (TacticalRules.effectiveChaosLordGloryBuff(unit, allUnits)) {
                        StatPill("GLORY", "+1 A/S/AP/D", WarmAmber)
                    }
                    if (TacticalRules.hasTitusXenosBane(unit, null, allUnits)) {
                        StatPill("XENOS BANE", "+1S -1AP", WarmAmber)
                    }
                    if (unit.titusBlackshieldAuraActive) {
                        StatPill("12cm AURA", "+1S -1AP", ImperialGold)
                    }
                    if (unit.isHeroLeader) {
                        StatPill("TYPE", "HERO", ImperialGold)
                    } else if (unit.isCharacterLeader) {
                        StatPill("TYPE", "CHARACTER", ImperialGold)
                    }
                    if (unit.bodyguardUid != null && attachedPartner != null) {
                        StatPill("LEADING", attachedPartner.template.name.take(14).uppercase(), TacticalCyan)
                    }
                    if (unit.attachedLeaderUid != null && attachedPartner != null) {
                        StatPill("LEADER", attachedPartner.template.name.take(14).uppercase(), ImperialGold)
                    }
                    TacticalRules.feelNoPainTarget(unit, allUnits)?.let { fnpTarget ->
                        val fnpText = if (TacticalRules.hasEffectivePassive(unit, "titus_blackshield", allUnits)) {
                            "${fnpTarget}+ (4+ XENOS)"
                        } else {
                            "${fnpTarget}+"
                        }
                        StatPill("FNP", fnpText, EmeraldBuff)
                    }
                    if (unit.template.archetype == UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR) {
                        val sustainedTier = TacticalRules.weaponSustainedHits(unit, WeaponMode.MAIN, isMelee = true, allUnits = allUnits)
                        val honourLabel = when (sustainedTier) {
                            2 -> "SUSTAINED 2"
                            1 -> "SUSTAINED 1"
                            else -> "FULL"
                        }
                        StatPill(
                            "HONOURABLE",
                            honourLabel,
                            if (sustainedTier > 0) WarmAmber else TextPrimary
                        )
                    }
                    if (unit.honourOfUltramarPendingRemoval) {
                        StatPill("HONOUR", "LAST STAND", WarmAmber)
                    }
                    if (TacticalRules.unitHasBladeguardReroll(unit, allUnits)) {
                        StatPill("SHIELDS", "AUTO RR 1s", TacticalCyan)
                    }
                    if (unit.inheritedPassiveIds.isNotEmpty()) {
                        StatPill("INHERITED", "${unit.inheritedPassiveIds.size} PASSIVE", EmeraldBuff)
                    }
                    if (unit.template.archetype == UnitArchetype.BRUTALIS_DREADNOUGHT) {
                        StatPill(
                            "STACK",
                            "${unit.brutalisAttackStacks}/4 (+${unit.brutalisAttackStacks}A)",
                            if (unit.brutalisAttackStacks > 0) EmeraldBuff else TextPrimary
                        )
                    }
                    if (TacticalRules.hasEffectivePassive(unit, "titus_blackshield", allUnits)) {
                        val slayerStacks = TacticalRules.titusMeleeAttackStackBonus(unit, allUnits)
                        StatPill(
                            "SLAYER",
                            "$slayerStacks/5 (+${slayerStacks}A)",
                            if (slayerStacks > 0) EmeraldBuff else TextPrimary
                        )
                    }
                    if (TacticalRules.effectiveDeathwatchXenosBuff(unit, allUnits)) {
                        StatPill("XENOS PURGE", "+1A +1D ALL", WarmAmber)
                    } else if (TacticalRules.hasEffectivePassive(unit, "deathwatch_blackshield", allUnits)) {
                        StatPill("XENOS PURGE", "LD 6+ AUTO", TacticalCyan)
                    }
                    if (unit.template.archetype == UnitArchetype.CHAOS_SPAWN) {
                        StatPill(
                            "MUTATION",
                            "${unit.chaosSpawnBuffStacks}/2 (+${unit.chaosSpawnBuffStacks}S -${unit.chaosSpawnBuffStacks}AP)",
                            if (unit.chaosSpawnBuffStacks > 0) WarmAmber else TextPrimary
                        )
                    }
                    if (TacticalRules.hasEffectivePassive(unit, "traitor_guardsmen", allUnits)) {
                        val isNear = TacticalRules.isEnemyWithin12Cm(unit, allUnits)
                        StatPill(
                            "PROXIMITY SV",
                            if (isNear) "+1 SV (<12cm)" else "NO ENEMY (<12cm)",
                            if (isNear) EmeraldBuff else TextMuted
                        )
                    }
                    if (TacticalRules.hasEffectivePassive(unit, "inner_circle_companion", allUnits)) {
                        val icStacks = TacticalRules.innerCircleMeleeAttackStackBonus(unit, allUnits)
                        StatPill("STEALTH", "-1 HIT INCOMING", EmeraldBuff)
                        StatPill(
                            "HUNT",
                            "$icStacks/2 (+${icStacks}A, +1 HIT CHAR)",
                            if (icStacks > 0) EmeraldBuff else WarmAmber
                        )
                    }
                    val chargeBonus = TacticalRules.chargeRollBonus(unit, allUnits)
                    if (chargeBonus > 0) {
                        StatPill("CHARGE", "+$chargeBonus ROLL", EmeraldBuff)
                    } else if (chargeBonus < 0) {
                        StatPill("CHARGE", "$chargeBonus ROLL", CrimsonSoft)
                    }
                    if (unit.impaledTurnsLeft > 0) {
                        StatPill("IMPALED", "-2\" M -2 ADV/CHG", CrimsonSoft)
                    }
                    if (unit.isPlaguebearer) {
                        StatPill("PLAGUE AURA", "-1 ENEMY OC (MELEE)", EmeraldBuff)
                    }
                    val activeOcPenalty = TacticalRules.ocReductionFromEnemyPlaguebearers(unit, allUnits)
                    if (activeOcPenalty > 0) {
                        StatPill("PLAGUE AURA", "-$activeOcPenalty OC (MELEE)", CrimsonSoft)
                    }
                    if (unit.template.archetype == UnitArchetype.CHAOS_BIKER) {
                        StatPill(
                            "TURBO-BOOST",
                            if (unit.hasCharged) "ACTIVE (+1S MELEE)" else "CHARGE: +1S MELEE",
                            if (unit.hasCharged) WarmAmber else TextMuted
                        )
                    }
                    if (unit.template.archetype == UnitArchetype.BLOOD_SLAUGHTERER) {
                        StatPill(
                            "RELENTLESS",
                            if (unit.hasAdvanced) "AUTO +6\" USED" else "ADVANCE AUTO +6\"",
                            if (unit.hasAdvanced) EmeraldBuff else WarmAmber
                        )
                    }
                    if (unit.superchargeEnabled && unit.template.hasAnySuperchargeWeapon) {
                        StatPill("OVERCHARGE", "SUPERCHARGE (HAZ)", WarmAmber)
                    }
                }

                HorizontalDivider(color = DividerIron, modifier = Modifier.padding(vertical = 5.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val isDualMeleeUnit = unit.isChaosLord || unit.isInnerCircleCompanion
                    val mainWeaponDisplay = if (isDualMeleeUnit) {
                        val activeSuffix = if (unit.chaosLordMeleeChoice == 0) " • ACTIVE" else ""
                        "${unit.template.meleeWeaponName.uppercase()} [MELEE 1$activeSuffix]"
                    } else {
                        unit.template.mainWeaponName.uppercase()
                    }
                    Text(
                        text = mainWeaponDisplay,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDualMeleeUnit && unit.chaosLordMeleeChoice == 0) ImperialGold else WarmAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (unit.template.mainWeaponAssault) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "ASSAULT",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBuff,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(EmeraldSurface)
                                .border(0.8.dp, EmeraldBorder, tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainWeaponHeavy) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "HEAVY",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalCyan,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(TacticalCyan.copy(alpha = 0.16f))
                                .border(0.8.dp, TacticalCyan.copy(alpha = 0.55f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainRapidFire > 0) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "RAPID FIRE ${unit.template.mainRapidFire}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBuff,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(EmeraldSurface)
                                .border(0.8.dp, EmeraldBorder, tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainWeaponPistol) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "PISTOL",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalCyan,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(TacticalCyan.copy(alpha = 0.16f))
                                .border(0.8.dp, TacticalCyan.copy(alpha = 0.55f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainCleave > 0) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "CLEAVE ${unit.template.mainCleave}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalCyan,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(TacticalCyan.copy(alpha = 0.14f))
                                .border(0.8.dp, TacticalCyan.copy(alpha = 0.55f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainSustainedHits > 0) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "SUSTAINED ${unit.template.mainSustainedHits}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmAmber,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(InputDark)
                                .border(0.8.dp, WarmAmber.copy(alpha = 0.65f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainLethalHits) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "LETHAL HITS",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmAmber,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(InputDark)
                                .border(0.8.dp, WarmAmber.copy(alpha = 0.65f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainDevastatingWounds) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "DEVASTATING WOUNDS",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonSoft,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(CrimsonSurface)
                                .border(0.8.dp, CrimsonSoft.copy(alpha = 0.65f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainSustainedNonMonsterVehicle > 0) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "SUSTAINED ${unit.template.mainSustainedNonMonsterVehicle}: NON-M/V",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmAmber,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(InputDark)
                                .border(0.8.dp, WarmAmber.copy(alpha = 0.65f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainTwinLinked) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "TWIN-LINKED",
                            style = MaterialTheme.typography.labelSmall,
                            color = ImperialGold,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(InputDark)
                                .border(0.8.dp, ImperialGold.copy(alpha = 0.65f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainMelta > 0) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "MELTA ${unit.template.mainMelta}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonSoft,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(CrimsonSurface)
                                .border(0.8.dp, CrimsonSoft.copy(alpha = 0.65f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainAntiFly in 2..6) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "ANTI-FLY ${unit.template.mainAntiFly}+",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalCyan,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(InputDark)
                                .border(0.8.dp, TacticalCyan.copy(alpha = 0.65f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainAntiMonster in 2..6) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "ANTI-MONSTER ${unit.template.mainAntiMonster}+",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonSoft,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(CrimsonSurface)
                                .border(0.8.dp, CrimsonSoft.copy(alpha = 0.65f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainAntiVehicle in 2..6) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "ANTI-VEHICLE ${unit.template.mainAntiVehicle}+",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonSoft,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(CrimsonSurface)
                                .border(0.8.dp, CrimsonSoft.copy(alpha = 0.65f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (unit.template.mainImpaled) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "IMPALED",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmAmber,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(InputDark)
                                .border(0.8.dp, WarmAmber.copy(alpha = 0.65f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (!unit.template.isRangedMain && unit.template.meleeAntiNonMonsterVehicle in 2..6) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "ANTI-NON-M/V ${unit.template.meleeAntiNonMonsterVehicle}+",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonSoft,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(CrimsonSurface)
                                .border(0.8.dp, CrimsonSoft.copy(alpha = 0.65f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    val mainScActive = TacticalRules.isSuperchargeActive(unit, WeaponMode.MAIN, isMeleeOverride = !unit.template.isRangedMain)
                    val mainHaz = TacticalRules.weaponHazardous(unit, WeaponMode.MAIN, isMeleeOverride = !unit.template.isRangedMain)
                    if (mainScActive) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "SUPERCHARGE",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmAmber,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(Color(0xFF3A1A08))
                                .border(0.8.dp, WarmAmber.copy(alpha = 0.75f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (mainHaz) {
                        val tagShape = remember { CutCornerShape(3.dp) }
                        Text(
                            text = "HAZARDOUS",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonSoft,
                            modifier = Modifier
                                .clip(tagShape)
                                .background(CrimsonSurface)
                                .border(0.8.dp, CrimsonSoft.copy(alpha = 0.7f), tagShape)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                val mainScActive = TacticalRules.isSuperchargeActive(unit, WeaponMode.MAIN, isMeleeOverride = !unit.template.isRangedMain)
                val gloryBonus = if (TacticalRules.effectiveChaosLordGloryBuff(unit, allUnits)) 1 else 0
                val xenosBaneBonus = if (TacticalRules.hasTitusXenosBane(unit, null, allUnits)) 1 else 0
                val titusMeleeBonus = TacticalRules.titusMeleeAttackStackBonus(unit, allUnits)
                val innerCircleBonus = TacticalRules.innerCircleMeleeAttackStackBonus(unit, allUnits)
                val meleeChargeActive = TacticalRules.effectiveMeleeChargeBuff(unit, allUnits)
                val sharedBuffDmgBonus = if (unit.buffTurnsLeft > 0 || (attachedPartner?.buffTurnsLeft ?: 0) > 0) 1 else 0
                val darkPactApBonus = if (TacticalRules.effectiveDarkPactApBuff(unit, allUnits)) 1 else 0
                val extraGlory = if (gloryBonus > 0 && !unit.chaosLordGloryBuffActive) 1 else 0
                val extraXenosBane = if (xenosBaneBonus > 0 && !unit.titusXenosBaneActive && !unit.titusBlackshieldAuraActive) 1 else 0
                val extraTitusMelee = if (!unit.template.isRangedMain) (titusMeleeBonus - unit.titusBlackshieldMeleeStacks).coerceAtLeast(0) else 0
                val extraInnerCircleMelee = if (!unit.template.isRangedMain) (innerCircleBonus - unit.innerCircleMeleeStacks).coerceAtLeast(0) else 0
                val extraMeleeCharge = if (!unit.template.isRangedMain && meleeChargeActive && !unit.meleeChargeBuffActive) 1 else 0
                val extraDarkPactAp = if (darkPactApBonus > 0 && !unit.darkPactApBuffActive) 1 else 0
                val extraBuffDmg = if (sharedBuffDmgBonus > 0 && unit.buffTurnsLeft <= 0) 1 else 0
                val isDualMelee = unit.isChaosLord || unit.isInnerCircleCompanion
                val baseMainAp = if (mainScActive && unit.template.mainSuperchargeArmorPen > 0) {
                    unit.template.mainSuperchargeArmorPen
                } else {
                    unit.effectiveMainArmorPen
                }
                val effectiveAp = if (isDualMelee) {
                    (unit.template.armorPen + gloryBonus + xenosBaneBonus + darkPactApBonus).coerceAtMost(6)
                } else {
                    (baseMainAp + extraGlory + extraXenosBane + extraMeleeCharge + extraDarkPactAp).coerceAtMost(6)
                }
                val apLabel = if (effectiveAp == 0) "0" else "-$effectiveAp"
                val meleeChargeGlow = (meleeChargeActive ||
                    unit.brutalisChargeBuffActive ||
                    gloryBonus > 0 ||
                    (unit.template.archetype == UnitArchetype.CHAOS_SPAWN && unit.chaosSpawnBuffStacks > 0)) && !unit.template.isRangedMain
                val atkStackGlow = (unit.template.archetype == UnitArchetype.BRUTALIS_DREADNOUGHT && unit.brutalisAttackStacks > 0) ||
                    gloryBonus > 0 ||
                    (!unit.template.isRangedMain && (titusMeleeBonus > 0 || innerCircleBonus > 0))
                val mainSGlow = xenosBaneBonus > 0 || meleeChargeGlow || mainScActive
                val mainApGlow = xenosBaneBonus > 0 || darkPactApBonus > 0 || meleeChargeGlow || mainScActive
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val slot1A = if (isDualMelee) {
                        unit.template.attacksPerModel + gloryBonus + titusMeleeBonus + innerCircleBonus
                    } else {
                        unit.effectiveMainAttacksPerModel + (if (unit.template.isRangedMain) 0 else extraGlory + extraTitusMelee + extraInnerCircleMelee)
                    }
                    val slot1Ws = if (isDualMelee) (unit.template.weaponSkill - unit.effectiveHitBonus).coerceIn(2, 6) else unit.effectiveWeaponSkill
                    val baseMainS = if (mainScActive && unit.template.mainSuperchargeStrength > 0) {
                        unit.template.mainSuperchargeStrength
                    } else {
                        unit.effectiveMainStrength
                    }
                    val slot1S = if (isDualMelee) {
                        unit.template.strength + gloryBonus + xenosBaneBonus
                    } else {
                        baseMainS + extraXenosBane + (if (unit.template.isRangedMain) 0 else extraGlory + extraMeleeCharge)
                    }
                    val baseMainD = if (mainScActive && unit.template.mainSuperchargeDamage > 0) {
                        unit.template.mainSuperchargeDamage
                    } else {
                        unit.effectiveDamage
                    }
                    val slot1D = if (isDualMelee) {
                        unit.template.damage + gloryBonus + sharedBuffDmgBonus
                    } else {
                        baseMainD + extraBuffDmg + (if (unit.template.isRangedMain) 0 else extraGlory)
                    }
                    StatPill("RNG", if (unit.template.isRangedMain) "${unit.template.range}" else "2 cm", TextPrimary)
                    StatPill("A", "$slot1A", if (atkStackGlow) EmeraldBuff else TextPrimary)
                    if (unit.template.isRangedMain) {
                        StatPill("BS", "${unit.effectiveBallisticSkill}+", TextPrimary)
                    } else {
                        StatPill("WS", "$slot1Ws+", TextPrimary)
                    }
                    StatPill("S", "$slot1S", if (mainSGlow) WarmAmber else TextPrimary)
                    StatPill("AP", apLabel, if (mainApGlow) WarmAmber else TextPrimary)
                    StatPill("D", "$slot1D", if ((!unit.template.isRangedMain && gloryBonus > 0) || mainScActive) WarmAmber else TextPrimary)
                }

                if (isDualMelee && unit.template.auxMeleeProfile != null) {
                    val auxM = unit.template.auxMeleeProfile
                    Spacer(Modifier.height(5.dp))
                    val auxAp = (auxM.armorPen + gloryBonus + xenosBaneBonus + darkPactApBonus).coerceAtMost(6)
                    val auxApLabel = if (auxAp == 0) "0" else "-$auxAp"
                    val auxWs = (auxM.skill - unit.effectiveHitBonus).coerceIn(2, 6)
                    val auxDmg = auxM.damage + gloryBonus + sharedBuffDmgBonus
                    val auxActiveSuffix = if (unit.chaosLordMeleeChoice == 1) " • ACTIVE" else ""
                    val auxExtras = buildString {
                        if (auxM.sustainedHits > 0) append(" [SUSTAINED ${auxM.sustainedHits}]")
                        if (auxM.lethalHits) append(" [LETHAL HITS]")
                    }
                    Text(
                        text = "${auxM.name.uppercase()} [MELEE 2$auxActiveSuffix]$auxExtras",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unit.chaosLordMeleeChoice == 1) ImperialGold else CrimsonSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatPill("RNG", "2 cm", TextPrimary)
                        StatPill("A", "${auxM.attacksPerModel + gloryBonus + titusMeleeBonus + innerCircleBonus}", if (atkStackGlow) EmeraldBuff else TextPrimary)
                        StatPill("WS", "$auxWs+", TextPrimary)
                        StatPill("S", "${auxM.strength + gloryBonus + xenosBaneBonus}", if (mainSGlow) WarmAmber else TextPrimary)
                        StatPill("AP", auxApLabel, if (mainApGlow) WarmAmber else TextPrimary)
                        StatPill("D", "$auxDmg", if (gloryBonus > 0) WarmAmber else TextPrimary)
                    }
                }

                if (unit.hasExtraMelee) {
                    val strikeProf = unit.template.auxRangedProfile?.takeIf { it.range <= 1 }
                    val sweepProf = unit.template.warriorMeleeProfile?.takeIf { it.range <= 1 }
                    listOfNotNull(
                        strikeProf?.let { com.example.model.PowerSwordProfile.STRIKE to it },
                        sweepProf?.let { com.example.model.PowerSwordProfile.SWEEP to it }
                    ).forEach { (profKind, prof) ->
                        Spacer(Modifier.height(5.dp))
                        val isActiveProf = !unit.hasMultiProfileExtraMelee || unit.powerSwordProfile == profKind
                        val effProfA = prof.attacksPerModel + titusMeleeBonus + gloryBonus
                        val effProfS = prof.strength + xenosBaneBonus + gloryBonus + (if (meleeChargeActive) 1 else 0)
                        val effProfAp = (prof.armorPen + darkPactApBonus + xenosBaneBonus + gloryBonus + (if (meleeChargeActive) 1 else 0)).coerceAtMost(6)
                        val profApLabel = if (effProfAp == 0) "0" else "-$effProfAp"
                        val profWs = (prof.skill - unit.effectiveHitBonus).coerceIn(2, 6)
                        val profDmg = prof.damage + gloryBonus + sharedBuffDmgBonus
                        val profTags = buildString {
                            append("[EXTRA ATTACKS]")
                            if (prof.devastatingWounds || (unit.hasMultiProfileExtraMelee && profKind == com.example.model.PowerSwordProfile.STRIKE) || unit.unholyBloodshedActive) {
                                append(" [DEV WOUNDS]")
                            }
                            if (prof.sustainedHits > 0) append(" [SUSTAINED ${prof.sustainedHits}]")
                            if (unit.hasMultiProfileExtraMelee && isActiveProf) append(" • ACTIVE")
                        }
                        Text(
                            text = "${prof.name.uppercase()} $profTags",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActiveProf) ImperialGold else WarmAmber,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            StatPill("RNG", "2 cm", TextPrimary)
                            StatPill("A", "$effProfA", if (titusMeleeBonus > 0 || gloryBonus > 0) EmeraldBuff else TextPrimary)
                            StatPill("WS", "$profWs+", TextPrimary)
                            StatPill("S", "$effProfS", if (xenosBaneBonus > 0 || gloryBonus > 0 || meleeChargeActive) WarmAmber else TextPrimary)
                            StatPill("AP", profApLabel, if (darkPactApBonus > 0 || xenosBaneBonus > 0 || gloryBonus > 0 || meleeChargeActive) WarmAmber else TextPrimary)
                            StatPill("D", "$profDmg", if (gloryBonus > 0) WarmAmber else TextPrimary)
                        }
                    }
                }

                if (unit.template.isRangedMain) {
                    Spacer(Modifier.height(5.dp))
                    val ccChargeBonus = if (meleeChargeActive) 1 else 0
                    val bikerChargeBonus = if (unit.template.archetype == UnitArchetype.CHAOS_BIKER && unit.hasCharged) 1 else 0
                    val ccA = unit.template.effectiveMeleeAttacks + gloryBonus + titusMeleeBonus
                    val ccS = unit.template.effectiveMeleeStrength + gloryBonus + ccChargeBonus + bikerChargeBonus + xenosBaneBonus
                    val ccAp = (unit.template.effectiveMeleeArmorPen + gloryBonus + ccChargeBonus + xenosBaneBonus + darkPactApBonus).coerceAtMost(6)
                    val ccApLabel = if (ccAp == 0) "0" else "-$ccAp"
                    val ccDmg = unit.template.effectiveMeleeDamage + gloryBonus + sharedBuffDmgBonus
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${unit.template.effectiveMeleeWeaponName.uppercase()} [MELEE]" +
                                if (bikerChargeBonus > 0) " [+1S CHG]" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (unit.template.effectiveMeleeSustainedHits > 0) {
                            val tagShape = remember { CutCornerShape(3.dp) }
                            Text(
                                text = "SUSTAINED ${unit.template.effectiveMeleeSustainedHits}",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmAmber,
                                modifier = Modifier
                                    .clip(tagShape)
                                    .background(InputDark)
                                    .border(0.8.dp, WarmAmber.copy(alpha = 0.65f), tagShape)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        if (unit.template.effectiveMeleeTwinLinked) {
                            val tagShape = remember { CutCornerShape(3.dp) }
                            Text(
                                text = "TWIN-LINKED",
                                style = MaterialTheme.typography.labelSmall,
                                color = ImperialGold,
                                modifier = Modifier
                                    .clip(tagShape)
                                    .background(InputDark)
                                    .border(0.8.dp, ImperialGold.copy(alpha = 0.65f), tagShape)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        if (unit.template.meleeAntiNonMonsterVehicle in 2..6) {
                            val tagShape = remember { CutCornerShape(3.dp) }
                            Text(
                                text = "ANTI-NON-M/V ${unit.template.meleeAntiNonMonsterVehicle}+",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonSoft,
                                modifier = Modifier
                                    .clip(tagShape)
                                    .background(CrimsonSurface)
                                    .border(0.8.dp, CrimsonSoft.copy(alpha = 0.65f), tagShape)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatPill("RNG", "2 cm", TextPrimary)
                        StatPill("A", "$ccA", if (titusMeleeBonus > 0 || gloryBonus > 0) EmeraldBuff else TextPrimary)
                        StatPill("WS", "${unit.effectiveMeleeWeaponSkill}+", TextPrimary)
                        StatPill("S", "$ccS", if (gloryBonus > 0 || ccChargeBonus > 0 || bikerChargeBonus > 0 || xenosBaneBonus > 0) WarmAmber else TextPrimary)
                        StatPill("AP", ccApLabel, if (gloryBonus > 0 || ccChargeBonus > 0 || xenosBaneBonus > 0 || darkPactApBonus > 0) WarmAmber else TextPrimary)
                        StatPill("D", "$ccDmg", if (gloryBonus > 0) WarmAmber else TextPrimary)
                    }
                }

                if (unit.template.hasPistol) {
                    Spacer(Modifier.height(5.dp))
                    val pistolSc = TacticalRules.isSuperchargeActive(unit, WeaponMode.PISTOL)
                    val pistolHaz = TacticalRules.weaponHazardous(unit, WeaponMode.PISTOL)
                    val basePistolS = if (pistolSc && unit.template.pistolSuperchargeStrength > 0) unit.template.pistolSuperchargeStrength else unit.template.pistolStrength
                    val basePistolAp = if (pistolSc && unit.template.pistolSuperchargeArmorPen > 0) unit.template.pistolSuperchargeArmorPen else unit.template.pistolArmorPen
                    val basePistolD = if (pistolSc && unit.template.pistolSuperchargeDamage > 0) unit.template.pistolSuperchargeDamage else unit.template.pistolDamage
                    val effPistolAp = (basePistolAp + xenosBaneBonus + darkPactApBonus).coerceAtMost(6)
                    val pistolAp = if (effPistolAp == 0) "0" else "-$effPistolAp"
                    val pRoleTag = if (unit.template.pistolIsPistol) "[PISTOL]" else "[RANGED]"
                    val pExtraTags = buildString {
                        if (pistolSc) append(" [SUPERCHARGE]")
                        if (pistolHaz) append(" [HAZARDOUS]")
                        if (unit.template.pistolMelta > 0) append(" [MELTA ${unit.template.pistolMelta}]")
                        if (unit.template.pistolRapidFire > 0) append(" [RAPID FIRE ${unit.template.pistolRapidFire}]")
                        if (unit.template.pistolAntiFly in 2..6) append(" [ANTI-FLY ${unit.template.pistolAntiFly}+]")
                        if (unit.template.pistolTwinLinked) append(" [TWIN-LINKED]")
                        if (unit.template.pistolSustainedHits > 0) append(" [SUSTAINED ${unit.template.pistolSustainedHits}]")
                    }
                    Text(
                        text = "${unit.template.pistolWeaponName.uppercase()} $pRoleTag$pExtraTags",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pistolSc) WarmAmber else TacticalCyan,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatPill("RNG", "${unit.template.pistolRange}", TextPrimary)
                        StatPill("A", "${unit.template.pistolAttacks}", TextPrimary)
                        StatPill("BS", "${unit.effectiveBallisticSkill}+", TextPrimary)
                        StatPill("S", "${basePistolS + xenosBaneBonus}", if (xenosBaneBonus > 0 || pistolSc) WarmAmber else TextPrimary)
                        StatPill("AP", pistolAp, if (xenosBaneBonus > 0 || darkPactApBonus > 0 || pistolSc) WarmAmber else TextPrimary)
                        StatPill("D", "$basePistolD", if (pistolSc) WarmAmber else TextPrimary)
                    }
                }

                unit.template.auxRangedProfile?.takeIf { unit.template.hasAuxRanged }?.let { aux ->
                    Spacer(Modifier.height(5.dp))
                    val auxSc = TacticalRules.isSuperchargeActive(unit, WeaponMode.AUX_RANGED)
                    val auxHaz = TacticalRules.weaponHazardous(unit, WeaponMode.AUX_RANGED)
                    val baseAuxS = if (auxSc && aux.superchargeStrength > 0) aux.superchargeStrength else aux.strength
                    val baseAuxAp = if (auxSc && aux.superchargeArmorPen > 0) aux.superchargeArmorPen else aux.armorPen
                    val baseAuxD = if (auxSc && aux.superchargeDamage > 0) aux.superchargeDamage else aux.damage
                    val effAuxAp = (baseAuxAp + xenosBaneBonus + darkPactApBonus).coerceAtMost(6)
                    val auxAp = if (effAuxAp == 0) "0" else "-$effAuxAp"
                    val auxTags = buildString {
                        append(if (aux.pistol) "[PISTOL]" else "[RANGED]")
                        if (auxSc) append(" [SUPERCHARGE]")
                        if (auxHaz) append(" [HAZARDOUS]")
                        if (aux.antiFly in 2..6) append(" [ANTI-FLY ${aux.antiFly}+]")
                        if (aux.rapidFire > 0) append(" [RAPID FIRE ${aux.rapidFire}]")
                        if (aux.melta > 0) append(" [MELTA ${aux.melta}]")
                        if (aux.twinLinked) append(" [TWIN-LINKED]")
                        if (aux.sustainedHits > 0) append(" [SUSTAINED ${aux.sustainedHits}]")
                    }
                    Text(
                        text = "${aux.name.uppercase()} $auxTags",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (auxSc) WarmAmber else TacticalCyan,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatPill("RNG", "${aux.range}", TextPrimary)
                        StatPill("A", "${aux.attacksPerModel}", TextPrimary)
                        StatPill("BS", "${(aux.skill - unit.effectiveHitBonus).coerceIn(2, 6)}+", TextPrimary)
                        StatPill("S", "${baseAuxS + xenosBaneBonus}", if (xenosBaneBonus > 0 || auxSc) WarmAmber else TextPrimary)
                        StatPill("AP", auxAp, if (xenosBaneBonus > 0 || darkPactApBonus > 0 || auxSc) WarmAmber else TextPrimary)
                        StatPill("D", "$baseAuxD", if (auxSc) WarmAmber else TextPrimary)
                    }
                }

                if (unit.activeBuffLabel != null || unit.auraBuffed) {
                    Spacer(Modifier.height(4.dp))
                    val buffText = listOfNotNull(
                        unit.activeBuffLabel,
                        if (unit.auraBuffed) "AURA +1 HIT" else null
                    ).joinToString(" • ")
                    Text(
                        text = "LITANY: $buffText",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldBuff,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressStatBar(
    label: String,
    valueText: String,
    progress: Float,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1, softWrap = false)
        }
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CutCornerShape(2.dp))
                .background(InputDark)
                .border(0.8.dp, DividerIron, CutCornerShape(2.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, valueColor: Color) {
    val shape = remember { CutCornerShape(3.dp) }
    val isSave = label == "SV"
    val actualColor = if (isSave) Color.White else valueColor
    val actualFont = if (isSave) JetBrainsMonoFontFamily else null
    Row(
        modifier = Modifier
            .clip(shape)
            .background(InputDark)
            .border(1.dp, if (isSave) Color.White.copy(alpha = 0.4f) else DividerIron, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, softWrap = false)
        Text(value, style = MaterialTheme.typography.labelSmall, fontFamily = actualFont, color = actualColor, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ChargePreviewBanner(
    preview: ChargePreview,
    chargeBonus: Int = 0,
    onConfirmCharge: () -> Unit,
    onCancelCharge: () -> Unit
) {
    GrimdarkBevelPanel(
        cut = 8.dp,
        borderColor = WarmAmber,
        topColor = Color(0xF5261309),
        bottomColor = Color(0xF5140A05),
        accentBarColor = CrimsonBright,
        modifier = Modifier.widthIn(max = 400.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = "CHARGE: ${preview.targetName.uppercase()}",
                    style = MaterialTheme.typography.titleSmall,
                    color = WarmAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "DIST ${"%.1f".format(preview.distanceCm)} cm • NEED ${preview.requiredRoll}+ ON 2D6" +
                        if (chargeBonus > 0) " (+$chargeBonus CHARGE)" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    maxLines = 1
                )
            }

            Button(
                onClick = onConfirmCharge,
                shape = grimdarkBevelShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CrimsonDeep,
                    contentColor = TextPrimary
                ),
                border = BorderStroke(1.2.dp, WarmAmber),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("confirm_charge_button")
            ) {
                Icon(Icons.Default.DoubleArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("CHARGE (2D6)", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
            }

            OutlinedButton(
                onClick = onCancelCharge,
                shape = grimdarkBevelShape(6.dp),
                border = BorderStroke(1.dp, BorderSteel),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("cancel_charge_button")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Cancel Charge", tint = TextPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun MovePreviewBanner(
    preview: MovePreview,
    remainingAfterCm: Float,
    onConfirmMove: () -> Unit,
    onCancelMove: () -> Unit
) {
    GrimdarkBevelPanel(
        cut = 8.dp,
        borderColor = TacticalCyan,
        topColor = Color(0xF50B1822),
        bottomColor = Color(0xF5070E14),
        accentBarColor = TacticalCyan,
        modifier = Modifier.widthIn(max = 380.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = "MOVE ${"%.1f".format(preview.distanceCm)} cm",
                    style = MaterialTheme.typography.titleSmall,
                    color = TacticalCyan,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "Remaining: ${"%.1f".format(remainingAfterCm)} cm",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Button(
                onClick = onConfirmMove,
                shape = grimdarkBevelShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldSurface,
                    contentColor = TextPrimary
                ),
                border = BorderStroke(1.2.dp, EmeraldBorder),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("confirm_move_cm_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("CONFIRM", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
            }

            OutlinedButton(
                onClick = onCancelMove,
                shape = grimdarkBevelShape(6.dp),
                border = BorderStroke(1.dp, BorderSteel),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("cancel_move_cm_button")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Cancel Move", tint = TextPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun CmMovementControlBar(
    unit: BattleUnit,
    cmStepChoice: Float,
    onSetCmStep: (Float) -> Unit,
    onWalkForwardCm: () -> Unit
) {
    val pal = factionPalette(unit.faction)
    val canStep = unit.moveCmLeft >= 0.25f
    val stepLabel = if (cmStepChoice <= 0f) "MAX" else "${cmStepChoice.toInt()}cm"

    GrimdarkBevelPanel(
        cut = 7.dp,
        borderColor = TacticalCyan.copy(alpha = 0.85f),
        topColor = pal.panelTop,
        bottomColor = pal.panelBottom,
        accentBarColor = TacticalCyan,
        showRivets = false
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "REM ${"%.1f".format(unit.moveCmLeft)} cm",
                style = MaterialTheme.typography.labelMedium,
                color = TacticalCyan,
                maxLines = 1,
                softWrap = false
            )

            CmStepChip("1cm", cmStepChoice == 1f, { onSetCmStep(1f) }, "cm_step_1")
            CmStepChip("3cm", cmStepChoice == 3f, { onSetCmStep(3f) }, "cm_step_3")
            CmStepChip("5cm", cmStepChoice == 5f, { onSetCmStep(5f) }, "cm_step_5")
            CmStepChip("MAX", cmStepChoice <= 0f, { onSetCmStep(0f) }, "cm_step_max")

            Button(
                onClick = onWalkForwardCm,
                enabled = canStep,
                shape = grimdarkBevelShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ColorTokens.CyanSurface,
                    contentColor = TextPrimary
                ),
                border = BorderStroke(1.dp, TacticalCyan),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                modifier = Modifier
                    .height(34.dp)
                    .testTag("walk_forward_cm_button")
            ) {
                Text("STEP +$stepLabel", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun CmStepChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = remember { CutCornerShape(4.dp) }
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(shape)
            .background(if (selected) ColorTokens.CyanSurface else InputDark)
            .border(1.dp, if (selected) TacticalCyan else BorderSteel, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) TacticalCyan else TextMuted,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ActionDock(
    modifier: Modifier = Modifier,
    selected: BattleUnit?,
    canCommandSelected: Boolean,
    allUnits: List<BattleUnit>,
    activeFaction: Faction,
    isPlayerTurn: Boolean,
    isAnimating: Boolean,
    isCoopMode: Boolean,
    weaponMode: WeaponMode,
    moveModeActive: Boolean,
    chargeModeActive: Boolean,
    onToggleMoveMode: () -> Unit,
    onAdvanceMove: () -> Unit,
    onToggleChargeMode: () -> Unit,
    onRotateUnit: (Boolean) -> Unit,
    onFightFirst: () -> Unit,
    onSelectWeaponMode: (WeaponMode) -> Unit,
    onSwitchPowerSwordProfile: () -> Unit = {},
    onSwitchChaosLordMelee: () -> Unit = {},
    onActivatePartnerSkill: () -> Unit = {},
    onEndTurn: () -> Unit,
    onJoinSquad: (String, String) -> Unit,
    onExecuteSporeMineAi: (String) -> Unit = {},
    onToggleSupercharge: () -> Unit = {},
    onInspectSkill: (UnitTemplate) -> Unit
) {
    val enabled = isPlayerTurn && !isAnimating && canCommandSelected && selected != null
    val isEngaged = selected != null && TacticalRules.isEngagedInMelee(selected, allUnits)
    val pal = factionPalette(selected?.faction ?: activeFaction)
    var dockExpanded by remember { mutableStateOf(true) }
    val attachedPartner = remember(selected, allUnits) {
        selected?.let { s ->
            (s.attachedLeaderUid ?: s.bodyguardUid)?.let { pid ->
                allUnits.firstOrNull { it.uid == pid && it.isAlive }
            }
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        GrimdarkBevelPanel(
            cut = 5.dp,
            borderColor = pal.trimBorder,
            topColor = pal.panelTop,
            bottomColor = pal.panelBottom,
            showRivets = false,
            modifier = Modifier
                .widthIn(max = 315.dp)
                .clickable { dockExpanded = !dockExpanded }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selected != null) "⚡ ${selected.template.name.uppercase()} ACTIONS" else "⚡ COMMAND DOCK",
                    style = MaterialTheme.typography.labelSmall,
                    color = pal.headerText,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = if (dockExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (dockExpanded) "Collapse" else "Expand",
                    tint = pal.headerText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        AnimatedVisibility(visible = dockExpanded) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (selected != null) {
                    val passiveBannerText = buildString {
                        append("💡 ${selected.template.passiveName}: ${selected.template.passiveDesc}")
                        if (attachedPartner != null) {
                            append("\n🛡️ SHARED (${attachedPartner.template.name}): ${attachedPartner.template.passiveName} — ${attachedPartner.template.passiveDesc}")
                        }
                        if (selected.inheritedPassiveIds.isNotEmpty()) {
                            append("\n⚡ INHERITED PASSIVES: ${selected.inheritedPassiveIds.joinToString(", ").uppercase()}")
                        }
                    }
                    GrimdarkBevelPanel(
                        cut = 5.dp,
                        borderColor = pal.trimBorder,
                        topColor = pal.panelTop,
                        bottomColor = pal.panelBottom,
                        showRivets = false,
                        onClick = { onInspectSkill(selected.template) },
                        modifier = Modifier.widthIn(max = 365.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = passiveBannerText,
                                style = MaterialTheme.typography.labelSmall,
                                color = pal.headerText,
                                maxLines = if (attachedPartner != null || selected.inheritedPassiveIds.isNotEmpty()) 4 else 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected.template.archetype == UnitArchetype.BRUTALIS_DREADNOUGHT) {
                                val stackShape = remember { CutCornerShape(4.dp) }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(stackShape)
                                        .background(if (selected.brutalisAttackStacks > 0) EmeraldSurface else InputDark)
                                        .border(
                                            1.dp,
                                            if (selected.brutalisChargeBuffActive) WarmAmber
                                            else if (selected.brutalisAttackStacks > 0) EmeraldBorder
                                            else ImperialGold,
                                            stackShape
                                        )
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                        .testTag("brutalis_stack_badge")
                                ) {
                                    Text(
                                        text = "STACK ${selected.brutalisAttackStacks}/4",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected.brutalisAttackStacks > 0) EmeraldBuff else WarmAmber,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = if (selected.brutalisChargeBuffActive) {
                                            "+2S +1AP • +${selected.brutalisAttackStacks}A"
                                        } else {
                                            "MELEE +${selected.brutalisAttackStacks}A"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected.brutalisChargeBuffActive) WarmAmber else TextMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else if (selected.template.archetype == UnitArchetype.CHAOS_SPAWN) {
                                val stackShape = remember { CutCornerShape(4.dp) }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(stackShape)
                                        .background(if (selected.chaosSpawnBuffStacks > 0) Color(0xFF3A1424) else InputDark)
                                        .border(
                                            1.dp,
                                            if (selected.chaosSpawnBuffStacks > 0) WarmAmber else ImperialGold,
                                            stackShape
                                        )
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                        .testTag("chaos_spawn_stack_badge")
                                ) {
                                    Text(
                                        text = "MUTATION ${selected.chaosSpawnBuffStacks}/2",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected.chaosSpawnBuffStacks > 0) WarmAmber else TextMuted,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = "+${selected.chaosSpawnBuffStacks}S • AP-${selected.template.armorPen + selected.chaosSpawnBuffStacks}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected.chaosSpawnBuffStacks > 0) CrimsonSoft else TextMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else if (TacticalRules.hasEffectivePassive(selected, "titus_blackshield", allUnits)) {
                                val stacks = TacticalRules.titusMeleeAttackStackBonus(selected, allUnits)
                                val xenosBane = TacticalRules.hasTitusXenosBane(selected, null, allUnits)
                                val badgeShape = remember { CutCornerShape(4.dp) }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(badgeShape)
                                        .background(if (xenosBane || stacks > 0) Color(0xFF1F2B16) else InputDark)
                                        .border(
                                            1.dp,
                                            if (xenosBane) WarmAmber else if (stacks > 0) EmeraldBuff else ImperialGold,
                                            badgeShape
                                        )
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                        .testTag("titus_blackshield_badge")
                                ) {
                                    Text(
                                        text = "XENOS SLAYER $stacks/5 (+${stacks}A)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (stacks > 0) EmeraldBuff else ImperialGold,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = when {
                                            xenosBane -> "XENOS BANE +1S -1AP • 12cm"
                                            selected.titusBlackshieldAuraActive -> "12cm AURA +1S -1AP"
                                            else -> "FNP 5+ (4+ XENOS)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (xenosBane || selected.titusBlackshieldAuraActive) WarmAmber else TextMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else if (TacticalRules.hasEffectivePassive(selected, "traitor_guardsmen", allUnits)) {
                                val isNear = TacticalRules.isEnemyWithin12Cm(selected, allUnits)
                                val badgeShape = remember { CutCornerShape(4.dp) }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(badgeShape)
                                        .background(if (isNear) Color(0xFF14301E) else InputDark)
                                        .border(
                                            1.dp,
                                            if (isNear) EmeraldBuff else BorderSteel,
                                            badgeShape
                                        )
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                        .testTag("traitor_guardsmen_badge")
                                ) {
                                    Text(
                                        text = "FANATICAL ZEAL (AUTO)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isNear) EmeraldBuff else TextMuted,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = if (isNear) "+1 SAVE ACTIVE (<12cm)" else "STANDBY: ENEMY > 12cm",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isNear) EmeraldBuff else TextMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else if (selected.template.archetype == UnitArchetype.POSSESSED) {
                                val active = selected.unholyBloodshedActive
                                val badgeShape = remember { CutCornerShape(4.dp) }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(badgeShape)
                                        .background(if (active) Color(0xFF3A1018) else InputDark)
                                        .border(
                                            1.dp,
                                            if (active) CrimsonBright else ImperialGold,
                                            badgeShape
                                        )
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                        .testTag("possessed_bloodshed_badge")
                                ) {
                                    Text(
                                        text = "UNHOLY BLOODSHED (AUTO)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) CrimsonSoft else ImperialGold,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = if (active) "DEV WOUNDS ACTIVE" else "DARK PACT → DEV WOUNDS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) WarmAmber else TextMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else if (selected.template.archetype == UnitArchetype.POSSESSED_CHAMPION) {
                                val active = selected.darkPactApBuffActive
                                val rerollUsed = selected.darkPactRerollUsed
                                val badgeShape = remember { CutCornerShape(4.dp) }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(badgeShape)
                                        .background(if (active) Color(0xFF3A2208) else InputDark)
                                        .border(
                                            1.dp,
                                            if (active) WarmAmber else ImperialGold,
                                            badgeShape
                                        )
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                        .testTag("possessed_champion_skill_badge")
                                ) {
                                    Text(
                                        text = "PACT MASTERY (AUTO)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) WarmAmber else ImperialGold,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = when {
                                            active -> "AP-1 ALL ACTIVE"
                                            rerollUsed -> "REROLL USED • PASS AP-1"
                                            else -> "1x RR FAIL • PASS AP-1"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) EmeraldBuff else TextMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else if (TacticalRules.hasEffectivePassive(selected, "inner_circle_companion", allUnits)) {
                                val icStacks = TacticalRules.innerCircleMeleeAttackStackBonus(selected, allUnits)
                                val badgeShape = remember { CutCornerShape(4.dp) }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(badgeShape)
                                        .background(if (icStacks > 0) Color(0xFF14301E) else InputDark)
                                        .border(
                                            1.dp,
                                            if (icStacks > 0) EmeraldBuff else ImperialGold,
                                            badgeShape
                                        )
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                        .testTag("inner_circle_skill_badge")
                                ) {
                                    Text(
                                        text = "STEALTH (-1 HIT) • +1 CHAR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ImperialGold,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = "KILL STACK $icStacks/2 (+${icStacks}A MELEE)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (icStacks > 0) EmeraldBuff else TextMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else if (selected.template.archetype == UnitArchetype.CHAOS_BIKER) {
                                val badgeShape = remember { CutCornerShape(4.dp) }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(badgeShape)
                                        .background(if (selected.hasCharged) Color(0xFF3A1A08) else InputDark)
                                        .border(
                                            1.dp,
                                            if (selected.hasCharged) WarmAmber else ImperialGold,
                                            badgeShape
                                        )
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                        .testTag("chaos_biker_skill_badge")
                                ) {
                                    Text(
                                        text = "TURBO-BOOST (AUTO)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected.hasCharged) WarmAmber else ImperialGold,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = if (selected.hasCharged) "MELEE +1S ACTIVE" else "CHARGE → +1S MELEE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected.hasCharged) EmeraldBuff else TextMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else if (selected.template.archetype == UnitArchetype.BLOOD_SLAUGHTERER) {
                                val badgeShape = remember { CutCornerShape(4.dp) }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(badgeShape)
                                        .background(if (selected.hasAdvanced) Color(0xFF3A1A08) else InputDark)
                                        .border(
                                            1.dp,
                                            if (selected.hasAdvanced) WarmAmber else ImperialGold,
                                            badgeShape
                                        )
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                        .testTag("blood_slaughterer_skill_badge")
                                ) {
                                    Text(
                                        text = "RELENTLESS SLAUGHTER (AUTO)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected.hasAdvanced) WarmAmber else ImperialGold,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = if (selected.hasAdvanced) "AUTO +6\" ACTIVE" else "ADVANCE → NO ROLL (+6\")",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected.hasAdvanced) EmeraldBuff else TextMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

        // Row 1: Manoeuvre & Phase Actions (Turn, Move, Advance 1D6, Charge 2D6)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionDockButton(
                title = "Turn L",
                subtitle = "45°",
                icon = Icons.AutoMirrored.Filled.RotateLeft,
                containerTop = PanelIronTop,
                containerBottom = PanelIronBottom,
                borderColor = BorderSteel,
                textColor = TextPrimary,
                enabled = enabled,
                onClick = { onRotateUnit(true) },
                testTag = "rotate_left_button"
            )
            ActionDockButton(
                title = "Turn R",
                subtitle = "45°",
                icon = Icons.AutoMirrored.Filled.RotateRight,
                containerTop = PanelIronTop,
                containerBottom = PanelIronBottom,
                borderColor = BorderSteel,
                textColor = TextPrimary,
                enabled = enabled,
                onClick = { onRotateUnit(false) },
                testTag = "rotate_right_button"
            )

            if (selected != null) {
                val joinPair: Pair<BattleUnit, BattleUnit>? = if (selected.bodyguardUid == null && selected.attachedLeaderUid == null) {
                    val isLeaderUnit = selected.isCharacterLeader
                    if (isLeaderUnit) {
                        val squad = allUnits.firstOrNull { u ->
                            u.isAlive && u.uid != selected.uid && u.isAllyOf(selected) &&
                            TacticalRules.canLeadSquad(selected, u) &&
                            TacticalRules.isWithinJoiningReach(selected, u)
                        }
                        if (squad != null) (selected to squad) else null
                    } else {
                        val hero = allUnits.firstOrNull { u ->
                            u.isAlive && u.uid != selected.uid && u.isAllyOf(selected) &&
                            u.isCharacterLeader &&
                            TacticalRules.canLeadSquad(u, selected) &&
                            TacticalRules.isWithinJoiningReach(selected, u)
                        }
                        if (hero != null) (hero to selected) else null
                    }
                } else null

                if (joinPair != null) {
                    val targetName = if (selected.uid == joinPair.first.uid) joinPair.second.template.name else joinPair.first.template.name
                    ActionDockButton(
                        title = "Join",
                        subtitle = targetName.take(12),
                        icon = Icons.Default.Check,
                        containerTop = ColorTokens.CyanSurface,
                        containerBottom = PanelIronBottom,
                        borderColor = TacticalCyan,
                        textColor = TacticalCyan,
                        enabled = enabled,
                        onClick = { onJoinSquad(joinPair.first.uid, joinPair.second.uid) },
                        testTag = "join_squad_button"
                    )
                }

                val canMove = enabled && !isEngaged && !selected.seededThisTurn && !selected.isCloaked && selected.moveCmLeft >= 0.25f
                ActionDockButton(
                    title = "Move",
                    subtitle = when {
                        selected.isCloaked -> "CLOAKED"
                        selected.seededThisTurn -> "SEEDED"
                        isEngaged -> "DUEL LOCK"
                        else -> "${"%.1f".format(selected.moveCmLeft)}cm"
                    },
                    icon = Icons.Default.OpenWith,
                    containerTop = if (moveModeActive && !isEngaged && !selected.seededThisTurn && !selected.isCloaked) ColorTokens.CyanSurface else PanelIronTop,
                    containerBottom = PanelIronBottom,
                    borderColor = if (isEngaged) CrimsonDeep else if (selected.seededThisTurn || selected.isCloaked) BorderSteel else if (moveModeActive) TacticalCyan else BorderSteel,
                    textColor = if (isEngaged) CrimsonSoft else if (selected.seededThisTurn || selected.isCloaked) TextMuted else if (moveModeActive) TacticalCyan else TextPrimary,
                    enabled = canMove,
                    onClick = onToggleMoveMode,
                    testTag = "move_mode_button"
                )

                val advanceSub = when {
                    selected.isCloaked -> "CLOAKED"
                    selected.seededThisTurn -> "SEEDED"
                    isEngaged -> "DUEL LOCK"
                    selected.hasAdvanced -> "DONE"
                    !selected.canAdvance -> "LOCKED"
                    selected.isBloodSlaughterer -> "AUTO +6\""
                    else -> "1D6 CM"
                }
                ActionDockButton(
                    title = "Advance",
                    subtitle = advanceSub,
                    icon = Icons.AutoMirrored.Filled.DirectionsRun,
                    containerTop = if (selected.hasAdvanced) EmeraldSurface else PanelIronTop,
                    containerBottom = PanelIronBottom,
                    borderColor = if (isEngaged) CrimsonDeep else if (selected.seededThisTurn || selected.isCloaked) BorderSteel else if (selected.hasAdvanced) EmeraldBorder else BorderSteel,
                    textColor = if (isEngaged) CrimsonSoft else if (selected.seededThisTurn || selected.isCloaked) TextMuted else if (selected.hasAdvanced) EmeraldBuff else TextPrimary,
                    enabled = enabled && !isEngaged && !selected.seededThisTurn && selected.canAdvance,
                    onClick = onAdvanceMove,
                    testTag = "advance_button"
                )

                val chargeSub = when {
                    selected.isCloaked -> "CLOAKED"
                    isEngaged -> "IN DUEL"
                    selected.hasAdvanced -> "NO ADV"
                    selected.hasCharged -> "CHARGED"
                    selected.hasFought -> "FOUGHT"
                    chargeModeActive -> "TAP FOE"
                    else -> "2D6"
                }
                ActionDockButton(
                    title = "Charge",
                    subtitle = chargeSub,
                    icon = Icons.Default.DoubleArrow,
                    containerTop = if (chargeModeActive && !isEngaged && !selected.isCloaked) CrimsonDeep else PanelIronTop,
                    containerBottom = PanelIronBottom,
                    borderColor = if (isEngaged) CrimsonDeep else if (selected.isCloaked) BorderSteel else if (chargeModeActive) WarmAmber else BorderSteel,
                    textColor = if (isEngaged) CrimsonSoft else if (selected.isCloaked) TextMuted else if (chargeModeActive) WarmAmber else TextPrimary,
                    enabled = enabled && !isEngaged && selected.canCharge,
                    onClick = onToggleChargeMode,
                    testTag = "charge_button"
                )
                }
            }
        }
        }

        // Row 2: Scrollable Combat Modes (when expanded) + Pinned Always-Visible End Turn
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (dockExpanded) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
            if (selected != null && selected.canFireAllRanged && selected.template.isRangedMain) {
                val mainReady = enabled && TacticalRules.canUseMode(selected, WeaponMode.MAIN, allUnits)
                val isMainOn = weaponMode == WeaponMode.MAIN
                val mainTitle = when {
                    selected.template.mainWeaponName.contains("Heavy Onslaught", ignoreCase = true) -> "H.Gatling"
                    selected.template.mainWeaponName.contains("Macro Plasma", ignoreCase = true) -> "Plasma"
                    selected.template.mainWeaponName.contains("Impaler", ignoreCase = true) -> "Harpoon"
                    else -> selected.template.mainWeaponName.take(9)
                }
                val mainSub = when {
                    selected.hasCharged -> "MELEE"
                    selected.hasAdvanced && !selected.template.mainWeaponAssault -> "NO ADV"
                    selected.hasFiredMain -> "SHOT"
                    else -> "SHOOT"
                }
                ActionDockButton(
                    title = mainTitle,
                    subtitle = mainSub,
                    icon = null,
                    containerTop = if (isMainOn) ColorTokens.CyanSurface else ColorTokens.PistolSurface,
                    containerBottom = PanelIronBottom,
                    borderColor = if (isMainOn) TacticalCyan else BorderSteel,
                    textColor = TextPrimary,
                    enabled = mainReady,
                    onClick = { onSelectWeaponMode(WeaponMode.MAIN) },
                    testTag = "monster_main_gun_button"
                )
            }

            if (selected != null && selected.template.hasPistol) {
                val pistolReady = enabled && TacticalRules.canUseMode(selected, WeaponMode.PISTOL, allUnits)
                val isOn = weaponMode == WeaponMode.PISTOL
                val pistolTitle = when {
                    selected.template.pistolWeaponName.contains("Onslaught", ignoreCase = true) -> "Onslaught"
                    selected.template.pistolWeaponName.contains("Multi-melta", ignoreCase = true) -> "M.Melta"
                    selected.template.pistolWeaponName.contains("Spine", ignoreCase = true) -> "Spines"
                    selected.template.pistolIsPistol -> "Pistol"
                    selected.template.pistolMelta > 0 -> "Melta"
                    else -> "Gun"
                }
                val pistolFired = if (selected.canFireAllRanged) selected.hasFiredPistol else selected.hasShot
                val pistolSubtitle = when {
                    !selected.template.pistolIsPistol && !selected.isMonsterOrVehicle && isEngaged -> "IN MELEE"
                    selected.hasAdvanced -> "NO ADV"
                    selected.hasCharged -> "MELEE"
                    selected.pistolCooldownLeft > 0 -> "CD ${selected.pistolCooldownLeft}"
                    pistolFired -> "SHOT"
                    selected.template.pistolMelta > 0 -> "MELTA ${selected.template.pistolMelta}"
                    else -> "SHOOT"
                }
                ActionDockButton(
                    title = pistolTitle,
                    subtitle = pistolSubtitle,
                    icon = null,
                    containerTop = if (isOn) ColorTokens.CyanSurface else ColorTokens.PistolSurface,
                    containerBottom = PanelIronBottom,
                    borderColor = if (isOn) TacticalCyan else BorderSteel,
                    textColor = TextPrimary,
                    enabled = pistolReady,
                    onClick = { onSelectWeaponMode(WeaponMode.PISTOL) },
                    testTag = "pistol_button"
                )
            }

            selected?.template?.auxRangedProfile?.takeIf { selected.template.hasAuxRanged }?.let { aux ->
                val auxReady = enabled && TacticalRules.canUseMode(selected, WeaponMode.AUX_RANGED, allUnits)
                val isAuxOn = weaponMode == WeaponMode.AUX_RANGED
                val auxTitle = when {
                    aux.name.contains("Icarus", ignoreCase = true) -> "Icarus"
                    aux.name.contains("Centurion", ignoreCase = true) -> "C.Bolters"
                    aux.name.contains("Melta", ignoreCase = true) -> "Meltagun"
                    aux.name.contains("Plasma", ignoreCase = true) -> "Plasmagun"
                    else -> "Gun 2"
                }
                val auxFired = if (selected.canFireAllRanged) selected.hasFiredAux else selected.hasShot
                val auxSubtitle = when {
                    isEngaged && !aux.pistol && !selected.isMonsterOrVehicle -> "IN MELEE"
                    selected.hasAdvanced && !aux.assault -> "NO ADV"
                    selected.hasCharged -> "MELEE"
                    auxFired -> "SHOT"
                    aux.melta > 0 -> "MELTA ${aux.melta}"
                    aux.antiFly in 2..6 -> "ANTI-FLY ${aux.antiFly}+"
                    aux.rapidFire > 0 -> "RF ${aux.rapidFire}"
                    else -> "SHOOT"
                }
                ActionDockButton(
                    title = auxTitle,
                    subtitle = auxSubtitle,
                    icon = null,
                    containerTop = if (isAuxOn) ColorTokens.CyanSurface else ColorTokens.PistolSurface,
                    containerBottom = PanelIronBottom,
                    borderColor = if (isAuxOn) TacticalCyan else BorderSteel,
                    textColor = TextPrimary,
                    enabled = auxReady,
                    onClick = { onSelectWeaponMode(WeaponMode.AUX_RANGED) },
                    testTag = "aux_ranged_button"
                )
            }

            selected?.template?.auxRangedProfile2?.let { aux2 ->
                val aux2Ready = enabled && TacticalRules.canUseMode(selected, WeaponMode.AUX_RANGED_2, allUnits)
                val isAux2On = weaponMode == WeaponMode.AUX_RANGED_2
                val aux2Title = when {
                    aux2.name.contains("Fragstorm", ignoreCase = true) -> "Fragstorm"
                    else -> aux2.name.take(9)
                }
                val aux2Fired = if (selected.canFireAllRanged) selected.hasFiredAux2 else selected.hasShot
                val aux2Sub = when {
                    isEngaged && !aux2.pistol && !selected.isMonsterOrVehicle -> "IN MELEE"
                    selected.hasAdvanced && !aux2.assault -> "NO ADV"
                    selected.hasCharged -> "MELEE"
                    aux2Fired -> "SHOT"
                    else -> "SHOOT"
                }
                ActionDockButton(
                    title = aux2Title,
                    subtitle = aux2Sub,
                    icon = null,
                    containerTop = if (isAux2On) ColorTokens.CyanSurface else ColorTokens.PistolSurface,
                    containerBottom = PanelIronBottom,
                    borderColor = if (isAux2On) TacticalCyan else BorderSteel,
                    textColor = TextPrimary,
                    enabled = aux2Ready,
                    onClick = { onSelectWeaponMode(WeaponMode.AUX_RANGED_2) },
                    testTag = "aux_ranged_2_button"
                )
            }

            if (selected != null && selected.canFireAllRanged && selected.template.isRangedMain && selected.template.meleeAttacks > 0) {
                val meleeReady = enabled && TacticalRules.canUseMode(selected, WeaponMode.MELEE, allUnits)
                val isMeleeOn = weaponMode == WeaponMode.MELEE
                val meleeTitle = when {
                    selected.template.meleeWeaponName.contains("Fist", ignoreCase = true) -> "Fist"
                    selected.template.meleeWeaponName.contains("Slaughter", ignoreCase = true) -> "Slaughter"
                    else -> "Melee"
                }
                val meleeSub = when {
                    selected.hasFought -> "FOUGHT"
                    selected.hasAdvanced -> "NO ADV"
                    else -> "MELEE"
                }
                ActionDockButton(
                    title = meleeTitle,
                    subtitle = meleeSub,
                    icon = null,
                    containerTop = if (isMeleeOn) ColorTokens.CyanSurface else PanelIronTop,
                    containerBottom = PanelIronBottom,
                    borderColor = if (isMeleeOn) TacticalCyan else BorderSteel,
                    textColor = if (isMeleeOn) TacticalCyan else TextPrimary,
                    enabled = meleeReady,
                    onClick = { onSelectWeaponMode(WeaponMode.MELEE) },
                    testTag = "monster_melee_button"
                )
            }

            if (selected != null && selected.hasDualMelee) {
                val activeSlotName = when {
                    selected.isInnerCircleCompanion && selected.chaosLordMeleeChoice == 0 -> "STRIKE"
                    selected.isInnerCircleCompanion && selected.chaosLordMeleeChoice == 1 -> "SWEEP"
                    selected.chaosLordMeleeChoice == 1 -> selected.template.auxMeleeProfile?.name ?: "Power fist"
                    else -> selected.template.meleeWeaponName
                }
                ActionDockButton(
                    title = "Melee",
                    subtitle = "${selected.chaosLordMeleeChoice + 1}/2 ${activeSlotName.take(8).uppercase()}",
                    icon = null,
                    containerTop = ColorTokens.CyanSurface,
                    containerBottom = PanelIronBottom,
                    borderColor = ImperialGold,
                    textColor = ImperialGold,
                    enabled = enabled && !selected.hasFought,
                    onClick = onSwitchChaosLordMelee,
                    testTag = "switch_melee_button"
                )
            }

            if (selected != null && selected.hasExtraMelee) {
                val mainSelected = weaponMode == WeaponMode.MAIN && !selected.hasFought
                ActionDockButton(
                    title = "Melee",
                    subtitle = if (selected.hasFought) "FOUGHT" else selected.template.meleeWeaponName.take(8).uppercase(),
                    icon = null,
                    containerTop = if (mainSelected) ColorTokens.CyanSurface else PanelIronTop,
                    containerBottom = PanelIronBottom,
                    borderColor = if (mainSelected) TacticalCyan else BorderSteel,
                    textColor = if (mainSelected) TacticalCyan else TextPrimary,
                    enabled = enabled && !selected.hasFought,
                    onClick = { onSelectWeaponMode(WeaponMode.MAIN) },
                    testTag = "main_melee_button"
                )

                val extraReady = enabled && TacticalRules.canUseMode(selected, WeaponMode.EXTRA_MELEE, allUnits)
                val isExtraOn = weaponMode == WeaponMode.EXTRA_MELEE
                val extraSub = when {
                    selected.hasUsedExtraMelee -> "USED"
                    selected.hasFought -> "LOCKED"
                    selected.hasAdvanced -> "NO ADV"
                    !selected.hasMultiProfileExtraMelee -> (selected.activeExtraMeleeProfile()?.name ?: "EXTRA").take(10).uppercase()
                    selected.powerSwordProfile == com.example.model.PowerSwordProfile.STRIKE -> "STRIKE"
                    else -> "SWEEP"
                }
                ActionDockButton(
                    title = "Extra",
                    subtitle = extraSub,
                    icon = null,
                    containerTop = if (isExtraOn) ColorTokens.CyanSurface else ColorTokens.SkillSurface,
                    containerBottom = PanelIronBottom,
                    borderColor = when {
                        isExtraOn -> TacticalCyan
                        extraReady -> ImperialGold
                        else -> CrimsonDeep
                    },
                    textColor = when {
                        isExtraOn -> TacticalCyan
                        extraReady -> ImperialGold
                        else -> CrimsonSoft
                    },
                    enabled = extraReady,
                    onClick = { onSelectWeaponMode(WeaponMode.EXTRA_MELEE) },
                    testTag = "extra_melee_button"
                )

                if (selected.hasMultiProfileExtraMelee) {
                    val profLabel = if (selected.powerSwordProfile == com.example.model.PowerSwordProfile.STRIKE) "STRIKE" else "SWEEP"
                    val canSwitchProf = enabled && !selected.hasFought && !selected.hasUsedExtraMelee
                    ActionDockButton(
                        title = "P.Sword",
                        subtitle = profLabel,
                        icon = null,
                        containerTop = if (canSwitchProf) ColorTokens.SkillSurface else PanelIronTop,
                        containerBottom = PanelIronBottom,
                        borderColor = if (canSwitchProf) WarmAmber else BorderSteel,
                        textColor = if (canSwitchProf) WarmAmber else TextMuted,
                        enabled = canSwitchProf,
                        onClick = onSwitchPowerSwordProfile,
                        testTag = "power_sword_profile_button"
                    )
                }
            }

            if (selected != null && selected.template.archetype == UnitArchetype.VON_RYANS_LEAPER) {
                val hasAdjEnemy = allUnits.any {
                    it.isAlive && !it.isCloaked && selected.isEnemyOf(it) &&
                        TacticalRules.isWithinMeleeReach(selected, it)
                }
                ActionDockButton(
                    title = "Fight 1st",
                    subtitle = when {
                        selected.hasFought -> "FOUGHT"
                        !hasAdjEnemy -> "NO FOE"
                        else -> "FIRST"
                    },
                    icon = null,
                    containerTop = CrimsonDeep,
                    containerBottom = PanelIronBottom,
                    borderColor = ImperialGold,
                    textColor = WarmAmber,
                    enabled = enabled && !selected.hasFought && hasAdjEnemy,
                    onClick = onFightFirst,
                    testTag = "fight_first_button"
                )
            }

            if (selected != null &&
                selected.template.archetype != UnitArchetype.BRUTALIS_DREADNOUGHT &&
                selected.template.archetype != UnitArchetype.CHAOS_SPAWN &&
                selected.template.archetype != UnitArchetype.POSSESSED &&
                selected.template.archetype != UnitArchetype.POSSESSED_CHAMPION &&
                selected.template.archetype != UnitArchetype.TRAITOR_GUARDSMAN &&
                selected.template.archetype != UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR &&
                selected.template.archetype != UnitArchetype.BLADEGUARD &&
                selected.template.archetype != UnitArchetype.MALUM_CAEDO &&
                selected.template.archetype != UnitArchetype.TITUS_BLACKSHIELD &&
                selected.template.archetype != UnitArchetype.DEATHWATCH_BLACKSHIELD &&
                selected.template.archetype != UnitArchetype.INNER_CIRCLE_COMPANION &&
                selected.template.archetype != UnitArchetype.PLAGUEBEARER &&
                selected.template.archetype != UnitArchetype.CHAOS_BIKER &&
                selected.template.archetype != UnitArchetype.BLOOD_SLAUGHTERER
            ) {
                val isTerminator = selected.template.archetype == UnitArchetype.TERMINATOR || selected.template.archetype == UnitArchetype.CHAOS_TERMINATOR
                val isBiovore = selected.template.archetype == UnitArchetype.BIOVORE
                val isSporeMine = selected.template.archetype == UnitArchetype.SPORE_MINE
                val isLeaper = selected.template.archetype == UnitArchetype.VON_RYANS_LEAPER
                val isAssaultMarine = selected.template.archetype == UnitArchetype.ASSAULT_MARINE
                val isBladeguard = selected.template.archetype == UnitArchetype.BLADEGUARD
                val isLegionary = selected.template.archetype == UnitArchetype.LEGIONARY
                val isChaosLord = selected.template.archetype == UnitArchetype.CHAOS_LORD
                val isDreadnought = selected.template.archetype == UnitArchetype.DREADNOUGHT
                val isCenturion = selected.template.archetype == UnitArchetype.DEVASTATOR_CENTURION
                val isHonourHero = selected.hasHonourOfUltramar
                val isMeleeSkill = TacticalRules.modeUsesMelee(selected, WeaponMode.SKILL)
                val isUtilitySkill = isTerminator || isBiovore || isSporeMine || selected.template.archetype == UnitArchetype.HORMAGAUNT || isLeaper || isAssaultMarine || isBladeguard || isLegionary || isChaosLord || isHonourHero || isDreadnought || isCenturion
                val skillReady = enabled && TacticalRules.canUseMode(selected, WeaponMode.SKILL, allUnits)
                val isSkillOn = weaponMode == WeaponMode.SKILL
                val isBuffActive = selected.isCloaked || selected.meleeChargeBuffActive || selected.bladeguardRerollBuffActive || selected.legionaryWoundRerollBuffActive || selected.chaosLordGloryBuffActive || selected.centurionRerollHit1sActive || isHonourHero || isDreadnought
                val skillSubtitle = when {
                    isDreadnought -> "AUTO -1W"
                    isHonourHero -> "AUTO 2+"
                    isChaosLord && selected.chaosLordGloryBuffActive -> "GLORY +1"
                    isBuffActive -> "ACTIVE 1T"
                    selected.skillCooldownLeft > 0 -> "CD ${selected.skillCooldownLeft}"
                    isChaosLord -> "+1 A/S/AP/D"
                    isCenturion && selected.hasCharged -> "MELEE"
                    isCenturion && isEngaged -> "IN MELEE"
                    isCenturion -> "RR HIT 1s"
                    isBiovore && selected.hasShot -> "SEEDED"
                    isBiovore && isEngaged -> "IN MELEE"
                    isBiovore && selected.hasAdvanced -> "NO ADV"
                    isBiovore -> "SEED MINE"
                    isSporeMine -> "DETONATE"
                    isAssaultMarine && selected.hasFought -> "FOUGHT"
                    isAssaultMarine && selected.hasAdvanced -> "NO ADV"
                    isAssaultMarine && (!selected.hasCharged || !isEngaged) -> "NEED CHG"
                    isAssaultMarine -> "+1S +1AP"
                    isBladeguard -> "REROLL 1s"
                    isLegionary -> "REROLL W1"
                    isLeaper && isEngaged -> "IN MELEE"
                    isLeaper && selected.hasFought -> "FOUGHT"
                    selected.hasCharged && !isMeleeSkill -> "MELEE"
                    isEngaged && !isMeleeSkill && (isTerminator || !selected.template.mainWeaponPistol) -> "IN MELEE"
                    selected.hasAdvanced && !selected.template.mainWeaponAssault && !isUtilitySkill && !isMeleeSkill -> "NO ADV"
                    selected.hasAdvanced && (isTerminator || isMeleeSkill) -> "NO ADV"
                    isTerminator -> "DEEP STRIKE"
                    isLeaper -> "CLOAK 1T"
                    !skillReady && !isUtilitySkill -> if (isMeleeSkill) "FOUGHT" else "SHOT"
                    else -> "READY"
                }
                val leaperLockedInMelee = isLeaper && isEngaged && !selected.isCloaked
                ActionDockButton(
                    title = when {
                        isDreadnought -> "Duty"
                        isCenturion -> "Targeting"
                        isHonourHero -> "Honour"
                        isChaosLord -> "Glory"
                        isTerminator -> "Teleport"
                        isBiovore -> "Seed Mine"
                        isSporeMine -> "Detonate"
                        else -> "Skill"
                    },
                    subtitle = skillSubtitle,
                    icon = null,
                    containerTop = if (isSkillOn || isBuffActive) ColorTokens.CyanSurface else ColorTokens.SkillSurface,
                    containerBottom = PanelIronBottom,
                    borderColor = when {
                        leaperLockedInMelee -> CrimsonDeep
                        isHonourHero || (isChaosLord && selected.chaosLordGloryBuffActive) -> ImperialGold
                        isSkillOn || isBuffActive -> TacticalCyan
                        else -> ColorTokens.SkillBorder
                    },
                    textColor = when {
                        leaperLockedInMelee -> CrimsonSoft
                        isHonourHero || (isChaosLord && selected.chaosLordGloryBuffActive) -> ImperialGold
                        isBuffActive -> TacticalCyan
                        else -> WarmAmber
                    },
                    enabled = !leaperLockedInMelee,
                    onClick = {
                        if (isHonourHero || isDreadnought) {
                            onSelectWeaponMode(WeaponMode.SKILL)
                            onInspectSkill(selected.template)
                        } else if (skillReady) {
                            onSelectWeaponMode(WeaponMode.SKILL)
                        } else {
                            onInspectSkill(selected.template)
                        }
                    },
                    onLongClick = {
                        onInspectSkill(selected.template)
                    },
                    testTag = "skill_button"
                )
            }

            if (selected != null && selected.template.hasAnySuperchargeWeapon) {
                val scOn = selected.superchargeEnabled
                val scReady = enabled && !selected.hasShot && !selected.hasCharged
                ActionDockButton(
                    title = "Supercharge",
                    subtitle = if (scOn) "ON • HAZ" else "OFF",
                    icon = Icons.Default.Bolt,
                    containerTop = if (scOn) Color(0xFF4A1A08) else ColorTokens.PistolSurface,
                    containerBottom = PanelIronBottom,
                    borderColor = if (scOn) WarmAmber else BorderSteel,
                    textColor = if (scOn) WarmAmber else TextPrimary,
                    enabled = scReady,
                    onClick = onToggleSupercharge,
                    testTag = "supercharge_button"
                )
            }

            if (selected != null && selected.template.archetype == UnitArchetype.SPORE_MINE) {
                ActionDockButton(
                    title = "Smart AI",
                    subtitle = if (selected.seededThisTurn) "CHARGE AI" else "CUNNING",
                    icon = Icons.Default.Psychology,
                    containerTop = ColorTokens.CyanSurface,
                    containerBottom = PanelIronBottom,
                    borderColor = TacticalCyan,
                    textColor = TacticalCyan,
                    enabled = enabled && selected.isAlive,
                    onClick = { onExecuteSporeMineAi(selected.uid) },
                    testTag = "spore_mine_ai_button"
                )
            }

            if (attachedPartner != null) {
                if (attachedPartner.hasHonourOfUltramar) {
                    ActionDockButton(
                        title = "Honour",
                        subtitle = "AUTO 2+",
                        icon = null,
                        containerTop = ColorTokens.SkillSurface,
                        containerBottom = PanelIronBottom,
                        borderColor = ImperialGold,
                        textColor = ImperialGold,
                        enabled = true,
                        onClick = { onInspectSkill(attachedPartner.template) },
                        onLongClick = { onInspectSkill(attachedPartner.template) },
                        testTag = "leader_skill_button"
                    )
                } else if (attachedPartner.isTitusBlackshield) {
                    val slayerStacks = TacticalRules.titusMeleeAttackStackBonus(attachedPartner, allUnits)
                    ActionDockButton(
                        title = "Slayer",
                        subtitle = "+${slayerStacks}A • BANE",
                        icon = null,
                        containerTop = if (attachedPartner.titusXenosBaneActive) ColorTokens.CyanSurface else ColorTokens.SkillSurface,
                        containerBottom = PanelIronBottom,
                        borderColor = ImperialGold,
                        textColor = ImperialGold,
                        enabled = true,
                        onClick = { onInspectSkill(attachedPartner.template) },
                        onLongClick = { onInspectSkill(attachedPartner.template) },
                        testTag = "leader_skill_button"
                    )
                } else if (attachedPartner.isPossessedChampion) {
                    ActionDockButton(
                        title = "Pact+",
                        subtitle = if (attachedPartner.darkPactApBuffActive) "AP-1 ON" else "1x RR -1AP",
                        icon = null,
                        containerTop = if (attachedPartner.darkPactApBuffActive) ColorTokens.CyanSurface else ColorTokens.SkillSurface,
                        containerBottom = PanelIronBottom,
                        borderColor = ImperialGold,
                        textColor = ImperialGold,
                        enabled = true,
                        onClick = { onInspectSkill(attachedPartner.template) },
                        onLongClick = { onInspectSkill(attachedPartner.template) },
                        testTag = "leader_skill_button"
                    )
                } else if (attachedPartner.hasExtraMelee) {
                    ActionDockButton(
                        title = "P.Sword",
                        subtitle = "EXTRA ATK",
                        icon = null,
                        containerTop = ColorTokens.SkillSurface,
                        containerBottom = PanelIronBottom,
                        borderColor = ImperialGold,
                        textColor = ImperialGold,
                        enabled = true,
                        onClick = { onInspectSkill(attachedPartner.template) },
                        onLongClick = { onInspectSkill(attachedPartner.template) },
                        testTag = "leader_skill_button"
                    )
                } else if (attachedPartner.isChaosLord) {
                    val partnerGloryReady = enabled &&
                        attachedPartner.skillCooldownLeft == 0 &&
                        !TacticalRules.effectiveChaosLordGloryBuff(attachedPartner, allUnits)
                    val partnerGloryOn = TacticalRules.effectiveChaosLordGloryBuff(attachedPartner, allUnits)
                    ActionDockButton(
                        title = "Glory",
                        subtitle = when {
                            partnerGloryOn -> "GLORY +1"
                            attachedPartner.skillCooldownLeft > 0 -> "CD ${attachedPartner.skillCooldownLeft}"
                            else -> "READY"
                        },
                        icon = null,
                        containerTop = if (partnerGloryOn) ColorTokens.CyanSurface else ColorTokens.SkillSurface,
                        containerBottom = PanelIronBottom,
                        borderColor = if (partnerGloryOn || partnerGloryReady) ImperialGold else TacticalCyan,
                        textColor = if (partnerGloryOn || partnerGloryReady) ImperialGold else TacticalCyan,
                        enabled = true,
                        onClick = {
                            if (partnerGloryReady) onActivatePartnerSkill() else onInspectSkill(attachedPartner.template)
                        },
                        onLongClick = { onInspectSkill(attachedPartner.template) },
                        testTag = "leader_skill_button"
                    )
                } else if (attachedPartner.template.archetype != UnitArchetype.BRUTALIS_DREADNOUGHT &&
                    attachedPartner.template.archetype != UnitArchetype.CHAOS_SPAWN &&
                    attachedPartner.template.archetype != UnitArchetype.DEATH_COMPANY_ASSAULT_INTERCESSOR &&
                    attachedPartner.template.archetype != UnitArchetype.TITUS_BLACKSHIELD &&
                    attachedPartner.template.archetype != UnitArchetype.DEATHWATCH_BLACKSHIELD &&
                    attachedPartner.template.archetype != UnitArchetype.INNER_CIRCLE_COMPANION &&
                    attachedPartner.template.archetype != UnitArchetype.BLADEGUARD &&
                    attachedPartner.template.archetype != UnitArchetype.POSSESSED_CHAMPION
                ) {
                    val partnerSkillReady = enabled &&
                        TacticalRules.activateSelfSkillIfApplicable(attachedPartner, allUnits) != null
                    val partnerSkillOn = (attachedPartner.template.archetype == UnitArchetype.ASSAULT_MARINE && TacticalRules.effectiveMeleeChargeBuff(attachedPartner, allUnits)) ||
                        (attachedPartner.template.archetype == UnitArchetype.LEGIONARY && TacticalRules.effectiveLegionaryWoundReroll(attachedPartner, allUnits))
                    ActionDockButton(
                        title = attachedPartner.template.skillName.take(8),
                        subtitle = when {
                            partnerSkillOn -> "ACTIVE 1T"
                            partnerSkillReady -> "READY"
                            attachedPartner.skillCooldownLeft > 0 -> "CD ${attachedPartner.skillCooldownLeft}"
                            else -> "SQUAD SKILL"
                        },
                        icon = null,
                        containerTop = if (partnerSkillOn) ColorTokens.CyanSurface else ColorTokens.SkillSurface,
                        containerBottom = PanelIronBottom,
                        borderColor = if (partnerSkillOn || partnerSkillReady) ImperialGold else TacticalCyan,
                        textColor = if (partnerSkillOn || partnerSkillReady) ImperialGold else TacticalCyan,
                        enabled = true,
                        onClick = {
                            if (partnerSkillReady) onActivatePartnerSkill() else onInspectSkill(attachedPartner.template)
                        },
                        onLongClick = { onInspectSkill(attachedPartner.template) },
                        testTag = "bodyguard_skill_button"
                    )
                }
            }
            }
            }

            ActionDockButton(
                title = "End",
                subtitle = if (isCoopMode) "NEXT TURN" else "AI Next",
                icon = null,
                containerTop = CrimsonDeep,
                containerBottom = CrimsonSurface,
                borderColor = ImperialGold,
                textColor = TextPrimary,
                enabled = isPlayerTurn,
                onClick = onEndTurn,
                testTag = "end_turn_button"
            )
        }
    }
}

@Composable
private fun ActionDockButton(
    title: String,
    subtitle: String,
    icon: ImageVector?,
    containerTop: Color,
    containerBottom: Color,
    borderColor: Color,
    textColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    testTag: String
) {
    val shape = remember { CutCornerShape(6.dp) }
    val bgBrush = remember(containerTop, containerBottom, enabled) {
        if (enabled) {
            Brush.verticalGradient(listOf(containerTop, containerBottom))
        } else {
            Brush.verticalGradient(listOf(containerTop.copy(alpha = 0.35f), containerBottom.copy(alpha = 0.35f)))
        }
    }
    Column(
        modifier = Modifier
            .height(48.dp)
            .widthIn(min = 54.dp)
            .clip(shape)
            .background(bgBrush)
            .border(1.2.dp, if (enabled) borderColor else borderColor.copy(alpha = 0.3f), shape)
            .pointerInput(enabled, onLongClick) {
                detectTapGestures(
                    onTap = { if (enabled) onClick() },
                    onLongPress = { onLongClick?.invoke() }
                )
            }
            .padding(horizontal = 9.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = title,
                    tint = if (enabled) textColor else textColor.copy(alpha = 0.38f),
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) textColor else textColor.copy(alpha = 0.38f),
                maxLines = 1,
                softWrap = false
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) TextMuted else TextMuted.copy(alpha = 0.38f),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun TurnSplashCard(splash: TurnSplashData, onClick: () -> Unit) {
    val pal = factionPalette(splash.activeFaction)
    GrimdarkBevelPanel(
        cut = 9.dp,
        borderColor = pal.trimBorder,
        topColor = pal.panelTop,
        bottomColor = pal.panelBottom,
        accentBarColor = pal.primaryAccent,
        onClick = onClick,
        modifier = Modifier.widthIn(max = 285.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (splash.round <= 0) {
                    "DEPLOYMENT PHASE • ${splash.activeFaction.badgeTag}"
                } else {
                    "ROUND ${splash.round} • ${splash.activeFaction.badgeTag}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = pal.trimBorder
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = splash.commanderLabel.ifEmpty {
                    if (splash.isPlayerTurn) "COMMANDER TURN" else "${splash.activeFaction.displayName.uppercase()} ACTIVATION"
                },
                style = MaterialTheme.typography.titleMedium,
                color = pal.headerText
            )
            HorizontalDivider(color = DividerIron, modifier = Modifier.padding(vertical = 6.dp))
            val pShort = when (splash.playerFaction) {
                Faction.MARINES -> "MARINES"
                Faction.BLACK_LEGION -> "LEGION"
                Faction.XENOS -> "TYRANIDS"
            }
            val eShort = when (splash.enemyFaction) {
                Faction.MARINES -> "MARINES"
                Faction.BLACK_LEGION -> "LEGION"
                Faction.XENOS -> "TYRANIDS"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SplashStatBox(pShort, "${splash.playerModelsAlive}", factionPalette(splash.playerFaction).headerText, Modifier.weight(1f))
                SplashStatBox(eShort, "${splash.enemyModelsAlive}", factionPalette(splash.enemyFaction).headerText, Modifier.weight(1f))
                SplashStatBox("KILLS", "${splash.playerKills}", EmeraldBuff, Modifier.weight(1f))
                SplashStatBox("LOSS", "${splash.playerLosses}", CrimsonSoft, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SplashStatBox(label: String, value: String, valueColor: Color, modifier: Modifier) {
    val shape = remember { CutCornerShape(4.dp) }
    Column(
        modifier = modifier
            .clip(shape)
            .background(InputDark)
            .border(1.dp, DividerIron, shape)
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(value, style = MaterialTheme.typography.titleSmall, color = valueColor)
    }
}

@Composable
private fun BattleSummaryDialog(
    summary: BattleSummary,
    onReturnToSetup: () -> Unit
) {
    val pal = factionPalette(summary.winner)
    Dialog(onDismissRequest = {}) {
        GrimdarkBevelPanel(
            cut = 11.dp,
            borderColor = pal.trimBorder,
            topColor = pal.panelTop,
            bottomColor = VoidObsidian,
            accentBarColor = pal.primaryAccent,
            modifier = Modifier.widthIn(max = 350.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (summary.playerWon) "VICTORY IN THE CRIMSON SECTOR" else "SECTOR FALLEN",
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (summary.playerWon) pal.headerText else CrimsonSoft,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${summary.winnerLabel.ifBlank { summary.winner.displayName }} prevailed in ${summary.rounds} rounds.\n" +
                        "Enemy Squads Eliminated: ${summary.playerKills}\n" +
                        "Squads Lost: ${summary.enemyKills}\n" +
                        "Total Damage Dealt: ${summary.totalDamageDealt}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onReturnToSetup,
                    shape = grimdarkBevelShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = pal.buttonSurface, contentColor = pal.headerText),
                    border = BorderStroke(1.2.dp, pal.trimBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("return_to_setup_button")
                ) {
                    Text("RETURN TO COMMAND DECK")
                }
            }
        }
    }
}

@Composable
private fun SkillInfoDialog(
    template: UnitTemplate,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelIronTop,
        titleContentColor = TextPrimary,
        textContentColor = TextMuted,
        title = {
            Column {
                Text(
                    text = template.skillName.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmAmber
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (template.skillCooldown == 0) {
                        "${template.name} • Auto / Always Active"
                    } else {
                        "${template.name} • Cooldown: ${template.skillCooldown} Turns"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalCyan
                )
            }
        },
        text = {
            Column {
                HorizontalDivider(color = DividerIron, modifier = Modifier.padding(vertical = 4.dp))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = template.skillDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = grimdarkBevelShape(6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ColorTokens.CyanSurface, contentColor = TextPrimary),
                border = BorderStroke(1.dp, TacticalCyan),
                modifier = Modifier.testTag("close_skill_info_button")
            ) {
                Text("CLOSE")
            }
        }
    )
}

@Composable
private fun DeploymentPhaseBanner(
    turnPlayerName: String,
    teamIndex: Int,
    isLocalTurn: Boolean,
    remainingReserves: Int,
    modifier: Modifier = Modifier
) {
    val teamAccent = if (teamIndex == 0) TacticalCyan else CrimsonSoft
    val zoneLabel = if (teamIndex == 0) {
        "TEAM 1 • WEST ${MapGenerator.DEPLOY_COLS}-TILE"
    } else {
        "TEAM 2 • EAST ${MapGenerator.DEPLOY_COLS}-TILE"
    }
    GrimdarkBevelPanel(
        cut = 6.dp,
        borderColor = if (isLocalTurn) ImperialGold else teamAccent,
        topColor = PanelIronTop,
        bottomColor = VoidObsidian,
        accentBarColor = teamAccent,
        showRivets = false,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "DEPLOY • $zoneLabel",
                style = MaterialTheme.typography.labelSmall,
                color = teamAccent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "•",
                style = MaterialTheme.typography.labelSmall,
                color = DividerIron
            )
            Text(
                text = if (isLocalTurn) {
                    "YOUR TURN (${turnPlayerName.uppercase()}) — TAP HIGHLIGHTED BORDER TO PLACE ($remainingReserves LEFT)"
                } else {
                    "WAITING FOR ${turnPlayerName.uppercase()} TO DEPLOY ($remainingReserves LEFT)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isLocalTurn) ImperialGold else TextMuted,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeploymentTrayBar(
    state: BattleUiState,
    onSelectReserveUnit: (String) -> Unit
) {
    val activeOwnerId = state.deploymentTurnPlayerId
    val isLocalTurn = state.isPlayerTurn
    val trayUnits = remember(state.reserveUnits, activeOwnerId, state.localControlledPlayerId, isLocalTurn) {
        if (isLocalTurn && activeOwnerId != null) {
            state.reserveUnits.filter { it.ownerPlayerId == activeOwnerId }
        } else {
            val localId = state.localControlledPlayerId
            val mine = if (localId != null) state.reserveUnits.filter { it.ownerPlayerId == localId } else emptyList()
            mine.ifEmpty { state.reserveUnits.filter { it.ownerPlayerId == activeOwnerId } }
        }
    }
    val teamAccent = if (state.deploymentTeamIndex == 0) TacticalCyan else CrimsonSoft

    GrimdarkBevelPanel(
        cut = 8.dp,
        borderColor = if (isLocalTurn) ImperialGold else BorderSteel,
        topColor = PanelIronTop,
        bottomColor = VoidObsidian,
        accentBarColor = teamAccent,
        showRivets = false,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("deployment_tray_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isLocalTurn) {
                        "RESERVE TRAY — SELECT SQUAD & TAP ${if (state.deploymentTeamIndex == 0) "WEST" else "EAST"} ${MapGenerator.DEPLOY_COLS}-TILE BORDER"
                    } else {
                        "RESERVE TRAY — ${state.deploymentTurnPlayerName.uppercase()} IS DEPLOYING..."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLocalTurn) ImperialGold else TextMuted,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${state.reserveUnits.size} UNPLACED",
                    style = MaterialTheme.typography.labelSmall,
                    color = teamAccent,
                    fontWeight = FontWeight.Bold
                )
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(trayUnits, key = { it.uid }) { unit ->
                    val isSelected = unit.uid == state.selectedReserveUnitUid && isLocalTurn
                    val pal = factionPalette(unit.faction)
                    Column(
                        modifier = Modifier
                            .widthIn(min = 148.dp, max = 188.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = if (isSelected) {
                                        listOf(pal.panelTop, PanelIronBottom)
                                    } else {
                                        listOf(InputDark, VoidObsidian)
                                    }
                                )
                            )
                            .border(
                                width = if (isSelected) 1.8.dp else 1.dp,
                                color = if (isSelected) ImperialGold else pal.trimBorder.copy(alpha = 0.6f),
                                shape = CutCornerShape(6.dp)
                            )
                            .clickable(enabled = isLocalTurn) { onSelectReserveUnit(unit.uid) }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("reserve_card_${unit.uid}"),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = unit.template.name.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) ImperialGold else pal.headerText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${unit.template.points}PT",
                                style = MaterialTheme.typography.labelSmall,
                                color = ImperialGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${unit.template.squadSize}x ${unit.template.woundsPerModel}W • M${unit.template.moveCm} • RNG ${unit.template.range}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isSelected) "READY TO PLACE" else unit.ownerPlayerName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) EmeraldBuff else teamAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                }
            }
        }
    }
}
}
