package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import androidx.room.withTransaction
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class AppRepository(
    val database: AppDatabase,
    private val locationDao: LocationDao,
    private val shopDao: ShopDao,
    private val productDao: ProductDao,
    private val productPriceDao: ProductPriceDao,
    private val salesDao: SalesDao,
    private val timetableDao: TimetableDao,
    private val dailyTargetDao: DailyTargetDao,
    private val badgeDao: BadgeDao,
    private val errorLogDao: ErrorLogDao,
    private val dailyTaskDao: DailyTaskDao,
    private val dynamicCostDao: DynamicCostDao,
    private val shopRemarkDao: ShopRemarkDao,
    private val businessExpenseDao: BusinessExpenseDao,
    private val productCostDao: ProductCostDao,
    private val salesTargetDao: SalesTargetDao = database.salesTargetDao(),
    private val paymentInvoiceDao: PaymentInvoiceDao = database.paymentInvoiceDao(),
    private val salesPaymentDao: SalesPaymentDao = database.salesPaymentDao()
) {
    // --- Payment Invoice Queries ---
    val allInvoices: Flow<List<PaymentInvoice>> = paymentInvoiceDao.getAllInvoices()
    fun getInvoicesForShop(shopNumber: String): Flow<List<PaymentInvoice>> = paymentInvoiceDao.getInvoicesForShop(shopNumber)
    suspend fun insertInvoice(invoice: PaymentInvoice): Long = paymentInvoiceDao.insertInvoice(invoice)
    suspend fun updateInvoice(invoice: PaymentInvoice) = paymentInvoiceDao.updateInvoice(invoice)
    suspend fun deleteInvoice(invoice: PaymentInvoice) = paymentInvoiceDao.deleteInvoice(invoice)
    suspend fun deleteInvoiceById(id: Int) = paymentInvoiceDao.deleteInvoiceById(id)
    suspend fun getInvoiceById(id: Int): PaymentInvoice? = paymentInvoiceDao.getInvoiceById(id)
    suspend fun getInvoiceByNumber(number: String): PaymentInvoice? = paymentInvoiceDao.getInvoiceByNumber(number)
    suspend fun getAllInvoicesDirect(): List<PaymentInvoice> = paymentInvoiceDao.getAllInvoicesDirect()
    suspend fun insertInvoices(invoices: List<PaymentInvoice>) = paymentInvoiceDao.insertInvoices(invoices)
    suspend fun deleteAllInvoices() = paymentInvoiceDao.deleteAllInvoices()

    // --- Sales Target Queries ---
    fun getSalesTargetsForDate(date: String): Flow<List<SalesTargetItem>> = salesTargetDao.getTargetsForDate(date)
    fun getAllSalesTargets(): Flow<List<SalesTargetItem>> = salesTargetDao.getAllTargets()
    suspend fun insertSalesTargetItem(item: SalesTargetItem): Long = salesTargetDao.insertTargetItem(item)
    suspend fun updateSalesTargetItem(item: SalesTargetItem) = salesTargetDao.updateTargetItem(item)
    suspend fun deleteSalesTargetItem(item: SalesTargetItem) = salesTargetDao.deleteTargetItem(item)
    suspend fun deleteSalesTargetItemById(id: Int) = salesTargetDao.deleteTargetItemById(id)
    suspend fun saveTodaySalesTargets(targetDate: String, items: List<SalesTargetItem>) {
        salesTargetDao.deleteTargetsForDate(targetDate)
        salesTargetDao.insertTargetItems(items)
    }
    suspend fun getAllSalesTargetsDirect(): List<SalesTargetItem> = salesTargetDao.getAllTargetsDirect()
    suspend fun insertSalesTargets(items: List<SalesTargetItem>) = salesTargetDao.insertTargetItems(items)
    suspend fun deleteAllSalesTargets() = salesTargetDao.deleteAllTargets()

    // --- Product Cost Calculator Queries ---
    val allProductCostIngredients: Flow<List<ProductCostIngredient>> = productCostDao.getAllIngredients()
    suspend fun insertProductCostIngredient(ingredient: ProductCostIngredient): Long = productCostDao.insertIngredient(ingredient)
    suspend fun updateProductCostIngredient(ingredient: ProductCostIngredient) = productCostDao.updateIngredient(ingredient)
    suspend fun deleteProductCostIngredient(ingredient: ProductCostIngredient) = productCostDao.deleteIngredient(ingredient)

    val allProductCostCalculations: Flow<List<ProductCostCalculation>> = productCostDao.getAllCalculations()
    suspend fun insertProductCostCalculation(calculation: ProductCostCalculation): Long = productCostDao.insertCalculation(calculation)
    suspend fun deleteProductCostCalculation(calculation: ProductCostCalculation) = productCostDao.deleteCalculation(calculation)

    suspend fun getAllProductCostIngredientsDirect(): List<ProductCostIngredient> = productCostDao.getAllIngredientsDirect()
    suspend fun getAllProductCostCalculationsDirect(): List<ProductCostCalculation> = productCostDao.getAllCalculationsDirect()
    suspend fun insertProductCostIngredients(ingredients: List<ProductCostIngredient>) = productCostDao.insertIngredients(ingredients)
    suspend fun insertProductCostCalculations(calculations: List<ProductCostCalculation>) = productCostDao.insertCalculations(calculations)
    suspend fun deleteAllProductCostIngredients() = productCostDao.deleteAllIngredients()
    suspend fun deleteAllProductCostCalculations() = productCostDao.deleteAllCalculations()

    // --- Business Expense Queries ---
    val allExpenses: Flow<List<BusinessExpense>> = businessExpenseDao.getAllExpenses()
    suspend fun insertExpense(expense: BusinessExpense): Long = businessExpenseDao.insertExpense(expense)
    suspend fun updateExpense(expense: BusinessExpense) = businessExpenseDao.updateExpense(expense)
    suspend fun deleteExpense(expense: BusinessExpense) = businessExpenseDao.deleteExpense(expense)
    suspend fun deleteExpenseById(id: Int) = businessExpenseDao.deleteExpenseById(id)
    suspend fun getAllExpensesDirect(): List<BusinessExpense> = businessExpenseDao.getAllExpensesDirect()
    suspend fun insertExpenses(expenses: List<BusinessExpense>) = businessExpenseDao.insertExpenses(expenses)
    suspend fun deleteAllExpenses() = businessExpenseDao.deleteAllExpenses()

    // --- Shop Remark Queries ---
    val allRemarks: Flow<List<ShopRemark>> = shopRemarkDao.getAllRemarks()
    suspend fun getAllRemarksDirect(): List<ShopRemark> = shopRemarkDao.getAllRemarksDirect()
    suspend fun insertRemark(remark: ShopRemark): Long = shopRemarkDao.insertRemark(remark)
    suspend fun insertRemarks(remarks: List<ShopRemark>) = shopRemarkDao.insertRemarks(remarks)
    suspend fun updateRemark(remark: ShopRemark) = shopRemarkDao.updateRemark(remark)
    suspend fun deleteRemark(remark: ShopRemark) = shopRemarkDao.deleteRemark(remark)
    suspend fun deleteAllRemarks() = shopRemarkDao.deleteAllRemarks()
    suspend fun deleteRemarkById(id: Int) = shopRemarkDao.deleteRemarkById(id)
    suspend fun getRemarkBySalesId(salesId: Int): ShopRemark? = shopRemarkDao.getRemarkBySalesId(salesId)
    suspend fun deleteRemarkBySalesId(salesId: Int) = shopRemarkDao.deleteRemarkBySalesId(salesId)
    suspend fun deleteRemarksByShopNumber(shopNumber: String) = shopRemarkDao.deleteRemarksByShopNumber(shopNumber)

    // --- Error Log Queries ---
    val allErrorLogs: Flow<List<ErrorLog>> = errorLogDao.getAllErrorLogs()
    suspend fun insertErrorLog(errorLog: ErrorLog) = errorLogDao.insertErrorLog(errorLog)
    suspend fun clearErrorLogs() = errorLogDao.clearErrorLogs()

    // --- Badge Queries ---
    val allBadges: Flow<List<Badge>> = badgeDao.getAllBadges()
    val unlockedBadges: Flow<List<UserBadge>> = badgeDao.getUnlockedBadges()
    suspend fun insertBadge(badge: Badge) = badgeDao.insertBadge(badge)
    suspend fun unlockBadge(badgeId: String) = badgeDao.unlockBadge(UserBadge(badgeId, System.currentTimeMillis()))
    suspend fun revokeBadge(badgeId: String) = badgeDao.revokeBadge(badgeId)

    // --- Weekly Timetable Queries ---
    val allTimetableEntries: Flow<List<TimetableEntry>> = timetableDao.getAllTimetableEntries()
    // ... (rest of the file)
    // --- Daily Target Queries ---
    val dailyTarget: Flow<DailyTarget?> = dailyTargetDao.getDailyTarget()
    suspend fun insertDailyTarget(target: DailyTarget) = dailyTargetDao.insertDailyTarget(target)

    suspend fun updateTimetableEntry(entry: TimetableEntry) = timetableDao.updateTimetableEntry(entry)
    suspend fun getDirectTimetableEntries(): List<TimetableEntry> = timetableDao.getDirectTimetableEntries()
    suspend fun insertTimetableEntries(entries: List<TimetableEntry>) = timetableDao.insertTimetableEntries(entries)

    suspend fun resetAllTimetableEntries() {
        val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        val resetEntries = days.map { day ->
            TimetableEntry(dayOfWeek = day, locationNumbers = emptyList(), notes = "")
        }
        timetableDao.insertTimetableEntries(resetEntries)
    }

    suspend fun initializeTimetableIfNeeded() {
        val existing = timetableDao.getDirectTimetableEntries()
        val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        val missingDays = days.filter { day -> existing.none { it.dayOfWeek.equals(day, ignoreCase = true) } }
        
        if (missingDays.isNotEmpty()) {
            val newEntries = missingDays.map { day ->
                TimetableEntry(dayOfWeek = day)
            }
            timetableDao.insertTimetableEntries(newEntries)
        }
    }

    // --- Location Master Queries ---
    val allLocations: Flow<List<LocationMaster>> = locationDao.getAllLocations()
    suspend fun insertLocation(location: LocationMaster) = locationDao.insertLocation(location)
    suspend fun insertLocations(locations: List<LocationMaster>) = locationDao.insertLocations(locations)
    suspend fun updateLocation(location: LocationMaster) = locationDao.updateLocation(location)
    suspend fun deleteLocation(location: LocationMaster) = locationDao.deleteLocation(location)
    suspend fun deleteAllLocations() = locationDao.deleteAllLocations()
    suspend fun getLocationByNumber(number: String) = locationDao.getLocationByNumber(number)

    // --- Shop Master Queries ---
    val allShops: Flow<List<ShopMaster>> = shopDao.getAllShops()
    fun getShopsWithLastSale(): Flow<List<ShopWithLastSale>> = shopDao.getShopsWithLastSale()
    suspend fun insertShop(shop: ShopMaster) {
        database.withTransaction {
            shopDao.insertShop(shop)
            salesDao.updateSalesShopDetails(shop.shopNumber, shop.storeName, shop.locationNumber)
        }
    }
    suspend fun insertShops(shops: List<ShopMaster>) {
        android.util.Log.d("SnackRouteDiagnostic", "Starting Room transaction: insertShops for ${shops.size} shops")
        database.withTransaction {
            shopDao.insertShops(shops)
            shops.forEach { shop ->
                salesDao.updateSalesShopDetails(shop.shopNumber, shop.storeName, shop.locationNumber)
            }
        }
        android.util.Log.d("SnackRouteDiagnostic", "Finished Room transaction: insertShops")
    }
    suspend fun updateShop(oldShopNumber: String, shop: ShopMaster) {
        database.withTransaction {
            if (oldShopNumber != shop.shopNumber) {
                val oldRecord = shopDao.getShopByNumber(oldShopNumber)
                if (oldRecord != null) {
                    shopDao.deleteShop(oldRecord)
                }
                shopDao.insertShop(shop)
                salesDao.updateSalesShopNumber(oldShopNumber, shop.shopNumber)
            } else {
                shopDao.updateShop(shop)
            }
            salesDao.updateSalesShopDetails(shop.shopNumber, shop.storeName, shop.locationNumber)
        }
    }
    suspend fun deleteShop(shop: ShopMaster) = shopDao.deleteShop(shop)
    suspend fun deleteAllShops() = shopDao.deleteAllShops()
    suspend fun getShopByNumber(number: String) = shopDao.getShopByNumber(number)

    suspend fun generateNextShopNumber(): String {
        return try {
            val numbers = shopDao.getAllShopNumbers()
            if (numbers.isEmpty()) {
                "1"
            } else {
                val hasShopPrefix = numbers.any { it.startsWith("SHOP", ignoreCase = true) }
                val existingInts = numbers.mapNotNull { num ->
                    num.filter { it.isDigit() }.toIntOrNull()
                }.toSet()
                
                var candidate = 1
                while (existingInts.contains(candidate)) {
                    candidate++
                }
                
                if (hasShopPrefix) {
                    "SHOP" + String.format("%04d", candidate)
                } else {
                    candidate.toString()
                }
            }
        } catch (e: Exception) {
            "1"
        }
    }

    // --- Product Master Queries ---
    val allProducts: Flow<List<ProductMaster>> = productDao.getAllProducts()
    suspend fun insertProduct(product: ProductMaster) = productDao.insertProduct(product)
    suspend fun updateProduct(product: ProductMaster) = productDao.updateProduct(product)
    suspend fun deleteProductWithPrices(product: ProductMaster) {
        database.withTransaction {
            productPriceDao.deletePricesForProduct(product.id)
            productDao.deleteProduct(product)
        }
    }
    suspend fun deleteAllProducts() {
        database.withTransaction {
            productPriceDao.deleteAllPrices()
            productDao.deleteAllProducts()
        }
    }
    suspend fun getProductByName(name: String) = productDao.getProductByName(name)

    suspend fun insertProductWithPrices(product: ProductMaster, prices: List<ProductPrice>) {
        database.withTransaction {
            val productId = productDao.insertProduct(product)
            prices.forEach {
                productPriceDao.insertPrice(it.copy(productId = productId.toInt()))
            }
        }
    }

    // --- Product Price Queries ---
    fun getPricesForProduct(productId: Int) = productPriceDao.getPricesForProduct(productId)
    suspend fun getAllPrices() = productPriceDao.getAllPrices()
    fun getAllPricesFlow() = productPriceDao.getAllPricesFlow()
    suspend fun insertPrice(price: ProductPrice) = productPriceDao.insertPrice(price)
    suspend fun updatePrice(price: ProductPrice) = productPriceDao.updatePrice(price)
    suspend fun deletePrice(price: ProductPrice) = productPriceDao.deletePrice(price)
    suspend fun deletePricesForProduct(productId: Int) = productPriceDao.deletePricesForProduct(productId)

    // --- Sales Entry Queries ---
    val allSales: Flow<List<SalesEntry>> = salesDao.getAllSales()
    suspend fun getSalesForShopsDirect(shopNumbers: List<String>): List<SalesEntry> = salesDao.getSalesForShopsDirect(shopNumbers)
    suspend fun insertSales(sales: SalesEntry) = salesDao.insertSales(sales)
    suspend fun insertSalesList(salesList: List<SalesEntry>) = salesDao.insertSalesList(salesList)
    suspend fun updateSales(sales: SalesEntry) = salesDao.updateSales(sales)
    suspend fun updateSalesList(salesList: List<SalesEntry>) = salesDao.updateSalesList(salesList)
    suspend fun deleteSales(sales: SalesEntry) = salesDao.deleteSales(sales)
    suspend fun deleteAllSales() = salesDao.deleteAllSales()
    suspend fun deleteSalesBySessionId(sessionId: String) = salesDao.deleteSalesBySessionId(sessionId)
    suspend fun deleteSalesById(id: Int) = salesDao.deleteSalesById(id)
    suspend fun saveSalesSession(salesList: List<SalesEntry>, oldSessionId: String?, legacyIdToDelete: Int?) {
        database.withTransaction {
            if (!oldSessionId.isNullOrEmpty()) {
                salesDao.deleteSalesBySessionId(oldSessionId)
            } else if (legacyIdToDelete != null && legacyIdToDelete != 0) {
                salesDao.deleteSalesById(legacyIdToDelete)
            }
            salesDao.insertSalesList(salesList)
        }
    }

    // --- Sales Payment Transaction Queries ---
    val allSalesPayments: Flow<List<SalesPayment>> = salesPaymentDao.getAllSalesPayments()
    fun getPaymentsForSession(sessionId: String): Flow<List<SalesPayment>> = salesPaymentDao.getPaymentsForSession(sessionId)
    suspend fun getPaymentsForSessionDirect(sessionId: String): List<SalesPayment> = salesPaymentDao.getPaymentsForSessionDirect(sessionId)
    suspend fun getAllSalesPaymentsDirect(): List<SalesPayment> = salesPaymentDao.getAllSalesPaymentsDirect()
    suspend fun insertSalesPayment(payment: SalesPayment): Long = salesPaymentDao.insertPayment(payment)
    suspend fun insertSalesPayments(payments: List<SalesPayment>) = salesPaymentDao.insertPayments(payments)
    suspend fun updateSalesPayment(payment: SalesPayment) = salesPaymentDao.updatePayment(payment)
    suspend fun deleteSalesPayment(payment: SalesPayment) = salesPaymentDao.deletePayment(payment)
    suspend fun deleteSalesPaymentById(id: Int) = salesPaymentDao.deletePaymentById(id)
    suspend fun deleteSalesPaymentsBySessionId(sessionId: String) = salesPaymentDao.deletePaymentsBySessionId(sessionId)
    suspend fun deleteAllSalesPayments() = salesPaymentDao.deleteAllSalesPayments()
    suspend fun getSalesBySessionIdDirect(sessionId: String): List<SalesEntry> = salesDao.getSalesBySessionIdDirect(sessionId)

    suspend fun saveSalesSessionWithPayments(
        salesList: List<SalesEntry>,
        oldSessionId: String?,
        legacyIdToDelete: Int?,
        newSessionId: String?,
        replacementPayments: List<SalesPayment>?
    ) {
        database.withTransaction {
            if (!oldSessionId.isNullOrEmpty()) {
                salesDao.deleteSalesBySessionId(oldSessionId)
            } else if (legacyIdToDelete != null && legacyIdToDelete != 0) {
                salesDao.deleteSalesById(legacyIdToDelete)
            }
            salesDao.insertSalesList(salesList)
            if (replacementPayments != null) {
                if (!oldSessionId.isNullOrEmpty()) {
                    salesPaymentDao.deletePaymentsBySessionId(oldSessionId)
                }
                if (!newSessionId.isNullOrEmpty() && newSessionId != oldSessionId) {
                    salesPaymentDao.deletePaymentsBySessionId(newSessionId)
                }
                if (replacementPayments.isNotEmpty()) {
                    salesPaymentDao.insertPayments(replacementPayments)
                }
            }
        }
    }

    suspend fun syncSessionPaymentSummary(sessionId: String) {
        database.withTransaction {
            val sessionSales = salesDao.getSalesBySessionIdDirect(sessionId)
            if (sessionSales.isEmpty()) return@withTransaction
            val payments = salesPaymentDao.getPaymentsForSessionDirect(sessionId)
            val totalPaid = payments.sumOf { it.amount }.coerceAtLeast(0.0)
            val latestPayDate = payments.maxOfOrNull { it.paymentDate }
            val sessionTotal = sessionSales.sumOf { it.totalAmount }
            val newStatus = when {
                sessionTotal > 0.0 && totalPaid >= sessionTotal - 0.01 -> "Paid"
                totalPaid > 0.01 -> "Partially Paid"
                else -> "Pending"
            }
            sessionSales.forEach { entry ->
                val itemPaid = if (sessionTotal > 0.0) {
                    ((entry.totalAmount / sessionTotal) * totalPaid).coerceIn(0.0, entry.totalAmount)
                } else 0.0
                salesDao.updateSalesPaymentFields(entry.id, newStatus, itemPaid, latestPayDate)
            }
        }
    }

    /**
     * One-time / idempotent backfill for legacy Paid and Partially Paid sales that do not yet
     * have SalesPayment transaction records (or paymentReceivedDate). Uses each sale's own
     * entryDate as the payment received date so old records never default to today's date,
     * and future partial/remaining payments only count the newly paid delta on today's date.
     */
    suspend fun backfillLegacySalesPayments(): Int = database.withTransaction {
        val allSales = salesDao.getAllSalesDirect()
        if (allSales.isEmpty()) return@withTransaction 0

        val existingPayments = salesPaymentDao.getAllSalesPaymentsDirect()
        val paymentsBySession = existingPayments.groupBy { it.sessionId }.toMutableMap()
        val paymentsToInsert = mutableListOf<SalesPayment>()
        val salesToUpdate = mutableListOf<SalesEntry>()

        // 1. Legacy rows without sessionId
        val withoutSession = allSales.filter { it.sessionId.isNullOrEmpty() }
        for (sale in withoutSession) {
            val paid = sale.actualPaidAmount
            if (paid > 0.01) {
                val sid = "LEGACY_${sale.id}"
                val payDate = sale.paymentReceivedDate ?: sale.entryDate
                if (!paymentsBySession.containsKey(sid)) {
                    val pmt = SalesPayment(
                        sessionId = sid,
                        shopNumber = sale.shopNumber,
                        amount = paid,
                        paymentDate = payDate
                    )
                    paymentsToInsert.add(pmt)
                    paymentsBySession[sid] = listOf(pmt)
                }
                if (sale.sessionId != sid || sale.paymentReceivedDate != payDate) {
                    salesToUpdate.add(sale.copy(sessionId = sid, paymentReceivedDate = payDate))
                }
            }
        }

        // 2. Rows grouped by sessionId
        val bySession = allSales.filter { !it.sessionId.isNullOrEmpty() }.groupBy { it.sessionId!! }
        for ((sid, sessionSales) in bySession) {
            val existingForSession = paymentsBySession[sid]
            if (!existingForSession.isNullOrEmpty()) {
                val latestPayDate = existingForSession.maxOf { it.paymentDate }
                sessionSales.forEach { entry ->
                    if (entry.paymentReceivedDate == null) {
                        salesToUpdate.add(entry.copy(paymentReceivedDate = latestPayDate))
                    }
                }
            } else {
                val sessionPaid = sessionSales.sumOf { it.actualPaidAmount }.coerceAtLeast(0.0)
                if (sessionPaid > 0.01) {
                    val payDate = sessionSales.mapNotNull { it.paymentReceivedDate }.maxOrNull()
                        ?: sessionSales.minOf { it.entryDate }
                    val first = sessionSales.first()
                    paymentsToInsert.add(
                        SalesPayment(
                            sessionId = sid,
                            shopNumber = first.shopNumber,
                            amount = sessionPaid,
                            paymentDate = payDate
                        )
                    )
                    sessionSales.forEach { entry ->
                        if (entry.paymentReceivedDate == null) {
                            salesToUpdate.add(entry.copy(paymentReceivedDate = payDate))
                        }
                    }
                }
            }
        }

        if (paymentsToInsert.isNotEmpty()) {
            salesPaymentDao.insertPayments(paymentsToInsert)
        }
        if (salesToUpdate.isNotEmpty()) {
            salesDao.updateSalesList(salesToUpdate)
        }
        paymentsToInsert.size
    }

    // --- Backup and Restore Logic ---
    fun backupDatabase(context: Context): Boolean {
        return try {
            database.close() // Close database to ensure safety

            val dbFile = context.getDatabasePath("snackroute_pro_db")
            if (!dbFile.exists()) return false

            val backupDir = File(context.filesDir, "backups")
            if (!backupDir.exists()) backupDir.mkdirs()

            val backupFile = File(backupDir, "snackroute_pro_db_backup.db")
            dbFile.copyTo(backupFile, overwrite = true)

            // Copy journaling files if they exist
            val walFile = File(dbFile.path + "-wal")
            if (walFile.exists()) {
                val backupWal = File(backupDir, "snackroute_pro_db_backup.db-wal")
                walFile.copyTo(backupWal, overwrite = true)
            }

            val shmFile = File(dbFile.path + "-shm")
            if (shmFile.exists()) {
                val backupShm = File(backupDir, "snackroute_pro_db_backup.db-shm")
                shmFile.copyTo(backupShm, overwrite = true)
            }

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun restoreDatabase(context: Context): Boolean {
        return try {
            database.close() // Close database to write safety

            val backupDir = File(context.filesDir, "backups")
            val backupFile = File(backupDir, "snackroute_pro_db_backup.db")
            if (!backupFile.exists()) return false

            val dbFile = context.getDatabasePath("snackroute_pro_db")
            backupFile.copyTo(dbFile, overwrite = true)

            // Copy journaling files if they exist
            val backupWal = File(backupDir, "snackroute_pro_db_backup.db-wal")
            val walFile = File(dbFile.path + "-wal")
            if (backupWal.exists()) {
                backupWal.copyTo(walFile, overwrite = true)
            } else if (walFile.exists()) {
                walFile.delete()
            }

            val backupShm = File(backupDir, "snackroute_pro_db_backup.db-shm")
            val shmFile = File(dbFile.path + "-shm")
            if (backupShm.exists()) {
                backupShm.copyTo(shmFile, overwrite = true)
            } else if (shmFile.exists()) {
                shmFile.delete()
            }

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // --- Daily Task Queries & Mutations ---
    val allTasks: Flow<List<DailyTask>> = dailyTaskDao.getAllTasks()
    fun getTasksByDate(date: String): Flow<List<DailyTask>> = dailyTaskDao.getTasksByDate(date)
    val distinctTaskDates: Flow<List<String>> = dailyTaskDao.getDistinctTaskDates()

    suspend fun insertTask(task: DailyTask): Long = dailyTaskDao.insertTask(task)
    suspend fun updateTask(task: DailyTask) = dailyTaskDao.updateTask(task)
    suspend fun deleteTask(task: DailyTask) = dailyTaskDao.deleteTask(task)
    suspend fun deleteTaskById(id: Int) = dailyTaskDao.deleteTaskById(id)

    // --- Dynamic Cost calculation methods ---
    val allIngredients: Flow<List<Ingredient>> = dynamicCostDao.getAllIngredients()
    suspend fun insertIngredient(ingredient: Ingredient): Long = dynamicCostDao.insertIngredient(ingredient)
    suspend fun updateIngredient(ingredient: Ingredient) = dynamicCostDao.updateIngredient(ingredient)
    suspend fun deleteIngredient(ingredient: Ingredient) = dynamicCostDao.deleteIngredient(ingredient)

    val allPurchases: Flow<List<IngredientPurchase>> = dynamicCostDao.getAllPurchases()
    fun getPurchasesForIngredient(id: Int): Flow<List<IngredientPurchase>> = dynamicCostDao.getPurchasesForIngredient(id)
    suspend fun insertPurchase(purchase: IngredientPurchase): Long = dynamicCostDao.insertPurchase(purchase)
    suspend fun updatePurchase(purchase: IngredientPurchase) = dynamicCostDao.updatePurchase(purchase)
    suspend fun deletePurchase(purchase: IngredientPurchase) = dynamicCostDao.deletePurchase(purchase)
    suspend fun deletePurchaseById(id: Int) = dynamicCostDao.deletePurchaseById(id)

    val allCalculations: Flow<List<CostCalculation>> = dynamicCostDao.getAllCalculations()
    fun getCalculationsForProductPrice(productPriceId: Int): Flow<List<CostCalculation>> = dynamicCostDao.getCalculationsForProductPrice(productPriceId)
    
    suspend fun saveCostCalculation(calculation: CostCalculation, items: List<CostCalculationItem>) {
        database.withTransaction {
            val calcId = dynamicCostDao.insertCalculation(calculation)
            val finalItems = items.map { it.copy(costCalculationId = calcId.toInt()) }
            dynamicCostDao.insertCalculationItems(finalItems)
        }
    }

    suspend fun updateCostCalculation(calculation: CostCalculation, items: List<CostCalculationItem>) {
        database.withTransaction {
            dynamicCostDao.insertCalculation(calculation)
            dynamicCostDao.deleteCalculationItemsForCalculation(calculation.calculationId)
            val finalItems = items.map { it.copy(costCalculationId = calculation.calculationId) }
            dynamicCostDao.insertCalculationItems(finalItems)
        }
    }

    suspend fun deleteCalculation(calculation: CostCalculation) {
        database.withTransaction {
            dynamicCostDao.deleteCalculationItemsForCalculation(calculation.calculationId)
            dynamicCostDao.deleteCalculation(calculation)
        }
    }

    fun getCalculationItems(calculationId: Int): Flow<List<CostCalculationItem>> = dynamicCostDao.getCalculationItems(calculationId)
    val allCalculationItems: Flow<List<CostCalculationItem>> = dynamicCostDao.getAllCalculationItems()

    // --- Direct Getters for Import/Export ---
    suspend fun getAllIngredientsDirect(): List<Ingredient> = dynamicCostDao.getAllIngredientsDirect()
    suspend fun getAllPurchasesDirect(): List<IngredientPurchase> = dynamicCostDao.getAllPurchasesDirect()
    suspend fun getAllCalculationsDirect(): List<CostCalculation> = dynamicCostDao.getAllCalculationsDirect()
    suspend fun getAllCalculationItemsDirect(): List<CostCalculationItem> = dynamicCostDao.getAllCalculationItemsDirect()

    // --- Bulk Inserts for Import/Export ---
    suspend fun insertIngredients(ingredients: List<Ingredient>) = dynamicCostDao.insertIngredients(ingredients)
    suspend fun insertPurchases(purchases: List<IngredientPurchase>) = dynamicCostDao.insertPurchases(purchases)
    suspend fun insertCalculations(calculations: List<CostCalculation>) = dynamicCostDao.insertCalculations(calculations)
    suspend fun insertCalculationItems(items: List<CostCalculationItem>) = dynamicCostDao.insertCalculationItems(items)

    companion object {
        val ALL_PERSISTENT_DATA_TABLES = arrayOf(
            "locations",
            "shops",
            "products",
            "product_prices",
            "sales",
            "sales_payments",
            "weekly_timetable",
            "daily_targets",
            "daily_tasks",
            "ingredients",
            "ingredient_purchases",
            "cost_calculations",
            "cost_calculation_items",
            "shop_remarks",
            "business_expenses",
            "product_cost_ingredients",
            "product_cost_calculations",
            "sales_target_items"
        )
    }

    fun addDataChangeObserver(onDataChanged: () -> Unit): androidx.room.InvalidationTracker.Observer {
        val observer = object : androidx.room.InvalidationTracker.Observer(ALL_PERSISTENT_DATA_TABLES) {
            override fun onInvalidated(tables: Set<String>) {
                onDataChanged()
            }
        }
        database.invalidationTracker.addObserver(observer)
        return observer
    }

    fun removeDataChangeObserver(observer: androidx.room.InvalidationTracker.Observer) {
        database.invalidationTracker.removeObserver(observer)
    }

    suspend fun hasAnyData(): Boolean {
        return try {
            val s = allShops.first()
            val sa = allSales.first()
            val p = allProducts.first()
            val l = allLocations.first()
            val t = allTasks.first()
            val e = allExpenses.first()
            val r = allRemarks.first()
            val ing = allIngredients.first()
            s.isNotEmpty() || sa.isNotEmpty() || p.isNotEmpty() || l.isNotEmpty() || t.isNotEmpty() || e.isNotEmpty() || r.isNotEmpty() || ing.isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }
}
