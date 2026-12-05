package com.omkarnub.kanri.data.savings

import androidx.room.withTransaction
import com.omkarnub.kanri.data.db.KanriDatabase
import com.omkarnub.kanri.data.db.SavingsGoalContributionEntity
import com.omkarnub.kanri.data.db.SavingsGoalEntity
import com.omkarnub.kanri.data.db.TransactionEntity
import com.omkarnub.kanri.util.MoneyMath

/**
 * Resolves wallet linkage for Savings Goals and atomically syncs wallet balances when
 * funds are deposited into (deducted from linked wallet) or withdrawn from (refunded to linked wallet) a goal.
 *
 * Uses WALLET_TRANSFER rows with transferToWallet = "GOAL:<goalId>" so linked wallet balances
 * update accurately while monthly expense analytics (which exclude transfers) stay unaffected.
 */
object GoalWalletSyncHelper {

    data class ParsedWalletLink(
        val wallet: String,       // "CASH" or "ONLINE"
        val accountId: Long?      // Non-null when linked to a specific bank account ("BANK:<id>")
    )

    fun parseWalletLink(linkedWalletId: String?): ParsedWalletLink? {
        if (linkedWalletId.isNullOrBlank()) return null
        val trimmed = linkedWalletId.trim().uppercase()
        return when {
            trimmed == "CASH" -> ParsedWalletLink(wallet = "CASH", accountId = null)
            trimmed == "ONLINE" -> ParsedWalletLink(wallet = "ONLINE", accountId = null)
            trimmed.startsWith("BANK:") -> {
                val id = trimmed.removePrefix("BANK:").toLongOrNull() ?: return ParsedWalletLink("ONLINE", null)
                ParsedWalletLink(wallet = "ONLINE", accountId = id)
            }
            else -> null
        }
    }

    fun formatWalletBadge(linkedWalletId: String?, bankLabels: Map<Long, String> = emptyMap()): String? {
        val parsed = parseWalletLink(linkedWalletId) ?: return null
        return when {
            parsed.wallet == "CASH" -> "Cash"
            parsed.accountId != null -> bankLabels[parsed.accountId] ?: "Bank Account"
            else -> "Online"
        }
    }

    fun buildSyncTransaction(
        goalId: Long,
        goalTitle: String,
        linkedWalletId: String?,
        amount: Double,
        isDeposit: Boolean,
        timestamp: Long = System.currentTimeMillis()
    ): TransactionEntity? {
        val link = parseWalletLink(linkedWalletId) ?: return null
        val cleanAmount = MoneyMath.roundTo2Decimals(amount)
        if (cleanAmount <= 0.0) return null

        val goalWalletKey = "GOAL:$goalId"
        return if (isDeposit) {
            TransactionEntity(
                type = "DEBIT",
                amount = cleanAmount,
                sourceType = "WALLET_TRANSFER",
                counterparty = "Goal: $goalTitle",
                displayName = "Goal: $goalTitle",
                bank = if (link.wallet == "CASH") "Cash" else null,
                timestamp = timestamp,
                rawSms = "Savings goal allocation: $goalTitle",
                isManualEntry = true,
                wallet = link.wallet,
                transferToWallet = goalWalletKey,
                accountId = link.accountId
            )
        } else {
            TransactionEntity(
                type = "CREDIT",
                amount = cleanAmount,
                sourceType = "WALLET_TRANSFER",
                counterparty = "Goal Withdrawal: $goalTitle",
                displayName = "Goal Withdrawal: $goalTitle",
                bank = if (link.wallet == "CASH") "Cash" else null,
                timestamp = timestamp,
                rawSms = "Savings goal withdrawal: $goalTitle",
                isManualEntry = true,
                wallet = goalWalletKey,
                transferToWallet = link.wallet,
                transferToAccountId = link.accountId
            )
        }
    }

    suspend fun recordGoalAdjustment(
        db: KanriDatabase,
        goal: SavingsGoalEntity,
        amount: Double,
        isDeposit: Boolean,
        newTotal: Double,
        note: String?
    ) {
        val now = System.currentTimeMillis()
        val isDone = goal.targetAmount > 0 && newTotal >= goal.targetAmount

        db.withTransaction {
            db.savingsGoalDao().updateProgress(
                id = goal.id,
                newAmount = MoneyMath.roundTo2Decimals(newTotal),
                isCompleted = isDone
            )

            val syncTx = buildSyncTransaction(
                goalId = goal.id,
                goalTitle = goal.title,
                linkedWalletId = goal.linkedWalletId,
                amount = amount,
                isDeposit = isDeposit,
                timestamp = now
            )
            val syncTxId = if (syncTx != null) {
                db.transactionDao().insert(syncTx)
            } else null

            db.savingsGoalDao().insertContribution(
                SavingsGoalContributionEntity(
                    goalId = goal.id,
                    amount = if (isDeposit) MoneyMath.roundTo2Decimals(amount) else -MoneyMath.roundTo2Decimals(amount),
                    timestamp = now,
                    note = note ?: if (isDeposit) "Deposit" else "Withdrawal",
                    sourceTransactionId = syncTxId
                )
            )
        }
    }
}
