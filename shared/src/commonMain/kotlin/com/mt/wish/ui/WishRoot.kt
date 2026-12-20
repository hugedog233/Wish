package com.mt.wish.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.mt.wish.data.WishRepository
import com.mt.wish.data.model.Game
import com.mt.wish.data.model.GiMaterials
import com.mt.wish.data.model.TodayPageMode
import com.mt.wish.data.model.orderTodayGamesByProfiles
import com.mt.wish.platform.isDesktopPlatform
import com.mt.wish.ui.about.AboutScreen
import com.mt.wish.ui.about.FaqScreen
import com.mt.wish.ui.about.LegalConsentScreen
import com.mt.wish.ui.about.LegalDocumentScreen
import com.mt.wish.ui.about.LegalDocuments
import com.mt.wish.ui.about.LicensesScreen
import com.mt.wish.ui.components.LocalPageOverlayActive
import com.mt.wish.ui.components.LocalPageScrollBarHost
import com.mt.wish.ui.components.LocalPageScrollBehavior
import com.mt.wish.ui.components.LocalPageScrollKey
import com.mt.wish.ui.components.PageScrollBarHost
import com.mt.wish.ui.components.RemoteImageLoader
import com.mt.wish.ui.components.rememberIsWideScreen
import com.mt.wish.ui.components.rememberShouldExpandNavigationRail
import com.mt.wish.ui.components.WishSegmentedTabRow
import com.mt.wish.ui.events.EventDetailScreen
import com.mt.wish.ui.events.EventsScreen
import com.mt.wish.ui.gacha.CloudGachaScreen
import com.mt.wish.ui.gacha.GachaBigChartScreen
import com.mt.wish.ui.gacha.GachaDetailListScreen
import com.mt.wish.ui.gacha.GachaExportScreen
import com.mt.wish.ui.gacha.GachaFetchProgressScreen
import com.mt.wish.ui.gacha.GachaFetchReadyScreen
import com.mt.wish.ui.gacha.GachaFetchResultScreen
import com.mt.wish.ui.gacha.GachaFetchScreen
import com.mt.wish.ui.gacha.GachaImportScreen
import com.mt.wish.ui.gacha.GachaManagementScreen
import com.mt.wish.ui.gacha.GachaScreen
import com.mt.wish.ui.gacha.rememberGachaUiState
import com.mt.wish.ui.materials.MaterialsScreen
import com.mt.wish.ui.profiles.AccountRoleSelectScreen
import com.mt.wish.ui.profiles.AddProfileScreen
import com.mt.wish.ui.profiles.AdvancedOptionsScreen
import com.mt.wish.ui.profiles.PendingAccountLogin
import com.mt.wish.ui.profiles.ProfileEditAdvancedScreen
import com.mt.wish.ui.profiles.ProfileEditScreen
import com.mt.wish.ui.profiles.ProfileManagerScreen
import com.mt.wish.ui.profiles.ProfileQrLoginScreen
import com.mt.wish.ui.settings.SettingsScreen
import com.mt.wish.ui.settings.TodayPageManagementScreen
import com.mt.wish.ui.settings.UpdateSettingsScreen
import com.mt.wish.ui.theme.WishTheme
import com.mt.wish.ui.update.UpdateManager
import com.mt.wish.ui.update.UpdatePromptDialog
import com.mt.wish.ui.today.TodayScreen
import com.mt.wish.ui.utils.UtilsScreen
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AccountsSync
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.All
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.VerticalSplit
import top.yukonga.miuix.kmp.icon.symbol.Weeks
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride

@Serializable
sealed interface WishRoute : NavKey {
    @Serializable
    data object Main : WishRoute

    @Serializable
    data object Profiles : WishRoute
    data object TodayPageManagement : WishRoute

    @Serializable
    data class ProfileEdit(val profileId: String?) : WishRoute

    @Serializable
    data class ProfileQrLogin(val profileId: String) : WishRoute

    @Serializable
    data class ProfileAdvancedEdit(val profileId: String) : WishRoute

    @Serializable
    data object ProfileAdvanced : WishRoute

    @Serializable
    data class AccountRoleSelect(val fromCookieInput: Boolean = false) : WishRoute

    @Serializable
    data object Gacha : WishRoute

    @Serializable
    data object GachaFetch : WishRoute
    data object GachaFetchReady : WishRoute
    data object GachaFetchProgress : WishRoute
    data object GachaFetchResult : WishRoute

    @Serializable
    data class CloudGacha(val game: Game) : WishRoute

    @Serializable
    data object GachaExport : WishRoute

    @Serializable
    data object GachaImport : WishRoute

    @Serializable
    data object GachaDetailList : WishRoute

    @Serializable
    data object GachaBigChart : WishRoute

    @Serializable
    data object GachaManagement : WishRoute

    @Serializable
    data object Materials : WishRoute

    @Serializable
    data object Events : WishRoute

    @Serializable
    data class EventDetail(val game: String, val eventId: Int) : WishRoute

    @Serializable
    data object Faq : WishRoute

    @Serializable
    data object UserAgreement : WishRoute

    @Serializable
    data object PrivacyPolicy : WishRoute

    @Serializable
    data object Licenses : WishRoute

    @Serializable
    data object UpdateSettings : WishRoute

    @Serializable
    data object About : WishRoute
}

// `NavTransitions.MiuixDefault` leaves swipe-to-dismiss opt-in; this wrapper keeps the same visual
// preset and declaration-derived motion while enabling the LTR back swipe. Routes that replace the
// transition (EventDetail's Expansion) must declare `swipeDismiss` on their own entry.
private val WishPageTransition = object : NavTransition {
    override val dismissDirection: NavSwipeDirection = NavSwipeDirection.LeftToRight
    override val opaqueDepth: Float get() = NavTransitions.MiuixDefault.opaqueDepth
    override val motion: NavMotion get() = NavTransitions.MiuixDefault.motion

    override fun Modifier.transformEntry(scope: NavTransitionScope): Modifier =
        with(NavTransitions.MiuixDefault) { transformEntry(scope) }

    override fun Modifier.transformContent(scope: NavTransitionScope): Modifier =
        with(NavTransitions.MiuixDefault) { transformContent(scope) }

    override fun handlesCornerClip(scope: NavTransitionScope): Boolean =
        NavTransitions.MiuixDefault.handlesCornerClip(scope)

    override fun scrimFraction(scope: NavTransitionScope): Float =
        NavTransitions.MiuixDefault.scrimFraction(scope)
}

