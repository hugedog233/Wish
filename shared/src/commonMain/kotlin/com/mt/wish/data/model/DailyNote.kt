package com.mt.wish.data.model

import com.mt.wish.platform.nowMillis
import kotlinx.serialization.Serializable

@Serializable
data class NoteRow(
    val label: String,
    val text: String,
    val progress: Float? = null,
    val etaAt: Long? = null,
    val done: Boolean? = null,
)

@Serializable
data class Expedition(
    val iconUrl: String,
    val finishAt: Long? = null,
    val finished: Boolean,
    val name: String? = null,
)

@Serializable
data class DailyNote(
    val game: Game,
    val fetchedAt: Long,
    val staminaCurrent: Int,
    val staminaMax: Int,
    val staminaFullAt: Long?,
    val rows: List<NoteRow> = emptyList(),
    val expeditions: List<Expedition> = emptyList(),
    val source: String = "full",
) {
    val staminaProgress: Float
        get() = if (staminaMax <= 0) 0f else (staminaCurrent.toFloat() / staminaMax).coerceIn(0f, 1f)

    val staminaFull: Boolean get() = staminaCurrent >= staminaMax
}

@Serializable
data class CachedNote(
    val note: DailyNote,
    val profileUidWithGame: String,
    val rawJson: String? = null,
)

data class NoteFetchOutcome(
    val profile: Profile,
    val note: DailyNote?,
    val error: String?,
    val fetchedAt: Long = nowMillis(),
)
