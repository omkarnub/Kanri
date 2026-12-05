package com.omkarnub.kanri.data.wallet

import com.omkarnub.kanri.data.db.WalletBalanceEntity
import com.omkarnub.kanri.util.MoneyMath
import java.util.Calendar

object WalletBalanceCalculator {

    /**
     * Returns the start of the current day (00:00:00.000) in epoch milliseconds.
     */
    fun getStartOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /**
     * Computes the net cash flow for a specific wallet ("CASH" or "ONLINE") on the current day
     * in exact integer paise: credits - debits + transfers_in - transfers_out.
     */
    fun todayNet(
        wallet: String,
        openingTimestamp: Long,
        startOfToday: Long,
        transactions: List<WalletTxnRow>
    ): Double {
        var deltaPaise = 0L
        val targetWallet = wallet.uppercase().trim()

        for (tx in transactions) {
            if (tx.isDuplicate) continue
            if (tx.timestamp < openingTimestamp || tx.timestamp < startOfToday) continue

            val txWallet = tx.wallet.uppercase().trim()
            val transferTo = tx.transferToWallet?.uppercase()?.trim()
            val amountPaise = MoneyMath.toPaise(tx.amount)

            if (transferTo != null) {
                if (txWallet == targetWallet) {
                    deltaPaise -= amountPaise
                }
                if (transferTo == targetWallet) {
                    deltaPaise += amountPaise
                }
            } else {
                if (txWallet == targetWallet) {
                    if (tx.type.equals("CREDIT", ignoreCase = true)) {
                        deltaPaise += amountPaise
                    } else if (tx.type.equals("DEBIT", ignoreCase = true)) {
                        deltaPaise -= amountPaise
                    }
                }
            }
        }

        return MoneyMath.fromPaise(deltaPaise)
    }

    /**
     * Rounds amount to 2 decimal places (paise) and ensures -0.00 is never returned.
     */
    fun roundTo2Decimals(amount: Double): Double = MoneyMath.roundTo2Decimals(amount)

    /**
     * Checks if a balance is strictly below zero.
     */
    fun isBelowZero(amount: Double): Boolean = MoneyMath.toPaise(amount) < 0L

    /**
     * Computes the balance for a specific wallet ("CASH" or "ONLINE") in exact integer paise:
     * opening_amount + credits - debits + transfers_in - transfers_out.
     */
    fun balance(
        wallet: String,
        openingAmount: Double,
        openingTimestamp: Long,
        transactions: List<WalletTxnRow>
    ): Double {
        var deltaPaise = 0L
        val targetWallet = wallet.uppercase().trim()

        for (tx in transactions) {
            if (tx.isDuplicate) continue
            if (tx.timestamp < openingTimestamp) continue

            val txWallet = tx.wallet.uppercase().trim()
            val transferTo = tx.transferToWallet?.uppercase()?.trim()
            val amountPaise = MoneyMath.toPaise(tx.amount)

            if (transferTo != null) {
                if (txWallet == targetWallet) {
                    deltaPaise -= amountPaise
                }
                if (transferTo == targetWallet) {
                    deltaPaise += amountPaise
                }
            } else {
                if (txWallet == targetWallet) {
                    if (tx.type.equals("CREDIT", ignoreCase = true)) {
                        deltaPaise += amountPaise
                    } else if (tx.type.equals("DEBIT", ignoreCase = true)) {
                        deltaPaise -= amountPaise
                    }
                }
            }
        }

        return MoneyMath.fromPaise(MoneyMath.toPaise(openingAmount) + deltaPaise)
    }