@Composable
fun WishRoot(
    repository: WishRepository,
    appVersion: String,
) {
    val settings by repository.settings.collectAsState()
    val pendingLegal = LegalDocuments.pendingDocuments(
        acceptedUserAgreementVersion = settings.acceptedUserAgreementVersion,
        acceptedPrivacyPolicyVersion = settings.acceptedPrivacyPolicyVersion,
    )
    val updatePlatform = rememberUpdatePlatformActions()
    val updateManager = remember(repository, appVersion, updatePlatform) {
        UpdateManager(repository = repository, appVersion = appVersion, platform = updatePlatform)
    }
    DisposableEffect(updateManager) {
        onDispose { updateManager.close() }
    }
    LaunchedEffect(updateManager, pendingLegal.isEmpty()) {
        updateManager.onConsentChanged()
        if (pendingLegal.isEmpty()) updateManager.onForeground()
    }
    LaunchedEffect(updateManager, updatePlatform) {
        updatePlatform.updateOpenRequests.collect {
            updateManager.onNotificationOpened()
        }
    }
    WishTheme(settings = settings) {
        if (pendingLegal.isNotEmpty()) {
            LegalConsentScreen(
                pendingDocuments = pendingLegal,
                isReconsent = settings.acceptedUserAgreementVersion > 0 ||
                    settings.acceptedPrivacyPolicyVersion > 0,
                onAccept = { accepted ->
                    repository.updateSettings { current ->
                        accepted.fold(current) { updated, document ->
                            when (document.key) {
                                LegalDocuments.USER_AGREEMENT_KEY ->
                                    updated.copy(acceptedUserAgreementVersion = document.version)
                                LegalDocuments.PRIVACY_POLICY_KEY ->
                                    updated.copy(acceptedPrivacyPolicyVersion = document.version)
                                else -> updated
                            }
                        }
                    }
                },
            )
        } else {
            WishContent(repository = repository, appVersion = appVersion, updateManager = updateManager)
        }
    }
}

