package com.omkarnub.kanri.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.omkarnub.kanri.data.db.LendingWithRepayments
import com.omkarnub.kanri.data.db.TransactionWithCategory
import com.omkarnub.kanri.ui.common.LocalHazeState
import com.omkarnub.kanri.ui.home.AddTransactionDialog
import com.omkarnub.kanri.ui.home.HomeScreen
import com.omkarnub.kanri.ui.home.HomeViewModel
import com.omkarnub.kanri.ui.home.SetBudgetDialog
import com.omkarnub.kanri.ui.home.TransactionDetailScreen
import com.omkarnub.kanri.ui.lending.LendingHubViewModel
import com.omkarnub.kanri.ui.lending.LendingScreen
import com.omkarnub.kanri.ui.lending.LendingViewModel
import com.omkarnub.kanri.ui.month.MonthViewScreen
import com.omkarnub.kanri.ui.profile.ProfileScreen
import com.omkarnub.kanri.ui.savings.GoalsScreen
import com.omkarnub.kanri.ui.search.SearchScreen
import com.omkarnub.kanri.ui.settings.SettingsScreen
import com.omkarnub.kanri.ui.theme.KanriMotion
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

enum class KanriTab(
    val title: String
) {
    HOME("Home"),
    INSIGHTS("Insights"),
    LEND_BORROW("Lend & Borrow"),
    GOALS("Goals")
}

private sealed interface MainNavDestination {
    data object Tabs : MainNavDestination
    data object History : MainNavDestination
    data object Profile : MainNavDestination
    data object Settings : MainNavDestination
    data class TransactionDetail(val txId: Long) : MainNavDestination

    val depth: Int
        get() = when (this) {
            Tabs -> 0
            History, Profile -> 1
            Settings, is TransactionDetail -> 2
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainNavigationScreen(
    onReplayOnboarding: () -> Unit = {},
    onTestLockScreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableStateOf(KanriTab.HOME) }
    var showProfileScreen by rememberSaveable { mutableStateOf(false) }
    var showSettingsScreen by rememberSaveable { mutableStateOf(false) }
    var showHistoryScreen by rememberSaveable { mutableStateOf(false) }
    var viewingTransactionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isInsightsSubScreenOpen by remember { mutableStateOf(false) }

    // Double-tap & state-race debounce guard
    var lastNavTime by remember { mutableLongStateOf(0L) }
    fun canNavigate(): Boolean {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastNavTime < 320L) return false
        lastNavTime = now
        return true
    }

    val homeViewModel: HomeViewModel = viewModel()
    val lendingViewModel: LendingViewModel = viewModel()
    val lendingHubViewModel: LendingHubViewModel = viewModel()
    val recentlyDeletedTx by homeViewModel.recentlyDeletedTransaction.collectAsStateWithLifecycle()
    val undoSnackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(recentlyDeletedTx) {
        val deleted = recentlyDeletedTx ?: return@LaunchedEffect
        val label = deleted.displayName?.takeIf { it.isNotBlank() } ?: deleted.counterparty ?: "Transaction"
        val result = undoSnackbarHostState.showSnackbar(
            message = "Deleted $label",
            actionLabel = "Undo",
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            homeViewModel.undoLastDelete()
        } else {
            homeViewModel.clearUndoDelete()
        }
    }

    var showAddExpenseIncomeSheet by remember { mutableStateOf(false) }
    var showAddTransactionDialog by remember { mutableStateOf(false) }
    var addTransactionInitialType by remember { mutableStateOf("DEBIT") }

    var showAddLendingDialog by remember { mutableStateOf(false) }
    var addLendingInitialType by remember { mutableStateOf("LENT") }
    var addLendingInitialAmount by remember { mutableDoubleStateOf(0.0) }
    var addLendingInitialPerson by remember { mutableStateOf("") }
    var addLendingInitialNotes by remember { mutableStateOf<String?>("") }
    var editingLendingEntry by remember { mutableStateOf<LendingWithRepayments?>(null) }

    var showSplitSheet by remember { mutableStateOf(false) }
    var splitInitialAmount by remember { mutableStateOf<Double?>(null) }
    var splitInitialDescription by remember { mutableStateOf<String?>(null) }
    var bridgeTransaction by remember { mutableStateOf<TransactionWithCategory?>(null) }

