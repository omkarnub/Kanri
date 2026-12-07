package com.omkarnub.kanri.data.db

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(
    tableName = "bank_accounts",
    indices = [
        Index(value = ["bank_name", "account_mask"], unique = true),
        Index(value = ["is_confirmed", "is_archived"])
    ]
)
data class BankAccountEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "bank_name")
    val bankName: String,

    @ColumnInfo(name = "account_mask")
    val accountMask: String = "",

    @ColumnInfo(name = "nickname")
    val nickname: String? = null,

    @ColumnInfo(name = "opening_balance", defaultValue = "0.0")
    val openingBalance: Double = 0.0,

    @ColumnInfo(name = "opening_timestamp")
    val openingTimestamp: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "is_default", defaultValue = "0")
    val isDefault: Boolean = false,

    @ColumnInfo(name = "color_hex", defaultValue = "'#3B82F6'")
    val colorHex: String = "#3B82F6",

    @ColumnInfo(name = "is_archived", defaultValue = "0")
    val isArchived: Boolean = false,

    @ColumnInfo(name = "is_confirmed", defaultValue = "1")
    val isConfirmed: Boolean = true,

    @ColumnInfo(name = "alias_masks", defaultValue = "''")
    val aliasMasks: String = "",

    @ColumnInfo(name = "is_ignored", defaultValue = "0")
    val isIgnored: Boolean = false
) {
    val displayLabel: String
        get() = nickname?.takeIf { it.isNotBlank() }
            ?: if (accountMask.isNotBlank()) "$bankName $accountMask" else bankName

    fun aliasMaskList(): List<String> =
        aliasMasks.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}
