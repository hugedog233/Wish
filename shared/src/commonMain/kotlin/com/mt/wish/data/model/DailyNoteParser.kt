package com.mt.wish.data.model

import com.mt.wish.platform.nowMillis
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Pure JSON parsing for miHoYo daily-note payloads. Kept free of Android and OkHttp types so the
 * whole mapping is covered by host JVM tests.
 */
class MiHoYoApiException(val retcode: Int, override val message: String) : Exception(message)

object DailyNoteParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseResponse(body: String): JsonElement {
        val root = try {
            json.parseToJsonElement(body).jsonObject
        } catch (e: Exception) {
            throw MiHoYoApiException(-1, "响应不是有效的 JSON")
        }
        val retcode = root.int("retcode") ?: -1
        val message = root.str("message").orEmpty()
        if (retcode != 0) {
            throw MiHoYoApiException(retcode, friendlyError(retcode, message))
        }
        return root["data"] ?: throw MiHoYoApiException(-1, "响应缺少 data 字段")
    }

    fun friendlyError(retcode: Int, rawMessage: String): String = when (retcode) {
        -100 -> "登录状态已失效，请重新扫码登录米游社账号"
        -101 -> "账号未登录或 Cookie 无效"
        10001 -> "登录状态已失效，请重新登录"
        10101 -> "尚未绑定该游戏角色，或今日便笺数据不可用"
        10102 -> "米游社账号未绑定该角色"
        1034 -> "触发了米哈游验证码（实人验证），请稍后再试"
        9999 -> "Cookie 无效或已过期"
        else -> if (rawMessage.isNotBlank()) "请求失败（$retcode）：$rawMessage" else "请求失败（$retcode）"
    }

    fun parseDailyNote(
        game: Game,
        data: JsonElement,
        fetchedAt: Long = nowMillis(),
        source: String = "full",
    ): DailyNote = when (game) {
        Game.GENSHIN -> parseGenshin(data.jsonObject, fetchedAt, source)
        Game.STAR_RAIL -> parseStarRail(data.jsonObject, fetchedAt)
        Game.ZENLESS -> parseZenless(data.jsonObject, fetchedAt)
    }

    private fun parseGenshin(root: JsonObject, fetchedAt: Long, source: String): DailyNote {
        val current = root.int("current_resin") ?: 0
        val max = root.int("max_resin") ?: 200
        val recoverySeconds = root.longOrString("resin_recovery_time")
        val fullAt = if (recoverySeconds != null && recoverySeconds > 0) fetchedAt + recoverySeconds * 1000 else null

        val rows = mutableListOf<NoteRow>()

        val totalTasks = root.int("total_task_num")
        val finishedTasks = root.int("finished_task_num")
        val extraReward = root.bool("is_extra_task_reward_received")
        if (totalTasks != null && finishedTasks != null) {
            val extra = when (extraReward) {
                true -> " · 额外奖励已领取"
                false -> " · 额外奖励未领取"
                null -> ""
            }
            rows += NoteRow(
                label = "每日委托",
                text = "$finishedTasks / $totalTasks$extra",
                progress = if (totalTasks > 0) finishedTasks.toFloat() / totalTasks else null,
                done = finishedTasks >= totalTasks && extraReward != false,
            )
        }

        val remainDiscount = root.int("remain_resin_discount_num")
        val totalDiscount = root.int("resin_discount_num_limit")
        if (remainDiscount != null && totalDiscount != null) {
            rows += NoteRow(
                label = "周本树脂折扣",
                text = "$remainDiscount / $totalDiscount",
                progress = if (totalDiscount > 0) remainDiscount.toFloat() / totalDiscount else null,
                done = remainDiscount == 0,
            )
        }

        val homeCoin = root.int("current_home_coin")
        val maxHomeCoin = root.int("max_home_coin")
        if (homeCoin != null && maxHomeCoin != null) {
            val recovery = root.longOrString("home_coin_recovery_time")
            val fullAtCoin = when {
                recovery != null && recovery > 0 -> fetchedAt + recovery * 1000
                else -> null
            }
            rows += NoteRow(
                label = "洞天宝钱",
                text = "$homeCoin / $maxHomeCoin",
                progress = if (maxHomeCoin > 0) homeCoin.toFloat() / maxHomeCoin else null,
                etaAt = fullAtCoin,
                done = homeCoin >= maxHomeCoin,
            )
        }

        root["transformer"]?.let { transformerElement ->
            val transformer = transformerElement.jsonObjectOrNull() ?: return@let
            val obtained = transformer.bool("obtained") ?: false
            val recovery = transformer["recovery_time"]?.jsonObjectOrNull()
            val reached = recovery?.bool("reached") ?: (obtained)
            val eta = if (reached) {
                null
            } else if (recovery != null) {
                val seconds = (recovery.int("Day") ?: 0) * 86400L +
                    (recovery.int("Hour") ?: 0) * 3600L +
                    (recovery.int("Minute") ?: 0) * 60L +
                    (recovery.int("Second") ?: 0)
                fetchedAt + seconds * 1000
            } else {
                null
            }
            rows += NoteRow(
                label = "参量质变仪",
                text = if (obtained) "可使用" else "冷却中",
                etaAt = eta,
                done = obtained,
            )
        }

        val expeditions = parseExpeditions(root, fetchedAt)
        val maxExpeditions = root.int("max_expedition_num") ?: expeditions.size
        if (expeditions.isNotEmpty()) {
            val finished = expeditions.count { it.finished }
            rows += NoteRow(
                label = "探索派遣",
                text = "$finished / ${expeditions.size} 已完成",
                progress = expeditions.size.takeIf { it > 0 }?.let { finished.toFloat() / it },
                done = finished == expeditions.size,
            )
        } else if (maxExpeditions > 0 && root.containsKey("max_expedition_num")) {
            rows += NoteRow(label = "探索派遣", text = "0 / $maxExpeditions", progress = 0f, done = false)
        }

        return DailyNote(
            game = Game.GENSHIN,
            fetchedAt = fetchedAt,
            staminaCurrent = current,
            staminaMax = max,
            staminaFullAt = fullAt,
            rows = rows,
            expeditions = expeditions,
            source = source,
        )
    }

    private fun parseExpeditions(root: JsonObject, fetchedAt: Long): List<Expedition> {
        val array = root["expeditions"]?.jsonArrayOrNull() ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element.jsonObjectOrNull() ?: return@mapNotNull null
            val icon = obj.str("avatar_side_icon") ?: return@mapNotNull null
            val status = obj.str("status")
            val remained = obj.longOrString("remained_time")
            val finished = status == "Finished" || (status == null && remained != null && remained <= 0L)
            Expedition(
                iconUrl = icon,
                finishAt = remained?.let { fetchedAt + it.coerceAtLeast(0L) * 1000 },
                finished = finished,
            )
        }
    }

    private fun parseStarRail(root: JsonObject, fetchedAt: Long): DailyNote {
        val current = root.int("current_stamina") ?: 0
        val max = root.int("max_stamina") ?: 300
        val recoverySeconds = root.longOrString("stamina_recover_time")
        val fullTs = root.long("stamina_full_ts")?.takeIf { it > 0 }
        val fullAt = when {
            recoverySeconds != null && recoverySeconds > 0 -> fetchedAt + recoverySeconds * 1000
            fullTs != null -> if (fullTs < 10_000_000_000L) fullTs * 1000 else fullTs
            else -> null
        }

        val rows = mutableListOf<NoteRow>()

        val trainCurrent = root.int("current_train_score")
        val trainMax = root.int("max_train_score")
        if (trainCurrent != null && trainMax != null) {
            val scale = if (trainMax >= 100 && trainMax % 100 == 0) 100 else 1
            rows += NoteRow(
                label = "每日实训",
                text = "${trainCurrent / scale} / ${trainMax / scale}",
                progress = if (trainMax > 0) trainCurrent.toFloat() / trainMax else null,
                done = trainCurrent >= trainMax,
            )
        }

        val rogueCurrent = root.int("current_rogue_score")
        val rogueMax = root.int("max_rogue_score")
        if (rogueCurrent != null && rogueMax != null) {
            rows += NoteRow(
                label = "模拟宇宙积分",
                text = "$rogueCurrent / $rogueMax",
                progress = if (rogueMax > 0) rogueCurrent.toFloat() / rogueMax else null,
                done = rogueCurrent >= rogueMax,
            )
        }

        val gridCurrent = root.int("grid_fight_weekly_cur")
        val gridMax = root.int("grid_fight_weekly_max")
        if (gridCurrent != null && gridMax != null) {
            rows += NoteRow(
                label = "货币战争",
                text = "$gridCurrent / $gridMax",
                progress = if (gridMax > 0) gridCurrent.toFloat() / gridMax else null,
                done = gridCurrent >= gridMax,
            )
        }

        val cocoonLeft = root.int("weekly_cocoon_cnt")
        val cocoonMax = root.int("weekly_cocoon_limit")
        if (cocoonLeft != null && cocoonMax != null) {
            rows += NoteRow(
                label = "历战余响",
                text = "$cocoonLeft / $cocoonMax",
                progress = if (cocoonMax > 0) cocoonLeft.toFloat() / cocoonMax else null,
                done = cocoonLeft == 0,
            )
        }

        val reserve = root.int("current_reserve_stamina")
        if (reserve != null) {
            val reserveFull = root.bool("is_reserve_stamina_full") ?: false
            rows += NoteRow(
                label = "后备开拓力",
                text = "$reserve / 2400" + if (reserveFull) " · 已满" else "",
                progress = (reserve.toFloat() / 2400f).coerceIn(0f, 1f),
                done = reserveFull,
            )
        }

        return DailyNote(
            game = Game.STAR_RAIL,
            fetchedAt = fetchedAt,
            staminaCurrent = current,
            staminaMax = max,
            staminaFullAt = fullAt,
            rows = rows,
        )
    }

    private fun parseZenless(root: JsonObject, fetchedAt: Long): DailyNote {
        val energy = root["energy"]?.jsonObjectOrNull()
        val progress = energy?.get("progress")?.jsonObjectOrNull()
        val current = progress?.int("current") ?: 0
        val max = progress?.int("max") ?: 240
        val restore = energy?.longOrString("restore") ?: 0L
        val fullAt = if (restore > 0) fetchedAt + restore * 1000 else null

        val rows = mutableListOf<NoteRow>()

        val vitality = root["vitality"]?.jsonObjectOrNull()
        val vitalityCurrent = vitality?.int("current")
        val vitalityMax = vitality?.int("max")
        if (vitalityCurrent != null && vitalityMax != null) {
            val scale = if (vitalityMax >= 100) 100 else 1
            val scaledCurrent = vitalityCurrent / scale
            val scaledMax = vitalityMax / scale
            rows += NoteRow(
                label = "活跃度",
                text = "$scaledCurrent / $scaledMax",
                progress = if (vitalityMax > 0) vitalityCurrent.toFloat() / vitalityMax else null,
                done = vitalityCurrent >= vitalityMax,
            )
        }

        val vhsState = root.str("video_store_state")
            ?: root["vhs_sale"]?.jsonObjectOrNull()?.str("sale_state")
        if (vhsState != null) {
            val label = when (vhsState) {
                "SaleStateDone" -> "收益可领取"
                "SaleStateDoing" -> "营业中"
                "SaleStateNo" -> "待营业"
                else -> vhsState
            }
            rows += NoteRow(
                label = "录像店",
                text = label,
                done = vhsState == "SaleStateDone",
            )
        }

        val hollowZero = root["hollow_zero"]?.jsonObjectOrNull() ?: root
        val bounty = hollowZero["bounty_commission"]?.jsonObjectOrNull()
        if (bounty != null) {
            val num = bounty.int("num") ?: 0
            val total = bounty.int("total") ?: 0
            rows += NoteRow(
                label = "悬赏委托",
                text = "$num / $total",
                progress = if (total > 0) num.toFloat() / total else null,
                done = total > 0 && num >= total,
            )
        }
        val survey = hollowZero["survey_points"]?.jsonObjectOrNull()
        if (survey != null) {
            val num = survey.int("num") ?: 0
            val total = survey.int("total") ?: 0
            rows += NoteRow(
                label = "调查点数",
                text = "$num / $total",
                progress = if (total > 0) num.toFloat() / total else null,
                done = survey.bool("is_max_level") ?: (total > 0 && num >= total),
            )
        }

        val cardSign = root.str("card_sign")
        if (cardSign != null) {
            val done = cardSign.contains("Done")
            rows += NoteRow(label = "刮刮卡", text = if (done) "已完成" else "未完成", done = done)
        }

        return DailyNote(
            game = Game.ZENLESS,
            fetchedAt = fetchedAt,
            staminaCurrent = current,
            staminaMax = max,
            staminaFullAt = fullAt,
            rows = rows,
        )
    }
}

internal fun JsonObject.int(key: String): Int? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    return primitive.intOrNull ?: primitive.contentOrNull?.toIntOrNull()
}

internal fun JsonObject.long(key: String): Long? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    return primitive.longOrNull ?: primitive.contentOrNull?.toLongOrNull()
}

internal fun JsonObject.longOrString(key: String): Long? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    return primitive.longOrNull ?: primitive.contentOrNull?.trim()?.toLongOrNull()
}

internal fun JsonObject.bool(key: String): Boolean? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    return primitive.booleanOrNull ?: when (primitive.contentOrNull?.lowercase()) {
        "true", "1" -> true
        "false", "0" -> false
        else -> null
    }
}

internal fun JsonObject.str(key: String): String? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    return primitive.contentOrNull
}

internal fun JsonObject.obj(key: String): JsonObject? = this[key]?.jsonObjectOrNull()

internal fun JsonElement.jsonObjectOrNull(): JsonObject? = runCatching { jsonObject }.getOrNull()

internal fun JsonElement.jsonArrayOrNull() = runCatching { jsonArray }.getOrNull()
