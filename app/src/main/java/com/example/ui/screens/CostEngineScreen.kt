package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.AppViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import android.app.DatePickerDialog
import java.util.Calendar
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri

// --- Unit System Helpers (Step 3) ---
object UnitConverter {
    val WeightUnits = listOf("mg", "g", "kg")
    val VolumeUnits = listOf("ml", "L")
    val QuantityUnits = listOf("Piece", "Packet", "Roll", "Box", "Bundle")
    val AllUnits = WeightUnits + VolumeUnits + QuantityUnits

    fun parseDateMillis(dateStr: String?): Long {
        if (dateStr.isNullOrBlank()) return 0L
        val clean = dateStr.trim()
        val formats = listOf(
            "yyyy-MM-dd",
            "yyyy/MM/dd",
            "dd-MM-yyyy",
            "dd/MM/yyyy",
            "d-M-yyyy",
            "d/M/yyyy",
            "yyyy-M-d",
            "yyyy/M/d",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (fmt in formats) {
            try {
                val sdf = SimpleDateFormat(fmt, Locale.US)
                sdf.isLenient = false
                val d = sdf.parse(clean)
                if (d != null) return d.time
            } catch (_: Exception) {}
        }
        return try {
            clean.toLong()
        } catch (_: Exception) {
            0L
        }
    }

    fun isDateOnOrBefore(dateStr: String?, targetDateStr: String?): Boolean {
        if (dateStr.isNullOrBlank() || targetDateStr.isNullOrBlank()) return true
        val t1 = parseDateMillis(dateStr)
        val t2 = parseDateMillis(targetDateStr)
        if (t1 > 0L && t2 > 0L) {
            val d1Str = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(t1))
            val d2Str = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(t2))
            return d1Str <= d2Str
        }
        return dateStr.trim() <= targetDateStr.trim()
    }

    fun getEffectivePurchase(
        allPurchases: List<IngredientPurchase>,
        ingredientId: Int,
        effectiveDate: String?
    ): IngredientPurchase? {
        val ingredientPurchases = allPurchases.filter { it.ingredientId == ingredientId }
        if (ingredientPurchases.isEmpty()) return null

        // 1. Try to find the latest purchase on or before effectiveDate
        val matchedPurchases = if (!effectiveDate.isNullOrBlank()) {
            ingredientPurchases.filter { isDateOnOrBefore(it.purchaseDate, effectiveDate) }
        } else {
            ingredientPurchases
        }
        
        val candidate = matchedPurchases.maxWithOrNull(
            compareBy<IngredientPurchase> { parseDateMillis(it.purchaseDate) }.thenBy { it.purchaseId }
        )
        if (candidate != null) return candidate

        // 2. Fallback: If no purchase was strictly on or before effectiveDate,
        // use the earliest purchase (chronologically closest future purchase)
        return ingredientPurchases.minWithOrNull(
            compareBy<IngredientPurchase> { parseDateMillis(it.purchaseDate) }.thenBy { it.purchaseId }
        ) ?: ingredientPurchases.firstOrNull()
    }

    fun getUnitType(unit: String): String {
        return when (unit.lowercase(Locale.getDefault())) {
            "mg", "g", "kg" -> "Weight"
            "ml", "l" -> "Volume"
            else -> "Quantity"
        }
    }

    fun getDefaultUsageUnit(purchaseUnit: String?): String {
        val pUnit = purchaseUnit ?: "g"
        return when (getUnitType(pUnit)) {
            "Weight" -> "g"
            "Volume" -> "ml"
            else -> pUnit
        }
    }

    fun convertToGramOrMl(quantity: Double, unit: String): Double {
        return when (unit.lowercase(Locale.getDefault())) {
            "mg" -> quantity / 1000.0
            "g" -> quantity
            "kg" -> quantity * 1000.0
            "ml" -> quantity
            "l" -> quantity * 1000.0
            else -> quantity
        }
    }

    fun calculateCostPerUsageUnit(
        purchasePrice: Double,
        purchaseQty: Double,
        purchaseUnit: String,
        usageUnit: String,
        sealCost: Double = 0.0,
        printingCost: Double = 0.0,
        largeCoverDistribution: Int = 1
    ): Double {
        if (purchaseQty <= 0) return 0.0
        
        val basePurchasePrice = purchasePrice + sealCost + printingCost
        val unitTypePurchase = getUnitType(purchaseUnit)
        val unitTypeUsage = getUnitType(usageUnit)

        if (unitTypePurchase != unitTypeUsage) {
            val costPerPurchaseUnit = basePurchasePrice / purchaseQty
            return costPerPurchaseUnit / largeCoverDistribution.coerceAtLeast(1).toDouble()
        }

        return when (unitTypePurchase) {
            "Weight" -> {
                val purchaseQtyInGrams = convertToGramOrMl(purchaseQty, purchaseUnit)
                val costPerGram = basePurchasePrice / purchaseQtyInGrams
                when (usageUnit.lowercase(Locale.getDefault())) {
                    "mg" -> costPerGram / 1000.0
                    "g" -> costPerGram
                    "kg" -> costPerGram * 1000.0
                    else -> costPerGram
                }
            }
            "Volume" -> {
                val purchaseQtyInMl = convertToGramOrMl(purchaseQty, purchaseUnit)
                val costPerMl = basePurchasePrice / purchaseQtyInMl
                when (usageUnit.lowercase(Locale.getDefault())) {
                    "ml" -> costPerMl
                    "l" -> costPerMl * 1000.0
                    else -> costPerMl
                }
            }
            else -> {
                val costPerPurchaseUnit = basePurchasePrice / purchaseQty
                costPerPurchaseUnit / largeCoverDistribution.coerceAtLeast(1).toDouble()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CostEngineScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Preferences & Settings Toggle (Step 17)
    val isDynamicProfitEnabled by viewModel.isDynamicProfitEnabled.collectAsState()

    val isImporting by viewModel.isImporting.collectAsState()
    val importSummary by viewModel.importSummary.collectAsState()

    val excelImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importDynamicCostEngineFromExcel(context, uri)
        }
    }

    // Master flows from ViewModel
    val products by viewModel.products.collectAsState()
    val allPrices by viewModel.allPrices.collectAsState()
    val ingredients by viewModel.allIngredients.collectAsState()
    val purchases by viewModel.allIngredientPurchases.collectAsState()
    val calculations by viewModel.allCostCalculations.collectAsState()
    val allCalculationItems by viewModel.allCalculationItems.collectAsState()

    var activeTab by remember { mutableStateOf(0) } // 0: Calculate Cost, 1: Ingredient Master

    // --- Hoisted States for Tab 0: Calculate Cost ---
    var editingCalculation by remember { mutableStateOf<CostCalculation?>(null) }
    var selectedCategory by remember { mutableStateOf("") }
    var selectedVarietyProductId by remember { mutableStateOf<Int?>(null) }
    var selectedPriceId by remember { mutableStateOf<Int?>(null) }
    var isProceeded by remember { mutableStateOf(false) }
    var effectiveDate by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())) }
    var checkedIngredients by remember { mutableStateOf(setOf<Int>()) }
    var ingredientUsages by remember { mutableStateOf(mapOf<Int, Double>()) }
    var ingredientUnits by remember { mutableStateOf(mapOf<Int, String>()) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    val historicalItemsMap = remember(allCalculationItems) {
        allCalculationItems.groupBy { it.costCalculationId }
    }

    // --- Hoisted States for Tab 1: Ingredient Master ---
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }
    var showAddEditIngredientDialog by remember { mutableStateOf(false) }
    var selectedIngredientForEdit by remember { mutableStateOf<Ingredient?>(null) }
    var showAddPurchaseDialog by remember { mutableStateOf(false) }
    var selectedIngredientForPurchase by remember { mutableStateOf<Ingredient?>(null) }

    LaunchedEffect(selectedPriceId, effectiveDate, calculations, allPrices) {
        if (selectedPriceId != null) {
            val selectedPriceObj = allPrices.find { it.priceId == selectedPriceId }
            val found = calculations.find { calc ->
                val matchesId = calc.productPriceId == selectedPriceId
                val matchesFallback = selectedPriceObj != null && 
                    Math.abs(calc.sellingPriceSnapshot - selectedPriceObj.sellingPrice) < 0.01 && 
                    !allPrices.any { p -> p.priceId == calc.productPriceId }
                (matchesId || matchesFallback) && calc.calculationDate == effectiveDate
            }
            if (found != null) {
                if (editingCalculation != found) {
                    editingCalculation = found
                }
            } else {
                if (editingCalculation != null && (editingCalculation!!.productPriceId != selectedPriceId || editingCalculation!!.calculationDate != effectiveDate)) {
                    editingCalculation = null
                }
            }
        } else {
            editingCalculation = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dynamic Cost Engine", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("cost_engine_back")) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        IconButton(
                            onClick = {
                                excelImportLauncher.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.ms-excel", "*/*"))
                            },
                            modifier = Modifier.testTag("import_cost_engine_button")
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = "Import Excel")
                        }
                        
                        IconButton(
                            onClick = { viewModel.exportDynamicCostEngineToExcel(context) },
                            modifier = Modifier.testTag("export_cost_engine_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Export Excel")
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = if (isDynamicProfitEnabled) "Dynamic ON" else "Dynamic OFF",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isDynamicProfitEnabled) MaterialTheme.colorScheme.primary else Color.Gray
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Switch(
                            checked = isDynamicProfitEnabled,
                            onCheckedChange = { viewModel.setDynamicProfitEnabled(it) },
                            modifier = Modifier.scale(0.8f).testTag("dynamic_profit_toggle")
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Calculate Cost", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("tab_calculate_cost")
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Ingredient Master", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("tab_ingredient_master")
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                if (activeTab == 0) {
                    CalculateCostTabContent(
                        viewModel = viewModel,
                        products = products,
                        ingredients = ingredients,
                        purchases = purchases,
                        calculations = calculations,
                        isDynamicProfitEnabled = isDynamicProfitEnabled,
                        onToggleDynamic = { viewModel.setDynamicProfitEnabled(it) },
                        // Hoisted States
                        editingCalculation = editingCalculation,
                        onEditingCalculationChange = { editingCalculation = it },
                        selectedCategory = selectedCategory,
                        onSelectedCategoryChange = { selectedCategory = it },
                        selectedVarietyProductId = selectedVarietyProductId,
                        onSelectedVarietyProductIdChange = { selectedVarietyProductId = it },
                        selectedPriceId = selectedPriceId,
                        onSelectedPriceIdChange = { selectedPriceId = it },
                        isProceeded = isProceeded,
                        onIsProceededChange = { isProceeded = it },
                        effectiveDate = effectiveDate,
                        onEffectiveDateChange = { effectiveDate = it },
                        checkedIngredients = checkedIngredients,
                        onCheckedIngredientsChange = { checkedIngredients = it },
                        ingredientUsages = ingredientUsages,
                        onIngredientUsagesChange = { ingredientUsages = it },
                        ingredientUnits = ingredientUnits,
                        onIngredientUnitsChange = { ingredientUnits = it },
                        showHistoryDialog = showHistoryDialog,
                        onShowHistoryDialogChange = { showHistoryDialog = it },
                        historicalItemsMap = historicalItemsMap
                    )
                } else {
                    IngredientMasterTabContent(
                        viewModel = viewModel,
                        ingredients = ingredients,
                        purchases = purchases
                    )
                }
            }
        }
    }

    // --- Excel Import Progress Dialog ---
    if (isImporting) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Importing Cost Engine Data") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(8.dp)
                ) {
                    CircularProgressIndicator()
                    Text("Reading spreadsheet and validating database tables...")
                }
            }
        )
    }

    // --- Excel Import Summary Dialog ---
    if (importSummary != null && importSummary!!.type == com.example.utils.Exporter.ImportType.DYNAMIC_COST_ENGINE) {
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
                    Text("Import Summary", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Text("The Dynamic Cost Engine import has completed.")
                    
                    HorizontalDivider()
                    
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Total Records Parsed:", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                        Text(text = "${summary.totalRows}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                    
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Successfully Imported/Updated:", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                        Text(text = "${summary.successfullyImported}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Failed Rows/Sections:", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                        Text(text = "${summary.failedRowsCount}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = if (summary.failedRowsCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    }
                    
                    if (summary.failedRowsCount > 0 && summary.errorReportFile != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Some sheets or rows could not be parsed successfully. Download the Error Report to review details.",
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
                                com.example.utils.Exporter.shareFile(context, summary.errorReportFile, "Cost Engine Import Error Report")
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
}

// ============================================
// TAB 0: CALCULATE COST CONTENT
// ============================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculateCostTabContent(
    viewModel: AppViewModel,
    products: List<ProductMaster>,
    ingredients: List<Ingredient>,
    purchases: List<IngredientPurchase>,
    calculations: List<CostCalculation>,
    isDynamicProfitEnabled: Boolean,
    onToggleDynamic: (Boolean) -> Unit,
    // Hoisted States
    editingCalculation: CostCalculation?,
    onEditingCalculationChange: (CostCalculation?) -> Unit,
    selectedCategory: String,
    onSelectedCategoryChange: (String) -> Unit,
    selectedVarietyProductId: Int?,
    onSelectedVarietyProductIdChange: (Int?) -> Unit,
    selectedPriceId: Int?,
    onSelectedPriceIdChange: (Int?) -> Unit,
    isProceeded: Boolean,
    onIsProceededChange: (Boolean) -> Unit,
    effectiveDate: String,
    onEffectiveDateChange: (String) -> Unit,
    checkedIngredients: Set<Int>,
    onCheckedIngredientsChange: (Set<Int>) -> Unit,
    ingredientUsages: Map<Int, Double>,
    onIngredientUsagesChange: (Map<Int, Double>) -> Unit,
    ingredientUnits: Map<Int, String>,
    onIngredientUnitsChange: (Map<Int, String>) -> Unit,
    showHistoryDialog: Boolean,
    onShowHistoryDialogChange: (Boolean) -> Unit,
    historicalItemsMap: Map<Int, List<CostCalculationItem>>
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var typedUsages by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var showInspectionDialog by remember { mutableStateOf(false) }

    LaunchedEffect(ingredientUsages) {
        if (ingredientUsages.isEmpty()) {
            typedUsages = emptyMap()
        }
    }

    LaunchedEffect(selectedCategory, selectedVarietyProductId, selectedPriceId) {
        if (editingCalculation == null) {
            onIsProceededChange(false)
        }
    }

    var allPricesForSelectedProduct by remember { mutableStateOf<List<ProductPrice>>(emptyList()) }
    LaunchedEffect(selectedVarietyProductId) {
        val prodId = selectedVarietyProductId
        if (prodId != null) {
            viewModel.getPricesForProduct(prodId).collect { prices ->
                allPricesForSelectedProduct = prices
            }
        } else {
            allPricesForSelectedProduct = emptyList()
        }
    }

    // Dropdowns Expanded States
    var catExpanded by remember { mutableStateOf(false) }
    var varExpanded by remember { mutableStateOf(false) }
    var priceExpanded by remember { mutableStateOf(false) }

    // Derive Categories
    val categories = remember(products) {
        products.filter { it.status == "Active" }
            .map { it.productCategory }
            .distinct()
            .sorted()
    }

    // Derive Varieties for Selected Category
    val filteredProducts = remember(products, selectedCategory) {
        if (selectedCategory.isEmpty()) emptyList()
        else products.filter { it.status == "Active" && it.productCategory == selectedCategory }
    }

    // Derive Prices for Selected Product Variety
    val filteredPrices = remember(allPricesForSelectedProduct) {
        allPricesForSelectedProduct.filter { it.status == "Active" }
    }

    val selectedProductObj = remember(products, selectedVarietyProductId) {
        products.find { it.id == selectedVarietyProductId }
    }

    val selectedPriceObj = remember(allPricesForSelectedProduct, selectedPriceId) {
        allPricesForSelectedProduct.find { it.priceId == selectedPriceId }
    }

    // Historical calculations for selected price variant
    val variantCalculations = remember(calculations, selectedPriceId, selectedPriceObj) {
        if (selectedPriceId == null || selectedPriceObj == null) emptyList()
        else {
            val byId = calculations.filter { it.productPriceId == selectedPriceId }
            if (byId.isNotEmpty()) {
                byId.sortedByDescending { it.version }
            } else {
                val fallback = calculations.filter { calc ->
                    Math.abs(calc.sellingPriceSnapshot - selectedPriceObj.sellingPrice) < 0.01 &&
                    !allPricesForSelectedProduct.any { p -> p.priceId == calc.productPriceId }
                }
                fallback.sortedByDescending { it.version }
            }
        }
    }

    val activeCalculation = variantCalculations.firstOrNull()

    val hasChanges = remember(
        selectedPriceId,
        checkedIngredients,
        ingredientUsages,
        ingredientUnits,
        editingCalculation,
        historicalItemsMap
    ) {
        if (editingCalculation == null) {
            true
        } else {
            val originalItems = historicalItemsMap[editingCalculation!!.calculationId] ?: emptyList()
            val originalPriceId = editingCalculation!!.productPriceId
            
            val priceChanged = selectedPriceId != originalPriceId
            
            val originalIngredientIds = originalItems.map { it.ingredientId }.toSet()
            val ingredientsChanged = checkedIngredients != originalIngredientIds
            
            var itemsChanged = false
            if (!ingredientsChanged) {
                for (item in originalItems) {
                    val currentQty = ingredientUsages[item.ingredientId] ?: 0.0
                    val currentUnit = ingredientUnits[item.ingredientId] ?: item.usageUnit
                    if (Math.abs(currentQty - item.usageQuantity) > 0.0001 || currentUnit != item.usageUnit) {
                        itemsChanged = true
                        break
                    }
                }
            }
            
            priceChanged || ingredientsChanged || itemsChanged
        }
    }

    // Automatically pre-load recipe usages from active calculation or editing calculation if it exists
    LaunchedEffect(selectedPriceId, activeCalculation?.calculationId, editingCalculation?.calculationId) {
        val targetCalc = editingCalculation ?: activeCalculation
        if (targetCalc != null) {
            val items = historicalItemsMap[targetCalc.calculationId] ?: viewModel.getCalculationItems(targetCalc.calculationId).first()
            val checked = mutableSetOf<Int>()
            val usages = mutableMapOf<Int, Double>()
            val units = mutableMapOf<Int, String>()
            val typed = mutableMapOf<Int, String>()
            items.forEach { item ->
                checked.add(item.ingredientId)
                usages[item.ingredientId] = item.usageQuantity
                units[item.ingredientId] = item.usageUnit
                typed[item.ingredientId] = if (item.usageQuantity == 0.0) "" else item.usageQuantity.toString()
            }
            onCheckedIngredientsChange(checked)
            onIngredientUsagesChange(usages)
            onIngredientUnitsChange(units)
            typedUsages = typed
        } else {
            // Reset
            onCheckedIngredientsChange(emptySet())
            onIngredientUsagesChange(emptyMap())
            onIngredientUnitsChange(emptyMap())
            typedUsages = emptyMap()
        }
    }

    // Auto-load existing version if calculation already exists for Category + Variety + Selling Price Variant on selected date
    LaunchedEffect(selectedPriceId, effectiveDate, variantCalculations) {
        if (selectedPriceId != null) {
            val existing = variantCalculations.find { it.calculationDate == effectiveDate }
            if (existing != null) {
                if (editingCalculation?.calculationId != existing.calculationId) {
                    onEditingCalculationChange(existing)
                }
            } else {
                // If editing calculation date doesn't match effective date and wasn't loaded from history, reset editing mode
                if (editingCalculation != null && editingCalculation!!.calculationDate != effectiveDate) {
                    onEditingCalculationChange(null)
                }
            }
        } else {
            onEditingCalculationChange(null)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // --- STEP 1: PRODUCT SELECTION CARD ---
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("product_selection_card"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Step 1: Select Product Details",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (selectedCategory.isNotEmpty() || selectedVarietyProductId != null || selectedPriceId != null) {
                            TextButton(
                                onClick = {
                                    onSelectedCategoryChange("")
                                    onSelectedVarietyProductIdChange(null)
                                    onSelectedPriceIdChange(null)
                                    onEffectiveDateChange(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()))
                                    onEditingCalculationChange(null)
                                },
                                modifier = Modifier.testTag("btn_reset_selection")
                            ) {
                                Text("Reset", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // 1. Snack Category Dropdown
                    var catExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = catExpanded,
                        onExpandedChange = { catExpanded = !catExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedCategory.ifEmpty { "Select Snack Category" },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Snack Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                                .testTag("selector_category")
                        )
                        ExposedDropdownMenu(
                            expanded = catExpanded,
                            onDismissRequest = { catExpanded = false }
                        ) {
                            if (categories.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("No Categories Found. Create a product first.") },
                                    onClick = { catExpanded = false }
                                )
                            } else {
                                categories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat) },
                                        onClick = {
                                            onSelectedCategoryChange(cat)
                                            onSelectedVarietyProductIdChange(null)
                                            onSelectedPriceIdChange(null)
                                            catExpanded = false
                                        },
                                        modifier = Modifier.testTag("cat_option_$cat")
                                    )
                                }
                            }
                        }
                    }

                    // 2. Product Variety Dropdown
                    val isVarietyEnabled = selectedCategory.isNotEmpty() && filteredProducts.isNotEmpty()
                    val varietyValue = when {
                        selectedCategory.isEmpty() -> "Select Snack Category first"
                        filteredProducts.isEmpty() -> "No varieties found for this category"
                        else -> selectedVarietyProductId?.let { id -> products.find { it.id == id }?.productName } ?: "Select Variety"
                    }
                    var varExpanded by remember { mutableStateOf(false) }

                    ExposedDropdownMenuBox(
                        expanded = varExpanded && isVarietyEnabled,
                        onExpandedChange = { if (isVarietyEnabled) varExpanded = !varExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = varietyValue,
                            onValueChange = {},
                            readOnly = true,
                            enabled = isVarietyEnabled,
                            label = { Text("Product Variety") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = varExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                                .testTag("selector_variety")
                        )
                        if (isVarietyEnabled) {
                            ExposedDropdownMenu(
                                expanded = varExpanded,
                                onDismissRequest = { varExpanded = false }
                            ) {
                                filteredProducts.forEach { prod ->
                                    DropdownMenuItem(
                                        text = { Text(prod.productName) },
                                        onClick = {
                                            onSelectedVarietyProductIdChange(prod.id)
                                            onSelectedPriceIdChange(null)
                                            varExpanded = false
                                        },
                                        modifier = Modifier.testTag("var_option_${prod.productName}")
                                    )
                                }
                            }
                        }
                    }

                    if (selectedCategory.isNotEmpty() && filteredProducts.isEmpty()) {
                        Text(
                            text = "No Varieties Found. Please create a variety for this category in Product Master.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    // 3. Selling Price Dropdown
                    val isPriceEnabled = selectedVarietyProductId != null && filteredPrices.isNotEmpty()
                    val priceValue = when {
                        selectedVarietyProductId == null -> "Select Product Variety first"
                        filteredPrices.isEmpty() -> "No selling prices exist for this variety"
                        else -> selectedPriceObj?.let { "₹${it.sellingPrice} (Current Profit: ₹${it.profitPerPacket})" } ?: "Select Price Variant"
                    }
                    var priceExpanded by remember { mutableStateOf(false) }

                    ExposedDropdownMenuBox(
                        expanded = priceExpanded && isPriceEnabled,
                        onExpandedChange = { if (isPriceEnabled) priceExpanded = !priceExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = priceValue,
                            onValueChange = {},
                            readOnly = true,
                            enabled = isPriceEnabled,
                            label = { Text("Selling Price Variant") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = priceExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                                .testTag("selector_price")
                        )
                        if (isPriceEnabled) {
                            ExposedDropdownMenu(
                                expanded = priceExpanded,
                                onDismissRequest = { priceExpanded = false }
                            ) {
                                filteredPrices.forEach { price ->
                                    DropdownMenuItem(
                                        text = { Text("₹${price.sellingPrice} (Profit: ₹${price.profitPerPacket})") },
                                        onClick = {
                                            onSelectedPriceIdChange(price.priceId)
                                            priceExpanded = false
                                        },
                                        modifier = Modifier.testTag("price_option_${price.sellingPrice.toInt()}")
                                    )
                                }
                            }
                        }
                    }

                    if (selectedVarietyProductId != null && filteredPrices.isEmpty()) {
                        Text(
                            text = "No Selling Prices Found. Please configure prices for this variety in Product Master.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    // Enable Dynamic profit toggle inside
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use Dynamic Profit", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Calculates profit dynamically using actual ingredients cost", fontSize = 11.sp, color = Color.Gray)
                        }
                        Switch(
                            checked = isDynamicProfitEnabled,
                            onCheckedChange = onToggleDynamic,
                            modifier = Modifier.testTag("dynamic_switch_card")
                        )
                    }

                    // Effective Date Picker
                    Box(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        OutlinedTextField(
                            value = effectiveDate,
                            onValueChange = { },
                            readOnly = true,
                            label = { Text("Cost Calculation Effective Date*") },
                            supportingText = { Text("Ingredient purchase prices active on or before this date are applied", fontSize = 11.sp, color = Color.Gray) },
                            modifier = Modifier.fillMaxWidth().testTag("input_effective_date"),
                            trailingIcon = {
                                IconButton(onClick = {
                                    val parts = effectiveDate.split("-")
                                    val cal = Calendar.getInstance()
                                    val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                                    val m = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
                                    val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                                    DatePickerDialog(context, { _, year, month, dayOfMonth ->
                                        val formattedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                                        onEffectiveDateChange(formattedDate)
                                    }, y, m, d).show()
                                }) {
                                    Icon(Icons.Default.DateRange, contentDescription = "Select Date")
                                }
                            }
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable {
                                    val parts = effectiveDate.split("-")
                                    val cal = Calendar.getInstance()
                                    val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                                    val m = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
                                    val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                                    DatePickerDialog(context, { _, year, month, dayOfMonth ->
                                        val formattedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                                        onEffectiveDateChange(formattedDate)
                                    }, y, m, d).show()
                                }
                        )
                    }

                    // Continue Button (Step 4 & Validation requirement)
                    val isContinueEnabled = selectedCategory.isNotEmpty() &&
                            selectedVarietyProductId != null &&
                            selectedPriceId != null &&
                            filteredProducts.isNotEmpty() &&
                            filteredPrices.isNotEmpty()

                    Button(
                        onClick = { onIsProceededChange(true) },
                        enabled = isContinueEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .testTag("continue_button"),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Continue to Calculation", fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Default.ArrowForward, contentDescription = null)
                        }
                    }
                }
            }
        }

        // Return if product selection is not complete or not proceeded yet
        if (selectedPriceObj == null || !isProceeded) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("info_prompt_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (selectedPriceObj == null) Icons.Default.Info else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (selectedPriceObj == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (selectedPriceObj == null) {
                                "Please select Snack Category, Product Variety, and Selling Price Variant above."
                            } else {
                                "Selections completed! Click 'Continue to Calculation' above to proceed to the Dynamic Cost & Profit Calculation screen."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
            return@LazyColumn
        }

        // Edit Mode Banner
        if (editingCalculation != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("edit_mode_banner"),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Editing Version v${editingCalculation!!.version}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        TextButton(
                            onClick = { onEditingCalculationChange(null) },
                            modifier = Modifier.testTag("btn_cancel_edit")
                        ) {
                            Text("Cancel Edit", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Active version indicator
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (activeCalculation != null) "Current Cost Version: v${activeCalculation.version}" else "No Cost Version Saved",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (activeCalculation != null) {
                            Text("Saved on: ${activeCalculation.calculationDate}", fontSize = 12.sp, color = Color.Gray)
                            Text("Production Cost: ₹${String.format("%.2f", activeCalculation.totalProductionCost)}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text("Creating initial version", fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                    if (variantCalculations.isNotEmpty()) {
                        Button(
                            onClick = { onShowHistoryDialogChange(true) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.testTag("btn_view_history")
                        ) {
                            Icon(Icons.Default.History, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("History (${variantCalculations.size})", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // --- INGREDIENT USAGES SHEET (Step 5) ---
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Step 2: Define Usages",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(
                        onClick = { onIsProceededChange(false) },
                        modifier = Modifier.testTag("btn_back_to_step1")
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Back to Step 1")
                    }
                }

                // Interactive Date Box Bar in Step 2
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        val parts = effectiveDate.split("-")
                        val cal = Calendar.getInstance()
                        val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                        val m = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
                        val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                        DatePickerDialog(context, { _, year, month, dayOfMonth ->
                            val formattedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                            onEffectiveDateChange(formattedDate)
                        }, y, m, d).show()
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.DateRange, contentDescription = "Date", tint = MaterialTheme.colorScheme.secondary)
                            Column {
                                Text(
                                    text = "Calculation Date: $effectiveDate",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Applying purchase rates on or before $effectiveDate",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f)
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val parts = effectiveDate.split("-")
                                val cal = Calendar.getInstance()
                                val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                                val m = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
                                val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                                DatePickerDialog(context, { _, year, month, dayOfMonth ->
                                    val formattedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                                    onEffectiveDateChange(formattedDate)
                                }, y, m, d).show()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("btn_change_effective_date_step2")
                        ) {
                            Text("Change Date", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        if (ingredients.none { it.status == "Active" }) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No active ingredients found in Master.", color = Color.Gray)
                        Button(
                            onClick = { /* Will change tab */ },
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Text("Add Ingredients in Master")
                        }
                    }
                }
            }
        } else {
            val activeIngredients = ingredients.filter { it.status == "Active" }
            items(activeIngredients) { ingredient ->
                val isChecked = checkedIngredients.contains(ingredient.id)
                val latestPurchase = UnitConverter.getEffectivePurchase(purchases, ingredient.id, effectiveDate)

                // Usage quantity & unit local controls
                val usageQty = ingredientUsages[ingredient.id] ?: 0.0
                val usageUnit = ingredientUnits[ingredient.id] ?: UnitConverter.getDefaultUsageUnit(latestPurchase?.unit)

                // Compute exact usage cost
                val costPerUsageUnit = latestPurchase?.let { p ->
                    UnitConverter.calculateCostPerUsageUnit(
                        purchasePrice = p.purchasePrice,
                        purchaseQty = p.purchaseQuantity,
                        purchaseUnit = p.unit,
                        usageUnit = usageUnit,
                        sealCost = p.sealCost,
                        printingCost = p.printingCost,
                        largeCoverDistribution = p.largeCoverDistribution
                    )
                } ?: 0.0

                val calculatedUsageCost = costPerUsageUnit * usageQty

                Card(
                    modifier = Modifier.fillMaxWidth().testTag("ingredient_card_${ingredient.id}"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isChecked) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isChecked) 2.dp else 0.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    val nextChecked = if (checked) {
                                        checkedIngredients + ingredient.id
                                    } else {
                                        checkedIngredients - ingredient.id
                                    }
                                    onCheckedIngredientsChange(nextChecked)
                                    if (checked) {
                                        val currentQty = ingredientUsages[ingredient.id] ?: 0.0
                                        val isCoverOrPiece = ingredient.category.lowercase(Locale.getDefault()).contains("cover") ||
                                                             ingredient.name.lowercase(Locale.getDefault()).contains("cover") ||
                                                             ingredient.category.lowercase(Locale.getDefault()).contains("sticker") ||
                                                             ingredient.category.lowercase(Locale.getDefault()).contains("cup") ||
                                                             UnitConverter.getUnitType(latestPurchase?.unit ?: "Piece") == "Quantity"
                                        if (currentQty == 0.0) {
                                            val defaultQty = if (isCoverOrPiece) 1.0 else 0.0
                                            if (defaultQty > 0.0) {
                                                onIngredientUsagesChange(ingredientUsages + (ingredient.id to defaultQty))
                                                typedUsages = typedUsages + (ingredient.id to "1.0")
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("checkbox_ingredient_${ingredient.id}")
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ingredient.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (isChecked) MaterialTheme.colorScheme.onSurface else Color.Gray
                                )
                                if (ingredient.variety.isNotEmpty()) {
                                    Text(
                                        text = "Variety: ${ingredient.variety} | Category: ${ingredient.category}",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }
                            }
                            if (isChecked) {
                                val isCoverCategory = ingredient.category.lowercase(Locale.getDefault()).contains("cover") ||
                                                      ingredient.name.lowercase(Locale.getDefault()).contains("cover")
                                val formattedCost = if (calculatedUsageCost > 0.0 && calculatedUsageCost < 1.0) {
                                    "₹" + String.format("%.4f", calculatedUsageCost).trimEnd('0').trimEnd('.')
                                } else {
                                    "₹" + String.format("%.2f", calculatedUsageCost)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formattedCost,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("usage_cost_${ingredient.id}")
                                    )
                                    if (isCoverCategory && usageQty > 0.0) {
                                        Text(
                                            text = if (usageQty == 1.0) "1 Cover" else "${usageQty} Covers",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        if (isChecked) {
                            Divider()
                            val isCoverCategory = ingredient.category.lowercase(Locale.getDefault()).contains("cover") ||
                                                  ingredient.name.lowercase(Locale.getDefault()).contains("cover")
                            
                            // Quick 1-Cover helper button if usage is not 1.0
                            if (isCoverCategory && costPerUsageUnit > 0.0 && usageQty != 1.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Standard 1 Cover: ₹${String.format("%.4f", costPerUsageUnit).trimEnd('0').trimEnd('.')}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    AssistChip(
                                        onClick = {
                                            typedUsages = typedUsages + (ingredient.id to "1.0")
                                            onIngredientUsagesChange(ingredientUsages + (ingredient.id to 1.0))
                                        },
                                        label = { Text("Set 1 Cover (1.0)", fontSize = 11.sp) },
                                        leadingIcon = { Icon(Icons.Default.Check, null, modifier = Modifier.size(12.dp)) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = typedUsages[ingredient.id] ?: (if (usageQty == 0.0) "" else usageQty.toString()),
                                    onValueChange = { input ->
                                        typedUsages = typedUsages + (ingredient.id to input)
                                        val qty = input.toDoubleOrNull() ?: 0.0
                                        onIngredientUsagesChange(ingredientUsages + (ingredient.id to qty))
                                    },
                                    label = { Text("Usage Amount") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f).testTag("input_usage_qty_${ingredient.id}"),
                                    singleLine = true
                                )

                                // Unit selector dropdown (Step 3)
                                var unitExpanded by remember { mutableStateOf(false) }
                                val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
                                Box(modifier = Modifier.weight(1f)) {
                                    ExposedDropdownMenuBox(
                                        expanded = unitExpanded,
                                        onExpandedChange = { 
                                            focusManager.clearFocus()
                                            unitExpanded = it 
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedTextField(
                                            value = usageUnit,
                                            onValueChange = {},
                                            readOnly = true,
                                            label = { Text("Unit") },
                                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitExpanded) },
                                            modifier = Modifier
                                                .menuAnchor()
                                                .fillMaxWidth()
                                                .testTag("dropdown_unit_${ingredient.id}")
                                        )
                                        ExposedDropdownMenu(
                                            expanded = unitExpanded,
                                            onDismissRequest = { unitExpanded = false }
                                        ) {
                                            val supportedUnits = when (UnitConverter.getUnitType(latestPurchase?.unit ?: "Piece")) {
                                                "Weight" -> UnitConverter.WeightUnits
                                                "Volume" -> UnitConverter.VolumeUnits
                                                else -> listOf(latestPurchase?.unit ?: "Piece") + UnitConverter.QuantityUnits
                                            }.distinct()

                                            supportedUnits.forEach { u ->
                                                DropdownMenuItem(
                                                    text = { Text(u) },
                                                    onClick = {
                                                        onIngredientUnitsChange(ingredientUnits + (ingredient.id to u))
                                                        unitExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Math breakdown info
                            if (latestPurchase != null) {
                                val costPerPurchaseBaseUnit = latestPurchase.purchasePrice / latestPurchase.purchaseQuantity
                                val packagingExtrasText = if (latestPurchase.sealCost > 0 || latestPurchase.printingCost > 0) {
                                    " (incl. ₹${latestPurchase.sealCost} seal, ₹${latestPurchase.printingCost} print)"
                                } else ""
                                val dividedText = if (latestPurchase.largeCoverDistribution > 1) {
                                    " / divided by ${latestPurchase.largeCoverDistribution} packets"
                                } else ""

                                Column(modifier = Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Effective Purchase on $effectiveDate: ${latestPurchase.purchaseQuantity} ${latestPurchase.unit} for ₹${latestPurchase.purchasePrice}$packagingExtrasText$dividedText (Date: ${latestPurchase.purchaseDate}). Rate: ₹${String.format("%.4f", costPerUsageUnit)} per $usageUnit",
                                        fontSize = 10.sp,
                                        color = Color.Gray
                                    )
                                    val masterNewest = purchases.filter { it.ingredientId == ingredient.id }.maxWithOrNull(
                                        compareBy<IngredientPurchase> { UnitConverter.parseDateMillis(it.purchaseDate) }.thenBy { it.purchaseId }
                                    )
                                    if (masterNewest != null && masterNewest.purchaseId != latestPurchase.purchaseId && masterNewest.purchaseDate > effectiveDate) {
                                        Text(
                                            text = "ℹ️ Master has newer purchase: ₹${masterNewest.purchasePrice} on ${masterNewest.purchaseDate} (Select a date ≥ ${masterNewest.purchaseDate} to apply)",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "⚠️ No purchases added for this ingredient yet! Cost calculated as ₹0.00.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- DYNAMIC FORMULA & SAVE (Step 14, 15, 16) ---
        item {
            Spacer(modifier = Modifier.height(16.dp))
            
            // Calculate final cost
            var totalProductionCost = 0.0
            val formulasList = mutableListOf<String>()

            data class BreakdownItem(
                val name: String,
                val variety: String,
                val usageQty: Double,
                val usageUnit: String,
                val purchaseDate: String,
                val costPerUsageUnit: Double,
                val itemCost: Double
            )
            val breakdownList = mutableListOf<BreakdownItem>()

            checkedIngredients.forEach { id ->
                val ingredientObj = ingredients.find { it.id == id } ?: return@forEach
                val purchaseObj = UnitConverter.getEffectivePurchase(purchases, id, effectiveDate)
                val qty = ingredientUsages[id] ?: 0.0
                val unit = ingredientUnits[id] ?: UnitConverter.getDefaultUsageUnit(purchaseObj?.unit)
                
                val costPerUsageUnit = purchaseObj?.let { p ->
                    UnitConverter.calculateCostPerUsageUnit(
                        purchasePrice = p.purchasePrice,
                        purchaseQty = p.purchaseQuantity,
                        purchaseUnit = p.unit,
                        usageUnit = unit,
                        sealCost = p.sealCost,
                        printingCost = p.printingCost,
                        largeCoverDistribution = p.largeCoverDistribution
                    )
                } ?: 0.0
                val itemCost = costPerUsageUnit * qty
                totalProductionCost += itemCost
                if (itemCost > 0) {
                    formulasList.add("${ingredientObj.name} (₹${String.format("%.2f", itemCost)})")
                }
                breakdownList.add(
                    BreakdownItem(
                        name = ingredientObj.name,
                        variety = ingredientObj.variety,
                        usageQty = qty,
                        usageUnit = unit,
                        purchaseDate = purchaseObj?.purchaseDate ?: "N/A",
                        costPerUsageUnit = costPerUsageUnit,
                        itemCost = itemCost
                    )
                )
            }

            val sellingPrice = selectedPriceObj.sellingPrice
            val dynamicProfit = sellingPrice - totalProductionCost

            Card(
                modifier = Modifier.fillMaxWidth().testTag("summary_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Step 3: Formula & Profit Summary",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        OutlinedButton(
                            onClick = { showInspectionDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("btn_inspect_by_date")
                        ) {
                            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Check by Date", fontSize = 11.sp)
                        }
                    }

                    Divider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))

                    // Formula Breakdown Text (Step 14)
                    Text(
                        text = if (formulasList.isNotEmpty()) {
                            "Formula: " + formulasList.joinToString(" + ")
                        } else {
                            "Formula: No ingredients selected"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )

                    // Detailed Each Ingredient Amount Table
                    if (breakdownList.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Each Ingredient Cost Breakdown (Date: $effectiveDate):",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                breakdownList.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1.2f)) {
                                            Text(
                                                text = item.name + if (item.variety.isNotEmpty()) " (${item.variety})" else "",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${item.usageQty} ${item.usageUnit} @ ₹${String.format("%.4f", item.costPerUsageUnit)}/${item.usageUnit}",
                                                fontSize = 10.sp,
                                                color = Color.Gray
                                            )
                                        }
                                        Text(
                                            text = "₹${String.format("%.2f", item.itemCost)}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total Production Cost:", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            "₹${String.format("%.2f", totalProductionCost)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("total_production_cost")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Selling Price:", color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("₹${sellingPrice}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Resulting Profit:", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            "₹${String.format("%.2f", dynamicProfit)}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            color = if (dynamicProfit >= 0) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("resulting_profit")
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            if (editingCalculation != null) {
                                if (!hasChanges) {
                                    Toast.makeText(context, "No changes detected.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                
                                val updatedCalculation = editingCalculation!!.copy(
                                    productPriceId = selectedPriceObj.priceId,
                                    calculationDate = effectiveDate,
                                    totalProductionCost = totalProductionCost,
                                    sellingPriceSnapshot = sellingPrice,
                                    profitSnapshot = dynamicProfit
                                )

                                val itemsList = checkedIngredients.map { id ->
                                    val ing = ingredients.find { it.id == id }!!
                                    val p = UnitConverter.getEffectivePurchase(purchases, id, effectiveDate)
                                    val qty = ingredientUsages[id] ?: 0.0
                                    val u = ingredientUnits[id] ?: UnitConverter.getDefaultUsageUnit(p?.unit)
                                    
                                    val costPerUsageUnit = p?.let {
                                        UnitConverter.calculateCostPerUsageUnit(
                                            purchasePrice = p.purchasePrice,
                                            purchaseQty = p.purchaseQuantity,
                                            purchaseUnit = p.unit,
                                            usageUnit = u,
                                            sealCost = p.sealCost,
                                            printingCost = p.printingCost,
                                            largeCoverDistribution = p.largeCoverDistribution
                                        )
                                    } ?: 0.0

                                    CostCalculationItem(
                                        costCalculationId = editingCalculation!!.calculationId,
                                        ingredientId = id,
                                        ingredientName = ing.name,
                                        ingredientVariety = ing.variety,
                                        usageQuantity = qty,
                                        usageUnit = u,
                                        costPerUnitSnapshot = costPerUsageUnit,
                                        calculatedCost = costPerUsageUnit * qty,
                                        purchaseUnitSnapshot = p?.unit ?: u
                                    )
                                }

                                viewModel.updateCostCalculation(updatedCalculation, itemsList)
                                Toast.makeText(context, "Updated Cost Version v${editingCalculation!!.version}!", Toast.LENGTH_SHORT).show()
                                onEditingCalculationChange(updatedCalculation)
                                if (isDynamicProfitEnabled) {
                                    viewModel.recalculateHistoricalSales(effectiveDate, true)
                                }
                            } else {
                                val nextVersion = (activeCalculation?.version ?: 0) + 1
                                
                                val calculation = CostCalculation(
                                    productPriceId = selectedPriceObj.priceId,
                                    version = nextVersion,
                                    calculationDate = effectiveDate,
                                    totalProductionCost = totalProductionCost,
                                    sellingPriceSnapshot = sellingPrice,
                                    profitSnapshot = dynamicProfit,
                                    remarks = "Saved cost version v$nextVersion"
                                )

                                val itemsList = checkedIngredients.map { id ->
                                    val ing = ingredients.find { it.id == id }!!
                                    val p = UnitConverter.getEffectivePurchase(purchases, id, effectiveDate)
                                    val qty = ingredientUsages[id] ?: 0.0
                                    val u = ingredientUnits[id] ?: UnitConverter.getDefaultUsageUnit(p?.unit)
                                    
                                    val costPerUsageUnit = p?.let {
                                        UnitConverter.calculateCostPerUsageUnit(
                                            purchasePrice = p.purchasePrice,
                                            purchaseQty = p.purchaseQuantity,
                                            purchaseUnit = p.unit,
                                            usageUnit = u,
                                            sealCost = p.sealCost,
                                            printingCost = p.printingCost,
                                            largeCoverDistribution = p.largeCoverDistribution
                                        )
                                    } ?: 0.0

                                    CostCalculationItem(
                                        costCalculationId = 0, // Assigned inside transaction
                                        ingredientId = id,
                                        ingredientName = ing.name,
                                        ingredientVariety = ing.variety,
                                        usageQuantity = qty,
                                        usageUnit = u,
                                        costPerUnitSnapshot = costPerUsageUnit,
                                        calculatedCost = costPerUsageUnit * qty,
                                        purchaseUnitSnapshot = p?.unit ?: u
                                    )
                                }

                                viewModel.saveCostCalculation(calculation, itemsList)
                                Toast.makeText(context, "Locked & Saved Cost Version v$nextVersion!", Toast.LENGTH_SHORT).show()
                                if (isDynamicProfitEnabled) {
                                    viewModel.recalculateHistoricalSales(effectiveDate, true)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("btn_save_calculation"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(if (editingCalculation != null) Icons.Default.Save else Icons.Default.Lock, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (editingCalculation != null) "Update Cost Version v${editingCalculation!!.version}" else "Lock & Save Cost Version")
                    }
                }
            }
        }
    }

    // --- HISTORY DIALOG (Step 15, 16) ---
    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { onShowHistoryDialogChange(false) },
            title = { Text("Cost Calculation History") },
            text = {
                Box(modifier = Modifier.sizeIn(maxHeight = 450.dp)) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(variantCalculations) { calc ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Version v${calc.version}", fontWeight = FontWeight.Bold)
                                        Text(calc.calculationDate, fontSize = 11.sp, color = Color.Gray)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Production Cost: ₹${String.format("%.2f", calc.totalProductionCost)}", fontSize = 13.sp)
                                    Text("Selling Price: ₹${calc.sellingPriceSnapshot} | Profit: ₹${String.format("%.2f", calc.profitSnapshot)}", fontSize = 13.sp)
                                    
                                    Divider(modifier = Modifier.padding(vertical = 8.dp))
                                    Text("Ingredients Snapshot Used:", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    
                                    val snapshotItems = historicalItemsMap[calc.calculationId] ?: emptyList()
                                    if (snapshotItems.isEmpty()) {
                                        Text("No ingredients snapshotted", fontSize = 11.sp, color = Color.Gray)
                                    } else {
                                        snapshotItems.forEach { snap ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1.2f)) {
                                                    Text(
                                                        text = snap.ingredientName,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 12.sp
                                                    )
                                                    if (snap.ingredientVariety.isNotEmpty()) {
                                                        Text(
                                                            text = "Variety: ${snap.ingredientVariety}",
                                                            fontSize = 10.sp,
                                                            color = Color.Gray
                                                        )
                                                    }
                                                }
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text(
                                                        text = "${String.format("%.2f", snap.usageQuantity)} ${snap.usageUnit}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = "@ ₹${String.format("%.4f", snap.costPerUnitSnapshot)} / ${snap.usageUnit}",
                                                        fontSize = 9.sp,
                                                        color = Color.Gray
                                                    )
                                                }
                                                Column(
                                                    modifier = Modifier.weight(0.8f),
                                                    horizontalAlignment = Alignment.End
                                                ) {
                                                    Text(
                                                        text = "₹${String.format("%.2f", snap.calculatedCost)}",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                coroutineScope.launch {
                                                    val allPrices = viewModel.getAllPrices()
                                                    val priceObj = allPrices.find { it.priceId == calc.productPriceId }
                                                    if (priceObj != null) {
                                                        val prodObj = products.find { it.id == priceObj.productId }
                                                        if (prodObj != null) {
                                                            onSelectedCategoryChange(prodObj.productCategory)
                                                            onSelectedVarietyProductIdChange(prodObj.id)
                                                            onSelectedPriceIdChange(priceObj.priceId)
                                                            onEffectiveDateChange(calc.calculationDate)
                                                            onEditingCalculationChange(calc)
                                                            val items = historicalItemsMap[calc.calculationId] ?: viewModel.getCalculationItems(calc.calculationId).first()
                                                            val checked = mutableSetOf<Int>()
                                                            val usages = mutableMapOf<Int, Double>()
                                                            val units = mutableMapOf<Int, String>()
                                                            val typed = mutableMapOf<Int, String>()
                                                            items.forEach { item ->
                                                                checked.add(item.ingredientId)
                                                                usages[item.ingredientId] = item.usageQuantity
                                                                units[item.ingredientId] = item.usageUnit
                                                                typed[item.ingredientId] = if (item.usageQuantity == 0.0) "" else item.usageQuantity.toString()
                                                            }
                                                            onCheckedIngredientsChange(checked)
                                                            onIngredientUsagesChange(usages)
                                                            onIngredientUnitsChange(units)
                                                            typedUsages = typed
                                                            onIsProceededChange(true)
                                                            onShowHistoryDialogChange(false)
                                                        }
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(24.dp).testTag("btn_edit_calc_${calc.calculationId}")
                                        ) {
                                            Icon(Icons.Default.Edit, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        IconButton(
                                            onClick = {
                                                viewModel.deleteCalculation(calc)
                                                Toast.makeText(context, "Calculation deleted", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onShowHistoryDialogChange(false) }) {
                    Text("Close")
                }
            }
        )
    }

    // --- DATE-WISE COST INSPECTION DIALOG (Checking purpose) ---
    if (showInspectionDialog) {
        DateCostInspectionDialog(
            productName = selectedProductObj?.productName ?: "Product",
            varietyName = "",
            categoryName = selectedCategory,
            sellingPrice = selectedPriceObj?.sellingPrice ?: 0.0,
            checkedIngredients = checkedIngredients,
            ingredientUsages = ingredientUsages,
            ingredientUnits = ingredientUnits,
            ingredients = ingredients,
            purchases = purchases,
            initialDate = effectiveDate,
            onApplyDate = { appliedDate ->
                onEffectiveDateChange(appliedDate)
                showInspectionDialog = false
                Toast.makeText(context, "Applied calculation date: $appliedDate", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showInspectionDialog = false }
        )
    }
}

// ============================================
// DATE-WISE COST INSPECTION DIALOG
// ============================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateCostInspectionDialog(
    productName: String,
    varietyName: String,
    categoryName: String,
    sellingPrice: Double,
    checkedIngredients: Set<Int>,
    ingredientUsages: Map<Int, Double>,
    ingredientUnits: Map<Int, String>,
    ingredients: List<Ingredient>,
    purchases: List<IngredientPurchase>,
    initialDate: String,
    onApplyDate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var inspectDate by remember { mutableStateOf(initialDate) }

    // Quick historical dates from relevant purchases
    val relevantPurchaseDates = remember(checkedIngredients, purchases) {
        purchases.filter { checkedIngredients.contains(it.ingredientId) }
            .map { it.purchaseDate }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedDescending()
            .take(5)
    }

    data class InspectIngredientRow(
        val name: String,
        val variety: String,
        val usageQty: Double,
        val usageUnit: String,
        val appliedPurchase: IngredientPurchase?,
        val costPerUsageUnit: Double,
        val itemAmount: Double,
        val isFallback: Boolean
    )

    val rows = remember(inspectDate, checkedIngredients, ingredientUsages, ingredientUnits, purchases, ingredients) {
        checkedIngredients.mapNotNull { id ->
            val ing = ingredients.find { it.id == id } ?: return@mapNotNull null
            val p = UnitConverter.getEffectivePurchase(purchases, id, inspectDate)
            val qty = ingredientUsages[id] ?: 0.0
            val u = ingredientUnits[id] ?: UnitConverter.getDefaultUsageUnit(p?.unit)
            val unitCost = p?.let {
                UnitConverter.calculateCostPerUsageUnit(
                    purchasePrice = p.purchasePrice,
                    purchaseQty = p.purchaseQuantity,
                    purchaseUnit = p.unit,
                    usageUnit = u,
                    sealCost = p.sealCost,
                    printingCost = p.printingCost,
                    largeCoverDistribution = p.largeCoverDistribution
                )
            } ?: 0.0
            val isFallback = p != null && !UnitConverter.isDateOnOrBefore(p.purchaseDate, inspectDate)
            InspectIngredientRow(
                name = ing.name,
                variety = ing.variety,
                usageQty = qty,
                usageUnit = u,
                appliedPurchase = p,
                costPerUsageUnit = unitCost,
                itemAmount = unitCost * qty,
                isFallback = isFallback
            )
        }
    }

    val totalInspectionCost = rows.sumOf { it.itemAmount }
    val calculatedProfit = sellingPrice - totalInspectionCost
    val marginPct = if (sellingPrice > 0) (calculatedProfit / sellingPrice) * 100.0 else 0.0

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header (Fixed)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Date-wise Cost Inspector",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider()

                // Scrollable Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Notice banner
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Pick any date to inspect ingredient rates and total cost active on that date.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    // Product summary banner
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = productName.ifEmpty { "Selected Product" },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                if (categoryName.isNotEmpty()) {
                                    Text(
                                        text = "Category: $categoryName" + if (varietyName.isNotEmpty()) " • Variety: $varietyName" else "",
                                        fontSize = 12.sp,
                                        color = Color.Gray
                                    )
                                }
                            }
                            Text(
                                text = "Selling Price: ₹${String.format("%.2f", sellingPrice)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Date Picker Input Box
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = inspectDate,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Selected Check Date*") },
                            supportingText = { Text("Ingredient rates on or before $inspectDate are active", fontSize = 11.sp, color = Color.Gray) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_inspect_date"),
                            trailingIcon = {
                                IconButton(onClick = {
                                    val parts = inspectDate.split("-")
                                    val cal = Calendar.getInstance()
                                    val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                                    val m = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
                                    val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                                    DatePickerDialog(context, { _, year, month, dayOfMonth ->
                                        inspectDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                                    }, y, m, d).show()
                                }) {
                                    Icon(Icons.Default.DateRange, contentDescription = "Pick Date")
                                }
                            }
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable {
                                    val parts = inspectDate.split("-")
                                    val cal = Calendar.getInstance()
                                    val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                                    val m = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
                                    val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                                    DatePickerDialog(context, { _, year, month, dayOfMonth ->
                                        inspectDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                                    }, y, m, d).show()
                                }
                        )
                    }

                    // Quick Date Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                        FilterChip(
                            selected = inspectDate == todayStr,
                            onClick = { inspectDate = todayStr },
                            label = { Text("Today ($todayStr)", fontSize = 11.sp) }
                        )
                        relevantPurchaseDates.forEach { pDate ->
                            if (pDate != todayStr) {
                                FilterChip(
                                    selected = inspectDate == pDate,
                                    onClick = { inspectDate = pDate },
                                    label = { Text(pDate, fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    // Ingredients List Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ingredient Breakdown on $inspectDate:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${rows.size} ingredients",
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }

                    if (rows.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No ingredients selected or configured for this product.",
                                modifier = Modifier.padding(16.dp),
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }
                    } else {
                        rows.forEach { r ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1.2f)) {
                                            Text(
                                                text = r.name + if (r.variety.isNotEmpty()) " (${r.variety})" else "",
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            )
                                            Text(
                                                text = "${r.usageQty} ${r.usageUnit} @ ₹${String.format("%.4f", r.costPerUsageUnit)}/${r.usageUnit}",
                                                fontSize = 11.sp,
                                                color = Color.Gray
                                            )
                                        }
                                        Text(
                                            text = "₹${String.format("%.2f", r.itemAmount)}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (r.appliedPurchase != null) {
                                        val p = r.appliedPurchase
                                        val rateNote = if (r.isFallback) {
                                            "ℹ️ Date is prior to first purchase. Initial purchase rate applied: ₹${p.purchasePrice} on ${p.purchaseDate}"
                                        } else {
                                            "Active Purchase: ₹${p.purchasePrice} for ${p.purchaseQuantity} ${p.unit} on ${p.purchaseDate}"
                                        }
                                        Text(
                                            text = rateNote,
                                            fontSize = 10.sp,
                                            color = if (r.isFallback) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Text(
                                            text = "⚠️ No purchase found in master",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    // Total Summary Card
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Total Production Cost on $inspectDate:",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "₹${String.format("%.2f", totalInspectionCost)}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Selling Price:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("₹${String.format("%.2f", sellingPrice)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Resulting Profit:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(
                                    text = "₹${String.format("%.2f", calculatedProfit)} (${String.format("%.1f", marginPct)}%)",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (calculatedProfit >= 0) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Actions Footer (Fixed)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_close_inspect_dialog")
                    ) {
                        Text("Close")
                    }
                    Button(
                        onClick = { onApplyDate(inspectDate) },
                        modifier = Modifier.testTag("btn_apply_inspect_date")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apply Date ($inspectDate)")
                    }
                }
            }
        }
    }
}

// ============================================
// TAB 1: INGREDIENT MASTER CONTENT (Step 2)
// ============================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IngredientMasterTabContent(
    viewModel: AppViewModel,
    ingredients: List<Ingredient>,
    purchases: List<IngredientPurchase>
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }

    // Dialog trigger states
    var showAddEditIngredientDialog by remember { mutableStateOf(false) }
    var selectedIngredientForEdit by remember { mutableStateOf<Ingredient?>(null) }

    var showAddPurchaseDialog by remember { mutableStateOf(false) }
    var selectedIngredientForPurchase by remember { mutableStateOf<Ingredient?>(null) }
    var editingPurchase by remember { mutableStateOf<IngredientPurchase?>(null) }

    // Filter ingredients list (Step 19: Search, Filter)
    val filteredIngredients = remember(ingredients, searchQuery, categoryFilter) {
        ingredients.filter { ing ->
            val matchesSearch = ing.name.contains(searchQuery, ignoreCase = true) || 
                                ing.variety.contains(searchQuery, ignoreCase = true)
            val matchesCategory = categoryFilter == "All" || ing.category == categoryFilter
            matchesSearch && matchesCategory
        }
    }

    // Dynamic Categories derived
    val ingredientCategories = remember(ingredients) {
        listOf("All") + ingredients.map { it.category }.distinct().sorted()
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    selectedIngredientForEdit = null
                    showAddEditIngredientDialog = true
                },
                modifier = Modifier.testTag("fab_add_ingredient")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Ingredient")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search & Filter (Step 19)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search...") },
                    leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(20.dp)) },
                    trailingIcon = if (searchQuery.isNotEmpty() || categoryFilter != "All") {
                        {
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    categoryFilter = "All"
                                },
                                modifier = Modifier.testTag("btn_reset_filters").size(24.dp)
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = "Reset Filters", modifier = Modifier.size(16.dp))
                            }
                        }
                    } else null,
                    modifier = Modifier.height(48.dp).weight(1.5f).testTag("ingredient_search_bar"),
                    singleLine = true
                )

                var catFilterExpanded by remember { mutableStateOf(false) }
                Box(modifier = Modifier.height(48.dp).weight(1f)) {
                    OutlinedTextField(
                        value = categoryFilter,
                        onValueChange = {},
                        readOnly = true,
                        placeholder = { Text("Category") },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
                        modifier = Modifier.fillMaxWidth().testTag("ingredient_filter_dropdown")
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { catFilterExpanded = true }
                    )
                    DropdownMenu(
                        expanded = catFilterExpanded,
                        onDismissRequest = { catFilterExpanded = false }
                    ) {
                        ingredientCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    categoryFilter = cat
                                    catFilterExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Ingredients List
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredIngredients.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Text(
                                "No ingredients found. Create a new ingredient using the '+' button.",
                                modifier = Modifier.padding(24.dp),
                                color = Color.Gray
                            )
                        }
                    }
                }

                items(filteredIngredients) { ingredient ->
                    val ingredientPurchases = purchases.filter { it.ingredientId == ingredient.id }
                    val latestPurchase = ingredientPurchases.firstOrNull()

                    var isExpanded by remember { mutableStateOf(false) }

                    Card(
                        modifier = Modifier.fillMaxWidth().testTag("ingredient_master_card_${ingredient.id}"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ingredient.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    if (ingredient.variety.isNotEmpty()) {
                                        Text("Variety: ${ingredient.variety}", fontSize = 13.sp, color = Color.Gray)
                                    }
                                    Text("Category: ${ingredient.category} | Status: ${ingredient.status}", fontSize = 12.sp, color = Color.Gray)
                                }
                                
                                // Expand toggle
                                Row {
                                    IconButton(onClick = { isExpanded = !isExpanded }) {
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = "Expand Purchases"
                                        )
                                    }
                                    
                                    // More options Menu (Step 19: Edit, Delete, Duplicate)
                                    var actionMenuExpanded by remember { mutableStateOf(false) }
                                    Box {
                                        IconButton(onClick = { actionMenuExpanded = true }) {
                                            Icon(Icons.Default.MoreVert, null)
                                        }
                                        DropdownMenu(
                                            expanded = actionMenuExpanded,
                                            onDismissRequest = { actionMenuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Edit") },
                                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                                onClick = {
                                                    selectedIngredientForEdit = ingredient
                                                    showAddEditIngredientDialog = true
                                                    actionMenuExpanded = false
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Duplicate") },
                                                leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                                                onClick = {
                                                    viewModel.addIngredient(
                                                        name = ingredient.name + " Copy",
                                                        variety = ingredient.variety,
                                                        category = ingredient.category
                                                    )
                                                    Toast.makeText(context, "Duplicated ingredient", Toast.LENGTH_SHORT).show()
                                                    actionMenuExpanded = false
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Delete") },
                                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                                onClick = {
                                                    viewModel.deleteIngredient(ingredient)
                                                    Toast.makeText(context, "Ingredient deleted", Toast.LENGTH_SHORT).show()
                                                    actionMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Divider(modifier = Modifier.padding(vertical = 8.dp))

                            // Show quick summary of cost
                            if (latestPurchase != null) {
                                val costPerUnit = latestPurchase.purchasePrice / latestPurchase.purchaseQuantity
                                Text(
                                    text = "Latest Purchase Price: ₹${latestPurchase.purchasePrice} / ${latestPurchase.purchaseQuantity} ${latestPurchase.unit} (₹${String.format("%.2f", costPerUnit)} per ${latestPurchase.unit})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Text("No purchases logged. Click expanded menu to add.", fontSize = 12.sp, color = Color.Gray)
                            }

                            // EXPANDED PURCHASES LIST (Step 4, 19)
                            AnimatedVisibility(
                                visible = isExpanded,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Purchase History", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Button(
                                            onClick = {
                                                selectedIngredientForPurchase = ingredient
                                                showAddPurchaseDialog = true
                                            },
                                            modifier = Modifier.testTag("btn_add_purchase_${ingredient.id}")
                                        ) {
                                            Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Add Purchase", fontSize = 11.sp)
                                        }
                                    }

                                    if (ingredientPurchases.isEmpty()) {
                                        Text("No purchases logged yet.", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 6.dp))
                                    } else {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            ingredientPurchases.forEach { p ->
                                                Card(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                                ) {
                                                    Column(modifier = Modifier.padding(8.dp)) {
                                                        val isFillCover = ingredient.category == "Fill Cover"
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                text = if (isFillCover) "Amount: ₹${p.purchasePrice} for ${p.purchaseQuantity} ${p.unit}" else "Price: ₹${p.purchasePrice} for ${p.purchaseQuantity} ${p.unit}",
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 12.sp
                                                            )
                                                            Text(p.purchaseDate, fontSize = 10.sp, color = Color.Gray)
                                                        }
                                                        
                                                        if (isFillCover) {
                                                            val costPerPacket = p.purchasePrice / (p.purchaseQuantity * p.largeCoverDistribution.coerceAtLeast(1).toDouble())
                                                            Text("Packets fillable per pack: ${p.largeCoverDistribution}", fontSize = 11.sp)
                                                            Text("Cost Per Filled Packet: ₹${String.format("%.4f", costPerPacket)}", fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                                        } else {
                                                            val effectiveCostPerUnit = p.purchasePrice / p.purchaseQuantity
                                                            Text("Effective Cost: ₹${String.format("%.4f", effectiveCostPerUnit)} per ${p.unit}", fontSize = 11.sp)
                                                            
                                                            // Show cover specific details if available
                                                            if (p.sealCost > 0 || p.printingCost > 0 || p.largeCoverDistribution > 1) {
                                                                var detailsStr = ""
                                                                if (p.sealCost > 0) detailsStr += "Seal Cost: ₹${p.sealCost} | "
                                                                if (p.printingCost > 0) detailsStr += "Print Cost: ₹${p.printingCost} | "
                                                                if (p.largeCoverDistribution > 1) detailsStr += "Large Divisor: ${p.largeCoverDistribution}"
                                                                Text(detailsStr.trimEnd(' ', '|'), fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                                            }

                                                            if (!p.supplier.isNullOrEmpty()) {
                                                                Text("Supplier: ${p.supplier}", fontSize = 10.sp, color = Color.Gray)
                                                            }
                                                            if (!p.remarks.isNullOrEmpty()) {
                                                                Text("Remarks: ${p.remarks}", fontSize = 10.sp, color = Color.Gray)
                                                            }
                                                        }

                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.End,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            IconButton(
                                                                onClick = {
                                                                    selectedIngredientForPurchase = ingredient
                                                                    editingPurchase = p
                                                                    showAddPurchaseDialog = true
                                                                },
                                                                modifier = Modifier.size(24.dp).testTag("btn_edit_purchase_${p.purchaseId}")
                                                            ) {
                                                                Icon(Icons.Default.Edit, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                                            }
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            IconButton(
                                                                onClick = {
                                                                    viewModel.deletePurchase(p)
                                                                    Toast.makeText(context, "Purchase deleted", Toast.LENGTH_SHORT).show()
                                                                },
                                                                modifier = Modifier.size(24.dp)
                                                            ) {
                                                                Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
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
                }
            }
        }
    }

    // --- ADD/EDIT INGREDIENT DIALOG (Step 2, 19) ---
    if (showAddEditIngredientDialog) {
        var name by remember { mutableStateOf(selectedIngredientForEdit?.name ?: "") }
        var variety by remember { mutableStateOf(selectedIngredientForEdit?.variety ?: "") }
        var category by remember { mutableStateOf(selectedIngredientForEdit?.category ?: "") }

        val categoryOptions = listOf("Popcorn", "Chips", "Mixture", "Corn", "Seasoning", "Oil", "Cover", "Sticker", "Cup", "Petrol", "Electricity", "Other")

        AlertDialog(
            onDismissRequest = { showAddEditIngredientDialog = false },
            title = { Text(if (selectedIngredientForEdit == null) "Add New Ingredient" else "Edit Ingredient") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Ingredient Product Name") },
                        modifier = Modifier.fillMaxWidth().testTag("input_ingredient_name"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = variety,
                        onValueChange = { variety = it },
                        label = { Text("Variety") },
                        modifier = Modifier.fillMaxWidth().testTag("input_ingredient_variety"),
                        singleLine = true
                    )

                    var catDropdownExpanded by remember { mutableStateOf(false) }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = category.ifEmpty { "Select Category" },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
                            modifier = Modifier.fillMaxWidth().testTag("input_ingredient_category_dropdown")
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { catDropdownExpanded = true }
                        )
                        DropdownMenu(
                            expanded = catDropdownExpanded,
                            onDismissRequest = { catDropdownExpanded = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            categoryOptions.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt) },
                                    onClick = {
                                        category = opt
                                        catDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Also allow typing a custom category if they want
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Or Type Custom Category") },
                        modifier = Modifier.fillMaxWidth().testTag("input_ingredient_category_text"),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.trim().isEmpty() || category.trim().isEmpty()) {
                            Toast.makeText(context, "Please fill in Name and Category", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (selectedIngredientForEdit == null) {
                            viewModel.addIngredient(name.trim(), variety.trim(), category.trim())
                            Toast.makeText(context, "Ingredient added successfully", Toast.LENGTH_SHORT).show()
                        } else {
                            viewModel.updateIngredient(
                                selectedIngredientForEdit!!.copy(
                                    name = name.trim(),
                                    variety = variety.trim(),
                                    category = category.trim()
                                )
                            )
                            Toast.makeText(context, "Ingredient updated successfully", Toast.LENGTH_SHORT).show()
                        }
                        showAddEditIngredientDialog = false
                    },
                    modifier = Modifier.testTag("btn_confirm_ingredient")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddEditIngredientDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // --- ADD/EDIT PURCHASE DIALOG (Step 4, 6) ---
    if (showAddPurchaseDialog && (selectedIngredientForPurchase != null || editingPurchase != null)) {
        val ingredient = selectedIngredientForPurchase ?: ingredients.find { it.id == editingPurchase?.ingredientId }
        
        if (ingredient == null) {
            showAddPurchaseDialog = false
            editingPurchase = null
            selectedIngredientForPurchase = null
        } else {
            val isFillCover = ingredient.category == "Fill Cover"
            val isEditing = editingPurchase != null

            var qtyStr by remember(editingPurchase, selectedIngredientForPurchase) { mutableStateOf(editingPurchase?.purchaseQuantity?.toString() ?: "") }
            var unit by remember(editingPurchase, selectedIngredientForPurchase) { mutableStateOf(editingPurchase?.unit ?: (if (ingredient.category.lowercase(Locale.getDefault()) == "oil") "L" else "kg")) }
            var priceStr by remember(editingPurchase, selectedIngredientForPurchase) { mutableStateOf(editingPurchase?.purchasePrice?.toString() ?: "") }
            var date by remember(editingPurchase, selectedIngredientForPurchase) { mutableStateOf(editingPurchase?.purchaseDate ?: SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())) }
            var supplier by remember(editingPurchase, selectedIngredientForPurchase) { mutableStateOf(editingPurchase?.supplier ?: "") }
            var remarks by remember(editingPurchase, selectedIngredientForPurchase) { mutableStateOf(editingPurchase?.remarks ?: "") }

            var largeCoverDistributionStr by remember(editingPurchase, selectedIngredientForPurchase) { mutableStateOf(editingPurchase?.largeCoverDistribution?.toString() ?: "1") }

            val isCoverCategory = ingredient.category.lowercase(Locale.getDefault()).contains("cover") || 
                                  ingredient.name.lowercase(Locale.getDefault()).contains("cover")

            AlertDialog(
                onDismissRequest = { 
                    showAddPurchaseDialog = false
                    editingPurchase = null
                    selectedIngredientForPurchase = null
                },
                title = { Text(if (isEditing) "Edit Purchase for ${ingredient.name}" else "Log Purchase for ${ingredient.name}") },
                text = {
                    Box(modifier = Modifier.sizeIn(maxHeight = 450.dp)) {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                OutlinedTextField(
                                    value = qtyStr,
                                    onValueChange = { qtyStr = it },
                                    label = { Text("Purchase Quantity") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth().testTag("input_purchase_qty"),
                                    singleLine = true
                                )
                            }

                            // Unit Selector (Step 3)
                            item {
                                var unitDropdownExpanded by remember { mutableStateOf(false) }
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = unit,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Unit") },
                                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
                                        modifier = Modifier.fillMaxWidth().testTag("input_purchase_unit")
                                    )
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clickable { unitDropdownExpanded = true }
                                    )
                                    DropdownMenu(
                                        expanded = unitDropdownExpanded,
                                        onDismissRequest = { unitDropdownExpanded = false }
                                    ) {
                                        UnitConverter.AllUnits.forEach { u ->
                                            DropdownMenuItem(
                                                text = { Text(u) },
                                                onClick = {
                                                    unit = u
                                                    unitDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            item {
                                OutlinedTextField(
                                    value = priceStr,
                                    onValueChange = { priceStr = it },
                                    label = { Text(if (isFillCover) "Purchase Amount (₹)" else "Purchase Price (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth().testTag("input_purchase_price"),
                                    singleLine = true
                                )
                            }

                            item {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = date,
                                        onValueChange = { },
                                        readOnly = true,
                                        label = { Text("Purchase Date (yyyy-MM-dd)") },
                                        modifier = Modifier.fillMaxWidth().testTag("input_purchase_date"),
                                        trailingIcon = {
                                            IconButton(onClick = {
                                                val parts = date.split("-")
                                                val cal = Calendar.getInstance()
                                                val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                                                val m = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
                                                val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                                                DatePickerDialog(context, { _, year, month, dayOfMonth ->
                                                    val formattedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                                                    date = formattedDate
                                                }, y, m, d).show()
                                            }) {
                                                Icon(Icons.Default.DateRange, contentDescription = "Select Date")
                                            }
                                        }
                                    )
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clickable {
                                                val parts = date.split("-")
                                                val cal = Calendar.getInstance()
                                                val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                                                val m = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
                                                val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                                                DatePickerDialog(context, { _, year, month, dayOfMonth ->
                                                    val formattedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                                                    date = formattedDate
                                                }, y, m, d).show()
                                            }
                                    )
                                }
                            }

                            if (!isFillCover) {
                                item {
                                    OutlinedTextField(
                                        value = supplier,
                                        onValueChange = { supplier = it },
                                        label = { Text("Supplier (optional)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                }

                                item {
                                    OutlinedTextField(
                                        value = remarks,
                                        onValueChange = { remarks = it },
                                        label = { Text("Remarks (optional)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                }
                            }

                            // Show Large Cover Distribution input for either regular "Cover" (if isCoverCategory) OR "Fill Cover"
                            if (isFillCover || isCoverCategory) {
                                item {
                                    OutlinedTextField(
                                        value = largeCoverDistributionStr,
                                        onValueChange = { largeCoverDistributionStr = it },
                                        label = { Text(if (isFillCover) "Number of Small Packets that can be filled from 1 pack" else "Large Cover Distribution (e.g. contains 10 packets)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth().testTag("input_large_divisor"),
                                        singleLine = true
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val qty = qtyStr.toDoubleOrNull() ?: 0.0
                            val price = priceStr.toDoubleOrNull() ?: 0.0
                            if (qty <= 0 || price <= 0) {
                                Toast.makeText(context, "Please enter valid Quantity and Price", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            
                            val largeDivisor = largeCoverDistributionStr.toIntOrNull() ?: 1

                            if (isEditing) {
                                val updated = editingPurchase!!.copy(
                                    purchaseQuantity = qty,
                                    unit = unit,
                                    purchasePrice = price,
                                    purchaseDate = date.trim(),
                                    supplier = if (isFillCover) null else supplier.trim().ifEmpty { null },
                                    remarks = if (isFillCover) null else remarks.trim().ifEmpty { null },
                                    sealCost = 0.0,
                                    printingCost = 0.0,
                                    largeCoverDistribution = largeDivisor
                                )
                                viewModel.updatePurchase(updated)
                                Toast.makeText(context, "Purchase updated!", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.addPurchase(
                                    ingredientId = ingredient.id,
                                    quantity = qty,
                                    unit = unit,
                                    price = price,
                                    date = date.trim(),
                                    supplier = if (isFillCover) null else supplier.trim().ifEmpty { null },
                                    remarks = if (isFillCover) null else remarks.trim().ifEmpty { null },
                                    sealCost = 0.0,
                                    printingCost = 0.0,
                                    largeCoverDistribution = largeDivisor
                                )
                                Toast.makeText(context, "Purchase logged!", Toast.LENGTH_SHORT).show()
                            }

                            showAddPurchaseDialog = false
                            editingPurchase = null
                            selectedIngredientForPurchase = null
                        },
                        modifier = Modifier.testTag("btn_confirm_purchase")
                    ) {
                        Text(if (isEditing) "Save" else "Add")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { 
                        showAddPurchaseDialog = false
                        editingPurchase = null
                        selectedIngredientForPurchase = null
                    }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
