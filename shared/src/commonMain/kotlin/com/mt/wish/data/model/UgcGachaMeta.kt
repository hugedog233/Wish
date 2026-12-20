package com.mt.wish.data.model

/**
 * Bundled 千星奇域 (Genshin UGC) item lookup: zh-cn names, type, rank and bundled 144px icon
 * resource key. The catalog is synced manually from TeyvatGuide.
 */
internal object UgcGachaMeta {
    data class Item(
        val id: String,
        val name: String,
        val type: String,
        val rank: Int,
        val iconResourceKey: String,
    )

    private val catalog: Map<String, Item> by lazy {
        buildMap {
            for (line in UgcGachaMetaData.rows.lineSequence()) {
                val parts = line.split('|')
                if (parts.size != 5) continue
                val id = parts[0].trim()
                val name = parts[1].trim()
                val type = parts[2].trim()
                val rank = parts[3].trim().toIntOrNull() ?: 0
                val iconKey = parts[4].trim()
                if (id.isEmpty() || iconKey.isEmpty()) continue
                put(id, Item(id = id, name = name, type = type, rank = rank, iconResourceKey = iconKey))
            }
        }
    }

    private val nameToId: Map<String, String> by lazy {
        buildMap {
            for (item in catalog.values) {
                val key = normalizeName(item.name)
                if (key.isNotEmpty() && key !in this) put(key, item.id)
            }
        }
    }

    private fun normalizeName(raw: String): String =
        raw.trim().replace('\u00A0', ' ').replace(Regex("\\s+"), " ")

    fun localizedName(itemId: String): String? =
        catalog[itemId.trim()]?.name?.takeIf { it.isNotBlank() }

    fun typeLabel(itemId: String): String? =
        catalog[itemId.trim()]?.type?.takeIf { it.isNotBlank() }

    fun rank(itemId: String): Int? = catalog[itemId.trim()]?.rank?.takeIf { it > 0 }

    fun iconResourceKey(itemId: String): String? =
        catalog[itemId.trim()]?.iconResourceKey?.takeIf { it.isNotBlank() }

    fun resolveId(name: String?): String? {
        val key = normalizeName(name.orEmpty())
        if (key.isEmpty()) return null
        return nameToId[key]
    }

    fun repair(record: GachaRecord): GachaRecord {
        val itemId = record.itemId.takeIf { it.isNotBlank() } ?: resolveId(record.name)
        val resolved = if (itemId != null && itemId != record.itemId) record.copy(itemId = itemId) else record
        val item = catalog[resolved.itemId]
            ?: return resolved
        var next = resolved
        if (next.name.isNullOrBlank() && item.name.isNotBlank()) next = next.copy(name = item.name)
        if (next.itemType.isNullOrBlank() && item.type.isNotBlank()) next = next.copy(itemType = item.type)
        return next
    }
}
