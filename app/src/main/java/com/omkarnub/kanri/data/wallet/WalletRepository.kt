package com.omkarnub.kanri.data.wallet

import android.util.Log
import kotlinx.coroutines.CancellationException
import android.content.Context
import androidx.room.withTransaction
import com.omkarnub.kanri.data.db.KanriDatabase
import com.omkarnub.kanri.data.db.TransactionDao
import com.omkarnub.kanri.data.db.TransactionEntity
import com.omkarnub.kanri.data.db.WalletBalanceEntity
import com.omkarnub.kanri.data.db.WalletDao
import com.omkarnub.kanri.widget.KanriWidgetsUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class WalletRepository(
    private val context: Context? = null,
    private val db: KanriDatabase? = context?.let { KanriDatabase.getDatabase(it) },
    private val walletDao: WalletDao = db?.walletDao() ?: throw IllegalArgumentException("walletDao must be provided if db is null"),
    private val transactionDao: TransactionDao = db?.transactionDao() ?: throw IllegalArgumentException("transactionDao must be provided if db is null"),
    private val walletPrefs: WalletPreferences? = context?.let { WalletPreferences.getInstance(it) }
) {
    private suspend inline fun <T> runInTransaction(crossinline block: suspend () -> T): T {
        return if (db != null) {
            db.withTransaction { block() }
        } else {
            block()
        }
    }

    /**
     * Observes live balances: Cash, Online, Total.
     */
    fun observeBalances(): Flow<WalletBalances> {
        val bankAccountsFlow = db?.bankAccountDao()?.observeConfirmedAccounts()
            ?: kotlinx.coroutines.flow.flowOf(emptyList())
        return combine(
            walletDao.observeBalances(),
            transactionDao.observeWalletTransactions(),
            bankAccountsFlow
        ) { balanceEntities, txRows, confirmedAccounts ->
            val summaries = confirmedAccounts.map { acc ->
                BankAccountBalanceSummary(
                    accountId = acc.id,
                    bankName = acc.bankName,
                    accountMask = acc.accountMask,
                    displayLabel = acc.displayLabel,
                    balance = WalletBalanceCalculator.bankAccountBalance(
                        accountId = acc.id,
                        openingAmount = acc.openingBalance,
                        openingTimestamp = acc.openingTimestamp,
                        transactions = txRows
                    ),
                    isDefault = acc.isDefault
                )
            }
            if (balanceEntities.isEmpty() && summaries.isEmpty()) {
                WalletBalances(
                    cash = 0.0,
                    online = 0.0,
                    total = 0.0,
                    isConfigured = false,
                    bankAccountSummaries = emptyList()
                )
            } else {
                val map = balanceEntities.associateBy { it.walletId.uppercase() }
                val base = WalletBalanceCalculator.balances(map, txRows)
                if (summaries.isNotEmpty()) {
                    // Guarantee Online Total == exact paise sum of all confirmed bank accounts, and Total == Cash + Online
                    val sumBanks = com.omkarnub.kanri.util.MoneyMath.sumAmounts(summaries.map { it.balance })
                    val totalLiquid = com.omkarnub.kanri.util.MoneyMath.add(base.cash, sumBanks)
                    base.copy(
                        online = sumBanks,
                        total = totalLiquid,
                        isConfigured = true,
                        bankAccountSummaries = summaries
                    )
                } else {
                    base.copy(bankAccountSummaries = emptyList())
                }
            }
        }
    }

    /**
     * Checks if wallets have been set up.
     */
    fun isConfigured(): Flow<Boolean> {
        return walletDao.observeBalances().map { it.isNotEmpty() }
    }

    suspend fun isConfiguredSync(): Boolean = withContext(Dispatchers.IO) {
        walletDao.getCount() >= 2
    }

    suspend fun getOpeningBalancesSync(): Map<String, WalletBalanceEntity> = withContext(Dispatchers.IO) {
        walletDao.getBalancesSync().associateBy { it.walletId.uppercase() }
    }

    /**
     * First-time setup or full re-initialization of Cash and Online opening balances.
     */
    suspend fun setup(
        cashAmount: Double,
        onlineAmount: Double,
        atmMode: AtmWithdrawalMode = AtmWithdrawalMode.TRANSFER
    ): Unit = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cashOpening = WalletBalanceEntity(
            walletId = "CASH",
            openingAmount = WalletBalanceCalculator.roundTo2Decimals(cashAmount),
            openingTimestamp = now
        )
        val onlineOpening = WalletBalanceEntity(
            walletId = "ONLINE",
            openingAmount = WalletBalanceCalculator.roundTo2Decimals(onlineAmount),
            openingTimestamp = now
        )

        runInTransaction {
            walletDao.insertAll(listOf(cashOpening, onlineOpening))
            walletPrefs?.atmWithdrawalMode = atmMode
            walletPrefs?.isWalletSetupCompleted = true

            if (atmMode == AtmWithdrawalMode.TRANSFER) {
                transactionDao.rewriteAtmTransfers("CASH")
            }
        }

        if (context != null) {
            try {
                KanriWidgetsUpdater.updateAllWidgets(context)
            } catch (ce: CancellationException) { throw ce } catch (e: Exception) { Log.w("WalletRepository", "Non-fatal sync failure", e) }
        }
    }

    /**
     * Edits opening balances and timestamps directly.
     */
    suspend fun editOpeningBalances(
        cashAmount: Double,
        onlineAmount: Double
    ): Unit = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cashOpening = WalletBalanceEntity(
            walletId = "CASH",
            openingAmount = WalletBalanceCalculator.roundTo2Decimals(cashAmount),
            openingTimestamp = now
        )
        val onlineOpening = WalletBalanceEntity(
            walletId = "ONLINE",
            openingAmount = WalletBalanceCalculator.roundTo2Decimals(onlineAmount),
            openingTimestamp = now
        )

        runInTransaction {
            walletDao.insertAll(listOf(cashOpening, onlineOpening))
        }

        if (context != null) {
            try {
                KanriWidgetsUpdater.updateAllWidgets(context)
            } catch (ce: CancellationException) { throw ce } catch (e: Exception) { Log.w("WalletRepository", "Non-fatal sync failure", e) }
        }
    }

    /**
     * Corrects a wallet's current balance to desiredBalance by adjusting opening_amount
     * and preserving opening_timestamp.
     */
    suspend fun correct(wallet: String, desiredBalance: Double): Double = withContext(Dispatchers.IO) {
        val targetWallet = wallet.uppercase().trim()
        val roundedDesired = WalletBalanceCalculator.roundTo2Decimals(desiredBalance)

        val newOpening = runInTransaction {
            val entity = walletDao.getBalance(targetWallet)
                ?: throw IllegalStateException("Wallet $targetWallet is not set up.")

            val allTxs = transactionDao.getWalletTransactionsSync()
            val currentBal = WalletBalanceCalculator.balance(
                targetWallet,
                entity.openingAmount,
                entity.openingTimestamp,
                allTxs
            )

            val updatedOpening = WalletBalanceCalculator.correctionToOpening(
                desiredBalance = roundedDesired,
                currentBalance = currentBal,
                currentOpeningAmount = entity.openingAmount
            )

            walletDao.updateOpeningAmount(targetWallet, updatedOpening)
            updatedOpening
        }

        if (context != null) {
            try {
                KanriWidgetsUpdater.updateAllWidgets(context)
            } catch (ce: CancellationException) { throw ce } catch (e: Exception) { Log.w("WalletRepository", "Non-fatal sync failure", e) }
        }

        newOpening
    }

    /**
     * Moves money from one wallet to another (creates a WALLET_TRANSFER row).
     */
    suspend fun moveMoney(
        fromWallet: String,
        toWallet: String,
        amount: Double,
        timestamp: Long = System.currentTimeMillis(),
        note: String? = null
    ): Long = withContext(Dispatchers.IO) {
        val cleanAmount = WalletBalanceCalculator.roundTo2Decimals(amount)
        require(cleanAmount > 0.0) { "Transfer amount must be greater than zero." }

        val from = fromWallet.uppercase().trim()
        val to = toWallet.uppercase().trim()

        val transferTx = TransactionEntity(
            type = "DEBIT",
            amount = cleanAmount,
            sourceType = "WALLET_TRANSFER",
            counterparty = "Transfer to $to",
            displayName = "Transfer ($from → $to)",
            bank = null,
            refNo = "TRANSFER_${System.currentTimeMillis()}",
            timestamp = timestamp,
            categoryId = null,
            rawSms = "Moved ₹$cleanAmount from $from to $to",
            isDuplicate = false,
            isManualEntry = true,
            needsReview = false,
            reviewReason = null,
            notes = note,
            wallet = from,
            transferToWallet = to
        )

        val insertedId = runInTransaction {
            transactionDao.insert(transferTx)
        }

        if (context != null) {
            try {
                KanriWidgetsUpdater.updateAllWidgets(context)
            } catch (ce: CancellationException) { throw ce } catch (e: Exception) { Log.w("WalletRepository", "Non-fatal sync failure", e) }
        }

        insertedId
    }

    /**
     * Atomically switches ATM withdrawal mode in preference and updates ATM debit rows.
     */
    suspend fun setAtmWithdrawalMode(mode: AtmWithdrawalMode): Unit = withContext(Dispatchers.IO) {
        runInTransaction {
            walletPrefs?.atmWithdrawalMode = mode
            val targetTransferWallet = if (mode == AtmWithdrawalMode.TRANSFER) "CASH" else null
            transactionDao.rewriteAtmTransfers(targetTransferWallet)
        }

        if (context != null) {
            try {
                KanriWidgetsUpdater.updateAllWidgets(context)
            } catch (ce: CancellationException) { throw ce } catch (e: Exception) { Log.w("WalletRepository", "Non-fatal sync failure", e) }
        }
    }

    /**
     * Computes the balance of a wallet after a specific transaction.
     */
    suspend fun getBalanceAfter(
        wallet: String,
        transaction: TransactionEntity
    ): Double? = withContext(Dispatchers.IO) {
        val targetWallet = wallet.uppercase().trim()
        if (targetWallet == "NONE") return@withContext null

        val entity = walletDao.getBalance(targetWallet) ?: return@withContext null
        val allTxs = transactionDao.getWalletTransactionsSync()

        val row = WalletTxnRow(
            id = transaction.id,
            type = transaction.type,
            amount = transaction.amount,
            wallet = transaction.wallet,
            transferToWallet = transaction.transferToWallet,
            timestamp = transaction.timestamp,
            isDuplicate = transaction.isDuplicate
        )

        WalletBalanceCalculator.balanceAfter(
            wallet = targetWallet,
            targetTransaction = row,
            openingAmount = entity.openingAmount,
            openingTimestamp = entity.openingTimestamp,
            allTransactions = allTxs
        )
    }

    /**
     * Converts a specific transaction into a cash deposit or cash withdrawal transfer.
     */
    suspend fun convertToTransfer(
        transactionId: Long,
        wallet: String,
        transferToWallet: String
    ): Unit = withContext(Dispatchers.IO) {
        runInTransaction {
            transactionDao.convertTransactionToTransfer(
                id = transactionId,
                wallet = wallet.uppercase().trim(),
                transferToWallet = transferToWallet.uppercase().trim()
            )
        }

        if (context != null) {
            try {
                KanriWidgetsUpdater.updateAllWidgets(context)
            } catch (ce: CancellationException) { throw ce } catch (e: Exception) { Log.w("WalletRepository", "Non-fatal sync failure", e) }
        }
    }

    /**
     * Resets wallet balances and settings without deleting transactions.
     */
    suspend fun reset(): Unit = withContext(Dispatchers.IO) {
        runInTransaction {
            walletDao.deleteAll()
            walletPrefs?.reset()
        }

        if (context != null) {
            try {
                KanriWidgetsUpdater.updateAllWidgets(context)
            } catch (ce: CancellationException) { throw ce } catch (e: Exception) { Log.w("WalletRepository", "Non-fatal sync failure", e) }
        }
    }

    /**
     * Adjusts an individual bank account's opening balance so its live balance becomes [desiredBalance]
     * without altering or deleting any transaction history.
     */
    suspend fun correctBankAccountBalance(
        accountId: Long,
        desiredBalance: Double
    ): Unit = withContext(Dispatchers.IO) {
        val bankDao = db?.bankAccountDao() ?: return@withContext
        val account = bankDao.getById(accountId) ?: return@withContext
        val txRows = transactionDao.getWalletTransactionsSync()
        val currentBalance = WalletBalanceCalculator.bankAccountBalance(
            accountId = account.id,
            openingAmount = account.openingBalance,
            openingTimestamp = account.openingTimestamp,
            transactions = txRows
        )
        val newOpening = WalletBalanceCalculator.correctionToOpening(
            desiredBalance = desiredBalance,
            currentBalance = currentBalance,
            currentOpeningAmount = account.openingBalance
        )
        bankDao.updateOpeningBalance(accountId, newOpening)
        if (context != null) {
            runCatching { com.omkarnub.kanri.widget.KanriWidgetsUpdater.updateAllWidgets(context) }
        }
    }

    /**
     * Sets [accountId] as the sole default online bank account atomically.
     */
    suspend fun setDefaultBankAccount(accountId: Long): Unit = withContext(Dispatchers.IO) {
        val bankDao = db?.bankAccountDao() ?: return@withContext
        runInTransaction {
            bankDao.clearDefaultFlags()
            bankDao.setDefaultAccount(accountId)
        }
    }

    /**
     * Archives a bank account safely without deleting historical transactions,
     * promoting the next active account to default if the archived one was default.
     */
    suspend fun archiveBankAccount(accountId: Long): Unit = withContext(Dispatchers.IO) {
        val bankDao = db?.bankAccountDao() ?: return@withContext
        runInTransaction {
            val target = bankDao.getById(accountId)
            bankDao.archiveAccount(accountId)
            if (target?.isDefault == true) {
                val remaining = bankDao.getConfirmedAccountsSync().firstOrNull { it.id != accountId }
                if (remaining != null) {
                    bankDao.clearDefaultFlags()
                    bankDao.setDefaultAccount(remaining.id)
                }
            }
        }
        if (context != null) {
            runCatching { com.omkarnub.kanri.widget.KanriWidgetsUpdater.updateAllWidgets(context) }
        }
    }

    /**
     * Supports internal transfers between Cash <-> Bank Account or Bank Account A -> Bank Account B.
     */
    suspend fun moveMoneyBetweenAccounts(
        fromWallet: String,
        toWallet: String,
        fromAccountId: Long? = null,
        toAccountId: Long? = null,
        amount: Double,
        timestamp: Long = System.currentTimeMillis(),
        note: String? = null
    ): Long = withContext(Dispatchers.IO) {
        val cleanAmount = com.omkarnub.kanri.util.MoneyMath.roundTo2Decimals(amount)
        require(cleanAmount > 0.0) { "Transfer amount must be positive" }
        val tx = com.omkarnub.kanri.data.db.TransactionEntity(
            type = "DEBIT",
            amount = cleanAmount,
            sourceType = "WALLET_TRANSFER",
            counterparty = note?.takeIf { it.isNotBlank() } ?: "Account Transfer",
            displayName = note?.takeIf { it.isNotBlank() } ?: "Account Transfer",
            timestamp = timestamp,
            rawSms = "Internal transfer",
            isManualEntry = true,
            wallet = fromWallet.uppercase().trim(),
            transferToWallet = toWallet.uppercase().trim(),
            accountId = fromAccountId,
            transferToAccountId = toAccountId
        )
        val id = transactionDao.insert(tx)
        if (context != null) {
            runCatching { com.omkarnub.kanri.widget.KanriWidgetsUpdater.updateAllWidgets(context) }
        }
        id
    }
}
