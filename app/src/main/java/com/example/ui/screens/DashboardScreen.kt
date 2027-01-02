package com.example.ui.screens

import androidx.activity.compose.BackHandler
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SalesEntry
import com.example.data.DailyTarget
import com.example.data.Badge
import com.example.data.UserBadge
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.example.ui.AppViewModel
import com.example.ui.BusinessSuggestion
import com.example.ui.SuggestionType
import com.example.ui.GamificationState
import com.example.ui.Mission
import com.example.ui.BossChallenge
import com.example.ui.GamificationEvent
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: AppViewModel,
    onNavigateToTab: (String) -> Unit,
    onQuickAddSales: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenDailyTasks: () -> Unit,
    isCurrentTab: Boolean = true
) {
    val context = LocalContext.current
    val locations by viewModel.locations.collectAsStateWithLifecycle()
    val shops by viewModel.shops.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val suggestions by viewModel.businessInsights.collectAsStateWithLifecycle(emptyList())
    val isDynamicProfitEnabled by viewModel.isDynamicProfitEnabled.collectAsStateWithLifecycle()
    val expenses by viewModel.allExpensesList.collectAsStateWithLifecycle()
    val isExportNeeded by viewModel.isExportNeeded.collectAsStateWithLifecycle()
    val unexportedChanges by viewModel.unexportedChanges.collectAsStateWithLifecycle()
    var showExportDialog by remember { mutableStateOf(false) }

    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
    val importSummary by viewModel.importSummary.collectAsStateWithLifecycle()

    val unifiedImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importAllUnifiedFromExcel(context, uri)
        }
    }

    val thisMonthExpense = remember(expenses) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfMonth = cal.timeInMillis
        expenses.filter { it.expenseDate >= startOfMonth }.sumOf { it.amount }
    }

    val gameProgress by viewModel.gamificationState.collectAsStateWithLifecycle()
    val dailyTarget by viewModel.dailyTarget.collectAsStateWithLifecycle()
    val todayPacketsVal by viewModel.todayPackets.collectAsStateWithLifecycle()
    val todaySalesVal by viewModel.todaySales.collectAsStateWithLifecycle()
    val todayProfitVal by viewModel.todayProfit.collectAsStateWithLifecycle()
    val allBadges by viewModel.allBadges.collectAsStateWithLifecycle()
    val unlockedBadges by viewModel.unlockedBadges.collectAsStateWithLifecycle()
    var activeCelebration by remember { mutableStateOf<GamificationEvent?>(null) }
    var showReturnedPacketsDialog by remember { mutableStateOf(false) }
    var showReturnReductionDialog by remember { mutableStateOf(false) }
    var showCustomPriceDialog by remember { mutableStateOf(false) }
    var showPacketsSoldDialog by remember { mutableStateOf(false) }
    var showAmountInHandDialog by remember { mutableStateOf(false) }

    val dueReminders by viewModel.dueReminders.collectAsStateWithLifecycle()
    val inAppNotifications by viewModel.inAppNotifications.collectAsStateWithLifecycle()
    val allRemarks by viewModel.allRemarks.collectAsStateWithLifecycle()
    val allInvoices by viewModel.allInvoices.collectAsStateWithLifecycle()
    val allSalesPayments by viewModel.salesPayments.collectAsStateWithLifecycle()
    val todayTargets by viewModel.todaySalesTargets.collectAsStateWithLifecycle()
    val reminderCount = dueReminders.size + inAppNotifications.count { !it.isRead }

    val infiniteTransition = rememberInfiniteTransition(label = "bellPulse")
    val bellScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (reminderCount > 0) 1.2f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bellScale"
    )

    LaunchedEffect(Unit) {
        viewModel.gamificationEvents.collect { event ->
            if (event !is GamificationEvent.XpGain && 
                event !is GamificationEvent.CoinGain && 
                event !is GamificationEvent.ComboUpdate) {
                activeCelebration = event
            }
        }
    }

    // --- Statistics Calculations (Optimized and Cached) ---
    val stats = remember(locations, shops, products, sales, allSalesPayments) {
        val totalLocationsVal = locations.size
        val totalShopsVal = shops.size
        val totalProductsVal = products.size

        val todayCalendar = Calendar.getInstance()
        val todayFormat = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        val todayStr = todayFormat.format(todayCalendar.time)

        val todaySalesEntries = sales.filter {
            todayFormat.format(Date(it.entryDate)) == todayStr
        }

        val todaySalesCountVal = todaySalesEntries.sumOf { it.packetsSold }
        val todayRevenueVal = todaySalesEntries.sumOf { it.totalAmount }
        val todayPendingAmountVal = todaySalesEntries.sumOf { it.pendingBalanceAmount }
        val todayCollectedAmountVal = (todayRevenueVal - todayPendingAmountVal).coerceAtLeast(0.0)
        val todayProfitValCalc = todaySalesEntries.sumOf { it.totalProfit }
        val todayProfitInHandVal = todaySalesEntries.sumOf { sale ->
            if (sale.totalAmount <= 0.0) 0.0
            else sale.totalProfit * (sale.actualPaidAmount / sale.totalAmount).coerceIn(0.0, 1.0)
        }

        // Exact same "Amount Received Today" calculation as Sales Screen (when date filter = Today):
        // Combines today's paid sales + old pending/partial balances collected today.
        val salesBySession = sales.filter { !it.sessionId.isNullOrEmpty() }.groupBy { it.sessionId!! }
        val sessionsWithPayments = allSalesPayments.map { it.sessionId }.toSet()
        val todayPaymentItems = mutableListOf<TodayReceivedPaymentItem>()

        for (pmt in allSalesPayments) {
            if (pmt.amount <= 0.0) continue
            if (todayFormat.format(Date(pmt.paymentDate)) != todayStr) continue

            val sessionSales = salesBySession[pmt.sessionId] ?: continue
            val sessionTotal = sessionSales.sumOf { it.totalAmount }
            val sessionProdCost = sessionSales.sumOf { s ->
                if (s.productionCostUsed != null) s.productionCostUsed * s.packetsSold
                else (s.totalAmount - s.totalProfit).coerceAtLeast(0.0)
            }
            val sessionProfit = sessionTotal - sessionProdCost
            val profitRatio = if (sessionTotal > 0.0) sessionProfit / sessionTotal else 0.0
            val realizedProfit = pmt.amount * profitRatio
            val realizedCost = pmt.amount - realizedProfit
            val firstSale = sessionSales.first()
            val productSummary = sessionSales.map { it.productName }.distinct().joinToString(", ")

            todayPaymentItems.add(
                TodayReceivedPaymentItem(
                    shopName = firstSale.shopName,
                    productSummary = productSummary,
                    saleDateMillis = firstSale.entryDate,
                    paymentDateMillis = pmt.paymentDate,
                    saleTotalAmount = sessionTotal,
                    receivedAmount = pmt.amount,
                    realizedProfit = realizedProfit,
                    realizedProductionCost = realizedCost
                )
            )
        }

        for (sale in sales) {
            val hasTrackedPayments = !sale.sessionId.isNullOrEmpty() && sale.sessionId in sessionsWithPayments
            if (hasTrackedPayments) continue
            val paid = sale.actualPaidAmount
            if (paid <= 0.0) continue
            val payDate = sale.paymentReceivedDate ?: (if (sale.status == "Paid") sale.entryDate else null) ?: continue
            if (todayFormat.format(Date(payDate)) != todayStr) continue

            val prodCost = if (sale.productionCostUsed != null) {
                sale.productionCostUsed * sale.packetsSold
            } else {
                (sale.totalAmount - sale.totalProfit).coerceAtLeast(0.0)
            }
            val profit = sale.totalAmount - prodCost
            val profitRatio = if (sale.totalAmount > 0.0) profit / sale.totalAmount else 0.0
            val realizedProfit = paid * profitRatio
            val realizedCost = paid - realizedProfit

            todayPaymentItems.add(
                TodayReceivedPaymentItem(
                    shopName = sale.shopName,
                    productSummary = sale.productName,
                    saleDateMillis = sale.entryDate,
                    paymentDateMillis = payDate,
                    saleTotalAmount = sale.totalAmount,
                    receivedAmount = paid,
                    realizedProfit = realizedProfit,
                    realizedProductionCost = realizedCost
                )
            )
        }

        val sortedTodayPayments = todayPaymentItems.sortedByDescending { it.paymentDateMillis }
        val todayTotalCashReceivedVal = sortedTodayPayments.sumOf { it.receivedAmount }
        val todayTotalCashProfitVal = sortedTodayPayments.sumOf { it.realizedProfit }
        val todayTotalCashProdCostVal = sortedTodayPayments.sumOf { it.realizedProductionCost }
        val todayPacketsReturnedVal = todaySalesEntries.sumOf { it.packetsReturned }
        val todayReturnReductionVal = todaySalesEntries.sumOf { it.packetsReturned * it.ratePerPacket }
        val todayCustomPriceReductionVal = todaySalesEntries.sumOf { sale ->
            if (sale.originalPacketRate != null && sale.ratePerPacket < sale.originalPacketRate) {
                (sale.originalPacketRate - sale.ratePerPacket) * maxOf(0, sale.packetsSold)
            } else {
                0.0
            }
        }

        // Monthly Profit
        val currentMonthFormat = SimpleDateFormat("yyyyMM", Locale.getDefault())
        val currentMonthStr = currentMonthFormat.format(todayCalendar.time)
        val monthlySalesEntries = sales.filter {
            currentMonthFormat.format(Date(it.entryDate)) == currentMonthStr
        }
        val monthlyProfitVal = monthlySalesEntries.sumOf { it.totalProfit }

        // Pending Collections
        val pendingCollectionsVal = sales.filter {
            it.status == "Pending" || it.status == "Partially Paid"
        }.sumOf { it.pendingBalanceAmount }

        // Product performance
        val productSalesVal = sales.groupBy { it.productName }.mapValues { (_, entries) -> entries.sumOf { it.packetsSold } }
        val topSellingProductVal = productSalesVal.maxByOrNull { it.value }?.key ?: "No Sales Yet"

        // Shop performance
        val shopSalesVal = sales.groupBy { it.shopNumber }.mapValues { (_, entries) -> entries.sumOf { it.totalProfit } }
        val bestShopNum = shopSalesVal.maxByOrNull { it.value }?.key
        val worstShopNum = shopSalesVal.minByOrNull { it.value }?.key

        val bestPerformingShopVal = shops.firstOrNull { it.shopNumber == bestShopNum }?.storeName ?: "No Sales Yet"
        val worstPerformingShopVal = if (shopSalesVal.size > 1) {
            shops.firstOrNull { it.shopNumber == worstShopNum }?.storeName ?: "No Sales Yet"
        } else {
            "N/A"
        }

        // New Profit Analytics (All-Time and Breakdowns)
        val totalProfitVal = sales.sumOf { it.totalProfit }
        val totalPacketsVal = sales.sumOf { it.packetsSold }
        val averageProfitVal = if (totalPacketsVal > 0) totalProfitVal / totalPacketsVal else 0.0

        val productProfitsVal = sales.groupBy { it.productName }
            .mapValues { (_, entries) -> entries.sumOf { it.totalProfit } }

        val shopProfitsVal = sales.groupBy { it.shopNumber }
            .mapValues { (shopNum, entries) ->
                val shopName = shops.find { it.shopNumber == shopNum }?.storeName ?: "Shop $shopNum"
                entries.sumOf { it.totalProfit }
            }

        DashboardStats(
            totalLocations = totalLocationsVal,
            totalShops = totalShopsVal,
            totalProducts = totalProductsVal,
            todaySalesCount = todaySalesCountVal,
            todayRevenue = todayRevenueVal,
            todayCollectedAmount = todayCollectedAmountVal,
            todayPendingAmount = todayPendingAmountVal,
            todayProfit = todayProfitValCalc,
            todayProfitInHand = todayProfitInHandVal,
            monthlyProfit = monthlyProfitVal,
            pendingCollections = pendingCollectionsVal,
            productSales = productSalesVal,
            topSellingProduct = topSellingProductVal,
            bestPerformingShop = bestPerformingShopVal,
            worstPerformingShop = worstPerformingShopVal,
            totalProfit = totalProfitVal,
            averageProfit = averageProfitVal,
            productProfits = productProfitsVal,
            shopProfits = shopProfitsVal,
            todayPacketsReturned = todayPacketsReturnedVal,
            todayReturnReduction = todayReturnReductionVal,
            todayCustomPriceReduction = todayCustomPriceReductionVal,
            todayReturnedEntries = todaySalesEntries.filter { it.packetsReturned > 0 },
            todayCustomPriceEntries = todaySalesEntries.filter { sale ->
                sale.originalPacketRate != null && sale.ratePerPacket < sale.originalPacketRate
            },
            todaySoldEntries = todaySalesEntries.filter { it.packetsSold > 0 },
            todayPaidEntries = todaySalesEntries.filter { it.actualPaidAmount > 0 },
            todayPendingEntries = todaySalesEntries.filter { it.pendingBalanceAmount > 0 },
            todayTotalCashReceived = todayTotalCashReceivedVal,
            todayTotalCashProfit = todayTotalCashProfitVal,
            todayTotalCashProdCost = todayTotalCashProdCostVal,
            todayReceivedPaymentItems = sortedTodayPayments
        )
    }

    val totalLocations = stats.totalLocations
    val totalShops = stats.totalShops
    val totalProducts = stats.totalProducts
    val todaySalesCount = stats.todaySalesCount
    val todayRevenue = stats.todayRevenue
    val todayCollectedAmount = stats.todayCollectedAmount
    val todayPendingAmount = stats.todayPendingAmount
    val todayPacketsReturned = stats.todayPacketsReturned
    val todayReturnReduction = stats.todayReturnReduction
    val todayCustomPriceReduction = stats.todayCustomPriceReduction
    val todayReturnedEntries = stats.todayReturnedEntries
    val todayCustomPriceEntries = stats.todayCustomPriceEntries
    val todaySoldEntries = stats.todaySoldEntries
    val todayPaidEntries = stats.todayPaidEntries
    val todayPendingEntries = stats.todayPendingEntries
    val todayProfit = stats.todayProfit
    val todayProfitInHand = stats.todayProfitInHand
    val todayTotalCashReceived = stats.todayTotalCashReceived
    val todayTotalCashProfit = stats.todayTotalCashProfit
    val todayTotalCashProdCost = stats.todayTotalCashProdCost
    val todayReceivedPaymentItems = stats.todayReceivedPaymentItems
    val monthlyProfit = stats.monthlyProfit
    val pendingCollections = stats.pendingCollections
    val productSales = stats.productSales
    val topSellingProduct = stats.topSellingProduct
    val bestPerformingShop = stats.bestPerformingShop
    val worstPerformingShop = stats.worstPerformingShop
    val totalProfit = stats.totalProfit
    val averageProfit = stats.averageProfit
    val productProfits = stats.productProfits
    val shopProfits = stats.shopProfits

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(isCurrentTab) {
        drawerState.snapTo(DrawerValue.Closed)
    }

    BackHandler(enabled = drawerState.isOpen) {
        coroutineScope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerContentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.width(310.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable {
                            coroutineScope.launch { drawerState.close() }
                        }
                        .padding(horizontal = 16.dp, vertical = 20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storefront,
                                    contentDescription = "Close Menu",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "SnackRoute Pro",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Navigation Menu",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                coroutineScope.launch { drawerState.close() }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Menu",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                NavigationDrawerItem(
                    label = { Text("Sales Calendar", fontWeight = FontWeight.Medium) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Sales Calendar",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        onNavigateToTab("SalesCalendar")
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag("drawer_item_sales_calendar")
                )

                NavigationDrawerItem(
                    label = { Text("Weekly Timetable", fontWeight = FontWeight.Medium) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "Weekly Timetable",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        onOpenTimetable()
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag("drawer_item_timetable")
                )

                NavigationDrawerItem(
                    label = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Remarks", fontWeight = FontWeight.Medium)
                            if (allRemarks.isNotEmpty()) {
                                Badge(
                                    containerColor = Color(0xFFFF9800),
                                    contentColor = Color.White
                                ) {
                                    Text(allRemarks.size.toString())
                                }
                            }
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Comment,
                            contentDescription = "Remarks",
                            tint = Color(0xFFFF9800)
                        )
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        onNavigateToTab("Remarks")
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag("drawer_item_remarks")
                )

                NavigationDrawerItem(
                    label = { Text("Checklist", fontWeight = FontWeight.Medium) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.PlaylistAddCheck,
                            contentDescription = "Checklist",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        onOpenDailyTasks()
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag("drawer_item_checklist")
                )

                val exportSummaryText = remember(unexportedChanges, isExportNeeded) {
                    viewModel.getConciseExportSummary(unexportedChanges)
                }

                NavigationDrawerItem(
                    label = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Export",
                                    fontWeight = if (isExportNeeded) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isExportNeeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                                if (isExportNeeded) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            text = "Export needed",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            if (isExportNeeded) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = exportSummaryText,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (isExportNeeded) {
                                    val count = unexportedChanges.sumOf { it.count }
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ) {
                                        Text(
                                            if (count > 0) (if (count > 99) "99+" else "$count") else "!",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = "Export",
                                tint = if (isExportNeeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        showExportDialog = true
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag("drawer_item_export")
                )

                NavigationDrawerItem(
                    label = { Text("Import", fontWeight = FontWeight.Medium) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = "Import",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        unifiedImportLauncher.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.ms-excel", "*/*"))
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag("drawer_item_import")
                )

                NavigationDrawerItem(
                    label = { Text("AI Assistant", fontWeight = FontWeight.Medium) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = "AI Assistant",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        onOpenChat()
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag("drawer_item_ai_chat")
                )
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
            topBar = {
                LargeTopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "SnackRoute Pro",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Smart Store & Sales Management",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    if (drawerState.isOpen) drawerState.close() else drawerState.open()
                                }
                            },
                            modifier = Modifier.testTag("hamburger_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Navigation Menu",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { onNavigateToTab("MonthlyDistributionTimeline") },
                            modifier = Modifier.testTag("monthly_distribution_timeline_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = "Monthly Distribution Timeline",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        IconButton(
                            onClick = { onNavigateToTab("SalesCalendar") },
                            modifier = Modifier.testTag("sales_calendar_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Sales Calendar",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        IconButton(
                            onClick = { onNavigateToTab("SalesPlanning") },
                            modifier = Modifier.testTag("notification_bell_button")
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Sales Planning Reminders",
                                    tint = if (reminderCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .graphicsLayer(
                                            scaleX = bellScale,
                                            scaleY = bellScale
                                        )
                                )
                                if (reminderCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .background(Color.Red, shape = CircleShape)
                                            .align(Alignment.TopEnd)
                                            .offset(x = 4.dp, y = (-4).dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = reminderCount.toString(),
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.largeTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onQuickAddSales,
                icon = { Icon(Icons.Default.Add, "Quick Add Sales") },
                text = { Text("Log Sales") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("quick_add_sales_fab")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            // --- Gamification HUD Header ---
            item {
                GameHudCard(
                    state = gameProgress,
                    onClick = { onNavigateToTab("Levels") }
                )
            }

            // --- Combo Alert ---
            if (gameProgress.sessionCombo > 1) {
                item {
                    val comboBonus = when {
                        gameProgress.sessionCombo >= 10 -> 100
                        gameProgress.sessionCombo >= 5 -> 50
                        gameProgress.sessionCombo >= 3 -> 20
                        else -> 10
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToTab("Sales") },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFFF5722)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "🔥", fontSize = 28.sp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "${gameProgress.sessionCombo}X Sales Combo Active!",
                                        fontWeight = FontWeight.Black,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Log another sale within 10 minutes for massive XP multipliers!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                            }
                            Text(
                                text = "+$comboBonus XP!",
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // --- Missions Arena (Daily run & Boss fights) ---
            item {
                MissionsArenaWidget(state = gameProgress)
            }


            item {
                BadgeSection(allBadges = allBadges, unlockedBadges = unlockedBadges)
            }

            // --- AI Suggestions Section ---
            if (suggestions.isNotEmpty()) {
                item {
                    Text(
                        text = "AI Business Insights",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(suggestions, key = { it.title + it.message }) { suggestion ->
                            SuggestionCard(suggestion = suggestion)
                        }
                    }
                }
            }

            // --- Bento Grid Dashboard Section ---
            item {
                Text(
                    text = "Performance Overview",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Row 1: Today's Sales Card (Full Width Bento Card)
                    BentoSalesCard(
                        salesCount = todaySalesCount,
                        revenue = todayRevenue,
                        collectedAmount = todayCollectedAmount,
                        totalCashToday = todayTotalCashReceived,
                        pendingAmount = todayPendingAmount,
                        packetsReturned = todayPacketsReturned,
                        returnReduction = todayReturnReduction,
                        customPriceReduction = todayCustomPriceReduction,
                        todayTargets = todayTargets,
                        onClick = {
                            onNavigateToTab("TodaySalesTarget")
                        },
                        onPacketsReturnedClick = {
                            showReturnedPacketsDialog = true
                        },
                        onReturnReductionClick = {
                            showReturnReductionDialog = true
                        },
                        onCustomPriceReductionClick = {
                            showCustomPriceDialog = true
                        },
                        onPacketsSoldClick = {
                            showPacketsSoldDialog = true
                        },
                        onCollectedAmountClick = {
                            showAmountInHandDialog = true
                        }
                    )

                    // Row 2: Today's Profit & Pending Collections (2 Columns)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BentoProfitCard(
                            profit = todayProfit,
                            profitInHand = todayProfitInHand,
                            totalCashProfit = todayTotalCashProfit,
                            onClick = {
                                viewModel.setSalesDateFilterToToday()
                                onNavigateToTab("Sales")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        BentoPendingCard(
                            pending = pendingCollections,
                            shopCount = totalShops,
                            onClick = {
                                viewModel.setPendingSalesFilter()
                                onNavigateToTab("Sales")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }

                    // Row 3: Best Seller & Quick Stats Column (2 Columns)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BentoBestSellerCard(
                            topProduct = topSellingProduct,
                            unitsSold = productSales[topSellingProduct] ?: 0,
                            modifier = Modifier.weight(1f)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BentoMiniStatCard(
                                label = "Locations",
                                value = totalLocations.toString(),
                                icon = Icons.Default.Map,
                                iconColor = MaterialTheme.colorScheme.primary,
                                iconBgColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                onClick = { onNavigateToTab("Locations") }
                            )
                            BentoMiniStatCard(
                                label = "Shops",
                                value = totalShops.toString(),
                                icon = Icons.Default.Storefront,
                                iconColor = MaterialTheme.colorScheme.secondary,
                                iconBgColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
                                onClick = { onNavigateToTab("Shops") }
                            )

                        }
                    }
                }
            }

            // --- Business Expenses Shortcut Card ---
            item {
                BentoExpensesCard(
                    thisMonthExpense = thisMonthExpense,
                    onClick = { onNavigateToTab("BusinessExpenses") }
                )
            }

            // --- Payment Invoices Shortcut Card ---
            item {
                BentoInvoicesCard(
                    invoicesCount = allInvoices.size,
                    pendingBalance = allInvoices.filter { it.status != "PAID" }.sumOf { it.balanceAmount },
                    onClick = { onNavigateToTab("PaymentInvoices") }
                )
            }

            // --- Store Observations & Remarks Section ---
            item {
                BentoRemarksCard(
                    remarksCount = allRemarks.size,
                    onClick = { onNavigateToTab("Remarks") }
                )
            }

            // --- Profit Engine Analytics Section ---
            item {
                ProfitEngineAnalyticsCard(
                    isDynamicProfitEnabled = isDynamicProfitEnabled,
                    totalProfit = totalProfit,
                    averageProfit = averageProfit,
                    productProfits = productProfits,
                    shopProfits = shopProfits,
                    onToggleDynamic = { enabled ->
                        viewModel.setDynamicProfitEnabled(enabled)
                        viewModel.recalculateHistoricalSales("", true)
                    }
                )
            }

            // --- Leaders & Stats Summary Card (Bento Style) ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Leaderboard Highlights",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            
                            // Remaining Master counter: Products
                            AssistChip(
                                onClick = { onNavigateToTab("Products") },
                                label = { Text("$totalProducts Products") },
                                leadingIcon = { Icon(Icons.Default.Category, null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                        
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        
                        LeaderRow(label = "Top Selling Product", value = topSellingProduct, icon = Icons.Default.Star, color = Color(0xFFFFD700))
                        LeaderRow(label = "Best Performing Shop", value = bestPerformingShop, icon = Icons.Default.ThumbUp, color = Color(0xFF4CAF50))
                        LeaderRow(label = "Lowest Performing Shop", value = worstPerformingShop, icon = Icons.Default.TrendingDown, color = Color(0xFFF44336))
                    }
                }
            }

            // --- Top Rated Shops Card ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("top_rated_shops_dashboard_card"),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stars,
                                    contentDescription = null,
                                    tint = Color(0xFFFFD700),
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = "Top Rated Shops",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            
                            AssistChip(
                                onClick = { onNavigateToTab("Shops") },
                                label = { Text("View All") },
                                leadingIcon = { Icon(Icons.Default.ArrowForward, null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                        
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        
                        val topShops = shops.sortedByDescending { it.rating }.take(10)
                        if (topShops.isEmpty()) {
                            Text(
                                text = "Add stores and log sales to see automatic performance ratings.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                topShops.forEachIndexed { index, shop ->
                                    val locName = locations.firstOrNull { it.locationNumber == shop.locationNumber }?.locationName ?: shop.locationNumber
                                    val salesForShop = sales.filter { it.shopNumber == shop.shopNumber }
                                    val analytics = com.example.utils.RatingCalculator.calculateAnalytics(salesForShop)
                                    
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onNavigateToTab("Shops") }
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            // Rank Badge
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .background(
                                                        color = when (index) {
                                                            0 -> Color(0xFFFFD700)
                                                            1 -> Color(0xFFC0C0C0)
                                                            2 -> Color(0xFFCD7F32)
                                                            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                                        },
                                                        shape = CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${index + 1}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (index < 3) Color.Black else MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                            
                                            Column {
                                                Text(
                                                    text = shop.storeName,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "$locName • ${analytics.ratingDescription}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = Color(0xFFFFD700),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "${"%.1f".format(shop.rating)}",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // --- Recent Sales ---
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Sales Entries",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = { onNavigateToTab("Sales") }) {
                        Text("View All")
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                if (sales.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No recent sales entries logged",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sales.take(5).forEach { sale ->
                            RecentSaleRow(sale = sale)
                        }
                    }
                }
            }
        }
        } // Close Scaffold lambda block

        if (activeCelebration != null) {
            CelebrationOverlay(
                event = activeCelebration!!,
                onDismiss = { activeCelebration = null }
            )
        }

        if (isImporting) {
            AlertDialog(
                onDismissRequest = {},
                confirmButton = {},
                title = { Text("Restoring Unified Backup...", fontWeight = FontWeight.Bold) },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(8.dp)
                    ) {
                        CircularProgressIndicator()
                        Text("Reading all-in-one backup spreadsheet and updating database states...")
                    }
                }
            )
        }

        if (showExportDialog) {
            ExportChangesDialog(
                viewModel = viewModel,
                onDismiss = { showExportDialog = false },
                onExportConfirmed = {
                    viewModel.exportAllUnifiedToExcel(context)
                },
                onNavigateToCategory = { category ->
                    showExportDialog = false
                    when (category) {
                        "Sales" -> onNavigateToTab("Sales")
                        "Locations" -> onNavigateToTab("Locations")
                        "Shops" -> onNavigateToTab("Shops")
                        "Products" -> onNavigateToTab("Products")
                        "Expenses" -> onNavigateToTab("BusinessExpenses")
                        "Daily Tasks", "Tasks" -> onOpenDailyTasks()
                        "Shop Remarks", "Remarks" -> onNavigateToTab("Remarks")
                        "Cost Engine", "Dynamic Cost" -> onNavigateToTab("CostEngine")
                        "Weekly Timetable", "Timetable" -> onOpenTimetable()
                        "Sales Targets", "Targets" -> onNavigateToTab("TodaySalesTarget")
                        else -> onNavigateToTab("Sales")
                    }
                }
            )
        }

        if (showReturnedPacketsDialog) {
            AlertDialog(
                onDismissRequest = { showReturnedPacketsDialog = false },
                title = {
                    Text("Packets Returned Breakdown", fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 400.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Total Packets Returned: $todayPacketsReturned (TTL Reduction: ₹${"%,.2f".format(todayReturnReduction)})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        HorizontalDivider()
                        if (todayReturnedEntries.isEmpty()) {
                            Text(
                                text = "No packets returned today.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            todayReturnedEntries.forEach { entry ->
                                val shopName = shops.firstOrNull { it.shopNumber == entry.shopNumber }?.storeName ?: "Shop ${entry.shopNumber}"
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = shopName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "₹${"%,.2f".format(entry.packetsReturned * entry.ratePerPacket)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        Text(
                                            text = "Category / Product: ${entry.productName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Rupees Packet (Rate): ₹${"%,.2f".format(entry.ratePerPacket)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Returned: ${entry.packetsReturned} packets",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showReturnedPacketsDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }

        if (showReturnReductionDialog) {
            AlertDialog(
                onDismissRequest = { showReturnReductionDialog = false },
                title = {
                    Text("Reduction by Returns Calculation", fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 400.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Total Return Reduction Amount: ₹${"%,.2f".format(todayReturnReduction)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        HorizontalDivider()
                        if (todayReturnedEntries.isEmpty()) {
                            Text(
                                text = "No return reduction recorded for today.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            todayReturnedEntries.forEach { entry ->
                                val category = products.firstOrNull { it.productName == entry.productName }?.productCategory ?: "General"
                                val shopName = shops.firstOrNull { it.shopNumber == entry.shopNumber }?.storeName ?: "Shop ${entry.shopNumber}"
                                val reductionAmount = entry.packetsReturned * entry.ratePerPacket
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = shopName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "Category: $category",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "Snack / Product: ${entry.productName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Rupee Rate: ₹${"%,.2f".format(entry.ratePerPacket)}/pkt",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Returned: ${entry.packetsReturned} pkts",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                        Text(
                                            text = "Calculation: ${entry.packetsReturned} packets × ₹${"%,.2f".format(entry.ratePerPacket)} = ₹${"%,.2f".format(reductionAmount)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showReturnReductionDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }

        if (showCustomPriceDialog) {
            AlertDialog(
                onDismissRequest = { showCustomPriceDialog = false },
                title = {
                    Text("Custom Price Reduction Shops", fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 400.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Total Custom Price Reduction: ₹${"%,.2f".format(todayCustomPriceReduction)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Tap any shop below to view it in Shop Master with today's date search.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider()
                        if (todayCustomPriceEntries.isEmpty()) {
                            Text(
                                text = "No custom price items recorded for today.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            todayCustomPriceEntries.forEach { entry ->
                                val shopName = shops.firstOrNull { it.shopNumber == entry.shopNumber }?.storeName ?: "Shop ${entry.shopNumber}"
                                val category = products.firstOrNull { it.productName == entry.productName }?.productCategory ?: "General"
                                val originalRate = entry.originalPacketRate ?: entry.ratePerPacket
                                val reductionPerUnit = originalRate - entry.ratePerPacket
                                val totalReduction = reductionPerUnit * entry.packetsSold
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.setPrefilledShopSearchQuery(shopName)
                                            onNavigateToTab("Shops")
                                            showCustomPriceDialog = false
                                        },
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = shopName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "Category: $category",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "Product / Snack: ${entry.productName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Original: ₹${"%,.2f".format(originalRate)} → Custom: ₹${"%,.2f".format(entry.ratePerPacket)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Qty: ${entry.packetsSold} pkts",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Reduction: ₹${"%,.2f".format(totalReduction)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                            Text(
                                                text = "View in Shop Master ➔",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showCustomPriceDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }

        if (showPacketsSoldDialog) {
            var breakdownViewMode by remember { mutableStateOf(0) } // 0 = Grouped by Price (Default), 1 = By Shop
            val groupedBreakdown = remember(todaySoldEntries, products) {
                val groupedByCategory = todaySoldEntries.groupBy { entry ->
                    products.firstOrNull { it.productName.equals(entry.productName, ignoreCase = true) }?.productCategory ?: "Popcorn"
                }
                groupedByCategory.map { (category, entriesInCat) ->
                    val groupedByVariety = entriesInCat.groupBy { it.productName }
                    val varieties = groupedByVariety.map { (variety, entriesInVar) ->
                        val groupedByPrice = entriesInVar.groupBy { it.ratePerPacket }
                        val prices = groupedByPrice.map { (price, entriesInPrice) ->
                            val totalQty = entriesInPrice.sumOf { it.packetsSold }
                            val totalAmt = entriesInPrice.sumOf { it.totalAmount }
                            Triple(price, totalQty, totalAmt)
                        }.sortedBy { it.first }
                        Pair(variety, prices)
                    }.sortedBy { it.first }
                    Pair(category, varieties)
                }.sortedBy { it.first }
            }

            AlertDialog(
                onDismissRequest = { showPacketsSoldDialog = false },
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Packets Sold Breakdown", fontWeight = FontWeight.Bold)
                        Text(
                            text = "Total Packets Sold Today: $todaySalesCount",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 440.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Toggle between Grouped Summary & By Shop
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SegmentedButton(
                                selected = breakdownViewMode == 0,
                                onClick = { breakdownViewMode = 0 },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                            ) {
                                Text("By Item & Price", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            SegmentedButton(
                                selected = breakdownViewMode == 1,
                                onClick = { breakdownViewMode = 1 },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                            ) {
                                Text("By Shop (${todaySoldEntries.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        HorizontalDivider()

                        if (todaySoldEntries.isEmpty()) {
                            Text(
                                text = "No packets sold today.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (breakdownViewMode == 0) {
                            // Grouped by Category -> Item (Snack) -> Price -> Quantity
                            groupedBreakdown.forEach { (categoryName, varieties) ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Category: $categoryName",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )

                                        varieties.forEach { (varietyName, priceGroups) ->
                                            Column(
                                                modifier = Modifier.padding(start = 4.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "• $varietyName",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )

                                                priceGroups.forEach { (price, totalQty, totalAmt) ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(start = 12.dp)
                                                            .padding(vertical = 2.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "  - ₹${"%,.2f".format(price)} → $totalQty Packets Sold",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Text(
                                                            text = "₹${"%,.2f".format(totalAmt)}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.secondary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // By Shop List
                            todaySoldEntries.forEach { entry ->
                                val category = products.firstOrNull { it.productName.equals(entry.productName, ignoreCase = true) }?.productCategory ?: "Popcorn"
                                val shopName = shops.firstOrNull { it.shopNumber == entry.shopNumber }?.storeName ?: "Shop ${entry.shopNumber}"
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = shopName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "Category: $category",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "Item (Snack): ${entry.productName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Price / Packet: ₹${"%,.2f".format(entry.ratePerPacket)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Qty: ${entry.packetsSold} pkts",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Total Amount: ₹${"%,.2f".format(entry.totalAmount)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showPacketsSoldDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }

        if (showAmountInHandDialog) {
            val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
            val dayKeyFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
            val profitSharePct = if (todayTotalCashReceived > 0.0) {
                (todayTotalCashProfit / todayTotalCashReceived) * 100.0
            } else 0.0
            val costSharePct = if (todayTotalCashReceived > 0.0) {
                (todayTotalCashProdCost / todayTotalCashReceived) * 100.0
            } else 0.0
            val profitWeight = if (todayTotalCashReceived > 0.0) {
                (todayTotalCashProfit / todayTotalCashReceived).toFloat().coerceIn(0f, 1f)
            } else 0f
            val costWeight = if (todayTotalCashReceived > 0.0) {
                (1f - profitWeight).coerceIn(0f, 1f)
            } else 0f

            AlertDialog(
                onDismissRequest = { showAmountInHandDialog = false },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            tint = Color(0xFF4CAF50)
                        )
                        Text("Amount in Hand & Received", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Section 1: Today's Sales Cash Summary (existing breakdown)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Today's Sales Cash",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Today's Total Sales:", style = MaterialTheme.typography.bodySmall)
                                    Text("₹${"%,.2f".format(todayRevenue)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Today's Pending Amount:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                    Text("-₹${"%,.2f".format(todayPendingAmount)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Amount in Hand (Today's Sales):", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "₹${"%,.2f".format(todayCollectedAmount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        // Section 2: Total Cash Today (All Sources: Today's Paid + Old Pending + Partial)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF4CAF50).copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Total Cash Today (All Received)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "₹${"%,.2f".format(todayTotalCashReceived)}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF4CAF50)
                                )
                                val oldCollectedToday = remember(todayReceivedPaymentItems) {
                                    val fmt = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
                                    val todayKey = fmt.format(Date())
                                    todayReceivedPaymentItems
                                        .filter { fmt.format(Date(it.saleDateMillis)) != todayKey }
                                        .sumOf { it.receivedAmount }
                                }
                                if (oldCollectedToday > 0.01) {
                                    Text(
                                        text = "Includes ₹${"%,.2f".format(oldCollectedToday)} from previous pending/partial sales",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Proportional Profit vs Production Cost Split
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFE8F5E9),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Profit",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF2E7D32)
                                    )
                                    Text(
                                        text = "₹${"%,.2f".format(todayTotalCashProfit)}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1B5E20)
                                    )
                                    Text(
                                        text = "${"%.1f".format(profitSharePct)}%",
                                        fontSize = 10.sp,
                                        color = Color(0xFF2E7D32).copy(alpha = 0.85f)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFFF3E0),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Production Cost",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFE65100)
                                    )
                                    Text(
                                        text = "₹${"%,.2f".format(todayTotalCashProdCost)}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFBF360C)
                                    )
                                    Text(
                                        text = "${"%.1f".format(costSharePct)}%",
                                        fontSize = 10.sp,
                                        color = Color(0xFFE65100).copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }

                        if (todayTotalCashReceived > 0.0) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                            ) {
                                if (profitWeight > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .weight(profitWeight)
                                            .fillMaxHeight()
                                            .background(
                                                Color(0xFF4CAF50),
                                                RoundedCornerShape(
                                                    topStart = 4.dp,
                                                    bottomStart = 4.dp,
                                                    topEnd = if (costWeight <= 0f) 4.dp else 0.dp,
                                                    bottomEnd = if (costWeight <= 0f) 4.dp else 0.dp
                                                )
                                            )
                                    )
                                }
                                if (costWeight > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .weight(costWeight)
                                            .fillMaxHeight()
                                            .background(
                                                Color(0xFFFB8C00),
                                                RoundedCornerShape(
                                                    topStart = if (profitWeight <= 0f) 4.dp else 0.dp,
                                                    bottomStart = if (profitWeight <= 0f) 4.dp else 0.dp,
                                                    topEnd = 4.dp,
                                                    bottomEnd = 4.dp
                                                )
                                            )
                                    )
                                }
                            }
                        }

                        // Today's Payment Details list (matching Sales Screen Amount Received Breakdown)
                        if (todayReceivedPaymentItems.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Text(
                                text = "Today's Received Payments (${todayReceivedPaymentItems.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            todayReceivedPaymentItems.forEach { item ->
                                val sameDay = dayKeyFmt.format(Date(item.saleDateMillis)) == dayKeyFmt.format(Date(item.paymentDateMillis))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = item.shopName,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "₹${"%,.2f".format(item.receivedAmount)}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF4CAF50)
                                            )
                                        }
                                        Text(
                                            text = if (sameDay) {
                                                "${item.productSummary} • Today's Sale"
                                            } else {
                                                "${item.productSummary} • Sale ${dateFmt.format(Date(item.saleDateMillis))} → Paid Today"
                                            },
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Profit: ₹${"%,.2f".format(item.realizedProfit)}",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF4CAF50)
                                            )
                                            Text(
                                                text = "Cost: ₹${"%,.2f".format(item.realizedProductionCost)}",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFFFB8C00)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Section 3: Today's Pending Balances (existing list)
                        if (todayPendingEntries.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Text(
                                text = "Today's Pending Balances (${todayPendingEntries.size}):",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            todayPendingEntries.forEach { entry ->
                                val shopName = shops.firstOrNull { it.shopNumber == entry.shopNumber }?.storeName ?: "Shop ${entry.shopNumber}"
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f, fill = false)) {
                                            Text(shopName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                            Text(entry.productName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Pending: ₹${"%,.2f".format(entry.pendingBalanceAmount)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                                            Text("Total: ₹${"%,.2f".format(entry.totalAmount)}", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        } else if (todaySalesCount > 0) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                            ) {
                                Text(
                                    text = "All sales today have been fully collected! No pending balances.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showAmountInHandDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }

        if (importSummary != null && importSummary!!.type == com.example.utils.Exporter.ImportType.UNIFIED_BACKUP) {
            val summary = importSummary!!
            AlertDialog(
                onDismissRequest = { viewModel.clearImportSummary() },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (summary.failedRowsCount > 0) Icons.Default.Warning else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (summary.failedRowsCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Text("Restore Summary", fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    ) {
                        Text("The all-in-one spreadsheet restore has completed successfully:")
                        
                        HorizontalDivider()
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Rows Scanned:", fontWeight = FontWeight.Medium)
                            Text("${summary.totalRows}")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Successfully Imported:", fontWeight = FontWeight.Medium)
                            Text("${summary.successfullyImported}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Skipped/Failed Rows:", fontWeight = FontWeight.Medium)
                            Text("${summary.skippedRows}", color = if (summary.skippedRows > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                        
                        HorizontalDivider()
                        
                        Text("Module Breakdown:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        
                        Text(
                            text = summary.remarks ?: "No details provided.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { viewModel.clearImportSummary() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Dismiss")
                    }
                }
            )
        }
    }
}
}

@Composable
fun SuggestionCard(suggestion: BusinessSuggestion) {
    val containerColor = when (suggestion.type) {
        SuggestionType.SUCCESS -> Color(0xFFE8F5E9)
        SuggestionType.WARNING -> Color(0xFFFFF3E0)
        SuggestionType.INFO -> Color(0xFFE3F2FD)
    }
    val contentColor = when (suggestion.type) {
        SuggestionType.SUCCESS -> Color(0xFF2E7D32)
        SuggestionType.WARNING -> Color(0xFFE65100)
        SuggestionType.INFO -> Color(0xFF0D47A1)
    }
    val icon = when (suggestion.type) {
        SuggestionType.SUCCESS -> Icons.Default.Lightbulb
        SuggestionType.WARNING -> Icons.Default.Warning
        SuggestionType.INFO -> Icons.Default.Info
    }

    Card(
        modifier = Modifier
            .width(280.dp)
            .height(115.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier
                    .size(24.dp)
                    .align(Alignment.Top)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = suggestion.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = suggestion.message,
                    fontSize = 12.sp,
                    color = contentColor.copy(alpha = 0.9f),
                    maxLines = 3,
                    lineHeight = 16.sp,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    subValue: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.height(110.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor, contentColor = contentColor)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(text = title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = contentColor.copy(alpha = 0.75f))
                Text(text = value, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(text = subValue, fontSize = 11.sp, color = contentColor.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.15f),
                modifier = Modifier
                    .size(28.dp)
                    .align(Alignment.BottomEnd)
            )
        }
    }
}

@Composable
fun MasterCounterItem(
    label: String,
    count: Int,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = count.toString(),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
    }
}

@Composable
fun LeaderRow(
    label: String,
    value: String,
    icon: ImageVector,
    color: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = value,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
fun RecentSaleRow(sale: SalesEntry) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sale.shopName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${sale.packetsSold} packets of ${sale.productName}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "₹${"%.2f".format(sale.totalAmount)}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                val badgeColor = when (sale.status) {
                    "Paid" -> Color(0xFFE8F5E9)
                    "Partially Paid" -> Color(0xFFFFF3E0)
                    else -> Color(0xFFFFEBEE)
                }
                val textColor = when (sale.status) {
                    "Paid" -> Color(0xFF2E7D32)
                    "Partially Paid" -> Color(0xFFE65100)
                    else -> Color(0xFFC62828)
                }
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .background(badgeColor, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = sale.status,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }
            }
        }
    }
}

@Composable
fun BentoSalesCard(
    salesCount: Int,
    revenue: Double,
    collectedAmount: Double = revenue,
    totalCashToday: Double = collectedAmount,
    pendingAmount: Double = 0.0,
    packetsReturned: Int,
    returnReduction: Double,
    customPriceReduction: Double,
    todayTargets: List<com.example.data.SalesTargetItem>,
    onClick: () -> Unit,
    onPacketsReturnedClick: () -> Unit = {},
    onReturnReductionClick: () -> Unit = {},
    onCustomPriceReductionClick: () -> Unit = {},
    onPacketsSoldClick: () -> Unit = {},
    onCollectedAmountClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val targetPackets = todayTargets.sumOf { it.targetPackets }
    val targetAmount = todayTargets.sumOf { it.targetAmount }
    val hasTarget = todayTargets.isNotEmpty()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("dashboard_bento_sales_card"),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = "TODAY'S SALES",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "₹${"%,.2f".format(revenue)}",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.22f))
                            .clickable(onClick = onCollectedAmountClick)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("dashboard_amount_in_hand_badge")
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "AMOUNT IN HAND",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "₹${"%,.2f".format(collectedAmount)}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            if (pendingAmount > 0.0) {
                                Text(
                                    text = "Pending: -₹${"%,.2f".format(pendingAmount)}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .width(105.dp)
                                    .padding(vertical = 4.dp)
                            )
                            Text(
                                text = "TOTAL CASH TODAY",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Text(
                                text = "₹${"%,.2f".format(totalCashToday)}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.testTag("dashboard_total_cash_today_value")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.2f))
                            .clickable(onClick = onPacketsSoldClick)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Column {
                            Text(text = "Packets Sold", fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))
                            Text(text = "$salesCount", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.2f))
                            .clickable(onClick = onPacketsReturnedClick)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Column {
                            Text(text = "Packets Returned", fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))
                            Text(text = "$packetsReturned", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.15f))
                            .clickable(onClick = onReturnReductionClick)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Column {
                            Text(text = "Reduced by Returns", fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))
                            Text(text = "₹${"%,.2f".format(returnReduction)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.15f))
                            .clickable(onClick = onCustomPriceReductionClick)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Column {
                            Text(text = "Reduced by Custom Price", fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))
                            Text(text = "₹${"%,.2f".format(customPriceReduction)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 2.dp))

                if (hasTarget) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Today's Target",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "$targetPackets Packets • ₹${"%,.2f".format(targetAmount)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.testTag("dashboard_target_summary")
                            )
                        }

                        val adjustedTargetAmount = targetAmount - customPriceReduction
                        val effectiveRevenue = revenue + returnReduction
                        val effectiveSoldPackets = salesCount + packetsReturned

                        val amountDiff = Math.abs(effectiveRevenue - adjustedTargetAmount)
                        val packetDiff = Math.abs(effectiveSoldPackets - targetPackets)
                        val isExceeded = effectiveRevenue >= adjustedTargetAmount
                        val diffText = if (isExceeded) {
                            if (effectiveSoldPackets >= targetPackets) {
                                "Exceeded Target: $packetDiff Packets • ₹${"%,.2f".format(amountDiff)}"
                            } else {
                                "Exceeded Target: ₹${"%,.2f".format(amountDiff)}"
                            }
                        } else {
                            if (targetPackets > effectiveSoldPackets) {
                                "Remaining: $packetDiff Packets • ₹${"%,.2f".format(amountDiff)}"
                            } else {
                                "Remaining: ₹${"%,.2f".format(amountDiff)}"
                            }
                        }

                        Box(
                            modifier = Modifier
                                .background(
                                    if (isExceeded) Color(0xFF2E7D32) else Color(0xFFE65100),
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = diffText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.testTag("dashboard_target_live_progress")
                            )
                        }
                    }
                } else {
                    Text(
                        text = "No sales target has been set for today.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.testTag("empty_sales_target_banner")
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.TrendingUp,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.15f),
                modifier = Modifier
                    .size(80.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 10.dp, y = 10.dp)
            )
        }
    }
}


@Composable
fun BentoProfitCard(
    profit: Double,
    profitInHand: Double,
    totalCashProfit: Double = profitInHand,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val profitGreen = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        Color(0xFF66BB6A)
    } else {
        Color(0xFF2E7D32)
    }
    Card(
        modifier = if (onClick != null) modifier.heightIn(min = 168.dp).clickable(onClick = onClick) else modifier.heightIn(min = 168.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CurrencyRupee,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                modifier = Modifier
                    .size(64.dp)
                    .align(Alignment.BottomEnd)
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "TODAY'S PROFIT",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    lineHeight = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "₹${"%,.2f".format(profit)}",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 24.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Profit In Hand: ₹${"%,.2f".format(profitInHand)}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 14.sp,
                    color = profitGreen
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                Text(
                    text = "TOTAL CASH PROFIT",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    lineHeight = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "₹${"%,.2f".format(totalCashProfit)}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 19.sp,
                    color = profitGreen,
                    modifier = Modifier.testTag("dashboard_total_cash_profit_value")
                )
            }
        }
    }
}

@Composable
fun BentoPendingCard(
    pending: Double,
    shopCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .heightIn(min = 168.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = Color.White
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "PENDING",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "₹${"%,.2f".format(pending)}",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Collection Pipeline",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
            Icon(
                imageVector = Icons.Default.PendingActions,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.1f),
                modifier = Modifier
                    .size(64.dp)
                    .align(Alignment.BottomEnd)
            )
        }
    }
}

@Composable
fun BentoBestSellerCard(
    topProduct: String,
    unitsSold: Int,
    modifier: Modifier = Modifier
) {
    val bentoOrange = Color(0xFFFF6D00)
    Card(
        modifier = modifier.height(170.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "BEST SELLER",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = topProduct,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(0.8f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (unitsSold > 0) "$unitsSold units sold" else "No sales logged",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
            
            // Decorative sparkline bar chart using Canvas!
            Canvas(
                modifier = Modifier
                    .size(width = 56.dp, height = 36.dp)
                    .align(Alignment.BottomEnd)
            ) {
                val bars = listOf(0.3f, 0.6f, 0.4f, 1.0f, 0.8f)
                val barWidth = 6.dp.toPx()
                val spacing = 4.dp.toPx()
                bars.forEachIndexed { idx, heightFrac ->
                    drawRoundRect(
                        color = bentoOrange,
                        topLeft = Offset(idx * (barWidth + spacing), size.height * (1f - heightFrac)),
                        size = Size(barWidth, size.height * heightFrac),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
fun BentoMiniStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    iconColor: Color,
    iconBgColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(79.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(iconBgColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = value,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun GameHudCard(state: GamificationState, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("game_hud_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "LVL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                            Text(
                                text = state.level.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = state.rank,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFFD700).copy(alpha = 0.15f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFFD700))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "🪙", fontSize = 14.sp)
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = state.coins.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFFFC107)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFF5722).copy(alpha = 0.15f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF5722))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "🔥", fontSize = 14.sp)
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "${state.streak}D",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFFF5722)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "XP Progress",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                )
                Text(
                    text = "${state.xp} / ${state.xpNeededForNextLevel} XP",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { state.xpProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f)
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f))
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tap to enter Levels Arena 🏆",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun MissionsArenaWidget(state: GamificationState) {
    var selectedTab by remember { mutableStateOf(0) }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Missions Arena ⚔️",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                AssistChip(
                    onClick = {},
                    label = { Text("Rank: ${state.rank}") },
                    leadingIcon = { Icon(Icons.Default.TrendingUp, null, modifier = Modifier.size(14.dp)) }
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Daily Run", style = MaterialTheme.typography.labelMedium) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Milestones", style = MaterialTheme.typography.labelMedium) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Boss Fights", style = MaterialTheme.typography.labelMedium) }
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            when (selectedTab) {
                0 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.dailyMissions.isEmpty()) {
                            Text(
                                text = "All daily missions cleared! Check tomorrow.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            state.dailyMissions.forEach { mission ->
                                MissionItemRow(mission = mission)
                            }
                        }
                    }
                }
                1 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val milestoneMissions = state.weeklyMissions + state.monthlyMissions
                        if (milestoneMissions.isEmpty()) {
                            Text(
                                text = "No milestone missions active.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            milestoneMissions.forEach { mission ->
                                MissionItemRow(mission = mission)
                            }
                        }
                    }
                }
                2 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.bossChallenges.isEmpty()) {
                            Text(
                                text = "All boss challenges slain! You are the ultimate leader.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            state.bossChallenges.forEach { boss ->
                                BossChallengeItemRow(boss = boss)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MissionItemRow(mission: Mission) {
    val progressPercent = if (mission.target > 0) mission.progress.toFloat() / mission.target else 0f
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (mission.isCompleted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.02f)
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    if (mission.isCompleted) Color(0xFF4CAF50).copy(alpha = 0.15f)
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (mission.isCompleted) {
                Icon(Icons.Default.Check, null, tint = Color(0xFF4CAF50), modifier = Modifier.size(16.dp))
            } else {
                Icon(Icons.Default.Flag, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
            }
        }
        
        Spacer(modifier = Modifier.width(10.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = mission.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = if (mission.isCompleted) Color(0xFF388E3C) else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = mission.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(
                    progress = { progressPercent.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = if (mission.isCompleted) Color(0xFF4CAF50) else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${mission.progress}/${mission.target}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
fun BossChallengeItemRow(boss: BossChallenge) {
    val progressPercent = if (boss.target > 0) boss.progress.toFloat() / boss.target else 0f
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (boss.isCompleted) Color(0xFFFFE4E6).copy(alpha = 0.15f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.02f)
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (boss.isCompleted) Color(0xFF4CAF50).copy(alpha = 0.15f)
                    else Color(0xFFE91E63).copy(alpha = 0.15f)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (boss.isCompleted) {
                Icon(Icons.Default.WorkspacePremium, null, tint = Color(0xFF4CAF50), modifier = Modifier.size(20.dp))
            } else {
                Text(text = "👹", fontSize = 18.sp)
            }
        }
        
        Spacer(modifier = Modifier.width(10.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = boss.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Black,
                    color = if (boss.isCompleted) Color(0xFF388E3C) else Color(0xFFC2185B)
                )
                Text(
                    text = if (boss.isCompleted) "SLAYED" else "ALIVE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = if (boss.isCompleted) Color(0xFF388E3C) else Color(0xFFC2185B),
                    fontSize = 9.sp
                )
            }
            Text(
                text = boss.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(
                    progress = { progressPercent.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (boss.isCompleted) Color(0xFF4CAF50) else Color(0xFFE91E63),
                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${boss.progress}/${boss.target}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
fun CelebrationOverlay(event: GamificationEvent, onDismiss: () -> Unit) {
    LaunchedEffect(event) {
        kotlinx.coroutines.delay(3500)
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        if (event is GamificationEvent.LevelUp) {
            ConfettiScreen()
        }

        Card(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .padding(20.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (event) {
                    is GamificationEvent.LevelUp -> {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFFD700)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.MilitaryTech, null, tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                        Text(
                            text = "LEVEL UP! 👑",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFFC107)
                        )
                        Text(
                            text = "You've reached Level ${event.level}!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Title Unlocked:\n${event.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    is GamificationEvent.MissionComplete -> {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF4CAF50)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.CheckCircle, null, tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                        Text(
                            text = "MISSION COMPLETE! 🎉",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4CAF50),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Text(
                            text = "Daily Reward Credited!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                    is GamificationEvent.AchievementUnlocked -> {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF9800)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.EmojiEvents, null, tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                        Text(
                            text = "BADGE UNLOCKED! 🏆",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFF9800),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Text(
                            text = event.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                    is GamificationEvent.BossDefeated -> {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE91E63)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.WorkspacePremium, null, tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                        Text(
                            text = "BOSS DEFEATED! ⚔️",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE91E63),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Text(
                            text = "You defeated ${event.bossName}!",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                    is GamificationEvent.XpGain -> {
                        Text(
                            text = "+${event.amount} XP",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = event.reason,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    is GamificationEvent.CoinGain -> {
                        Text(
                            text = "+${event.amount} COINS 🪙",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFFC107)
                        )
                        Text(
                            text = event.reason,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    is GamificationEvent.ComboUpdate -> {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF5722)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "🔥", fontSize = 32.sp)
                        }
                        Text(
                            text = "${event.count}X SALES COMBO!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFF5722)
                        )
                        Text(
                            text = "+${event.bonusXp} Combo Bonus XP!",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Awesome!")
                }
            }
        }
    }
}

@Composable
fun ConfettiScreen() {
    val particles = remember {
        List(80) {
            ConfettiParticle(
                x = (0..1000).random().toFloat(),
                y = (-200..0).random().toFloat(),
                speed = (6..18).random().toFloat(),
                color = Color(
                    red = (150..255).random() / 255f,
                    green = (150..255).random() / 255f,
                    blue = (150..255).random() / 255f
                ),
                size = (6..16).random().toFloat()
            )
        }
    }
    
    val infiniteTransition = rememberInfiniteTransition(label = "confetti")
    val animFactor by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confetti_anim"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        particles.forEach { p ->
            val currentY = p.y + animFactor * (p.speed / 10f)
            val currentX = p.x + kotlin.math.sin(currentY / 50f) * 30f
            if (currentY in 0f..size.height) {
                drawCircle(
                    color = p.color,
                    radius = p.size / 2,
                    center = Offset(currentX % size.width, currentY)
                )
            }
        }
    }
}

data class ConfettiParticle(
    val x: Float,
    val y: Float,
    val speed: Float,
    val color: Color,
    val size: Float
)

@Composable
fun BadgeSection(allBadges: List<Badge>, unlockedBadges: List<UserBadge>) {
    val unlockedIds = remember(unlockedBadges) { unlockedBadges.map { it.badgeId }.toSet() }
    
    if (allBadges.isEmpty()) return

    Card(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Achievements", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(allBadges, key = { it.id }) { badge ->
                    BadgeItem(badge, badge.id in unlockedIds)
                }
            }
        }
    }
}

@Composable
fun BadgeItem(badge: Badge, isUnlocked: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(80.dp)) {
        Icon(
            imageVector = Icons.Default.EmojiEvents,
            contentDescription = null,
            tint = if (isUnlocked) MaterialTheme.colorScheme.primary else Color.Gray,
            modifier = Modifier.size(48.dp)
        )
        Text(badge.name, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
fun DailyTargetWidget(
    dailyTarget: DailyTarget?,
    todayPackets: Int,
    todaySales: Double,
    todayProfit: Double,
    onSetTarget: (DailyTarget) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    if (showDialog) {
        DailyTargetDialog(
            onDismiss = { showDialog = false },
            onSave = { p, s, pr -> onSetTarget(DailyTarget(1, p, s, pr)) },
            initialPackets = dailyTarget?.packetTarget ?: 0,
            initialSales = dailyTarget?.salesAmountTarget ?: 0.0,
            initialProfit = dailyTarget?.profitTarget ?: 0.0
        )
    }

    Card(modifier = Modifier.padding(16.dp).fillMaxWidth(), onClick = { showDialog = true }) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Today's Target", style = MaterialTheme.typography.titleMedium)
            if (dailyTarget == null) {
                Text("No target set. Click to set.")
            } else {
                val packetProgress = (todayPackets.toFloat() / dailyTarget.packetTarget.coerceAtLeast(1)).coerceIn(0f, 1f)
                val salesProgress = (todaySales.toFloat() / dailyTarget.salesAmountTarget.coerceAtLeast(1.0)).coerceIn(0.0, 1.0).toFloat()
                val profitProgress = (todayProfit.toFloat() / dailyTarget.profitTarget.coerceAtLeast(1.0)).coerceIn(0.0, 1.0).toFloat()
                
                Text("Packets: $todayPackets / ${dailyTarget.packetTarget}")
                LinearProgressIndicator(progress = packetProgress, modifier = Modifier.fillMaxWidth())
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text("Sales: ₹${todaySales.toInt()} / ₹${dailyTarget.salesAmountTarget.toInt()}")
                LinearProgressIndicator(progress = salesProgress, modifier = Modifier.fillMaxWidth())
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text("Profit: ₹${todayProfit.toInt()} / ₹${dailyTarget.profitTarget.toInt()}")
                LinearProgressIndicator(progress = profitProgress, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun DailyTargetDialog(
    onDismiss: () -> Unit,
    onSave: (Int, Double, Double) -> Unit,
    initialPackets: Int,
    initialSales: Double,
    initialProfit: Double
) {
    var packets by remember { mutableStateOf(initialPackets.toString()) }
    var sales by remember { mutableStateOf(initialSales.toInt().toString()) }
    var profit by remember { mutableStateOf(initialProfit.toInt().toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Daily Target") },
        text = {
            Column {
                OutlinedTextField(value = packets, onValueChange = { packets = it }, label = { Text("Packets Target") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(value = sales, onValueChange = { sales = it }, label = { Text("Sales Amount Target") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(value = profit, onValueChange = { profit = it }, label = { Text("Profit Target") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(packets.toIntOrNull() ?: 0, sales.toDoubleOrNull() ?: 0.0, profit.toDoubleOrNull() ?: 0.0)
                onDismiss()
            }) { Text("Save") }
        }
    )
}

@Composable
fun ProfitEngineAnalyticsCard(
    isDynamicProfitEnabled: Boolean,
    totalProfit: Double,
    averageProfit: Double,
    productProfits: Map<String, Double>,
    shopProfits: Map<String, Double>,
    onToggleDynamic: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Row with Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Assessment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Profit Engine Analytics",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "All-time profits & metrics",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Mode status badge + Switch
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val badgeColor = if (isDynamicProfitEnabled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                    val badgeTextColor = if (isDynamicProfitEnabled) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val modeLabel = if (isDynamicProfitEnabled) "Dynamic ON" else "Manual OFF"
                    
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeColor,
                        modifier = Modifier.testTag("profit_engine_mode_badge")
                    ) {
                        Text(
                            text = modeLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeTextColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Switch(
                        checked = isDynamicProfitEnabled,
                        onCheckedChange = onToggleDynamic,
                        modifier = Modifier.testTag("profit_engine_dashboard_toggle")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

            // KPI Grid (Total Profit & Average Profit)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Total Profit Box
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "TOTAL PROFIT",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "₹${"%,.2f".format(totalProfit)}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("dashboard_total_profit")
                        )
                        Text(
                            text = if (isDynamicProfitEnabled) "Dynamic calculations" else "Manual product rates",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }

                // Average Profit Box
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.05f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "AVG PROFIT / PKT",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "₹${"%,.2f".format(averageProfit)}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.testTag("dashboard_avg_profit")
                        )
                        Text(
                            text = "Per packet sold",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            // Product Profit Breakdown Section
            Text(
                text = "Product Profit Breakdown",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (productProfits.isEmpty()) {
                Text(
                    text = "No product sales logged yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxProductProfit = productProfits.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    productProfits.entries.sortedByDescending { it.value }.take(5).forEach { entry ->
                        val ratio = (entry.value / maxProductProfit).toFloat().coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Category,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = entry.key,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "₹${"%,.2f".format(entry.value)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("dashboard_product_profit_${entry.key}")
                                )
                            }
                            // Visual horizontal progress bar
                            LinearProgressIndicator(
                                progress = ratio,
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
            }

            // Shop Profit Breakdown Section
            Text(
                text = "Shop Profit Breakdown",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (shopProfits.isEmpty()) {
                Text(
                    text = "No shop sales logged yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxShopProfit = shopProfits.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    shopProfits.entries.sortedByDescending { it.value }.take(5).forEach { entry ->
                        val ratio = (entry.value / maxShopProfit).toFloat().coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Storefront,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = entry.key,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "₹${"%,.2f".format(entry.value)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.testTag("dashboard_shop_profit_${entry.key}")
                                )
                            }
                            // Visual horizontal progress bar
                            LinearProgressIndicator(
                                progress = ratio,
                                color = MaterialTheme.colorScheme.secondary,
                                trackColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

data class TodayReceivedPaymentItem(
    val shopName: String,
    val productSummary: String,
    val saleDateMillis: Long,
    val paymentDateMillis: Long,
    val saleTotalAmount: Double,
    val receivedAmount: Double,
    val realizedProfit: Double,
    val realizedProductionCost: Double
)

data class DashboardStats(
    val totalLocations: Int,
    val totalShops: Int,
    val totalProducts: Int,
    val todaySalesCount: Int,
    val todayRevenue: Double,
    val todayCollectedAmount: Double = 0.0,
    val todayPendingAmount: Double = 0.0,
    val todayProfit: Double,
    val todayProfitInHand: Double = 0.0,
    val monthlyProfit: Double,
    val pendingCollections: Double,
    val productSales: Map<String, Int>,
    val topSellingProduct: String,
    val bestPerformingShop: String,
    val worstPerformingShop: String,
    val totalProfit: Double,
    val averageProfit: Double,
    val productProfits: Map<String, Double>,
    val shopProfits: Map<String, Double>,
    val todayPacketsReturned: Int,
    val todayReturnReduction: Double,
    val todayCustomPriceReduction: Double,
    val todayReturnedEntries: List<SalesEntry>,
    val todayCustomPriceEntries: List<SalesEntry>,
    val todaySoldEntries: List<SalesEntry>,
    val todayPaidEntries: List<SalesEntry> = emptyList(),
    val todayPendingEntries: List<SalesEntry> = emptyList(),
    val todayTotalCashReceived: Double = 0.0,
    val todayTotalCashProfit: Double = 0.0,
    val todayTotalCashProdCost: Double = 0.0,
    val todayReceivedPaymentItems: List<TodayReceivedPaymentItem> = emptyList()
)

@Composable
fun BentoExpensesCard(
    thisMonthExpense: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("dashboard_bento_expenses_card"),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        ),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = "BUSINESS EXPENSES",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f)
                )
                Text(
                    text = "₹${"%,.2f".format(thisMonthExpense)}",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = "Total logged expenses this month",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun BentoRemarksCard(
    remarksCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Store Observations & Remarks",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFF9800)
        )
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .testTag("dashboard_bento_remarks_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            border = CardDefaults.outlinedCardBorder()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(Color(0xFFFF9800), shape = RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Comment,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Store Remarks & Observations",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "View, sort, filter, and reply to customer feedback, follow-up remarks, or observations from store visits.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            lineHeight = 16.sp
                        )
                    }
                }

                Button(
                    onClick = onClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("btn_open_remarks_manager"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF9800),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Open Remarks Manager",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun BentoInvoicesCard(
    invoicesCount: Int,
    pendingBalance: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Payment Invoices & Collections",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .testTag("dashboard_bento_invoices_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            border = CardDefaults.outlinedCardBorder()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Shop Payment Invoices",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (pendingBalance > 0) "Pending Balance: ₹${"%.2f".format(pendingBalance)}" else "All invoices settled",
                            fontSize = 12.sp,
                            color = if (pendingBalance > 0) Color(0xFFC62828) else Color(0xFF2E7D32),
                            fontWeight = if (pendingBalance > 0) FontWeight.Bold else FontWeight.Normal
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "$invoicesCount",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Invoices",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("btn_open_invoices_manager"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Manage Payment Invoices",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

