package com.omkarnub.kanri.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BankAccountDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(account: BankAccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(accounts: List<BankAccountEntity>)

    @Update
    suspend fun update(account: BankAccountEntity)

    @Delete
    suspend fun delete(account: BankAccountEntity)

    @Query("SELECT * FROM bank_accounts WHERE is_confirmed = 1 AND is_archived = 0 AND is_ignored = 0 ORDER BY is_default DESC, id ASC")
    fun observeConfirmedAccounts(): Flow<List<BankAccountEntity>>

    @Query("SELECT * FROM bank_accounts WHERE is_confirmed = 0 AND is_archived = 0 AND is_ignored = 0 ORDER BY id DESC")
    fun observePendingAccounts(): Flow<List<BankAccountEntity>>

    @Query("SELECT * FROM bank_accounts WHERE is_confirmed = 1 AND is_archived = 0 AND is_ignored = 0 ORDER BY is_default DESC, id ASC")
    suspend fun getConfirmedAccountsSync(): List<BankAccountEntity>

    @Query("SELECT * FROM bank_accounts ORDER BY id ASC")
    suspend fun getAllAccountsSync(): List<BankAccountEntity>

    @Query("SELECT COUNT(*) FROM bank_accounts WHERE is_confirmed = 1 AND is_archived = 0 AND is_ignored = 0")
    suspend fun getConfirmedCount(): Int

    @Query("SELECT * FROM bank_accounts WHERE LOWER(TRIM(bank_name)) = LOWER(TRIM(:bankName)) AND TRIM(account_mask) = TRIM(:accountMask) LIMIT 1")
    suspend fun findByBankAndMask(bankName: String, accountMask: String): BankAccountEntity?

    @Query("SELECT * FROM bank_accounts WHERE LOWER(TRIM(bank_name)) = LOWER(TRIM(:bankName)) ORDER BY is_default DESC, id ASC")
    suspend fun findAllByBankName(bankName: String): List<BankAccountEntity>

    @Query("SELECT * FROM bank_accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BankAccountEntity?

    @Query("UPDATE bank_accounts SET is_confirmed = 1, is_ignored = 0 WHERE id = :id")
    suspend fun confirmAccount(id: Long)

    @Query("UPDATE bank_accounts SET opening_balance = :openingBalance WHERE id = :id")
    suspend fun updateOpeningBalance(id: Long, openingBalance: Double)

    @Query("UPDATE bank_accounts SET is_archived = 1 WHERE id = :id")
    suspend fun archiveAccount(id: Long)

    @Query("UPDATE bank_accounts SET is_ignored = 1 WHERE id = :id")
    suspend fun ignoreAccount(id: Long)

    @Query("DELETE FROM bank_accounts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE bank_accounts SET is_default = 0")
    suspend fun clearDefaultFlags()

    @Query("UPDATE bank_accounts SET is_default = 1 WHERE id = :id")
    suspend fun setDefaultAccount(id: Long)

    @Query("UPDATE bank_accounts SET nickname = :nickname, account_mask = :accountMask WHERE id = :id")
    suspend fun updateAccountDetails(id: Long, nickname: String?, accountMask: String)

    @Query("UPDATE bank_accounts SET account_mask = :accountMask WHERE id = :id")
    suspend fun updateAccountMask(id: Long, accountMask: String)

    @Query("UPDATE bank_accounts SET alias_masks = :aliasMasks WHERE id = :id")
    suspend fun updateAliasMasks(id: Long, aliasMasks: String)

    @Query("DELETE FROM bank_accounts")
    suspend fun deleteAll()
}
