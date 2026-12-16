package com.example.tetris.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwipeDown
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.tetris.data.MultiplayerRepository
import com.example.tetris.model.Achievement
import com.example.tetris.model.AppLanguage
import com.example.tetris.model.AppTheme
import com.example.tetris.model.GameConfig
import com.example.tetris.model.GameHistoryEntry
import com.example.tetris.model.GameMode
import com.example.tetris.model.GameState
import com.example.tetris.model.GameStatus
import com.example.tetris.model.LobbyMember
import com.example.tetris.model.Locales
import com.example.tetris.model.MatchOutcome
import com.example.tetris.model.MultiplayerState
import com.example.tetris.model.PowerUpType
import com.example.tetris.model.RoomChatMessage
import com.example.tetris.model.RoomLoadingType
import com.example.tetris.ui.theme.NeonPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryFilter { ALL, SOLO, PVP }

@Composable
private fun NeonDialogFrame(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    showTopLoadingBar: Boolean = false,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val borderBrush = Brush.linearGradient(
        listOf(accentColor, NeonPalette.Cyan, NeonPalette.Magenta)
    )

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(shape)
                .background(
                    Brush.verticalGradient(listOf(NeonPalette.DialogTop, NeonPalette.DialogBottom))
                )
                .border(1.8.dp, borderBrush, shape)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf(
                    NeonPalette.Cyan,
                    NeonPalette.Magenta,
                    NeonPalette.Gold,
                    NeonPalette.Lime,
                    NeonPalette.Violet,
                    NeonPalette.Orange
                ).forEach { blockColor ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .background(blockColor)
                    )
                }
            }

            if (showTopLoadingBar) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = NeonPalette.Cyan,
                    trackColor = NeonPalette.CardSurface
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(accentColor.copy(alpha = 0.2f))
                            .border(1.3.dp, accentColor, RoundedCornerShape(11.dp))
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Text(
                        text = title,
                        color = NeonPalette.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp
                    )
                }

                content()

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
        }
    }
}

