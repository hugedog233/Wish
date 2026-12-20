package com.mt.wish.data.net

import com.mt.wish.data.model.Game

/**
 * Cloud gaming capture helpers for Genshin Impact (including 千星奇域颂愿 `getBeyondGachaLog`) and
 * Star Rail wish-history links: any request URL on the CN official hosts that contains both
 * `gacha` and `authkey` is a wish-history link.
 */
object CloudGacha {
    const val GENSHIN_URL: String = "https://ys.mihoyo.com/cloud/#/"
    const val STAR_RAIL_URL: String = "https://sr.mihoyo.com/cloud/#/"

    private val linkRegex = Regex(
        pattern = "https://(?:(?:webstatic(?:-sea)?|hk4e-api(?:-os)?|api(?:-os)?-takumi|gs|" +
            "public-operation-(?:hk4e|hkrpg|nap))\\.mihoyo\\.com\\S*gacha\\S*authkey\\S*)",
        option = RegexOption.IGNORE_CASE,
    )

    fun cloudUrl(game: Game): String? = when (game) {
        Game.GENSHIN -> GENSHIN_URL
        Game.STAR_RAIL -> STAR_RAIL_URL
        Game.ZENLESS -> null
    }

    /** Extracts a CN wish-history link with `authkey` from a request URL or page text. */
    fun extractLink(text: String): String? = linkRegex.find(text)?.value
}
