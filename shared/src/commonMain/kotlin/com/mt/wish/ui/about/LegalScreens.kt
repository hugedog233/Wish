package com.mt.wish.ui.about

import com.mt.wish.ui.components.pageScrollBar
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LegalDocumentScreen(
    sections: List<LegalSection>,
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
    SelectionContainer {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
            overscrollEffect = null,
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
        ) {
            items(sections.size, key = { index -> index }) { index ->
                val section = sections[index]
                Text(
                    text = section.title,
                    style = MiuixTheme.textStyles.headline1,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 16.dp),
                )
                Text(
                    text = section.body,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

private data class LicenseEntry(
    val title: String,
    val license: String,
    val url: String,
)

private val licenseEntries = listOf(
    LicenseEntry(
        title = "PizzaHelperUnited",
        license = "AGPL-3.0-or-later",
        url = "https://github.com/pizza-studio/PizzaHelperUnited/blob/main/LICENSE",
    ),
    LicenseEntry(
        title = "GachaMetaGenerator",
        license = "AGPL-3.0-or-later",
        url = "https://github.com/pizza-studio/GachaMetaGenerator",
    ),
    LicenseEntry(
        title = "HoYoGet-Next",
        license = "GPL-3.0",
        url = "https://github.com/VanillaNahida/HoYoGet-Next/blob/main/LICENSE",
    ),
    LicenseEntry(
        title = "TeyvatGuide",
        license = "MIT",
        url = "https://github.com/BTMuli/TeyvatGuide/blob/master/LICENSE",
    ),
    LicenseEntry(
        title = "TGAssistant",
        license = "MIT",
        url = "https://github.com/BTMuli/TGAssistant/blob/main/LICENSE",
    ),
    LicenseEntry(
        title = "Miuix",
        license = "Apache-2.0",
        url = "https://github.com/compose-miuix-ui/miuix",
    ),
    LicenseEntry(
        title = "Compose Multiplatform",
        license = "Apache-2.0",
        url = "https://github.com/JetBrains/compose-multiplatform/blob/master/LICENSE.txt",
    ),
    LicenseEntry(
        title = "Kotlin / kotlinx",
        license = "Apache-2.0",
        url = "https://github.com/JetBrains/kotlin/blob/master/license/LICENSE.txt",
    ),
    LicenseEntry(
        title = "Ktor Client",
        license = "Apache-2.0",
        url = "https://github.com/ktorio/ktor/blob/main/LICENSE",
    ),
    LicenseEntry(
        title = "OkHttp / Okio",
        license = "Apache-2.0",
        url = "https://github.com/square/okhttp/blob/master/LICENSE.txt",
    ),
    LicenseEntry(
        title = "AndroidX Room / SQLite",
        license = "Apache-2.0",
        url = "https://www.apache.org/licenses/LICENSE-2.0",
    ),
    LicenseEntry(
        title = "MMKV",
        license = "BSD-3-Clause",
        url = "https://github.com/Tencent/MMKV/blob/master/LICENSE.TXT",
    ),
    LicenseEntry(
        title = "QRose",
        license = "MIT",
        url = "https://github.com/alexzhirkevich/qrose",
    ),
)

@Composable
fun LicensesScreen(
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
    val uriHandler = LocalUriHandler.current
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item(key = "entries") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                licenseEntries.forEach { entry ->
                    ArrowPreference(
                        title = entry.title,
                        summary = entry.license,
                        onClick = {
                            runCatching { uriHandler.openUri(entry.url) }
                        },
                    )
                }
            }
        }
    }
}
