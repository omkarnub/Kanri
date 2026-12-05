package com.omkarnub.kanri.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@androidx.compose.runtime.Immutable
@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["wallet"], name = "index_transactions_wallet"),
        Index(value = ["timestamp"]),
        Index(value = ["category_id"]),
        Index(value = ["is_duplicate"]),
        Index(value = ["needs_review"]),
        Index(value = ["counterparty"]),
        Index(value = ["type", "timestamp"]),
        Index(value = ["ref_no"]),
        Index(value = ["transfer_to_wallet"]),
        Index(value = ["account_id"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "type")
    val type: String, // "DEBIT" or "CREDIT"

    @ColumnInfo(name = "amount")
    val amount: Double,

    @ColumnInfo(name = "source_type")
    val sourceType: String, // "UPI", "ATM", "CARD", "BANK_TRANSFER", "UNKNOWN", "WALLET_TRANSFER"

    @ColumnInfo(name = "counterparty")
    val counterparty: String? = null, // VPA, merchant, account, or ATM TID

    @ColumnInfo(name = "display_name")
    val displayName: String? = null,

    @ColumnInfo(name = "bank")
    val bank: String? = null,

    @ColumnInfo(name = "ref_no")
    val refNo: String? = null,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long, // Epoch milliseconds

    @ColumnInfo(name = "category_id")
    val categoryId: Long? = null,

    @ColumnInfo(name = "raw_sms")
    val rawSms: String = "",

    @ColumnInfo(name = "is_duplicate")
    val isDuplicate: Boolean = false,

    @ColumnInfo(name = "is_manual_entry")
    val isManualEntry: Boolean = false,

    @ColumnInfo(name = "needs_review", defaultValue = "0")
    val needsReview: Boolean = false,

    @ColumnInfo(name = "review_reason")
    val reviewReason: String? = null,

    @ColumnInfo(name = "notes")
    val notes: String? = null,

    @ColumnInfo(name = "wallet", defaultValue = "'ONLINE'")
    val wallet: String = "ONLINE",

    @ColumnInfo(name = "transfer_to_wallet")
    val transferToWallet: String? = null,

    @ColumnInfo(name = "account_id")
    val accountId: Long? = null,

    @ColumnInfo(name = "transfer_to_account_id")
    val transferToAccountId: Long? = null
) {
    val isTransfer: Boolean
        get() = transferToWallet != null
}
