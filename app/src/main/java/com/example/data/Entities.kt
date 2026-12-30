package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Entity(tableName = "locations")
data class LocationMaster(
    @PrimaryKey val locationNumber: String, // e.g. LOC001
    val locationName: String
)

@Entity(tableName = "shops")
data class ShopMaster(
    @PrimaryKey val shopNumber: String, // SHOP0001, SHOP0002...
    val locationNumber: String,
    val storeName: String,
    val storeImage: String? = null,
    val rating: Float = 0f,
    val score: Int = 0,
    val startingDate: Long = System.currentTimeMillis(),
    val googleMapLink: String? = null,
    val mobileNumber: String? = null,
    val notes: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val coordinateStatus: String? = null, // "Valid", "Invalid", "Pending"
    val lastCoordinateUpdate: Long? = null,
    val coordinateError: String? = null,
    val customReminderInterval: Int? = null
) {
    val startingDateFormatted: String
        get() = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(startingDate))

    val lastCoordinateUpdateFormatted: String?
        get() = lastCoordinateUpdate?.let { SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault()).format(Date(it)) }
}

@Entity(tableName = "products")
data class ProductMaster(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val productName: String,
    val productCategory: String,
    val status: String = "Active" // Active, Inactive
)

@Entity(tableName = "product_prices")
data class ProductPrice(
    @PrimaryKey(autoGenerate = true) val priceId: Int = 0,
    val productId: Int,
    val sellingPrice: Double,
    val profitPerPacket: Double,
    val status: String = "Active" // Active, Inactive
)

@Entity(tableName = "sales")
data class SalesEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val entryDate: Long = System.currentTimeMillis(),
    val shopNumber: String,
    val shopName: String,
    val locationNumber: String,
    val productName: String,
    val packetsGiven: Int,
    val packetsReturned: Int = 0,
    val packetsSold: Int, // Given - Returned
    val ratePerPacket: Double,
    val totalAmount: Double, // Packets Sold * Rate
    val profitPerPacket: Double,
    val totalProfit: Double, // Packets Sold * Profit Per Packet
    val status: String, // Paid, Pending, Partially Paid
    val paidAmount: Double? = null,
    val paymentReceivedDate: Long? = null,
    val remarks: String? = null,
    val sessionId: String? = null,
    val originalPacketRate: Double? = null,
    val customSellingPrice: Double? = null,
    val productionCostUsed: Double? = null
) {
    val entryDateFormatted: String
        get() = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(entryDate))

    val actualPaidAmount: Double
        get() = when (status) {
            "Paid" -> totalAmount
            "Partially Paid" -> (paidAmount ?: 0.0).coerceIn(0.0, totalAmount)
            "Pending" -> (paidAmount ?: 0.0).coerceIn(0.0, totalAmount)
            else -> paidAmount ?: totalAmount
        }

    val pendingBalanceAmount: Double
        get() = when (status) {
            "Paid" -> 0.0
            else -> (totalAmount - actualPaidAmount).coerceAtLeast(0.0)
        }
}

@Entity(tableName = "sales_payments")
data class SalesPayment(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sessionId: String,
    val shopNumber: String = "",
    val amount: Double,
    val paymentDate: Long = System.currentTimeMillis(),
    val notes: String? = null
) {
    val paymentDateFormatted: String
        get() = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(paymentDate))
}

@Entity(tableName = "weekly_timetable")
data class TimetableEntry(
    @PrimaryKey val dayOfWeek: String, // "Monday", "Tuesday", etc.
    val locationNumbers: List<String> = emptyList(), // Store as list of location numbers
    val notes: String = ""
)

@Entity(tableName = "daily_targets")
data class DailyTarget(
    @PrimaryKey val id: Int = 1,
    val packetTarget: Int,
    val salesAmountTarget: Double,
    val profitTarget: Double
)

@Entity(tableName = "badges")
data class Badge(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val iconName: String
)

@Entity(tableName = "user_badges")
data class UserBadge(
    @PrimaryKey val badgeId: String,
    val unlockedAt: Long
)

@Entity(tableName = "error_logs")
data class ErrorLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val module: String,
    val operation: String,
    val errorType: String,
    val errorMessage: String,
    val stackTrace: String,
    val possibleReason: String? = null
) {
    val timestampFormatted: String
        get() = SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault()).format(Date(timestamp))
}

@Entity(tableName = "daily_tasks")
data class DailyTask(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String = "",
    val isCompleted: Boolean = false,
    val taskDate: String, // format: "yyyy-MM-dd"
    val reminderTime: String? = null, // "HH:mm" e.g., "09:30"
    val isReminderEnabled: Boolean = false
)

@Entity(tableName = "ingredients")
data class Ingredient(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,         // e.g. "Corn", "Seasoning", "Oil", "Cover", "Sticker", "Cup", "Petrol", "Electricity", etc.
    val variety: String = "", // e.g. "Mushroom Corn", "Cheese", "Sunflower", "Normal", "Logo Sticker"
    val category: String = "Other", // For grouping and future extension
    val status: String = "Active" // "Active", "Archived"
)

