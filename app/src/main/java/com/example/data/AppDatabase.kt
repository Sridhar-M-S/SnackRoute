package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LocationMaster::class,
        ShopMaster::class,
        ProductMaster::class,
        ProductPrice::class,
        SalesEntry::class,
        SalesPayment::class,
        TimetableEntry::class,
        DailyTarget::class,
        Badge::class,
        UserBadge::class,
        ErrorLog::class,
        DailyTask::class,
        Ingredient::class,
        IngredientPurchase::class,
        CostCalculation::class,
        CostCalculationItem::class,
        ShopRemark::class,
        BusinessExpense::class,
        ProductCostIngredient::class,
        ProductCostCalculation::class,
        SalesTargetItem::class,
        PaymentInvoice::class
    ],
    version = 21,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun locationDao(): LocationDao
    abstract fun shopDao(): ShopDao
    abstract fun productDao(): ProductDao
    abstract fun productPriceDao(): ProductPriceDao
    abstract fun salesDao(): SalesDao
    abstract fun salesPaymentDao(): SalesPaymentDao
    abstract fun timetableDao(): TimetableDao
    abstract fun dailyTargetDao(): DailyTargetDao
    abstract fun badgeDao(): BadgeDao
    abstract fun errorLogDao(): ErrorLogDao
    abstract fun dailyTaskDao(): DailyTaskDao
    abstract fun dynamicCostDao(): DynamicCostDao
    abstract fun shopRemarkDao(): ShopRemarkDao
    abstract fun businessExpenseDao(): BusinessExpenseDao
    abstract fun productCostDao(): ProductCostDao
    abstract fun salesTargetDao(): SalesTargetDao
    abstract fun paymentInvoiceDao(): PaymentInvoiceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                var hasPaymentReceivedDate = false
                db.query("PRAGMA table_info(sales)").use { cursor ->
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0 && cursor.getString(nameIndex) == "paymentReceivedDate") {
                            hasPaymentReceivedDate = true
                            break
                        }
                    }
                }
                if (!hasPaymentReceivedDate) {
                    db.execSQL("ALTER TABLE sales ADD COLUMN paymentReceivedDate INTEGER")
                }
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sales_payments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sessionId` TEXT NOT NULL,
                        `shopNumber` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `paymentDate` INTEGER NOT NULL,
                        `notes` TEXT
                    )
                    """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "snackroute_pro_db"
                )
                .addMigrations(MIGRATION_20_21)
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }

        fun closeDatabase() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }
    }
}
