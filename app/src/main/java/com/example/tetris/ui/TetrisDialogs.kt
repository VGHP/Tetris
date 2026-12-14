package com.example.tetris.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SwipeDown
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tetris.data.MultiplayerRepository
import com.example.tetris.model.Achievement
import com.example.tetris.model.AppLanguage
import com.example.tetris.model.AppTheme
import com.example.tetris.model.GameConfig
import com.example.tetris.model.GameHistoryEntry
import com.example.tetris.model.GameMode
import com.example.tetris.model.Locales
import com.example.tetris.model.MatchOutcome
import com.example.tetris.model.MultiplayerState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryFilter { ALL, SOLO, PVP }

@Composable
fun MultiplayerDialogs(
    multiplayerState: MultiplayerState,
    roomCode: String,
    language: AppLanguage,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onCancel: () -> Unit
) {
    var joinCodeText by remember(multiplayerState) { mutableStateOf("") }

    when (multiplayerState) {
        MultiplayerState.CHOOSING -> {
            val isValidCode = MultiplayerRepository.isValidRoomCode(joinCodeText)
            AlertDialog(
                onDismissRequest = onCancel,
                title = { Text(Locales.t("multiplayer", language)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Button(
                            onClick = onCreateRoom,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(Locales.t("create_room", language))
                        }

                        OutlinedTextField(
                            value = joinCodeText,
                            onValueChange = { input ->
                                val filtered = input
                                    .uppercase()
                                    .filter { it in GameConfig.ROOM_CODE_ALPHABET }
                                    .take(GameConfig.ROOM_CODE_LENGTH)
                                joinCodeText = filtered
                            },
                            label = { Text(Locales.t("enter_code", language)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                keyboardType = KeyboardType.Ascii
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { onJoinRoom(joinCodeText) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = isValidCode
                        ) {
                            Text(Locales.t("join_room", language))
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = onCancel) {
                        Text(Locales.t("close", language))
                    }
                }
            )
        }

        MultiplayerState.WAITING_FOR_OPPONENT -> {
            AlertDialog(
                onDismissRequest = onCancel,
                title = { Text(Locales.t("waiting_opponent", language)) },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(Locales.t("room_code", language), fontSize = 16.sp)
                        Text(
                            text = roomCode,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00BFFF),
                            letterSpacing = 6.sp
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = onCancel) {
                        Text(Locales.t("close", language))
                    }
                }
            )
        }

        MultiplayerState.INACTIVE, MultiplayerState.PLAYING_NETWORK -> Unit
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Locales.t("history_title", language)) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(Locales.t("close", language))
            }
        },
        dismissButton = if (entries.isNotEmpty()) {
            {
                TextButton(onClick = onClearHistory) {
                    Text(Locales.t("history_clear", language), color = Color(0xFFE53935))
                }
            }
        } else {
            null
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedFilter == HistoryFilter.ALL,
                        onClick = { selectedFilter = HistoryFilter.ALL },
                        label = { Text(Locales.t("history_all", language)) }
                    )
                    FilterChip(
                        selected = selectedFilter == HistoryFilter.SOLO,
                        onClick = { selectedFilter = HistoryFilter.SOLO },
                        label = { Text(Locales.t("history_solo", language)) }
                    )
                    FilterChip(
                        selected = selectedFilter == HistoryFilter.PVP,
                        onClick = { selectedFilter = HistoryFilter.PVP },
                        label = { Text(Locales.t("history_pvp", language)) }
                    )
                }

                if (filteredEntries.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = Locales.t("history_empty", language),
                            color = Color.Gray,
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
    )
}

