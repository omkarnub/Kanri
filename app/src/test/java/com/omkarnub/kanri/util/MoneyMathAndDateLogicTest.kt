package com.omkarnub.kanri.util

import com.omkarnub.kanri.data.analytics.Delta
import com.omkarnub.kanri.data.analytics.DeltaCalculator
import com.omkarnub.kanri.data.analytics.StreakCalculator
import com.omkarnub.kanri.data.budget.BudgetAlertManager
import com.omkarnub.kanri.data.db.LendingEntity
import com.omkarnub.kanri.data.db.TransactionEntity
import com.omkarnub.kanri.data.lending.LendingMoneyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Calendar
import java.util.TimeZone

class MoneyMathAndDateLogicTest {

    @Test
    fun `MoneyMath eliminates classic IEEE-754 floating point drift`() {
        assertEquals(0.3, MoneyMath.add(0.1, 0.2), 0.0)
        assertEquals(66.7, MoneyMath.subtract(100.10, 33.40), 0.0)
        assertEquals(0.0, MoneyMath.roundTo2Decimals(-0.0), 0.0)
        assertEquals(0.0, MoneyMath.roundTo2Decimals(Double.NaN), 0.0)
        assertEquals(0.0, MoneyMath.roundTo2Decimals(Double.POSITIVE_INFINITY), 0.0)

        // 50,000 transactions of Rs 0.10 must equal exactly Rs 5,000.00
        val fiftyThousand = List(50_000) { 0.10 }
        assertEquals(5000.0, MoneyMath.sumAmounts(fiftyThousand), 0.0)
    }

    @Test
    fun `LendingMoneyEngine partial repayments have zero paise drift`() {
        val entity = LendingEntity(id = 1L, personName = "Aarav", amount = 100.10, type = "LENT")
        val (afterFirst, rep1) = LendingMoneyEngine.applyRepayment(entity, 33.40)
        assertEquals(66.70, afterFirst.amount, 0.0)
        assertEquals(33.40, rep1.amount, 0.0)

        val (afterSecond, _) = LendingMoneyEngine.applyRepayment(afterFirst, 66.70)
        assertTrue(afterSecond.isSettled)
    }

    @Test
    fun `BudgetAlertManager evaluates 80 percent and 100 percent thresholds once per cycle`() {
        assertNull(BudgetAlertManager.evaluateThreshold(10000.0, 7999.0, lastAlerted = 0))
        assertEquals(80, BudgetAlertManager.evaluateThreshold(10000.0, 8000.0, lastAlerted = 0))
        assertNull(BudgetAlertManager.evaluateThreshold(10000.0, 9500.0, lastAlerted = 80))
        assertEquals(100, BudgetAlertManager.evaluateThreshold(10000.0, 10000.0, lastAlerted = 80))
        assertNull(BudgetAlertManager.evaluateThreshold(10000.0, 15000.0, lastAlerted = 100))
    }

    @Test
    fun `DeltaCalculator does not double count midnight of 1st in past month comparison`() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val nowCal = Calendar.getInstance(ist).apply { set(2026, Calendar.DECEMBER, 5, 12, 0, 0) }

        // Exact 00:00:00.000 of Nov 1, 2026 (belongs ONLY to Nov, NOT Oct)
        val nov1Midnight = Calendar.getInstance(ist).apply {
            set(2026, Calendar.NOVEMBER, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val oct15 = Calendar.getInstance(ist).apply {
            set(2026, Calendar.OCTOBER, 15, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val txs = listOf(
            TransactionEntity(id = 1, type = "DEBIT", amount = 1000.0, sourceType = "UPI", timestamp = oct15),
            TransactionEntity(id = 2, type = "DEBIT", amount = 2000.0, sourceType = "UPI", timestamp = nov1Midnight)
        )

        val delta = DeltaCalculator.calculateDelta(2026, 11, txs, nowCal)
        assertTrue("Expected Delta.Up(100%), got $delta", delta is Delta.Up)
        assertEquals(100, (delta as Delta.Up).percent)
        assertEquals(1000.0, delta.absolute, 0.0)
    }

    @Test
    fun `StreakCalculator computes exact local epochDay in IST timezone`() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val nowCal = Calendar.getInstance(ist).apply {
            set(2026, Calendar.DECEMBER, 5, 0, 15, 0) // 00:15 IST = Dec 4 18:45 UTC
            set(Calendar.MILLISECOND, 0)
        }
        val state = StreakCalculator.calculateStreak(emptyList(), nowCal)
        val todayStatus = state.last7Days.last()
        assertTrue(todayStatus.isToday)
        assertEquals(LocalDate.of(2026, 12, 5).toEpochDay(), todayStatus.dateEpochDay)
    }
}
