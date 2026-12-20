package com.mt.wish.data.model

/**
 * Zh-cn names and official CDN icon URLs for ZZZ gacha items.
 *
 * Agents (4-digit IDs) keep a predictable square-avatar URL, so new agents still resolve an icon
 * before the bundled catalog is refreshed. W-Engines and Bangboo (5-digit IDs) use hashed CDN
 * paths from the bundled catalog and need a metadata refresh when a new one ships.
 */
internal object ZzzGachaMeta {
    private const val AGENT_ID_MIN = 1000
    private const val AGENT_ID_MAX = 9999

    private data class Entry(val id: String, val name: String, val iconUrl: String)

    private val catalog: Map<String, Entry> by lazy {
        buildMap {
            for (line in ZzzGachaMetaData.rows.lineSequence()) {
                val parts = line.split('|')
                if (parts.size != 3) continue
                val id = parts[0].trim()
                val name = parts[1].trim()
                val iconUrl = parts[2].trim()
                if (id.isEmpty() || name.isEmpty()) continue
                put(id, Entry(id, name, iconUrl))
            }
        }
    }

    private val nameToId: Map<String, String> by lazy {
        buildMap {
            for (entry in catalog.values) {
                val key = normalizeName(entry.name)
                if (key.isNotEmpty() && key !in this) put(key, entry.id)
            }
        }
    }

    private fun normalizeName(raw: String): String =
        raw.trim().replace('\u00A0', ' ').replace(Regex("\\s+"), " ")

    fun localizedName(itemId: String): String? = catalog[itemId.trim()]?.name

    fun resolveId(name: String?): String? {
        val key = normalizeName(name.orEmpty())
        if (key.isEmpty()) return null
        return nameToId[key]
    }

    fun iconUrl(itemId: String): String? {
        val id = itemId.trim()
        if (id.isEmpty()) return null
        val catalogIcon = catalog[id]?.iconUrl
        if (!catalogIcon.isNullOrBlank()) return catalogIcon
        val numeric = id.toIntOrNull() ?: return null
        if (numeric in AGENT_ID_MIN..AGENT_ID_MAX) {
            return ZzzGachaMetaData.AGENT_ICON_TEMPLATE.replace("{id}", id)
        }
        return null
    }
}