@OptIn(ExperimentalScrollBarApi::class)
@Composable
private fun WishContent(
    repository: WishRepository,
    appVersion: String,
    updateManager: UpdateManager,
) {
    val settings by repository.settings.collectAsState()
    val refreshingAll by repository.refreshingAll.collectAsState()
    val eventsState by repository.events.collectAsState()
    val profiles by repository.profiles.collectAsState()

    val railBackdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val surfaceBackdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val pageScrollHost = remember { PageScrollBarHost() }

    // Main tabs use a HorizontalPager with spring navigation and snap fling; the selected index
    // updates immediately while the pager settles.
    val initialTab = remember { settings.lastTab.coerceIn(0, 2) }
    val pagerState = rememberPagerState(initialPage = initialTab, pageCount = { 3 })
    val tabPagerState = rememberTabPagerState(pagerState)
    LaunchedEffect(tabPagerState) {
        snapshotFlow { pagerState.currentPage }.collect { tabPagerState.syncPage() }
    }
    val tab = tabPagerState.selectedTab
    LaunchedEffect(tab) {
        repository.updateSettings { current ->
            val withTab = if (current.lastTab == tab) current else current.copy(lastTab = tab)
            if (tab == 0) {
                val normalized = withTab.normalizedToday()
                normalized.copy(todayGameFilter = normalized.todayDefaultGame)
            } else {
                withTab
            }
        }
    }

    val backStack = rememberNavBackStack<WishRoute>(WishRoute.Main)
    val currentRoute = backStack.last() as WishRoute

    val push: (WishRoute) -> Unit = { route -> if (route !in backStack) backStack.add(route) }
    val pop: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
    var showAddMenu by remember { mutableStateOf(false) }
    val addMenuAnchor = rememberGlassPopupAnchor()
    var showGachaMenu by remember { mutableStateOf(false) }
    val gachaMenuAnchor = rememberGlassPopupAnchor()
    var showMaterialsDateMenu by remember { mutableStateOf(false) }
    val materialsDateMenuAnchor = rememberGlassPopupAnchor()
    val menuBackdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val isAddRoute = currentRoute is WishRoute.ProfileEdit && currentRoute.profileId == null
    val showGachaActions = currentRoute == WishRoute.Gacha
    val showMaterialsDateActions = currentRoute == WishRoute.Materials
    LaunchedEffect(currentRoute, tab) {
        if (!isAddRoute) showAddMenu = false
        if (!showGachaActions) showGachaMenu = false
        if (!showMaterialsDateActions) showMaterialsDateMenu = false
    }
    val closeAddFlow: () -> Unit = {
        while (backStack.size > 1) {
            when (val top = backStack.lastOrNull()) {
                is WishRoute.AccountRoleSelect,
                is WishRoute.ProfileAdvanced -> backStack.removeAt(backStack.lastIndex)

                is WishRoute.ProfileEdit -> {
                    if (top.profileId == null) {
                        backStack.removeAt(backStack.lastIndex)
                    } else {
                        break
                    }
                }

                else -> break
            }
        }
    }
    val closeProfileStatusFlow: () -> Unit = {
        while (backStack.size > 1) {
            val top = backStack.lastOrNull()
            if (top is WishRoute.ProfileQrLogin || top is WishRoute.ProfileEdit) {
                backStack.removeAt(backStack.lastIndex)
            } else {
                break
            }
        }
    }
    val popGachaFetchToUrl: () -> Unit = {
        while (backStack.size > 1) {
            val top = backStack.lastOrNull()
            if (top is WishRoute.GachaFetchResult ||
                top is WishRoute.GachaFetchProgress ||
                top is WishRoute.GachaFetchReady
            ) {
                backStack.removeAt(backStack.lastIndex)
            } else {
                break
            }
        }
    }
    val popGachaFetchAll: () -> Unit = {
        while (backStack.size > 1) {
            val top = backStack.lastOrNull()
            if (top is WishRoute.GachaFetchResult ||
                top is WishRoute.GachaFetchProgress ||
                top is WishRoute.GachaFetchReady ||
                top is WishRoute.GachaFetch
            ) {
                backStack.removeAt(backStack.lastIndex)
            } else {
                break
            }
        }
    }
    PlatformBackHandler(enabled = currentRoute == WishRoute.Main && tab != 0) {
        tabPagerState.selectTab(0)
    }

    val todayList = rememberLazyListState()
    val utilsList = rememberLazyListState()
    val settingsList = rememberLazyListState()
    val materialsList = rememberLazyListState()
    val gachaUiState = rememberGachaUiState()
    // Swipe and system back share NavDisplay's onBack, so route-specific back work belongs here
    // instead of only in the top-bar button.
    val handleBack: () -> Unit = {
        when (backStack.lastOrNull()) {
            is WishRoute.GachaFetchProgress -> {
                repository.cancelGachaFetch()
                pop()
            }

            is WishRoute.GachaFetchResult -> popGachaFetchToUrl()

            is WishRoute.CloudGacha -> {
                gachaUiState.cloudDetectedUrl = null
                pop()
            }

            else -> pop()
        }
    }
    var pendingAccountLogin by remember { mutableStateOf<PendingAccountLogin?>(null) }
    var materialsIsWeapon by remember { mutableStateOf(false) }
    var materialsSelectedGroup by remember { mutableStateOf<Int?>(GiMaterials.todayGroup()) }

    val todayOrderedGames = remember(profiles) { orderTodayGamesByProfiles(profiles) }
    val todayVisibleScopeNames = remember(settings.todayHiddenGames) {
        settings.visibleTodayGames.map { it.name }.toSet()
    }
    val todayPageMode = settings.resolvedTodayPageMode
    val todayEnabledGamePages = remember(
        todayOrderedGames,
        todayPageMode,
        todayVisibleScopeNames,
    ) {
        if (todayPageMode == TodayPageMode.ALL_ONLY) {
            emptyList()
        } else {
            todayOrderedGames.filter { it.name in todayVisibleScopeNames }
        }
    }
    val todayPageOptions: List<Game?> = remember(todayPageMode, todayEnabledGamePages) {
        buildList {
            if (todayPageMode != TodayPageMode.GAMES_ONLY) add(null)
            addAll(todayEnabledGamePages)
        }
    }
    val selectedTodayPage: Game? = remember(
        settings.todayGameFilter,
        settings.todayDefaultGame,
        todayPageMode,
        todayPageOptions,
    ) {
        fun parsePage(name: String?): Game? =
            name?.let { value -> Game.entries.firstOrNull { it.name == value } }
        val currentGame = parsePage(settings.todayGameFilter)
        val defaultGame = parsePage(settings.todayDefaultGame)
        when {
            todayPageOptions.size <= 1 -> todayPageOptions.firstOrNull()
            settings.todayGameFilter == null && settings.allPageEnabled -> null
            currentGame != null && currentGame in todayPageOptions -> currentGame
            settings.todayDefaultGame == null && settings.allPageEnabled -> null
            defaultGame != null && defaultGame in todayPageOptions -> defaultGame
            else -> todayPageOptions.firstOrNull()
        }
    }
    val filterIndex = todayPageOptions.indexOf(selectedTodayPage).coerceAtLeast(0)

    // Adaptive navigation: floating glass bar on phones, floating glass rail on wide windows
    // (expanded once page column + expanded rail fit, 960dp+, collapsed top capsule otherwise).
    val isWideScreen = rememberIsWideScreen()
    val expandRail = rememberShouldExpandNavigationRail()
    val glassRailState = rememberGlassNavigationRailState(initialExpanded = expandRail)
    LaunchedEffect(expandRail) { glassRailState.expanded = expandRail }
    val useGlassRail = isWideScreen && currentRoute == WishRoute.Main
    // Reads glassRailState.progress in the layout phase so the morph does not recompose the page
    // or the top bar foreground on every frame.
    val railShiftModifier = if (useGlassRail) {
        Modifier.layout { measurable, constraints ->
            val inset = ((GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth) * glassRailState.progress)
                .roundToPx()
            val remaining = (constraints.maxWidth - inset).coerceAtLeast(0)
            val placeable = measurable.measure(
                constraints.copy(
                    minWidth = minOf(constraints.minWidth, remaining),
                    maxWidth = remaining,
                ),
            )
            layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(inset, 0) }
        }
    } else {
        Modifier
    }
    val pageShiftModifier = railShiftModifier
    val topBarShiftModifier = railShiftModifier
    val centerObstructionStart: Dp = if (
        useGlassRail && !glassRailState.expanded && glassRailState.collapsedWidth > 0.dp
    ) {
        glassRailState.collapsedStart
    } else {
        Dp.Unspecified
    }

    val navItems = remember {
        listOf(
            GlassNavigationItem(MiuixIcons.Symbol.Weeks.toImageVector(), "今日"),
            GlassNavigationItem(MiuixIcons.Symbol.All.toImageVector(), "工具"),
            GlassNavigationItem(MiuixIcons.Symbol.AccountsSync.toImageVector(), "我的"),
        )
    }

    val selectTab: (Int) -> Unit = { index ->
        if (backStack.size > 1) {
            while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        }
        tabPagerState.selectTab(index)
    }

    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )
    val desktop = isDesktopPlatform()
    val pagerNestedScroll = PagerDefaults.pageNestedScrollConnection(pagerState, Orientation.Horizontal)

    CompositionLocalProvider(
        LocalPageOverlayActive provides remember { mutableStateOf(false) },
        LocalPageScrollBarHost provides pageScrollHost,
    ) {
        // Outer root Scaffold owns the popup/dialog host so dialogs and their scrim render above
        // the glass navigation rail (and never get captured into the page backdrop they sample).
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.surface),
            ) {
                // Plain surface layer sampled by glass controls inside page content, so they do not
                // sample their own recording layer.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MiuixTheme.colorScheme.surface)
                        .layerBackdrop(surfaceBackdrop),
                )
                // The rail samples the rendered navigation host, including page content, the top
                // bar and its progressive band.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (useGlassRail) Modifier.layerBackdrop(railBackdrop) else Modifier)
                        .layerBackdrop(menuBackdrop),
                ) {
                    NavDisplay(
                        backStack = backStack,
                        modifier = Modifier.fillMaxSize(),
                        onBack = handleBack,
                        transition = WishPageTransition,
                        effects = NavDisplayEffects(
                            cornerClipRadius = rememberNavSystemCornerRadius(),
                            dimAmount = 0.5f,
                            backdropColor = MiuixTheme.colorScheme.surface,
                        ),
                    ) {
                        entry<WishRoute.Main> {
                            val title = when (tab) {
                                0 -> "今日"
                                1 -> "工具"
                                else -> "我的"
                            }
                            WishPageFrame(
                                title = title,
                                scrollKey = "main-$tab",
                                showBack = false,
                                onBack = pop,
                                topBarShiftModifier = topBarShiftModifier,
                                contentShiftModifier = pageShiftModifier,
                                titleAlpha = { if (useGlassRail) glassRailState.progress else 1f },
                                centerObstructionStart = centerObstructionStart,
                                actions = {
                                    if (tab == 0) {
                                        RefreshTopBarAction(refreshingAll) {
                                            if (!refreshingAll) repository.refreshAll()
                                        }
                                    }
                                },
                                bottomBar = if (!isWideScreen) {
                                    { barBackdrop ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 24.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            // Capsule width cap: never stretch past 344dp on medium windows.
                                            GlassNavigationBar(
                                                items = navItems,
                                                selectedIndex = tab,
                                                onSelect = selectTab,
                                                backdrop = barBackdrop,
                                                shadow = GlassShadows.Regular,
                                                modifier = Modifier.layout { measurable, constraints ->
                                                    val width = if (constraints.hasBoundedWidth && constraints.maxWidth > 400.dp.roundToPx()) {
                                                        constraints.constrainWidth(344.dp.roundToPx())
                                                    } else {
                                                        constraints.maxWidth
                                                    }
                                                    val placeable = measurable.measure(
                                                        constraints.copy(minWidth = width, maxWidth = width),
                                                    )
                                                    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
                                                },
                                            )
                                        }
                                    }
                                } else {
                                    null
                                },
                                categorySwitcher = if (tab == 0 && todayPageOptions.size > 1) {
                                    { topBarBackdrop, active ->
                                        TodayFilterSwitcher(
                                            topBarBackdrop = topBarBackdrop,
                                            active = active,
                                            pages = todayPageOptions,
                                            filterIndex = filterIndex,
                                            onSelect = { index ->
                                                val page = todayPageOptions.getOrNull(index)
                                                repository.updateSettings { it.copy(todayGameFilter = page?.name) }
                                            },
                                        )
                                    }
                                } else {
                                    null
                                },
                            ) { contentPadding, contentBackdrop, pageBackdrop ->
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (desktop) {
                                                Modifier
                                            } else {
                                                Modifier.pagerGestureOverride(
                                                    pagerState = pagerState,
                                                    flingBehavior = flingBehavior,
                                                    mode = PagerInterceptionMode.CrossAxis,
                                                    enabled = true,
                                                )
                                            },
                                        ),
                                    // Desktop only keeps vertical page scrolling: the pager does not
                                    // handle wheel/trackpad input, so tabs switch from the sidebar.
                                    userScrollEnabled = false,
                                    pageNestedScrollConnection = if (desktop) pagerNestedScroll else PagerGestureNestedScrollConnection,
                                    verticalAlignment = Alignment.Top,
                                    flingBehavior = flingBehavior,
                                    beyondViewportPageCount = 1,
                                    key = { it },
                                ) { page ->
                                    when (page) {
                                        0 -> CompositionLocalProvider(LocalPageScrollKey provides "main-0") {
                                            PageWidth {
                                                TodayScreen(
                                                    repository = repository,
                                                    listState = todayList,
                                                    contentPadding = contentPadding,
                                                    selectedPage = selectedTodayPage,
                                                    allScopeGames = settings.visibleTodayGames,
                                                    onAddProfile = { push(WishRoute.ProfileEdit(null)) },
                                                    onOpenMaterials = { push(WishRoute.Materials) },
                                                    onOpenEvents = { push(WishRoute.Events) },
                                                )
                                            }
                                        }

                                        1 -> CompositionLocalProvider(LocalPageScrollKey provides "main-1") {
                                            PageWidth {
                                                UtilsScreen(
                                                    listState = utilsList,
                                                    contentPadding = contentPadding,
                                                    onOpenGacha = { push(WishRoute.Gacha) },
                                                    onOpenMaterials = { push(WishRoute.Materials) },
                                                )
                                            }
                                        }

                                        else -> CompositionLocalProvider(LocalPageScrollKey provides "main-2") {
                                            PageWidth {
                                                SettingsScreen(
                                                    repository = repository,
                                                    appVersion = appVersion,
                                                    listState = settingsList,
                                                    contentPadding = contentPadding,
                                                    backdrop = contentBackdrop,
                                                    onOpenTodayManagement = { push(WishRoute.TodayPageManagement) },
                                                    onOpenProfiles = { push(WishRoute.Profiles) },
                                                    onOpenFaq = { push(WishRoute.Faq) },
                                                    onOpenUpdateSettings = { push(WishRoute.UpdateSettings) },
                                                    onAbout = { push(WishRoute.About) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        entry<WishRoute.TodayPageManagement> {
                            WishPageFrame(
                                title = "今日页面管理",
                                scrollKey = WishRoute.TodayPageManagement,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, pageBackdrop ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    TodayPageManagementScreen(
                                        repository = repository,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        backdrop = surfaceBackdrop,
                                        pageBackdrop = pageBackdrop,
                                        onEditProfile = { id -> push(WishRoute.ProfileEdit(id)) },
                                    )
                                }
                            }
                        }

                        entry<WishRoute.Profiles> {
                            WishPageFrame(
                                title = "账号管理",
                                scrollKey = "profiles",
                                showBack = true,
                                onBack = pop,
                                actions = {
                                    GlassIconButton(onClick = { push(WishRoute.ProfileEdit(null)) }) {
                                        Icon(
                                            imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                                            contentDescription = "添加账号",
                                            modifier = Modifier.size(26.dp),
                                            tint = MiuixTheme.colorScheme.onBackground,
                                        )
                                    }
                                },
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    ProfileManagerScreen(
                                        repository = repository,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        onEdit = { id -> push(WishRoute.ProfileEdit(id)) },
                                    )
                                }
                            }
                        }

                        entry<WishRoute.ProfileEdit> { route ->
                            val isAdd = route.profileId == null
                            WishPageFrame(
                                title = if (isAdd) "添加账号" else "账号状态",
                                scrollKey = route,
                                showBack = true,
                                onBack = pop,
                                actions = {
                                    if (isAdd) {
                                        GlassIconButton(
                                            onClick = { showAddMenu = !showAddMenu },
                                            modifier = Modifier.glassPopupAnchor(
                                                anchor = addMenuAnchor,
                                                cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                                                floating = true,
                                            ),
                                        ) {
                                            Icon(
                                                imageVector = MiuixIcons.Symbol.More.toImageVector(),
                                                contentDescription = "更多",
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .glassPopupAnchorContent(addMenuAnchor),
                                                tint = MiuixTheme.colorScheme.onBackground,
                                            )
                                        }
                                    }
                                },
                            ) { contentPadding, _, pageBackdrop ->
                                PageWidth {
                                    if (isAdd) {
                                        AddProfileScreen(
                                            repository = repository,
                                            contentPadding = contentPadding,
                                            pageBackdrop = pageBackdrop,
                                            onOpenRoleSelect = { login ->
                                                pendingAccountLogin = login
                                                push(WishRoute.AccountRoleSelect(fromCookieInput = false))
                                            },
                                        )
                                    } else {
                                        val listState = rememberLazyListState()
                                        ProfileEditScreen(
                                            repository = repository,
                                            profileId = route.profileId,
                                            listState = listState,
                                            contentPadding = contentPadding,
                                            pageBackdrop = pageBackdrop,
                                            onOpenQrLogin = { profileId ->
                                                push(WishRoute.ProfileQrLogin(profileId))
                                            },
                                            onOpenAdvanced = { profileId ->
                                                push(WishRoute.ProfileAdvancedEdit(profileId))
                                            },
                                            onDeleted = pop,
                                        )
                                    }
                                }
                            }
                        }

                        entry<WishRoute.ProfileAdvanced> {
                            WishPageFrame(
                                title = "高级选项",
                                scrollKey = WishRoute.ProfileAdvanced,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    AdvancedOptionsScreen(
                                        repository = repository,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        onOpenRoleSelect = { login ->
                                            pendingAccountLogin = login
                                            push(WishRoute.AccountRoleSelect(fromCookieInput = true))
                                        },
                                    )
                                }
                            }
                        }

                        entry<WishRoute.AccountRoleSelect> { route ->
                            WishPageFrame(
                                title = "选择角色",
                                scrollKey = route,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, pageBackdrop ->
                                PageWidth {
                                    AccountRoleSelectScreen(
                                        repository = repository,
                                        pendingLogin = pendingAccountLogin,
                                        contentPadding = contentPadding,
                                        pageBackdrop = pageBackdrop,
                                        backLabel = if (route.fromCookieInput) {
                                            "重新输入 Cookie"
                                        } else {
                                            "扫描其他账号"
                                        },
                                        onBack = pop,
                                        onAdded = closeAddFlow,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.ProfileQrLogin> { route ->
                            WishPageFrame(
                                title = "重新扫码登录",
                                scrollKey = route,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, pageBackdrop ->
                                PageWidth {
                                    ProfileQrLoginScreen(
                                        repository = repository,
                                        profileId = route.profileId,
                                        contentPadding = contentPadding,
                                        pageBackdrop = pageBackdrop,
                                        onDone = closeProfileStatusFlow,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.ProfileAdvancedEdit> { route ->
                            WishPageFrame(
                                title = "高级选项",
                                scrollKey = route,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, pageBackdrop ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    ProfileEditAdvancedScreen(
                                        repository = repository,
                                        profileId = route.profileId,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        pageBackdrop = pageBackdrop,
                                        onDone = pop,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.Gacha> {
                            WishPageFrame(
                                title = "抽卡记录管理",
                                scrollKey = WishRoute.Gacha,
                                showBack = true,
                                onBack = pop,
                                actions = {
                                    GachaTopBarActions(
                                        menuAnchor = gachaMenuAnchor,
                                        onFetch = { push(WishRoute.GachaFetch) },
                                        onOpenMenu = { showGachaMenu = !showGachaMenu },
                                    )
                                },
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    GachaScreen(
                                        repository = repository,
                                        uiState = gachaUiState,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        backdrop = surfaceBackdrop,
                                        onOpenBigChart = { push(WishRoute.GachaBigChart) },
                                        onOpenDetails = { push(WishRoute.GachaDetailList) },
                                    )
                                }
                            }
                        }

                        entry<WishRoute.GachaDetailList> {
                            WishPageFrame(
                                title = "详细记录",
                                scrollKey = WishRoute.GachaDetailList,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    GachaDetailListScreen(
                                        repository = repository,
                                        uiState = gachaUiState,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        backdrop = surfaceBackdrop,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.GachaBigChart> {
                            WishPageFrame(
                                title = "详细图表",
                                scrollKey = WishRoute.GachaBigChart,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    GachaBigChartScreen(
                                        repository = repository,
                                        uiState = gachaUiState,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        backdrop = surfaceBackdrop,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.GachaFetch> {
                            WishPageFrame(
                                title = "获取抽卡记录",
                                scrollKey = WishRoute.GachaFetch,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, pageBackdrop ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    GachaFetchScreen(
                                        repository = repository,
                                        uiState = gachaUiState,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        backdrop = surfaceBackdrop,
                                        pageBackdrop = pageBackdrop,
                                        onOpenReady = { push(WishRoute.GachaFetchReady) },
                                        onOpenCloud = { game -> push(WishRoute.CloudGacha(game)) },
                                        onOpenImport = { push(WishRoute.GachaImport) },
                                    )
                                }
                            }
                        }

                        entry<WishRoute.GachaFetchReady> {
                            WishPageFrame(
                                title = "获取抽卡记录",
                                scrollKey = WishRoute.GachaFetchReady,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    GachaFetchReadyScreen(
                                        repository = repository,
                                        uiState = gachaUiState,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        backdrop = surfaceBackdrop,
                                        onBackToUrl = pop,
                                        onOpenProgress = { push(WishRoute.GachaFetchProgress) },
                                    )
                                }
                            }
                        }

                        entry<WishRoute.GachaFetchProgress> {
                            WishPageFrame(
                                title = "获取抽卡记录",
                                scrollKey = WishRoute.GachaFetchProgress,
                                showBack = true,
                                onBack = handleBack,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    GachaFetchProgressScreen(
                                        repository = repository,
                                        uiState = gachaUiState,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        onResultReady = {
                                            if (backStack.lastOrNull() is WishRoute.GachaFetchProgress) {
                                                backStack.removeAt(backStack.lastIndex)
                                                backStack.add(WishRoute.GachaFetchResult)
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        entry<WishRoute.GachaFetchResult> {
                            WishPageFrame(
                                title = "获取抽卡记录",
                                scrollKey = WishRoute.GachaFetchResult,
                                showBack = true,
                                onBack = handleBack,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    GachaFetchResultScreen(
                                        uiState = gachaUiState,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        onRetry = pop,
                                        onBackToUrl = popGachaFetchToUrl,
                                        onFinished = popGachaFetchAll,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.CloudGacha> { route ->
                            val cloudTitle = when (route.game) {
                                Game.GENSHIN -> "云·原神"
                                Game.STAR_RAIL -> "云·星穹铁道"
                                Game.ZENLESS -> "云·绝区零"
                            }
                            val captureCloudLink: (String) -> Unit = { link ->
                                gachaUiState.cloudCapturedUrl = link
                                gachaUiState.cloudDetectedUrl = null
                                pop()
                            }
                            WishPageFrame(
                                title = if (gachaUiState.cloudDetectedUrl != null) "已检测到抽卡链接" else cloudTitle,
                                scrollKey = route,
                                showBack = false,
                                onBack = pop,
                                navigationIcon = {
                                    GlassIconButton(onClick = handleBack) {
                                        Icon(
                                            imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                                            contentDescription = "关闭",
                                            modifier = Modifier.size(26.dp),
                                            tint = MiuixTheme.colorScheme.onBackground,
                                        )
                                    }
                                },
                                actions = {
                                    GlassIconButton(onClick = {
                                        val detected = gachaUiState.cloudDetectedUrl
                                        if (detected != null) {
                                            captureCloudLink(detected)
                                        } else {
                                            gachaUiState.cloudGetRequested = true
                                        }
                                    }) {
                                        Icon(
                                            imageVector = MiuixIcons.Symbol.Download.toImageVector(),
                                            contentDescription = "获取链接",
                                            modifier = Modifier.size(26.dp),
                                            tint = MiuixTheme.colorScheme.onBackground,
                                        )
                                    }
                                },
                            ) { contentPadding, _, pageBackdrop ->
                                CloudGachaScreen(
                                    game = route.game,
                                    uiState = gachaUiState,
                                    contentPadding = contentPadding,
                                    pageBackdrop = pageBackdrop,
                                    onCaptureLink = captureCloudLink,
                                )
                            }
                        }

                        entry<WishRoute.GachaExport> {
                            WishPageFrame(
                                title = "导出抽卡记录",
                                scrollKey = WishRoute.GachaExport,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, pageBackdrop ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    GachaExportScreen(
                                        repository = repository,
                                        appVersion = appVersion,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        backdrop = surfaceBackdrop,
                                        pageBackdrop = pageBackdrop,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.GachaImport> {
                            WishPageFrame(
                                title = "从文件获取",
                                scrollKey = WishRoute.GachaImport,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, pageBackdrop ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    GachaImportScreen(
                                        repository = repository,
                                        uiState = gachaUiState,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        backdrop = surfaceBackdrop,
                                        pageBackdrop = pageBackdrop,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.GachaManagement> {
                            WishPageFrame(
                                title = "管理抽卡记录",
                                scrollKey = WishRoute.GachaManagement,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, pageBackdrop ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    GachaManagementScreen(
                                        repository = repository,
                                        uiState = gachaUiState,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        backdrop = surfaceBackdrop,
                                        pageBackdrop = pageBackdrop,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.Materials> {
                            WishPageFrame(
                                title = "今日材料",
                                scrollKey = WishRoute.Materials,
                                showBack = true,
                                onBack = pop,
                                actions = {
                                    GlassIconButton(
                                        onClick = { showMaterialsDateMenu = !showMaterialsDateMenu },
                                        modifier = Modifier.glassPopupAnchor(
                                            anchor = materialsDateMenuAnchor,
                                            cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                                            floating = true,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = MiuixIcons.Symbol.VerticalSplit.toImageVector(),
                                            contentDescription = "切换日期",
                                            modifier = Modifier
                                                .size(26.dp)
                                                .glassPopupAnchorContent(materialsDateMenuAnchor),
                                            tint = MiuixTheme.colorScheme.onBackground,
                                        )
                                    }
                                },
                                categorySwitcher = { topBarBackdrop, active ->
                                    MaterialsFilterSwitcher(
                                        topBarBackdrop = topBarBackdrop,
                                        active = active,
                                        isWeapon = materialsIsWeapon,
                                        onWeaponChange = { materialsIsWeapon = it },
                                    )
                                },
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    MaterialsScreen(
                                        listState = materialsList,
                                        contentPadding = contentPadding,
                                        isWeapon = materialsIsWeapon,
                                        selectedGroup = materialsSelectedGroup,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.Events> {
                            WishPageFrame(
                                title = "版本活动",
                                scrollKey = WishRoute.Events,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    EventsScreen(
                                        repository = repository,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        onOpenEvent = { event -> push(WishRoute.EventDetail(event.game.name, event.id)) },
                                    )
                                }
                            }
                        }

                        entry<WishRoute.EventDetail>(
                            transition = NavTransitions.Expansion,
                            swipeDismiss = NavSwipeDirection.LeftToRight,
                        ) { route ->
                            val eventTitle = eventsState.events
                                .firstOrNull { it.id == route.eventId && it.game.name == route.game }
                                ?.title
                                ?: "活动详情"
                            WishPageFrame(
                                title = eventTitle,
                                scrollKey = route,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    val game = remember(route.game) { runCatching { Game.valueOf(route.game) }.getOrNull() }
                                    EventDetailScreen(
                                        repository = repository,
                                        game = game,
                                        eventId = route.eventId,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.Faq> {
                            WishPageFrame(
                                title = "常见问题",
                                scrollKey = WishRoute.Faq,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    FaqScreen(
                                        listState = listState,
                                        contentPadding = contentPadding,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.UpdateSettings> {
                            WishPageFrame(
                                title = "更新设置",
                                scrollKey = WishRoute.UpdateSettings,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    UpdateSettingsScreen(
                                        repository = repository,
                                        manager = updateManager,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.About> {
                            WishPageFrame(
                                title = "关于 Wish",
                                scrollKey = WishRoute.About,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, pageBackdrop ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    AboutScreen(
                                        appVersion = appVersion,
                                        updateManager = updateManager,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                        pageBackdrop = pageBackdrop,
                                        onOpenUserAgreement = { push(WishRoute.UserAgreement) },
                                        onOpenPrivacyPolicy = { push(WishRoute.PrivacyPolicy) },
                                        onOpenLicenses = { push(WishRoute.Licenses) },
                                        onWithdrawConsent = { clearLocalData ->
                                            if (clearLocalData) {
                                                RemoteImageLoader.clearMemoryCache()
                                                repository.clearAllLocalData()
                                            }
                                            repository.updateSettings {
                                                it.copy(
                                                    acceptedUserAgreementVersion = 0,
                                                    acceptedPrivacyPolicyVersion = 0,
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        entry<WishRoute.UserAgreement> {
                            WishPageFrame(
                                title = "用户协议",
                                scrollKey = WishRoute.UserAgreement,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    LegalDocumentScreen(
                                        sections = LegalDocuments.userAgreement,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.PrivacyPolicy> {
                            WishPageFrame(
                                title = "隐私政策",
                                scrollKey = WishRoute.PrivacyPolicy,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    LegalDocumentScreen(
                                        sections = LegalDocuments.privacyPolicy,
                                        listState = listState,
                                        contentPadding = contentPadding,
                                    )
                                }
                            }
                        }

                        entry<WishRoute.Licenses> {
                            WishPageFrame(
                                title = "开放源代码许可",
                                scrollKey = WishRoute.Licenses,
                                showBack = true,
                                onBack = pop,
                            ) { contentPadding, _, _ ->
                                PageWidth {
                                    val listState = rememberLazyListState()
                                    LicensesScreen(
                                        listState = listState,
                                        contentPadding = contentPadding,
                                    )
                                }
                            }
                        }
                    }
                }

                if (isAddRoute) {
                    GlassIconDropdownMenu(
                        show = showAddMenu,
                        onDismissRequest = { showAddMenu = false },
                        anchor = addMenuAnchor,
                        anchorContent = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.More.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = MiuixTheme.colorScheme.onBackground,
                            )
                        },
                        entries = listOf(
                            DropdownEntry(
                                items = listOf(
                                    DropdownItem(
                                        text = "高级选项",
                                        onClick = {
                                            showAddMenu = false
                                            push(WishRoute.ProfileAdvanced)
                                        },
                                    ),
                                ),
                            ),
                        ),
                        backdrop = menuBackdrop,
                        collapseOnSelection = true,
                    )
                }
                if (showMaterialsDateActions) {
                    val selectedDateIndex = (materialsSelectedGroup?.plus(1) ?: 0)
                        .coerceIn(0, GiMaterials.filterLabels.lastIndex)
                    GlassIconDropdownMenu(
                        show = showMaterialsDateMenu,
                        onDismissRequest = { showMaterialsDateMenu = false },
                        anchor = materialsDateMenuAnchor,
                        anchorContent = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.VerticalSplit.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(26.dp),
                                tint = MiuixTheme.colorScheme.onBackground,
                            )
                        },
                        entries = listOf(
                            DropdownEntry(
                                items = GiMaterials.filterLabels.mapIndexed { index, label ->
                                    DropdownItem(
                                        text = label,
                                        selected = index == selectedDateIndex,
                                        onClick = {
                                            showMaterialsDateMenu = false
                                            materialsSelectedGroup = if (index == 0) null else index - 1
                                        },
                                    )
                                },
                            ),
                        ),
                        backdrop = menuBackdrop,
                        collapseOnSelection = true,
                    )
                }
                if (showGachaActions) {
                    GlassIconDropdownMenu(
                        show = showGachaMenu,
                        onDismissRequest = { showGachaMenu = false },
                        anchor = gachaMenuAnchor,
                        anchorContent = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.More.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = MiuixTheme.colorScheme.onBackground,
                            )
                        },
                        entries = listOf(
                            DropdownEntry(
                                items = listOf(
                                    DropdownItem(
                                        text = "导出抽卡记录",
                                        onClick = {
                                            showGachaMenu = false
                                            push(WishRoute.GachaExport)
                                        },
                                    ),
                                    DropdownItem(
                                        text = "管理抽卡记录",
                                        onClick = {
                                            showGachaMenu = false
                                            push(WishRoute.GachaManagement)
                                        },
                                    ),
                                ),
                            ),
                        ),
                        backdrop = menuBackdrop,
                        collapseOnSelection = true,
                    )
                }

                // The glass rail sits above the navigation host (including its page top bars) so
                // its expand/collapse toggle is not covered by the glass top bar.
                if (useGlassRail) {
                    GlassNavigationRail(
                        items = navItems,
                        selectedIndex = tab,
                        onSelect = selectTab,
                        backdrop = railBackdrop,
                        shadow = GlassShadows.Regular,
                        state = glassRailState,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                UpdatePromptDialog(manager = updateManager, backdrop = surfaceBackdrop)
            }
        }
    }
}

@OptIn(ExperimentalScrollBarApi::class)
@Composable
internal fun WishPageFrame(
    title: String,
    scrollKey: Any,
    showBack: Boolean,
    onBack: () -> Unit,
    topBarShiftModifier: Modifier = Modifier,
    contentShiftModifier: Modifier = Modifier,
    titleAlpha: () -> Float = { 1f },
    centerObstructionStart: Dp = Dp.Unspecified,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable (Backdrop) -> Unit)? = null,
    categorySwitcher: (@Composable (Backdrop, Boolean) -> Unit)? = null,
    content: @Composable (PaddingValues, Backdrop, Backdrop) -> Unit,
) {
    val host = LocalPageScrollBarHost.current
    val scrollState = host?.stateFor(scrollKey)
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val scrolled by remember(scrollState, topAppBarScrollBehavior) {
        computedStateOf {
            scrollState?.canScrollBackward == true || topAppBarScrollBehavior.state.overscrollOffset < -1f
        }
    }
    val pageOverlayState = LocalPageOverlayActive.current
    val contentBackdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val topBarBackdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val hasCategorySwitcher = categorySwitcher != null
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .then(if (pageOverlayState?.value == true) Modifier.layerBackdrop(pageBackdrop) else Modifier)
            .background(MiuixTheme.colorScheme.surface),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Box(modifier = Modifier.fillMaxWidth()) {
                // The switcher samples the rendered top bar (band + foreground) behind it, like
                // the rail samples the rendered navigation host, instead of blurring the same raw
                // page backdrop as the bar band.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (hasCategorySwitcher) Modifier.layerBackdrop(topBarBackdrop) else Modifier),
                ) {
                    GlassTopAppBar(
                        title = title,
                        expandable = false,
                        progressiveBlur = true,
                        isContentScrolled = scrolled,
                        scrollBehavior = topAppBarScrollBehavior,
                        backdrop = contentBackdrop,
                        contentModifier = topBarShiftModifier,
                        titleAlpha = titleAlpha,
                        centerObstructionStart = centerObstructionStart,
                        navigationIcon = {
                            if (navigationIcon != null) {
                                navigationIcon()
                            } else if (showBack) {
                                GlassIconButton(onClick = onBack) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                                        contentDescription = "返回",
                                        modifier = Modifier.size(26.dp),
                                        tint = MiuixTheme.colorScheme.onBackground,
                                    )
                                }
                            }
                        },
                        actions = actions,
                        bottomContent = {
                            if (hasCategorySwitcher) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 12.dp)
                                        .height(GlassSegmentedTabRowDefaults.Height),
                                )
                            }
                        },
                    )
                }
                if (categorySwitcher != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .then(topBarShiftModifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        categorySwitcher(topBarBackdrop, scrolled)
                    }
                }
            }
        },
        bottomBar = {
            if (bottomBar != null) bottomBar(contentBackdrop)
        },
    ) { innerPadding ->
        val systemBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val contentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding(),
            bottom = innerPadding.calculateBottomPadding() +
                if (bottomBar != null) 0.dp else systemBarBottom,
        )
        CompositionLocalProvider(
            LocalPageScrollKey provides scrollKey,
            LocalPageScrollBehavior provides topAppBarScrollBehavior,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(contentBackdrop)
                        .background(MiuixTheme.colorScheme.surface),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(contentShiftModifier),
                    ) {
                        content(contentPadding, contentBackdrop, pageBackdrop)
                    }
                }
                if (isDesktopPlatform() && scrollState != null) {
                    VerticalScrollBar(
                        adapter = rememberScrollBarAdapter(scrollState),
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                        trackPadding = contentPadding,
                    )
                }
            }
        }
    }
}

@Composable
private fun RefreshTopBarAction(
    refreshing: Boolean,
    onRefresh: () -> Unit,
) {
    GlassIconButton(onClick = onRefresh) {
        if (refreshing) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), size = 20.dp, strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                contentDescription = "刷新全部",
                modifier = Modifier.size(26.dp),
                tint = MiuixTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun GachaTopBarActions(
    menuAnchor: GlassPopupAnchor,
    onFetch: () -> Unit,
    onOpenMenu: () -> Unit,
) {
    GlassIconButton(onClick = onFetch) {
        Icon(
            imageVector = MiuixIcons.Symbol.Add.toImageVector(),
            contentDescription = "添加抽卡记录",
            modifier = Modifier.size(26.dp),
            tint = MiuixTheme.colorScheme.onBackground,
        )
    }
    Spacer(Modifier.width(8.dp))
    GlassIconButton(
        onClick = onOpenMenu,
        modifier = Modifier.glassPopupAnchor(
            anchor = menuAnchor,
            cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
            floating = true,
        ),
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.More.toImageVector(),
            contentDescription = "更多",
            modifier = Modifier
                .size(28.dp)
                .glassPopupAnchorContent(menuAnchor),
            tint = MiuixTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun TodayFilterSwitcher(
    topBarBackdrop: Backdrop,
    active: Boolean,
    pages: List<Game?>,
    filterIndex: Int,
    onSelect: (Int) -> Unit,
) {
    GlassSegmentedRowSurface(
        backdrop = topBarBackdrop,
        active = active,
        modifier = Modifier
            .widthIn(max = PageMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 6.dp, bottom = 12.dp),
    ) {
        WishSegmentedTabRow(
            tabs = pages.map { it?.shortName ?: "全部" },
            selectedIndex = filterIndex,
            onSelect = onSelect,
            backdrop = topBarBackdrop,
            surfaceAlpha = 0f,
            shadow = null,
            trackColor = Color.Transparent,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun MaterialsFilterSwitcher(
    topBarBackdrop: Backdrop,
    active: Boolean,
    isWeapon: Boolean,
    onWeaponChange: (Boolean) -> Unit,
) {
    GlassSegmentedRowSurface(
        backdrop = topBarBackdrop,
        active = active,
        modifier = Modifier
            .widthIn(max = PageMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 6.dp, bottom = 12.dp),
    ) {
        WishSegmentedTabRow(
            tabs = listOf("角色", "武器"),
            selectedIndex = if (isWeapon) 1 else 0,
            onSelect = { onWeaponChange(it == 1) },
            backdrop = topBarBackdrop,
            surfaceAlpha = 0f,
            shadow = null,
            trackColor = Color.Transparent,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Glass track for a top-bar category switcher. [GlassSegmentedTabRow] keeps its indicator and
 * gestures with its built-in glass disabled, while this wrapper draws the track with Miuix's thin
 * glass over [backdrop] (the rendered top bar layer), keeping the switcher as its own frosted
 * layer over the bar band.
 */
@Composable
private fun GlassSegmentedRowSurface(
    backdrop: Backdrop,
    active: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val ramp by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(220),
        label = "categorySwitcherRamp",
    )
    val shape = GlassSegmentedTabRowDefaults.shape()
    val trackColor = GlassSegmentedTabRowDefaults.restingTrackColor()
    val material = GlassSegmentedTabRowDefaults.material()
    val stroke = GlassSegmentedTabRowDefaults.stroke()
    Box(
        modifier = modifier
            .height(GlassSegmentedTabRowDefaults.Height)
            .glassShadow(shape, GlassShadows.Regular, alpha = ramp)
            .clip(shape)
            .drawBehind { drawRect(trackColor) },
    ) {
        if (ramp > 0.001f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = ramp }
                    .glass(
                        backdrop = backdrop,
                        shape = shape,
                        material = material,
                        stroke = stroke,
                        shading = false,
                    ),
            )
        }
        content()
    }
}

/** Caps page content at a comfortable reading width while the page background and transitions stay full-window. */
@Composable
private fun PageWidth(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = PageMaxWidth)
                .fillMaxWidth()
                .fillMaxHeight(),
        ) {
            content()
        }
    }
}

private val PageMaxWidth = 640.dp