    /**
     * Computes Cash, Online, and Total balances and today's net cash flow given opening balances and transactions.
     */
    fun balances(
        openings: Map<String, WalletBalanceEntity>,
        transactions: List<WalletTxnRow>,
        startOfToday: Long = getStartOfTodayMillis()
    ): WalletBalances {
        val cashOpening = openings["CASH"]
        val onlineOpening = openings["ONLINE"]

        if (cashOpening == null && onlineOpening == null) {
            return WalletBalances(cash = 0.0, online = 0.0, total = 0.0, isConfigured = false)
        }

        val cashBalance = if (cashOpening != null) {
            balance("CASH", cashOpening.openingAmount, cashOpening.openingTimestamp, transactions)
        } else {
            0.0
        }

        val onlineBalance = if (onlineOpening != null) {
            balance("ONLINE", onlineOpening.openingAmount, onlineOpening.openingTimestamp, transactions)
        } else {
            0.0
        }

        val cashTodayNet = if (cashOpening != null) {
            todayNet("CASH", cashOpening.openingTimestamp, startOfToday, transactions)
        } else {
            0.0
        }

        val onlineTodayNet = if (onlineOpening != null) {
            todayNet("ONLINE", onlineOpening.openingTimestamp, startOfToday, transactions)
        } else {
            0.0
        }

        val total = MoneyMath.add(cashBalance, onlineBalance)
        return WalletBalances(
            cash = cashBalance,
            online = onlineBalance,
            total = total,
            isConfigured = true,
            cashOpeningTimestamp = cashOpening?.openingTimestamp,
            onlineOpeningTimestamp = onlineOpening?.openingTimestamp,
            cashTodayNet = cashTodayNet,
            onlineTodayNet = onlineTodayNet
        )
    }

    /**
     * Computes balance after a target transaction (inclusive), ordered by timestamp ASC, id ASC.
     */
    fun balanceAfter(
        wallet: String,
        targetTransaction: WalletTxnRow,
        openingAmount: Double,
        openingTimestamp: Long,
        allTransactions: List<WalletTxnRow>
    ): Double {
        if (targetTransaction.timestamp < openingTimestamp) {
            return roundTo2Decimals(openingAmount)
        }

        val filtered = allTransactions.filter {
            !it.isDuplicate &&
                    (it.timestamp < targetTransaction.timestamp ||
                            (it.timestamp == targetTransaction.timestamp && it.id <= targetTransaction.id))
        }

        return balance(wallet, openingAmount, openingTimestamp, filtered)
    }

    /**
     * Calculates the new opening_amount required so that the current balance becomes desiredBalance.
     * Keeps opening_timestamp untouched.
     */
    fun correctionToOpening(
        desiredBalance: Double,
        currentBalance: Double,
        currentOpeningAmount: Double
    ): Double {
        val adjustmentPaise = MoneyMath.toPaise(desiredBalance) - MoneyMath.toPaise(currentBalance)
        return MoneyMath.fromPaise(MoneyMath.toPaise(currentOpeningAmount) + adjustmentPaise)
    }

    /**
     * Computes exact integer-paise balance for a specific [com.omkarnub.kanri.data.db.BankAccountEntity]:
     * openingBalance + credits - debits + transfersIn - transfersOut.
     */
    fun bankAccountBalance(
        accountId: Long,
        openingAmount: Double,
        openingTimestamp: Long,
        transactions: List<WalletTxnRow>
    ): Double {
        var deltaPaise = 0L
        for (tx in transactions) {
            if (tx.isDuplicate) continue
            if (tx.timestamp < openingTimestamp) continue

            val amtPaise = MoneyMath.toPaise(tx.amount)
            val isTransfer = tx.transferToWallet != null || tx.transferToAccountId != null
            if (isTransfer) {
                if (tx.accountId == accountId) {
                    deltaPaise -= amtPaise
                }
                if (tx.transferToAccountId == accountId) {
                    deltaPaise += amtPaise
                }
            } else if (tx.accountId == accountId) {
                if (tx.type.equals("CREDIT", ignoreCase = true)) {
                    deltaPaise += amtPaise
                } else if (tx.type.equals("DEBIT", ignoreCase = true)) {
                    deltaPaise -= amtPaise
                }
            }
        }
        return MoneyMath.fromPaise(MoneyMath.toPaise(openingAmount) + deltaPaise)
    }
}