    val isAnyEntryModalOpen = showAddTransactionDialog || showAddLendingDialog || showSplitSheet || bridgeTransaction != null
    var openWalletSheetFromWidget by remember { mutableStateOf(false) }
    var showSetBudgetDialog by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val updateManager = remember { com.omkarnub.kanri.data.update.AppUpdateManager.getInstance(context) }
    val updatePrefs = remember { com.omkarnub.kanri.data.update.AppUpdatePreferences.getInstance(context) }
    val showUpdateTrigger by updateManager.showUpdatePopupTrigger.collectAsStateWithLifecycle()
    val pendingUpdate by updatePrefs.pendingUpdateFlow.collectAsStateWithLifecycle()
    var activeUpdateDialogInfo by remember { mutableStateOf<com.omkarnub.kanri.data.update.AppUpdateInfo?>(null) }

    LaunchedEffect(showUpdateTrigger, pendingUpdate) {
        if (showUpdateTrigger) {
            updateManager.dismissUpdatePopupTrigger()
            val info = pendingUpdate
            if (info != null) {
                activeUpdateDialogInfo = info
            } else {
                updateManager.checkForUpdate().onSuccess { freshInfo ->
                    if (freshInfo != null) {
                        activeUpdateDialogInfo = freshInfo
                    }
                }
            }
        }
    }

    val widgetActionEvent by com.omkarnub.kanri.widget.KanriWidgetActions.pendingActionEvent.collectAsStateWithLifecycle()
    LaunchedEffect(widgetActionEvent) {
        val event = widgetActionEvent ?: return@LaunchedEffect
        when (event.action) {
            com.omkarnub.kanri.widget.KanriWidgetActions.ACTION_SPLIT_BILL -> {
                showSettingsScreen = false
                showProfileScreen = false
                showHistoryScreen = false
                val (amt, desc) = com.omkarnub.kanri.widget.KanriWidgetActions.consumeSplitPayload()
                splitInitialAmount = amt
                splitInitialDescription = desc
                showSplitSheet = true
                com.omkarnub.kanri.widget.KanriWidgetActions.consumeAction()
            }
            com.omkarnub.kanri.widget.KanriWidgetActions.ACTION_ADD_EXPENSE -> {
                showSettingsScreen = false
                showProfileScreen = false
                showHistoryScreen = false
                addTransactionInitialType = "DEBIT"
                showAddTransactionDialog = true
                com.omkarnub.kanri.widget.KanriWidgetActions.consumeAction()
            }
            com.omkarnub.kanri.widget.KanriWidgetActions.ACTION_ADD_INCOME -> {
                showSettingsScreen = false
                showProfileScreen = false
                showHistoryScreen = false
                addTransactionInitialType = "CREDIT"
                showAddTransactionDialog = true
                com.omkarnub.kanri.widget.KanriWidgetActions.consumeAction()
            }
            com.omkarnub.kanri.widget.KanriWidgetActions.ACTION_OPEN_GOALS -> {
                showSettingsScreen = false
                showProfileScreen = false
                showHistoryScreen = false
                selectedTab = KanriTab.GOALS
                com.omkarnub.kanri.widget.KanriWidgetActions.consumeAction()
            }
            com.omkarnub.kanri.widget.KanriWidgetActions.ACTION_OPEN_LENDING -> {
                showSettingsScreen = false
                showProfileScreen = false
                showHistoryScreen = false
                selectedTab = KanriTab.LEND_BORROW
                com.omkarnub.kanri.widget.KanriWidgetActions.consumeAction()
            }
            com.omkarnub.kanri.widget.KanriWidgetActions.ACTION_OPEN_HOME -> {
                showSettingsScreen = false
                showProfileScreen = false
                showHistoryScreen = false
                selectedTab = KanriTab.HOME
                com.omkarnub.kanri.widget.KanriWidgetActions.consumeAction()
            }
            com.omkarnub.kanri.widget.KanriWidgetActions.ACTION_OPEN_WALLET -> {
                showSettingsScreen = false
                showProfileScreen = false
                showHistoryScreen = false
                selectedTab = KanriTab.HOME
                openWalletSheetFromWidget = true
                com.omkarnub.kanri.widget.KanriWidgetActions.consumeAction()
            }
            com.omkarnub.kanri.widget.KanriWidgetActions.ACTION_OPEN_BUDGET,
            com.omkarnub.kanri.widget.KanriWidgetActions.ACTION_OPEN_REVIEW,
            com.omkarnub.kanri.widget.KanriWidgetActions.ACTION_OPEN_STREAK -> {
                showSettingsScreen = false
                showProfileScreen = false
                showHistoryScreen = false
                selectedTab = KanriTab.HOME
                com.omkarnub.kanri.widget.KanriWidgetActions.consumeAction()
            }
            com.omkarnub.kanri.widget.KanriWidgetActions.ACTION_OPEN_TODAY,
            com.omkarnub.kanri.widget.KanriWidgetActions.ACTION_OPEN_HEATMAP -> {
                showSettingsScreen = false
                showProfileScreen = false
                showHistoryScreen = true
                com.omkarnub.kanri.widget.KanriWidgetActions.consumeAction()
            }
        }
    }

