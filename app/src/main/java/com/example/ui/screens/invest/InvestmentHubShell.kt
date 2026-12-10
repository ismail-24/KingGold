package com.example.ui.screens.invest

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.InvestmentCategory
import com.example.model.InvestmentHubTab
import com.example.model.OrderInputMode
import com.example.model.OrderSide
import com.example.ui.state.AiInvestmentAdvisorViewModel
import com.example.ui.state.BiometricSecurityViewModel
import com.example.ui.state.InvestmentUiState
import com.example.ui.state.InvestmentViewModel
import com.example.ui.theme.AppText
import com.example.ui.theme.KingGoldTheme

private sealed interface InvestSubRoute {
    data object TabRoot : InvestSubRoute
    data object PortfolioRebalance : InvestSubRoute
    data class CategoryDetail(val category: InvestmentCategory) : InvestSubRoute
    data class AssetDetail(val assetId: String) : InvestSubRoute
    data class TradeTicket(
        val assetId: String,
        val side: OrderSide,
        val initialInputMode: OrderInputMode = OrderInputMode.QUANTITY,
        val initialRawInput: String = "5",
        val returnToRebalance: Boolean = false,
    ) : InvestSubRoute
}

@Composable
fun InvestmentHubShell(
    investmentViewModel: InvestmentViewModel,
    aiAdvisorViewModel: AiInvestmentAdvisorViewModel = viewModel(),
    biometricSecurityViewModel: BiometricSecurityViewModel? = null,
    initialTab: InvestmentHubTab = InvestmentHubTab.OVERVIEW,
    onExitToKingGold: () -> Unit,
) {
    val context = LocalContext.current
    val uiState by investmentViewModel.uiState.collectAsStateWithLifecycle()
    val biometricState = biometricSecurityViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    var subRoute by remember { mutableStateOf<InvestSubRoute>(InvestSubRoute.TabRoot) }
    var initializedTab by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(initialTab) {
        if (!initializedTab) {
            initializedTab = true
            investmentViewModel.selectTab(initialTab)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.bannerMessage) {
        val msg = uiState.bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            investmentViewModel.clearMessages()
        }
    }

    BackHandler(enabled = subRoute !is InvestSubRoute.TabRoot || uiState.activeTab != InvestmentHubTab.OVERVIEW) {
        when (val current = subRoute) {
            is InvestSubRoute.TradeTicket -> {
                subRoute = if (current.returnToRebalance) {
                    InvestSubRoute.PortfolioRebalance
                } else {
                    InvestSubRoute.AssetDetail(current.assetId)
                }
            }
            is InvestSubRoute.AssetDetail -> subRoute = InvestSubRoute.TabRoot
            is InvestSubRoute.CategoryDetail -> subRoute = InvestSubRoute.TabRoot
            InvestSubRoute.PortfolioRebalance -> subRoute = InvestSubRoute.TabRoot
            InvestSubRoute.TabRoot -> {
                if (uiState.activeTab != InvestmentHubTab.OVERVIEW) {
                    investmentViewModel.selectTab(InvestmentHubTab.OVERVIEW)
                } else {
                    onExitToKingGold()
                }
            }
        }
    }

    KingGoldTheme(
        darkTheme = uiState.isDarkMode,
        isRtl = uiState.accountData.settings.language.isRtl,
    ) {
        ProvideInvestmentLocals(
            darkMode = uiState.isDarkMode,
            isArabic = uiState.isArabic,
        ) {
            val p = LocalInvestPalette.current
            when (val route = subRoute) {
                is InvestSubRoute.CategoryDetail -> {
                    InvestmentCategoryDetailScreen(
                        category = route.category,
                        assets = uiState.assets.filter { it.category == route.category },
                        watchlistIds = uiState.accountData.watchlistIds,
                        onBack = { subRoute = InvestSubRoute.TabRoot },
                        onOpenAsset = { asset -> subRoute = InvestSubRoute.AssetDetail(asset.id) },
                        onToggleWatchlist = investmentViewModel::toggleWatchlist,
                    )
                }
                is InvestSubRoute.AssetDetail -> {
                    val asset = uiState.assetById(route.assetId)
                    if (asset == null) {
                        LaunchedEffect(Unit) { subRoute = InvestSubRoute.TabRoot }
                    } else {
                        InvestmentAssetDetailScreen(
                            asset = asset,
                            holdingSnapshot = uiState.holdingFor(asset.id),
                            isWatchlisted = asset.id in uiState.accountData.watchlistIds,
                            onBack = { subRoute = InvestSubRoute.TabRoot },
                            onToggleWatchlist = { investmentViewModel.toggleWatchlist(asset.id) },
                            onStartTrade = { side -> subRoute = InvestSubRoute.TradeTicket(asset.id, side) },
                        )
                    }
                }
                InvestSubRoute.PortfolioRebalance -> {
                    PortfolioRebalanceScreen(
                        uiState = uiState,
                        biometricSettings = biometricState?.settings,
                        onVerifyHighValueRebalance = if (biometricSecurityViewModel != null) {
                            { totalVolumeEgp, useCredMgr ->
                                biometricSecurityViewModel.verifyHighValueTrade(
                                    context = context,
                                    symbol = "REBALANCE",
                                    actionLabelAr = "إعادة توازن المحفظة",
                                    actionLabelEn = "Portfolio Rebalance",
                                    formattedTotalAr = formatEgp(totalVolumeEgp, isArabic = true),
                                    formattedTotalEn = formatEgp(totalVolumeEgp, isArabic = false),
                                    useCredentialManager = useCredMgr,
                                    isArabic = uiState.isArabic,
                                )
                            }
                        } else {
                            null
                        },
                        onBack = {
                            investmentViewModel.clearLastRebalanceSummary()
                            subRoute = InvestSubRoute.TabRoot
                        },
                        onUpdateTargetPct = investmentViewModel::updateTargetAllocation,
                        onAddAssetToTarget = { assetId -> investmentViewModel.addAssetToRebalanceTargets(assetId) },
                        onRemoveAssetFromTarget = investmentViewModel::removeAssetFromRebalanceTargets,
                        onApplyPreset = investmentViewModel::applyRebalancePreset,
                        onNormalizeTargets = investmentViewModel::normalizeRebalanceTargets,
                        onToggleIncludeCash = investmentViewModel::setRebalanceIncludeCash,
                        onSaveTargets = investmentViewModel::saveTargetAllocations,
                        onOpenSingleTrade = { asset, side, inputMode, rawVal ->
                            subRoute = InvestSubRoute.TradeTicket(
                                assetId = asset.id,
                                side = side,
                                initialInputMode = inputMode,
                                initialRawInput = rawVal,
                                returnToRebalance = true,
                            )
                        },
                        onExecuteAllRebalance = investmentViewModel::executeRebalancePlan,
                        onOpenOrderHistory = {
                            investmentViewModel.clearLastRebalanceSummary()
                            subRoute = InvestSubRoute.TabRoot
                            investmentViewModel.selectTab(InvestmentHubTab.TRANSACTIONS)
                        },
                    )
                }
                is InvestSubRoute.TradeTicket -> {
                    val asset = uiState.assetById(route.assetId)
                    if (asset == null) {
                        LaunchedEffect(Unit) { subRoute = InvestSubRoute.TabRoot }
                    } else {
                        TradeTicketScreen(
                            asset = asset,
                            initialSide = route.side,
                            initialInputMode = route.initialInputMode,
                            initialRawInput = route.initialRawInput,
                            availableCashEgp = uiState.portfolioSummary.availableCashEgp,
                            holdingSnapshot = uiState.holdingFor(asset.id),
                            biometricSettings = biometricState?.settings,
                            onVerifyHighValueTrade = if (biometricSecurityViewModel != null) {
                                { side, netTotalEgp, useCredMgr ->
                                    biometricSecurityViewModel.verifyHighValueTrade(
                                        context = context,
                                        symbol = asset.symbol,
                                        actionLabelAr = side.labelAr,
                                        actionLabelEn = side.labelEn,
                                        formattedTotalAr = formatEgp(netTotalEgp, isArabic = true),
                                        formattedTotalEn = formatEgp(netTotalEgp, isArabic = false),
                                        useCredentialManager = useCredMgr,
                                        isArabic = uiState.isArabic,
                                    )
                                }
                            } else {
                                null
                            },
                            onBack = {
                                subRoute = if (route.returnToRebalance) {
                                    InvestSubRoute.PortfolioRebalance
                                } else {
                                    InvestSubRoute.AssetDetail(asset.id)
                                }
                            },
                            onSubmitOrder = { side, inputMode, execMode, value ->
                                investmentViewModel.submitPaperOrder(
                                    asset = asset,
                                    side = side,
                                    inputMode = inputMode,
                                    executionMode = execMode,
                                    rawValue = value,
                                )
                            },
                            onOpenOrderHistory = {
                                subRoute = InvestSubRoute.TabRoot
                                investmentViewModel.selectTab(InvestmentHubTab.TRANSACTIONS)
                            },
                        )
                    }
                }
                InvestSubRoute.TabRoot -> {
                    InvestmentMainTabsFrame(
                        uiState = uiState,
                        snackbarHostState = snackbarHostState,
                        onSelectTab = { tab ->
                            subRoute = InvestSubRoute.TabRoot
                            investmentViewModel.selectTab(tab)
                        },
                        onExitToKingGold = onExitToKingGold,
                        content = {
                            when (uiState.activeTab) {
                                InvestmentHubTab.OVERVIEW -> InvestmentOverviewScreen(
                                    uiState = uiState,
                                    onSelectTimeframe = investmentViewModel::selectTimeframe,
                                    onNavigateTab = investmentViewModel::selectTab,
                                    onOpenCategory = { cat -> subRoute = InvestSubRoute.CategoryDetail(cat) },
                                    onOpenAsset = { asset -> subRoute = InvestSubRoute.AssetDetail(asset.id) },
                                    onToggleWatchlist = investmentViewModel::toggleWatchlist,
                                )
                                InvestmentHubTab.MARKETS -> InvestmentMarketsScreen(
                                    uiState = uiState,
                                    onSearchChange = investmentViewModel::updateMarketSearch,
                                    onSelectFilterTab = investmentViewModel::selectMarketFilter,
                                    onSelectCategory = investmentViewModel::selectCategory,
                                    onOpenCategoryDetail = { cat -> subRoute = InvestSubRoute.CategoryDetail(cat) },
                                    onOpenAsset = { asset -> subRoute = InvestSubRoute.AssetDetail(asset.id) },
                                    onToggleWatchlist = investmentViewModel::toggleWatchlist,
                                    onEnsureNewsLoaded = investmentViewModel::ensureMarketNewsLoaded,
                                    onSelectNewsTopic = investmentViewModel::selectNewsTopic,
                                    onRefreshNews = { investmentViewModel.refreshMarketNews() },
                                )
                                InvestmentHubTab.PORTFOLIO -> InvestmentPortfolioScreen(
                                    uiState = uiState,
                                    onOpenAsset = { asset -> subRoute = InvestSubRoute.AssetDetail(asset.id) },
                                    onTradeAsset = { asset, side -> subRoute = InvestSubRoute.TradeTicket(asset.id, side) },
                                    onExploreMarkets = { investmentViewModel.selectTab(InvestmentHubTab.MARKETS) },
                                    onOpenRebalance = {
                                        investmentViewModel.clearLastRebalanceSummary()
                                        subRoute = InvestSubRoute.PortfolioRebalance
                                    },
                                )
                                InvestmentHubTab.WATCHLIST -> InvestmentWatchlistScreen(
                                    uiState = uiState,
                                    onOpenAsset = { asset -> subRoute = InvestSubRoute.AssetDetail(asset.id) },
                                    onToggleWatchlist = investmentViewModel::toggleWatchlist,
                                    onExploreMarkets = { investmentViewModel.selectTab(InvestmentHubTab.MARKETS) },
                                )
                                InvestmentHubTab.TRANSACTIONS -> InvestmentTransactionsScreen(
                                    uiState = uiState,
                                    onFillPendingOrder = investmentViewModel::fillPendingOrder,
                                    onCancelPendingOrder = investmentViewModel::cancelPendingOrder,
                                )
                                InvestmentHubTab.WALLET -> InvestmentWalletScreen(
                                    uiState = uiState,
                                    onVirtualTopUp = { investmentViewModel.addVirtualCashTopUp() },
                                    onResetPortfolio = investmentViewModel::resetPaperPortfolio,
                                    onOpenTransactions = { investmentViewModel.selectTab(InvestmentHubTab.TRANSACTIONS) },
                                )
                                InvestmentHubTab.AI_ASSISTANT -> AiInvestmentAssistantScreen(
                                    uiState = uiState,
                                    advisorViewModel = aiAdvisorViewModel,
                                )
                                InvestmentHubTab.SETTINGS -> InvestmentSettingsScreen(
                                    uiState = uiState,
                                    onSetLanguage = investmentViewModel::setLanguage,
                                    onToggleDarkMode = investmentViewModel::toggleDarkMode,
                                    onToggleLiveSimulation = investmentViewModel::toggleLiveMarketSimulation,
                                    biometricState = biometricState,
                                    onToggleAppLock = { enabled ->
                                        biometricSecurityViewModel?.enableOrToggleAppLock(
                                            context = context,
                                            enabled = enabled,
                                            isArabic = uiState.isArabic,
                                        )
                                    },
                                    onToggleHighValueTradeConfirm = { enabled ->
                                        biometricSecurityViewModel?.setConfirmHighValueTrades(
                                            enabled = enabled,
                                            isArabic = uiState.isArabic,
                                        )
                                    },
                                    onSelectBiometricThreshold = { threshold ->
                                        biometricSecurityViewModel?.setHighValueThresholdEgp(threshold)
                                    },
                                    onTestBiometric = {
                                        biometricSecurityViewModel?.testBiometricOrCredentialManager(
                                            context = context,
                                            useCredentialManager = false,
                                            isArabic = uiState.isArabic,
                                        )
                                    },
                                    onTestCredentialManager = {
                                        biometricSecurityViewModel?.testBiometricOrCredentialManager(
                                            context = context,
                                            useCredentialManager = true,
                                            isArabic = uiState.isArabic,
                                        )
                                    },
                                    onOpenBiometricEnrollment = {
                                        biometricSecurityViewModel?.openDeviceBiometricEnrollment(context)
                                    },
                                    onLockAppNow = {
                                        biometricSecurityViewModel?.lockAppNow()
                                        onExitToKingGold()
                                    },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun InvestmentMainTabsFrame(
    uiState: InvestmentUiState,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (InvestmentHubTab) -> Unit,
    onExitToKingGold: () -> Unit,
    content: @Composable () -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current
    val primaryMobileTabs = listOf(
        InvestmentHubTab.OVERVIEW,
        InvestmentHubTab.MARKETS,
        InvestmentHubTab.PORTFOLIO,
        InvestmentHubTab.WALLET,
        InvestmentHubTab.AI_ASSISTANT,
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(p.background),
    ) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = p.surface,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    InvestmentHubTab.entries.forEach { tab ->
                        val selected = tab == uiState.activeTab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { onSelectTab(tab) },
                            modifier = Modifier.testTag(tab.testTag),
                            icon = {
                                Icon(
                                    imageVector = iconForTab(tab),
                                    contentDescription = if (isAr) tab.labelAr else tab.labelEn,
                                )
                            },
                            label = {
                                Text(
                                    text = if (isAr) tab.labelAr else tab.labelEn,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = AppText.body.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = p.accentBrass,
                                selectedTextColor = p.accentBrass,
                                unselectedIconColor = p.secondaryText,
                                unselectedTextColor = p.secondaryText,
                                indicatorColor = p.accentBrassSoft,
                            ),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    InvestmentTopHeaderBar(
                        uiState = uiState,
                        showSecondaryStrip = false,
                        onSelectTab = onSelectTab,
                        onExitToKingGold = onExitToKingGold,
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(modifier = Modifier.widthIn(max = 820.dp).fillMaxSize()) {
                            content()
                        }
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = p.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    InvestmentTopHeaderBar(
                        uiState = uiState,
                        showSecondaryStrip = true,
                        onSelectTab = onSelectTab,
                        onExitToKingGold = onExitToKingGold,
                    )
                },
                bottomBar = {
                    NavigationBar(containerColor = p.surface) {
                        primaryMobileTabs.forEach { tab ->
                            val selected = tab == uiState.activeTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = iconForTab(tab),
                                        contentDescription = if (isAr) tab.labelAr else tab.labelEn,
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (isAr) tab.labelAr else tab.labelEn,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        style = AppText.body.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = p.accentBrass,
                                    selectedTextColor = p.accentBrass,
                                    unselectedIconColor = p.secondaryText,
                                    unselectedTextColor = p.secondaryText,
                                    indicatorColor = p.accentBrassSoft,
                                ),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun InvestmentTopHeaderBar(
    uiState: InvestmentUiState,
    showSecondaryStrip: Boolean,
    onSelectTab: (InvestmentHubTab) -> Unit,
    onExitToKingGold: () -> Unit,
) {
    val p = LocalInvestPalette.current
    val isAr = LocalInvestArabic.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.surface)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(
                    onClick = onExitToKingGold,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("invest_exit_to_kinggold_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = tr("عودة إلى KingGold", "Back to KingGold"),
                        tint = p.primaryText,
                    )
                }
                Column {
                    Text(
                        text = tr("منصة KingGold للاستثمار", "KingGold Investment Hub"),
                        style = AppText.display.copy(fontSize = 17.sp, color = p.primaryText),
                    )
                    Text(
                        text = tr("محاكاة التداول متعددة الأصول", "Multi-Asset Paper Trading"),
                        style = AppText.body.copy(fontSize = 11.sp, color = p.secondaryText),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = { onSelectTab(InvestmentHubTab.WATCHLIST) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("invest_header_watchlist_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = tr("المتابعة", "Watchlist"),
                        tint = if (uiState.activeTab == InvestmentHubTab.WATCHLIST) p.accentBrass else p.primaryText,
                    )
                }
                IconButton(
                    onClick = { onSelectTab(InvestmentHubTab.SETTINGS) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("invest_header_settings_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = tr("الإعدادات", "Settings"),
                        tint = if (uiState.activeTab == InvestmentHubTab.SETTINGS) p.accentBrass else p.primaryText,
                    )
                }
            }
        }

        if (showSecondaryStrip) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InvestmentHubTab.entries.forEach { tab ->
                    val selected = tab == uiState.activeTab
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier.testTag("invest_top_pill_${tab.routeSegment}"),
                        label = {
                            Text(
                                text = if (isAr) tab.labelAr else tab.labelEn,
                                style = AppText.body.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.accentBrass,
                            selectedLabelColor = Color.White,
                            containerColor = p.surfaceElevated,
                            labelColor = p.primaryText,
                        ),
                    )
                }
            }
        }
    }
}

private fun iconForTab(tab: InvestmentHubTab): ImageVector = when (tab) {
    InvestmentHubTab.OVERVIEW -> Icons.Outlined.Dashboard
    InvestmentHubTab.MARKETS -> Icons.Outlined.CandlestickChart
    InvestmentHubTab.PORTFOLIO -> Icons.Outlined.PieChart
    InvestmentHubTab.WATCHLIST -> Icons.Outlined.FavoriteBorder
    InvestmentHubTab.TRANSACTIONS -> Icons.Outlined.ReceiptLong
    InvestmentHubTab.WALLET -> Icons.Outlined.AccountBalanceWallet
    InvestmentHubTab.AI_ASSISTANT -> Icons.Outlined.AutoAwesome
    InvestmentHubTab.SETTINGS -> Icons.Outlined.Settings
}
