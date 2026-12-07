package com.omkarnub.kanri.data.wallet

import androidx.sqlite.db.SupportSQLiteDatabase
import com.omkarnub.kanri.data.db.BankAccountDao
import com.omkarnub.kanri.data.db.BankAccountEntity
import com.omkarnub.kanri.data.db.CategorySpendAggregate
import com.omkarnub.kanri.data.db.DailySpendAggregate
import com.omkarnub.kanri.data.db.KanriDatabase
import com.omkarnub.kanri.data.db.PayeeSpendAggregate
import com.omkarnub.kanri.data.db.SourceTypeAggregate
import com.omkarnub.kanri.data.db.TransactionDao
import com.omkarnub.kanri.data.db.TransactionEntity
import com.omkarnub.kanri.data.db.TransactionWithCategory
import com.omkarnub.kanri.data.wallet.WalletTxnRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class BankAccountResolverTest {

    private class FakeBankAccountDao : BankAccountDao {
        val accounts = mutableListOf<BankAccountEntity>()
        private var nextId = 1L

        override suspend fun insert(account: BankAccountEntity): Long {
            val exists = accounts.any {
                it.bankName.equals(account.bankName, ignoreCase = true) && it.accountMask == account.accountMask
            }
            if (exists) return -1L
            val id = if (account.id == 0L) nextId++ else account.id
            accounts.add(account.copy(id = id))
            return id
        }

        override suspend fun insertAll(accounts: List<BankAccountEntity>) {
            accounts.forEach { insert(it) }
        }

        override suspend fun update(account: BankAccountEntity) {
            val idx = accounts.indexOfFirst { it.id == account.id }
            if (idx != -1) accounts[idx] = account
        }

        override suspend fun delete(account: BankAccountEntity) {
            accounts.removeAll { it.id == account.id }
        }

        override fun observeConfirmedAccounts(): Flow<List<BankAccountEntity>> =
            flowOf(accounts.filter { it.isConfirmed && !it.isArchived && !it.isIgnored })

        override fun observePendingAccounts(): Flow<List<BankAccountEntity>> =
            flowOf(accounts.filter { !it.isConfirmed && !it.isArchived && !it.isIgnored })

        override suspend fun getConfirmedAccountsSync(): List<BankAccountEntity> =
            accounts.filter { it.isConfirmed && !it.isArchived && !it.isIgnored }

        override suspend fun getAllAccountsSync(): List<BankAccountEntity> = accounts.toList()

        override suspend fun getConfirmedCount(): Int =
            accounts.count { it.isConfirmed && !it.isArchived && !it.isIgnored }

        override suspend fun findByBankAndMask(bankName: String, accountMask: String): BankAccountEntity? =
            accounts.firstOrNull {
                it.bankName.trim().equals(bankName.trim(), ignoreCase = true) &&
                    it.accountMask.trim() == accountMask.trim()
            }

        override suspend fun findAllByBankName(bankName: String): List<BankAccountEntity> =
            accounts.filter { it.bankName.trim().equals(bankName.trim(), ignoreCase = true) }

        override suspend fun getById(id: Long): BankAccountEntity? = accounts.firstOrNull { it.id == id }

        override suspend fun confirmAccount(id: Long) {
            val idx = accounts.indexOfFirst { it.id == id }
            if (idx != -1) accounts[idx] = accounts[idx].copy(isConfirmed = true, isIgnored = false)
        }

        override suspend fun updateOpeningBalance(id: Long, openingBalance: Double) {
            val idx = accounts.indexOfFirst { it.id == id }
            if (idx != -1) accounts[idx] = accounts[idx].copy(openingBalance = openingBalance)
        }

        override suspend fun archiveAccount(id: Long) {
            val idx = accounts.indexOfFirst { it.id == id }
            if (idx != -1) accounts[idx] = accounts[idx].copy(isArchived = true)
        }

        override suspend fun ignoreAccount(id: Long) {
            val idx = accounts.indexOfFirst { it.id == id }
            if (idx != -1) accounts[idx] = accounts[idx].copy(isIgnored = true)
        }

        override suspend fun deleteById(id: Long) {
            accounts.removeAll { it.id == id }
        }

        override suspend fun clearDefaultFlags() {
            accounts.replaceAll { it.copy(isDefault = false) }
        }

        override suspend fun setDefaultAccount(id: Long) {
            val idx = accounts.indexOfFirst { it.id == id }
            if (idx != -1) accounts[idx] = accounts[idx].copy(isDefault = true)
        }

        override suspend fun updateAccountDetails(id: Long, nickname: String?, accountMask: String) {
            val idx = accounts.indexOfFirst { it.id == id }
            if (idx != -1) accounts[idx] = accounts[idx].copy(nickname = nickname, accountMask = accountMask)
        }

        override suspend fun updateAccountMask(id: Long, accountMask: String) {
            val idx = accounts.indexOfFirst { it.id == id }
            if (idx != -1) accounts[idx] = accounts[idx].copy(accountMask = accountMask)
        }

        override suspend fun updateAliasMasks(id: Long, aliasMasks: String) {
            val idx = accounts.indexOfFirst { it.id == id }
            if (idx != -1) accounts[idx] = accounts[idx].copy(aliasMasks = aliasMasks)
        }

        override suspend fun deleteAll() {
            accounts.clear()
        }
    }

    @Test
    fun `manual bob normalizes and adopts first SMS mask without duplicating`() = runBlocking {
        val dao = FakeBankAccountDao()
        val normalized = BankNameNormalizer.normalizeWithNickname("bob")
        assertEquals("Bank of Baroda", normalized.canonicalBankName)
        assertEquals("bob", normalized.suggestedNickname)

        val bobId = dao.insert(
            BankAccountEntity(
                bankName = normalized.canonicalBankName,
                accountMask = "",
                nickname = normalized.suggestedNickname,
                isDefault = true,
                isConfirmed = true
            )
        )

        // 1. First BOB SMS with 4-digit mask adopts into existing manual BOB account
        val res1 = BankAccountResolver.resolve(dao, "Bank of Baroda", "••4567")
        assertTrue(res1 is AccountResolution.Matched && res1.accountId == bobId)
        assertEquals(1, dao.accounts.size)
        assertEquals("••4567", dao.getById(bobId)?.accountMask)

        // 2. Second BOB SMS with 3-digit mask matches suffix without duplicating
        val res2 = BankAccountResolver.resolve(dao, "BOB", "••567")
        assertTrue(res2 is AccountResolution.Matched && res2.accountId == bobId)
        assertEquals(1, dao.accounts.size)

        // 3. Third BOB SMS without account mask matches cleanly without duplicating
        val res3 = BankAccountResolver.resolve(dao, "Bank of Baroda", null)
        assertTrue(res3 is AccountResolution.Matched && res3.accountId == bobId)
        assertEquals(1, dao.accounts.size)

        // 4. Fourth BOB Debit Card swipe learns card mask as alias without duplicating
        val res4 = BankAccountResolver.resolve(dao, "Bank of Baroda", rawAccountMask = null, rawCardMask = "••9876")
        assertTrue(res4 is AccountResolution.Matched && res4.accountId == bobId)
        assertEquals(1, dao.accounts.size)
        assertTrue(dao.getById(bobId)!!.aliasMaskList().contains("••9876"))
    }

    @Test
    fun `genuinely different bank or second account triggers pending discovery and respects dismiss`() = runBlocking {
        val dao = FakeBankAccountDao()
        // First account auto-confirms
        val first = BankAccountResolver.resolve(dao, "Bank of Baroda", "••4567")
        assertTrue(first is AccountResolution.AutoCreatedFirst)

        // Second genuinely different BOB account triggers pending discovery
        val second = BankAccountResolver.resolve(dao, "Bank of Baroda", "••8899")
        assertTrue(second is AccountResolution.PendingDiscovery)
        val pendingId = (second as AccountResolution.PendingDiscovery).pendingAccount.id

        // Dismissing marks ignored and prevents future discovery spam
        dao.ignoreAccount(pendingId)
        val repeat = BankAccountResolver.resolve(dao, "Bank of Baroda", "••8899")
        assertTrue(repeat is AccountResolution.IgnoredOrUnmatched)
    }

    private class FakeTransactionDao : TransactionDao {
        val transactions = mutableListOf<TransactionEntity>()
        override suspend fun insert(transaction: TransactionEntity): Long = 1L
        override fun getAllTransactions(): Flow<List<TransactionEntity>> = emptyFlow()
        override fun getTransactionsBetween(startTime: Long, endTime: Long): Flow<List<TransactionEntity>> = emptyFlow()
        override suspend fun findByRefNo(refNo: String): TransactionEntity? = null
        override suspend fun getTransactionById(id: Long): TransactionEntity? = null
        override fun observeTransactionWithCategory(id: Long): Flow<TransactionWithCategory?> = emptyFlow()
        override suspend fun getTransactionWithCategoryById(id: Long): TransactionWithCategory? = null
        override suspend fun deleteById(id: Long) {}
        override suspend fun deleteByRefNo(refNo: String) {}
        override suspend fun deleteByRefNoPattern(pattern: String) {}
        override suspend fun getTransactionsByRefNoPattern(pattern: String): List<TransactionEntity> = emptyList()
        override suspend fun updateCounterpartyForLending(oldName: String, newName: String) {}
        override fun getTransactionsWithCategory(): Flow<List<TransactionWithCategory>> = emptyFlow()
        override suspend fun getTransactionsWithCategoryBetweenSync(startTime: Long, endTime: Long): List<TransactionWithCategory> = emptyList()
        override suspend fun getAllTransactionsWithCategorySync(): List<TransactionWithCategory> = emptyList()
        override fun observeReviewCount(): Flow<Int> = emptyFlow()
        override fun observeReviewQueue(): Flow<List<TransactionEntity>> = emptyFlow()
        override suspend fun clearReviewFlag(transactionId: Long) {}
        override suspend fun clearReviewFlags(transactionIds: List<Long>) {}
        override suspend fun clearAllReviewFlags() {}
        override suspend fun updateCategoryId(transactionId: Long, categoryId: Long) {}
        override suspend fun updateCategoryAndNotes(transactionId: Long, categoryId: Long, notes: String?) {}
        override suspend fun updateNotes(transactionId: Long, notes: String?) {}
        override suspend fun updateCategoryForCounterparty(counterparty: String, categoryId: Long) {}
        override suspend fun applyCategoryToMatchingTransactions(keyword: String, categoryId: Long): Int = 0
        override suspend fun countTransactionsMatchingKeyword(keyword: String): Int = 0
        override suspend fun reassignTransactionsCategory(deletedCategoryId: Long, fallbackCategoryId: Long?) {}
        override suspend fun findRecentMatching(type: String, amount: Double, minTimestamp: Long, maxTimestamp: Long): TransactionEntity? = null
        override suspend fun enrichCounterpartyIfEmpty(id: Long, counterparty: String, displayName: String) {}
        override suspend fun enrichRefNoIfEmpty(id: Long, refNo: String) {}
        override suspend fun enrichBankIfGeneric(id: Long, bank: String) {}
        override suspend fun enrichRawSmsIfFromNotification(id: Long, rawSms: String) {}
        override suspend fun getCount(): Int = transactions.size
        override suspend fun getAllTransactionsSync(): List<TransactionEntity> = transactions
        override suspend fun getRecentTransactionsSync(limit: Int): List<TransactionEntity> = transactions.take(limit)
        override suspend fun insertAll(transactions: List<TransactionEntity>) {}
        override suspend fun deleteAllTransactions() { transactions.clear() }
        override suspend fun delete(transaction: TransactionEntity) {}
        override fun observeWalletTransactions(): Flow<List<WalletTxnRow>> = emptyFlow()
        override suspend fun getWalletTransactionsSync(): List<WalletTxnRow> = emptyList()
        override suspend fun rewriteAtmTransfers(targetTransferWallet: String?): Int = 0
        override suspend fun convertTransactionToTransfer(id: Long, wallet: String, transferToWallet: String): Int = 0
        override suspend fun updateWallet(id: Long, wallet: String) {}
        override suspend fun updateWalletAndTransfer(id: Long, wallet: String, transferToWallet: String?) {}
        override suspend fun updateAccountAndWallet(id: Long, wallet: String, accountId: Long?, bank: String?) {}
        override suspend fun enrichAccountIdIfEmpty(id: Long, accountId: Long) {}
        override suspend fun relinkUnassignedBankTransactions(bankName: String, accountId: Long) {
            transactions.forEachIndexed { idx, tx ->
                if (tx.accountId == null && tx.wallet == "ONLINE" && tx.bank.equals(bankName, ignoreCase = true)) {
                    transactions[idx] = tx.copy(accountId = accountId)
                }
            }
        }
        override suspend fun getTransactionsBetweenSync(startTime: Long, endTime: Long): List<TransactionEntity> = emptyList()
        override suspend fun getTransactionsByTypeBetweenSync(type: String, startTime: Long, endTime: Long): List<TransactionEntity> = emptyList()
        override suspend fun getTransactionsWithCategoryByCounterpartySync(counterparty: String): List<TransactionWithCategory> = emptyList()
        override suspend fun getTransactionsWithCategoryByCounterpartyBetweenSync(counterparty: String, startTime: Long, endTime: Long): List<TransactionWithCategory> = emptyList()
        override suspend fun getDailySpendAggregates(type: String, startTime: Long, endTime: Long): List<DailySpendAggregate> = emptyList()
        override suspend fun getTopPayeeAggregates(type: String, startTime: Long, endTime: Long, limit: Int): List<PayeeSpendAggregate> = emptyList()
        override suspend fun getSourceTypeAggregates(type: String, startTime: Long, endTime: Long): List<SourceTypeAggregate> = emptyList()
        override suspend fun getCategorySpendAggregates(type: String, startTime: Long, endTime: Long): List<CategorySpendAggregate> = emptyList()
        override suspend fun getBiggestTransactionsWithCategory(type: String, startTime: Long, endTime: Long, limit: Int): List<TransactionWithCategory> = emptyList()
        override suspend fun getBiggestSingleExpenseSync(): TransactionEntity? = null
    }

    @Test
    fun `addOrMergeManualAccount normalizes fampay, unarchives removed account, and merges pending`() = runBlocking {
        val dao = FakeBankAccountDao()
        val txDao = FakeTransactionDao()

        val fampayId = BankAccountResolver.addOrMergeManualAccount(dao, txDao, "fampay", "", 500.0)
        val famAcc = dao.getById(fampayId)!!
        assertEquals("FamPay", famAcc.bankName)
        assertNull(famAcc.nickname)
        assertTrue(famAcc.isDefault)

        // Archive and re-add must unarchive rather than colliding on unique index
        dao.archiveAccount(fampayId)
        val reAddedId = BankAccountResolver.addOrMergeManualAccount(dao, txDao, "fampay", "", 1200.0)
        assertEquals(fampayId, reAddedId)
        assertEquals(false, dao.getById(fampayId)!!.isArchived)
        assertEquals(1200.0, dao.getById(fampayId)!!.openingBalance, 0.001)

        // Pending discovery for FamPay ••9876 merged into existing FamPay account
        txDao.transactions.add(
            TransactionEntity(id = 10L, type = "DEBIT", amount = 99.0, sourceType = "CARD", bank = "FamPay", timestamp = 1700000000000L, wallet = "ONLINE", accountId = null)
        )
        val pendingRes = BankAccountResolver.resolve(dao, "FamPay", "••9876")
        assertTrue(pendingRes is AccountResolution.Matched) // blank mask adoption!
        assertEquals("••9876", dao.getById(fampayId)!!.accountMask)

        // Second mask ••5544 triggers PendingDiscovery, mergePendingIntoExisting stores alias + relinks + deletes pending
        val secondRes = BankAccountResolver.resolve(dao, "FamPay", "••5544")
        assertTrue(secondRes is AccountResolution.PendingDiscovery)
        val pending = (secondRes as AccountResolution.PendingDiscovery).pendingAccount
        BankAccountResolver.mergePendingIntoExisting(dao, txDao, pending, dao.getById(fampayId)!!)
        assertNull(dao.getById(pending.id))
        assertTrue(dao.getById(fampayId)!!.aliasMaskList().contains("••5544"))
        assertEquals(fampayId, txDao.transactions[0].accountId)
    }

    @Test
    fun `pure TPAP wrapper names without masks never auto-create accounts`() = runBlocking {
        val dao = FakeBankAccountDao()
        val res = BankAccountResolver.resolve(dao, "Google Pay", null)
        assertTrue(res is AccountResolution.IgnoredOrUnmatched)
        assertTrue(dao.accounts.isEmpty())
    }

    @Test
    fun `normalizer aligns canonical bank names with SMS patterns`() {
        assertEquals("Paytm", BankNameNormalizer.normalize("paytm"))
        assertEquals("Paytm Payments Bank", BankNameNormalizer.normalize("paytm bank"))
        assertEquals("IDFC First Bank", BankNameNormalizer.normalize("idfc"))
        assertEquals("Citi Bank", BankNameNormalizer.normalize("citibank"))
        assertEquals("Standard Chartered Bank", BankNameNormalizer.normalize("sc"))
    }

    @Test
    fun `MIGRATION_15_16 adds alias_masks and is_ignored columns`() {
        val migration = KanriDatabase.MIGRATION_15_16
        assertEquals(15, migration.startVersion)
        assertEquals(16, migration.endVersion)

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
        assertTrue(sqls.any { it.contains("ALTER TABLE bank_accounts ADD COLUMN alias_masks TEXT NOT NULL DEFAULT ''") })
        assertTrue(sqls.any { it.contains("ALTER TABLE bank_accounts ADD COLUMN is_ignored INTEGER NOT NULL DEFAULT 0") })
    }
}
