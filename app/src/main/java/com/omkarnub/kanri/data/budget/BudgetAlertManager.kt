package com.omkarnub.kanri.data.budget

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.omkarnub.kanri.R
import com.omkarnub.kanri.data.db.KanriDatabase
import com.omkarnub.kanri.ui.theme.AppIconManager
import com.omkarnub.kanri.util.CurrencyUtils
import com.omkarnub.kanri.util.MoneyMath

/**
 * 100% offline local budget threshold alert engine.
 * Fires a one-time notification per budget cycle when spending crosses 80% (warning)
 * or 100% (exceeded) of the user's configured monthly budget.
 */
object BudgetAlertManager {

    const val CHANNEL_ID = "kanri_budget_alerts"
    private const val NOTIFICATION_ID_BUDGET = 9950
    const val THRESHOLD_WARNING = 80
    const val THRESHOLD_EXCEEDED = 100

    /** Pure threshold evaluation helper (unit-testable without Android Context). */
    fun evaluateThreshold(budgetLimit: Double, spentAmount: Double, lastAlerted: Int): Int? {
        val budgetPaise = MoneyMath.toPaise(budgetLimit)
        val spentPaise = MoneyMath.toPaise(spentAmount)
        if (budgetPaise <= 0L || spentPaise <= 0L) return null

        val percentUsed = if (spentPaise >= budgetPaise) {
            THRESHOLD_EXCEEDED
        } else {
            ((spentPaise.toBigDecimal().multiply(java.math.BigDecimal(100)))
                .divide(budgetPaise.toBigDecimal(), 0, java.math.RoundingMode.DOWN))
                .toInt()
        }
        return when {
            percentUsed >= THRESHOLD_EXCEEDED && lastAlerted < THRESHOLD_EXCEEDED -> THRESHOLD_EXCEEDED
            percentUsed >= THRESHOLD_WARNING && lastAlerted < THRESHOLD_WARNING -> THRESHOLD_WARNING
            else -> null
        }
    }

    suspend fun evaluateAndNotify(context: Context, db: KanriDatabase) {
        val appContext = context.applicationContext
        if (!canPostNotifications(appContext)) return

        val budgetPrefs = BudgetPreferences.getInstance(appContext)
        val cycleStartDay = budgetPrefs.budgetCycleStartDay
        val cycleKey = BudgetCalculator.getCurrentCycleKey(cycleStartDay)
        val budgetEntity = db.budgetDao().getBudgetForMonthSync(cycleKey) ?: return
        if (budgetEntity.monthlyLimit <= 0.0) return

        val startMillis = BudgetCalculator.getStartOfCycleMillis(cycleStartDay)
        val endMillis = BudgetCalculator.getEndOfCycleMillis(cycleStartDay)
        val debits = db.transactionDao().getTransactionsByTypeBetweenSync("DEBIT", startMillis, endMillis)

        var spentPaise = 0L
        for (tx in debits) {
            if (!tx.isDuplicate && !tx.isTransfer) {
                spentPaise += MoneyMath.toPaise(tx.amount)
            }
        }
        val spent = MoneyMath.fromPaise(spentPaise)
        val lastAlerted = budgetPrefs.getLastAlertedThreshold(cycleKey)
        val triggeredThreshold = evaluateThreshold(budgetEntity.monthlyLimit, spent, lastAlerted) ?: return

        ensureChannel(appContext)
        val title: String
        val body: String
        if (triggeredThreshold >= THRESHOLD_EXCEEDED) {
            val over = MoneyMath.subtract(spent, budgetEntity.monthlyLimit)
            title = "Monthly budget exceeded"
            body = "You've spent ${CurrencyUtils.formatCurrency(spent)} of your ${CurrencyUtils.formatCurrency(budgetEntity.monthlyLimit)} budget" +
                if (over > 0.0) " (${CurrencyUtils.formatCurrency(over)} over)." else "."
        } else {
            val remaining = MoneyMath.subtract(budgetEntity.monthlyLimit, spent).coerceAtLeast(0.0)
            title = "80% of monthly budget used"
            body = "${CurrencyUtils.formatCurrency(remaining)} remaining for ${BudgetCalculator.getCurrentCycleDisplayName(cycleStartDay)}."
        }

        val launchIntent = AppIconManager.createLauncherIntent(appContext).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID_BUDGET,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID_BUDGET, notification)
        budgetPrefs.setLastAlertedThreshold(cycleKey, triggeredThreshold)
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    private fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Budget Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts when monthly spending reaches 80% or exceeds your budget"
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }
}