@Entity(tableName = "ingredient_purchases")
data class IngredientPurchase(
    @PrimaryKey(autoGenerate = true) val purchaseId: Int = 0,
    val ingredientId: Int,
    val purchaseQuantity: Double,
    val unit: String,
    val purchasePrice: Double,
    val purchaseDate: String, // "yyyy-MM-dd"
    val supplier: String? = "",
    val remarks: String? = "",
    val sealCost: Double = 0.0, // Used for Covers (Step 6)
    val printingCost: Double = 0.0, // Used for Covers (Step 6)
    val largeCoverDistribution: Int = 1 // Default 1. If 10, cost is divided by 10 (Step 6)
)

@Entity(tableName = "cost_calculations")
data class CostCalculation(
    @PrimaryKey(autoGenerate = true) val calculationId: Int = 0,
    val productPriceId: Int, // Links to ProductPrice.priceId
    val version: Int, // Incremental cost version (e.g., 1, 2, 3...)
    val calculationDate: String, // "yyyy-MM-dd"
    val totalProductionCost: Double,
    val sellingPriceSnapshot: Double, // Snapshot of sellingPrice
    val profitSnapshot: Double, // Snapshot of profit
    val remarks: String? = ""
)

@Entity(tableName = "cost_calculation_items")
data class CostCalculationItem(
    @PrimaryKey(autoGenerate = true) val itemId: Int = 0,
    val costCalculationId: Int, // Links to CostCalculation.calculationId
    val ingredientId: Int,
    val ingredientName: String, // Snapshot
    val ingredientVariety: String, // Snapshot
    val usageQuantity: Double,
    val usageUnit: String,
    val costPerUnitSnapshot: Double, // Snapshot of cost per purchase unit
    val calculatedCost: Double, // The final computed cost contribution
    val purchaseUnitSnapshot: String // The unit in which it was purchased
)

data class RemarkHistoryItem(
    val id: String,
    val date: Long = System.currentTimeMillis(),
    val note: String,
    val type: String // "Reply", "Follow-up", "StatusChange"
)

@Entity(tableName = "shop_remarks")
data class ShopRemark(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: Long = System.currentTimeMillis(),
    val shopNumber: String,
    val shopName: String,
    val locationNumber: String,
    val remark: String,
    val status: String = "Pending", // "Pending" or "Done"
    val salesEntryId: Int? = null, // Links to SalesEntry.id if created during sales entry
    val history: List<RemarkHistoryItem> = emptyList() // Store complete reply & follow-up history
) {
    val dateFormatted: String
        get() = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(date))
}

@Entity(tableName = "business_expenses")
data class BusinessExpense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val expenseDate: Long = System.currentTimeMillis(),
    val category: String,
    val description: String,
    val amount: Double,
    val notes: String? = null,
    val paymentMethod: String,
    val attachmentUri: String? = null
) {
    val expenseDateFormatted: String
        get() = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(expenseDate))
}

@Entity(tableName = "product_cost_ingredients")
data class ProductCostIngredient(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val category: String? = null,
    val defaultUnitType: String,
    val notes: String? = null
)

@Entity(tableName = "product_cost_calculations")
data class ProductCostCalculation(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val productName: String,
    val category: String,
    val sellingPrice: Double,
    val packetsProduced: Int,
    val labourCost: Double,
    val totalIngredientCost: Double,
    val totalOtherExpensesCost: Double,
    val totalProductionCost: Double,
    val costPerPacket: Double,
    val profitPerPacket: Double,
    val profitPercentage: Double,
    val totalExpectedProfit: Double,
    val date: Long = System.currentTimeMillis(),
    val ingredientsJson: String, // Contains JSON details of ingredients used
    val otherExpensesJson: String // Contains JSON details of other expenses used
)

@Entity(tableName = "sales_target_items")
data class SalesTargetItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val targetDate: String, // "yyyy-MM-dd"
    val productName: String,
    val productCategory: String,
    val sellingPrice: Double,
    val targetPackets: Int,
    val targetAmount: Double = sellingPrice * targetPackets
)

@Entity(tableName = "payment_invoices")
data class PaymentInvoice(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val invoiceNumber: String, // e.g. "INV-000001"
    val invoiceDate: Long = System.currentTimeMillis(),
    val shopNumber: String,
    val shopName: String,
    val locationNumber: String,
    val salesEntryIds: List<Int> = emptyList(),
    val totalAmount: Double,
    val paidAmount: Double = 0.0,
    val balanceAmount: Double = (totalAmount - paidAmount).coerceAtLeast(0.0),
    val status: String = "UNPAID", // "UNPAID", "PARTIALLY PAID", "PAID"
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val invoiceDateFormatted: String
        get() = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date(invoiceDate))
}





