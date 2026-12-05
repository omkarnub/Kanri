package com.omkarnub.kanri.data.wallet

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo

@Immutable
data class WalletTxnRow(
    val id: Long,
    val type: String,
    val amount: Double,
    val wallet: String,
    @ColumnInfo(name = "transfer_to_wallet")
    val transferToWallet: String?,
    val timestamp: Long,
    @ColumnInfo(name = "is_duplicate")
    val isDuplicate: Boolean,
    @ColumnInfo(name = "account_id")
    val accountId: Long? = null,
    @ColumnInfo(name = "transfer_to_account_id")
    val transferToAccountId: Long? = null
)

@Immutable
data class WalletBalances(
    val cash: Double = 0.0,
    val online: Double = 0.0,
    val total: Double = 0.0,
    val isConfigured: Boolean = false,
    val cashOpeningTimestamp: Long? = null,
    val onlineOpeningTimestamp: Long? = null,
    val cashTodayNet: Double = 0.0,
    val onlineTodayNet: Double = 0.0,
    val bankAccountSummaries: List<BankAccountBalanceSummary> = emptyList()
)

@Immutable
data class BankAccountBalanceSummary(
    val accountId: Long,
    val bankName: String,
    val accountMask: String,
    val displayLabel: String,
    val balance: Double,
    val isDefault: Boolean
)
