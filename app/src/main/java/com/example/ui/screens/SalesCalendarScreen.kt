package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SalesEntry
import com.example.ui.AppViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class MonthSalesStats(
    val totalRevenue: Double,
    val activeDays: Int,
    val totalPackets: Int,
    val totalReceived: Double
)

private data class CalendarDay(
    val dayNumber: Int,
    val dateMillis: Long,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val isSelected: Boolean,
    val hasSales: Boolean,
    val totalSalesAmount: Double,
    val totalAmountReceived: Double,
    val totalPacketsSold: Int,
    val salesCount: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesCalendarScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onDateSelected: (dateMillis: Long, year: Int, month: Int) -> Unit,
    onViewMonthSales: (year: Int, month: Int) -> Unit
) {
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val viewedYear by viewModel.calendarViewedYear.collectAsStateWithLifecycle()
    val viewedMonth by viewModel.calendarViewedMonth.collectAsStateWithLifecycle()
    val selectedDateMillis by viewModel.calendarSelectedDateMillis.collectAsStateWithLifecycle()

    var showMonthYearPickerDialog by remember { mutableStateOf(false) }

    val todayCal = remember { Calendar.getInstance() }
    val todayYear = remember { todayCal.get(Calendar.YEAR) }
    val todayMonth = remember { todayCal.get(Calendar.MONTH) }
    val todayDay = remember { todayCal.get(Calendar.DAY_OF_MONTH) }

    val salesPayments by viewModel.salesPayments.collectAsStateWithLifecycle()

    // Theme-aware crisp green for Amount Received (readable in both dark and light mode)
    val receivedGreen = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        Color(0xFF66BB6A)
    } else {
        Color(0xFF2E7D32)
    }

    // Map sales by "yyyy-MM-dd" for fast lookups
    val salesByDay = remember(sales) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sales.groupBy { sale ->
            sdf.format(Date(sale.entryDate))
        }
    }

    // Map payments received by "yyyy-MM-dd":
    // 1. Use actual SalesPayment transaction records (each partial payment appears on its exact paymentDate).
    // 2. For legacy sales that have NO SalesPayment records yet:
    //    - If paymentReceivedDate is explicitly recorded and paid > 0, attribute to paymentReceivedDate.
    //    - Else if status == "Paid", attribute totalAmount (already net of returned packets) to entryDate.
    //    - Else (Pending / Partially Paid with no recorded payment date), do NOT fabricate a date on entryDate.
    // Note: Do NOT subtract packetsReturned * ratePerPacket here because SalesEntry.totalAmount is already
    //       packetsSold * ratePerPacket where packetsSold = packetsGiven - packetsReturned.
    // Note: Do NOT add PaymentInvoice.paidAmount on top because invoices are generated from SalesEntry records.
    val paymentsByDay = remember(sales, salesPayments) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val map = mutableMapOf<String, Double>()
        val sessionsWithPayments = salesPayments.map { it.sessionId }.toSet()

        for (pmt in salesPayments) {
            if (pmt.amount > 0.0) {
                val key = sdf.format(Date(pmt.paymentDate))
                map[key] = (map[key] ?: 0.0) + pmt.amount
            }
        }

        for (sale in sales) {
            val hasTrackedPayments = !sale.sessionId.isNullOrEmpty() && sale.sessionId in sessionsWithPayments
            if (hasTrackedPayments) continue

            val paid = sale.actualPaidAmount
            if (paid > 0.0) {
                val payDate = sale.paymentReceivedDate ?: (if (sale.status == "Paid") sale.entryDate else null)
                if (payDate != null) {
                    val key = sdf.format(Date(payDate))
                    map[key] = (map[key] ?: 0.0) + paid
                }
            }
        }
        map
    }

    fun isSameDay(millis1: Long, millis2: Long): Boolean {
        val cal1 = Calendar.getInstance().apply { timeInMillis = millis1 }
        val cal2 = Calendar.getInstance().apply { timeInMillis = millis2 }
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
               cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
    }

    // Build the grid days for the viewed month
    val calendarDays = remember(viewedYear, viewedMonth, salesByDay, paymentsByDay, selectedDateMillis) {
        val days = mutableListOf<CalendarDay>()
        val targetSelectedMillis = selectedDateMillis

        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, viewedYear)
            set(Calendar.MONTH, viewedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        // Previous month padding
        val prevCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, viewedYear)
            set(Calendar.MONTH, viewedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -1)
        }
        val daysInPrevMonth = prevCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val prevDaysCount = firstDayOfWeek - Calendar.SUNDAY

        for (i in (daysInPrevMonth - prevDaysCount + 1)..daysInPrevMonth) {
            val padCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, prevCal.get(Calendar.YEAR))
                set(Calendar.MONTH, prevCal.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, i)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val key = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(padCal.time)
            val daySales = salesByDay[key] ?: emptyList()
            val isSelected = targetSelectedMillis != null && isSameDay(padCal.timeInMillis, targetSelectedMillis)
            val dayReceived = paymentsByDay[key] ?: 0.0
            days.add(
                CalendarDay(
                    dayNumber = i,
                    dateMillis = padCal.timeInMillis,
                    isCurrentMonth = false,
                    isToday = false,
                    isSelected = isSelected,
                    hasSales = daySales.isNotEmpty() || dayReceived > 0.0,
                    totalSalesAmount = daySales.sumOf { it.totalAmount },
                    totalAmountReceived = dayReceived,
                    totalPacketsSold = daySales.sumOf { it.packetsSold },
                    salesCount = daySales.size
                )
            )
        }

        // Current month days
        for (day in 1..daysInMonth) {
            val currentCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, viewedYear)
                set(Calendar.MONTH, viewedMonth)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val key = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(currentCal.time)
            val daySales = salesByDay[key] ?: emptyList()
            val isToday = (viewedYear == todayYear && viewedMonth == todayMonth && day == todayDay)
            val isSelected = targetSelectedMillis != null && isSameDay(currentCal.timeInMillis, targetSelectedMillis)

            val dayReceived = paymentsByDay[key] ?: 0.0
            days.add(
                CalendarDay(
                    dayNumber = day,
                    dateMillis = currentCal.timeInMillis,
                    isCurrentMonth = true,
                    isToday = isToday,
                    isSelected = isSelected,
                    hasSales = daySales.isNotEmpty() || dayReceived > 0.0,
                    totalSalesAmount = daySales.sumOf { it.totalAmount },
                    totalAmountReceived = dayReceived,
                    totalPacketsSold = daySales.sumOf { it.packetsSold },
                    salesCount = daySales.size
                )
            )
        }

        // Trailing padding to make full 7-column rows
        val remaining = (7 - (days.size % 7)) % 7
        for (i in 1..remaining) {
            val nextCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, viewedYear)
                set(Calendar.MONTH, viewedMonth)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, 1)
                set(Calendar.DAY_OF_MONTH, i)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val key = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(nextCal.time)
            val daySales = salesByDay[key] ?: emptyList()
            val isSelected = targetSelectedMillis != null && isSameDay(nextCal.timeInMillis, targetSelectedMillis)
            val dayReceived = paymentsByDay[key] ?: 0.0
            days.add(
                CalendarDay(
                    dayNumber = i,
                    dateMillis = nextCal.timeInMillis,
                    isCurrentMonth = false,
                    isToday = false,
                    isSelected = isSelected,
                    hasSales = daySales.isNotEmpty() || dayReceived > 0.0,
                    totalSalesAmount = daySales.sumOf { it.totalAmount },
                    totalAmountReceived = dayReceived,
                    totalPacketsSold = daySales.sumOf { it.packetsSold },
                    salesCount = daySales.size
                )
            )
        }

        days
    }

    // Monthly summary metrics
    val monthSalesStats = remember(calendarDays) {
        val currentMonthDays = calendarDays.filter { it.isCurrentMonth }
        val activeDaysCount = currentMonthDays.count { it.salesCount > 0 }
        val totalRevenue = currentMonthDays.sumOf { it.totalSalesAmount }
        val totalReceived = currentMonthDays.sumOf { it.totalAmountReceived }
        val totalPackets = currentMonthDays.sumOf { it.totalPacketsSold }
        MonthSalesStats(totalRevenue, activeDaysCount, totalPackets, totalReceived)
    }

    val monthName = remember(viewedYear, viewedMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, viewedYear)
            set(Calendar.MONTH, viewedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    val isCurrentMonthViewed = (viewedYear == todayYear && viewedMonth == todayMonth)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Sales Calendar", fontWeight = FontWeight.Bold)
                        Text(
                            "Monthly sales activity & drilldown",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("calendar_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    if (!isCurrentMonthViewed) {
                        TextButton(
                            onClick = {
                                viewModel.setCalendarMonth(todayYear, todayMonth)
                            },
                            modifier = Modifier.testTag("calendar_jump_today_action")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Today,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Today", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // --- Month Navigation Card ---
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (viewedMonth == 0) {
                                viewModel.setCalendarMonth(viewedYear - 1, 11)
                            } else {
                                viewModel.setCalendarMonth(viewedYear, viewedMonth - 1)
                            }
                        },
                        modifier = Modifier.size(40.dp).testTag("calendar_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Previous Month",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showMonthYearPickerDialog = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("calendar_month_year_picker_trigger")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = monthName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (showMonthYearPickerDialog) {
                        var pickerYear by remember { mutableStateOf(viewedYear) }
                        var pickerMonth by remember { mutableStateOf(viewedMonth) }

                        AlertDialog(
                            onDismissRequest = { showMonthYearPickerDialog = false },
                            title = { Text("Select Month & Year", fontWeight = FontWeight.Bold) },
                            text = {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { pickerYear -= 1 }) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous Year")
                                        }
                                        Text(
                                            text = pickerYear.toString(),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        IconButton(onClick = { pickerYear += 1 }) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Year")
                                        }
                                    }

                                    val months = listOf(
                                        "January", "February", "March", "April",
                                        "May", "June", "July", "August",
                                        "September", "October", "November", "December"
                                    )

                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(3),
                                        modifier = Modifier.fillMaxWidth().height(200.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(months.size) { index ->
                                            val isSelected = (index == pickerMonth)
                                            Surface(
                                                onClick = { pickerMonth = index },
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.height(44.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                    Text(
                                                        text = months[index].take(3),
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontSize = 13.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        viewModel.setCalendarMonth(pickerYear, pickerMonth)
                                        showMonthYearPickerDialog = false
                                    },
                                    modifier = Modifier.testTag("confirm_month_year_button")
                                ) {
                                    Text("OK")
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = { showMonthYearPickerDialog = false },
                                    modifier = Modifier.testTag("cancel_month_year_button")
                                ) {
                                    Text("Cancel")
                                }
                            },
                            modifier = Modifier.testTag("month_year_picker_dialog")
                        )
                    }

                    IconButton(
                        onClick = {
                            if (viewedMonth == 11) {
                                viewModel.setCalendarMonth(viewedYear + 1, 0)
                            } else {
                                viewModel.setCalendarMonth(viewedYear, viewedMonth + 1)
                            }
                        },
                        modifier = Modifier.size(40.dp).testTag("calendar_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next Month",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // --- Monthly KPI Metrics Strip ---
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Month Sales",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "₹${NumberFormat.getNumberInstance(Locale.US).format(monthSalesStats.totalRevenue.toInt())}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(28.dp)
                                .width(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Received",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "₹${NumberFormat.getNumberInstance(Locale.US).format(monthSalesStats.totalReceived.toInt())}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = receivedGreen
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Sales Days",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${monthSalesStats.activeDays} active",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(24.dp)
                                .width(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Volume",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${monthSalesStats.totalPackets} pkts",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // --- View Month Sales Filter Button ---
            OutlinedButton(
                onClick = {
                    onViewMonthSales(viewedYear, viewedMonth)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("view_month_sales_filter_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "View Sales for $monthName (From-To Filter)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            // --- Weekday Headers ---
            val weekDays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                weekDays.forEach { dayName ->
                    Text(
                        text = dayName,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (dayName == "Sun") MaterialTheme.colorScheme.error.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // --- Calendar Days Grid ---
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                val weeks = remember(calendarDays) { calendarDays.chunked(7) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    weeks.forEach { weekDays ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            weekDays.forEach { day ->
                                CalendarDayCell(
                                    day = day,
                                    receivedGreen = receivedGreen,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    onClick = {
                                        onDateSelected(day.dateMillis, viewedYear, viewedMonth)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // --- Color Legend ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                    Text(
                        text = "Sales Amount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(receivedGreen, CircleShape)
                    )
                    Text(
                        text = "Amount Received",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // --- Info Hint Banner ---
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp))
                    )
                    Text(
                        text = "Tap any date to view sales in Sales Master. The back arrow in Sales Master will return directly here with this month and date preserved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CalendarDayCell(
    day: CalendarDay,
    receivedGreen: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isHighlighted = day.hasSales
    val isCurrentMonth = day.isCurrentMonth
    val isToday = day.isToday
    val isSelected = day.isSelected

    val backgroundColor = when {
        !isCurrentMonth -> Color.Transparent
        isSelected && isHighlighted -> MaterialTheme.colorScheme.primaryContainer
        isSelected -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        isHighlighted -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
    }

    val contentColor = when {
        !isCurrentMonth -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
        isSelected && isHighlighted -> MaterialTheme.colorScheme.onPrimaryContainer
        isHighlighted -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    val border = when {
        isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
        isHighlighted -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        else -> null
    }

    Surface(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = isCurrentMonth) { onClick() }
            .testTag("calendar_day_${day.dayNumber}"),
        shape = RoundedCornerShape(8.dp),
        color = backgroundColor,
        border = border,
        tonalElevation = if (isSelected) 4.dp else if (isHighlighted) 2.dp else 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Top)
        ) {
            // Day number header with today dot / selection check
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = day.dayNumber.toString(),
                    style = TextStyle(
                        fontSize = if (isSelected) 12.sp else 11.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = if (isSelected || isToday || isHighlighted) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else contentColor,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                if (isSelected) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(10.dp)
                    )
                } else if (isToday && isCurrentMonth) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .background(MaterialTheme.colorScheme.secondary, CircleShape)
                    )
                }
            }

            // Sales Amount (Orange) & Amount Received (Green) Display
            if (isHighlighted && isCurrentMonth) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (day.totalSalesAmount > 0.0) {
                        val formattedAmount = formatCompactCurrency(day.totalSalesAmount)
                        val saleFontSize = when {
                            formattedAmount.length >= 7 -> 7.sp
                            formattedAmount.length == 6 -> 8.sp
                            else -> 8.5.sp
                        }
                        Text(
                            text = formattedAmount,
                            style = TextStyle(
                                fontSize = saleFontSize,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                    if (day.totalAmountReceived > 0.0) {
                        val formattedReceived = formatCompactCurrency(day.totalAmountReceived)
                        val recFontSize = when {
                            formattedReceived.length >= 7 -> 7.sp
                            formattedReceived.length == 6 -> 8.sp
                            else -> 8.5.sp
                        }
                        Text(
                            text = formattedReceived,
                            style = TextStyle(
                                fontSize = recFontSize,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = receivedGreen,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                    if (day.salesCount > 0) {
                        Text(
                            text = "${day.totalPacketsSold}p",
                            style = TextStyle(
                                fontSize = 7.sp,
                                lineHeight = 9.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

private fun formatCompactCurrency(amount: Double): String {
    return if (amount >= 100000.0) {
        val lakhs = amount / 100000.0
        "₹%.1fL".format(Locale.US, lakhs)
    } else if (amount >= 10000.0) {
        val thousands = amount / 1000.0
        "₹%.1fk".format(Locale.US, thousands)
    } else if (amount >= 1000.0) {
        "₹" + NumberFormat.getNumberInstance(Locale.US).format(amount.toInt())
    } else {
        "₹${amount.toInt()}"
    }
}
