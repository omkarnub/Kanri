package com.omkarnub.kanri.ui.lending

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.omkarnub.kanri.data.db.KanriDatabase
import com.omkarnub.kanri.data.db.LendingEntity
import com.omkarnub.kanri.data.lending.LendingTransactionSyncHelper
import kotlinx.coroutines.launch

class LendingViewModel(application: Application) : AndroidViewModel(application) {

    private val db = KanriDatabase.getDatabase(application)
    private val lendingDao = db.lendingDao()

    fun addSplitAsLender(
        friendNames: List<String>,
        perPersonShare: Double,
        eventDescription: String,
        dueDate: Long? = null
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val notePrefix = if (eventDescription.isNotBlank()) "Split: ${eventDescription.trim()}" else "Split Bill"
            friendNames.forEachIndexed { index, name ->
                val trimmedName = name.trim().ifBlank { "Friend ${index + 1}" }
                val record = LendingEntity(
                    personName = trimmedName,
                    amount = perPersonShare,
                    type = "LENT",
                    date = now,
                    dueDate = dueDate,
                    isSettled = false,
                    notes = "$notePrefix (1 share)"
                )
                val recordId = lendingDao.insert(record)
                LendingTransactionSyncHelper.syncLendingRecord(recordId, db, getApplication())
            }
        }
    }

    fun addSplitAsBorrower(
        payerName: String,
        userShare: Double,
        eventDescription: String,
        dueDate: Long? = null
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val trimmedPayer = payerName.trim().ifBlank { "Friend" }
            val notePrefix = if (eventDescription.isNotBlank()) "Split: ${eventDescription.trim()}" else "Split Bill"
            val record = LendingEntity(
                personName = trimmedPayer,
                amount = userShare,
                type = "BORROWED",
                date = now,
                dueDate = dueDate,
                isSettled = false,
                notes = "$notePrefix (My share)"
            )
            val recordId = lendingDao.insert(record)
            LendingTransactionSyncHelper.syncLendingRecord(recordId, db, getApplication())
        }
    }
}
