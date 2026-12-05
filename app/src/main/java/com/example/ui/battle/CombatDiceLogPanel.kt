package com.example.ui.battle

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.R
import com.example.model.CombatLogEntry
import com.example.model.DiceStepDetail
import com.example.model.Faction
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.CardSlate
import com.example.ui.theme.ColorTokens
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.DividerIron
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBuff
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.GrimdarkBevelPanel
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.InputDark
import com.example.ui.theme.PanelIronBottom
import com.example.ui.theme.PanelIronTop
import com.example.ui.theme.RowSlate
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TarnishedBrass
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.factionPalette

@Composable
fun CombatDiceLogPanel(
    logs: List<CombatLogEntry>,
    activeFaction: Faction,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    maxBodyHeight: Dp = 180.dp,
    modifier: Modifier = Modifier
) {
    val pal = factionPalette(activeFaction)
    val listState = rememberLazyListState()
    val latestId = logs.firstOrNull()?.id

    LaunchedEffect(latestId, expanded) {
        if (expanded && logs.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    GrimdarkBevelPanel(
        cut = 5.dp,
        borderColor = if (logs.isNotEmpty()) ImperialGold.copy(alpha = 0.80f) else pal.trimMuted,
        topColor = PanelIronTop.copy(alpha = 0.86f),
        bottomColor = PanelIronBottom.copy(alpha = 0.86f),
        accentBarColor = ImperialGold,
        showRivets = false,
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 28.dp)
                    .clickable(onClick = onToggleExpanded)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
                    .testTag("dice_log_toggle_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Casino,
                        contentDescription = stringResource(R.string.dice_log_title),
                        tint = ImperialGold,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${stringResource(R.string.dice_log_title)} (${logs.size})",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = ImperialGold,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (!expanded && logs.isNotEmpty()) {
                        val latest = logs.first()
                        Text(
                            text = "• ${latest.resultSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = if (latest.isSuccess) EmeraldBuff else TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) {
                        stringResource(R.string.dice_log_collapse)
                    } else {
                        stringResource(R.string.dice_log_expand)
                    },
                    tint = WarmAmber,
                    modifier = Modifier.size(15.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = DividerIron)
                    if (logs.isEmpty()) {
                        Text(
                            text = stringResource(R.string.dice_log_empty),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = TextMuted,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp, max = maxBodyHeight)
                                .testTag("dice_log_list")
                        ) {
                            items(
                                items = logs,
                                key = { it.id }
                            ) { entry ->
                                CombatDiceLogEntryCard(entry = entry)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CombatDiceLogEntryCard(entry: CombatLogEntry) {
    val entryPal = factionPalette(entry.faction)
    val cardShape = remember { CutCornerShape(5.dp) }
    val borderCol = when {
        entry.isCounterOrFightFirst -> WarmAmber.copy(alpha = 0.7f)
        else -> entryPal.trimMuted.copy(alpha = 0.75f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(CardSlate.copy(alpha = 0.88f))
            .border(0.8.dp, borderCol, cardShape)
            .padding(horizontal = 5.dp, vertical = 4.dp)
            .testTag("dice_log_entry_${entry.id}"),
        verticalArrangement = Arrangement.spacedBy(2.5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(2.dp))
                        .background(entryPal.buttonSurface)
                        .border(0.6.dp, entryPal.trimMuted, CutCornerShape(2.dp))
                        .padding(horizontal = 3.dp, vertical = 0.5.dp)
                ) {
                    Text(
                        text = "R${entry.round}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 7.5.sp,
                        color = entryPal.headerText,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(3.dp))
            Box(
                modifier = Modifier
                    .clip(CutCornerShape(2.dp))
                    .background(if (entry.isSuccess) EmeraldSurface else CrimsonSurface)
                    .border(
                        0.6.dp,
                        if (entry.isSuccess) EmeraldBorder else CrimsonBright.copy(alpha = 0.7f),
                        CutCornerShape(2.dp)
                    )
                    .padding(horizontal = 4.dp, vertical = 0.5.dp)
            ) {
                Text(
                    text = entry.resultSummary,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 7.5.sp,
                    color = if (entry.isSuccess) EmeraldBuff else CrimsonSoft,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Text(
            text = entry.subtitle,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 8.sp,
            color = if (entry.isCounterOrFightFirst) WarmAmber else TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        entry.steps.forEach { step ->
            DiceStepDetailBlock(step = step, entryId = entry.id)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiceStepDetailBlock(
    step: DiceStepDetail,
    entryId: Long = 0L
) {
    var rollTrigger by remember { mutableIntStateOf(0) }
    val blockShape = remember { CutCornerShape(3.dp) }
    val isSaveOrFnp = step.phaseName == "SAVE" || step.phaseName == "FNP"
    val phaseColor = when (step.phaseName) {
        "HIT" -> TacticalCyan
        "WOUND" -> WarmAmber
        "SAVE" -> Color.White
        "FNP" -> Color.White
        "DARK PACT", "CHARGE" -> CrimsonSoft
        else -> EmeraldBuff
    }
    val shortTarget = when (step.phaseName) {
        "HIT", "WOUND", "FNP", "CHARGE", "DARK PACT" -> "${step.targetNeeded}+"
        "SAVE" -> if (step.targetNeeded > 6) "7+" else "${step.targetNeeded}+"
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(blockShape)
            .background(RowSlate)
            .border(0.6.dp, DividerIron, blockShape)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = step.phaseName,
                    fontFamily = if (isSaveOrFnp) JetBrainsMonoFontFamily else null,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 8.sp,
                    color = phaseColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                if (shortTarget != null) {
                    Text(
                        text = shortTarget,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 7.5.sp,
                        color = phaseColor.copy(alpha = 0.85f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Text(
                    text = step.stepLabel,
                    fontFamily = if (isSaveOrFnp) JetBrainsMonoFontFamily else null,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 8.sp,
                    color = if (isSaveOrFnp) Color.White else TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "✓${step.passed}",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 8.sp,
                    color = EmeraldBuff,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "✗${step.failed}",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 8.sp,
                    color = if (step.failed > 0) CrimsonSoft else TextMuted,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (step.note.isNotBlank()) {
            Text(
                text = step.note,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 7.5.sp,
                color = WarmAmber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (step.diceValues.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                verticalArrangement = Arrangement.spacedBy(2.5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { rollTrigger++ }
                    .padding(vertical = 1.dp)
                    .testTag("step_dice_row_${step.phaseName}")
            ) {
                step.diceValues.forEachIndexed { index, die ->
                    Tumbling3DDice(
                        die = die,
                        step = step,
                        index = index,
                        triggerKey = entryId to rollTrigger
                    )
                }
            }
        }

        if (step.rerolls.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 0.5.dp)
                    .testTag("step_rerolls_${step.phaseName}")
            ) {
                step.rerolls.forEach { rr ->
                    val chipBg = if (rr.passed) EmeraldSurface else CrimsonSurface
                    val chipFg = if (rr.passed) EmeraldBuff else CrimsonSoft
                    val chipBorder = if (rr.passed) EmeraldBorder else CrimsonBright.copy(alpha = 0.7f)
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(2.dp))
                            .background(chipBg)
                            .border(0.5.dp, chipBorder, CutCornerShape(2.dp))
                            .padding(horizontal = 3.dp, vertical = 0.5.dp)
                    ) {
                        Text(
                            text = "↻#${rr.dieIndex + 1}: ${rr.originalValue}→${rr.newValue} ${if (rr.passed) "✓" else "✗"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 7.sp,
                            color = chipFg,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Tumbling3DDice(
    die: Int,
    step: DiceStepDetail,
    index: Int,
    triggerKey: Pair<Long, Int>
) {
    var individualTrigger by remember { mutableIntStateOf(0) }
    val animProgress = remember { Animatable(0f) }
    val staggerDelayMs = remember(index) { ((index % 8) * 36L).coerceAtMost(220L) }
    var displayedValue by remember(triggerKey, individualTrigger) { mutableIntStateOf(die) }

    LaunchedEffect(triggerKey, individualTrigger) {
        animProgress.snapTo(0f)
        if (staggerDelayMs > 0L) {
            delay(staggerDelayMs)
        }
        // Rapid face value tumbling cycling in flight
        launch {
            var stepCount = 0
            while (animProgress.value < 0.78f) {
                delay(38L)
                stepCount++
                displayedValue = ((die + stepCount + index) % 6) + 1
            }
            displayedValue = die // Firmly lock to true result
        }
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 580,
                easing = FastOutSlowInEasing
            )
        )
    }

    val t = animProgress.value.coerceIn(0f, 1f)
    val heightDp: Float
    val squashX: Float
    val squashY: Float

    if (t >= 1f) {
        heightDp = 0f
        squashX = 1f
        squashY = 1f
    } else if (t < 0.55f) {
        // Phase 1: Free fall drop under tabletop gravity from 9dp height
        val p = t / 0.55f
        heightDp = 9f * (1f - p * p)
        if (t > 0.48f) {
            val f = (t - 0.48f) / 0.07f
            squashY = 1f - 0.18f * f
            squashX = 1f + 0.15f * f
        } else {
            squashY = 1.06f
            squashX = 0.95f
        }
    } else if (t < 0.82f) {
        // Phase 2: First rebound bounce (apex 2.8dp)
        val p = (t - 0.55f) / 0.27f
        heightDp = 4f * 2.8f * p * (1f - p)
        if (t < 0.62f) {
            val f = 1f - (t - 0.55f) / 0.07f
            squashY = 1f - 0.18f * f
            squashX = 1f + 0.15f * f
        } else if (t > 0.76f) {
            val f = (t - 0.76f) / 0.06f
            squashY = 1f - 0.08f * f
            squashX = 1f + 0.07f * f
        } else {
            squashY = 1f
            squashX = 1f
        }
    } else {
        // Phase 3: Settle micro-hop (apex 0.8dp)
        val p = (t - 0.82f) / 0.18f
        heightDp = 4f * 0.8f * p * (1f - p)
        if (t < 0.88f) {
            val f = 1f - (t - 0.82f) / 0.06f
            squashY = 1f - 0.08f * f
            squashX = 1f + 0.07f * f
        } else {
            squashY = 1f
            squashX = 1f
        }
    }

    // Rotations along X, Y, and Z with quadratic decay towards 0
    val decay = if (t >= 1f) 0f else (1f - t) * (1f - t)
    val spinSignX = if (index % 2 == 0) 1f else -1f
    val spinSignY = if ((index / 2) % 2 == 0) 1f else -1f
    val spinSignZ = if (index % 3 == 0) 1f else -1f

    val rotX = (540f + (index % 3) * 180f) * spinSignX * decay
    val rotY = (360f + ((index + 1) % 3) * 120f) * spinSignY * decay
    val rotZ = (140f + (index % 2) * 80f) * spinSignZ * decay

    // Dynamic contact shadow beneath the die
    val normHeight = (heightDp / 9f).coerceIn(0f, 1f)
    val shadowAlpha = if (t >= 1f) 0.50f else (0.50f - normHeight * 0.35f).coerceIn(0.12f, 0.50f)
    val shadowScaleX = 1.0f + normHeight * 0.35f
    val shadowScaleY = 0.50f + normHeight * 0.20f

    val (finalBg, finalFg, finalBorder) = dieColors(step = step, die = die)
    val rerollInfo = step.rerolls.firstOrNull { it.dieIndex == index }
    val isTumbling = animProgress.value < 0.78f
    val bg = if (isTumbling) InputDark else finalBg
    val fg = if (isTumbling) WarmAmber else finalFg
    val border = when {
        isTumbling -> BorderSteel.copy(alpha = 0.85f)
        rerollInfo != null && rerollInfo.passed -> TacticalCyan
        rerollInfo != null && !rerollInfo.passed -> CrimsonBright
        else -> finalBorder
    }

    Box(
        modifier = Modifier
            .size(width = 15.dp, height = 17.dp)
            .clickable { individualTrigger++ }
            .testTag("die_item_${step.phaseName}_$index"),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Tabletop contact shadow
        Box(
            modifier = Modifier
                .padding(bottom = 0.5.dp)
                .size(width = 11.dp, height = 4.dp)
                .align(Alignment.BottomCenter)
                .graphicsLayer {
                    this.scaleX = shadowScaleX
                    this.scaleY = shadowScaleY
                    this.alpha = shadowAlpha
                }
                .background(Color.Black.copy(alpha = 0.75f), CutCornerShape(2.dp))
        )

        // 3D physics-tumbling dice cube
        Box(
            modifier = Modifier
                .padding(bottom = 1.dp)
                .size(width = 13.dp, height = 13.dp)
                .align(Alignment.BottomCenter)
                .graphicsLayer {
                    cameraDistance = 14f * density
                    this.translationY = -heightDp * density
                    this.rotationX = rotX
                    this.rotationY = rotY
                    this.rotationZ = rotZ
                    this.scaleX = squashX
                    this.scaleY = squashY
                }
                .clip(CutCornerShape(2.dp))
                .background(bg)
                .border(if (rerollInfo != null && !isTumbling) 1.dp else 0.7.dp, border, CutCornerShape(2.dp)),
            contentAlignment = Alignment.Center
        ) {
            // Subtle 3D top bevel edge highlight
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .align(Alignment.TopCenter)
                    .background(Color.White.copy(alpha = 0.20f))
            )

            Text(
                text = displayedValue.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 7.5.sp,
                color = fg,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )

            if (rerollInfo != null && !isTumbling) {
                Text(
                    text = "↻",
                    fontSize = 5.sp,
                    color = if (rerollInfo.passed) TacticalCyan else CrimsonSoft,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 0.5.dp)
                )
            }
        }
    }
}

private fun dieColors(step: DiceStepDetail, die: Int): Triple<Color, Color, Color> {
    return when (step.phaseName) {
        "ADVANCE" -> Triple(EmeraldSurface, EmeraldBuff, EmeraldBorder)
        "CHARGE" -> if (step.passed > 0) {
            Triple(EmeraldSurface, EmeraldBuff, EmeraldBorder)
        } else {
            Triple(CrimsonSurface, CrimsonSoft, CrimsonBright.copy(alpha = 0.7f))
        }
        else -> when {
            die <= 1 -> Triple(CrimsonSurface, CrimsonSoft, CrimsonBright.copy(alpha = 0.65f))
            die == 6 && step.targetNeeded <= 6 -> Triple(ColorTokens.GoldSurface, WarmAmber, TarnishedBrass)
            die >= step.targetNeeded -> Triple(EmeraldSurface, EmeraldBuff, EmeraldBorder)
            else -> Triple(InputDark, TextMuted, BorderSteel.copy(alpha = 0.7f))
        }
    }
}
