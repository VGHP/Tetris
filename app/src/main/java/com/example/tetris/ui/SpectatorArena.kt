package com.example.tetris.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tetris.model.AppLanguage
import com.example.tetris.model.Locales
import com.example.tetris.model.OpponentState
import com.example.tetris.model.PowerUpType
import com.example.tetris.model.SpectatorViewMode
import com.example.tetris.model.ThemeColors
import com.example.tetris.ui.theme.NeonPalette

@Composable
fun SpectatorArena(
    opponents: List<OpponentState>,
    viewMode: SpectatorViewMode,
    spectatedUid: String?,
    language: AppLanguage,
    themeColors: ThemeColors,
    onChangeViewMode: (SpectatorViewMode) -> Unit,
    onSelectOpponent: (uid: String, switchToSingle: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val aliveOpponents = opponents.filter { it.alive && it.connected }
    val winner = if (aliveOpponents.size == 1 && opponents.size >= 2) aliveOpponents.first() else null

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "👁 ${Locales.t("spectate_title", language)}",
                color = Color(0xFF00E5FF),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SpectatorToggleChip(
                    selected = viewMode == SpectatorViewMode.SINGLE,
                    label = Locales.t("spectate_single", language),
                    accentColor = NeonPalette.Cyan,
                    onClick = { onChangeViewMode(SpectatorViewMode.SINGLE) }
                )
                SpectatorToggleChip(
                    selected = viewMode == SpectatorViewMode.ALL,
                    label = Locales.t("spectate_all", language),
                    accentColor = NeonPalette.Magenta,
                    onClick = { onChangeViewMode(SpectatorViewMode.ALL) }
                )
            }
        }

        if (winner != null) {
            Box(
                modifier = Modifier
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF2E7D32))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "🏆 ${Locales.t("spectate_winner", language)}: ${winner.displayName(language)} (${winner.score})",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        when (viewMode) {
            SpectatorViewMode.SINGLE -> {
                val activeOpp = opponents.firstOrNull { it.uid == spectatedUid } ?: opponents.firstOrNull()
                if (opponents.size > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp)
                    ) {
                        opponents.forEach { opp ->
                            val selected = opp.uid == activeOpp?.uid
                            val statusColor = if (opp.alive && opp.connected) Color(0xFF00E676) else Color(0xFFFF5252)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) Color(0x3300E5FF) else Color.Black.copy(alpha = 0.25f))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) Color(0xFF00E5FF) else themeColors.grid,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onSelectOpponent(opp.uid, false) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(statusColor))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${opp.displayName(language)} • ${opp.score}",
                                    color = themeColors.text,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                if (activeOpp != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeOpp.displayName(language),
                            color = Color(0xFF00E5FF),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${Locales.t("score", language)}: ${activeOpp.score}",
                            color = themeColors.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${Locales.t("lines", language)}: ${activeOpp.linesCleared}",
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                        if (activeOpp.shields > 0) {
                            Text(
                                text = "🛡×${activeOpp.shields}",
                                color = PowerUpType.SHIELD.accentColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        OpponentMiniBoard(
                            opponent = activeOpp,
                            themeColors = themeColors,
                            modifier = Modifier.fillMaxHeight().aspectRatio(16f / 24f)
                        )
                    }
                }
            }

            SpectatorViewMode.ALL -> {
                val topRow = opponents.take(2)
                val bottomRow = opponents.drop(2)

                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        topRow.forEach { opp ->
                            SpectatorBoardTile(
                                opponent = opp,
                                language = language,
                                themeColors = themeColors,
                                onClick = { onSelectOpponent(opp.uid, true) },
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }

                    if (bottomRow.isNotEmpty()) {
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            bottomRow.forEach { opp ->
                                SpectatorBoardTile(
                                    opponent = opp,
                                    language = language,
                                    themeColors = themeColors,
                                    onClick = { onSelectOpponent(opp.uid, true) },
                                    modifier = Modifier.fillMaxWidth(0.55f).fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpectatorBoardTile(
    opponent: OpponentState,
    language: AppLanguage,
    themeColors: ThemeColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAlive = opponent.alive && opponent.connected
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.25f))
            .border(1.dp, if (isAlive) themeColors.grid else Color(0x80FF5252), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isAlive) Color(0xFF00E676) else Color(0xFFFF5252))
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = opponent.displayName(language),
                    color = themeColors.text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "${opponent.score}",
                color = Color(0xFFFFD700),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            OpponentMiniBoard(
                opponent = opponent,
                themeColors = themeColors,
                modifier = Modifier.fillMaxHeight().aspectRatio(16f / 24f)
            )
        }
    }
}

@Composable
private fun SpectatorToggleChip(
    selected: Boolean,
    label: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) accentColor.copy(alpha = 0.25f) else NeonPalette.CardSurface)
            .border(1.2.dp, if (selected) accentColor else NeonPalette.BorderMuted, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else NeonPalette.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
