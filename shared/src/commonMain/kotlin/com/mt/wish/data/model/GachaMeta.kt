package com.mt.wish.data.model

/**
 * Item ID / name lookup backed by the bundled metadata tables. Used to fill in legacy records
 * that were imported without `item_id` and to keep localized names consistent.
 */
object GachaMeta {
    private val giNameToId: Map<String, String> = buildReverse(GachaMetaData.giNames)
    private val hsrNameToId: Map<String, String> = buildReverse(GachaMetaData.hsrNames)


    private fun buildReverse(names: Map<String, String>): Map<String, String> = buildMap {
        for ((id, name) in names) {
            val key = normalizeName(name)
            if (key.isNotEmpty() && key !in this) put(key, id)
        }
    }

    private fun normalizeName(raw: String?): String =
        raw.orEmpty().trim().replace('\u00A0', ' ').replace(Regex("\\s+"), " ")

    fun localizedName(game: Game, itemId: String): String? = when (game) {
        Game.GENSHIN -> GachaMetaData.giNames[itemId]
        Game.STAR_RAIL -> GachaMetaData.hsrNames[itemId]
        Game.ZENLESS -> ZzzGachaMeta.localizedName(itemId)
    }

    fun resolveId(game: Game, name: String?): String? {
        if (game == Game.ZENLESS) return ZzzGachaMeta.resolveId(name)
        val key = normalizeName(name)
        if (key.isEmpty()) return null
        return when (game) {
            Game.GENSHIN -> giNameToId[key]
            Game.STAR_RAIL -> hsrNameToId[key]
            Game.ZENLESS -> null
        }
    }

    /** Official CDN icon URL for games whose icons are not bundled as app resources. */
    fun iconUrl(game: Game, itemId: String): String? = when (game) {
        Game.ZENLESS -> ZzzGachaMeta.iconUrl(itemId)
        else -> null
    }

    fun repair(game: Game, record: GachaRecord): GachaRecord {
        val resolvedId = record.itemId.takeIf { it.isNotBlank() }
            ?: resolveId(game, record.name)
            ?: return record
        if (resolvedId == record.itemId) return record
        return record.copy(itemId = resolvedId)
    }

    fun repair(game: Game, records: List<GachaRecord>): List<GachaRecord> {
        var changed = false
        val repaired = records.map { record ->
            val next = repair(game, record)
            if (next !== record) changed = true
            next
        }
        return if (changed) repaired else records
    }
}
