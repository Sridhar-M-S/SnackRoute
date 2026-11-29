package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppViewModel
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyDistributionTimelineScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit
) {
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val currentDayKey = rememberCurrentDayKey()

    var chartType by remember { mutableStateOf("Bar") }
    var chartMetric by remember { mutableStateOf("Packets") }
    var selectedMonthYear by remember { mutableStateOf<String?>(null) }
    var isMonthToDate by remember { mutableStateOf(true) }

    val monthlySalesData = remember(sales, currentDayKey, isMonthToDate) {
        val refCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, currentDayKey.first)
            set(Calendar.MONTH, currentDayKey.second)
            set(Calendar.DAY_OF_MONTH, currentDayKey.third)
        }
        computeMonthToDateMonthlyData(sales, refCal, isMonthToDate = isMonthToDate)
    }

    val selectedMonthData = remember(monthlySalesData, selectedMonthYear) {
        selectedMonthYear?.let { key -> monthlySalesData.find { it.monthYear == key } }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Monthly Distribution Timeline",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("monthly_timeline_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MonthlyDistributionTimelineCard(
                data = monthlySalesData,
                chartType = chartType,
                onChartTypeChange = { chartType = it },
                chartMetric = chartMetric,
                onChartMetricChange = { chartMetric = it },
                todayDayOfMonth = currentDayKey.third,
                selectedMonthYear = selectedMonthYear,
                onMonthSelected = { selectedMonthYear = it.monthYear },
                selectedMonthData = selectedMonthData,
                isMonthToDate = isMonthToDate,
                onToggleMonthMode = { isMonthToDate = !isMonthToDate }
            )
        }
    }
}
