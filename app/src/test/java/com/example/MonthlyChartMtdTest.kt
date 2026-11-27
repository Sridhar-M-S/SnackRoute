package com.example

import com.example.data.SalesEntry
import com.example.ui.screens.computeMonthToDateMonthlyData
import com.example.ui.screens.formatExactCurrency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class MonthlyChartMtdTest {

    private fun saleOn(
        year: Int,
        month: Int, // Calendar.JANUARY .. Calendar.DECEMBER
        day: Int,
        packetsSold: Int,
        totalAmount: Double,
        totalProfit: Double
    ): SalesEntry {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 10)
        }
        return SalesEntry(
            entryDate = cal.timeInMillis,
            shopNumber = "S1",
            shopName = "Shop 1",
            locationNumber = "L1",
            productName = "Murukku",
            packetsGiven = packetsSold,
            packetsReturned = 0,
            packetsSold = packetsSold,
            ratePerPacket = 10.0,
            totalAmount = totalAmount,
            profitPerPacket = if (packetsSold > 0) totalProfit / packetsSold else 0.0,
            totalProfit = totalProfit,
            status = "Paid"
        )
    }

    private fun cal(year: Int, month: Int, day: Int): Calendar =
        Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
        }

    @Test
    fun `november 18 cutoff filters every month to 1 through 18 and excludes future records`() {
        val sales = listOf(
            // May: 100 on May 5, 50 on May 18, 200 on May 25 (excluded)
            saleOn(2026, Calendar.MAY, 5, 100, 1000.0, 250.0),
            saleOn(2026, Calendar.MAY, 18, 50, 500.0, 125.0),
            saleOn(2026, Calendar.MAY, 25, 200, 2000.0, 500.0),
            // October: 250 on Oct 10, 999 on Oct 19 (excluded)
            saleOn(2026, Calendar.OCTOBER, 10, 250, 2500.0, 625.0),
            saleOn(2026, Calendar.OCTOBER, 19, 999, 9990.0, 2500.0),
            // November: 80 on Nov 1, 40 on Nov 18, 500 on Nov 19 (future excluded)
            saleOn(2026, Calendar.NOVEMBER, 1, 80, 800.0, 200.0),
            saleOn(2026, Calendar.NOVEMBER, 18, 40, 400.0, 100.0),
            saleOn(2026, Calendar.NOVEMBER, 19, 500, 5000.0, 1250.0),
            // December (future month excluded completely)
            saleOn(2026, Calendar.DECEMBER, 2, 300, 3000.0, 750.0)
        )

        val result = computeMonthToDateMonthlyData(
            sales = sales,
            referenceDate = cal(2026, Calendar.NOVEMBER, 18),
            locale = Locale.US
        )

        assertEquals(3, result.size)

        val may = result[0]
        assertEquals("May 2026", may.monthYear)
        assertEquals("May", may.fullMonthName)
        assertEquals(1, may.startDay)
        assertEquals(18, may.endDay)
        assertEquals(150, may.totalPackets)
        assertEquals(375.0, may.totalProfit, 0.001)

        val oct = result[1]
        assertEquals("Oct 2026", oct.monthYear)
        assertEquals("October", oct.fullMonthName)
        assertEquals(1, oct.startDay)
        assertEquals(18, oct.endDay)
        assertEquals(250, oct.totalPackets)
        assertEquals(625.0, oct.totalProfit, 0.001)

        val nov = result[2]
        assertEquals("Nov 2026", nov.monthYear)
        assertEquals("November", nov.fullMonthName)
        assertEquals(1, nov.startDay)
        assertEquals(18, nov.endDay)
        assertEquals(120, nov.totalPackets)
        assertEquals(300.0, nov.totalProfit, 0.001)
    }

    @Test
    fun `month with no sales before cutoff is still shown with zero values`() {
        val sales = listOf(
            saleOn(2026, Calendar.MAY, 25, 100, 1000.0, 250.0),
            saleOn(2026, Calendar.OCTOBER, 2, 60, 600.0, 150.0)
        )

        val result = computeMonthToDateMonthlyData(
            sales = sales,
            referenceDate = cal(2026, Calendar.NOVEMBER, 18),
            locale = Locale.US
        )

        // May (0 before cutoff), Oct (60), Nov (current month always included with 0)
        assertEquals(3, result.size)
        assertEquals("May 2026", result[0].monthYear)
        assertEquals(0, result[0].totalPackets)
        assertEquals(0.0, result[0].totalProfit, 0.001)
        assertEquals(0, result[0].transactionCount)

        assertEquals("Oct 2026", result[1].monthYear)
        assertEquals(60, result[1].totalPackets)

        assertEquals("Nov 2026", result[2].monthYear)
        assertEquals(0, result[2].totalPackets)
        assertEquals(18, result[2].endDay)
    }

    @Test
    fun `march 31 clamps february to 28 in non leap year and 29 in leap year`() {
        val sales = listOf(
            saleOn(2024, Calendar.FEBRUARY, 29, 75, 750.0, 180.0),
            saleOn(2026, Calendar.FEBRUARY, 28, 45, 450.0, 110.0),
            saleOn(2026, Calendar.MARCH, 31, 90, 900.0, 220.0)
        )

        val result = computeMonthToDateMonthlyData(
            sales = sales,
            referenceDate = cal(2026, Calendar.MARCH, 31),
            locale = Locale.US
        )

        assertEquals(3, result.size)

        val feb2024 = result[0]
        assertEquals("Feb 2024", feb2024.monthYear)
        assertEquals(29, feb2024.endDay)
        assertEquals(75, feb2024.totalPackets)

        val feb2026 = result[1]
        assertEquals("Feb 2026", feb2026.monthYear)
        assertEquals(28, feb2026.endDay)
        assertEquals(45, feb2026.totalPackets)

        val mar2026 = result[2]
        assertEquals("Mar 2026", mar2026.monthYear)
        assertEquals(31, mar2026.endDay)
        assertEquals(90, mar2026.totalPackets)
    }

    @Test
    fun `empty sales returns empty list`() {
        val result = computeMonthToDateMonthlyData(emptyList(), cal(2026, Calendar.NOVEMBER, 18), Locale.US)
        assertTrue(result.isEmpty())
    }

    @Test
    fun `formatExactCurrency formats whole and fractional amounts cleanly`() {
        assertEquals("₹250", formatExactCurrency(250.0))
        assertEquals("₹250.75", formatExactCurrency(250.75))
        assertEquals("₹0", formatExactCurrency(0.0))
        assertEquals("-₹45.50", formatExactCurrency(-45.5))
    }
}