@Composable
private fun HistoryEntryCard(
    entry: GameHistoryEntry,
    language: AppLanguage,
    formattedDate: String
) {
    val modeColor = if (entry.mode == GameMode.PVP) Color(0xFF9C27B0) else Color(0xFF0288D1)
    val modeLabel = Locales.t(if (entry.mode == GameMode.PVP) "history_pvp" else "history_solo", language)

    val (outcomeKey, outcomeColor) = when (entry.outcome) {
        MatchOutcome.VICTORY -> "outcome_victory" to Color(0xFF2E7D32)
        MatchOutcome.OPPONENT_LEFT -> "outcome_opponent_left" to Color(0xFF00897B)
        MatchOutcome.DEFEAT -> "outcome_defeat" to Color(0xFFC62828)
        MatchOutcome.ABANDONED -> "outcome_abandoned" to Color(0xFFEF6C00)
        MatchOutcome.COMPLETED -> "outcome_completed" to Color(0xFF546E7A)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallBadge(text = modeLabel, backgroundColor = modeColor)
                SmallBadge(text = Locales.t(outcomeKey, language), backgroundColor = outcomeColor)
            }
            Text(text = formattedDate, color = Color.Gray, fontSize = 11.sp)
        }

        val scoreLine = if (entry.mode == GameMode.PVP && entry.opponentScore != null) {
            "${entry.score}  vs  ${entry.opponentScore}"
        } else {
            "${Locales.t("score", language)}: ${entry.score}"
        }
        Text(
            text = scoreLine,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "${Locales.t("history_lvl_short", language)} ${entry.level}  •  " +
                "${Locales.t("lines", language)}: ${entry.linesCleared}  •  " +
                "${Locales.t("history_ach_short", language)}: ${entry.achievementsUnlockedInGame}",
            color = Color.Gray,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun SmallBadge(text: String, backgroundColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Locales.t("exit_title", language)) },
        text = { Text(Locales.t("exit_msg", language)) },
        confirmButton = {
            TextButton(onClick = onSaveAndExit) {
                Text(Locales.t("save_and_exit", language), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onExitWithoutSaving) {
                Text(Locales.t("exit_no_save", language), color = Color.Red)
            }
        }
    )
}

@Composable
fun AchievementsDialog(
    achievements: List<Achievement>,
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Locales.t("achievements", language)) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(Locales.t("close", language))
            }
        },
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                items(achievements, key = { it.id }) { ach ->
                    val color = if (ach.isUnlocked) Color(0xFF4CAF50) else Color.DarkGray
                    val icon = if (ach.isUnlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = ach.title,
                                color = color,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = ach.description,
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    )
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Locales.t("settings", language)) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(Locales.t("close", language))
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Column {
                    Text("${Locales.t("volume", language)}: ${(volume * 100).toInt()}%")
                    Slider(
                        value = volume,
                        onValueChange = onVolumeChange,
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                            )
                        }
                    )
                }

                Column {
                    Text(Locales.t("theme", language))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        AppTheme.entries.forEach { appTheme ->
                            val title = Locales.t("theme_${appTheme.name.lowercase()}", language)
                            FilterChip(
                                selected = theme == appTheme,
                                onClick = { onThemeChange(appTheme) },
                                label = { Text(title) }
                            )
                        }
                    }
                }

                Column {
                    Text(Locales.t("lang", language))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        FilterChip(
                            selected = language == AppLanguage.EN,
                            onClick = { onLanguageChange(AppLanguage.EN) },
                            label = { Text("English") }
                        )
                        FilterChip(
                            selected = language == AppLanguage.RU,
                            onClick = { onLanguageChange(AppLanguage.RU) },
                            label = { Text("Русский") }
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = Color.Gray.copy(alpha = 0.3f)
                )

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = Locales.t("how_to_play", language),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    RuleRow(Icons.Rounded.TouchApp, Locales.t("rule_tap", language))
                    RuleRow(Icons.Rounded.SwipeLeft, Locales.t("rule_swipe_x", language))
                    RuleRow(Icons.Rounded.SwipeDown, Locales.t("rule_swipe_y", language))
                }
            }
        }
    )
}

@Composable
private fun RuleRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text = text, fontSize = 14.sp)
    }
}
