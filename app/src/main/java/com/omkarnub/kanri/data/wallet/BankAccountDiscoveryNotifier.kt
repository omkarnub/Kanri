package com.omkarnub.kanri.data.wallet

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
import com.omkarnub.kanri.data.db.BankAccountEntity
import com.omkarnub.kanri.ui.theme.AppIconManager
import com.omkarnub.kanri.widget.KanriWidgetActions

/**
 * 100% offline local notification when a new bank account is detected in an SMS
 * while the user already has at least one configured bank account.
 */
object BankAccountDiscoveryNotifier {

    const val CHANNEL_ID = "kanri_account_discovery"

    fun notifyNewAccountDetected(context: Context, account: BankAccountEntity) {
        val appContext = context.applicationContext
        if (!canPostNotifications(appContext)) return

        ensureChannel(appContext)
        val notificationId = 9960 + (account.id.toInt() and 0xFF)
        val launchIntent = AppIconManager.createLauncherIntent(appContext).apply {
            action = KanriWidgetActions.ACTION_OPEN_WALLET
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("New bank account detected")
            .setContentText("${account.displayLabel} was found in an SMS. Tap to add it to your wallets.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${account.displayLabel} was detected in a transaction SMS. Open Wallets to confirm or dismiss it.")
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notificationId, notification)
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
            "Bank Account Discovery",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifies when a new bank account is detected in your transaction SMS"
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }
}
