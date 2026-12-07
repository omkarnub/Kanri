package com.omkarnub.kanri.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.omkarnub.kanri.data.wallet.WalletTxnRow
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime ORDER BY timestamp DESC")
    fun getTransactionsBetween(startTime: Long, endTime: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE ref_no = :refNo LIMIT 1")
    suspend fun findByRefNo(refNo: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @androidx.room.Transaction
    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    fun observeTransactionWithCategory(id: Long): Flow<TransactionWithCategory?>

    @androidx.room.Transaction
    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionWithCategoryById(id: Long): TransactionWithCategory?

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions WHERE ref_no = :refNo")
    suspend fun deleteByRefNo(refNo: String)

    @Query("DELETE FROM transactions WHERE ref_no LIKE :pattern")
    suspend fun deleteByRefNoPattern(pattern: String)

    @Query("SELECT * FROM transactions WHERE ref_no LIKE :pattern")
    suspend fun getTransactionsByRefNoPattern(pattern: String): List<TransactionEntity>

    @Query("UPDATE transactions SET counterparty = :newName, display_name = :newName WHERE counterparty = :oldName COLLATE NOCASE AND source_type = 'LENDING'")
    suspend fun updateCounterpartyForLending(oldName: String, newName: String)

    @androidx.room.Transaction
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getTransactionsWithCategory(): Flow<List<TransactionWithCategory>>

    @androidx.room.Transaction
    @Query("SELECT * FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime ORDER BY timestamp DESC")
    suspend fun getTransactionsWithCategoryBetweenSync(startTime: Long, endTime: Long): List<TransactionWithCategory>

    @androidx.room.Transaction
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAllTransactionsWithCategorySync(): List<TransactionWithCategory>

    @Query("SELECT COUNT(*) FROM transactions WHERE (needs_review = 1 OR category_id IS NULL) AND transfer_to_wallet IS NULL AND is_duplicate = 0")
    fun observeReviewCount(): Flow<Int>

    @Query("SELECT * FROM transactions WHERE (needs_review = 1 OR category_id IS NULL) AND transfer_to_wallet IS NULL AND is_duplicate = 0 ORDER BY timestamp DESC")
    fun observeReviewQueue(): Flow<List<TransactionEntity>>

    @Query("UPDATE transactions SET needs_review = 0, review_reason = NULL WHERE id = :transactionId")
    suspend fun clearReviewFlag(transactionId: Long)

    @Query("UPDATE transactions SET needs_review = 0, review_reason = NULL WHERE id IN (:transactionIds)")
    suspend fun clearReviewFlags(transactionIds: List<Long>)

    @Query("UPDATE transactions SET needs_review = 0, review_reason = NULL")
    suspend fun clearAllReviewFlags()

    @Query("UPDATE transactions SET category_id = :categoryId, needs_review = 0, review_reason = NULL WHERE id = :transactionId")
    suspend fun updateCategoryId(transactionId: Long, categoryId: Long)

    @Query("UPDATE transactions SET category_id = :categoryId, notes = :notes, needs_review = 0, review_reason = NULL WHERE id = :transactionId")
    suspend fun updateCategoryAndNotes(transactionId: Long, categoryId: Long, notes: String?)

    @Query("UPDATE transactions SET notes = :notes WHERE id = :transactionId")
    suspend fun updateNotes(transactionId: Long, notes: String?)

    @Query("UPDATE transactions SET category_id = :categoryId, needs_review = 0, review_reason = NULL WHERE counterparty = :counterparty")
    suspend fun updateCategoryForCounterparty(counterparty: String, categoryId: Long)

    @Query("UPDATE transactions SET category_id = :categoryId, needs_review = 0, review_reason = NULL WHERE counterparty LIKE '%' || :keyword || '%' OR display_name LIKE '%' || :keyword || '%'")
    suspend fun applyCategoryToMatchingTransactions(keyword: String, categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE counterparty LIKE '%' || :keyword || '%' OR display_name LIKE '%' || :keyword || '%'")
    suspend fun countTransactionsMatchingKeyword(keyword: String): Int

    @Query("UPDATE transactions SET category_id = :fallbackCategoryId WHERE category_id = :deletedCategoryId")
    suspend fun reassignTransactionsCategory(deletedCategoryId: Long, fallbackCategoryId: Long?)

    @Query("SELECT * FROM transactions WHERE type = :type AND ABS(amount - :amount) < 0.01 AND timestamp >= :minTimestamp AND timestamp <= :maxTimestamp LIMIT 1")
    suspend fun findRecentMatching(type: String, amount: Double, minTimestamp: Long, maxTimestamp: Long): TransactionEntity?

    @Query("UPDATE transactions SET counterparty = :counterparty, display_name = :displayName WHERE id = :id AND (counterparty IS NULL OR TRIM(counterparty) = '' OR LOWER(TRIM(counterparty)) IN ('upi', 'upi payment', 'bank transfer', 'expense', 'income', 'unknown', 'payment', 'upi credit'))")
    suspend fun enrichCounterpartyIfEmpty(id: Long, counterparty: String, displayName: String)

    @Query("UPDATE transactions SET ref_no = :refNo WHERE id = :id AND (ref_no IS NULL OR ref_no = '')")
    suspend fun enrichRefNoIfEmpty(id: Long, refNo: String)

    @Query("UPDATE transactions SET bank = :bank WHERE id = :id AND (bank IS NULL OR TRIM(bank) = '' OR LOWER(TRIM(bank)) IN ('google pay', 'paytm', 'phonepe', 'fampay', 'bhim upi', 'amazon pay', 'payment'))")
    suspend fun enrichBankIfGeneric(id: Long, bank: String)

    @Query("UPDATE transactions SET raw_sms = :rawSms WHERE id = :id AND (raw_sms IS NULL OR (raw_sms NOT LIKE '%debited%' AND raw_sms NOT LIKE '%credited%' AND raw_sms NOT LIKE '%A/c%' AND raw_sms NOT LIKE '%withdrawn%' AND raw_sms NOT LIKE '%spent%'))")
    suspend fun enrichRawSmsIfFromNotification(id: Long, rawSms: String)

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun getCount(): Int

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAllTransactionsSync(): List<TransactionEntity>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentTransactionsSync(limit: Int = 3): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    // -------------------------------------------------------------------------
    // Wallet & Balance Queries
    // -------------------------------------------------------------------------

    @Query("SELECT id, type, amount, wallet, transfer_to_wallet, timestamp, is_duplicate, account_id, transfer_to_account_id FROM transactions WHERE is_duplicate = 0 AND (needs_review = 0 OR is_manual_entry = 1) ORDER BY timestamp ASC, id ASC")
    fun observeWalletTransactions(): Flow<List<WalletTxnRow>>

    @Query("SELECT id, type, amount, wallet, transfer_to_wallet, timestamp, is_duplicate, account_id, transfer_to_account_id FROM transactions WHERE is_duplicate = 0 AND (needs_review = 0 OR is_manual_entry = 1) ORDER BY timestamp ASC, id ASC")
    suspend fun getWalletTransactionsSync(): List<WalletTxnRow>

    @Query("UPDATE transactions SET transfer_to_wallet = :targetTransferWallet WHERE source_type = 'ATM' AND type = 'DEBIT'")
    suspend fun rewriteAtmTransfers(targetTransferWallet: String?): Int

    @Query("UPDATE transactions SET wallet = :wallet, transfer_to_wallet = :transferToWallet, category_id = NULL, needs_review = 0, review_reason = NULL WHERE id = :id")
    suspend fun convertTransactionToTransfer(id: Long, wallet: String, transferToWallet: String): Int

    @Query("UPDATE transactions SET wallet = :wallet WHERE id = :id")
    suspend fun updateWallet(id: Long, wallet: String)

    @Query("UPDATE transactions SET wallet = :wallet, transfer_to_wallet = :transferToWallet WHERE id = :id")
    suspend fun updateWalletAndTransfer(id: Long, wallet: String, transferToWallet: String?)

    @Query("UPDATE transactions SET wallet = :wallet, account_id = :accountId, bank = :bank WHERE id = :id")
    suspend fun updateAccountAndWallet(id: Long, wallet: String, accountId: Long?, bank: String?)

    @Query("UPDATE transactions SET account_id = :accountId WHERE id = :id AND account_id IS NULL")
    suspend fun enrichAccountIdIfEmpty(id: Long, accountId: Long)

    @Query("UPDATE transactions SET account_id = :accountId WHERE account_id IS NULL AND wallet = 'ONLINE' AND LOWER(TRIM(bank)) = LOWER(TRIM(:bankName))")
    suspend fun relinkUnassignedBankTransactions(bankName: String, accountId: Long)

    // -------------------------------------------------------------------------
    // Additive Insights Queries (Excluding Transfers)
    // -------------------------------------------------------------------------

    @Query("SELECT * FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime AND is_duplicate = 0 AND transfer_to_wallet IS NULL ORDER BY timestamp DESC")
    suspend fun getTransactionsBetweenSync(startTime: Long, endTime: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE type = :type AND timestamp >= :startTime AND timestamp <= :endTime AND is_duplicate = 0 AND transfer_to_wallet IS NULL ORDER BY timestamp DESC")
    suspend fun getTransactionsByTypeBetweenSync(type: String, startTime: Long, endTime: Long): List<TransactionEntity>

    @androidx.room.Transaction
    @Query("SELECT * FROM transactions WHERE counterparty = :counterparty AND is_duplicate = 0 AND transfer_to_wallet IS NULL ORDER BY timestamp DESC")
    suspend fun getTransactionsWithCategoryByCounterpartySync(counterparty: String): List<TransactionWithCategory>

    @androidx.room.Transaction
    @Query("SELECT * FROM transactions WHERE counterparty = :counterparty AND timestamp >= :startTime AND timestamp <= :endTime AND is_duplicate = 0 AND transfer_to_wallet IS NULL ORDER BY timestamp DESC")
    suspend fun getTransactionsWithCategoryByCounterpartyBetweenSync(counterparty: String, startTime: Long, endTime: Long): List<TransactionWithCategory>

    @Query("""
        SELECT strftime('%Y-%m-%d', timestamp / 1000, 'unixepoch', 'localtime') AS dayString,
               SUM(amount) AS totalAmount,
               COUNT(*) AS txCount
        FROM transactions
        WHERE type = :type AND timestamp >= :startTime AND timestamp <= :endTime AND is_duplicate = 0 AND transfer_to_wallet IS NULL
        GROUP BY dayString
        ORDER BY dayString ASC
    """)
    suspend fun getDailySpendAggregates(type: String, startTime: Long, endTime: Long): List<DailySpendAggregate>

    @Query("""
        SELECT counterparty AS counterparty,
               display_name AS displayName,
               SUM(amount) AS totalAmount,
               COUNT(*) AS txCount
        FROM transactions
        WHERE type = :type AND timestamp >= :startTime AND timestamp <= :endTime AND is_duplicate = 0 AND transfer_to_wallet IS NULL
              AND counterparty IS NOT NULL AND TRIM(counterparty) != '' AND source_type != 'ATM'
        GROUP BY LOWER(TRIM(counterparty))
        ORDER BY totalAmount DESC
        LIMIT :limit
    """)
    suspend fun getTopPayeeAggregates(type: String, startTime: Long, endTime: Long, limit: Int = 15): List<PayeeSpendAggregate>

    @Query("""
        SELECT source_type AS sourceType,
               SUM(amount) AS totalAmount,
               COUNT(*) AS txCount
        FROM transactions
        WHERE type = :type AND timestamp >= :startTime AND timestamp <= :endTime AND is_duplicate = 0 AND transfer_to_wallet IS NULL
        GROUP BY source_type
        ORDER BY totalAmount DESC
    """)
    suspend fun getSourceTypeAggregates(type: String, startTime: Long, endTime: Long): List<SourceTypeAggregate>

    @Query("""
        SELECT category_id AS categoryId,
               SUM(amount) AS totalAmount,
               COUNT(*) AS txCount
        FROM transactions
        WHERE type = :type AND timestamp >= :startTime AND timestamp <= :endTime AND is_duplicate = 0 AND transfer_to_wallet IS NULL
        GROUP BY category_id
        ORDER BY totalAmount DESC
    """)
    suspend fun getCategorySpendAggregates(type: String, startTime: Long, endTime: Long): List<CategorySpendAggregate>

    @androidx.room.Transaction
    @Query("""
        SELECT * FROM transactions
        WHERE type = :type AND timestamp >= :startTime AND timestamp <= :endTime AND is_duplicate = 0 AND transfer_to_wallet IS NULL
        ORDER BY amount DESC
        LIMIT :limit
    """)
    suspend fun getBiggestTransactionsWithCategory(type: String, startTime: Long, endTime: Long, limit: Int = 5): List<TransactionWithCategory>

    @Query("""
        SELECT * FROM transactions
        WHERE type = 'DEBIT' AND is_duplicate = 0 AND transfer_to_wallet IS NULL
        ORDER BY amount DESC
        LIMIT 1
    """)
    suspend fun getBiggestSingleExpenseSync(): TransactionEntity?
}

data class PayeeSpendAggregate(
    val counterparty: String?,
    val displayName: String?,
    val totalAmount: Double,
    val txCount: Int
)

data class SourceTypeAggregate(
    val sourceType: String,
    val totalAmount: Double,
    val txCount: Int
)

data class CategorySpendAggregate(
    val categoryId: Long?,
    val totalAmount: Double,
    val txCount: Int
)

data class DailySpendAggregate(
    val dayString: String,
    val totalAmount: Double,
    val txCount: Int
)
