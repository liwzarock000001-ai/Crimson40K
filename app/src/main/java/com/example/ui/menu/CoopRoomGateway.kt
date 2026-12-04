package com.example.ui.menu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.OnlineRoomSummary
import com.example.model.CoopState
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.CardSlate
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
import com.example.ui.theme.PanelCharcoal
import com.example.ui.theme.PanelIronTop
import com.example.ui.theme.RowSlate
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidObsidian
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.grimdarkBevelShape
import com.example.viewmodel.UiState
import kotlinx.coroutines.delay

@Composable
fun CoopRoomGateway(
    state: CoopState,
    myRoomsState: UiState<List<OnlineRoomSummary>>,
    isBusy: Boolean,
    signedInName: String,
    currentUserId: String = "",
    errorMessage: String? = null,
    createErrorMessage: String? = null,
    joinErrorMessage: String? = null,
    onDismissError: () -> Unit = {},
    onBackToMenu: () -> Unit,
    onSignOut: () -> Unit,
    onUpdateHostName: (String) -> Unit,
    onUpdateJoinName: (String) -> Unit,
    onUpdateRoomCodeInput: (String) -> Unit,
    onSelectClientSlot: (String) -> Unit,
    onCreateOnlineRoom: () -> Unit,
    onJoinByRoomCode: () -> Unit,
    onRejoinRoom: (OnlineRoomSummary) -> Unit,
    onDeleteRoom: (OnlineRoomSummary) -> Unit = {},
    onCleanupUnusedRooms: () -> Unit = {},
    onAutoSweepRooms: () -> Unit = {}
) {
    var nowSeconds by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(Unit) {
        while (true) {
            nowSeconds = System.currentTimeMillis() / 1000L
            onAutoSweepRooms()
            delay(30_000L)
        }
    }

    val activeCreateError = createErrorMessage?.takeIf { it.isNotBlank() }
    val activeJoinError = joinErrorMessage?.takeIf { it.isNotBlank() }
        ?: errorMessage?.takeIf { it.isNotBlank() && it != createErrorMessage }
        ?: state.lobbyError

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Cloud Online Gateway Top Bar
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
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onBackToMenu,
                    shape = grimdarkBevelShape(4.dp),
                    border = BorderStroke(1.dp, BorderSteel),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = InputDark,
                        contentColor = TextPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("coop_gateway_back_menu")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("MENU", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ONLINE CO-OP ROOMS (4P CLOUD)",
                        style = MaterialTheme.typography.titleMedium,
                        color = ImperialGold,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Play long-distance over the internet using a 6-digit Room Code",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(CutCornerShape(4.dp))
                        .background(InputDark)
                        .border(1.dp, EmeraldBorder.copy(alpha = 0.75f), CutCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Public, contentDescription = null, tint = EmeraldBuff, modifier = Modifier.size(14.dp))
                    Text(
                        text = signedInName.ifBlank { "COMMANDER" }.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldBuff,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onSignOut,
                    shape = grimdarkBevelShape(4.dp),
                    border = BorderStroke(1.dp, BorderSteel),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = InputDark,
                        contentColor = TextPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("coop_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out", modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SIGN OUT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }

        // Main Two-Pane Gateway: CREATE ONLINE ROOM | JOIN BY ROOM CODE
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWide = maxWidth >= 600.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CreateOnlineRoomPanel(
                        commanderName = state.hostCommanderName,
                        isBusy = isBusy,
                        createError = activeCreateError,
                        onDismissError = onDismissError,
                        onUpdateName = onUpdateHostName,
                        onCreateRoom = onCreateOnlineRoom,
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                    )

                    JoinOnlineRoomPanel(
                        state = state,
                        myRoomsState = myRoomsState,
                        isBusy = isBusy,
                        currentUserId = currentUserId,
                        nowSeconds = nowSeconds,
                        joinError = activeJoinError,
                        onDismissError = onDismissError,
                        onUpdateJoinName = onUpdateJoinName,
                        onUpdateRoomCodeInput = onUpdateRoomCodeInput,
                        onSelectClientSlot = onSelectClientSlot,
                        onJoinByRoomCode = onJoinByRoomCode,
                        onRejoinRoom = onRejoinRoom,
                        onDeleteRoom = onDeleteRoom,
                        onCleanupUnusedRooms = onCleanupUnusedRooms,
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CreateOnlineRoomPanel(
                        commanderName = state.hostCommanderName,
                        isBusy = isBusy,
                        createError = activeCreateError,
                        onDismissError = onDismissError,
                        onUpdateName = onUpdateHostName,
                        onCreateRoom = onCreateOnlineRoom,
                        modifier = Modifier.fillMaxWidth()
                    )
                    JoinOnlineRoomPanel(
                        state = state,
                        myRoomsState = myRoomsState,
                        isBusy = isBusy,
                        currentUserId = currentUserId,
                        nowSeconds = nowSeconds,
                        joinError = activeJoinError,
                        onDismissError = onDismissError,
                        onUpdateJoinName = onUpdateJoinName,
                        onUpdateRoomCodeInput = onUpdateRoomCodeInput,
                        onSelectClientSlot = onSelectClientSlot,
                        onJoinByRoomCode = onJoinByRoomCode,
                        onRejoinRoom = onRejoinRoom,
                        onDeleteRoom = onDeleteRoom,
                        onCleanupUnusedRooms = onCleanupUnusedRooms,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateOnlineRoomPanel(
    commanderName: String,
    isBusy: Boolean,
    createError: String?,
    onDismissError: () -> Unit,
    onUpdateName: (String) -> Unit,
    onCreateRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    GrimdarkBevelPanel(
        cut = 8.dp,
        borderColor = ImperialGold.copy(alpha = 0.85f),
        topColor = CardSlate,
        bottomColor = VoidObsidian,
        accentBarColor = ImperialGold,
        showRivets = false,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_marine_crest),
                    contentDescription = "Host Crest",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CutCornerShape(5.dp))
                        .border(1.2.dp, ImperialGold, CutCornerShape(5.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CREATE ONLINE ROOM",
                        style = MaterialTheme.typography.titleSmall,
                        color = ImperialGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Host 4P match & share 6-digit code",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = DividerIron)

            OutlinedTextField(
                value = commanderName,
                onValueChange = onUpdateName,
                label = { Text("Host Commander Name", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ImperialGold,
                    unfocusedBorderColor = BorderSteel,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = InputDark,
                    unfocusedContainerColor = InputDark
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CutCornerShape(4.dp))
                    .background(InputDark)
                    .border(1.dp, TacticalCyan.copy(alpha = 0.5f), CutCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.CloudQueue, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(15.dp))
                Text(
                    text = "Friends can join over internet/mobile data without local Wi-Fi.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            // Create Error Banner (displays ONLY on Create panel if error happens)
            createError?.let { err ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(4.dp))
                        .background(CrimsonDeep.copy(alpha = 0.85f))
                        .border(1.dp, CrimsonSoft, CutCornerShape(4.dp))
                        .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CrimsonSoft, modifier = Modifier.size(15.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissError,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("dismiss_create_error")
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Dismiss error",
                            tint = TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            Button(
                onClick = onCreateRoom,
                enabled = !isBusy,
                shape = grimdarkBevelShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldSurface,
                    contentColor = EmeraldBuff
                ),
                border = BorderStroke(1.5.dp, EmeraldBorder),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("coop_create_room_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = EmeraldBuff,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("CREATING ROOM...", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("CREATE ONLINE ROOM", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun JoinOnlineRoomPanel(
    state: CoopState,
    myRoomsState: UiState<List<OnlineRoomSummary>>,
    isBusy: Boolean,
    currentUserId: String,
    nowSeconds: Long,
    joinError: String?,
    onDismissError: () -> Unit,
    onUpdateJoinName: (String) -> Unit,
    onUpdateRoomCodeInput: (String) -> Unit,
    onSelectClientSlot: (String) -> Unit,
    onJoinByRoomCode: () -> Unit,
    onRejoinRoom: (OnlineRoomSummary) -> Unit,
    onDeleteRoom: (OnlineRoomSummary) -> Unit,
    onCleanupUnusedRooms: () -> Unit,
    modifier: Modifier = Modifier
) {
    GrimdarkBevelPanel(
        cut = 8.dp,
        borderColor = TacticalCyan.copy(alpha = 0.8f),
        topColor = PanelCharcoal,
        bottomColor = VoidObsidian,
        accentBarColor = TacticalCyan,
        showRivets = false,
        modifier = modifier
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Key, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "JOIN BY ROOM CODE",
                            style = MaterialTheme.typography.titleSmall,
                            color = TacticalCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Enter a friend's 6-digit Room Code",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item {
                HorizontalDivider(color = DividerIron)
            }

            // Room Code Input + Primary JOIN Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = state.joinRoomCodeInput,
                        onValueChange = onUpdateRoomCodeInput,
                        label = { Text("Room Code (เลขห้อง)", style = MaterialTheme.typography.labelSmall) },
                        placeholder = { Text("e.g. 482915", color = TextMuted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TacticalCyan,
                            unfocusedBorderColor = BorderSteel,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = InputDark,
                            unfocusedContainerColor = InputDark
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coop_room_code_input")
                    )

                    Button(
                        onClick = onJoinByRoomCode,
                        enabled = !isBusy,
                        shape = grimdarkBevelShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PanelIronTop,
                            contentColor = TacticalCyan
                        ),
                        border = BorderStroke(1.5.dp, TacticalCyan),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("coop_join_room_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = TacticalCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("JOIN", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }

            // Callsign + Player Slot Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = state.joinCommanderName,
                        onValueChange = onUpdateJoinName,
                        label = { Text("Your Callsign", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TacticalCyan,
                            unfocusedBorderColor = BorderSteel,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = InputDark,
                            unfocusedContainerColor = InputDark
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("PREFERRED SLOT", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("p2" to "P2 (T1)", "p3" to "P3 (T2)", "p4" to "P4 (T2)").forEach { (pid, label) ->
                                val selected = state.localPlayerId == pid || (state.localPlayerId == "p1" && pid == "p2")
                                Box(
                                    modifier = Modifier
                                        .height(32.dp)
                                        .clip(CutCornerShape(4.dp))
                                        .background(if (selected) TacticalCyan.copy(alpha = 0.22f) else InputDark)
                                        .border(1.dp, if (selected) TacticalCyan else BorderSteel, CutCornerShape(4.dp))
                                        .clickable { onSelectClientSlot(pid) }
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) TacticalCyan else TextMuted,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Inline Join Error Banner
            if (!joinError.isNullOrBlank()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CutCornerShape(4.dp))
                            .background(CrimsonDeep.copy(alpha = 0.85f))
                            .border(1.dp, CrimsonSoft, CutCornerShape(4.dp))
                            .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CrimsonSoft, modifier = Modifier.size(15.dp))
                        Text(
                            text = joinError,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissError,
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("dismiss_join_error")
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Dismiss error",
                                tint = TextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            val visibleRooms = (myRoomsState as? UiState.Success)?.data
                ?.filter { it.status != "FINISHED" }
                .orEmpty()
            val cleanableCount = (myRoomsState as? UiState.Success)?.data?.count { room ->
                room.status == "FINISHED" ||
                    (room.hostUid == currentUserId && room.otherAliveMembersCount(currentUserId, nowSeconds) == 0) ||
                    (room.hostUid != currentUserId && room.aliveMembersCount(nowSeconds) == 0)
            } ?: 0

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "YOUR ONLINE ROOMS (${visibleRooms.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = ImperialGold,
                        fontWeight = FontWeight.Bold
                    )
                    if (cleanableCount > 0) {
                        OutlinedButton(
                            onClick = onCleanupUnusedRooms,
                            enabled = !isBusy,
                            shape = grimdarkBevelShape(4.dp),
                            border = BorderStroke(1.dp, CrimsonSoft.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = CrimsonDeep.copy(alpha = 0.6f),
                                contentColor = CrimsonSoft
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier
                                .height(26.dp)
                                .testTag("coop_cleanup_empty_rooms")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CLEANUP ($cleanableCount)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            when (myRoomsState) {
                is UiState.Loading -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(4.dp))
                                .background(InputDark)
                                .border(1.dp, DividerIron, CutCornerShape(4.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = TacticalCyan, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                            Text("Syncing online rooms...", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(4.dp))
                                .background(CrimsonDeep.copy(alpha = 0.55f))
                                .border(1.dp, CrimsonSoft, CutCornerShape(4.dp))
                                .padding(8.dp)
                        ) {
                            Text(myRoomsState.message, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                }
                is UiState.Success -> {
                    if (visibleRooms.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CutCornerShape(4.dp))
                                    .background(InputDark)
                                    .border(1.dp, DividerIron, CutCornerShape(4.dp))
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "No active cloud rooms yet. Tap CREATE ONLINE ROOM or enter your friend's 6-digit Room Code above.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    } else {
                        items(visibleRooms, key = { it.roomCode }) { room ->
                            val aliveCount = room.aliveMembersCount(nowSeconds)
                            val statusText = if (aliveCount <= 0) {
                                "EMPTY • ${room.status}"
                            } else {
                                "$aliveCount/4 LIVE • ${room.status}"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CutCornerShape(4.dp))
                                    .background(RowSlate)
                                    .border(1.dp, TacticalCyan.copy(alpha = 0.55f), CutCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Groups, contentDescription = null, tint = ImperialGold, modifier = Modifier.size(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "ROOM #${room.roomCode}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ImperialGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = statusText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (aliveCount <= 0) WarmAmber else EmeraldBuff
                                        )
                                    }
                                    Text(
                                        text = "Host: ${room.hostName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarmAmber,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onRejoinRoom(room) },
                                    enabled = !isBusy,
                                    shape = grimdarkBevelShape(4.dp),
                                    border = BorderStroke(1.dp, EmeraldBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = EmeraldSurface,
                                        contentColor = EmeraldBuff
                                    ),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .height(30.dp)
                                        .testTag("rejoin_room_${room.roomCode}")
                                ) {
                                    Text("RECONNECT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                IconButton(
                                    onClick = { onDeleteRoom(room) },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CutCornerShape(4.dp))
                                        .background(CrimsonSurface.copy(alpha = 0.45f))
                                        .border(1.dp, CrimsonSoft.copy(alpha = 0.55f), CutCornerShape(4.dp))
                                        .testTag("delete_room_${room.roomCode}")
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Delete room ${room.roomCode}",
                                        tint = CrimsonSoft,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
