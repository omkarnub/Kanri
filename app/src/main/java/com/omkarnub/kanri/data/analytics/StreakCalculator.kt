package com.omkarnub.kanri.data.analytics

import androidx.compose.runtime.Immutable
import com.omkarnub.kanri.data.db.TransactionEntity
import com.omkarnub.kanri.util.MoneyMath
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Calendar
import java.util.Locale

@Immutable
data class DayStreakStatus(
    val dayLabel: String,
    val dateEpochDay: Long,
    val isNoSpend: Boolean,
    val isToday: Boolean
)

@Immutable
data class StreakState(
    val currentStreak: Int = 0,
    val lastStreak: Int = 0,
    val bestStreak: Int = 0,
    val noSpendDaysThisMonth: Int = 0,
    val currentMonthName: String = "",
    val last7Days: List<DayStreakStatus> = emptyList(),
    val isStreakActive: Boolean = true,
    val isFirstUse: Boolean = false,
    val dailyLimitAmount: Double = 0.0
)

object StreakCalculator {

    /**
     * Calculates no-spend streak metrics.
     *
     * @param transactions All transactions from database
     * @param nowCalendar Current reference calendar (defaults to Calendar.getInstance())
     */
    fun calculateStreak(
        transactions: List<TransactionEntity>,
        nowCalendar: Calendar = Calendar.getInstance(),
        dailyLimitPaise: Long = 0L
    ): StreakState {
        val safeLimitPaise = dailyLimitPaise.coerceAtLeast(0L)
        val dailyLimitAmount = MoneyMath.fromPaise(safeLimitPaise)
        val monthFormat = SimpleDateFormat("MMMM", Locale.getDefault())
        val currentMonthName = monthFormat.format(nowCalendar.time)

        if (transactions.isEmpty()) {
            return StreakState(
                currentStreak = 0,
                lastStreak = 0,
                bestStreak = 0,
                noSpendDaysThisMonth = 0,
                currentMonthName = currentMonthName,
                last7Days = generateLast7Days(emptySet(), null, nowCalendar),
                isStreakActive = false,
                isFirstUse = true,
                dailyLimitAmount = dailyLimitAmount
            )
        }

        val activeTransactions = transactions.filterNot { it.isDuplicate }
        if (activeTransactions.isEmpty()) {
            return StreakState(
                currentStreak = 0,
                lastStreak = 0,
                bestStreak = 0,
                noSpendDaysThisMonth = 0,
                currentMonthName = currentMonthName,
                last7Days = generateLast7Days(emptySet(), null, nowCalendar),
                isStreakActive = false,
                isFirstUse = true,
                dailyLimitAmount = dailyLimitAmount
            )
        }

        // Expenses only: filter type == "DEBIT" (excluding transfers and duplicates)
        val debitTransactions = activeTransactions.filter {
            it.type.equals("DEBIT", ignoreCase = true) && !it.isTransfer
        }

        // Find earliest transaction timestamp (clamped to at most 5 years ago to prevent unbounded loops)
        val earliestTxTime = activeTransactions.minOf { it.timestamp }
        val rawFirstDayCal = getStartOfDayCalendar(earliestTxTime, nowCalendar.timeZone)
        val todayCal = getStartOfDayCalendar(nowCalendar.timeInMillis, nowCalendar.timeZone)
        val fiveYearsAgoCal = (todayCal.clone() as Calendar).apply {
            add(Calendar.YEAR, -5)
        }
        val firstDayCal = if (rawFirstDayCal.before(fiveYearsAgoCal)) fiveYearsAgoCal else rawFirstDayCal

        // If earliest transaction is in the future compared to nowCalendar
        if (firstDayCal.after(todayCal)) {
            return StreakState(
                currentStreak = 0,
                lastStreak = 0,
                bestStreak = 0,
                noSpendDaysThisMonth = 0,
                currentMonthName = currentMonthName,
                last7Days = generateLast7Days(emptySet(), todayCal.timeInMillis, nowCalendar),
                isStreakActive = false,
                isFirstUse = true,
                dailyLimitAmount = dailyLimitAmount
            )
        }

        // Aggregate daily debit spend in exact paise; day breaks streak only if spend > safeLimitPaise
        val dailySpendPaise = HashMap<Long, Long>()
        for (tx in debitTransactions) {
            val txDayMillis = getStartOfDayMillis(tx.timestamp, nowCalendar.timeZone)
            dailySpendPaise[txDayMillis] = (dailySpendPaise[txDayMillis] ?: 0L) + MoneyMath.toPaise(tx.amount)
        }
        val expenseDates = HashSet<Long>()
        for ((dayMillis, spentPaise) in dailySpendPaise) {
            if (spentPaise > safeLimitPaise) {
                expenseDates.add(dayMillis)
            }
        }

        val todayMillis = todayCal.timeInMillis
        val todayHasSpend = expenseDates.contains(todayMillis)

        val maxDaysBound = 5 * 366 // At most ~1830 iterations

        // 1. Calculate current streak and last streak
        var currentStreak = 0
        var lastStreak = 0

        if (!todayHasSpend) {
            // Count backwards from today
            val checkCal = todayCal.clone() as Calendar
            var iter = 0
            while (!checkCal.before(firstDayCal) && iter++ < maxDaysBound) {
                val dayMillis = checkCal.timeInMillis
                if (!expenseDates.contains(dayMillis)) {
                    currentStreak++
                    checkCal.add(Calendar.DAY_OF_MONTH, -1)
                } else {
                    break
                }
            }
            lastStreak = currentStreak
        } else {
            // Today has spend -> currentStreak = 0, compute lastStreak ending yesterday
            val checkCal = (todayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, -1)
            }
            var iter = 0
            while (!checkCal.before(firstDayCal) && iter++ < maxDaysBound) {
                val dayMillis = checkCal.timeInMillis
                if (!expenseDates.contains(dayMillis)) {
                    lastStreak++
                    checkCal.add(Calendar.DAY_OF_MONTH, -1)
                } else {
                    break
                }
            }
        }

