package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import com.example.ui.AppViewModel
import com.example.ui.GamificationEvent
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Schedule daily reminders alarm
        com.example.utils.AlarmScheduler.scheduleDailyAlarm(applicationContext)

        // Request runtime permissions (Notifications and Location)
        val permissionsToRequest = mutableListOf<String>()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                permissionsToRequest.add(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (androidx.core.content.ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            permissionsToRequest.add(android.Manifest.permission.ACCESS_FINE_LOCATION)
            permissionsToRequest.add(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        if (permissionsToRequest.isNotEmpty()) {
            val requestPermissionsLauncher = registerForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
            ) { /* Handled */ }
            requestPermissionsLauncher.launch(permissionsToRequest.toTypedArray())
        }

        setContent {
            var isDarkThemeSet = isSystemInDarkTheme()
            var isDarkMode by remember { mutableStateOf(isDarkThemeSet) }

            MyApplicationTheme(darkTheme = isDarkMode) {
                val viewModel: AppViewModel = viewModel()

                var xpToastState by remember { mutableStateOf<Pair<Int, String>?>(null) }

                LaunchedEffect(viewModel) {
                    viewModel.gamificationEvents.collect { event ->
                        if (event is GamificationEvent.XpGain) {
                            val mappedReason = when {
                                event.reason == "Shop Registered" -> "New Shop Added"
                                event.reason == "Sales Completed" -> "New Sales Record Added"
                                event.reason.startsWith("Imported ") -> event.reason
                                event.reason.startsWith("Mission: ") -> "Completed Today's Target"
                                else -> event.reason
                            }
                            xpToastState = Pair(event.amount, mappedReason)
                        }
                    }
                }

                LaunchedEffect(xpToastState) {
                    if (xpToastState != null) {
                        kotlinx.coroutines.delay(2000)
                        xpToastState = null
                    }
                }
                var currentTab by remember { mutableStateOf("Dashboard") }
                var isAiChatOpen by remember { mutableStateOf(false) }
                var isTimetableOpen by remember { mutableStateOf(false) }
                var isDebugOpen by remember { mutableStateOf(false) }
                var isDailyTasksOpen by remember { mutableStateOf(false) }
                var showExitConfirmationDialog by remember { mutableStateOf(false) }

                val navigationHistory = remember { mutableStateListOf<String>("Dashboard") }

                fun navigateToParentTab(tab: String) {
                    if (tab != "Sales") {
                        viewModel.clearSalesOpenedFromCalendar()
                    }
                    navigationHistory.clear()
                    navigationHistory.add("Dashboard")
                    if (tab != "Dashboard") {
                        navigationHistory.add(tab)
                    }
                    currentTab = tab
                }

                fun navigateToChildTab(tab: String) {
                    if (navigationHistory.isEmpty() || navigationHistory.last() != tab) {
                        navigationHistory.add(tab)
                    }
                    currentTab = tab
                }

                fun navigateBack() {
                    if (navigationHistory.size > 1) {
                        navigationHistory.removeAt(navigationHistory.lastIndex)
                        currentTab = navigationHistory.last()
                        if (currentTab != "Sales") {
                            viewModel.clearSalesOpenedFromCalendar()
                        }
                    } else {
                        showExitConfirmationDialog = true
                    }
                }

                BackHandler(enabled = true) {
                    if (isAiChatOpen) {
                        isAiChatOpen = false
                    } else if (isTimetableOpen) {
                        isTimetableOpen = false
                    } else if (isDebugOpen) {
                        isDebugOpen = false
                    } else if (isDailyTasksOpen) {
                        isDailyTasksOpen = false
                    } else {
                        navigateBack()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        bottomBar = {
                            val items = listOf(
                                NavigationItem("Dashboard", Icons.Default.Dashboard),
                                NavigationItem("Locations", Icons.Default.Map),
                                NavigationItem("Shops", Icons.Default.Storefront),
                                NavigationItem("Products", Icons.Default.Category),
                                NavigationItem("Sales", Icons.Default.ReceiptLong),
                                NavigationItem("Reports", Icons.Default.Assessment),
                                NavigationItem("Settings", Icons.Default.Settings)
                            )
                            NavigationBar(
                                modifier = Modifier.testTag("app_bottom_nav_bar")
                            ) {
                                items.forEach { item ->
                                    NavigationBarItem(
                                        selected = currentTab == item.label,
                                        onClick = { navigateToParentTab(item.label) },
                                        icon = { Icon(item.icon, contentDescription = item.label) },
                                        label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                        alwaysShowLabel = false,
                                        modifier = Modifier.testTag("nav_item_${item.label.lowercase()}")
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (navigationHistory.contains("Dashboard")) {
                                    Box(modifier = if (currentTab == "Dashboard") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        DashboardScreen(
                                            viewModel = viewModel,
                                            isCurrentTab = (currentTab == "Dashboard"),
                                            onNavigateToTab = { navigateToChildTab(it) },
                                            onQuickAddSales = {
                                                viewModel.triggerOpenAddSales()
                                                navigateToChildTab("Sales")
                                            },
                                            onOpenChat = { isAiChatOpen = true },
                                            onOpenTimetable = { isTimetableOpen = true },
                                            onOpenDailyTasks = { isDailyTasksOpen = true }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("Locations")) {
                                    Box(modifier = if (currentTab == "Locations") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        LocationsScreen(
                                            viewModel = viewModel,
                                            onNavigateToTab = { navigateToChildTab(it) },
                                            onOpenChat = { isAiChatOpen = true },
                                            onOpenTimetable = { isTimetableOpen = true },
                                            showBackButton = navigationHistory.size > 2 && navigationHistory.last() == "Locations",
                                            onBack = { navigateBack() }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("Shops")) {
                                    Box(modifier = if (currentTab == "Shops") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        ShopsScreen(
                                            viewModel = viewModel,
                                            onNavigateToTab = { navigateToChildTab(it) },
                                            onOpenChat = { isAiChatOpen = true },
                                            onOpenTimetable = { isTimetableOpen = true },
                                            showBackButton = navigationHistory.size > 2 && navigationHistory.last() == "Shops",
                                            onBack = { navigateBack() }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("Products")) {
                                    Box(modifier = if (currentTab == "Products") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        ProductsScreen(
                                            viewModel = viewModel,
                                            onOpenChat = { isAiChatOpen = true },
                                            onOpenTimetable = { isTimetableOpen = true },
                                            showBackButton = navigationHistory.size > 2 && navigationHistory.last() == "Products",
                                            onBack = { navigateBack() }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("Sales")) {
                                    val isSalesFromCalendar by viewModel.isSalesOpenedFromCalendar.collectAsStateWithLifecycle()
                                    Box(modifier = if (currentTab == "Sales") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        SalesScreen(
                                            viewModel = viewModel,
                                            onOpenChat = { isAiChatOpen = true },
                                            onOpenTimetable = { isTimetableOpen = true },
                                            onBackToParent = { navigateBack() },
                                            showBackButton = isSalesFromCalendar || (navigationHistory.size > 2 && navigationHistory.last() == "Sales"),
                                            onNavigateToBreakdown = { navigateToChildTab("PacketsSoldBreakdown") },
                                            onNavigateToTab = { navigateToChildTab(it) }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("Reports")) {
                                    Box(modifier = if (currentTab == "Reports") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        ReportsScreen(
                                            viewModel = viewModel,
                                            onOpenChat = { isAiChatOpen = true },
                                            onOpenTimetable = { isTimetableOpen = true },
                                            showBackButton = navigationHistory.size > 2 && navigationHistory.last() == "Reports",
                                            onBack = { navigateBack() }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("Settings")) {
                                    Box(modifier = if (currentTab == "Settings") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        SettingsScreen(
                                            viewModel = viewModel,
                                            isDarkMode = isDarkMode,
                                            onToggleDarkMode = { isDarkMode = it },
                                            onOpenChat = { isAiChatOpen = true },
                                            onOpenTimetable = { isTimetableOpen = true },
                                            onOpenDebug = { isDebugOpen = true },
                                            onOpenCostEngine = { navigateToChildTab("CostEngine") },
                                            onOpenRemarks = { navigateToChildTab("Remarks") },
                                            onOpenExpenses = { navigateToChildTab("BusinessExpenses") },
                                            onOpenProductCostCalculator = { navigateToChildTab("ProductCostCalculator") },
                                            onOpenInvoices = { navigateToChildTab("PaymentInvoices") }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("PaymentInvoices")) {
                                    Box(modifier = if (currentTab == "PaymentInvoices") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        PaymentInvoicesScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateBack() }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("TodaySalesTarget")) {
                                    Box(modifier = if (currentTab == "TodaySalesTarget") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        TodaySalesTargetScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateBack() }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("BusinessExpenses")) {
                                    Box(modifier = if (currentTab == "BusinessExpenses") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        BusinessExpensesScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateBack() }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("Levels")) {
                                    Box(modifier = if (currentTab == "Levels") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        LevelsScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateBack() }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("CostEngine")) {
                                    Box(modifier = if (currentTab == "CostEngine") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        CostEngineScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateBack() }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("SalesPlanning")) {
                                    Box(modifier = if (currentTab == "SalesPlanning") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        SalesPlanningScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateBack() },
                                            onNavigateToTab = { navigateToChildTab(it) }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("Remarks")) {
                                    Box(modifier = if (currentTab == "Remarks") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        RemarksScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateBack() }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("PacketsSoldBreakdown")) {
                                    Box(modifier = if (currentTab == "PacketsSoldBreakdown") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        PacketsSoldBreakdownScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateBack() },
                                            onNavigateToSales = { navigateToParentTab("Sales") }
                                        )
                                    }
                                }

                                if (navigationHistory.contains("SalesCalendar")) {
                                    Box(modifier = if (currentTab == "SalesCalendar") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        SalesCalendarScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateBack() },
                                            onDateSelected = { dateMillis, year, month ->
                                                viewModel.selectCalendarDateAndOpenSales(dateMillis, year, month)
                                                navigateToChildTab("Sales")
                                            }
                                            ,
                                            onViewMonthSales = { year, month ->
                                                viewModel.selectCalendarMonthAndOpenSales(year, month)
                                                navigateToChildTab("Sales")
                                            }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("ProductCostCalculator")) {
                                    Box(modifier = if (currentTab == "ProductCostCalculator") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        com.example.ui.screens.ProductCostCalculatorScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateBack() }
                                        )
                                    }
                                }
                                if (navigationHistory.contains("MonthlyDistributionTimeline")) {
                                    Box(modifier = if (currentTab == "MonthlyDistributionTimeline") Modifier.fillMaxSize() else Modifier.size(0.dp).graphicsLayer { alpha = 0f }) {
                                        MonthlyDistributionTimelineScreen(
                                            viewModel = viewModel,
                                            onBack = { navigateBack() }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isAiChatOpen) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            AiAssistantScreen(viewModel = viewModel, onClose = { isAiChatOpen = false })
                        }
                    }

                    if (isTimetableOpen) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            WeeklyTimetableScreen(
                                viewModel = viewModel,
                                onClose = { isTimetableOpen = false },
                                onNavigateToTab = { tab ->
                                    isTimetableOpen = false
                                    navigateToChildTab(tab)
                                }
                            )
                        }
                    }

                    if (isDebugOpen) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            DebugScreen(viewModel = viewModel, onClose = { isDebugOpen = false })
                        }
                    }

                    if (isDailyTasksOpen) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            DailyTasksScreen(viewModel = viewModel, onClose = { isDailyTasksOpen = false })
                        }
                    }

                    GlobalErrorDisplay(viewModel = viewModel)

                    if (showExitConfirmationDialog) {
                        AlertDialog(
                            onDismissRequest = { showExitConfirmationDialog = false },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.ExitToApp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            title = {
                                Text(
                                    text = "Close Application",
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge
                                )
                            },
                            text = {
                                Text(
                                    text = "Do you want to close this app?",
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showExitConfirmationDialog = false
                                        this@MainActivity.finish()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier.testTag("confirm_exit_button")
                                ) {
                                    Text("Yes")
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = { showExitConfirmationDialog = false },
                                    modifier = Modifier.testTag("cancel_exit_button")
                                ) {
                                    Text("No")
                                }
                            },
                            modifier = Modifier.testTag("exit_confirmation_dialog")
                        )
                    }

                    AnimatedVisibility(
                        visible = xpToastState != null,
                        enter = fadeIn(animationSpec = spring()) + slideInVertically(initialOffsetY = { -it / 2 }),
                        exit = fadeOut(animationSpec = spring()) + slideOutVertically(targetOffsetY = { -it / 2 }),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 90.dp, start = 16.dp, end = 16.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            if (xpToastState != null) {
                                val (amount, reason) = xpToastState!!
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    shape = RoundedCornerShape(24.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                                    modifier = Modifier.testTag("xp_toast")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val isNegative = amount < 0
                                        val isNoChanges = amount == 0 && reason == "No Changes Detected"

                                        val emoji = when {
                                            isNoChanges -> "ℹ️"
                                            isNegative -> "📉"
                                            else -> "✨"
                                        }

                                        val xpText = when {
                                            isNoChanges -> "No XP Awarded"
                                            isNegative -> "$amount XP"
                                            else -> "+$amount XP"
                                        }

                                        val xpColor = when {
                                            isNoChanges -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            isNegative -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.primary
                                        }

                                        Text(
                                            text = emoji,
                                            fontSize = 18.sp
                                        )
                                        Text(
                                            text = xpText,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
                                            color = xpColor
                                        )
                                        Text(
                                            text = "—",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
                                        )
                                        Text(
                                            text = reason,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

data class NavigationItem(
    val label: String,
    val icon: ImageVector
)
