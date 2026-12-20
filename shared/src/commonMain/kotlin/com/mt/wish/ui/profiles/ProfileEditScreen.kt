package com.mt.wish.ui.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.Profile
import com.mt.wish.ui.components.DialogMessage
import com.mt.wish.ui.components.Footnote
import com.mt.wish.ui.components.FormFieldCard
import com.mt.wish.ui.components.FormFieldRow
import com.mt.wish.ui.components.FormFieldValueRow
import com.mt.wish.ui.components.RetainedDialogState
import com.mt.wish.ui.components.TrackPageOverlay
import com.mt.wish.ui.components.pageScrollBar
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ProfileEditScreen(
    repository: WishRepository,
    profileId: String?,
    listState: LazyListState,
    contentPadding: PaddingValues,
    pageBackdrop: Backdrop,
    onOpenQrLogin: (String) -> Unit,
    onOpenAdvanced: (String) -> Unit,
    onDeleted: () -> Unit,
) {
    val profiles by repository.profiles.collectAsState()
    val existing = remember(profileId, profiles) {
        profileId?.let { id -> profiles.firstOrNull { it.id == id } }
    }

    val nameState = rememberTextFieldState(initialText = existing?.name.orEmpty())
    val game = existing?.game ?: Game.GENSHIN
    val hasCookie = existing?.cookie?.isNotBlank() == true
    var validating by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    val deleteDialogState = remember { RetainedDialogState<Profile>() }
    var deleteConfirmed by remember { mutableStateOf(false) }
    val dialogState = remember { RetainedDialogState<DialogMessage>() }
    TrackPageOverlay(deleteDialogState.visible || dialogState.visible)
    val scope = rememberCoroutineScope()

    fun showDialog(title: String, message: String) {
        dialogState.show(DialogMessage(title = title, message = message))
    }

    fun persistRemark() {
        val target = repository.profiles.value.firstOrNull { it.id == profileId } ?: return
        val nextName = nameState.text.toString().trim().ifEmpty { target.uid }
        if (target.name != nextName) {
            repository.saveProfile(target.copy(name = nextName).normalized())
        }
    }

    val trimmedRemark = nameState.text.toString().trim()
    LaunchedEffect(existing?.id, trimmedRemark) {
        val target = repository.profiles.value.firstOrNull { it.id == profileId } ?: return@LaunchedEffect
        val nextName = trimmedRemark.ifEmpty { target.uid }
        if (target.name != nextName) {
            delay(300)
            persistRemark()
        }
    }
    DisposableEffect(profileId) {
        onDispose { persistRemark() }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScrollBar(listState, contentPadding),
        overscrollEffect = null,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "remark") {
            FormFieldCard {
                FormFieldRow(
                    title = "备注名",
                    state = nameState,
                    placeholder = "可选",
                )
            }
        }

        item(key = "remark-note") {
            Footnote(
                text = "备注名修改会自动保存",
                listHorizontalPadding = 16.dp,
            )
        }

        item(key = "account-info-title") {
            SmallTitle(
                text = "账号信息",
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            )
        }

        item(key = "account-info") {
            FormFieldCard {
                FormFieldValueRow(title = "游戏", value = game.displayName)
                FormFieldValueRow(title = "UID", value = existing?.uid.orEmpty())
                FormFieldValueRow(title = "服务器", value = existing?.serverLabel.orEmpty())
            }
        }

        item(key = "login") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "登录状态",
                        summary = if (hasCookie) "已登录，点击重新扫码更新登录凭据" else "未登录，点击扫码登录",
                        onClick = { profileId?.let(onOpenQrLogin) },
                    )
                    ArrowPreference(
                        title = "测试动态读取",
                        summary = if (validating) "正在测试…" else "只检查当前登录是否有效，不改动本地数据",
                        enabled = !validating && !refreshing,
                        onClick = {
                            val target = existing
                            if (target == null) {
                                showDialog("无法测试", "找不到要测试的角色，请返回后重试")
                            } else if (!hasCookie) {
                                showDialog("无法测试", "请先登录米游社账号")
                            } else {
                                validating = true
                                scope.launch {
                                    val error = repository.validateProfile(target)
                                    validating = false
                                    if (error == null) {
                                        showDialog("测试成功", "当前登录有效，可以正常读取动态。")
                                    } else {
                                        showDialog("测试失败", error)
                                    }
                                }
                            }
                        },
                    )
                    ArrowPreference(
                        title = "刷新当前角色",
                        summary = if (refreshing) "正在刷新…" else "重新获取当前角色信息并刷新动态，不影响其他账号",
                        enabled = !validating && !refreshing && hasCookie,
                        onClick = {
                            existing?.let { target ->
                                refreshing = true
                                repository.refreshProfileRole(target) { result ->
                                    refreshing = false
                                    result.onSuccess {
                                        showDialog("刷新完成", "已刷新当前角色并更新动态数据。")
                                    }.onFailure { error ->
                                        showDialog("刷新失败", error.message ?: "请重试")
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }

        item(key = "advanced") {
            GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                ArrowPreference(
                    title = "高级选项",
                    summary = "手动填写 Cookie、设备指纹",
                    onClick = { profileId?.let(onOpenAdvanced) },
                )
            }
        }

        if (existing != null) {
            item(key = "actions") {
                GlassDialogButton(
                    onClick = {
                        deleteConfirmed = false
                        deleteDialogState.show(existing)
                    },
                    role = GlassDialogButtonRole.Destructive,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("删除该账号", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }

    GlassDialog(
        show = deleteDialogState.visible,
        onDismissRequest = deleteDialogState::dismiss,
        onDismissFinished = {
            if (!deleteDialogState.visible) {
                val confirmed = deleteConfirmed
                deleteConfirmed = false
                deleteDialogState.onDismissFinished()
                if (confirmed) onDeleted()
            }
        },
        backdrop = pageBackdrop,
        title = "删除账号？",
        summary = "将删除 ${deleteDialogState.content?.name.orEmpty()} 及其本地缓存的动态数据，此操作不可撤销。",
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassDialogButton(
                onClick = deleteDialogState::dismiss,
                modifier = Modifier.weight(1f),
            ) {
                Text("取消", style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = {
                    deleteDialogState.content?.let { repository.deleteProfile(it.id) }
                    deleteConfirmed = true
                    deleteDialogState.dismiss()
                },
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Destructive,
            ) {
                Text("删除", style = MiuixTheme.textStyles.button)
            }
        }
    }

    GlassDialog(
        show = dialogState.visible,
        onDismissRequest = dialogState::dismiss,
        onDismissFinished = dialogState::onDismissFinished,
        backdrop = pageBackdrop,
        title = dialogState.content?.title ?: "提示",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(dialogState.content?.message.orEmpty(), style = MiuixTheme.textStyles.body1)
            GlassDialogButton(
                onClick = dialogState::dismiss,
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text("知道了", style = MiuixTheme.textStyles.button)
            }
        }
    }
}