        // 2. Calculate best streak (all-time since firstDayCal up to today)
        var bestStreak = 0
        var runningStreak = 0
        val iterCal = firstDayCal.clone() as Calendar
        var bestIter = 0
        while (!iterCal.after(todayCal) && bestIter++ < maxDaysBound) {
            val dayMillis = iterCal.timeInMillis
            if (!expenseDates.contains(dayMillis)) {
                runningStreak++
                if (runningStreak > bestStreak) {
                    bestStreak = runningStreak
                }
            } else {
                runningStreak = 0
            }
            iterCal.add(Calendar.DAY_OF_MONTH, 1)
        }

        // 3. Calculate no-spend days this month (from 1st of month or firstDayCal up to today)
        val startOfMonthCal = (todayCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val monthStartCal = if (firstDayCal.after(startOfMonthCal)) firstDayCal else startOfMonthCal
        var noSpendDaysThisMonth = 0

        val monthIterCal = monthStartCal.clone() as Calendar
        while (!monthIterCal.after(todayCal)) {
            val dayMillis = monthIterCal.timeInMillis
            if (!expenseDates.contains(dayMillis)) {
                noSpendDaysThisMonth++
            }
            monthIterCal.add(Calendar.DAY_OF_MONTH, 1)
        }

        // 4. Generate 7-day strip
        val last7Days = generateLast7Days(expenseDates, firstDayCal.timeInMillis, nowCalendar)

        return StreakState(
            currentStreak = currentStreak,
            lastStreak = lastStreak,
            bestStreak = bestStreak,
            noSpendDaysThisMonth = noSpendDaysThisMonth,
            currentMonthName = currentMonthName,
            last7Days = last7Days,
            isStreakActive = !todayHasSpend,
            isFirstUse = false,
            dailyLimitAmount = dailyLimitAmount
        )
    }

    private fun generateLast7Days(
        expenseDates: Set<Long>,
        firstDayMillis: Long?,
        nowCalendar: Calendar
    ): List<DayStreakStatus> {
        val list = mutableListOf<DayStreakStatus>()
        val dayNameFormat = SimpleDateFormat("EEEEE", Locale.getDefault()) // Single letter e.g. "M", "T"

        for (i in 6 downTo 0) {
            val cal = (nowCalendar.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, -i)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dayMillis = cal.timeInMillis
            val isToday = (i == 0)
            val isBeforeFirstDay = firstDayMillis == null || dayMillis < firstDayMillis
            val isNoSpend = !isBeforeFirstDay && !expenseDates.contains(dayMillis)

            // Day label
            val label = dayNameFormat.format(cal.time)

            list.add(
                DayStreakStatus(
                    dayLabel = label,
                    dateEpochDay = Instant.ofEpochMilli(dayMillis).atZone(nowCalendar.timeZone.toZoneId()).toLocalDate().toEpochDay(),
                    isNoSpend = isNoSpend,
                    isToday = isToday
                )
            )
        }
        return list
    }

    private fun getStartOfDayMillis(
        timestamp: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Long {
        return getStartOfDayCalendar(timestamp, timeZone).timeInMillis
    }

    private fun getStartOfDayCalendar(
        timestamp: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Calendar {
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
}
