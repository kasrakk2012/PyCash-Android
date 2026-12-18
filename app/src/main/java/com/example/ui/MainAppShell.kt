package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UserPrefs
import com.example.model.AppDestination
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.Expense
import com.example.model.Income
import com.example.model.Loan
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.UnifiedTransaction
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AnalysisScreen
import com.example.ui.screens.ChartsScreen
import com.example.ui.screens.ConfirmActionDialog
import com.example.ui.screens.CurrencyScreen
import com.example.ui.screens.EditExpenseDialog
import com.example.ui.screens.EditIncomeDialog
import com.example.ui.screens.EditLoanDialog
import com.example.ui.screens.GoalCelebrationDialog
import com.example.ui.screens.GoalScreen
import com.example.ui.screens.InfoMessageDialog
import com.example.ui.screens.PersonalityScreen
import com.example.ui.screens.ReportScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.stringsFor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppShell(
    viewModel: PyCashViewModel,
    userEmail: String?,
    prefs: UserPrefs,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeToggle: () -> Unit,
    onCurrencyChange: (CurrencyCode) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = stringsFor(prefs.language)
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    var destinationName by rememberSaveable { mutableStateOf(AppDestination.TRANSACTIONS.name) }
    val destination = AppDestination.valueOf(destinationName)

    val isSecondary = destination == AppDestination.CURRENCY ||
        destination == AppDestination.GOALS ||
        destination == AppDestination.PERSONALITY

    // Handle Android Back button on secondary destinations
    BackHandler(enabled = isSecondary) {
        destinationName = AppDestination.TRANSACTIONS.name
    }

    // Collect ViewModel state
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val analysis by viewModel.analysis.collectAsStateWithLifecycle()
    val currentGoal by viewModel.currentGoal.collectAsStateWithLifecycle()
    val monthlyBudget by viewModel.monthlyBudget.collectAsStateWithLifecycle()
    val transactions by viewModel.filteredTransactions.collectAsStateWithLifecycle()
    val incomesState by viewModel.incomesState.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val loansState by viewModel.loansState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val chartTab by viewModel.chartTab.collectAsStateWithLifecycle()
    val rates by viewModel.currencyRates.collectAsStateWithLifecycle()
    val isRefreshingRates by viewModel.isRefreshingRates.collectAsStateWithLifecycle()
    val clockText by viewModel.clockText.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isAiBusy by viewModel.isAiBusy.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val goalCelebration by viewModel.goalCelebration.collectAsStateWithLifecycle()

    // Dialog states
    var showCurrencyMenu by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showClearLastMonthDialog by remember { mutableStateOf(false) }
    var showDeleteCompletedDialog by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<UnifiedTransaction?>(null) }
    var pendingPayLoanItem by remember { mutableStateOf<UnifiedTransaction?>(null) }
    var editingIncome by remember { mutableStateOf<Income?>(null) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var editingLoan by remember { mutableStateOf<Loan?>(null) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    val errorMsg = (incomesState as? UiState.Error)?.message
        ?: (expensesState as? UiState.Error)?.message
        ?: (loansState as? UiState.Error)?.message

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(errorMsg) {
        if (!errorMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(errorMsg)
        }
    }

    val primaryTabs = listOf(
        Triple(AppDestination.TRANSACTIONS, s.transactions, Icons.AutoMirrored.Rounded.ReceiptLong),
        Triple(AppDestination.CHARTS, s.charts, Icons.Rounded.BarChart),
        Triple(AppDestination.REPORT, s.report, Icons.Rounded.Payments),
        Triple(AppDestination.ANALYSIS, s.analysis, Icons.Rounded.Insights),
        Triple(AppDestination.AI, s.aiAssistant, Icons.Rounded.AutoAwesome)
    )

    val topTitle = when (destination) {
        AppDestination.TRANSACTIONS -> s.appTitle
        AppDestination.CHARTS -> s.charts
        AppDestination.REPORT -> s.report
        AppDestination.ANALYSIS -> s.analysis
        AppDestination.AI -> s.aiAssistant
        AppDestination.CURRENCY -> s.currencyRates
        AppDestination.GOALS -> s.goalsAndBudget
        AppDestination.PERSONALITY -> s.personality
    }

    fun navigate(dest: AppDestination) {
        destinationName = dest.name
        scope.launch { drawerState.close() }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !isExpanded,
            drawerContent = {
                ModalDrawerSheet {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = "PyCash",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (!userEmail.isNullOrBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = clockText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        NavigationDrawerItem(
                            icon = { Icon(Icons.Rounded.CurrencyExchange, contentDescription = null) },
                            label = { Text(s.currencyRates) },
                            selected = destination == AppDestination.CURRENCY,
                            onClick = { navigate(AppDestination.CURRENCY) }
                        )
                        NavigationDrawerItem(
                            icon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                            label = { Text(s.goalsAndBudget) },
                            selected = destination == AppDestination.GOALS,
                            onClick = { navigate(AppDestination.GOALS) }
                        )
                        NavigationDrawerItem(
                            icon = { Icon(Icons.Rounded.Psychology, contentDescription = null) },
                            label = { Text(s.personality) },
                            selected = destination == AppDestination.PERSONALITY,
                            onClick = { navigate(AppDestination.PERSONALITY) }
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        NavigationDrawerItem(
                            icon = { Icon(Icons.Rounded.Language, contentDescription = null) },
                            label = { Text("${s.language}: ${prefs.language.flag} ${prefs.language.nativeName}") },
                            selected = false,
                            onClick = {
                                onLanguageChange(prefs.language.next())
                            }
                        )
                        NavigationDrawerItem(
                            icon = { Icon(if (prefs.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, contentDescription = null) },
                            label = { Text(s.themeToggle) },
                            selected = false,
                            onClick = { onThemeToggle() }
                        )
                        NavigationDrawerItem(
                            icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                            label = { Text(s.about) },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                showAboutDialog = true
                            }
                        )
                        NavigationDrawerItem(
                            icon = { Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null) },
                            label = { Text(s.help) },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                showHelpDialog = true
                            }
                        )

                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(8.dp))

                        NavigationDrawerItem(
                            icon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            label = { Text(s.logout, color = MaterialTheme.colorScheme.error) },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                showLogoutDialog = true
                            }
                        )
                    }
                }
            }
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpanded) {
                    NavigationRail(modifier = Modifier.padding(top = 8.dp)) {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Rounded.Menu, contentDescription = s.menu)
                        }
                        Spacer(Modifier.height(8.dp))
                        primaryTabs.forEach { (dest, label, icon) ->
                            NavigationRailItem(
                                selected = destination == dest,
                                onClick = { navigate(dest) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        NavigationRailItem(
                            selected = destination == AppDestination.CURRENCY,
                            onClick = { navigate(AppDestination.CURRENCY) },
                            icon = { Icon(Icons.Rounded.CurrencyExchange, contentDescription = s.currencyRates) },
                            label = { Text(s.currencyRates, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                        NavigationRailItem(
                            selected = destination == AppDestination.GOALS,
                            onClick = { navigate(AppDestination.GOALS) },
                            icon = { Icon(Icons.Rounded.Flag, contentDescription = s.goalsAndBudget) },
                            label = { Text(s.goalsAndBudget, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            ),
                            navigationIcon = {
                                if (isSecondary) {
                                    IconButton(
                                        onClick = { destinationName = AppDestination.TRANSACTIONS.name },
                                        modifier = Modifier.testTag("nav_back_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.transactions)
                                    }
                                } else if (!isExpanded) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("nav_menu_button")
                                    ) {
                                        Icon(Icons.Rounded.Menu, contentDescription = s.menu)
                                    }
                                }
                            },
                            title = {
                                Column {
                                    Text(
                                        text = topTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isExpanded) {
                                        Text(
                                            text = clockText,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            actions = {
                                // Currency Selector (actually converts displayed values!)
                                Box {
                                    IconButton(
                                        onClick = { showCurrencyMenu = true },
                                        modifier = Modifier.testTag("currency_selector_button")
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(prefs.displayCurrency.flag, style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = showCurrencyMenu,
                                        onDismissRequest = { showCurrencyMenu = false }
                                    ) {
                                        CurrencyCode.entries.forEach { code ->
                                            DropdownMenuItem(
                                                text = { Text("${code.flag} ${code.code} — ${code.displayName(prefs.language)}") },
                                                leadingIcon = if (code == prefs.displayCurrency) {
                                                    { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) }
                                                } else null,
                                                onClick = {
                                                    onCurrencyChange(code)
                                                    showCurrencyMenu = false
                                                }
                                            )
                                        }
                                    }
                                }

                                // Language quick cycle
                                IconButton(
                                    onClick = { onLanguageChange(prefs.language.next()) },
                                    modifier = Modifier.testTag("language_cycle_button")
                                ) {
                                    Text(prefs.language.flag, style = MaterialTheme.typography.titleMedium)
                                }

                                // Theme quick toggle
                                IconButton(
                                    onClick = onThemeToggle,
                                    modifier = Modifier.testTag("theme_toggle_button")
                                ) {
                                    Icon(
                                        if (prefs.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                        contentDescription = s.themeToggle
                                    )
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!isExpanded) {
                            NavigationBar {
                                primaryTabs.forEach { (dest, label, icon) ->
                                    NavigationBarItem(
                                        selected = destination == dest,
                                        onClick = { navigate(dest) },
                                        icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp)) },
                                        label = {
                                            Text(
                                                label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier.testTag("tab_${dest.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (destination) {
                            AppDestination.TRANSACTIONS -> TransactionsScreen(
                                language = prefs.language,
                                displayCurrency = prefs.displayCurrency,
                                rates = rates,
                                summary = summary,
                                recentTransactions = transactions.take(5),
                                isMutating = isMutating,
                                onAddIncome = { amt, desc, done -> viewModel.addIncome(amt, desc, prefs.language, done) },
                                onAddExpense = { amt, cat, desc, done -> viewModel.addExpense(amt, cat, desc, prefs.language, done) },
                                onAddLoan = { name, amt, mon, mos, rate, done ->
                                    viewModel.addLoan(name, amt, mon, mos, rate, prefs.language, done)
                                },
                                onValidationError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                                onSeeAll = { destinationName = AppDestination.REPORT.name }
                            )

                            AppDestination.CHARTS -> ChartsScreen(
                                language = prefs.language,
                                summary = summary,
                                activeTab = chartTab,
                                onSelectTab = { viewModel.setChartTab(it) },
                                displayCurrency = prefs.displayCurrency,
                                rates = rates
                            )

                            AppDestination.REPORT -> ReportScreen(
                                language = prefs.language,
                                displayCurrency = prefs.displayCurrency,
                                rates = rates,
                                summary = summary,
                                transactions = transactions,
                                searchQuery = searchQuery,
                                filter = filter,
                                sort = sort,
                                onSearchChange = { viewModel.setSearchQuery(it) },
                                onFilterChange = { viewModel.setFilter(it) },
                                onSortChange = { viewModel.setSort(it) },
                                onClearLastMonth = { showClearLastMonthDialog = true },
                                onDeleteCompletedLoans = { showDeleteCompletedDialog = true },
                                onExportJson = { shareText(context, viewModel.buildJsonBackup(), "application/json", "pycash_backup.json") },
                                onExportCsv = { shareText(context, viewModel.buildCsvBackup(), "text/csv", "pycash_export.csv") },
                                onEditTransaction = { item ->
                                    when (item.type) {
                                        TransactionType.INCOME -> editingIncome = viewModel.getRawIncome(item.id)
                                        TransactionType.EXPENSE -> editingExpense = viewModel.getRawExpense(item.id)
                                        TransactionType.LOAN -> editingLoan = viewModel.getRawLoan(item.id)
                                    }
                                },
                                onPayLoanInstallment = { item -> pendingPayLoanItem = item },
                                onDeleteTransaction = { item -> pendingDeleteItem = item }
                            )

                            AppDestination.ANALYSIS -> AnalysisScreen(
                                language = prefs.language,
                                analysis = analysis,
                                displayCurrency = prefs.displayCurrency,
                                rates = rates
                            )

                            AppDestination.AI -> AiAssistantScreen(
                                language = prefs.language,
                                messages = chatMessages,
                                isBusy = isAiBusy,
                                onEnsureGreeting = { viewModel.ensureGreeting(prefs.language) },
                                onSendMessage = { viewModel.sendAiMessage(it, prefs.language) },
                                onAnalyzeTransactions = { viewModel.analyzeTransactionsWithAi(prefs.language) },
                                onClearChat = { viewModel.clearAiChat(prefs.language) }
                            )

                            AppDestination.CURRENCY -> CurrencyScreen(
                                language = prefs.language,
                                rates = rates,
                                isRefreshing = isRefreshingRates,
                                onRefresh = { viewModel.refreshRates(silent = false, language = prefs.language) }
                            )

                            AppDestination.GOALS -> GoalScreen(
                                language = prefs.language,
                                currentGoal = currentGoal,
                                monthlyBudget = monthlyBudget,
                                summary = summary,
                                analysis = analysis,
                                displayCurrency = prefs.displayCurrency,
                                rates = rates,
                                isMutating = isMutating,
                                onSaveGoal = { subj, amt -> viewModel.setGoal(subj, amt, prefs.language) },
                                onSaveBudget = { amt -> viewModel.saveMonthlyBudget(amt, prefs.displayCurrency, prefs.language) },
                                onValidationError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )

                            AppDestination.PERSONALITY -> PersonalityScreen(
                                language = prefs.language,
                                analysis = analysis
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- Dialogs ----
    if (showLogoutDialog) {
        ConfirmActionDialog(
            title = s.logout,
            message = s.confirmLogout,
            confirmLabel = s.logout,
            cancelLabel = s.cancel,
            isDestructive = true,
            onConfirm = onSignOut,
            onDismiss = { showLogoutDialog = false }
        )
    }
    if (showClearLastMonthDialog) {
        ConfirmActionDialog(
            title = s.clearLastMonth,
            message = s.confirmClearLastMonth,
            confirmLabel = s.confirm,
            cancelLabel = s.cancel,
            isDestructive = true,
            onConfirm = { viewModel.clearLastMonthData(prefs.language) },
            onDismiss = { showClearLastMonthDialog = false }
        )
    }
    if (showDeleteCompletedDialog) {
        ConfirmActionDialog(
            title = s.deleteCompletedLoans,
            message = s.confirmDeleteCompleted,
            confirmLabel = s.confirm,
            cancelLabel = s.cancel,
            isDestructive = true,
            onConfirm = { viewModel.deleteCompletedLoans(prefs.language) },
            onDismiss = { showDeleteCompletedDialog = false }
        )
    }
    pendingDeleteItem?.let { item ->
        ConfirmActionDialog(
            title = s.delete,
            message = s.confirmDeleteItem,
            confirmLabel = s.delete,
            cancelLabel = s.cancel,
            isDestructive = true,
            onConfirm = { viewModel.deleteTransaction(item, prefs.language) },
            onDismiss = { pendingDeleteItem = null }
        )
    }
    pendingPayLoanItem?.let { item ->
        ConfirmActionDialog(
            title = s.payInstallment,
            message = s.confirmPayInstallment,
            confirmLabel = s.confirm,
            cancelLabel = s.cancel,
            onConfirm = { viewModel.payLoanInstallment(item.id, prefs.language) },
            onDismiss = { pendingPayLoanItem = null }
        )
    }
    editingIncome?.let { inc ->
        EditIncomeDialog(
            income = inc,
            language = prefs.language,
            onSave = { amt, desc, date -> viewModel.updateIncome(inc.id, amt, desc, date, prefs.language) },
            onDismiss = { editingIncome = null },
            onValidationError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
        )
    }
    editingExpense?.let { exp ->
        EditExpenseDialog(
            expense = exp,
            language = prefs.language,
            onSave = { amt, cat, desc, date -> viewModel.updateExpense(exp.id, amt, cat, desc, date, prefs.language) },
            onDismiss = { editingExpense = null },
            onValidationError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
        )
    }
    editingLoan?.let { ln ->
        EditLoanDialog(
            loan = ln,
            language = prefs.language,
            onSave = { name, amt, mon, mos, rate, date ->
                viewModel.updateLoan(ln.id, name, amt, mon, mos, rate, date, prefs.language)
            },
            onDismiss = { editingLoan = null },
            onValidationError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
        )
    }
    goalCelebration?.let { g ->
        GoalCelebrationDialog(
            goal = g,
            language = prefs.language,
            onDismiss = { viewModel.dismissGoalCelebration() }
        )
    }
    if (showAboutDialog) {
        InfoMessageDialog(
            title = s.aboutTitle,
            text = s.aboutText,
            okLabel = s.ok,
            isHelp = false,
            onDismiss = { showAboutDialog = false }
        )
    }
    if (showHelpDialog) {
        InfoMessageDialog(
            title = s.helpTitle,
            text = s.helpText,
            okLabel = s.ok,
            isHelp = true,
            onDismiss = { showHelpDialog = false }
        )
    }
}

private fun shareText(context: Context, content: String, mimeType: String, title: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, content)
    }
    val chooser = Intent.createChooser(sendIntent, title).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
}
