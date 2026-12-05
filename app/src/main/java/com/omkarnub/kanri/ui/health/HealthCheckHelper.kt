package com.omkarnub.kanri.ui.health

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationManagerCompat

@Immutable
data class HealthCheckItem(
    val id: String,
    val title: String,
    val description: String,
    val isHealthy: Boolean,
    val actionLabel: String,
    val isCritical: Boolean
)

@Immutable
data class HealthStatus(
    val items: List<HealthCheckItem>,
    val hasCriticalIssue: Boolean,
    val hasAnyIssue: Boolean,
    val warningSummary: String?
)

object HealthCheckHelper {

    fun checkHealth(context: Context): HealthStatus {
        val smsHealthy = com.omkarnub.kanri.util.SmsPermissionHelper.hasSmsPermissions(context)
        val enabledListeners = NotificationManagerCompat.getEnabledListenerPackages(context)
        val notificationListenerHealthy = enabledListeners.contains(context.packageName)

        val overlayHealthy = Settings.canDrawOverlays(context)

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryHealthy = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: true

        val items = listOf(
            HealthCheckItem(
                id = "sms",
                title = "Bank SMS Detection (Primary)",
                description = if (smsHealthy) "Bulletproof real-time bank debit & credit SMS capture active" else "SMS permissions missing. Sent payments (UPI/Card/ATM) cannot be auto-detected.",
                isHealthy = smsHealthy,
                actionLabel = "Grant SMS",
                isCritical = true
            ),
            HealthCheckItem(
                id = "notification",
                title = "Payment Apps Listener (Supplementary)",
                description = if (notificationListenerHealthy) "Actively detecting incoming money & rewards from GPay, Paytm, Amazon Pay" else "Notification access paused. Incoming payments won't auto-log.",
                isHealthy = notificationListenerHealthy,
                actionLabel = "Grant Access",
                isCritical = false
            ),
            HealthCheckItem(
                id = "overlay",
                title = "Instant Floating Popup",
                description = if (overlayHealthy) "Truecaller-style quick tag overlay enabled" else "Overlay permission missing. Notification fallback will be used.",
                isHealthy = overlayHealthy,
                actionLabel = "Enable Popup",
                isCritical = false
            ),
            HealthCheckItem(
                id = "battery",
                title = "Background Battery Exemption",
                description = if (batteryHealthy) "Unrestricted background operation active" else "Battery optimization may kill background listeners when phone sleeps.",
                isHealthy = batteryHealthy,
                actionLabel = "Exempt Battery",
                isCritical = false
            )
        )

        val hasCritical = items.any { it.isCritical && !it.isHealthy }
        val hasAny = items.any { !it.isHealthy }

        val summary = when {
            !smsHealthy -> "SMS permission missing: Bank debit alerts for sent payments won't auto-log."
            !notificationListenerHealthy -> "Notification access paused: Incoming money alerts from payment apps won't auto-log."
            !overlayHealthy -> "Instant floating overlay disabled: Tap to allow display over other apps."
            !batteryHealthy -> "Battery optimization active: Android may sleep background listeners."
            else -> null
        }

        return HealthStatus(
            items = items,
            hasCriticalIssue = hasCritical,
            hasAnyIssue = hasAny,
            warningSummary = summary
        )
    }

    fun openAction(context: Context, itemId: String) {
        when (itemId) {
            "sms" -> {
                if (context is android.app.Activity) {
                    com.omkarnub.kanri.util.SmsPermissionHelper.requestSmsPermissions(context)
                } else {
                    launchIntentSafely(
                        context,
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                }
            }
            "notification" -> {
                launchIntentSafely(
                    context,
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                    fallback = Intent(Settings.ACTION_SETTINGS)
                )
            }
            "overlay" -> {
                launchIntentSafely(
                    context,
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    ),
                    fallback = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }
            "battery" -> {
                launchIntentSafely(
                    context,
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}")
                    ),
                    fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                )
            }
        }
    }

    private fun launchIntentSafely(
        context: Context,
        primary: Intent,
        fallback: Intent? = null
    ) {
        try {
            primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(primary)
        } catch (_: ActivityNotFoundException) {
            if (fallback != null) {
                try {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(fallback)
                    return
                } catch (_: ActivityNotFoundException) {
                }
            }
            Toast.makeText(context, "Unable to open system settings on this device", Toast.LENGTH_SHORT).show()
        }
    }
}
