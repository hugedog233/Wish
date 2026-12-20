package com.mt.wish.ui.gacha

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Whether this platform can host the embedded cloud-gaming page and capture its requests. */
expect fun isCloudGachaSupported(): Boolean

/**
 * Embedded cloud-gaming browser used to capture a Genshin Impact or Star Rail wish-history link. The actual
 * reports any intercepted request/page URL; the caller validates it with [com.mt.wish.data.net.CloudGacha].
 */
@Composable
expect fun PlatformCloudGachaView(
    url: String,
    onUrlDetected: (String) -> Unit,
    modifier: Modifier = Modifier,
)
