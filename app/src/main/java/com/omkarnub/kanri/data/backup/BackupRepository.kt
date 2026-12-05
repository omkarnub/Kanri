package com.omkarnub.kanri.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.omkarnub.kanri.data.db.KanriDatabase
import com.omkarnub.kanri.data.wallet.WalletPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BackupRepository(private val context: Context) {

    private val db = KanriDatabase.getDatabase(context)

    suspend fun createBackupPayload(): BackupPayload = withContext(Dispatchers.IO) {
        db.withTransaction {
            val txs = db.transactionDao().getAllTransactionsSync()
            val cats = db.categoryDao().getAllCategoriesSync()
            val budgets = db.budgetDao().getAllBudgetsSync()
            val lending = db.lendingDao().getAllRecordsSync()
            val repayments = db.lendingDao().getAllRepaymentsSync()
            val mappings = db.categoryDao().getAllMappings()
            val walletBalances = db.walletDao().getBalancesSync()
            val recurringPayments = db.recurringPaymentDao().getAllRecurringPaymentsSync()
            val savingsGoals = db.savingsGoalDao().getAllGoalsSync()
            val savingsGoalContributions = db.savingsGoalDao().getAllContributionsSync()
            val bankAccounts = db.bankAccountDao().getAllAccountsSync()

            BackupPayload(
                transactions = txs,
                categories = cats,
                budgets = budgets,
                lendingRecords = lending,
                counterpartyMappings = mappings,
                lendingRepayments = repayments,
                walletBalances = walletBalances,
                recurringPayments = recurringPayments,
                savingsGoals = savingsGoals,
                savingsGoalContributions = savingsGoalContributions,
                bankAccounts = bankAccounts
            )
        }
    }

    suspend fun exportBackupToUri(uri: Uri, passphrase: String? = null): Result<BackupStats> = withContext(Dispatchers.IO) {
        try {
            val payload = createBackupPayload()
            val jsonString = BackupJsonParser.toJson(payload)
            val outputBytes = if (!passphrase.isNullOrBlank()) {
                BackupCryptoHelper.encryptJson(jsonString, passphrase)
            } else {
                jsonString.toByteArray(Charsets.UTF_8)
            }

            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(outputBytes)
                outputStream.flush()
            } ?: return@withContext Result.failure(Exception("Could not open destination file"))

            val stats = BackupStats(
                transactionCount = payload.transactions.size,
                categoryCount = payload.categories.size,
                budgetCount = payload.budgets.size,
                lendingCount = payload.lendingRecords.size,
                mappingCount = payload.counterpartyMappings.size,
                repaymentCount = payload.lendingRepayments.size,
                walletCount = payload.walletBalances.size,
                recurringCount = payload.recurringPayments.size,
                goalCount = payload.savingsGoals.size
            )
            Result.success(stats)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun isBackupFileEncrypted(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val headerBytes = ByteArray(BackupCryptoHelper.MAGIC_HEADER.size)
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val read = inputStream.read(headerBytes)
                read == headerBytes.size && BackupCryptoHelper.isEncryptedBackup(headerBytes)
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    suspend fun restoreBackupFromUri(
        uri: Uri,
        passphrase: String? = null,
        clearExisting: Boolean = false
    ): Result<BackupStats> = withContext(Dispatchers.IO) {
        try {
            val maxBackupBytes = 50 * 1024 * 1024 // 50 MB safety cap against OOM
            val bytes = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = inputStream.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > maxBackupBytes) {
                        return@withContext Result.failure(Exception("Backup file exceeds maximum supported size (50 MB)."))
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: return@withContext Result.failure(Exception("Could not open source file"))

            val jsonString = if (BackupCryptoHelper.isEncryptedBackup(bytes)) {
                if (passphrase.isNullOrBlank()) {
                    return@withContext Result.failure(Exception("This backup file is encrypted. Please enter the backup passphrase."))
                }
                try {
                    BackupCryptoHelper.decryptJson(bytes, passphrase)
                } catch (e: Exception) {
                    return@withContext Result.failure(Exception("Incorrect backup password or corrupted backup file."))
                }
            } else {
                String(bytes, Charsets.UTF_8)
            }

            restoreBackupFromJson(jsonString, clearExisting)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreBackupFromJson(jsonString: String, clearExisting: Boolean = true): Result<BackupStats> = withContext(Dispatchers.IO) {
        try {
            val payload = BackupJsonParser.fromJson(jsonString)

            db.withTransaction {
                if (clearExisting) {
                    db.transactionDao().deleteAllTransactions()
                    db.budgetDao().deleteAllBudgets()
                    db.lendingDao().deleteAllRepayments()
                    db.lendingDao().deleteAllRecords()
                    db.recurringPaymentDao().deleteAll()
                    db.savingsGoalDao().deleteAllContributions()
                    db.savingsGoalDao().deleteAll()
                    db.categoryDao().deleteAllMappings()
                    db.categoryDao().deleteAllCategories()
                    db.walletDao().deleteAll()
                    db.bankAccountDao().deleteAll()
                }

                if (payload.categories.isNotEmpty()) {
                    db.categoryDao().insertCategories(payload.categories)
                }
                if (payload.transactions.isNotEmpty()) {
                    payload.transactions.chunked(500).forEach { chunk ->
                        db.transactionDao().insertAll(chunk)
                    }
                }
                if (payload.budgets.isNotEmpty()) {
                    db.budgetDao().insertAllBudgets(payload.budgets)
                }
                val validLendingIds = payload.lendingRecords.map { it.id }.toSet()
                if (payload.lendingRecords.isNotEmpty()) {
                    db.lendingDao().insertAll(payload.lendingRecords)
                }
                val validRepayments = payload.lendingRepayments.filter { it.lendingId in validLendingIds }
                if (validRepayments.isNotEmpty()) {
                    validRepayments.chunked(500).forEach { chunk ->
                        db.lendingDao().insertAllRepayments(chunk)
                    }
                }
                if (payload.counterpartyMappings.isNotEmpty()) {
                    payload.counterpartyMappings.chunked(500).forEach { chunk ->
                        db.categoryDao().insertMappings(chunk)
                    }
                }
                if (payload.walletBalances.isNotEmpty()) {
                    db.walletDao().insertAll(payload.walletBalances)
                }
                if (payload.bankAccounts.isNotEmpty()) {
                    db.bankAccountDao().insertAll(payload.bankAccounts)
                }
                if (payload.recurringPayments.isNotEmpty()) {
                    payload.recurringPayments.chunked(500).forEach { chunk ->
                        db.recurringPaymentDao().insertAll(chunk)
                    }
                }
                val validGoalIds = payload.savingsGoals.map { it.id }.toSet()
                if (payload.savingsGoals.isNotEmpty()) {
                    db.savingsGoalDao().insertAll(payload.savingsGoals)
                }
                val validContributions = payload.savingsGoalContributions.filter { it.goalId in validGoalIds }
                if (validContributions.isNotEmpty()) {
                    validContributions.chunked(500).forEach { chunk ->
                        db.savingsGoalDao().insertAllContributions(chunk)
                    }
                }
            }

            if (payload.walletBalances.isNotEmpty()) {
                WalletPreferences.getInstance(context).isWalletSetupCompleted = true
            }
            try {
                com.omkarnub.kanri.widget.KanriWidgetsUpdater.updateAllWidgets(context)
            } catch (_: Exception) {
                // Widgets are optional if none are placed
            }

            val stats = BackupStats(
                transactionCount = payload.transactions.size,
                categoryCount = payload.categories.size,
                budgetCount = payload.budgets.size,
                lendingCount = payload.lendingRecords.size,
                mappingCount = payload.counterpartyMappings.size,
                repaymentCount = payload.lendingRepayments.size,
                walletCount = payload.walletBalances.size,
                recurringCount = payload.recurringPayments.size,
                goalCount = payload.savingsGoals.size
            )
            Result.success(stats)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
