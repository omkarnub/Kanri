package com.omkarnub.kanri

import android.app.Application
import android.os.StrictMode
import com.omkarnub.kanri.data.crash.CrashLogger
import com.omkarnub.kanri.data.export.ExportScheduler
import com.omkarnub.kanri.data.lending.LendingReminderScheduler
import com.omkarnub.kanri.data.notification.DailyReminderScheduler
import com.omkarnub.kanri.data.update.AppUpdateManager
import com.omkarnub.kanri.data.update.AppUpdateWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KanriApplication : Application() {

    // Bounded application-lifetime scope used to offload non-UI startup registration off main thread.
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .detectCustomSlowCalls()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectLeakedClosableObjects()
                    .detectActivityLeaks()
                    .detectLeakedRegistrationObjects()
                    .penaltyLog()
                    .build()
            )
        }
        CrashLogger.install(this)
        applicationScope.launch {
            val steps: List<Pair<String, () -> Unit>> = listOf(
                "WarmPreferences" to {
                    com.omkarnub.kanri.ui.theme.ThemePreferences.getInstance(this@KanriApplication)
                    com.omkarnub.kanri.data.security.SecurityPreferences.getInstance(this@KanriApplication)
                    com.omkarnub.kanri.ui.onboarding.OnboardingPreferences.getInstance(this@KanriApplication)
                },
                "DailyReminderScheduler" to { DailyReminderScheduler.init(this@KanriApplication) },
                "ExportScheduler" to { ExportScheduler.init(this@KanriApplication) },
                "LendingReminderScheduler" to { LendingReminderScheduler.init(this@KanriApplication) },
                "CurrencyPreferences" to { com.omkarnub.kanri.util.CurrencyPreferences.getInstance(this@KanriApplication) },
                "MidnightWidgetResetWorker" to { com.omkarnub.kanri.widget.MidnightWidgetResetWorker.schedule(this@KanriApplication) },
                "SkyWidgetProvider" to { com.omkarnub.kanri.widget.providers.SkyWidgetProvider.schedulePeriodicRefresh(this@KanriApplication) },
                "NotificationListenerWatchdogWorker" to { com.omkarnub.kanri.ui.notification.NotificationListenerWatchdogWorker.schedule(this@KanriApplication) },
                "AppUpdateChannel" to { AppUpdateManager.createNotificationChannel(this@KanriApplication) },
                "AppUpdateWorker" to { AppUpdateWorker.schedule(this@KanriApplication) },
                "AppShortcutManager" to { com.omkarnub.kanri.util.AppShortcutManager.publishShortcuts(this@KanriApplication) },
                "WarmDatabase" to {
                    // Triggers lazy SQLCipher native load & PBKDF2 key derivation concurrently off main thread.
                    com.omkarnub.kanri.data.db.KanriDatabase.getDatabase(this@KanriApplication).openHelper.writableDatabase
                }
            )
            for ((name, step) in steps) {
                runCatching(step).onFailure { err ->
                    CrashLogger.logHandledException(this@KanriApplication, "KanriApplication.$name", err)
                }
            }
        }
    }
}