    val currentDestination: MainNavDestination = when {
        viewingTransactionId != null -> MainNavDestination.TransactionDetail(viewingTransactionId!!)
        showSettingsScreen -> MainNavDestination.Settings
        showProfileScreen -> MainNavDestination.Profile
        showHistoryScreen -> MainNavDestination.History
        else -> MainNavDestination.Tabs
    }

    BackHandler(enabled = viewingTransactionId != null) {
        viewingTransactionId = null
    }

    BackHandler(enabled = showSettingsScreen && viewingTransactionId == null) {
        showSettingsScreen = false
    }

    BackHandler(enabled = showProfileScreen && !showSettingsScreen && viewingTransactionId == null) {
        showProfileScreen = false
    }

    BackHandler(enabled = showHistoryScreen && viewingTransactionId == null && !showSettingsScreen && !showProfileScreen) {
        showHistoryScreen = false
    }

    // 1. Close floating '+' menu first if open
    BackHandler(enabled = currentDestination == MainNavDestination.Tabs && showAddExpenseIncomeSheet) {
        showAddExpenseIncomeSheet = false
    }

    // 2. Return to Home tab instead of exiting when on Insights, Lend & Borrow, or Goals
    BackHandler(
        enabled = currentDestination == MainNavDestination.Tabs &&
            !showAddExpenseIncomeSheet &&
            !isInsightsSubScreenOpen &&
            selectedTab != KanriTab.HOME
    ) {
        selectedTab = KanriTab.HOME
    }

