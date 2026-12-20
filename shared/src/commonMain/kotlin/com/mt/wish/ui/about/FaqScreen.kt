package com.mt.wish.ui.about

import com.mt.wish.ui.components.pageScrollBar
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class FaqItem(val title: String, val body: String)

private val faqItems = listOf(
    FaqItem(
        title = "使用 Wish 是否安全？会不会导致游戏账号异常？",
        body = "Wish 不会注入或修改游戏进程，也不会代替你在游戏内执行操作；登录通过米游社扫码完成（或在高级选项中手动填写 Cookie），这些凭据仅用于请求米哈游官方接口并保存在本机。Wish 本身是开源项目，登录、数据请求和本地存储等实现都可以在源码中查看。需要注意的是，Wish 是社区非官方客户端，开发者无法对第三方工具的使用风险或账号处罚作出保证，请在使用前自行评估并遵守游戏用户协议。",
    ),
    FaqItem(
        title = "Wish 的账号登录是怎么工作的？",
        body = "Wish 的登录通过米游社 App 扫码完成：应用生成二维码并轮询扫码状态，确认后由米游社接口换取登录凭据（Cookie），不会接触或保存你的米游社账号密码。你也可以在「添加账号 > 高级选项」里手动填写已有 Cookie。登录成功后，应用只获取你选择的游戏角色并保存对应的 UID 与登录凭据，用于向官方接口读取数据；凭据仅保存在本机，不会发送给开发者或第三方。Wish 是开源应用，扫码登录与凭据处理流程可以在源码中核对。",
    ),
    FaqItem(
        title = "Wish 会获取哪些数据？数据从哪里来？",
        body = "登录后，Wish 会直接使用本机保存的 Cookie 或 UID 向米哈游接口请求实时动态、角色信息、抽卡记录和版本活动等内容；今日材料来自应用内置的素材轮换数据，角色头像还可能按 UID 通过公开档案镜像获取。这些请求由你的设备直接发往对应官方接口或公开镜像，Wish 自身不设有服务器，也不会收集或上传你的账号凭据与抽卡记录。Wish 是开源应用，数据请求与解析逻辑可以在源码中查看。官方接口和镜像服务仍会按其自身规则处理收到的请求信息。",
    ),
    FaqItem(
        title = "为什么实时动态、活动或抽卡数据有时获取失败？",
        body = "这些数据都依赖米游社和游戏官方接口。版本更新、接口维护、请求过于频繁、登录凭据过期或网络波动时，都可能暂时无法读取或返回不完整数据；账号头像等补充信息来自公开档案镜像，也可能受隐私设置或镜像维护影响。界面会尽量保留上一次的缓存结果，并在后续刷新时重试，但不保证数据始终实时、完整或准确。",
    ),
    FaqItem(
        title = "Wish 与原版是什么关系？",
        body = "Wish 是基于 PizzaHelperUnited（披萨小助手 / 拿铁小助手）移植并面向 Android 与桌面端（Windows、macOS、Linux）重新适配的社区客户端，延续了原项目的功能设计、数据格式以及部分素材与算法；原项目的代码、素材和文档版权归原作者及贡献者所有，Wish 保留其署名与开源许可说明（见「关于 Wish」中的开源信息），Wish 自身也是开源项目。Wish 不是原项目的官方版本，支持平台、数据同步方式、功能范围和交互细节也可能与原版存在差异，请以 Wish 当前版本为准。Wish 与米哈游、HoYoverse 没有任何关联，应用按现状提供，不对因接口变化、数据错误、功能不可用或使用本应用造成的任何损失作出担保或承担责任。",
    ),
    FaqItem(
        title = "支持哪些账号和服务器？",
        body = "Wish 支持米游社账号（原神、崩坏：星穹铁道、绝区零），不支持 HoYoLAB 或国际服账号。登录方式为米游社 App 扫码登录，也可以在「添加账号 > 高级选项」里手动填写 Cookie。",
    ),
    FaqItem(
        title = "本地数据保存在哪里？",
        body = "账号 Cookie、UID、抽卡记录、缓存和设置只保存在本机数据库中，不会同步到云端。Wish 是开源应用，本地存储相关实现可以在源码中查看。卸载应用或清除应用数据会删除本地记录，建议先在抽卡记录里导出备份。",
    ),
    FaqItem(
        title = "为什么实时动态获取失败？",
        body = "实时动态依赖米游社 Cookie 和对应角色的角色信息。请先确认该角色已在米游社 App 登录并绑定，然后尝试「测试动态读取」或重新扫码登录；米游社接口维护或请求过于频繁时也可能暂时失败，稍后再试即可。",
    ),
    FaqItem(
        title = "抽卡记录怎么获取？",
        body = "在「获取抽卡记录」里可以选择快速获取、使用链接获取或从文件获取。快速获取会区分原神、千星奇域、绝区零和星穹铁道，其中千星奇域使用已登录的原神账号生成颂愿记录链接；星穹铁道账号直取只有五星记录。云游戏获取链接入口只在 Android 和 iOS 显示，原神云游戏中可同时探测普通祈愿和千星奇域颂愿链接。链接具有时效性，过期后需要重新获取。",
    ),
    FaqItem(
        title = "星穹铁道快速获取为什么只有五星记录？",
        body = "星穹铁道账号直取仅包含五星跃迁记录与垫数，不包含三星、四星记录；如果需要完整记录，建议使用云游戏或链接获取。",
    ),
    FaqItem(
        title = "云游戏获取链接怎么使用？",
        body = "在「获取抽卡记录」选择原神、千星奇域或星穹铁道后打开「通过云游戏获取链接」，进入云游戏并打开对应的祈愿、颂愿或跃迁历史记录页面。检测到抽卡链接时会弹出确认，选择使用链接即可直接进入获取准备页，不会填入手动链接输入框；原神普通祈愿和千星奇域链接走同一个入口。",
    ),
    FaqItem(
        title = "抽卡记录导入导出支持哪些格式？",
        body = "支持导入 UIGF v4.2（含千星奇域 hk4e_ugc）、UIGF v4.1、SRGF v1.0 和 GIGF（UIGF v2/v3）JSON 文件；导出可选 UIGF v4.2 或 UIGF v4.1，其中 UIGF v4.1 不包含千星奇域记录。导入时遇到重复记录可选择「保留本地记录」或「用新数据覆盖」；不支持 GIGF XLSX、旧版 PLIST 或 Snap Hutao 数据库导入。",
    ),
    FaqItem(
        title = "今日材料的日期怎么切换？",
        body = "打开「今日材料」页面，点击右上角的日期按钮即可切换 周日、周一＆四、周二＆五、周三＆六。材料按北京时间每天 04:00 更新，周日所有素材副本均开放。",
    ),
    FaqItem(
        title = "账号头像为什么没有显示？",
        body = "应用会根据角色信息从公开档案镜像获取头像并缓存在本地；如果对方设置了隐私或镜像接口暂时不可用，可能会显示默认头像。进入「账号管理」或刷新当前角色时会重新尝试获取。",
    ),
    FaqItem(
        title = "如何清理缓存或删除本地数据？",
        body = "在「今日页面管理」里可以清除本地缓存的今日动态；抽卡记录可以在「管理抽卡记录」中按抽卡人清除，不再被记录的抽卡图标会自动从图片缓存中清理；删除账号时对应头像和动态图片也会自动清理；版本活动缓存会在过期后自动更新。删除账号会移除对应的本地账号及其缓存。",
    ),
)

@Composable
fun FaqScreen(
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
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
        items(faqItems.size, key = { index -> index }) { index ->
            val item = faqItems[index]
            FaqSection(title = item.title, body = item.body)
        }
    }
}

@Composable
private fun FaqSection(title: String, body: String) {
    Text(
        text = title,
        style = MiuixTheme.textStyles.headline1,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 16.dp),
    )
    Text(
        text = body,
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier.padding(top = 6.dp),
    )
}
