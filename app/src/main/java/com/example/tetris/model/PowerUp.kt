package com.example.tetris.model

import androidx.compose.ui.graphics.Color

enum class PowerUpCategory { ATTACK, BUFF }

enum class PowerUpType(
    val category: PowerUpCategory,
    val badge: String,
    val accentColor: Color,
    val titleKey: String,
    val descKey: String,
    val durationMs: Long = 0L
) {
    BOMB_PIECE(PowerUpCategory.ATTACK, "💥", Color(0xFFFF1744), "pu_bomb_piece", "pu_bomb_piece_desc"),
    METEOR_CLUTTER(PowerUpCategory.ATTACK, "☄", Color(0xFFFF6D00), "pu_meteor_clutter", "pu_meteor_clutter_desc"),
    CHAOS_SPIN(PowerUpCategory.ATTACK, "🌀", Color(0xFFD500F9), "pu_chaos_spin", "pu_chaos_spin_desc", 6000L),
    SWISS_CHEESE(PowerUpCategory.ATTACK, "🕳", Color(0xFFFF4081), "pu_swiss_cheese", "pu_swiss_cheese_desc"),
    TURBO_CURSE(PowerUpCategory.ATTACK, "⚡", Color(0xFFFF3D00), "pu_turbo_curse", "pu_turbo_curse_desc", 7000L),
    BLIND_NEXT(PowerUpCategory.ATTACK, "👁", Color(0xFF7C4DFF), "pu_blind_next", "pu_blind_next_desc", 8000L),
    QUAKE_SHIFT(PowerUpCategory.ATTACK, "〰", Color(0xFFFF9100), "pu_quake_shift", "pu_quake_shift_desc"),
    BOARD_SWAP(PowerUpCategory.ATTACK, "⇄", Color(0xFFE040FB), "pu_board_swap", "pu_board_swap_desc", 5000L),

    LINE_LASER(PowerUpCategory.BUFF, "━", Color(0xFF00E5FF), "pu_line_laser", "pu_line_laser_desc"),
    BLOCK_ZAP(PowerUpCategory.BUFF, "✦", Color(0xFF1DE9B6), "pu_block_zap", "pu_block_zap_desc"),
    SLOW_MO(PowerUpCategory.BUFF, "❄", Color(0xFF40C4FF), "pu_slow_mo", "pu_slow_mo_desc", 8000L),
    SCORE_BOOST(PowerUpCategory.BUFF, "$", Color(0xFFFFD600), "pu_score_boost", "pu_score_boost_desc"),
    SHIELD(PowerUpCategory.BUFF, "🛡", Color(0xFF00E676), "pu_shield", "pu_shield_desc"),
    GARBAGE_PURGE(PowerUpCategory.BUFF, "▲", Color(0xFF69F0AE), "pu_garbage_purge", "pu_garbage_purge_desc"),
    LUCKY_I_PIECE(PowerUpCategory.BUFF, "I", Color(0xFF18FFFF), "pu_lucky_i", "pu_lucky_i_desc");

    companion object {
        val attacks: List<PowerUpType> = entries.filter { it.category == PowerUpCategory.ATTACK }
        val buffs: List<PowerUpType> = entries.filter { it.category == PowerUpCategory.BUFF }

        fun fromAttackNameOrNull(name: String): PowerUpType? =
            attacks.firstOrNull { it.name == name }
    }
}

data class PiecePowerUp(
    val localRow: Int,
    val localCol: Int,
    val type: PowerUpType
)

enum class VisualEventKind(val badge: String, val accentColor: Color) {
    NONE("", Color.Transparent),
    ATTACK_HIT("💥", Color(0xFFFF1744)),
    SHIELD_BLOCK("🛡", Color(0xFF00E5FF)),
    BUFF_TRIGGER("✦", Color(0xFF00E676)),
    BOARD_SWAP("⇄", Color(0xFFE040FB)),
    QUAKE("〰", Color(0xFFFF9100)),
    LASER_CLEAR("━", Color(0xFF00E5FF)),
    LINE_CLEAR("★", Color(0xFFFFD600));

    companion object {
        fun fromNameOrNone(name: String): VisualEventKind =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

data class BoardEffectPulse(
    val id: Long,
    val kind: VisualEventKind,
    val accentColor: Color,
    val rowIndex: Int? = null
)

data class PowerUpBannerState(
    val id: Long,
    val text: String,
    val badge: String,
    val accentColor: Color,
    val subtitle: String = "",
    val isOutgoingAttack: Boolean = false
)