    // 3. Double-back to exit when already on Home tab
    var lastBackPressMillis by remember { mutableLongStateOf(0L) }
    BackHandler(
        enabled = currentDestination == MainNavDestination.Tabs &&
            !showAddExpenseIncomeSheet &&
            !isInsightsSubScreenOpen &&
            selectedTab == KanriTab.HOME
    ) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastBackPressMillis < 2_000L) {
            (context as? android.app.Activity)?.finish()
        } else {
            lastBackPressMillis = now
            android.widget.Toast.makeText(context, "Press back again to exit", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    // Scoped HazeState strictly for blurring scrolling tab content behind KanriFloatingDock
    // and AddExpenseIncomePopup. In-content cards use LocalBlurredBackdrop (0 blur passes on scroll),
    // and separate-window dialogs use native SurfaceFlinger window blur (LocalHazeState = null).
    val dockHazeState = remember { HazeState() }

    CompositionLocalProvider(LocalHazeState provides null) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
            targetState = currentDestination,
            transitionSpec = {
                val isPush = targetState.depth > initialState.depth ||
                    (targetState.depth == initialState.depth && targetState != initialState && targetState != MainNavDestination.Tabs)
                if (isPush) {
                    KanriMotion.screenPushEnter().togetherWith(KanriMotion.screenPushExit())
                } else {
                    KanriMotion.screenPopEnter().togetherWith(KanriMotion.screenPopExit())
                }
            },
            label = "mainNavDestinationTransition",
            modifier = modifier.fillMaxSize()
        ) { destination ->
            when (destination) {
                MainNavDestination.Tabs -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Scrolling tab content marked as hazeSource strictly for the floating dock & '+' popup
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                val isForward = targetState.ordinal >= initialState.ordinal
                                KanriMotion.tabTransition(isForward)
                            },
                            label = "tabTransition",
                            modifier = Modifier
                                .fillMaxSize()
                                .hazeSource(state = dockHazeState)
                        ) { targetTab ->
                            when (targetTab) {
                                KanriTab.HOME -> HomeScreen(
                                    onOpenProfile = { if (canNavigate()) showProfileScreen = true },
                                    onOpenSettings = { if (canNavigate()) showSettingsScreen = true },
                                    onNavigateToHistory = { if (canNavigate()) showHistoryScreen = true },
                                    onNavigateToLending = { selectedTab = KanriTab.LEND_BORROW },
                                    onNavigateToInsights = { selectedTab = KanriTab.INSIGHTS },
                                    onTransactionClick = { item -> if (canNavigate()) viewingTransactionId = item.transaction.id },
                                    openWalletSheet = openWalletSheetFromWidget,
                                    onWalletSheetOpened = { openWalletSheetFromWidget = false },
                                    onOpenLendBorrowTransaction = { bridgeTransaction = it },
                                    viewModel = homeViewModel,
                                    modifier = Modifier.fillMaxSize()
                                )
                                KanriTab.INSIGHTS -> MonthViewScreen(
                                    onOpenSettings = { showProfileScreen = true },
                                    onSubScreenStateChanged = { isInsightsSubScreenOpen = it },
                                    modifier = Modifier.fillMaxSize()
                                )
                                KanriTab.LEND_BORROW -> LendingScreen(
                                    viewModel = lendingViewModel,
                                    hubViewModel = lendingHubViewModel,
                                    onOpenAddEntry = { type, person, amount, notes, existingEntry ->
                                        addLendingInitialType = type
                                        addLendingInitialPerson = person
                                        addLendingInitialAmount = amount
                                        addLendingInitialNotes = notes ?: ""
                                        editingLendingEntry = existingEntry
                                        showAddLendingDialog = true
                                    },
                                    onOpenSplitExpense = {
                                        showSplitSheet = true
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                                KanriTab.GOALS -> GoalsScreen(
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        // Floating Frosted Glass Menu Popup for '+' button (blurs live tab content)
                        AddExpenseIncomePopup(
                            isOpen = showAddExpenseIncomeSheet,
                            onDismiss = { showAddExpenseIncomeSheet = false },
                            onAddExpense = {
                                addTransactionInitialType = "DEBIT"
                                showAddTransactionDialog = true
                            },
                            onAddIncome = {
                                addTransactionInitialType = "CREDIT"
                                showAddTransactionDialog = true
                            },
                            hazeState = dockHazeState
                        )

                        // Floating Translucent Glass Dock Overlay (blurs live scrolling tab content)
                        AnimatedVisibility(
                            visible = !isInsightsSubScreenOpen && !isAnyEntryModalOpen,
                            enter = slideInVertically(
                                initialOffsetY = { it },
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                            ) + fadeIn(tween(180)),
                            exit = slideOutVertically(
                                targetOffsetY = { it },
                                animationSpec = tween(200, easing = KanriMotion.EaseOut)
                            ) + fadeOut(tween(140)),
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            KanriFloatingDock(
                                selectedTab = selectedTab,
                                onTabSelected = { selectedTab = it },
                                onAddClick = { showAddExpenseIncomeSheet = !showAddExpenseIncomeSheet },
                                isAddMenuOpen = showAddExpenseIncomeSheet,
                                hazeState = dockHazeState
                            )
                        }
                    }
                }
                MainNavDestination.History -> {
                    SearchScreen(
                        onBack = { showHistoryScreen = false },
                        autoFocus = false,
                        onTransactionClick = { item -> viewingTransactionId = item.transaction.id },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                MainNavDestination.Profile -> {
                    ProfileScreen(
                        onClose = { showProfileScreen = false },
                        onOpenSettings = {
                            showSettingsScreen = true
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                MainNavDestination.Settings -> {
                    SettingsScreen(
                        onBack = { showSettingsScreen = false },
                        onReplayOnboarding = onReplayOnboarding,
                        onTestLockScreen = onTestLockScreen,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is MainNavDestination.TransactionDetail -> {
                    TransactionDetailScreen(
                        transactionId = destination.txId,
                        onBack = { viewingTransactionId = null },
                        onDeleted = { viewingTransactionId = null },
                        viewModel = homeViewModel,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

            SnackbarHost(
                hostState = undoSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 104.dp, start = 16.dp, end = 16.dp)
            )
        }

        // Separate-window dialogs use native SurfaceFlinger window blur (no cross-window Haze)
        if (showAddTransactionDialog) {
            val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
            AddTransactionDialog(
                initialType = addTransactionInitialType,
                categories = homeState.categories,
                onDismiss = { showAddTransactionDialog = false },
                onConfirm = { amount, type, counterparty, sourceType, categoryId, wallet, timestamp ->
                    homeViewModel.addManualTransaction(amount, type, counterparty, sourceType, categoryId, wallet, timestamp)
                },
                onOpenLendBorrow = { amount, type, counterparty, note ->
                    showAddTransactionDialog = false
                    addLendingInitialType = type
                    addLendingInitialAmount = amount
                    addLendingInitialPerson = counterparty
                    addLendingInitialNotes = note
                    editingLendingEntry = null
                    showAddLendingDialog = true
                },
                hazeState = null
            )
        }

        if (showAddLendingDialog) {
            val lendingHubState by lendingHubViewModel.uiState.collectAsStateWithLifecycle()
            val recentPeople = remember(lendingHubState.allPeopleSummaries) {
                lendingHubState.allPeopleSummaries.map { it.displayName }
            }
            com.omkarnub.kanri.ui.lending.LendingEntryDialog(
                onDismiss = {
                    showAddLendingDialog = false
                    editingLendingEntry = null
                },
                onSave = { personName, amount, type, date, dueDate, notes, wallet ->
                    if (editingLendingEntry != null) {
                        lendingHubViewModel.editEntry(
                            id = editingLendingEntry!!.lending.id,
                            personName = personName,
                            amount = amount,
                            type = type,
                            date = date,
                            dueDate = dueDate,
                            notes = notes
                        )
                    } else {
                        lendingHubViewModel.addEntry(
                            personName = personName,
                            amount = amount,
                            type = type,
                            date = date,
                            dueDate = dueDate,
                            notes = notes,
                            wallet = wallet
                        )
                    }
                },
                initialType = addLendingInitialType,
                initialPersonName = addLendingInitialPerson,
                initialAmount = addLendingInitialAmount,
                initialNotes = addLendingInitialNotes,
                existingEntry = editingLendingEntry,
                recentPeople = recentPeople,
                allPeople = lendingHubState.allPeopleSummaries,
                hazeState = null
            )
        }

        if (showSplitSheet) {
            val lendingHubState by lendingHubViewModel.uiState.collectAsStateWithLifecycle()
            val existingPeople = remember(lendingHubState.allPeopleSummaries) {
                lendingHubState.allPeopleSummaries.map { it.displayName }.distinct().filter { it.isNotBlank() }
            }
            com.omkarnub.kanri.ui.lending.SplitExpenseEntryDialog(
                onDismiss = {
                    showSplitSheet = false
                    splitInitialAmount = null
                    splitInitialDescription = null
                },
                onSaveLenderSplit = { friendNames, perPersonShare, eventDescription ->
                    lendingViewModel.addSplitAsLender(friendNames, perPersonShare, eventDescription)
                },
                onSaveBorrowerSplit = { payerName, userShare, eventDescription ->
                    lendingViewModel.addSplitAsBorrower(payerName, userShare, eventDescription)
                },
                existingPeople = existingPeople,
                initialAmount = splitInitialAmount,
                initialDescription = splitInitialDescription,
                hazeState = null
            )
        }

        bridgeTransaction?.let { target ->
            com.omkarnub.kanri.ui.lending.LendingTransactionBridgeDialog(
                targetTransaction = target,
                onDismiss = { bridgeTransaction = null }
            )
        }

        if (showSetBudgetDialog) {
            val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
            SetBudgetDialog(
                currentBudget = homeState.monthlyBudget,
                monthName = homeState.currentMonthName,
                onDismiss = { showSetBudgetDialog = false },
                onSaveBudget = { newLimit ->
                    homeViewModel.updateMonthlyBudget(newLimit)
                    showSetBudgetDialog = false
                }
            )
        }

        if (activeUpdateDialogInfo != null) {
            com.omkarnub.kanri.ui.update.AppUpdateDialog(
                updateInfo = activeUpdateDialogInfo!!,
                onDismiss = { activeUpdateDialogInfo = null }
            )
        }
    }
}