@Composable
private fun NeonChoiceChip(
    selected: Boolean,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingDotColor: Color? = null
) {
    val shape = RoundedCornerShape(12.dp)
    val bg = if (selected) accentColor.copy(alpha = 0.24f) else NeonPalette.CardSurface
    val border = if (selected) accentColor else NeonPalette.BorderMuted
    val textColor = if (selected) Color.White else NeonPalette.TextSecondary

    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(if (selected) 1.6.dp else 1.dp, border, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        if (leadingDotColor != null) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(leadingDotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun neonTextFieldColors(accentColor: Color = NeonPalette.Cyan) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accentColor,
    unfocusedBorderColor = NeonPalette.BorderMuted,
    focusedLabelColor = accentColor,
    unfocusedLabelColor = NeonPalette.TextSecondary,
    cursorColor = accentColor,
    focusedTextColor = NeonPalette.TextPrimary,
    unfocusedTextColor = NeonPalette.TextPrimary,
    focusedContainerColor = NeonPalette.InputBg,
    unfocusedContainerColor = NeonPalette.InputBg,
    errorBorderColor = NeonPalette.Coral,
    errorLabelColor = NeonPalette.Coral,
    errorContainerColor = NeonPalette.InputBg
)

@Composable
fun MultiplayerDialogs(
    multiplayerState: MultiplayerState,
    roomCode: String,
    isHost: Boolean,
    isLobbyMinimized: Boolean,
    lobbyPlayerCount: Int,
    maxPlayers: Int,
    powerUpsEnabled: Boolean,
    lobbyMembers: List<LobbyMember>,
    roomLoadingType: RoomLoadingType,
    savedNickname: String,
    language: AppLanguage,
    onCreateRoom: (maxPlayers: Int, powerUpsEnabled: Boolean, nickname: String) -> Unit,
    onJoinRoom: (code: String, nickname: String) -> Unit,
    onStartNow: () -> Unit,
    onMinimizeLobby: () -> Unit,
    onRequestCloseLobby: () -> Unit,
    onCancelChoosing: () -> Unit
) {
    var joinCodeText by rememberSaveable { mutableStateOf("") }
    var nicknameText by remember(savedNickname) { mutableStateOf(savedNickname) }
    var showNicknameError by remember { mutableStateOf(false) }
    var selectedMaxPlayers by remember { mutableIntStateOf(GameConfig.MIN_PVP_PLAYERS) }
    var selectedPowerUps by remember { mutableStateOf(true) }

    LaunchedEffect(multiplayerState) {
        if (multiplayerState == MultiplayerState.PLAYING_NETWORK) {
            joinCodeText = ""
            showNicknameError = false
        }
    }

    when (multiplayerState) {
        MultiplayerState.CHOOSING -> {
            val context = LocalContext.current
            val isValidCode = MultiplayerRepository.isValidRoomCode(joinCodeText)
            val isNicknameValid = MultiplayerRepository.sanitizeNicknameOrNull(nicknameText) != null
            val isLoading = roomLoadingType != RoomLoadingType.NONE
            val isCreating = roomLoadingType == RoomLoadingType.CREATING
            val isJoining = roomLoadingType == RoomLoadingType.JOINING

            NeonDialogFrame(
                title = Locales.t("multiplayer", language),
                icon = Icons.Rounded.SportsEsports,
                accentColor = NeonPalette.Magenta,
                showTopLoadingBar = isLoading,
                onDismissRequest = { if (!isLoading) onCancelChoosing() },
                actions = {
                    TextButton(
                        enabled = !isLoading,
                        onClick = onCancelChoosing
                    ) {
                        Text(
                            text = Locales.t("close", language),
                            color = NeonPalette.TextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        NeonChoiceChip(
                            selected = selectedMaxPlayers == 2,
                            label = Locales.t("pvp_2p", language),
                            accentColor = NeonPalette.Cyan,
                            enabled = !isLoading,
                            onClick = { selectedMaxPlayers = 2 },
                            modifier = Modifier.weight(1f)
                        )
                        NeonChoiceChip(
                            selected = selectedMaxPlayers == 4,
                            label = Locales.t("pvp_4p", language),
                            accentColor = NeonPalette.Magenta,
                            enabled = !isLoading,
                            onClick = { selectedMaxPlayers = 4 },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(NeonPalette.CardSurface)
                            .border(1.dp, NeonPalette.Violet.copy(alpha = 0.6f), RoundedCornerShape(13.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⚡ ${Locales.t("powerups_label", language)}",
                            color = NeonPalette.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Switch(
                            checked = selectedPowerUps,
                            enabled = !isLoading,
                            onCheckedChange = { selectedPowerUps = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = NeonPalette.Magenta,
                                uncheckedThumbColor = NeonPalette.TextSecondary,
                                uncheckedTrackColor = NeonPalette.InputBg
                            )
                        )
                    }

                    OutlinedTextField(
                        value = nicknameText,
                        enabled = !isLoading,
                        onValueChange = { input ->
                            nicknameText = input.take(MultiplayerRepository.MAX_NICKNAME_LENGTH)
                            if (MultiplayerRepository.sanitizeNicknameOrNull(nicknameText) != null) {
                                showNicknameError = false
                            }
                        },
                        label = { Text("${Locales.t("nickname_label", language)} *") },
                        isError = showNicknameError,
                        supportingText = if (showNicknameError) {
                            { Text(Locales.t("error_nickname_required", language), color = NeonPalette.Coral) }
                        } else {
                            null
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(13.dp),
                        colors = neonTextFieldColors(NeonPalette.Cyan),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        enabled = !isLoading,
                        onClick = {
                            if (!isNicknameValid) {
                                showNicknameError = true
                                Toast.makeText(context, Locales.t("error_nickname_required", language), Toast.LENGTH_SHORT).show()
                            } else {
                                onCreateRoom(selectedMaxPlayers, selectedPowerUps, nicknameText)
                            }
                        },
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonPalette.Magenta,
                            contentColor = Color.White,
                            disabledContainerColor = NeonPalette.Magenta.copy(alpha = 0.45f),
                            disabledContentColor = Color.White.copy(alpha = 0.85f)
                        ),
                        contentPadding = PaddingValues(vertical = 13.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isCreating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.4.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = Locales.t("creating_room", language),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        } else {
                            Text(
                                text = Locales.t("create_room", language),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = NeonPalette.BorderMuted)
                        Text(
                            text = Locales.t("or_join_by_code", language),
                            color = NeonPalette.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = NeonPalette.BorderMuted)
                    }

                    OutlinedTextField(
                        value = joinCodeText,
                        enabled = !isLoading,
                        onValueChange = { input ->
                            val filtered = input
                                .uppercase()
                                .filter { it in GameConfig.ROOM_CODE_ALPHABET }
                                .take(GameConfig.ROOM_CODE_LENGTH)
                            joinCodeText = filtered
                        },
                        label = { Text(Locales.t("enter_code", language)) },
                        singleLine = true,
                        shape = RoundedCornerShape(13.dp),
                        colors = neonTextFieldColors(NeonPalette.Gold),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Ascii
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            if (!isNicknameValid) {
                                showNicknameError = true
                                Toast.makeText(context, Locales.t("error_nickname_required", language), Toast.LENGTH_SHORT).show()
                            } else {
                                onJoinRoom(joinCodeText, nicknameText)
                            }
                        },
                        enabled = isValidCode && !isLoading,
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonPalette.Cyan,
                            contentColor = Color(0xFF06101C),
                            disabledContainerColor = NeonPalette.CardSurfaceAlt,
                            disabledContentColor = NeonPalette.TextSecondary.copy(alpha = 0.6f)
                        ),
                        contentPadding = PaddingValues(vertical = 13.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isJoining) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = NeonPalette.Cyan,
                                strokeWidth = 2.4.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = Locales.t("joining_room", language),
                                color = NeonPalette.Cyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        } else {
                            Text(
                                text = Locales.t("join_room", language),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }

        MultiplayerState.WAITING_FOR_OPPONENT -> {
            if (isLobbyMinimized) return
            val clipboardManager = LocalClipboardManager.current
            val context = LocalContext.current
            val resolvedMembers = lobbyMembers

            NeonDialogFrame(
                title = Locales.t("waiting_opponent", language),
                icon = Icons.Rounded.Groups,
                accentColor = NeonPalette.Cyan,
                showTopLoadingBar = true,
                onDismissRequest = {},
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                    usePlatformDefaultWidth = false
                ),
                actions = {
                    TextButton(onClick = onRequestCloseLobby) {
                        Text(
                            text = Locales.t("close", language),
                            color = NeonPalette.Coral,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = onMinimizeLobby,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonPalette.Violet,
                            contentColor = Color.White
                        )
                    ) {
                        Text(Locales.t("minimize_lobby", language), fontWeight = FontWeight.Bold)
                    }
                }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(NeonPalette.InputBg)
                            .border(1.4.dp, NeonPalette.Cyan.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            .padding(vertical = 12.dp, horizontal = 14.dp)
                    ) {
                        Text(
                            text = Locales.t("room_code", language),
                            color = NeonPalette.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = roomCode,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = NeonPalette.Cyan,
                            letterSpacing = 6.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(roomCode))
                                Toast.makeText(context, Locales.t("code_copied", language), Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.2.dp, NeonPalette.Cyan),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonPalette.Cyan)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(Locales.t("copy_code", language), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(NeonPalette.CardSurface)
                            .border(1.dp, NeonPalette.BorderMuted, RoundedCornerShape(14.dp))
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = Locales.t("room_players_title", language),
                                color = NeonPalette.Gold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            SmallBadge(
                                text = "$lobbyPlayerCount / $maxPlayers",
                                backgroundColor = NeonPalette.Violet
                            )
                        }

                        resolvedMembers.forEach { member ->
                            val slotColor = NeonPalette.slotColor(member.slot)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (member.isMe) slotColor.copy(alpha = 0.18f) else NeonPalette.InputBg)
                                    .border(
                                        width = if (member.isMe) 1.3.dp else 1.dp,
                                        color = if (member.isMe) slotColor else NeonPalette.BorderMuted.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(slotColor)
                                    ) {
                                        Text(
                                            text = "${member.slot}",
                                            color = Color(0xFF06101C),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = member.nickname,
                                        color = NeonPalette.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (member.isHost) {
                                        SmallBadge(
                                            text = "👑 ${Locales.t("host_badge", language)}",
                                            backgroundColor = Color(0xFF8C5B00)
                                        )
                                    }
                                    if (member.isMe) {
                                        SmallBadge(
                                            text = Locales.t("you", language),
                                            backgroundColor = Color(0xFF007EA7)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(NeonPalette.Green)
                                    )
                                }
                            }
                        }

                        val remainingSlots = (maxPlayers - resolvedMembers.size).coerceAtLeast(0)
                        repeat(remainingSlots) { idx ->
                            val slotNumber = resolvedMembers.size + idx + 1
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NeonPalette.InputBg.copy(alpha = 0.5f))
                                    .border(1.dp, NeonPalette.BorderMuted.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(NeonPalette.CardSurfaceAlt)
                                ) {
                                    Text(
                                        text = "$slotNumber",
                                        color = NeonPalette.TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = Locales.t("waiting_slot", language),
                                    color = NeonPalette.TextSecondary.copy(alpha = 0.7f),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    if (powerUpsEnabled) {
                        SmallBadge(
                            text = "⚡ ${Locales.t("powerups_label", language)}",
                            backgroundColor = NeonPalette.Violet
                        )
                    }

                    if (isHost && maxPlayers > 2 && lobbyPlayerCount >= 2) {
                        Button(
                            onClick = onStartNow,
                            shape = RoundedCornerShape(13.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonPalette.Green,
                                contentColor = Color(0xFF041A0B)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = Locales.t("start_now", language),
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }

        MultiplayerState.INACTIVE, MultiplayerState.PLAYING_NETWORK -> Unit
    }
}

@Composable
fun RoomPlayersDialog(
    state: GameState,
    onSelectTarget: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = state.language
    val myName = state.playerNickname.ifBlank { "${Locales.t("player_short", lang)}${state.mySlot}" }
    val iAmAlive = state.status != GameStatus.GAME_OVER

    NeonDialogFrame(
        title = "${Locales.t("room_players_title", lang)} (${state.opponents.count { it.connected } + 1}/${state.maxPlayers})",
        icon = Icons.Rounded.Groups,
        accentColor = NeonPalette.Cyan,
        onDismissRequest = onDismiss,
        actions = {
            TextButton(onClick = onDismiss) {
                Text(Locales.t("close", lang), color = NeonPalette.Cyan, fontWeight = FontWeight.Bold)
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RoomPlayerDetailRow(
                slot = state.mySlot,
                name = myName,
                score = state.score,
                lines = state.linesCleared,
                level = state.level,
                shields = state.shields,
                isMe = true,
                isHost = state.isHost,
                isAlive = iAmAlive,
                isConnected = true,
                isTargeted = false,
                language = lang,
                onClick = null
            )

            state.opponents.sortedBy { it.slot }.forEach { opp ->
                val canTarget = state.maxPlayers > 2 && opp.alive && opp.connected
                val isTargeted = opp.uid == state.selectedTargetUid && canTarget
                RoomPlayerDetailRow(
                    slot = opp.slot,
                    name = opp.displayName(lang),
                    score = opp.score,
                    lines = opp.linesCleared,
                    level = opp.level,
                    shields = opp.shields,
                    isMe = false,
                    isHost = opp.slot == 1 && !state.isHost,
                    isAlive = opp.alive,
                    isConnected = opp.connected,
                    isTargeted = isTargeted,
                    language = lang,
                    onClick = if (canTarget) {
                        {
                            onSelectTarget(opp.uid)
                            onDismiss()
                        }
                    } else {
                        null
                    }
                )
            }
        }
    }
}

@Composable
private fun RoomPlayerDetailRow(
    slot: Int,
    name: String,
    score: Int,
    lines: Int,
    level: Int,
    shields: Int,
    isMe: Boolean,
    isHost: Boolean,
    isAlive: Boolean,
    isConnected: Boolean,
    isTargeted: Boolean,
    language: AppLanguage,
    onClick: (() -> Unit)?
) {
    val slotColor = NeonPalette.slotColor(slot)
    val statusText = when {
        !isConnected -> Locales.t("status_left", language)
        !isAlive -> Locales.t("status_eliminated", language)
        else -> Locales.t("status_playing", language)
    }
    val statusColor = when {
        !isConnected -> NeonPalette.TextSecondary
        !isAlive -> NeonPalette.Coral
        else -> NeonPalette.Green
    }
    val shape = RoundedCornerShape(13.dp)

    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isMe) slotColor.copy(alpha = 0.16f) else NeonPalette.CardSurface)
            .border(
                width = if (isTargeted) 1.8.dp else 1.2.dp,
                color = when {
                    isTargeted -> NeonPalette.Coral
                    isMe -> slotColor
                    else -> NeonPalette.BorderMuted
                },
                shape = shape
            )
            .let { mod -> if (onClick != null) mod.clickable(onClick = onClick) else mod }
            .padding(horizontal = 11.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(slotColor)
                ) {
                    Text(
                        text = "$slot",
                        color = Color(0xFF06101C),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = name,
                    color = NeonPalette.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isTargeted) {
                    Text(text = " 🎯", fontSize = 12.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isHost) {
                    SmallBadge(text = "👑", backgroundColor = Color(0xFF8C5B00))
                }
                if (isMe) {
                    SmallBadge(text = Locales.t("you", language), backgroundColor = Color(0xFF007EA7))
                }
                SmallBadge(text = statusText, backgroundColor = statusColor.copy(alpha = 0.25f), textColor = statusColor)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${Locales.t("score", language)}: $score  •  ${Locales.t("history_lvl_short", language)} $level  •  ${Locales.t("lines", language)}: $lines",
                color = NeonPalette.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
            if (shields > 0) {
                Text(
                    text = "🛡×$shields",
                    color = NeonPalette.Green,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun CloseLobbyConfirmDialog(
    language: AppLanguage,
    onStay: () -> Unit,
    onConfirmClose: () -> Unit
) {
    NeonDialogFrame(
        title = Locales.t("close_lobby_title", language),
        icon = Icons.Rounded.Warning,
        accentColor = NeonPalette.Coral,
        onDismissRequest = onStay,
        actions = {
            TextButton(onClick = onConfirmClose) {
                Text(Locales.t("close_lobby_confirm", language), color = NeonPalette.Coral, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Button(
                onClick = onStay,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonPalette.Cyan, contentColor = Color(0xFF06101C))
            ) {
                Text(Locales.t("stay_in_room", language), fontWeight = FontWeight.ExtraBold)
            }
        }
    ) {
        Text(
            text = Locales.t("close_lobby_msg", language),
            color = NeonPalette.TextSecondary,
            fontSize = 14.sp
        )
    }
}

@Composable
fun HistoryDialog(
    entries: List<GameHistoryEntry>,
    language: AppLanguage,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    val dateFormatter = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }

    val filteredEntries = remember(entries, selectedFilter) {
        when (selectedFilter) {
            HistoryFilter.ALL -> entries
            HistoryFilter.SOLO -> entries.filter { it.mode == GameMode.SOLO }
            HistoryFilter.PVP -> entries.filter { it.mode == GameMode.PVP }
        }
    }

    NeonDialogFrame(
        title = Locales.t("history_title", language),
        icon = Icons.Rounded.History,
        accentColor = NeonPalette.ElectricBlue,
        onDismissRequest = onDismiss,
        actions = {
            if (entries.isNotEmpty()) {
                TextButton(onClick = onClearHistory) {
                    Text(Locales.t("history_clear", language), color = NeonPalette.Coral, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonPalette.ElectricBlue, contentColor = Color(0xFF06101C))
            ) {
                Text(Locales.t("close", language), fontWeight = FontWeight.ExtraBold)
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeonChoiceChip(
                    selected = selectedFilter == HistoryFilter.ALL,
                    label = Locales.t("history_all", language),
                    accentColor = NeonPalette.Cyan,
                    onClick = { selectedFilter = HistoryFilter.ALL },
                    modifier = Modifier.weight(1f)
                )
                NeonChoiceChip(
                    selected = selectedFilter == HistoryFilter.SOLO,
                    label = Locales.t("history_solo", language),
                    accentColor = NeonPalette.ElectricBlue,
                    onClick = { selectedFilter = HistoryFilter.SOLO },
                    modifier = Modifier.weight(1f)
                )
                NeonChoiceChip(
                    selected = selectedFilter == HistoryFilter.PVP,
                    label = Locales.t("history_pvp", language),
                    accentColor = NeonPalette.Magenta,
                    onClick = { selectedFilter = HistoryFilter.PVP },
                    modifier = Modifier.weight(1f)
                )
            }

            if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = Locales.t("history_empty", language),
                        color = NeonPalette.TextSecondary,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp)
                ) {
                    items(filteredEntries, key = { it.id }) { entry ->
                        HistoryEntryCard(
                            entry = entry,
                            language = language,
                            formattedDate = dateFormatter.format(Date(entry.timestampMillis))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryEntryCard(
    entry: GameHistoryEntry,
    language: AppLanguage,
    formattedDate: String
) {
    val modeColor = if (entry.mode == GameMode.PVP) NeonPalette.Magenta else NeonPalette.Cyan
    val modeLabel = Locales.t(if (entry.mode == GameMode.PVP) "history_pvp" else "history_solo", language)

    val (outcomeKey, outcomeColor) = when (entry.outcome) {
        MatchOutcome.VICTORY -> "outcome_victory" to NeonPalette.Green
        MatchOutcome.OPPONENT_LEFT -> "outcome_opponent_left" to NeonPalette.Lime
        MatchOutcome.DEFEAT -> "outcome_defeat" to NeonPalette.Coral
        MatchOutcome.ABANDONED -> "outcome_abandoned" to NeonPalette.Orange
        MatchOutcome.COMPLETED -> "outcome_completed" to NeonPalette.ElectricBlue
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(NeonPalette.CardSurface)
            .border(1.dp, outcomeColor.copy(alpha = 0.55f), RoundedCornerShape(13.dp))
    ) {
        Box(
            modifier = Modifier
                .width(5.dp)
                .height(82.dp)
                .background(outcomeColor)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SmallBadge(text = modeLabel, backgroundColor = modeColor.copy(alpha = 0.25f), textColor = modeColor)
                    SmallBadge(text = Locales.t(outcomeKey, language), backgroundColor = outcomeColor.copy(alpha = 0.24f), textColor = outcomeColor)
                }
                Text(text = formattedDate, color = NeonPalette.TextSecondary, fontSize = 11.sp)
            }

            val scoreLine = if (entry.mode == GameMode.PVP && entry.opponentScore != null) {
                "${entry.score}  vs  ${entry.opponentScore}"
            } else {
                "${Locales.t("score", language)}: ${entry.score}"
            }
            Text(
                text = scoreLine,
                color = NeonPalette.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Text(
                text = "${Locales.t("history_lvl_short", language)} ${entry.level}  •  " +
                    "${Locales.t("lines", language)}: ${entry.linesCleared}  •  " +
                    "${Locales.t("history_ach_short", language)}: ${entry.achievementsUnlockedInGame}",
                color = NeonPalette.TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun SmallBadge(
    text: String,
    backgroundColor: Color,
    textColor: Color = Color.White
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(backgroundColor)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun RoomChatDialog(
    messages: List<RoomChatMessage>,
    draft: String,
    language: AppLanguage,
    onDraftChange: (String) -> Unit,
    onSendMessage: (text: String, clearDraft: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val listState = rememberLazyListState()
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val quickReplies = listOf(
        Locales.t("chat_quick_gg", language),
        Locales.t("chat_quick_wow", language),
        Locales.t("chat_quick_gl", language),
        Locales.t("chat_quick_lol", language)
    )

    NeonDialogFrame(
        title = Locales.t("chat_title", language),
        icon = Icons.Rounded.ChatBubbleOutline,
        accentColor = NeonPalette.Violet,
        onDismissRequest = onDismiss,
        actions = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonPalette.Violet, contentColor = Color.White)
            ) {
                Text(Locales.t("close", language), fontWeight = FontWeight.Bold)
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NeonPalette.InputBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = Locales.t("chat_empty", language),
                        color = NeonPalette.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val slotColor = NeonPalette.slotColor(msg.senderSlot)
                        val displayName = msg.senderName.ifBlank { "${Locales.t("player_short", language)}${msg.senderSlot}" }
                        val prefix = if (msg.senderAlive) displayName else "👻 $displayName"
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(NeonPalette.CardSurface)
                                .border(1.dp, slotColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = prefix,
                                    color = if (msg.senderAlive) slotColor else NeonPalette.Magenta,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (msg.createdAt > 0L) {
                                    Text(
                                        text = timeFormatter.format(Date(msg.createdAt)),
                                        color = NeonPalette.TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Text(text = msg.text, color = NeonPalette.TextPrimary, fontSize = 13.sp)
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                quickReplies.forEach { reply ->
                    NeonChoiceChip(
                        selected = false,
                        label = reply,
                        accentColor = NeonPalette.Magenta,
                        onClick = { onSendMessage(reply, false) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= MultiplayerRepository.MAX_CHAT_MESSAGE_LENGTH) onDraftChange(it) },
                    placeholder = { Text(Locales.t("chat_placeholder", language), fontSize = 13.sp, color = NeonPalette.TextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                    colors = neonTextFieldColors(NeonPalette.Violet),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (draft.isNotBlank()) NeonPalette.Cyan else NeonPalette.CardSurfaceAlt)
                        .border(
                            1.3.dp,
                            if (draft.isNotBlank()) NeonPalette.Cyan else NeonPalette.BorderMuted,
                            RoundedCornerShape(13.dp)
                        )
                        .clickable(enabled = draft.isNotBlank()) { onSendMessage(draft, true) }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = Locales.t("chat_send", language),
                        tint = if (draft.isNotBlank()) Color(0xFF06101C) else NeonPalette.TextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LeavePvpRoomDialog(
    language: AppLanguage,
    onStay: () -> Unit,
    onConfirmLeave: () -> Unit
) {
    NeonDialogFrame(
        title = Locales.t("leave_pvp_title", language),
        icon = Icons.AutoMirrored.Rounded.ExitToApp,
        accentColor = NeonPalette.Coral,
        onDismissRequest = onStay,
        actions = {
            TextButton(onClick = onConfirmLeave) {
                Text(Locales.t("confirm_leave_room", language), color = NeonPalette.Coral, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Button(
                onClick = onStay,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonPalette.Cyan, contentColor = Color(0xFF06101C))
            ) {
                Text(Locales.t("stay_in_room", language), fontWeight = FontWeight.ExtraBold)
            }
        }
    ) {
        Text(
            text = Locales.t("leave_pvp_msg", language),
            color = NeonPalette.TextSecondary,
            fontSize = 14.sp
        )
    }
}

@Composable
fun ExitGameDialog(
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSaveAndExit: () -> Unit,
    onExitWithoutSaving: () -> Unit
) {
    NeonDialogFrame(
        title = Locales.t("exit_title", language),
        icon = Icons.AutoMirrored.Rounded.ExitToApp,
        accentColor = NeonPalette.Gold,
        onDismissRequest = onDismiss,
        actions = {
            TextButton(onClick = onExitWithoutSaving) {
                Text(Locales.t("exit_no_save", language), color = NeonPalette.Coral, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Button(
                onClick = onSaveAndExit,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonPalette.Green, contentColor = Color(0xFF041A0B))
            ) {
                Text(Locales.t("save_and_exit", language), fontWeight = FontWeight.ExtraBold)
            }
        }
    ) {
        Text(
            text = Locales.t("exit_msg", language),
            color = NeonPalette.TextSecondary,
            fontSize = 14.sp
        )
    }
}

@Composable
fun AchievementsDialog(
    achievements: List<Achievement>,
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    val unlockedCount = achievements.count { it.isUnlocked }
    val progress = if (achievements.isNotEmpty()) unlockedCount.toFloat() / achievements.size else 0f

    NeonDialogFrame(
        title = Locales.t("achievements", language),
        icon = Icons.Rounded.WorkspacePremium,
        accentColor = NeonPalette.Gold,
        onDismissRequest = onDismiss,
        actions = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonPalette.Gold, contentColor = Color(0xFF1A1400))
            ) {
                Text(Locales.t("close", language), fontWeight = FontWeight.ExtraBold)
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NeonPalette.CardSurface)
                    .border(1.dp, NeonPalette.Gold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = Locales.t("unlocked_progress", language),
                        color = NeonPalette.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$unlockedCount / ${achievements.size}",
                        color = NeonPalette.Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = NeonPalette.Gold,
                    trackColor = NeonPalette.InputBg
                )
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 330.dp)
            ) {
                items(achievements, key = { it.id }) { ach ->
                    val cardAccent = if (ach.isUnlocked) NeonPalette.Gold else NeonPalette.TextSecondary
                    val icon = if (ach.isUnlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (ach.isUnlocked) NeonPalette.Gold.copy(alpha = 0.14f) else NeonPalette.CardSurface.copy(alpha = 0.7f))
                            .border(
                                1.dp,
                                if (ach.isUnlocked) NeonPalette.Gold.copy(alpha = 0.75f) else NeonPalette.BorderMuted.copy(alpha = 0.3f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 11.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = cardAccent,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(11.dp))
                        Column {
                            Text(
                                text = ach.title,
                                color = if (ach.isUnlocked) NeonPalette.Gold else NeonPalette.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = ach.description,
                                color = NeonPalette.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDialog(
    volume: Float,
    theme: AppTheme,
    language: AppLanguage,
    onVolumeChange: (Float) -> Unit,
    onThemeChange: (AppTheme) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    var lastNonZeroVolume by remember { mutableFloatStateOf(if (volume > 0.01f) volume else 0.75f) }
    LaunchedEffect(volume) {
        if (volume > 0.01f) {
            lastNonZeroVolume = volume
        }
    }
    val isMuted = volume <= 0.01f

    NeonDialogFrame(
        title = Locales.t("settings", language),
        icon = Icons.Rounded.Settings,
        accentColor = NeonPalette.Lime,
        onDismissRequest = onDismiss,
        actions = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonPalette.Lime, contentColor = Color(0xFF041C11))
            ) {
                Text(Locales.t("close", language), fontWeight = FontWeight.ExtraBold)
            }
        }
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(NeonPalette.CardSurface)
                    .border(1.dp, NeonPalette.Cyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Locales.t("volume", language),
                        color = NeonPalette.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${(volume * 100).toInt()}%",
                        color = if (isMuted) NeonPalette.Coral else NeonPalette.Cyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val muteColor = if (isMuted) NeonPalette.Coral else NeonPalette.Cyan
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(muteColor.copy(alpha = 0.2f))
                            .border(1.4.dp, muteColor, RoundedCornerShape(12.dp))
                            .clickable {
                                if (isMuted) {
                                    onVolumeChange(lastNonZeroVolume.coerceIn(0.15f, 1f))
                                } else {
                                    lastNonZeroVolume = volume
                                    onVolumeChange(0f)
                                }
                            }
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = Locales.t(if (isMuted) "unmute_sound" else "mute_sound", language),
                            tint = muteColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Slider(
                        value = volume,
                        onValueChange = onVolumeChange,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = NeonPalette.Cyan,
                            activeTrackColor = NeonPalette.Cyan,
                            inactiveTrackColor = NeonPalette.InputBg
                        ),
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (isMuted) NeonPalette.Coral else NeonPalette.Cyan)
                                    .border(1.5.dp, Color.White, RoundedCornerShape(5.dp))
                            )
                        }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = Locales.t("theme", language),
                    color = NeonPalette.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    AppTheme.entries.forEach { appTheme ->
                        val title = Locales.t("theme_${appTheme.name.lowercase()}", language)
                        val dotColor = when (appTheme) {
                            AppTheme.NEON -> NeonPalette.Cyan
                            AppTheme.NYANCAT -> NeonPalette.Magenta
                            AppTheme.RETRO -> NeonPalette.Gold
                            AppTheme.MARIO -> Color(0xFFFF2A2A)
                            AppTheme.ANIME -> Color(0xFFFF6B9D)
                        }
                        NeonChoiceChip(
                            selected = theme == appTheme,
                            label = title,
                            accentColor = dotColor,
                            leadingDotColor = dotColor,
                            onClick = { onThemeChange(appTheme) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = Locales.t("lang", language),
                    color = NeonPalette.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NeonChoiceChip(
                        selected = language == AppLanguage.EN,
                        label = "English",
                        accentColor = NeonPalette.Cyan,
                        onClick = { onLanguageChange(AppLanguage.EN) },
                        modifier = Modifier.weight(1f)
                    )
                    NeonChoiceChip(
                        selected = language == AppLanguage.RU,
                        label = "Русский",
                        accentColor = NeonPalette.Magenta,
                        onClick = { onLanguageChange(AppLanguage.RU) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(NeonPalette.CardSurface)
                    .border(1.dp, NeonPalette.Violet.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = Locales.t("how_to_play", language),
                    color = NeonPalette.Gold,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
                RuleRow(Icons.Rounded.TouchApp, Locales.t("rule_tap", language), NeonPalette.Cyan)
                RuleRow(Icons.Rounded.SwipeLeft, Locales.t("rule_swipe_x", language), NeonPalette.Magenta)
                RuleRow(Icons.Rounded.SwipeDown, Locales.t("rule_swipe_y", language), NeonPalette.Lime)
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(NeonPalette.CardSurface)
                    .border(1.dp, NeonPalette.Magenta.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = "⚡ ${Locales.t("powerups_label", language)}",
                    color = NeonPalette.Magenta,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
                Text(
                    text = Locales.t("pu_guide_hint", language),
                    color = NeonPalette.TextSecondary,
                    fontSize = 11.sp
                )

                Text(
                    text = "⚔ ${Locales.t("pu_guide_attacks", language)}",
                    color = NeonPalette.Coral,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
                PowerUpType.attacks.forEach { powerUp ->
                    PowerUpGuideRow(powerUp = powerUp, language = language)
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 2.dp),
                    color = NeonPalette.BorderMuted.copy(alpha = 0.45f)
                )

                Text(
                    text = "✦ ${Locales.t("pu_guide_buffs", language)}",
                    color = NeonPalette.Lime,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                PowerUpType.buffs.forEach { powerUp ->
                    PowerUpGuideRow(powerUp = powerUp, language = language)
                }
            }
        }
    }
}

@Composable
private fun PowerUpGuideRow(powerUp: PowerUpType, language: AppLanguage) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(NeonPalette.InputBg.copy(alpha = 0.85f))
            .border(1.dp, powerUp.accentColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 7.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(powerUp.accentColor.copy(alpha = 0.22f))
                .border(1.dp, powerUp.accentColor, RoundedCornerShape(8.dp))
        ) {
            Text(
                text = powerUp.badge,
                color = powerUp.accentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Text(
                text = Locales.t(powerUp.titleKey, language),
                color = powerUp.accentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = Locales.t(powerUp.descKey, language),
                color = NeonPalette.TextPrimary,
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun RuleRow(icon: ImageVector, text: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(9.dp))
        Text(text = text, color = NeonPalette.TextPrimary, fontSize = 13.sp)
    }
}
