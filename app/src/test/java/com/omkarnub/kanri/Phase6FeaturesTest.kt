package com.omkarnub.kanri

import androidx.sqlite.db.SupportSQLiteDatabase
import com.omkarnub.kanri.data.analytics.StreakCalculator
import com.omkarnub.kanri.data.db.KanriDatabase
import com.omkarnub.kanri.data.db.TransactionEntity
import com.omkarnub.kanri.data.savings.GoalWalletSyncHelper
import com.omkarnub.kanri.data.wallet.WalletBalanceCalculator
import com.omkarnub.kanri.data.wallet.WalletTxnRow
import com.omkarnub.kanri.util.MoneyMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.Calendar
import java.util.TimeZone

class Phase6FeaturesTest {

    @Test
    fun `StreakCalculator respects configurable daily spend cap in paise`() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val now = Calendar.getInstance(ist).apply {
            set(2026, Calendar.DECEMBER, 5, 18, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val day3 = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -2) }.timeInMillis
        val day4 = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -1) }.timeInMillis
        val day5 = now.timeInMillis

        // Day 3: spent 150 (breaks 100 cap), Day 4: spent 40 + 55 = 95 (under 100 cap), Day 5: spent 100 (at 100 cap)
        val txs = listOf(
            TransactionEntity(id = 1, type = "DEBIT", amount = 150.0, sourceType = "UPI", timestamp = day3),
            TransactionEntity(id = 2, type = "DEBIT", amount = 40.0, sourceType = "UPI", timestamp = day4),
            TransactionEntity(id = 3, type = "DEBIT", amount = 55.0, sourceType = "UPI", timestamp = day4),
            TransactionEntity(id = 4, type = "DEBIT", amount = 100.0, sourceType = "UPI", timestamp = day5)
        )

        // Strict Rs 0 cap -> streak = 0
        val strict = StreakCalculator.calculateStreak(txs, now, dailyLimitPaise = 0L)
        assertEquals(0, strict.currentStreak)

        // Rs 100/day cap -> Day 4 (95) and Day 5 (100) both qualify -> streak = 2
        val under100 = StreakCalculator.calculateStreak(txs, now, dailyLimitPaise = MoneyMath.toPaise(100.0))
        assertEquals(2, under100.currentStreak)
        assertEquals(100.0, under100.dailyLimitAmount, 0.0)
    }

    @Test
    fun `GoalWalletSyncHelper deducts from linked wallet on deposit and refunds on withdrawal`() {
        val depositTx = GoalWalletSyncHelper.buildSyncTransaction(
            goalId = 7L,
            goalTitle = "Goa Trip",
            linkedWalletId = "BANK:2",
            amount = 2500.0,
            isDeposit = true,
            timestamp = 1_000L
        )
        assertNotNull(depositTx)
        assertEquals("ONLINE", depositTx!!.wallet)
        assertEquals("GOAL:7", depositTx.transferToWallet)
        assertEquals(2L, depositTx.accountId)
        assertTrue(depositTx.isTransfer) // Excluded from monthly spending charts

        val withdrawTx = GoalWalletSyncHelper.buildSyncTransaction(
            goalId = 7L,
            goalTitle = "Goa Trip",
            linkedWalletId = "BANK:2",
            amount = 500.0,
            isDeposit = false,
            timestamp = 2_000L
        )
        assertNotNull(withdrawTx)
        assertEquals("GOAL:7", withdrawTx!!.wallet)
        assertEquals("ONLINE", withdrawTx.transferToWallet)
        assertEquals(2L, withdrawTx.transferToAccountId)

        // Unlinked goal produces null
        assertNull(GoalWalletSyncHelper.buildSyncTransaction(7L, "Goa", null, 500.0, true))

        // Verify WalletBalanceCalculator deducts 2500 and refunds 500 -> net -2000 on Bank Account 2
        val rows = listOf(
            WalletTxnRow(1, depositTx.type, depositTx.amount, depositTx.wallet, depositTx.transferToWallet, depositTx.timestamp, false, depositTx.accountId, depositTx.transferToAccountId),
            WalletTxnRow(2, withdrawTx.type, withdrawTx.amount, withdrawTx.wallet, withdrawTx.transferToWallet, withdrawTx.timestamp, false, withdrawTx.accountId, withdrawTx.transferToAccountId)
        )
        val bankBal = WalletBalanceCalculator.bankAccountBalance(
            accountId = 2L,
            openingAmount = 10_000.0,
            openingTimestamp = 0L,
            transactions = rows
        )
        assertEquals(8_000.0, bankBal, 0.0)
    }

    @Test
    fun `WalletBalanceCalculator computes independent balances across multiple bank accounts and inter-bank transfers`() {
        val rows = listOf(
            // Bank 1 (HDFC): -500 debit, -1000 transfer to Bank 2
            WalletTxnRow(1, "DEBIT", 500.0, "ONLINE", null, 100L, false, accountId = 1L),
            WalletTxnRow(2, "DEBIT", 1000.0, "ONLINE", "ONLINE", 200L, false, accountId = 1L, transferToAccountId = 2L),
            // Bank 2 (SBI): +3000 salary credit + 1000 transfer from Bank 1
            WalletTxnRow(3, "CREDIT", 3000.0, "ONLINE", null, 300L, false, accountId = 2L)
        )
        assertEquals(8_500.0, WalletBalanceCalculator.bankAccountBalance(1L, 10_000.0, 0L, rows), 0.0)
        assertEquals(9_000.0, WalletBalanceCalculator.bankAccountBalance(2L, 5_000.0, 0L, rows), 0.0)
    }

    @Test
    fun `MIGRATION_14_15 creates bank_accounts table and adds account_id and linked_wallet_id columns`() {
        val migration = KanriDatabase.MIGRATION_14_15
        assertEquals(14, migration.startVersion)
        assertEquals(15, migration.endVersion)

        val sqls = mutableListOf<String>()
        val fakeDb = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                sqls.add(args[0] as String)
            }
            null
        } as SupportSQLiteDatabase

        migration.migrate(fakeDb)

        assertTrue(sqls.any { it.contains("CREATE TABLE IF NOT EXISTS bank_accounts") })
        assertTrue(sqls.any { it.contains("ALTER TABLE transactions ADD COLUMN account_id INTEGER DEFAULT NULL") })
        assertTrue(sqls.any { it.contains("ALTER TABLE transactions ADD COLUMN transfer_to_account_id INTEGER DEFAULT NULL") })
        assertTrue(sqls.any { it.contains("ALTER TABLE savings_goals ADD COLUMN linked_wallet_id TEXT DEFAULT NULL") })
    }

    @Test
    fun `BankLogoResolver maps major Indian banks and UPI apps to dedicated drawables`() {
        assertEquals(R.drawable.ic_bank_sbi, com.omkarnub.kanri.ui.common.BankLogoResolver.resolveDrawableRes("State Bank of India"))
        assertEquals(R.drawable.ic_bank_hdfc, com.omkarnub.kanri.ui.common.BankLogoResolver.resolveDrawableRes("HDFC Bank"))
        assertEquals(R.drawable.ic_bank_icici, com.omkarnub.kanri.ui.common.BankLogoResolver.resolveDrawableRes("ICICI Bank"))
        assertEquals(R.drawable.ic_bank_axis, com.omkarnub.kanri.ui.common.BankLogoResolver.resolveDrawableRes("Axis Bank"))
        assertEquals(R.drawable.ic_bank_kotak, com.omkarnub.kanri.ui.common.BankLogoResolver.resolveDrawableRes("Kotak Mahindra Bank"))
        assertEquals(R.drawable.ic_bank_bob, com.omkarnub.kanri.ui.common.BankLogoResolver.resolveDrawableRes("Bank of Baroda"))
        assertEquals(R.drawable.ic_bank_pnb, com.omkarnub.kanri.ui.common.BankLogoResolver.resolveDrawableRes("Punjab National Bank"))
        assertEquals(R.drawable.ic_bank_paytm, com.omkarnub.kanri.ui.common.BankLogoResolver.resolveDrawableRes("Paytm"))
        assertEquals(R.drawable.ic_bank_phonepe, com.omkarnub.kanri.ui.common.BankLogoResolver.resolveDrawableRes("PhonePe"))
        assertEquals(R.drawable.ic_bank_gpay, com.omkarnub.kanri.ui.common.BankLogoResolver.resolveDrawableRes("Google Pay"))
        assertEquals(R.drawable.ic_bank_default, com.omkarnub.kanri.ui.common.BankLogoResolver.resolveDrawableRes("Unknown Local Co-op"))
    }

    @Test
    fun `bank balance correction reconciles opening baseline without altering history and handles negative balances`() {
        // Bank opened at 5000, spent 1200 -> current = 3800. User corrects actual balance to 4050 -> new opening = 5250.
        val rows = listOf(
            WalletTxnRow(1, "DEBIT", 1200.0, "ONLINE", null, 100L, false, accountId = 1L)
        )
        val current = WalletBalanceCalculator.bankAccountBalance(1L, 5000.0, 0L, rows)
        assertEquals(3800.0, current, 0.0)

        val newOpening = WalletBalanceCalculator.correctionToOpening(
            desiredBalance = 4050.0,
            currentBalance = current,
            currentOpeningAmount = 5000.0
        )
        assertEquals(5250.0, newOpening, 0.0)
        assertEquals(4050.0, WalletBalanceCalculator.bankAccountBalance(1L, newOpening, 0L, rows), 0.0)

        // Negative overdraft correction: current 4050 -> desired -250.50
        val overdraftOpening = WalletBalanceCalculator.correctionToOpening(-250.50, 4050.0, newOpening)
        assertEquals(-250.50, WalletBalanceCalculator.bankAccountBalance(1L, overdraftOpening, 0L, rows), 0.0)
    }

    @Test
    fun `SMS auto-created bank account with post-transaction Avl Bal (+1ms) does not double-subtract initial debit`() {
        // SMS debit of 500 at t=1000 with post-tx Avl Bal = 10000 -> openingTimestamp = 1001, openingBalance = 10000
        val rows = listOf(
            WalletTxnRow(1, "DEBIT", 500.0, "ONLINE", null, 1000L, false, accountId = 1L),
            WalletTxnRow(2, "DEBIT", 250.50, "ONLINE", null, 2000L, false, accountId = 1L)
        )
        // Only tx at t=2000 applies -> 10000 - 250.50 = 9749.50
        val bal = WalletBalanceCalculator.bankAccountBalance(1L, 10_000.0, 1001L, rows)
        assertEquals(9749.50, bal, 0.0)
    }
}
