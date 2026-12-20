package com.mt.wish.ui.today

import com.mt.wish.data.model.Game
import com.mt.wish.resources.Res
import com.mt.wish.resources.allDrawableResources
import org.jetbrains.compose.resources.DrawableResource

/** Bundled daily-note status icons. */
object NoteIcons {
    private val drawables by lazy { Res.allDrawableResources }

    fun stamina(game: Game): DrawableResource? = when (game) {
        Game.GENSHIN -> drawables["note_gi_note_resin"]
        Game.STAR_RAIL -> drawables["note_hsr_note_trailblaze_power"]
        Game.ZENLESS -> drawables["note_zzz_note_battery"]
    }

    fun secondaryStamina(game: Game): DrawableResource? = when (game) {
        Game.STAR_RAIL -> drawables["note_hsr_note_trailblaze_power_reserved"]
        Game.ZENLESS -> drawables["note_zzz_note_battery_backup"]
        Game.GENSHIN -> drawables["note_gi_note_resin_condensed"]
    }

    fun rowIcon(game: Game, label: String): DrawableResource? {
        val key = when (game) {
            Game.GENSHIN -> when (label) {
                "每日委托" -> "note_gi_note_daily_task"
                "洞天宝钱" -> "note_gi_note_teapot_coin"
                "周本树脂折扣" -> "note_gi_note_weekly_bosses"
                "参量质变仪" -> "note_gi_note_transformer"
                "探索派遣" -> "note_gi_note_expedition"
                else -> null
            }

            Game.STAR_RAIL -> when (label) {
                "每日实训" -> "note_hsr_note_daily_task"
                "模拟宇宙积分" -> "note_hsr_note_simulated_universe"
                "货币战争" -> "note_hsr_note_cosmic_strife"
                "历战余响" -> "note_hsr_note_weekly_bosses"
                "后备开拓力" -> "note_hsr_note_trailblaze_power_reserved"
                else -> null
            }

            Game.ZENLESS -> when (label) {
                "活跃度" -> "note_zzz_note_vitality"
                "录像店" -> "note_zzz_note_vhs_store"
                "刮刮卡" -> "note_zzz_note_scratch_card"
                "悬赏委托" -> "note_zzz_note_bounty"
                "调查点数" -> "note_zzz_note_investigation_points"
                else -> null
            }
        } ?: return null
        return drawables[key]
    }
}
