package com.mt.wish.ui.about

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.mt.wish.ui.PlatformBackHandler
import com.mt.wish.ui.WishPageFrame
import com.mt.wish.ui.components.LocalPageOverlayActive
import com.mt.wish.ui.components.LocalPageScrollBarHost
import com.mt.wish.ui.components.PageScrollBarHost
import com.mt.wish.ui.components.WishCheckboxRow
import com.mt.wish.ui.rememberAppExitAction
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * First-launch / re-consent legal gate. [pendingDocuments] contains only the documents whose
 * accepted version is behind the bundled version; the app content is not shown until each one is
 * checked.
 */
@Composable
fun LegalConsentScreen(
    pendingDocuments: List<RequiredLegalDocument>,
    isReconsent: Boolean,
    onAccept: (List<RequiredLegalDocument>) -> Unit,
) {
    val checked = remember(pendingDocuments) {
        mutableStateMapOf<String, Boolean>().apply {
            pendingDocuments.forEach { put(it.key, false) }
        }
    }
    var openDocument by remember { mutableStateOf<RequiredLegalDocument?>(null) }
    var accepting by remember { mutableStateOf(false) }
    val allChecked = pendingDocuments.isNotEmpty() && pendingDocuments.all { checked[it.key] == true }
    val exitApp = rememberAppExitAction()

    val document = openDocument
    if (document != null) {
        val listState = rememberLazyListState()
        val scrollBarHost = remember { PageScrollBarHost() }
        val overlayActive = remember { mutableStateOf(false) }
        PlatformBackHandler(enabled = true) { openDocument = null }
        // The consent gate lives outside WishContent, so it provides its own scroll-bar host;
        // without it WishPageFrame never sees the list state and the top bar stays unblurred.
        CompositionLocalProvider(
            LocalPageOverlayActive provides overlayActive,
            LocalPageScrollBarHost provides scrollBarHost,
        ) {
            WishPageFrame(
                title = document.title,
                scrollKey = "consent-document-${document.key}",
                showBack = true,
                onBack = { openDocument = null },
            ) { contentPadding, _, _ ->
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxSize(),
                    ) {
                        LegalDocumentScreen(
                            sections = document.sections,
                            listState = listState,
                            contentPadding = contentPadding,
                        )
                    }
                }
            }
        }
        return
    }

    val title = if (isReconsent) "协议已更新" else "欢迎使用 Wish"
    val summary = if (isReconsent) {
        "以下协议已更新：${pendingDocuments.joinToString("、") { "《${it.title}》" }}。使用本应用即代表你已阅读并接受更新后的协议；请阅读并勾选以下内容后继续，如不同意请关闭并停止使用本应用。"
    } else {
        "使用本应用即代表你已阅读并接受《用户协议》和《隐私政策》；请阅读并勾选以下内容后继续，如不同意请关闭并停止使用本应用。"
    }
    val backdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    // GlassDialog is hosted by the root Scaffold; the consent gate has no WishPageFrame, so it
    // supplies its own Scaffold to make the overlay host available.
    Scaffold(
        modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface),
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MiuixTheme.colorScheme.surface),
        ) {
            // Record only the plain surface; the dialog is a sibling so its glass never samples
            // its own recording layer.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.surface)
                    .layerBackdrop(backdrop),
            )
            GlassDialog(
                show = !accepting,
                onDismissRequest = {},
                onDismissFinished = {
                    if (accepting) onAccept(pendingDocuments)
                },
                backdrop = backdrop,
                title = title,
                summary = summary,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        pendingDocuments.forEach { document ->
                            val annotatedText = remember(document.key, document.title) {
                                buildAnnotatedString {
                                    append("我已阅读并同意")
                                    withLink(
                                        LinkAnnotation.Clickable(
                                            tag = document.key,
                                            linkInteractionListener = { openDocument = document },
                                        ),
                                    ) {
                                        append("《${document.title}》")
                                    }
                                }
                            }
                            WishCheckboxRow(
                                checked = checked[document.key] == true,
                                onCheckedChange = { checked[document.key] = it },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = annotatedText,
                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        GlassDialogButton(
                            onClick = exitApp,
                            modifier = Modifier.weight(1f),
                            pressedColor = androidx.compose.ui.graphics.Color.Transparent,
                        ) {
                            Text("关闭", style = MiuixTheme.textStyles.button)
                        }
                        GlassDialogButton(
                            onClick = {
                                if (allChecked && !accepting) accepting = true
                            },
                            enabled = allChecked && !accepting,
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Primary,
                            pressedColor = androidx.compose.ui.graphics.Color.Transparent,
                        ) {
                            Text("同意并继续", style = MiuixTheme.textStyles.button)
                        }
                    }
                }
            }
        }
    }
}

