package com.example.ui.screens

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import com.example.data.SalesEntry
import com.example.data.ProductMaster
import com.example.data.ProductPrice
import com.example.data.CostCalculation
import com.example.ui.SalesValidationError
import com.example.ui.AppViewModel
import com.example.utils.Exporter
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(
    viewModel: AppViewModel,
    onOpenChat: () -> Unit,
    onOpenTimetable: () -> Unit,
    onBackToParent: () -> Unit = {},
    showBackButton: Boolean = false,
    onNavigateToBreakdown: () -> Unit = {},
    onNavigateToTab: (String) -> Unit = {}
) {
    val context = LocalContext.current
    
    DisposableEffect(Unit) {
        onDispose {
            viewModel.setSalesFilterShopNumber(null)
            viewModel.setSalesSearchQuery("")
            viewModel.setPrefilledSaleData(null, null, null)
        }
    }
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val shops by viewModel.shops.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val locations by viewModel.locations.collectAsStateWithLifecycle()

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importSalesFromExcel(context, uri)
        }
    }

    val searchQuery by viewModel.salesSearchQuery.collectAsStateWithLifecycle()
    val pickedShopForSales by viewModel.pickedShopForSales.collectAsStateWithLifecycle()
    var isQuickAddMode by remember { mutableStateOf(viewModel.openAddSalesForm.value) }
    var showAddEditScreen by remember { mutableStateOf(viewModel.openAddSalesForm.value || viewModel.prefilledSaleData.value != null) }
    var selectedSalesForEdit by remember { mutableStateOf<SalesEntry?>(null) }
    
    val validationErrors by viewModel.validationErrors.collectAsStateWithLifecycle()
    var showValidationReportDialog by remember { mutableStateOf(false) }
    var selectedTabForComparison by remember { mutableStateOf<String?>(null) }
    val isOpenedFromCalendar by viewModel.isSalesOpenedFromCalendar.collectAsStateWithLifecycle()

    BackHandler(enabled = showAddEditScreen) {
        showAddEditScreen = false
        selectedSalesForEdit = null
        isQuickAddMode = false
    }

    BackHandler(enabled = !showAddEditScreen && (showBackButton || isOpenedFromCalendar)) {
        onBackToParent()
    }
    var isShopLocked by remember { mutableStateOf(false) }

    // --- Search & Multiple Filters State ---
    var filterExpanded by remember { mutableStateOf(false) }
    val filterShopNumber by viewModel.salesFilterShopNumber.collectAsStateWithLifecycle()
    var filterLocationNumber by remember { mutableStateOf<String?>(null) }
    var filterProductName by remember { mutableStateOf<String?>(null) }
    var filterStatus by remember { mutableStateOf<String?>(null) }
    var filterStartDate by remember { mutableStateOf<Long?>(null) }
    var filterEndDate by remember { mutableStateOf<Long?>(null) }
    var filterCategory by remember { mutableStateOf<String?>(null) }
    var filterSellingPrice by remember { mutableStateOf<Double?>(null) }

    val extCategory by viewModel.salesFilterCategory.collectAsStateWithLifecycle()
    val extProductName by viewModel.salesFilterProductName.collectAsStateWithLifecycle()
    val extSellingPrice by viewModel.salesFilterSellingPrice.collectAsStateWithLifecycle()
    val extStartDate by viewModel.salesFilterStartDate.collectAsStateWithLifecycle()
    val extEndDate by viewModel.salesFilterEndDate.collectAsStateWithLifecycle()
    val extStatus by viewModel.salesFilterStatus.collectAsStateWithLifecycle()
    val salesFilterTodayTrigger by viewModel.salesFilterTodayTrigger.collectAsStateWithLifecycle()

    LaunchedEffect(extCategory, extProductName, extSellingPrice, extStatus) {
        if (extCategory != null || extProductName != null || extSellingPrice != null || extStatus != null) {
            filterCategory = extCategory
            filterProductName = extProductName
            filterSellingPrice = extSellingPrice
            if (extStatus != null) filterStatus = extStatus
            filterExpanded = true
        }
    }

    LaunchedEffect(salesFilterTodayTrigger, extStartDate, extEndDate) {
        if (salesFilterTodayTrigger) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            filterStartDate = extStartDate ?: cal.timeInMillis
            filterEndDate = extEndDate ?: cal.timeInMillis
            filterExpanded = true
            viewModel.clearSalesTodayTrigger()
        } else if (extStartDate != null || extEndDate != null) {
            if (extStartDate != null) filterStartDate = extStartDate
            if (extEndDate != null) filterEndDate = extEndDate
            filterExpanded = true
        }
    }
    var sortBy by remember { mutableStateOf("Date") } // Date, Amount, Profit
    var sortAscending by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var scrollToTopTrigger by remember { mutableStateOf(0) }

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            kotlinx.coroutines.delay(50)
            listState.animateScrollToItem(0)
        }
    }

    // Form fields
    var entryDateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var paymentReceivedDateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var isPaymentDateManuallySet by remember { mutableStateOf(false) }
    var selectedShopNumber by remember { mutableStateOf("") }
    var payStatus by remember { mutableStateOf("Paid") } // Paid, Pending, Partially Paid
    var partialPaidAmountStr by remember { mutableStateOf("") }
    var partialAmountError by remember { mutableStateOf<String?>(null) }
    var remarks by remember { mutableStateOf("") }
    val allSalesPayments by viewModel.salesPayments.collectAsStateWithLifecycle()
    var saleItems by remember {
        val defaultProdName = products.filter { it.status == "Active" }.firstOrNull()?.productName 
            ?: products.firstOrNull()?.productName 
            ?: ""
        mutableStateOf(listOf(SaleItemState(productName = defaultProdName)))
    }

    // Validation
    var shopError by remember { mutableStateOf<String?>(null) }

    // --- Filter logic ---
    LaunchedEffect(
        searchQuery, filterShopNumber, filterLocationNumber,
        filterProductName, filterStatus, filterStartDate, filterEndDate, sortBy, sortAscending,
        filterCategory, filterSellingPrice
    ) {
        listState.scrollToItem(0)
    }

    val filteredSales = remember(
        sales, searchQuery, filterShopNumber, filterLocationNumber,
        filterProductName, filterStatus, filterStartDate, filterEndDate, sortBy, sortAscending,
        filterCategory, filterSellingPrice, products
    ) {
        var list = sales.filter { sale ->
            // Search filter
            val matchSearch = searchQuery.isEmpty() ||
                    sale.shopName.contains(searchQuery, ignoreCase = true) ||
                    sale.shopNumber.equals(searchQuery, ignoreCase = true) ||
                    sale.shopNumber.contains(searchQuery, ignoreCase = true) ||
                    sale.productName.contains(searchQuery, ignoreCase = true) ||
                    sale.locationNumber.contains(searchQuery, ignoreCase = true)

            // Shop filter
            val matchShop = filterShopNumber == null || sale.shopNumber == filterShopNumber
            // Location filter
            val matchLocation = filterLocationNumber == null || sale.locationNumber == filterLocationNumber
            // Product filter
            val matchProduct = filterProductName == null || sale.productName == filterProductName
            // Status filter
            val matchStatus = filterStatus == null || sale.status == filterStatus ||
                    (filterStatus == "Pending & Partially Paid" && (sale.status == "Pending" || sale.status == "Partially Paid"))

            // Date Range filter (normalized start and end of day)
            val matchDate = run {
                if (filterStartDate == null && filterEndDate == null) return@run true
                
                val startThreshold = filterStartDate?.let { startMillis ->
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = startMillis
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    cal.timeInMillis
                }
                
                val endThreshold = filterEndDate?.let { endMillis ->
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = endMillis
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }
                    cal.timeInMillis
                }

                (startThreshold == null || sale.entryDate >= startThreshold) &&
                (endThreshold == null || sale.entryDate <= endThreshold)
            }

            // Category & Selling Price filters from Packets Sold Breakdown
            val matchCategory = filterCategory == null || products.find { it.productName.equals(sale.productName, ignoreCase = true) }?.productCategory == filterCategory
            val matchSellingPrice = filterSellingPrice == null || Math.abs(sale.ratePerPacket - filterSellingPrice!!) < 0.01

            matchSearch && matchShop && matchLocation && matchProduct && matchStatus && matchDate && matchCategory && matchSellingPrice
        }

        // Sorting
        list = when (sortBy) {
            "Amount" -> if (sortAscending) list.sortedBy { it.totalAmount } else list.sortedByDescending { it.totalAmount }
            "Profit" -> if (sortAscending) list.sortedBy { it.totalProfit } else list.sortedByDescending { it.totalProfit }
            else -> if (sortAscending) list.sortedBy { it.entryDate } else list.sortedByDescending { it.entryDate }
        }
        list
    }

    LaunchedEffect(filteredSales) {
        viewModel.updateFilteredSalesList(filteredSales)
    }

    val expenses by viewModel.allExpensesList.collectAsStateWithLifecycle()

    val summaryTotalSales = remember(filteredSales) { filteredSales.sumOf { it.totalAmount } }
    val summaryTotalProfit = remember(filteredSales) { filteredSales.sumOf { it.totalProfit } }
    val summaryTotalPackets = remember(filteredSales) { filteredSales.sumOf { it.packetsSold } }
    val summaryTotalRecords = remember(filteredSales) { filteredSales.size }

    val summaryProductionCost = remember(filteredSales) { filteredSales.sumOf { (it.productionCostUsed ?: 0.0) * it.packetsSold } }
    val summaryGrossProfit = remember(summaryTotalSales, summaryProductionCost) { summaryTotalSales - summaryProductionCost }

    val summaryBusinessExpenses = remember(expenses, filterStartDate, filterEndDate) {
        val start = filterStartDate?.let { startMillis ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = startMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis
        }
        val end = filterEndDate?.let { endMillis ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = endMillis
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            cal.timeInMillis
        }
        expenses.filter { expense ->
            val matchStart = start == null || expense.expenseDate >= start
            val matchEnd = end == null || expense.expenseDate <= end
            matchStart && matchEnd
        }.sumOf { it.amount }
    }
    val summaryNetProfit = remember(summaryTotalSales, summaryBusinessExpenses) { summaryTotalSales - summaryBusinessExpenses }

    // --- Received Amount & Proportional Profit / Production Cost Breakdown ---
    var showReceivedBreakdownDialog by remember { mutableStateOf(false) }

    val receivedBreakdownItems = remember(
        sales, allSalesPayments, searchQuery, filterShopNumber, filterLocationNumber,
        filterProductName, filterStatus, filterStartDate, filterEndDate,
        filterCategory, filterSellingPrice, products
    ) {
        val startThreshold = filterStartDate?.let { startMillis ->
            Calendar.getInstance().apply {
                timeInMillis = startMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        val endThreshold = filterEndDate?.let { endMillis ->
            Calendar.getInstance().apply {
                timeInMillis = endMillis
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
        }

        fun matchesNonDateFilters(sale: SalesEntry): Boolean {
            val matchSearch = searchQuery.isEmpty() ||
                    sale.shopName.contains(searchQuery, ignoreCase = true) ||
                    sale.shopNumber.contains(searchQuery, ignoreCase = true) ||
                    sale.productName.contains(searchQuery, ignoreCase = true) ||
                    sale.locationNumber.contains(searchQuery, ignoreCase = true)
            val matchShop = filterShopNumber == null || sale.shopNumber == filterShopNumber
            val matchLocation = filterLocationNumber == null || sale.locationNumber == filterLocationNumber
            val matchProduct = filterProductName == null || sale.productName == filterProductName
            val matchStatus = filterStatus == null || sale.status == filterStatus ||
                    (filterStatus == "Pending & Partially Paid" && (sale.status == "Pending" || sale.status == "Partially Paid"))
            val matchCategory = filterCategory == null || products.find { it.productName.equals(sale.productName, ignoreCase = true) }?.productCategory == filterCategory
            val matchSellingPrice = filterSellingPrice == null || Math.abs(sale.ratePerPacket - filterSellingPrice!!) < 0.01
            return matchSearch && matchShop && matchLocation && matchProduct && matchStatus && matchCategory && matchSellingPrice
        }

        fun matchesPaymentDate(millis: Long): Boolean {
            return (startThreshold == null || millis >= startThreshold) &&
                    (endThreshold == null || millis <= endThreshold)
        }

        val items = mutableListOf<ReceivedPaymentBreakdownItem>()
        val salesBySession = sales.filter { !it.sessionId.isNullOrEmpty() }.groupBy { it.sessionId!! }
        val sessionsWithPayments = allSalesPayments.map { it.sessionId }.toSet()

        // 1. Tracked SalesPayment transactions (accurate payment date for partial & pending collections)
        for (pmt in allSalesPayments) {
            if (pmt.amount <= 0.0) continue
            if (!matchesPaymentDate(pmt.paymentDate)) continue

            val sessionSales = salesBySession[pmt.sessionId] ?: continue
            val matchingSales = sessionSales.filter { matchesNonDateFilters(it) }
            if (matchingSales.isEmpty()) continue

            val sessionTotal = sessionSales.sumOf { it.totalAmount }
            val matchingTotal = matchingSales.sumOf { it.totalAmount }
            val matchingProdCost = matchingSales.sumOf { s ->
                if (s.productionCostUsed != null) s.productionCostUsed * s.packetsSold
                else (s.totalAmount - s.totalProfit).coerceAtLeast(0.0)
            }
            val matchingProfit = matchingTotal - matchingProdCost

            // If filtering by specific product/category/price inside a multi-product session, attribute proportionally
            val attributedReceived = if (sessionTotal > 0.0 && matchingSales.size < sessionSales.size) {
                pmt.amount * (matchingTotal / sessionTotal)
            } else {
                pmt.amount
            }
            if (attributedReceived <= 0.0) continue

            val profitRatio = if (matchingTotal > 0.0) matchingProfit / matchingTotal else 0.0
            val realizedProfit = attributedReceived * profitRatio
            val realizedCost = attributedReceived - realizedProfit
            val firstSale = matchingSales.first()
            val productSummary = matchingSales.map { it.productName }.distinct().joinToString(", ")

            items.add(
                ReceivedPaymentBreakdownItem(
                    shopName = firstSale.shopName,
                    productSummary = productSummary,
                    saleDateMillis = firstSale.entryDate,
                    paymentDateMillis = pmt.paymentDate,
                    saleTotalAmount = matchingTotal,
                    receivedAmount = attributedReceived,
                    realizedProfit = realizedProfit,
                    realizedProductionCost = realizedCost
                )
            )
        }

        // 2. Legacy sales with no SalesPayment rows yet
        for (sale in sales) {
            val hasTrackedPayments = !sale.sessionId.isNullOrEmpty() && sale.sessionId in sessionsWithPayments
            if (hasTrackedPayments) continue
            if (!matchesNonDateFilters(sale)) continue

            val paid = sale.actualPaidAmount
            if (paid <= 0.0) continue
            val payDate = sale.paymentReceivedDate ?: (if (sale.status == "Paid") sale.entryDate else null) ?: continue
            if (!matchesPaymentDate(payDate)) continue

            val prodCost = if (sale.productionCostUsed != null) {
                sale.productionCostUsed * sale.packetsSold
            } else {
                (sale.totalAmount - sale.totalProfit).coerceAtLeast(0.0)
            }
            val profit = sale.totalAmount - prodCost
            val profitRatio = if (sale.totalAmount > 0.0) profit / sale.totalAmount else 0.0
            val realizedProfit = paid * profitRatio
            val realizedCost = paid - realizedProfit

            items.add(
                ReceivedPaymentBreakdownItem(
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

        items.sortedByDescending { it.paymentDateMillis }
    }

    val summaryAmountReceived = remember(receivedBreakdownItems) { receivedBreakdownItems.sumOf { it.receivedAmount } }
    val summaryReceivedProfit = remember(receivedBreakdownItems) { receivedBreakdownItems.sumOf { it.realizedProfit } }
    val summaryReceivedProdCost = remember(receivedBreakdownItems) { receivedBreakdownItems.sumOf { it.realizedProductionCost } }

    if (showReceivedBreakdownDialog) {
        val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
        val dayKeyFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
        val filterSubtitle = when {
            filterStartDate != null && filterEndDate != null -> {
                if (dayKeyFmt.format(Date(filterStartDate!!)) == dayKeyFmt.format(Date(filterEndDate!!))) {
                    "Payments received on ${dateFmt.format(Date(filterStartDate!!))}"
                } else {
                    "Payments received: ${dateFmt.format(Date(filterStartDate!!))} – ${dateFmt.format(Date(filterEndDate!!))}"
                }
            }
            filterStartDate != null -> "Payments received from ${dateFmt.format(Date(filterStartDate!!))}"
            filterEndDate != null -> "Payments received until ${dateFmt.format(Date(filterEndDate!!))}"
            else -> "All recorded payments matching active filters"
        }

        val profitSharePct = if (summaryAmountReceived > 0.0) {
            (summaryReceivedProfit / summaryAmountReceived) * 100.0
        } else 0.0
        val costSharePct = if (summaryAmountReceived > 0.0) {
            (summaryReceivedProdCost / summaryAmountReceived) * 100.0
        } else 0.0
        val profitWeight = if (summaryAmountReceived > 0.0) {
            (summaryReceivedProfit / summaryAmountReceived).toFloat().coerceIn(0f, 1f)
        } else 0f
        val costWeight = if (summaryAmountReceived > 0.0) {
            (1f - profitWeight).coerceIn(0f, 1f)
        } else 0f

        AlertDialog(
            onDismissRequest = { showReceivedBreakdownDialog = false },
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
                    Text("Amount Received Breakdown", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = filterSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Highlight Total Received Card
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
                                text = "Total Received in Hand",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "₹${"%.2f".format(summaryAmountReceived)}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4CAF50)
                            )
                        }
                    }

                    // Profit vs Production Cost Split Cards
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
                                    text = "₹${"%.2f".format(summaryReceivedProfit)}",
                                    fontSize = 15.sp,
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
                                    text = "₹${"%.2f".format(summaryReceivedProdCost)}",
                                    fontSize = 15.sp,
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

                    // Visual Ratio Bar
                    if (summaryAmountReceived > 0.0) {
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
                        Text(
                            text = "Proportional split: Profit + Production Cost = ₹${"%.2f".format(summaryAmountReceived)}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    if (receivedBreakdownItems.isEmpty()) {
                        Text(
                            text = "No payments received for the selected filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Payment Details (${receivedBreakdownItems.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        receivedBreakdownItems.forEach { item ->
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
                                            text = "₹${"%.2f".format(item.receivedAmount)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF4CAF50)
                                        )
                                    }
                                    Text(
                                        text = if (sameDay) {
                                            "${item.productSummary} • Paid ${dateFmt.format(Date(item.paymentDateMillis))}"
                                        } else {
                                            "${item.productSummary} • Sale ${dateFmt.format(Date(item.saleDateMillis))} → Paid ${dateFmt.format(Date(item.paymentDateMillis))}"
                                        },
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Profit: ₹${"%.2f".format(item.realizedProfit)}",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF4CAF50)
                                        )
                                        Text(
                                            text = "Cost: ₹${"%.2f".format(item.realizedProductionCost)}",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFFB8C00)
                                        )
                                    }
                                    if (item.receivedAmount < item.saleTotalAmount - 0.01) {
                                        Text(
                                            text = "Out of ₹${"%.2f".format(item.saleTotalAmount)} bill",
                                            fontSize = 9.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showReceivedBreakdownDialog = false },
                    modifier = Modifier.testTag("close_received_breakdown_button")
                ) {
                    Text("Close")
                }
            },
            modifier = Modifier.testTag("received_breakdown_dialog")
        )
    }

    // --- Excel Import Summary Dialog ---
    val importSummary by viewModel.importSummary.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
    val prefilledSaleData by viewModel.prefilledSaleData.collectAsStateWithLifecycle()
    val openAddSalesForm by viewModel.openAddSalesForm.collectAsStateWithLifecycle()

    LaunchedEffect(openAddSalesForm) {
        if (openAddSalesForm) {
            isQuickAddMode = true
            selectedSalesForEdit = null
            isShopLocked = false
            entryDateMillis = System.currentTimeMillis()
            paymentReceivedDateMillis = entryDateMillis
            isPaymentDateManuallySet = false
            selectedShopNumber = ""
            val defaultProdName = products.filter { it.status == "Active" }.firstOrNull()?.productName 
                ?: products.firstOrNull()?.productName 
                ?: ""
            
            saleItems = listOf(
                SaleItemState(
                    productName = defaultProdName
                )
            )
            payStatus = "Paid"
            partialPaidAmountStr = ""
            partialAmountError = null
            remarks = ""
            shopError = null
            showAddEditScreen = true
            
            viewModel.clearOpenAddSales()
        }
    }

    LaunchedEffect(pickedShopForSales) {
        if (pickedShopForSales != null) {
            val shopNum = pickedShopForSales!!
            selectedShopNumber = shopNum
            shopError = null
            showAddEditScreen = true
            viewModel.clearPickedShopForSales()
        }
    }

    LaunchedEffect(prefilledSaleData) {
        if (prefilledSaleData != null) {
            val (shopNumber, _, _) = prefilledSaleData!!
            isQuickAddMode = true
            
            // Set form fields
            entryDateMillis = System.currentTimeMillis()
            paymentReceivedDateMillis = entryDateMillis
            isPaymentDateManuallySet = false
            selectedShopNumber = shopNumber
            
            val defaultProdName = products.filter { it.status == "Active" }.firstOrNull()?.productName 
                ?: products.firstOrNull()?.productName 
                ?: ""
            
            saleItems = listOf(
                SaleItemState(
                    productName = defaultProdName
                )
            )
            payStatus = "Paid"
            partialPaidAmountStr = ""
            partialAmountError = null
            remarks = ""
            shopError = null
            
            isShopLocked = true
            showAddEditScreen = true
            
            // Clear prefilled data to avoid re-triggering
            viewModel.setPrefilledSaleData(null, null, null)
        }
    }

    if (importSummary != null) {
        val summary = importSummary!!
        AlertDialog(
            onDismissRequest = { viewModel.clearImportSummary() },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (summary.skippedRows > 0) Icons.Default.Warning else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (summary.skippedRows > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text("Import Summary", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Text("The spreadsheet import has completed. Here are the details:")
                    
                    HorizontalDivider()
                    
                    SummaryRow(label = "Total Candidate Rows:", value = "${summary.totalRows}")
                    SummaryRow(label = "Successfully Imported:", value = "${summary.successfullyImported}", color = MaterialTheme.colorScheme.primary)
                    SummaryRow(label = "Skipped Rows (Total):", value = "${summary.skippedRows}", color = if (summary.skippedRows > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Skipped Details:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    
                    SummaryRow(label = "• Invalid Shop Numbers:", value = "${summary.invalidShopNumbersCount}")
                    SummaryRow(label = "• Invalid Products:", value = "${summary.invalidProductsCount}")
                    SummaryRow(label = "• Invalid Dates:", value = "${summary.invalidDatesCount}")
                    SummaryRow(label = "• Failed / Invalid Rows:", value = "${summary.failedRowsCount}")
                    
                    if (summary.errorReportFile != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Some rows could not be imported. Download/Share the Error Report to review and correct them.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (summary.errorReportFile != null) {
                        Button(
                            onClick = {
                                Exporter.shareFile(context, summary.errorReportFile, "Sales Import Error Report")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1.5f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Download Report", fontSize = 11.sp)
                        }
                    }
                    
                    Button(
                        onClick = { viewModel.clearImportSummary() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Close")
                    }
                }
            }
        )
    }

    if (!showAddEditScreen) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Sales Records", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        if (showBackButton || isOpenedFromCalendar) {
                            IconButton(
                                onClick = onBackToParent,
                                modifier = Modifier.testTag("sales_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = if (isOpenedFromCalendar) "Back to Calendar" else "Back",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    actions = {
                        if (validationErrors.isNotEmpty()) {
                            IconButton(
                                onClick = { showValidationReportDialog = true },
                                modifier = Modifier.testTag("sales_warning_icon")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Validation Report",
                                    tint = Color(0xFFD84315)
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenChat,
                            modifier = Modifier.testTag("open_ai_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Psychology,
                                contentDescription = "AI Assistant",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { onNavigateToTab("PaymentInvoices") },
                            modifier = Modifier.testTag("sales_invoices_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = "Payment Invoices",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { filterExpanded = !filterExpanded },
                            modifier = Modifier.testTag("sales_filter_toggle")
                        ) {
                            Icon(Icons.Default.FilterList, contentDescription = "Toggle Filters")
                        }
                        IconButton(
                            onClick = { importLauncher.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.ms-excel", "*/*")) },
                            modifier = Modifier.testTag("import_sales_button")
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = "Import Excel")
                        }
                        IconButton(
                            onClick = { Exporter.exportSales(context, filteredSales, allSalesPayments) },
                            modifier = Modifier.testTag("export_sales_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Export Excel")
                        }
                    }
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        if (shops.isEmpty()) {
                            Toast.makeText(context, "Please create at least one store first!", Toast.LENGTH_LONG).show()
                        } else if (products.isEmpty()) {
                            Toast.makeText(context, "Please configure products first!", Toast.LENGTH_LONG).show()
                        } else {
                            selectedSalesForEdit = null
                            isShopLocked = false
                            entryDateMillis = System.currentTimeMillis()
                            paymentReceivedDateMillis = entryDateMillis
                            isPaymentDateManuallySet = false
                            selectedShopNumber = shops.first().shopNumber
                            
                            val defaultProdName = products.filter { it.status == "Active" }.firstOrNull()?.productName 
                                ?: products.firstOrNull()?.productName 
                                ?: ""
                            
                            saleItems = listOf(
                                SaleItemState(
                                    productName = defaultProdName
                                )
                            )
                            payStatus = "Paid"
                            partialPaidAmountStr = ""
                            partialAmountError = null
                            remarks = ""
                            shopError = null
                            showAddEditScreen = true
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_sales_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Sales")
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // --- Search Bar ---
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSalesSearchQuery(it) },
                    placeholder = { Text("Search shop, product, route...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sales_search_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                // --- Multi Filters Expandable Card ---
                AnimatedVisibility(visible = filterExpanded) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Multiple Filters", fontWeight = FontWeight.Bold, fontSize = 14.sp)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Shop Filter
                                var shopFilterExp by remember { mutableStateOf(false) }
                                Box(modifier = Modifier.weight(1f)) {
                                    Button(
                                        onClick = { shopFilterExp = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = shops.firstOrNull { it.shopNumber == filterShopNumber }?.storeName ?: "All Stores",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    DropdownMenu(expanded = shopFilterExp, onDismissRequest = { shopFilterExp = false }) {
                                        DropdownMenuItem(text = { Text("All Stores") }, onClick = { viewModel.setSalesFilterShopNumber(null); shopFilterExp = false })
                                        shops.forEach { s ->
                                            DropdownMenuItem(text = { Text(s.storeName) }, onClick = { viewModel.setSalesFilterShopNumber(s.shopNumber); shopFilterExp = false })
                                        }
                                    }
                                }

                                // Location Filter
                                var locFilterExp by remember { mutableStateOf(false) }
                                Box(modifier = Modifier.weight(1f)) {
                                    Button(
                                        onClick = { locFilterExp = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = locations.firstOrNull { it.locationNumber == filterLocationNumber }?.locationName ?: "All Routes",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    DropdownMenu(expanded = locFilterExp, onDismissRequest = { locFilterExp = false }) {
                                        DropdownMenuItem(text = { Text("All Routes") }, onClick = { filterLocationNumber = null; locFilterExp = false })
                                        locations.forEach { l ->
                                            DropdownMenuItem(text = { Text(l.locationName) }, onClick = { filterLocationNumber = l.locationNumber; locFilterExp = false })
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Product Filter
                                var prodFilterExp by remember { mutableStateOf(false) }
                                Box(modifier = Modifier.weight(1f)) {
                                    Button(
                                        onClick = { prodFilterExp = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = filterProductName ?: "All Products",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    DropdownMenu(expanded = prodFilterExp, onDismissRequest = { prodFilterExp = false }) {
                                        DropdownMenuItem(text = { Text("All Products") }, onClick = { filterProductName = null; prodFilterExp = false })
                                        products.forEach { p ->
                                            DropdownMenuItem(text = { Text(p.productName) }, onClick = { filterProductName = p.productName; prodFilterExp = false })
                                        }
                                    }
                                }

                                // Status Filter
                                var statusFilterExp by remember { mutableStateOf(false) }
                                Box(modifier = Modifier.weight(1f)) {
                                    Button(
                                        onClick = { statusFilterExp = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = filterStatus ?: "All Statuses",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    DropdownMenu(expanded = statusFilterExp, onDismissRequest = { statusFilterExp = false }) {
                                        DropdownMenuItem(text = { Text("All Statuses") }, onClick = { filterStatus = null; statusFilterExp = false })
                                        listOf("Paid", "Pending", "Partially Paid", "Pending & Partially Paid").forEach { st ->
                                            DropdownMenuItem(text = { Text(st) }, onClick = { filterStatus = st; statusFilterExp = false })
                                        }
                                    }
                                }
                            }

                            // Date Range selectors
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val dateFormat = SimpleDateFormat("dd/MM/yy", Locale.getDefault())
                                
                                Button(
                                    onClick = {
                                        val initialCal = Calendar.getInstance().apply {
                                            if (filterStartDate != null) timeInMillis = filterStartDate!!
                                        }
                                        DatePickerDialog(context, { _, y, m, d ->
                                            val selectedCal = Calendar.getInstance().apply {
                                                set(Calendar.YEAR, y)
                                                set(Calendar.MONTH, m)
                                                set(Calendar.DAY_OF_MONTH, d)
                                                set(Calendar.HOUR_OF_DAY, 0)
                                                set(Calendar.MINUTE, 0)
                                                set(Calendar.SECOND, 0)
                                                set(Calendar.MILLISECOND, 0)
                                            }
                                            filterStartDate = selectedCal.timeInMillis
                                        }, initialCal.get(Calendar.YEAR), initialCal.get(Calendar.MONTH), initialCal.get(Calendar.DAY_OF_MONTH)).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = filterStartDate?.let { "From: ${dateFormat.format(Date(it))}" } ?: "Start Date",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Button(
                                    onClick = {
                                        val initialCal = Calendar.getInstance().apply {
                                            if (filterEndDate != null) timeInMillis = filterEndDate!!
                                            else if (filterStartDate != null) timeInMillis = filterStartDate!!
                                        }
                                        DatePickerDialog(context, { _, y, m, d ->
                                            val selectedCal = Calendar.getInstance().apply {
                                                set(Calendar.YEAR, y)
                                                set(Calendar.MONTH, m)
                                                set(Calendar.DAY_OF_MONTH, d)
                                                set(Calendar.HOUR_OF_DAY, 23)
                                                set(Calendar.MINUTE, 59)
                                                set(Calendar.SECOND, 59)
                                                set(Calendar.MILLISECOND, 999)
                                            }
                                            filterEndDate = selectedCal.timeInMillis
                                        }, initialCal.get(Calendar.YEAR), initialCal.get(Calendar.MONTH), initialCal.get(Calendar.DAY_OF_MONTH)).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = filterEndDate?.let { "To: ${dateFormat.format(Date(it))}" } ?: "End Date",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                IconButton(onClick = {
                                    viewModel.setSalesFilterShopNumber(null)
                                    viewModel.setSalesSearchQuery("")
                                    viewModel.clearSalesBreakdownFilters()
                                    viewModel.clearSalesDateFilter()
                                    filterLocationNumber = null
                                    filterProductName = null
                                    filterCategory = null
                                    filterSellingPrice = null
                                    filterStatus = null
                                    filterStartDate = null
                                    filterEndDate = null
                                }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear filters", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                // --- Sales Summary Section ---
                var isSummaryExpanded by rememberSaveable { mutableStateOf(false) }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Column(
                        modifier = Modifier.animateContentSize()
                    ) {
                        // Header row (Clickable to toggle)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isSummaryExpanded = !isSummaryExpanded }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("summary_header_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TrendingUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Sales Summary",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { isSummaryExpanded = !isSummaryExpanded },
                                modifier = Modifier.size(24.dp).testTag("summary_arrow_button")
                            ) {
                                Icon(
                                    imageVector = if (isSummaryExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (isSummaryExpanded) "Collapse summary" else "Expand summary",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // Collapsible Content
                        AnimatedVisibility(
                            visible = isSummaryExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SalesSummaryCard(
                                        label = "Total Sales",
                                        value = "₹${"%.2f".format(summaryTotalSales)}",
                                        icon = Icons.Default.TrendingUp,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f).testTag("summary_total_sales"),
                                        onClick = { selectedTabForComparison = "Sales" }
                                    )
                                    SalesSummaryCard(
                                        label = "Production Cost",
                                        value = "₹${"%.2f".format(summaryProductionCost)}",
                                        icon = Icons.Default.Factory,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f).testTag("summary_production_cost")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SalesSummaryCard(
                                        label = "Business Expenses",
                                        value = "₹${"%.2f".format(summaryBusinessExpenses)}",
                                        icon = Icons.Default.Receipt,
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f).testTag("summary_business_expenses")
                                    )
                                    SalesSummaryCard(
                                        label = "Gross Profit",
                                        value = "₹${"%.2f".format(summaryGrossProfit)}",
                                        icon = Icons.Default.Payments,
                                        containerColor = Color(0xFFE8F5E9),
                                        contentColor = Color(0xFF2E7D32),
                                        modifier = Modifier.weight(1f).testTag("summary_gross_profit"),
                                        onClick = { selectedTabForComparison = "Profit" }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SalesSummaryCard(
                                        label = "Net Profit",
                                        value = "₹${"%.2f".format(summaryNetProfit)}",
                                        icon = Icons.Default.AccountBalance,
                                        containerColor = Color(0xFFE0F7FA),
                                        contentColor = Color(0xFF006064),
                                        modifier = Modifier.weight(1f).testTag("summary_net_profit")
                                    )
                                    SalesSummaryCard(
                                        label = "Packets Sold",
                                        value = "$summaryTotalPackets pkts",
                                        icon = Icons.Default.ShoppingBag,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f).testTag("summary_total_packets"),
                                        onClick = onNavigateToBreakdown
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SalesSummaryCard(
                                        label = "Total Records",
                                        value = "$summaryTotalRecords",
                                        icon = Icons.Default.ListAlt,
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.weight(0.5f).testTag("summary_total_records")
                                    )
                                    SalesSummaryCard(
                                        label = "Amount Received",
                                        value = "₹${"%.2f".format(summaryAmountReceived)}",
                                        subtitle = "Tap: Profit / Cost",
                                        icon = Icons.Default.AccountBalanceWallet,
                                        containerColor = Color(0xFFE8F5E9),
                                        contentColor = Color(0xFF1B5E20),
                                        modifier = Modifier.weight(0.5f).testTag("summary_amount_received"),
                                        onClick = { showReceivedBreakdownDialog = true }
                                    )
                                }
                            }
                        }
                    }
                }

                // --- Sort Dropdown Header ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Logs count: ${filteredSales.size}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )

                    var sortMenuExp by remember { mutableStateOf(false) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { sortMenuExp = true }
                            ) {
                                Text("Sort: $sortBy", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                            DropdownMenu(expanded = sortMenuExp, onDismissRequest = { sortMenuExp = false }) {
                                DropdownMenuItem(text = { Text("Date") }, onClick = { sortBy = "Date"; sortMenuExp = false })
                                DropdownMenuItem(text = { Text("Amount") }, onClick = { sortBy = "Amount"; sortMenuExp = false })
                                DropdownMenuItem(text = { Text("Profit") }, onClick = { sortBy = "Profit"; sortMenuExp = false })
                            }
                        }
                        IconButton(onClick = { sortAscending = !sortAscending }) {
                            Icon(if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward, contentDescription = "Toggle Sort Order", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // --- List ---
                if (filteredSales.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), modifier = Modifier.size(64.dp))
                            Text("No Sales Logged", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                        }
                    }
                } else {
                    val paymentsBySessionMap = remember(allSalesPayments) {
                        allSalesPayments.groupBy { it.sessionId }.mapValues { (_, list) -> list.sortedBy { it.paymentDate } }
                    }
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 80.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filteredSales, key = { it.id }) { sale ->
                            val cardPayments = if (!sale.sessionId.isNullOrEmpty()) {
                                paymentsBySessionMap[sale.sessionId] ?: emptyList()
                            } else emptyList()
                            SalesCard(
                                sale = sale,
                                sessionPayments = cardPayments,
                                onEdit = {
                                    selectedSalesForEdit = sale
                                    entryDateMillis = sale.entryDate
                                    val existingEditPayments = if (!sale.sessionId.isNullOrEmpty()) {
                                        paymentsBySessionMap[sale.sessionId] ?: emptyList()
                                    } else emptyList()
                                    // For an already fully Paid sale, keep its existing payment date (or sale date).
                                    // Only default to TODAY when a sale still has a pending/partial balance to collect.
                                    paymentReceivedDateMillis = if (sale.status == "Paid") {
                                        existingEditPayments.maxOfOrNull { it.paymentDate }
                                            ?: sale.paymentReceivedDate
                                            ?: sale.entryDate
                                    } else {
                                        System.currentTimeMillis()
                                    }
                                    isPaymentDateManuallySet = false
                                    selectedShopNumber = sale.shopNumber
                                    payStatus = sale.status
                                    remarks = sale.remarks ?: ""
                                    shopError = null
                                    isShopLocked = false

                                    val sessionSales = if (!sale.sessionId.isNullOrEmpty()) {
                                        sales.filter { it.sessionId == sale.sessionId }
                                    } else {
                                        sales.filter { it.id == sale.id }
                                    }

                                    val totalSessionPaid = sessionSales.sumOf { it.actualPaidAmount }
                                    partialPaidAmountStr = if (sale.status == "Partially Paid" || (sale.status == "Pending" && totalSessionPaid > 0.0)) {
                                        String.format(java.util.Locale.US, "%.2f", totalSessionPaid).trimEnd('0').trimEnd('.')
                                    } else {
                                        ""
                                    }
                                    partialAmountError = null

                                    saleItems = sessionSales.map { s ->
                                        android.util.Log.d("SalesEdit", "Profit value loaded into the Edit Sales screen: id=${s.id}, productName=${s.productName}, profitPerPacket=${s.profitPerPacket}")
                                        val isCustom = s.originalPacketRate != null
                                        SaleItemState(
                                            id = java.util.UUID.randomUUID().toString(),
                                            dbId = s.id,
                                            productName = s.productName,
                                            ratePerPacketStr = s.ratePerPacket.toString(),
                                            packetsGivenStr = s.packetsGiven.toString(),
                                            packetsReturnedStr = s.packetsReturned.toString(),
                                            customProfitStr = String.format(java.util.Locale.US, "%.2f", s.profitPerPacket),
                                            isCustomRate = isCustom,
                                            isProfitOverridden = isCustom,
                                            originalPacketRate = s.originalPacketRate,
                                            customSellingPrice = s.customSellingPrice,
                                            productionCostUsed = s.productionCostUsed
                                        )
                                    }
                                    showAddEditScreen = true
                                },
                                onDelete = {
                                    viewModel.deleteSales(sale)
                                    Toast.makeText(context, "Log deleted", Toast.LENGTH_SHORT).show()
                                },
                                onNavigateToShop = {
                                    viewModel.setPrefilledShopSearchQuery(sale.shopName)
                                    onNavigateToTab("Shops")
                                }
                            )
                        }
                    }
                }
            }
        }
    } else {
        // --- Add / Edit Sales Screen ---
        val isEdit = selectedSalesForEdit != null

        // Derive objects live for calculations
        val currentShopObj = shops.firstOrNull { it.shopNumber == selectedShopNumber }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (isEdit) "Edit Sales Record" else "Log Daily Sales", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = {
                            showAddEditScreen = false
                            selectedSalesForEdit = null
                            isQuickAddMode = false
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { innerPadding ->
            val totalProducts = saleItems.size
            val totalPacketsGiven = remember(saleItems) {
                saleItems.sumOf { it.packetsGivenStr.toIntOrNull() ?: 0 }
            }
            val totalPacketsReturned = remember(saleItems) {
                saleItems.sumOf { it.packetsReturnedStr.toIntOrNull() ?: 0 }
            }
            val totalPacketsSold = remember(totalPacketsGiven, totalPacketsReturned) {
                (totalPacketsGiven - totalPacketsReturned).coerceAtLeast(0)
            }
            val grandTotalAmount = remember(saleItems) {
                saleItems.sumOf { itm ->
                    val given = itm.packetsGivenStr.toIntOrNull() ?: 0
                    val returned = itm.packetsReturnedStr.toIntOrNull() ?: 0
                    val sold = given - returned
                    val rate = itm.ratePerPacketStr.toDoubleOrNull() ?: 0.0
                    sold * rate
                }
            }
            val totalProductionCost = remember(saleItems) {
                saleItems.sumOf { itm ->
                    val given = itm.packetsGivenStr.toIntOrNull() ?: 0
                    val returned = itm.packetsReturnedStr.toIntOrNull() ?: 0
                    val sold = given - returned
                    val prodCost = itm.productionCostUsed ?: 0.0
                    sold * prodCost
                }
            }
            val totalEstimatedProfit = remember(saleItems) {
                saleItems.sumOf { itm ->
                    val given = itm.packetsGivenStr.toIntOrNull() ?: 0
                    val returned = itm.packetsReturnedStr.toIntOrNull() ?: 0
                    val sold = given - returned
                    val profitPerUnit = itm.customProfitStr.toDoubleOrNull() ?: 0.0
                    sold * profitPerUnit
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        // Date picker
                        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = dateFormat.format(Date(entryDateMillis)),
                                onValueChange = {},
                                label = { Text("Log Entry Date*") },
                                readOnly = true,
                                trailingIcon = {
                                    Icon(Icons.Default.CalendarToday, contentDescription = "Select Date")
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable {
                                        val calendar = Calendar.getInstance().apply { timeInMillis = entryDateMillis }
                                        DatePickerDialog(
                                            context,
                                            { _, y, m, d ->
                                                calendar.set(y, m, d)
                                                entryDateMillis = calendar.timeInMillis
                                                if (!isEdit && !isPaymentDateManuallySet) {
                                                    paymentReceivedDateMillis = calendar.timeInMillis
                                                }
                                            },
                                            calendar.get(Calendar.YEAR),
                                            calendar.get(Calendar.MONTH),
                                            calendar.get(Calendar.DAY_OF_MONTH)
                                        ).show()
                                    }
                            )
                        }
                    }

                    item {
                        // Shop Selector Dropdown
                        var shopExpanded by remember { mutableStateOf(false) }
                        var shopSearchQuery by remember { mutableStateOf("") }
                        val activeShopName = currentShopObj?.storeName ?: "Select Store"

                        val sortedShops = remember(shops) {
                            shops.sortedBy { it.storeName.lowercase() }
                        }

                        val filteredShops = remember(sortedShops, shopSearchQuery) {
                            if (shopSearchQuery.isBlank()) {
                                sortedShops
                            } else {
                                sortedShops.filter {
                                    it.storeName.contains(shopSearchQuery, ignoreCase = true) ||
                                    it.shopNumber.contains(shopSearchQuery, ignoreCase = true)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = if (selectedShopNumber.isEmpty()) "Select Store" else "$activeShopName (${selectedShopNumber})",
                                    onValueChange = {},
                                    label = { Text("Shop Master Store*") },
                                    readOnly = true,
                                    trailingIcon = {
                                        if (isShopLocked) {
                                            IconButton(onClick = { isShopLocked = false }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Change Shop")
                                            }
                                        } else {
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                        }
                                    },
                                    isError = shopError != null,
                                    supportingText = shopError?.let { { Text(it) } },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (!isShopLocked) {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clickable { 
                                                shopSearchQuery = ""
                                                shopExpanded = true 
                                            }
                                    )
                                }
                                DropdownMenu(
                                    expanded = shopExpanded,
                                    onDismissRequest = { 
                                        shopExpanded = false 
                                        shopSearchQuery = ""
                                    },
                                    properties = PopupProperties(focusable = true),
                                    modifier = Modifier
                                        .fillMaxWidth(0.9f)
                                        .heightIn(max = 400.dp)
                                ) {
                                    // "+ Add New Store" option at the top of dropdown
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = "Add New Store",
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                )
                                            }
                                        },
                                        onClick = {
                                            shopExpanded = false
                                            viewModel.triggerOpenAddShop()
                                            onNavigateToTab("Shops")
                                        },
                                        modifier = Modifier.testTag("dropdown_add_new_store_item")
                                    )

                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                                    // Search field inside dropdown
                                    OutlinedTextField(
                                        value = shopSearchQuery,
                                        onValueChange = { shopSearchQuery = it },
                                        label = { Text("Search shop by name or number...") },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                        trailingIcon = {
                                            if (shopSearchQuery.isNotEmpty()) {
                                                IconButton(onClick = { shopSearchQuery = "" }) {
                                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("shop_dropdown_search_input"),
                                        singleLine = true
                                    )
                                    
                                    HorizontalDivider(modifier = Modifier.padding(bottom = 4.dp))
                                    
                                    if (filteredShops.isEmpty()) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "No shops found",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            },
                                            onClick = {},
                                            enabled = false
                                        )
                                    } else {
                                        filteredShops.forEach { s ->
                                            val isSelected = s.shopNumber == selectedShopNumber
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "${s.storeName} (${s.shopNumber})",
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                    )
                                                },
                                                onClick = {
                                                    selectedShopNumber = s.shopNumber
                                                    shopExpanded = false
                                                    shopError = null
                                                    shopSearchQuery = ""
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(
                                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                                        else Color.Transparent
                                                    )
                                            )
                                        }
                                    }
                                }
                            }

                            // Location icon button to quickly search shops by location in Shop Master
                            FilledTonalIconButton(
                                onClick = {
                                    viewModel.startShopPickerForSales()
                                    onNavigateToTab("Shops")
                                },
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .testTag("find_nearest_shop_icon_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = "Search Shop by Location",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    item {
                        val shopLocCode = currentShopObj?.locationNumber
                        val shopLocName = locations.firstOrNull { it.locationNumber == shopLocCode }?.locationName ?: shopLocCode ?: ""
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.startShopPickerForSales()
                                    onNavigateToTab("Shops")
                                }
                                .testTag("sales_form_location_field")
                        ) {
                            OutlinedTextField(
                                value = if (shopLocName.isNotEmpty()) shopLocName else "",
                                onValueChange = {},
                                label = { Text("Location / Route (Click to search in Shop Master)") },
                                placeholder = { Text("Tap to search Shop by Location...") },
                                readOnly = true,
                                trailingIcon = {
                                    IconButton(
                                        onClick = {
                                            viewModel.startShopPickerForSales()
                                            onNavigateToTab("Shops")
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = "Search Shop by Location in Shop Master",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            // Transparent clickable surface overlay to capture touches on the entire field
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable {
                                        viewModel.startShopPickerForSales()
                                        onNavigateToTab("Shops")
                                    }
                            )
                        }
                    }

                    // Iterate and render each product row in saleItems list
                    items(saleItems.size) { index ->
                        val item = saleItems[index]
                        SaleItemRow(
                            item = item,
                            products = products,
                            viewModel = viewModel,
                            saleDate = entryDateMillis,
                            onItemChange = { updatedItem ->
                                saleItems = saleItems.toMutableList().apply {
                                    this[index] = updatedItem
                                }
                            },
                            onRemove = {
                                if (saleItems.size > 1) {
                                    saleItems = saleItems.toMutableList().apply {
                                        removeAt(index)
                                    }
                                }
                            },
                            showRemoveButton = saleItems.size > 1
                        )
                    }

                    item {
                        // "Add Item (+)" Button
                        OutlinedButton(
                            onClick = {
                                val defaultProdName = products.filter { it.status == "Active" }.firstOrNull()?.productName 
                                    ?: products.firstOrNull()?.productName 
                                    ?: ""
                                saleItems = saleItems + SaleItemState(
                                    productName = defaultProdName
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Item (+)", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    item {
                        // Calculations Summary Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Grand Summary",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Total Products:", fontSize = 12.sp, color = Color.Gray)
                                    Text("$totalProducts products", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Total Packets Given:", fontSize = 12.sp, color = Color.Gray)
                                    Text("$totalPacketsGiven", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Total Packets Returned:", fontSize = 12.sp, color = Color.Gray)
                                    Text("$totalPacketsReturned", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Total Packets Sold:", fontSize = 12.sp, color = Color.Gray)
                                    Text("$totalPacketsSold", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Total Production Cost:", fontSize = 12.sp, color = Color.Gray)
                                    Text("₹${"%.2f".format(totalProductionCost)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFFC62828))
                                }
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Total Estimated Profit:", fontSize = 12.sp, color = Color.Gray)
                                    Text("₹${"%.2f".format(totalEstimatedProfit)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF2E7D32))
                                }
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Grand Total Amount:", fontSize = 12.sp, color = Color.Gray)
                                    Text("₹${"%.2f".format(grandTotalAmount)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    item {
                        // Paid Status Radio Group & Partial Amount Field
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Payment Status*", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    if (payStatus == "Paid") {
                                        Surface(
                                            color = Color(0xFFE8F5E9),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF2E7D32), modifier = Modifier.size(14.dp))
                                                Text("Fully Paid", fontSize = 11.sp, color = Color(0xFF2E7D32), fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable {
                                            payStatus = "Paid"
                                            partialPaidAmountStr = ""
                                            partialAmountError = null
                                        }
                                    ) {
                                        RadioButton(
                                            selected = payStatus == "Paid",
                                            onClick = {
                                                payStatus = "Paid"
                                                partialPaidAmountStr = ""
                                                partialAmountError = null
                                            }
                                        )
                                        Text("Paid", fontSize = 13.sp)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable {
                                            payStatus = "Partially Paid"
                                            partialAmountError = null
                                        }
                                    ) {
                                        RadioButton(
                                            selected = payStatus == "Partially Paid",
                                            onClick = {
                                                payStatus = "Partially Paid"
                                                partialAmountError = null
                                            }
                                        )
                                        Text("Partial", fontSize = 13.sp)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable {
                                            payStatus = "Pending"
                                            partialAmountError = null
                                        }
                                    ) {
                                        RadioButton(
                                            selected = payStatus == "Pending",
                                            onClick = {
                                                payStatus = "Pending"
                                                partialAmountError = null
                                            }
                                        )
                                        Text("Pending", fontSize = 13.sp)
                                    }
                                }

                                // If status is Partially Paid or Pending, show the optional Partially Paid Amount input
                                if (payStatus == "Partially Paid" || payStatus == "Pending") {
                                    val currentPaidVal = partialPaidAmountStr.toDoubleOrNull() ?: 0.0
                                    val balanceDue = (grandTotalAmount - currentPaidVal).coerceAtLeast(0.0)

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = partialPaidAmountStr,
                                            onValueChange = { input ->
                                                val clean = input.filter { it.isDigit() || it == '.' }
                                                if (clean.count { it == '.' } > 1) return@OutlinedTextField

                                                if (clean.isEmpty()) {
                                                    partialPaidAmountStr = ""
                                                    partialAmountError = null
                                                } else {
                                                    val enteredVal = clean.toDoubleOrNull()
                                                    if (enteredVal != null) {
                                                        if (grandTotalAmount > 0.0 && enteredVal > grandTotalAmount) {
                                                            // Capped - cannot enter more amount than total
                                                            partialAmountError = "Cannot enter more than total amount (₹${"%.2f".format(grandTotalAmount)})"
                                                            partialPaidAmountStr = String.format(java.util.Locale.US, "%.2f", grandTotalAmount).trimEnd('0').trimEnd('.')
                                                            payStatus = "Paid"
                                                            Toast.makeText(context, "Full amount received (₹${"%.2f".format(grandTotalAmount)})! Mode changed to Paid.", Toast.LENGTH_SHORT).show()
                                                        } else if (grandTotalAmount > 0.0 && Math.abs(enteredVal - grandTotalAmount) < 0.01) {
                                                            // Full amount received
                                                            partialPaidAmountStr = ""
                                                            partialAmountError = null
                                                            payStatus = "Paid"
                                                            Toast.makeText(context, "Full amount received! Mode changed to Paid.", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            partialPaidAmountStr = clean
                                                            partialAmountError = null
                                                            if (enteredVal > 0.0 && payStatus == "Pending") {
                                                                payStatus = "Partially Paid"
                                                            }
                                                        }
                                                    } else {
                                                        partialPaidAmountStr = clean
                                                        partialAmountError = null
                                                    }
                                                }
                                            },
                                            label = { Text(if (payStatus == "Partially Paid") "Partially Paid Amount (₹)" else "Paid Amount (₹) - Optional") },
                                            placeholder = { Text("e.g. 250 (Max ₹${"%.2f".format(grandTotalAmount)})") },
                                            leadingIcon = {
                                                Text("₹", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                                            },
                                            trailingIcon = {
                                                if (partialPaidAmountStr.isNotEmpty()) {
                                                    IconButton(onClick = {
                                                        partialPaidAmountStr = ""
                                                        partialAmountError = null
                                                    }) {
                                                        Icon(Icons.Default.Clear, contentDescription = "Clear amount", modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            isError = partialAmountError != null,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        if (partialAmountError != null) {
                                            Text(
                                                text = partialAmountError!!,
                                                color = MaterialTheme.colorScheme.error,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Bill: ₹${"%.2f".format(grandTotalAmount)}",
                                                fontSize = 11.sp,
                                                color = Color.Gray
                                            )
                                            Text(
                                                text = "Balance Due: ₹${"%.2f".format(balanceDue)}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (balanceDue > 0) Color(0xFFE65100) else Color(0xFF2E7D32)
                                            )
                                        }

                                        // Quick Fill Chips
                                        if (grandTotalAmount > 0.0) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                SuggestionChip(
                                                    onClick = {
                                                        payStatus = "Paid"
                                                        partialPaidAmountStr = ""
                                                        partialAmountError = null
                                                    },
                                                    label = { Text("Full Paid (₹${"%.0f".format(grandTotalAmount)})", fontSize = 11.sp) }
                                                )
                                                SuggestionChip(
                                                    onClick = {
                                                        val half = grandTotalAmount * 0.5
                                                        partialPaidAmountStr = String.format(java.util.Locale.US, "%.2f", half).trimEnd('0').trimEnd('.')
                                                        payStatus = "Partially Paid"
                                                        partialAmountError = null
                                                    },
                                                    label = { Text("50% (₹${"%.0f".format(grandTotalAmount * 0.5)})", fontSize = 11.sp) }
                                                )
                                                if (partialPaidAmountStr.isNotEmpty()) {
                                                    SuggestionChip(
                                                        onClick = {
                                                            partialPaidAmountStr = ""
                                                            payStatus = "Pending"
                                                            partialAmountError = null
                                                        },
                                                        label = { Text("Clear (₹0)", fontSize = 11.sp) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Independent Payment Received Date Picker:
                                // - On new sales: defaults to Sale Date.
                                // - On already-Paid edits with no new amount added: defaults to existing payment/sale date.
                                // - On Pending / Partially Paid edits adding new money: defaults to TODAY (applies ONLY to the new delta).
                                val currentEnteredPaid = when (payStatus) {
                                    "Paid" -> grandTotalAmount
                                    else -> partialPaidAmountStr.toDoubleOrNull() ?: 0.0
                                }
                                val oldSessionPaidForEdit = remember(selectedSalesForEdit, sales, allSalesPayments, isEdit) {
                                    if (!isEdit || selectedSalesForEdit == null) 0.0
                                    else {
                                        val sid = selectedSalesForEdit!!.sessionId
                                        if (!sid.isNullOrEmpty()) {
                                            val pmts = allSalesPayments.filter { it.sessionId == sid }
                                            if (pmts.isNotEmpty()) pmts.sumOf { it.amount }
                                            else sales.filter { it.sessionId == sid }.sumOf { it.actualPaidAmount }
                                        } else {
                                            selectedSalesForEdit!!.actualPaidAmount
                                        }
                                    }
                                }
                                val newPaymentDelta = (currentEnteredPaid - oldSessionPaidForEdit).coerceAtLeast(0.0)
                                val isAddingNewPaymentOnEdit = isEdit && newPaymentDelta > 0.01
                                if (currentEnteredPaid > 0.0 || payStatus == "Paid" || payStatus == "Partially Paid") {
                                    val payDateFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                                    val fieldLabel = when {
                                        !isEdit -> "Payment Received Date"
                                        isAddingNewPaymentOnEdit -> "Payment Received Date (New Payment)"
                                        else -> "Payment Received Date"
                                    }
                                    val helperText = when {
                                        !isEdit -> "Defaults to sale date. Tap to change if paid on another day."
                                        isAddingNewPaymentOnEdit && oldSessionPaidForEdit > 0.01 ->
                                            "Previously paid: ₹${"%.2f".format(oldSessionPaidForEdit)} • New payment on ${payDateFmt.format(Date(paymentReceivedDateMillis))}: ₹${"%.2f".format(newPaymentDelta)}"
                                        isAddingNewPaymentOnEdit ->
                                            "Defaults to today. Applies to ₹${"%.2f".format(newPaymentDelta)} received now."
                                        else ->
                                            "Existing payment date preserved. To change an earlier payment's date, use Recorded Payment History below."
                                    }
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        OutlinedTextField(
                                            value = payDateFmt.format(Date(paymentReceivedDateMillis)),
                                            onValueChange = {},
                                            label = { Text(fieldLabel) },
                                            readOnly = true,
                                            supportingText = {
                                                Text(
                                                    text = helperText,
                                                    fontSize = 11.sp
                                                )
                                            },
                                            trailingIcon = {
                                                Icon(Icons.Default.CalendarToday, contentDescription = "Select Payment Received Date")
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("payment_received_date_field")
                                        )
                                        Box(
                                            modifier = Modifier
                                                .matchParentSize()
                                                .clickable {
                                                    val cal = Calendar.getInstance().apply { timeInMillis = paymentReceivedDateMillis }
                                                    DatePickerDialog(
                                                        context,
                                                        { _, y, m, d ->
                                                            cal.set(y, m, d)
                                                            paymentReceivedDateMillis = cal.timeInMillis
                                                            isPaymentDateManuallySet = true
                                                        },
                                                        cal.get(Calendar.YEAR),
                                                        cal.get(Calendar.MONTH),
                                                        cal.get(Calendar.DAY_OF_MONTH)
                                                    ).show()
                                                }
                                        )
                                    }
                                }

                                // Recorded Payment History for this session (Edit mode)
                                val editSessionId = selectedSalesForEdit?.sessionId
                                val sessionPayments = remember(allSalesPayments, editSessionId) {
                                    if (!editSessionId.isNullOrEmpty()) {
                                        allSalesPayments
                                            .filter { it.sessionId == editSessionId }
                                            .sortedBy { it.paymentDate }
                                    } else emptyList()
                                }
                                if (isEdit && sessionPayments.isNotEmpty()) {
                                    val payHistFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Recorded Payment History",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        sessionPayments.forEach { pmt ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "₹${"%.2f".format(pmt.amount)}",
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF4CAF50)
                                                    )
                                                    Text(
                                                        text = "Received on ${payHistFmt.format(Date(pmt.paymentDate))}",
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = {
                                                            val cal = Calendar.getInstance().apply { timeInMillis = pmt.paymentDate }
                                                            DatePickerDialog(
                                                                context,
                                                                { _, y, m, d ->
                                                                    cal.set(y, m, d)
                                                                    viewModel.updateSalesPaymentDate(pmt, cal.timeInMillis)
                                                                    Toast.makeText(context, "Payment date updated", Toast.LENGTH_SHORT).show()
                                                                },
                                                                cal.get(Calendar.YEAR),
                                                                cal.get(Calendar.MONTH),
                                                                cal.get(Calendar.DAY_OF_MONTH)
                                                            ).show()
                                                        },
                                                        modifier = Modifier.testTag("edit_payment_date_${pmt.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.EditCalendar,
                                                            contentDescription = "Edit payment date",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            viewModel.deleteSalesPayment(pmt)
                                                            val remainingPaid = (sessionPayments.sumOf { it.amount } - pmt.amount).coerceAtLeast(0.0)
                                                            if (remainingPaid <= 0.01) {
                                                                payStatus = "Pending"
                                                                partialPaidAmountStr = ""
                                                            } else if (remainingPaid < grandTotalAmount - 0.01) {
                                                                payStatus = "Partially Paid"
                                                                partialPaidAmountStr = String.format(Locale.US, "%.2f", remainingPaid).trimEnd('0').trimEnd('.')
                                                            }
                                                            Toast.makeText(context, "Payment removed", Toast.LENGTH_SHORT).show()
                                                        },
                                                        modifier = Modifier.testTag("delete_payment_${pmt.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.DeleteOutline,
                                                            contentDescription = "Delete payment",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(18.dp)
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

                    item {
                        // Remarks
                        OutlinedTextField(
                            value = remarks,
                            onValueChange = { remarks = it },
                            label = { Text("Remarks (Optional)") },
                            placeholder = { Text("e.g. Next collection Monday, cash paid...") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Save button
                Button(
                    onClick = {
                        var isAllValid = true
                        
                        if (selectedShopNumber.isEmpty()) {
                            shopError = "Please select a store"
                            isAllValid = false
                        } else {
                            shopError = null
                        }

                        // Validate each sale row
                        val validatedItems = saleItems.map { itm ->
                            var prodErr: String? = null
                            var rateErr: String? = null
                            var packErr: String? = null

                            if (itm.productName.isEmpty()) {
                                prodErr = "Product is required"
                                isAllValid = false
                            }

                            val givenVal = itm.packetsGivenStr.toIntOrNull()
                            val returnedVal = itm.packetsReturnedStr.toIntOrNull() ?: 0
                            if (givenVal == null || givenVal < 0) {
                                packErr = "Valid packets count is required"
                                isAllValid = false
                            }

                            val rateVal = itm.ratePerPacketStr.toDoubleOrNull()
                            if (rateVal == null || rateVal < 0) {
                                rateErr = "Valid rate is required"
                                isAllValid = false
                            }

                            itm.copy(
                                productError = prodErr,
                                packetsError = packErr,
                                rateError = rateErr
                            )
                        }

                        saleItems = validatedItems

                        val enteredPartial = partialPaidAmountStr.toDoubleOrNull()
                        if (enteredPartial != null && grandTotalAmount > 0 && enteredPartial > grandTotalAmount) {
                            partialAmountError = "Cannot enter more than total amount (₹${"%.2f".format(grandTotalAmount)})"
                            isAllValid = false
                        }

                        if (isAllValid) {
                            // Generate or reuse Sales Session ID
                            val sessionId = selectedSalesForEdit?.sessionId 
                                ?: ("SESS_" + java.util.UUID.randomUUID().toString().substring(0, 8).uppercase())

                            val effectiveSessionPaid = when (payStatus) {
                                "Paid" -> grandTotalAmount
                                "Partially Paid" -> (enteredPartial ?: 0.0).coerceIn(0.0, grandTotalAmount)
                                "Pending" -> (enteredPartial ?: 0.0).coerceIn(0.0, grandTotalAmount)
                                else -> grandTotalAmount
                            }

                            val finalStatus = if (grandTotalAmount > 0 && effectiveSessionPaid >= grandTotalAmount) {
                                "Paid"
                            } else {
                                payStatus
                            }

                            val salesToInsert = saleItems.map { itm ->
                                val givenVal = itm.packetsGivenStr.toInt()
                                val returnedVal = itm.packetsReturnedStr.toIntOrNull() ?: 0
                                val finalSold = givenVal - returnedVal
                                val rateVal = itm.ratePerPacketStr.toDouble()
                                val finalTotal = finalSold * rateVal
                                
                                val isDyn = viewModel.isDynamicProfitEnabled.value
                                val productObj = products.find { it.productName.equals(itm.productName, ignoreCase = true) }
                                var finalProductionCost = itm.productionCostUsed
                                if (productObj != null) {
                                    val pricesForProd = viewModel.allPrices.value.filter { it.productId == productObj.id }
                                    val priceObj = pricesForProd.find { Math.abs(it.sellingPrice - rateVal) < 0.01 }
                                    val refPrice = priceObj ?: pricesForProd.firstOrNull()
                                    val configuredProfit = refPrice?.profitPerPacket ?: 0.0

                                    finalProductionCost = if (isDyn) {
                                        val saleDateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(entryDateMillis))
                                        val applicableCalc = if (priceObj != null) {
                                            viewModel.allCostCalculations.value
                                                .filter { it.productPriceId == priceObj.priceId && it.calculationDate <= saleDateStr }
                                                .maxByOrNull { it.calculationDate }
                                        } else {
                                            val priceIds = pricesForProd.map { it.priceId }
                                            if (priceIds.isNotEmpty()) {
                                                viewModel.allCostCalculations.value
                                                    .filter { it.productPriceId in priceIds && it.calculationDate <= saleDateStr }
                                                    .maxByOrNull { it.calculationDate }
                                            } else null
                                        }
                                        
                                        if (applicableCalc != null) {
                                            viewModel.calculateDynamicProductionCost(
                                                calc = applicableCalc,
                                                saleDateStr = saleDateStr,
                                                allCalculationItemsList = viewModel.allCalculationItems.value,
                                                purchasesList = viewModel.allIngredientPurchases.value
                                            )
                                        } else {
                                            rateVal - configuredProfit
                                        }
                                    } else {
                                        rateVal - configuredProfit
                                    }
                                }
                                val costUsed = finalProductionCost ?: 0.0
                                val finalProfitPerUnit = rateVal - costUsed
                                val finalProfitTotal = finalSold * finalProfitPerUnit

                                val itemPaid = if (grandTotalAmount > 0) {
                                    (finalTotal / grandTotalAmount) * effectiveSessionPaid
                                } else {
                                    0.0
                                }

                                SalesEntry(
                                    id = itm.dbId,
                                    entryDate = entryDateMillis,
                                    shopNumber = selectedShopNumber,
                                    shopName = currentShopObj?.storeName ?: "",
                                    locationNumber = currentShopObj?.locationNumber ?: "",
                                    productName = itm.productName,
                                    packetsGiven = givenVal,
                                    packetsReturned = returnedVal,
                                    packetsSold = finalSold,
                                    ratePerPacket = rateVal,
                                    totalAmount = finalTotal,
                                    profitPerPacket = finalProfitPerUnit,
                                    totalProfit = finalProfitTotal,
                                    status = finalStatus,
                                    paymentReceivedDate = if (itemPaid > 0.0) paymentReceivedDateMillis else null,
                                    paidAmount = itemPaid,
                                    remarks = remarks.trim().ifEmpty { null },
                                    sessionId = sessionId,
                                    originalPacketRate = itm.originalPacketRate,
                                    customSellingPrice = itm.customSellingPrice,
                                    productionCostUsed = costUsed
                                )
                            }

                            // If we are in edit mode, delete the previous entries of the session (and legacy non-session ID too)
                            val legacyIdToDelete = if (selectedSalesForEdit != null && selectedSalesForEdit?.sessionId.isNullOrEmpty()) {
                                selectedSalesForEdit?.id
                            } else {
                                null
                            }
                            
                            val oldSessionId = selectedSalesForEdit?.sessionId

                            viewModel.saveSalesSession(
                                salesList = salesToInsert,
                                oldSessionId = oldSessionId,
                                legacyIdToDelete = legacyIdToDelete,
                                paymentDateMillis = paymentReceivedDateMillis
                            )
                            
                            if (isEdit) {
                                Toast.makeText(context, "Sales log updated", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Sales logged successfully", Toast.LENGTH_SHORT).show()
                            }
                            showAddEditScreen = false
                            selectedSalesForEdit = null
                            isQuickAddMode = false
                            scrollToTopTrigger++
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_sales_button")
                ) {
                    Text("Save Sales Entry", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }

    // --- Excel Import Progress Dialog ---
    if (isImporting) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Importing Sales Logs") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(8.dp)
                ) {
                    CircularProgressIndicator()
                    Text("Reading spreadsheet and validating sales entries...")
                }
            }
        )
    }

    // --- Excel Import Summary Dialog ---
    if (importSummary != null && importSummary!!.type == com.example.utils.Exporter.ImportType.SALES) {
        val summary = importSummary!!
        AlertDialog(
            onDismissRequest = { viewModel.clearImportSummary() },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (summary.skippedRows > 0) Icons.Default.Warning else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (summary.skippedRows > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text("Import Summary", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Text("The spreadsheet import has completed. Here are the details:")
                    
                    HorizontalDivider()
                    
                    SummaryRow(label = "Total Candidate Rows:", value = "${summary.totalRows}")
                    SummaryRow(label = "Successfully Imported:", value = "${summary.successfullyImported}", color = MaterialTheme.colorScheme.primary)
                    SummaryRow(label = "Updated Records:", value = "${summary.updatedRecordsCount}")
                    SummaryRow(label = "Skipped Rows (Total):", value = "${summary.skippedRows}", color = if (summary.skippedRows > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Skipped Details:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    
                    SummaryRow(label = "• Duplicate Records:", value = "${summary.duplicateRecordsCount}")
                    SummaryRow(label = "• Invalid Shop Numbers:", value = "${summary.invalidShopNumbersCount}")
                    SummaryRow(label = "• Invalid Products:", value = "${summary.invalidProductsCount}")
                    SummaryRow(label = "• Failed / Invalid Rows:", value = "${summary.failedRowsCount}")
                    
                    if (summary.errorReportFile != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Some rows could not be imported. Download/Share the Error Report to review and correct them.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (summary.errorReportFile != null) {
                        Button(
                            onClick = {
                                Exporter.shareFile(context, summary.errorReportFile, "Sales Import Error Report")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1.5f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Download Report", fontSize = 11.sp)
                        }
                    }
                    
                    Button(
                        onClick = { viewModel.clearImportSummary() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Close")
                    }
                }
            }
        )
    }

    if (showValidationReportDialog) {
        ValidationReportDialog(
            validationErrors = validationErrors,
            onDismiss = { showValidationReportDialog = false },
            onRecalculate = { saleId -> viewModel.recalculateSalesRecord(saleId) },
            viewModel = viewModel
        )
    }

    if (selectedTabForComparison != null) {
        val pricesState by viewModel.allPrices.collectAsStateWithLifecycle()
        val calcsState by viewModel.allCostCalculations.collectAsStateWithLifecycle()
        DetailedComparisonDialog(
            filteredSales = filteredSales,
            initialTab = selectedTabForComparison!!,
            onDismiss = { selectedTabForComparison = null },
            products = products,
            prices = pricesState,
            calculations = calcsState
        )
    }
}

private @Composable
fun SummaryRow(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
fun SalesCard(
    sale: SalesEntry,
    sessionPayments: List<com.example.data.SalesPayment> = emptyList(),
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onNavigateToShop: () -> Unit
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val formattedDate = remember(sale.entryDate) { sale.entryDateFormatted }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sale.shopName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$formattedDate • Route: ${sale.locationNumber}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onNavigateToShop,
                        modifier = Modifier.testTag("navigate_to_shop_button_${sale.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = "Navigate to Shop",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Transaction Details
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Product", fontSize = 11.sp, color = Color.Gray)
                    Text(sale.productName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Given/Ret", fontSize = 11.sp, color = Color.Gray)
                    Text("${sale.packetsGiven} / ${sale.packetsReturned}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Sold (Packets)", fontSize = 11.sp, color = Color.Gray)
                    Text("${sale.packetsSold} sold", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Pricing details & Pay Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column {
                            Text("Total Amount", fontSize = 11.sp, color = Color.Gray)
                            Text("₹${"%.2f".format(sale.totalAmount)}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Column {
                            Text("Est. Profit", fontSize = 11.sp, color = Color.Gray)
                            Text("₹${"%.2f".format(sale.totalProfit)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF2E7D32))
                        }
                    }
                }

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
                        .background(badgeColor, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = sale.status,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }
            }

            if (sale.status == "Partially Paid" || (sale.status == "Pending" && sale.actualPaidAmount > 0.0)) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Paid: ₹${"%.2f".format(sale.actualPaidAmount)}",
                        fontSize = 11.sp,
                        color = Color(0xFF4CAF50),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Balance: ₹${"%.2f".format(sale.pendingBalanceAmount)}",
                        fontSize = 11.sp,
                        color = Color(0xFFE65100),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (sessionPayments.size > 1) {
                val shortFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
                val summary = sessionPayments.joinToString(", ") { p ->
                    "₹${"%.0f".format(p.amount)} (${shortFmt.format(Date(p.paymentDate))})"
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Payments: $summary",
                    fontSize = 10.sp,
                    color = Color(0xFF4CAF50),
                    fontWeight = FontWeight.Medium
                )
            } else if (sale.paymentReceivedDate != null && sale.actualPaidAmount > 0.0) {
                val saleDayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(sale.entryDate))
                val payDayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(sale.paymentReceivedDate))
                if (saleDayStr != payDayStr) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Payment received on: ${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(sale.paymentReceivedDate))}",
                        fontSize = 10.sp,
                        color = Color(0xFF4CAF50),
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (!sale.remarks.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Remarks: ${sale.remarks}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            AnimatedVisibility(visible = showDeleteConfirm) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .background(
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(8.dp)
                ) {
                    Text(
                        text = "Are you sure you want to delete this sales log entry? Calculations will adjust instantly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showDeleteConfirm = false }) {
                            Text("Cancel", fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                onDelete()
                                showDeleteConfirm = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.padding(start = 8.dp)
                        ) {
                            Text("Delete", fontSize = 12.sp, color = MaterialTheme.colorScheme.onError)
                        }
                    }
                }
            }
        }
    }
}

data class SaleItemState(
    val id: String = java.util.UUID.randomUUID().toString(),
    val dbId: Int = 0,
    val productName: String = "",
    val ratePerPacketStr: String = "",
    val packetsGivenStr: String = "",
    val packetsReturnedStr: String = "",
    val customProfitStr: String = "",
    val isCustomRate: Boolean = false,
    val isProfitOverridden: Boolean = false,
    val productError: String? = null,
    val rateError: String? = null,
    val packetsError: String? = null,
    val originalPacketRate: Double? = null,
    val customSellingPrice: Double? = null,
    val productionCostUsed: Double? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleItemRow(
    item: SaleItemState,
    products: List<com.example.data.ProductMaster>,
    viewModel: AppViewModel,
    saleDate: Long,
    onItemChange: (SaleItemState) -> Unit,
    onRemove: () -> Unit,
    showRemoveButton: Boolean
) {
    val currentProductObj = remember(item.productName, products) {
        products.firstOrNull { it.productName == item.productName }
    }
    
    val isDynamicProfitEnabled by viewModel.isDynamicProfitEnabled.collectAsStateWithLifecycle()
    val calculations by viewModel.allCostCalculations.collectAsStateWithLifecycle()
    val allCalculationItems by viewModel.allCalculationItems.collectAsStateWithLifecycle()
    val allIngredientPurchases by viewModel.allIngredientPurchases.collectAsStateWithLifecycle()
    
    var availablePrices by remember { mutableStateOf<List<com.example.data.ProductPrice>>(emptyList()) }
    
    LaunchedEffect(saleDate, isDynamicProfitEnabled, item.ratePerPacketStr, item.productName, availablePrices, calculations, allCalculationItems, allIngredientPurchases, item.originalPacketRate) {
        if (item.productName.isNotEmpty() && availablePrices.isNotEmpty()) {
            val sellingPrice = item.ratePerPacketStr.toDoubleOrNull() ?: 0.0
            
            val priceObj = if (item.originalPacketRate != null) {
                availablePrices.find { Math.abs(it.sellingPrice - item.originalPacketRate) < 0.01 }
            } else {
                availablePrices.find { Math.abs(it.sellingPrice - sellingPrice) < 0.01 }
            } ?: availablePrices.firstOrNull()
            
            val configuredProfit = priceObj?.profitPerPacket ?: 0.0
            
            val (productionCost, finalProfit) = if (isDynamicProfitEnabled && priceObj != null) {
                val saleDateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(saleDate))
                val applicableCalc = calculations
                    .filter { 
                        (it.productPriceId == priceObj.priceId || (Math.abs(it.sellingPriceSnapshot - priceObj.sellingPrice) < 0.01 && !availablePrices.any { p -> p.priceId == it.productPriceId })) && 
                        it.calculationDate <= saleDateStr 
                    }
                    .maxByOrNull { it.calculationDate }
                
                if (applicableCalc != null) {
                    val pc = viewModel.calculateDynamicProductionCost(
                        calc = applicableCalc,
                        saleDateStr = saleDateStr,
                        allCalculationItemsList = allCalculationItems,
                        purchasesList = allIngredientPurchases
                    )
                    val pf = sellingPrice - pc
                    Pair(pc, pf)
                } else {
                    val pc = priceObj.sellingPrice - configuredProfit
                    val pf = sellingPrice - pc
                    Pair(pc, pf)
                }
            } else {
                val pc = priceObj?.let { it.sellingPrice - configuredProfit } ?: 0.0
                val pf = sellingPrice - pc
                Pair(pc, pf)
            }

            val formattedProfit = String.format(java.util.Locale.US, "%.2f", finalProfit)
            
            if ((item.customProfitStr != formattedProfit || item.productionCostUsed != productionCost) && item.ratePerPacketStr.isNotEmpty()) {
                onItemChange(item.copy(
                    customProfitStr = formattedProfit,
                    productionCostUsed = productionCost
                ))
            }
        }
    }
    
    LaunchedEffect(currentProductObj, isDynamicProfitEnabled, calculations) {
        if (currentProductObj != null) {
            viewModel.getPricesForProduct(currentProductObj.id).collect { prices ->
                availablePrices = prices
                
                // If this is an existing DB row, check if its rate matches one of the prices.
                // If not, set isCustomRate to true so the custom price/profit fields are visible.
                if (item.ratePerPacketStr.isNotEmpty() && item.dbId != 0 && !item.isCustomRate) {
                    val matchingPrice = prices.find { it.sellingPrice.toString() == item.ratePerPacketStr }
                    if (matchingPrice == null) {
                        onItemChange(item.copy(isCustomRate = true))
                    }
                }
            }
        }
    }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        Icons.Default.ShoppingBag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Sale Item",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (showRemoveButton) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Remove item",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            
            // Product Selector Dropdown
            var prodExpanded by remember { mutableStateOf(false) }
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = item.productName.ifEmpty { "Select Product" },
                    onValueChange = {},
                    label = { Text("Snack Product*") },
                    readOnly = true,
                    trailingIcon = {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    },
                    isError = item.productError != null,
                    supportingText = item.productError?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { prodExpanded = true }
                )
                DropdownMenu(
                    expanded = prodExpanded,
                    onDismissRequest = { prodExpanded = false },
                    properties = PopupProperties(focusable = true),
                    modifier = Modifier.fillMaxWidth(0.85f)
                ) {
                    products.forEach { p ->
                        DropdownMenuItem(
                            text = { Text(p.productName) },
                            onClick = {
                                prodExpanded = false
                                onItemChange(item.copy(
                                    productName = p.productName,
                                    ratePerPacketStr = "",
                                    customProfitStr = "",
                                    isCustomRate = false,
                                    productError = null,
                                    rateError = null
                                ))
                            }
                        )
                    }
                }
            }
            
            // Packets Given and Returned Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = item.packetsGivenStr,
                    onValueChange = {
                        onItemChange(item.copy(
                            packetsGivenStr = it,
                            packetsError = null
                        ))
                    },
                    label = { Text("Packets Given*") },
                    placeholder = { Text("e.g. 50") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = item.packetsError != null,
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )

                OutlinedTextField(
                    value = item.packetsReturnedStr,
                    onValueChange = {
                        onItemChange(item.copy(
                            packetsReturnedStr = it,
                            packetsError = null
                        ))
                    },
                    label = { Text("Packets Returned") },
                    placeholder = { Text("e.g. 2") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
            
            if (item.packetsError != null) {
                Text(
                    text = item.packetsError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            // Rate per packet selection (dropdown + custom inputs)
            var rateMenuExpanded by remember { mutableStateOf(false) }
            val isCustomRate = item.isCustomRate
            var showCustomPriceDialog by remember { mutableStateOf(false) }

            if (showCustomPriceDialog) {
                var selectedVariant by remember { mutableStateOf<com.example.data.ProductPrice?>(
                    item.originalPacketRate?.let { rate -> availablePrices.find { it.sellingPrice == rate } } ?: availablePrices.firstOrNull()
                ) }
                var customPriceInput by remember { mutableStateOf(item.customSellingPrice?.toString() ?: item.ratePerPacketStr) }
                var errorText by remember { mutableStateOf<String?>(null) }

                AlertDialog(
                    onDismissRequest = { showCustomPriceDialog = false },
                    title = { Text("Configure Custom Price", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                "Step 1: Choose Packet Rate Variant",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            
                            if (availablePrices.isEmpty()) {
                                Text(
                                    "No price variants configured for this product. Please add them first.",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    availablePrices.forEach { price ->
                                        val rateInt = price.sellingPrice.toInt()
                                        val rateFormatted = if (price.sellingPrice % 1.0 == 0.0) "$rateInt" else "${price.sellingPrice}"
                                        val isSelected = selectedVariant?.priceId == price.priceId
                                        
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedVariant = price },
                                            shape = MaterialTheme.shapes.small,
                                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                RadioButton(
                                                    selected = isSelected,
                                                    onClick = { selectedVariant = price }
                                                )
                                                Text(
                                                    "₹$rateFormatted Packet",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (selectedVariant != null) {
                                val variant = selectedVariant!!
                                val saleDateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(saleDate))
                                val latestCalcForVariant = if (isDynamicProfitEnabled) {
                                    calculations
                                        .filter { 
                                            (it.productPriceId == variant.priceId || (Math.abs(it.sellingPriceSnapshot - variant.sellingPrice) < 0.01 && !availablePrices.any { p -> p.priceId == it.productPriceId })) && 
                                            it.calculationDate <= saleDateStr 
                                        }
                                        .maxByOrNull { it.calculationDate }
                                } else null
                                
                                val variantProductionCost = if (latestCalcForVariant != null) {
                                    viewModel.calculateDynamicProductionCost(
                                        calc = latestCalcForVariant,
                                        saleDateStr = saleDateStr,
                                        allCalculationItemsList = allCalculationItems,
                                        purchasesList = allIngredientPurchases
                                    )
                                } else {
                                    variant.sellingPrice - variant.profitPerPacket
                                }

                                Text(
                                    "Step 2: Enter Custom Selling Price",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 8.dp)
                                )

                                OutlinedTextField(
                                    value = customPriceInput,
                                    onValueChange = {
                                        customPriceInput = it
                                        errorText = null
                                    },
                                    label = { Text("Custom Selling Price (₹)") },
                                    placeholder = { Text("e.g. 3.50") },
                                    isError = errorText != null,
                                    supportingText = errorText?.let { { Text(it) } },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                // Real-time computations
                                val enteredPrice = customPriceInput.toDoubleOrNull() ?: 0.0
                                val computedProfit = enteredPrice - variantProductionCost
                                
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Production Cost:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("₹${String.format(Locale.US, "%.2f", variantProductionCost)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Calculated Profit:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            val profitColor = if (computedProfit >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                            Text("₹${String.format(Locale.US, "%.2f", computedProfit)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = profitColor)
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val variant = selectedVariant
                                if (variant == null) {
                                    errorText = "Please select a packet rate variant first."
                                    return@TextButton
                                }
                                val priceDouble = customPriceInput.toDoubleOrNull()
                                if (priceDouble == null || priceDouble <= 0.0) {
                                    errorText = "Please enter a valid selling price greater than 0."
                                    return@TextButton
                                }

                                // Calculate production cost
                                val saleDateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(saleDate))
                                val latestCalcForVariant = if (isDynamicProfitEnabled) {
                                    calculations
                                        .filter { 
                                            (it.productPriceId == variant.priceId || (Math.abs(it.sellingPriceSnapshot - variant.sellingPrice) < 0.01 && !availablePrices.any { p -> p.priceId == it.productPriceId })) && 
                                            it.calculationDate <= saleDateStr 
                                        }
                                        .maxByOrNull { it.calculationDate }
                                } else null
                                
                                val variantProductionCost = if (latestCalcForVariant != null) {
                                    viewModel.calculateDynamicProductionCost(
                                        calc = latestCalcForVariant,
                                        saleDateStr = saleDateStr,
                                        allCalculationItemsList = allCalculationItems,
                                        purchasesList = allIngredientPurchases
                                    )
                                } else {
                                    variant.sellingPrice - variant.profitPerPacket
                                }

                                val calculatedProfit = priceDouble - variantProductionCost

                                onItemChange(item.copy(
                                    ratePerPacketStr = customPriceInput,
                                    customProfitStr = String.format(Locale.US, "%.2f", calculatedProfit),
                                    isCustomRate = true,
                                    isProfitOverridden = true,
                                    originalPacketRate = variant.sellingPrice,
                                    customSellingPrice = priceDouble,
                                    productionCostUsed = variantProductionCost,
                                    rateError = null
                                ))
                                showCustomPriceDialog = false
                            }
                        ) {
                            Text("OK")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCustomPriceDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val selectedRateText = if (isCustomRate) {
                    if (item.originalPacketRate != null) {
                        val rateInt = item.originalPacketRate.toInt()
                        val rateFormatted = if (item.originalPacketRate % 1.0 == 0.0) "$rateInt" else "${item.originalPacketRate}"
                        "Custom Price (₹$rateFormatted Packet)"
                    } else {
                        "Custom Price"
                    }
                } else {
                    availablePrices.find { it.sellingPrice.toString() == item.ratePerPacketStr }?.let { "₹${it.sellingPrice}" } ?: "Select Rate"
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedRateText,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Rate Per Packet*") },
                        trailingIcon = {
                            Icon(
                                imageVector = if (rateMenuExpanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                contentDescription = if (rateMenuExpanded) "Close rate menu" else "Open rate menu"
                            )
                        },
                        isError = item.rateError != null,
                        supportingText = item.rateError?.let { { Text(it) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rate_per_packet_field")
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { rateMenuExpanded = true }
                            .testTag("rate_per_packet_click_overlay")
                    )
                    DropdownMenu(
                        expanded = rateMenuExpanded,
                        onDismissRequest = { rateMenuExpanded = false },
                        properties = PopupProperties(focusable = true),
                        modifier = Modifier.fillMaxWidth(0.85f)
                    ) {
                        availablePrices.forEach { price ->
                            val standardProdCost = price.sellingPrice - price.profitPerPacket
                            val dynamicCalc = if (isDynamicProfitEnabled) {
                                val saleDateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(saleDate))
                                calculations
                                    .filter {
                                        (it.productPriceId == price.priceId || (Math.abs(it.sellingPriceSnapshot - price.sellingPrice) < 0.01 && !availablePrices.any { p -> p.priceId == it.productPriceId })) &&
                                        it.calculationDate <= saleDateStr
                                    }
                                    .maxByOrNull { it.calculationDate }
                            } else null

                            val prodCostToUse = if (dynamicCalc != null) {
                                val saleDateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(saleDate))
                                viewModel.calculateDynamicProductionCost(
                                    calc = dynamicCalc,
                                    saleDateStr = saleDateStr,
                                    allCalculationItemsList = allCalculationItems,
                                    purchasesList = allIngredientPurchases
                                )
                            } else standardProdCost

                            val dynamicProfitOpt = if (isDynamicProfitEnabled && dynamicCalc != null) {
                                price.sellingPrice - prodCostToUse
                            } else null
                            val profitToUse = dynamicProfitOpt ?: price.profitPerPacket
                            val labelSuffix = if (dynamicProfitOpt != null) " (Dynamic Profit: ₹${String.format("%.2f", dynamicProfitOpt)})" else " (Profit: ₹${price.profitPerPacket})"

                            DropdownMenuItem(
                                text = { Text("₹${price.sellingPrice}$labelSuffix") },
                                onClick = {
                                    rateMenuExpanded = false
                                    onItemChange(item.copy(
                                        ratePerPacketStr = price.sellingPrice.toString(),
                                        customProfitStr = String.format(Locale.US, "%.2f", profitToUse),
                                        isCustomRate = false,
                                        originalPacketRate = null,
                                        customSellingPrice = null,
                                        productionCostUsed = prodCostToUse,
                                        rateError = null
                                    ))
                                },
                                modifier = Modifier.testTag("rate_option_${price.priceId}")
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Custom Price") },
                            onClick = {
                                rateMenuExpanded = false
                                showCustomPriceDialog = true
                            },
                            modifier = Modifier.testTag("rate_option_custom")
                        )
                    }
                }

                if (isCustomRate) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = item.ratePerPacketStr,
                            onValueChange = {
                                if (item.originalPacketRate != null) {
                                    val newPrice = it.toDoubleOrNull() ?: 0.0
                                    val prodCost = item.productionCostUsed ?: 0.0
                                    val calculatedProfit = newPrice - prodCost
                                    onItemChange(item.copy(
                                        ratePerPacketStr = it,
                                        customSellingPrice = it.toDoubleOrNull(),
                                        customProfitStr = String.format(Locale.US, "%.2f", calculatedProfit),
                                        rateError = null,
                                        isProfitOverridden = true
                                    ))
                                } else {
                                    onItemChange(item.copy(
                                        ratePerPacketStr = it,
                                        rateError = null,
                                        isProfitOverridden = false // Reset override to trigger automatic recalculation
                                    ))
                                }
                            },
                            label = { Text("Selling Price*") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = item.customProfitStr,
                            onValueChange = {
                                onItemChange(item.copy(
                                    customProfitStr = it,
                                    isProfitOverridden = true // Set override to preserve manual input
                                ))
                            },
                            label = { Text("Profit*") },
                            readOnly = item.originalPacketRate != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
            }
            
            // Row Level Calculations
            val givenCount = item.packetsGivenStr.toIntOrNull() ?: 0
            val returnedCount = item.packetsReturnedStr.toIntOrNull() ?: 0
            val soldCalculated = givenCount - returnedCount
            
            val liveRate = item.ratePerPacketStr.toDoubleOrNull() ?: 0.0
            val totalAmountCalculated = soldCalculated * liveRate
            
            val liveProfitPerPacket = item.customProfitStr.toDoubleOrNull() ?: 0.0
            val totalProfitCalculated = soldCalculated * liveProfitPerPacket
            
            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.Start) {
                    Text("Sold", style = MaterialTheme.typography.bodySmall, color = Color.Gray, fontSize = 10.sp)
                    Text("$soldCalculated", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Amount", style = MaterialTheme.typography.bodySmall, color = Color.Gray, fontSize = 10.sp)
                    Text("₹${"%.2f".format(totalAmountCalculated)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Production Cost", style = MaterialTheme.typography.bodySmall, color = Color.Gray, fontSize = 10.sp)
                    val pCost = item.productionCostUsed ?: 0.0
                    Text("₹${"%.2f".format(soldCalculated * pCost)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Profit", style = MaterialTheme.typography.bodySmall, color = Color.Gray, fontSize = 10.sp)
                    val profitColor = if (totalProfitCalculated >= 0) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
                    Text("₹${"%.2f".format(totalProfitCalculated)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = profitColor)
                }
            }
        }
    }
}

private data class ReceivedPaymentBreakdownItem(
    val shopName: String,
    val productSummary: String,
    val saleDateMillis: Long,
    val paymentDateMillis: Long,
    val saleTotalAmount: Double,
    val receivedAmount: Double,
    val realizedProfit: Double,
    val realizedProductionCost: Double
)

@Composable
private fun SalesSummaryCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .height(68.dp)
            .let { if (onClick != null) it.clickable { onClick() } else it },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(contentColor.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = contentColor.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrEmpty()) {
                    Text(
                        text = subtitle,
                        fontSize = 8.5.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = contentColor.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValidationReportDialog(
    validationErrors: List<SalesValidationError>,
    onDismiss: () -> Unit,
    onRecalculate: (Int) -> Unit,
    viewModel: AppViewModel
) {
    val editingSaleForCorrection = remember { mutableStateOf<SalesValidationError?>(null) }
    val context = LocalContext.current

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    "Issue Report Screen",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                            navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            ) { paddingValues ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (validationErrors.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Success",
                                    tint = Color(0xFF2E7D32),
                                    modifier = Modifier.size(64.dp)
                                )
                                Text(
                                    "All caught up! No validation issues detected.",
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Found ${validationErrors.size} active validation issues that require attention.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(validationErrors, key = { err ->
                                val key = when {
                                    err.isExcelError -> "excel_${err.id}"
                                    err.issueType == "Profit Greater Than Selling Amount" -> "sale_${err.id}_profit_gt"
                                    err.issueType == "Negative Profit" -> "sale_${err.id}_negative"
                                    err.issueType == "Zero Profit" -> "sale_${err.id}_zero"
                                    err.issueType == "Duplicate Records" -> "sale_${err.id}_duplicate"
                                    else -> "sale_${err.id}_unknown"
                                }
                                key
                            }) { error ->
                                val issueKey = when {
                                    error.isExcelError -> "excel_${error.id}"
                                    error.issueType == "Profit Greater Than Selling Amount" -> "sale_${error.id}_profit_gt"
                                    error.issueType == "Negative Profit" -> "sale_${error.id}_negative"
                                    error.issueType == "Zero Profit" -> "sale_${error.id}_zero"
                                    error.issueType == "Duplicate Records" -> "sale_${error.id}_duplicate"
                                    else -> "sale_${error.id}_unknown"
                                }

                                val formattedDate = try {
                                    java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(java.util.Date(error.entryDate))
                                } catch (e: Exception) {
                                    "N/A"
                                }

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    ),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    border = androidx.compose.foundation.BorderStroke(
                                        width = 1.dp,
                                        color = if (error.isExcelError) MaterialTheme.colorScheme.error.copy(alpha = 0.3f) else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        // Header Row: Issue Type (Badge)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (error.isExcelError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                                modifier = Modifier.padding(bottom = 4.dp)
                                            ) {
                                                Text(
                                                    text = error.issueType ?: "Validation Issue",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (error.isExcelError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }

                                            Text(
                                                text = formattedDate,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                        // Fields Section
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row {
                                                Text("Shop Name: ", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(110.dp))
                                                Text(error.shopName, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                            }
                                            Row {
                                                Text("Product Name: ", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(110.dp))
                                                Text(error.productName, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                            }
                                            if (!error.isExcelError) {
                                                Row {
                                                    Text("Sale Date: ", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(110.dp))
                                                    Text(formattedDate, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                                }
                                            }
                                        }

                                        // Detailed Description
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("Detailed Description:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                            Text(
                                                text = error.detailedDescription ?: (error.problems.firstOrNull() ?: "An error occurred with this sales entry."),
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        // Suggested Fix
                                        error.suggestedFix?.let { fix ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.Top,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Info,
                                                        contentDescription = "Suggested Fix",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Column {
                                                        Text("Suggested Fix:", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                                        Text(fix, fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                                    }
                                                }
                                            }
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                        // Actions Row
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Left-aligned context-specific actions (Correct/Edit & Recalculate)
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (!error.isExcelError) {
                                                    OutlinedButton(
                                                        onClick = { editingSaleForCorrection.value = error },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                        modifier = Modifier.height(34.dp)
                                                    ) {
                                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Correct / Edit", fontSize = 11.sp)
                                                    }

                                                    val requiresRecalculate = error.issueType in listOf(
                                                        "Profit Greater Than Selling Amount",
                                                        "Negative Profit",
                                                        "Zero Profit"
                                                    )
                                                    if (requiresRecalculate) {
                                                        Button(
                                                            onClick = { onRecalculate(error.id) },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                            modifier = Modifier.height(34.dp)
                                                        ) {
                                                            Text("Recalculate", fontSize = 11.sp)
                                                        }
                                                    }
                                                }
                                            }

                                            // Right-aligned generic dismissal actions (Not an Issue & Solved)
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.dismissIssue(issueKey)
                                                    Toast.makeText(context, "Dismissed: Not an Issue", Toast.LENGTH_SHORT).show()
                                                },
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.height(34.dp)
                                            ) {
                                                Text("Not an Issue", fontSize = 11.sp)
                                            }

                                            Button(
                                                onClick = {
                                                    viewModel.dismissIssue(issueKey)
                                                    Toast.makeText(context, "Issue marked as Solved", Toast.LENGTH_SHORT).show()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                modifier = Modifier.height(34.dp)
                                            ) {
                                                Text("Solved", fontSize = 11.sp)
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
    }

    if (editingSaleForCorrection.value != null) {
        val errorItem = editingSaleForCorrection.value!!
        CorrectRecordDialog(
            sale = errorItem.saleEntry,
            onDismiss = { editingSaleForCorrection.value = null },
            onSave = { given, returned, rate ->
                viewModel.recalculateSalesRecord(errorItem.id, given, returned, rate)
                editingSaleForCorrection.value = null
            },
            viewModel = viewModel
        )
    }
}

@Composable
fun CorrectRecordDialog(
    sale: SalesEntry,
    onDismiss: () -> Unit,
    onSave: (given: Int, returned: Int, rate: Double) -> Unit,
    viewModel: AppViewModel
) {
    var givenStr by remember { mutableStateOf(sale.packetsGiven.toString()) }
    var returnedStr by remember { mutableStateOf(sale.packetsReturned.toString()) }
    var rateStr by remember { mutableStateOf(sale.ratePerPacket.toString()) }
    
    var errorMsg by remember { mutableStateOf<String?>(null) }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Correct Record: ${sale.shopName}", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Correct entry details for ${sale.productName}:", fontSize = 11.sp, color = Color.Gray)
                
                OutlinedTextField(
                    value = givenStr,
                    onValueChange = { givenStr = it },
                    label = { Text("Packets Given", fontSize = 12.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = returnedStr,
                    onValueChange = { returnedStr = it },
                    label = { Text("Packets Returned", fontSize = 12.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rateStr,
                    onValueChange = { rateStr = it },
                    label = { Text("Selling Price (₹)", fontSize = 12.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(onClick = {
                val givenVal = givenStr.toIntOrNull()
                val returnedVal = returnedStr.toIntOrNull() ?: 0
                val rateVal = rateStr.toDoubleOrNull()
                
                if (givenVal == null || givenVal < 0) {
                    errorMsg = "Please enter a valid non-negative number for Given Packets"
                } else if (returnedVal < 0) {
                    errorMsg = "Returned packets cannot be negative"
                } else if (rateVal == null || rateVal < 0) {
                    errorMsg = "Please enter a valid Selling Price"
                } else {
                    onSave(givenVal, returnedVal, rateVal)
                }
            }) {
                Text("Save & Recalculate")
            }
        }
    )
}

@Composable
fun getComparisonColor(value: Double, isCost: Boolean = false): Color {
    val diff = if (isCost) -value else value
    return when {
        diff > 0.05 -> Color(0xFF2E7D32) // Green: Better Profit, Lower Cost
        diff < -0.05 -> Color(0xFFC62828) // Red: Higher Cost, Lower Profit
        Math.abs(diff) <= 0.05 && Math.abs(diff) > 0.0 -> Color(0xFFEF6C00) // Orange: Small Difference
        else -> Color.Gray // Grey: No Difference
    }
}

@Composable
fun DetailedComparisonDialog(
    filteredSales: List<SalesEntry>,
    initialTab: String,
    onDismiss: () -> Unit,
    products: List<ProductMaster>,
    prices: List<ProductPrice>,
    calculations: List<CostCalculation>
) {
    var activeTab by remember { mutableStateOf(initialTab) }
    
    val prods = products
    val allPrices = prices
    val allCalcs = calculations
    
    var totalSales = 0.0
    var totalPackets = 0
    var dynamicProductionCost = 0.0
    var normalProductionCost = 0.0
    var dynamicProfit = 0.0
    var normalProfit = 0.0
    
    filteredSales.forEach { sale ->
        val product = prods.firstOrNull { it.productName.equals(sale.productName, ignoreCase = true) }
        val productPrices = product?.let { p -> allPrices.filter { it.productId == p.id } } ?: emptyList()
        val priceObj = product?.let { p ->
            allPrices.firstOrNull { it.productId == p.id && Math.abs(it.sellingPrice - sale.ratePerPacket) < 0.01 }
        }
        val priceIds = productPrices.map { it.priceId }
        val saleDateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(sale.entryDate))
        
        val applicableCalc = if (priceIds.isNotEmpty()) {
            if (priceObj != null) {
                allCalcs
                    .filter { it.productPriceId == priceObj.priceId && it.calculationDate <= saleDateStr }
                    .maxByOrNull { it.calculationDate }
            } else {
                allCalcs
                    .filter { it.productPriceId in priceIds && it.calculationDate <= saleDateStr }
                    .maxByOrNull { it.calculationDate }
            }
        } else null
        
        val dynCostPerPacket = sale.productionCostUsed ?: applicableCalc?.totalProductionCost ?: priceObj?.let { it.sellingPrice - it.profitPerPacket } ?: 0.0
        val normalCostPerPacket = priceObj?.let { it.sellingPrice - it.profitPerPacket } ?: dynCostPerPacket
        
        val sold = sale.packetsSold
        totalSales += sold * sale.ratePerPacket
        totalPackets += sold
        dynamicProductionCost += sold * dynCostPerPacket
        normalProductionCost += sold * normalCostPerPacket
        dynamicProfit += sold * (sale.ratePerPacket - dynCostPerPacket)
        normalProfit += sold * (sale.ratePerPacket - normalCostPerPacket)
    }
    
    val prodCostDiff = normalProductionCost - dynamicProductionCost
    val profitDiff = dynamicProfit - normalProfit
    val savings = if (prodCostDiff > 0) prodCostDiff else 0.0
    val extraCost = if (prodCostDiff < 0) -prodCostDiff else 0.0
    
    val profitDiffPercent = if (normalProfit > 0) (profitDiff / normalProfit) * 100.0 else 0.0
    
    val dynProfitMargin = if (totalSales > 0) (dynamicProfit / totalSales) * 100.0 else 0.0
    val normalProfitMargin = if (totalSales > 0) (normalProfit / totalSales) * 100.0 else 0.0
    val dynProdCostPercent = if (totalSales > 0) (dynamicProductionCost / totalSales) * 100.0 else 0.0
    val normalProdCostPercent = if (totalSales > 0) (normalProductionCost / totalSales) * 100.0 else 0.0
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Sales Summary Analysis", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf("Sales", "Profit", "Comparison")
                    tabs.forEach { tabName ->
                        val selected = (tabName == activeTab || (tabName == "Sales" && activeTab == "Sales") || (tabName == "Profit" && activeTab == "Profit") || (tabName == "Comparison" && activeTab == "Comparison"))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { activeTab = tabName }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (tabName == "Comparison") "Dynamic vs Normal" else tabName,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (activeTab) {
                        "Sales" -> {
                            Text("Sales Impact Analysis", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                            MetricRow(label = "Total Sales Revenue", value = "₹${"%.2f".format(totalSales)}")
                            
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            
                            MetricRow(label = "Dynamic Production Cost", value = "₹${"%.2f".format(dynamicProductionCost)}", valueColor = MaterialTheme.colorScheme.error)
                            MetricRow(label = "Normal Production Cost", value = "₹${"%.2f".format(normalProductionCost)}", valueColor = Color.Gray)
                            MetricRow(
                                label = "Production Cost Difference", 
                                value = "₹${"%.2f".format(prodCostDiff)}", 
                                valueColor = getComparisonColor(prodCostDiff, isCost = true)
                            )
                            
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            
                            MetricRow(label = "Dynamic Total Profit", value = "₹${"%.2f".format(dynamicProfit)}", valueColor = Color(0xFF2E7D32))
                            MetricRow(label = "Manual Total Profit", value = "₹${"%.2f".format(normalProfit)}", valueColor = Color.Gray)
                            MetricRow(
                                label = "Total Profit Difference", 
                                value = "₹${"%.2f".format(profitDiff)}", 
                                valueColor = getComparisonColor(profitDiff)
                            )
                            
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            
                            MetricRow(label = "Dynamic Profit Margin", value = "${"%.2f".format(dynProfitMargin)}%")
                            MetricRow(label = "Dynamic Production Cost %", value = "${"%.2f".format(dynProdCostPercent)}%", valueColor = Color.Gray)
                            MetricRow(label = "Net Margin", value = "${"%.2f".format(dynProfitMargin)}%", valueColor = Color(0xFF2E7D32))
                        }
                        "Profit" -> {
                            Text("Profitability Analysis", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                            
                            MetricRow(label = "Dynamic Profit", value = "₹${"%.2f".format(dynamicProfit)}", valueColor = Color(0xFF2E7D32))
                            MetricRow(label = "Manual/Normal Profit", value = "₹${"%.2f".format(normalProfit)}", valueColor = Color.Gray)
                            MetricRow(
                                label = "Profit Difference", 
                                value = "₹${"%.2f".format(profitDiff)}", 
                                valueColor = getComparisonColor(profitDiff)
                            )
                            
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            
                            val isIncrease = profitDiff > 0.05
                            val isDecrease = profitDiff < -0.05
                            MetricRow(label = "Profit Increase (Dynamic)", value = if (isIncrease) "₹${"%.2f".format(profitDiff)}" else "₹0.00", valueColor = if (isIncrease) Color(0xFF2E7D32) else Color.Gray)
                            MetricRow(label = "Profit Decrease (Dynamic)", value = if (isDecrease) "₹${"%.2f".format(-profitDiff)}" else "₹0.00", valueColor = if (isDecrease) Color(0xFFC62828) else Color.Gray)
                            
                            MetricRow(
                                label = "Percentage Difference", 
                                value = "${if (profitDiff >= 0) "+" else ""}${"%.2f".format(profitDiffPercent)}%", 
                                valueColor = getComparisonColor(profitDiff)
                            )
                            
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            
                            Text("Overall Impact:", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Gray)
                            val impactText = when {
                                profitDiff > 0.05 -> "Positive: The dynamic cost calculations show HIGHER profit than manual estimates, reflecting actual cost efficiency savings of ₹${"%.2f".format(profitDiff)}."
                                profitDiff < -0.05 -> "Caution: Dynamic costs are HIGHER than manual estimates. Manual profit estimates are inflated, causing an unexpected negative gap of ₹${"%.2f".format(-profitDiff)}."
                                else -> "Neutral: Dynamic and manual profit calculations are identical or within a minimal variance of ₹${"%.2f".format(Math.abs(profitDiff))}."
                            }
                            Text(
                                text = impactText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = getComparisonColor(profitDiff)
                            )
                        }
                        else -> {
                            Text("Dynamic vs Normal Comparison", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                            
                            MetricRow(label = "Dynamic Production Cost", value = "₹${"%.2f".format(dynamicProductionCost)}", valueColor = Color.Gray)
                            MetricRow(label = "Normal Production Cost", value = "₹${"%.2f".format(normalProductionCost)}", valueColor = Color.Gray)
                            MetricRow(
                                label = "Cost Difference", 
                                value = "₹${"%.2f".format(prodCostDiff)}", 
                                valueColor = getComparisonColor(prodCostDiff, isCost = true)
                            )
                            
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            
                            MetricRow(label = "Dynamic Profit", value = "₹${"%.2f".format(dynamicProfit)}")
                            MetricRow(label = "Normal Profit", value = "₹${"%.2f".format(normalProfit)}")
                            MetricRow(
                                label = "Profit Difference", 
                                value = "₹${"%.2f".format(profitDiff)}", 
                                valueColor = getComparisonColor(profitDiff)
                            )
                            
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            
                            MetricRow(label = "Total Sales", value = "₹${"%.2f".format(totalSales)}")
                            MetricRow(
                                label = "Difference %", 
                                value = "${if (profitDiff >= 0) "+" else ""}${"%.2f".format(profitDiffPercent)}%", 
                                valueColor = getComparisonColor(profitDiff)
                            )
                            
                            MetricRow(label = "Higher Profit Value Source", value = if (dynamicProfit >= normalProfit) "Dynamic" else "Normal")
                            MetricRow(label = "Lower Profit Value Source", value = if (dynamicProfit < normalProfit) "Dynamic" else "Normal", valueColor = Color.Gray)
                            
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            
                            MetricRow(label = "Savings", value = "₹${"%.2f".format(savings)}", valueColor = if (savings > 0) Color(0xFF2E7D32) else Color.Gray)
                            MetricRow(label = "Extra Cost", value = "₹${"%.2f".format(extraCost)}", valueColor = if (extraCost > 0) Color(0xFFC62828) else Color.Gray)
                            MetricRow(
                                label = "Net Profit Difference", 
                                value = "₹${"%.2f".format(profitDiff)}", 
                                valueColor = getComparisonColor(profitDiff)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close Analysis")
            }
        }
    )
}

@Composable
private fun MetricRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = valueColor)
    }
}
