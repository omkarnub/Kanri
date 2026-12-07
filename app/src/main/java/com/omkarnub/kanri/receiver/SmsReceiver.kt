package com.omkarnub.kanri.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.omkarnub.kanri.BuildConfig
import com.omkarnub.kanri.data.crash.CrashLogger
import com.omkarnub.kanri.data.db.KanriDatabase
import com.omkarnub.kanri.data.parser.DeduplicationResult
import com.omkarnub.kanri.data.parser.NotificationDeduplicationHelper
import com.omkarnub.kanri.data.parser.SmsParser
import com.omkarnub.kanri.ui.popup.InstantPopupNotificationHelper
import com.omkarnub.kanri.ui.popup.InstantPopupService
import com.omkarnub.kanri.ui.popup.OverlayPermissionHelper
import com.omkarnub.kanri.util.DevCaptureLogger
import com.omkarnub.kanri.widget.KanriWidgetsUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Manifest-registered BroadcastReceiver for SMS alerts (Primary transaction capture pipeline).
 *
 * Reliability fixes & architecture:
 * 1. Manifest-registered with priority 999 and BROADCAST_SMS permission:
 *    Ensures this receiver wakes up and executes on-device even if Kanri's app process is closed
 *    or killed by Android memory reclamation.
 * 2. Asynchronous execution via goAsync() + CoroutineScope(Dispatchers.IO):
 *    Prevents Android Main thread ANRs while writing to encrypted Room DB / SQLCipher.
 * 3. Multi-part SMS PDU reassembly:
 *    Concatenates fragmented SMS parts so long bank debit alerts are parsed as a unified payload.
 * 4. PDU Carrier Timestamp extraction:
 *    Uses carrier timestamp from SMS PDU (or parsed date) to handle delayed-delivery SMS correctly.
 * 5. Primary source of truth:
 *    Bank SMS is the ONLY authoritative source for money SENT (UPI debits, ATM cash withdrawals, card swipes).
 */
class SmsReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "SmsReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        try {
            if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
                return
            }

            // Extract SMS messages from intent PDUs
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            if (messages.isNullOrEmpty()) {
                return
            }

            // 1. Reassemble multi-part SMS messages grouped by originating sender
            val grouped = linkedMapOf<String, MutableList<android.telephony.SmsMessage>>()
            for (msg in messages) {
                val key = msg.originatingAddress ?: ""
                grouped.getOrPut(key) { mutableListOf() }.add(msg)
            }
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        // Copy raw SMS payloads synchronously; perform reassembly, regex parsing, and SQLCipher I/O off the main thread.
        val rawMessages = grouped.map { (senderAddr, parts) ->
            val body = parts.joinToString("") { it.messageBody ?: "" }
            val ts = parts.firstOrNull()?.timestampMillis?.takeIf { it > 0 } ?: System.currentTimeMillis()
            Triple(senderAddr, body, ts)
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeout(8_500L) {
                    val parsedEntries = rawMessages.mapNotNull { (senderAddr, body, ts) ->
                        if (BuildConfig.DEBUG) {
                            Log.d(TAG, "SMS broadcast received (length=${body.length})")
                        }
                        SmsParser.parse(body = body, sender = senderAddr, timestamp = ts)
                    }
                    if (parsedEntries.isEmpty()) {
                        if (BuildConfig.DEBUG) {
                            Log.d(TAG, "SMS not recognized as financial transaction or ignored (OTP/promo/request).")
                        }
                        return@withTimeout
                    }

                    val db = KanriDatabase.getDatabase(appContext)
                    val atmMode = com.omkarnub.kanri.data.wallet.WalletPreferences.getInstance(appContext).atmWithdrawalMode
                    var shouldUpdateWidgets = false

                    for (parsed in parsedEntries) {
                        if (BuildConfig.DEBUG) {
                            Log.i(
                                TAG,
                                "Parsed SMS Transaction: Type=${parsed.type}, Amount=${parsed.amount}, Counterparty=${parsed.counterparty}, Bank=${parsed.bank}, Ref=${parsed.refNo}"
                            )
                        }

                        val result = NotificationDeduplicationHelper.processIncomingTransaction(
                            dao = db.transactionDao(),
                            categoryDao = db.categoryDao(),
                            parsed = parsed,
                            atmMode = atmMode,
                            bankAccountDao = db.bankAccountDao()
                        )

                        when (result) {
                            is DeduplicationResult.Inserted -> {
                                val rowId = result.id
                                val entity = result.entity
                                val isDebit = entity.type.equals("DEBIT", ignoreCase = true)
                                val counterparty = entity.counterparty ?: entity.displayName ?: if (isDebit) "Expense" else "Income"

                                if (BuildConfig.DEBUG) {
                                    Log.i(TAG, "Saved SMS transaction to Room DB with ID: $rowId")
                                }

                                // Developer debug toast & log
                                DevCaptureLogger.logCapture(
                                    context = appContext,
                                    source = "SMS",
                                    amount = entity.amount,
                                    type = entity.type,
                                    counterparty = counterparty,
                                    bank = entity.bank
                                )

                                // Trigger Truecaller-style Instant Popup or Notification Fallback
                                try {
                                    if (OverlayPermissionHelper.canDrawOverlays(appContext)) {
                                        try {
                                            val serviceIntent = Intent(appContext, InstantPopupService::class.java).apply {
                                                putExtra(InstantPopupService.EXTRA_TRANSACTION_ID, rowId)
                                                putExtra(InstantPopupService.EXTRA_AMOUNT, entity.amount)
                                                putExtra(InstantPopupService.EXTRA_IS_DEBIT, isDebit)
                                                putExtra(InstantPopupService.EXTRA_COUNTERPARTY, counterparty)
                                                putExtra(InstantPopupService.EXTRA_BANK, entity.bank)
                                                putExtra(InstantPopupService.EXTRA_SOURCE_TYPE, entity.sourceType)
                                                putExtra(InstantPopupService.EXTRA_RAW_SMS, entity.rawSms)
                                                putExtra(InstantPopupService.EXTRA_ACCOUNT_ID, entity.accountId ?: -1L)
                                            }
                                            appContext.startForegroundService(serviceIntent)
                                        } catch (fgsEx: Exception) {
                                            Log.w(TAG, "Failed to start overlay service, falling back to notification", fgsEx)
                                            InstantPopupNotificationHelper.showInstantTransactionNotification(
                                                context = appContext,
                                                txId = rowId,
                                                amount = entity.amount,
                                                isDebit = isDebit,
                                                counterparty = counterparty,
                                                bank = entity.bank,
                                                sourceType = entity.sourceType
                                            )
                                        }
                                    } else {
                                        InstantPopupNotificationHelper.showInstantTransactionNotification(
                                            context = appContext,
                                            txId = rowId,
                                            amount = entity.amount,
                                            isDebit = isDebit,
                                            counterparty = counterparty,
                                            bank = entity.bank,
                                            sourceType = entity.sourceType
                                        )
                                    }
                                    result.newlyDiscoveredAccount?.let { pendingAcc ->
                                        runCatching {
                                            com.omkarnub.kanri.data.wallet.BankAccountDiscoveryNotifier.notifyNewAccountDetected(appContext, pendingAcc)
                                        }
                                    }
                                    if (isDebit) {
                                        runCatching {
                                            com.omkarnub.kanri.data.budget.BudgetAlertManager.evaluateAndNotify(appContext, db)
                                        }
                                    }
                                    shouldUpdateWidgets = true
                                } catch (popupEx: Exception) {
                                    Log.e(TAG, "Error launching instant popup/notification", popupEx)
                                    CrashLogger.logHandledException(appContext, "SmsReceiver.popup", popupEx)
                                }
                            }
                            is DeduplicationResult.Enriched -> {
                                if (BuildConfig.DEBUG) {
                                    Log.i(TAG, "SMS enriched existing transaction ${result.id}")
                                }
                                DevCaptureLogger.logDeduplicationMerge(
                                    context = appContext,
                                    source = "SMS",
                                    amount = parsed.amount,
                                    counterparty = result.updatedCounterparty,
                                    existingId = result.id
                                )
                                result.newlyDiscoveredAccount?.let { pendingAcc ->
                                    runCatching {
                                        com.omkarnub.kanri.data.wallet.BankAccountDiscoveryNotifier.notifyNewAccountDetected(appContext, pendingAcc)
                                    }
                                }
                                shouldUpdateWidgets = true
                            }
                            is DeduplicationResult.SkippedDuplicate -> {
                                if (BuildConfig.DEBUG) {
                                    Log.d(TAG, "Duplicate transaction detected (already captured in tx ${result.existingId}). Skipping.")
                                }
                            }
                        }
                    }

                    if (shouldUpdateWidgets) {
                        KanriWidgetsUpdater.updateAllWidgets(appContext)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "Error saving SMS transaction to database", e)
                CrashLogger.logHandledException(appContext, "SmsReceiver.save", e)
            } finally {
                pendingResult.finish()
            }
        }
        } catch (t: Throwable) {
            Log.e(TAG, "Unhandled exception in SmsReceiver", t)
            CrashLogger.logHandledException(context, "SmsReceiver.onReceive", t)
        }
    }
}
