package com.omkarnub.kanri.data.wallet

import com.omkarnub.kanri.data.db.BankAccountDao
import com.omkarnub.kanri.data.db.BankAccountEntity
import com.omkarnub.kanri.data.db.TransactionDao

sealed class AccountResolution {
    data class Matched(val accountId: Long) : AccountResolution()
    data class AutoCreatedFirst(val accountId: Long) : AccountResolution()
    data class PendingDiscovery(val pendingAccount: BankAccountEntity) : AccountResolution()
    object IgnoredOrUnmatched : AccountResolution()
}

/**
 * Ultra-smart 7-tier multi-bank account resolution engine.
 *
 * Eliminates duplicate accounts caused by:
 * - Manual short names ("bob") vs canonical SMS names ("Bank of Baroda")
 * - Multiple SMS templates from the same bank (4-digit mask, 3-digit mask, or no mask)
 * - Debit card swipe SMS carrying a card last-4 instead of the bank account last-4
 * - Payment app notifications (FamPay, GPay, etc.) with blank masks followed by bank SMS
 * - Repeated discovery popups for accounts the user already dismissed
 */
object BankAccountResolver {

    private val NON_DISCOVERABLE_TPAP_NAMES = setOf(
        "google pay",
        "phonepe",
        "paytm",
        "bhim upi",
        "amazon pay",
        "payment"
    )

    suspend fun resolve(
        bankAccountDao: BankAccountDao,
        rawBank: String?,
        rawAccountMask: String?,
        rawCardMask: String? = null,
        balance: Double? = null,
        timestamp: Long = System.currentTimeMillis()
    ): AccountResolution {
        val canonicalBank = BankNameNormalizer.normalize(rawBank)
        if (canonicalBank.isBlank()) return AccountResolution.IgnoredOrUnmatched

        val accMask = BankNameNormalizer.normalizeMask(rawAccountMask)
        val cardMask = BankNameNormalizer.normalizeMask(rawCardMask)
        val primaryIncomingMask = accMask.ifEmpty { cardMask }

        val allForBank = bankAccountDao.findAllByBankName(canonicalBank)
        val confirmed = allForBank.filter { it.isConfirmed && !it.isArchived && !it.isIgnored }
        val ignored = allForBank.filter { it.isIgnored }
        val pending = allForBank.filter { !it.isConfirmed && !it.isArchived && !it.isIgnored }

        // TIER 1: Exact match on primary accountMask or aliasMasks
        if (primaryIncomingMask.isNotEmpty()) {
            confirmed.firstOrNull { matchesMaskOrAlias(it, primaryIncomingMask) }?.let {
                return AccountResolution.Matched(it.id)
            }
            // If the user explicitly dismissed this mask earlier, stay silent
            if (ignored.any { matchesMaskOrAlias(it, primaryIncomingMask) }) {
                return AccountResolution.IgnoredOrUnmatched
            }
        }

        // TIER 2: Suffix / partial mask match (e.g. "••567" <-> "••4567")
        if (accMask.isNotEmpty()) {
            val accDigits = BankNameNormalizer.maskDigits(accMask)
            if (accDigits.length >= 3) {
                val suffixMatch = confirmed.firstOrNull { existing ->
                    val existingDigits = BankNameNormalizer.maskDigits(existing.accountMask)
                    existingDigits.length >= 3 &&
                        (existingDigits.endsWith(accDigits) || accDigits.endsWith(existingDigits))
                }
                if (suffixMatch != null) {
                    val existingDigits = BankNameNormalizer.maskDigits(suffixMatch.accountMask)
                    if (accDigits.length > existingDigits.length) {
                        // Safe upgrade from 3-digit mask to 4-digit mask if no unique collision
                        val collision = allForBank.any { it.id != suffixMatch.id && it.accountMask == accMask }
                        if (!collision) {
                            bankAccountDao.updateAccountMask(suffixMatch.id, accMask)
                        } else {
                            appendAliasIfMissing(bankAccountDao, suffixMatch, accMask)
                        }
                    } else if (accDigits.length < existingDigits.length) {
                        appendAliasIfMissing(bankAccountDao, suffixMatch, accMask)
                    }
                    return AccountResolution.Matched(suffixMatch.id)
                }
            }
        }

        // TIER 3: Blank-mask adoption (user manually added "BOB" / "FamPay" without digits, then SMS brings "••4567")
        if (accMask.isNotEmpty()) {
            val blankMaskConfirmed = confirmed.singleOrNull { it.accountMask.isBlank() }
            if (blankMaskConfirmed != null) {
                val collision = allForBank.any { it.id != blankMaskConfirmed.id && it.accountMask == accMask }
                if (!collision) {
                    bankAccountDao.updateAccountMask(blankMaskConfirmed.id, accMask)
                } else {
                    appendAliasIfMissing(bankAccountDao, blankMaskConfirmed, accMask)
                }
                return AccountResolution.Matched(blankMaskConfirmed.id)
            }
        }

        // TIER 4: Maskless SMS / payment app notification OR Debit Card swipe on an already-known bank
        if (accMask.isEmpty() && confirmed.isNotEmpty()) {
            val target = confirmed.firstOrNull { it.isDefault } ?: confirmed.first()
            // If this is a card swipe and the user has 1 confirmed account for this bank, auto-learn cardMask as an alias
            if (cardMask.isNotEmpty() && confirmed.size == 1) {
                appendAliasIfMissing(bankAccountDao, target, cardMask)
            }
            return AccountResolution.Matched(target.id)
        }

        // If user dismissed a blank-mask entry for this bank and another blank-mask message arrives, stay silent
        if (accMask.isEmpty() && ignored.any { it.accountMask.isBlank() }) {
            return AccountResolution.IgnoredOrUnmatched
        }

        // Pure UPI wrapper notifications (without an account or card mask) must never auto-create
        // or trigger pending discovery for bogus "Google Pay"/"PhonePe" bank accounts — wait for
        // the authoritative bank SMS to enrich accountId, unless user explicitly confirmed one.
        if (accMask.isEmpty() && cardMask.isEmpty() &&
            canonicalBank.lowercase() in NON_DISCOVERABLE_TPAP_NAMES &&
            confirmed.isEmpty()
        ) {
            return AccountResolution.IgnoredOrUnmatched
        }

        // TIER 5: Already sitting in Pending Discovery -> upgrade blank pending mask if needed, never re-notify
        if (pending.isNotEmpty()) {
            if (accMask.isEmpty()) {
                return AccountResolution.IgnoredOrUnmatched
            }
            val exactPending = pending.firstOrNull { matchesMaskOrAlias(it, accMask) }
            if (exactPending != null) {
                return AccountResolution.IgnoredOrUnmatched
            }
            val blankPending = pending.singleOrNull { it.accountMask.isBlank() }
            if (blankPending != null) {
                val collision = allForBank.any { it.id != blankPending.id && it.accountMask == accMask }
                if (!collision) {
                    bankAccountDao.updateAccountMask(blankPending.id, accMask)
                }
                return AccountResolution.IgnoredOrUnmatched
            }
        }

        // TIER 6: First bank account ever (0 confirmed accounts globally) -> Auto-confirm & set as default
        val totalConfirmed = bankAccountDao.getConfirmedCount()
        // SMS Avl Bal is already post-transaction; set openingTimestamp = timestamp + 1ms when balance is present so this tx isn't applied twice
        val openingTs = if (balance != null) timestamp + 1L else timestamp
        if (totalConfirmed == 0) {
            val autoAccount = BankAccountEntity(
                bankName = canonicalBank,
                accountMask = accMask,
                aliasMasks = if (accMask.isEmpty() && cardMask.isNotEmpty()) cardMask else "",
                openingBalance = balance ?: 0.0,
                openingTimestamp = openingTs,
                isDefault = true,
                isConfirmed = true
            )
            val newId = bankAccountDao.insert(autoAccount)
            return if (newId > 0L) {
                AccountResolution.AutoCreatedFirst(newId)
            } else {
                // Race condition fallback: re-query
                bankAccountDao.findByBankAndMask(canonicalBank, accMask)?.let {
                    AccountResolution.Matched(it.id)
                } ?: AccountResolution.IgnoredOrUnmatched
            }
        }

        // TIER 7: Truly new bank OR genuinely different 4-digit A/c mask -> Pending Discovery
        val pendingAccount = BankAccountEntity(
            bankName = canonicalBank,
            accountMask = accMask,
            aliasMasks = if (accMask.isEmpty() && cardMask.isNotEmpty()) cardMask else "",
            openingBalance = balance ?: 0.0,
            openingTimestamp = openingTs,
            isDefault = false,
            isConfirmed = false
        )
        val newId = bankAccountDao.insert(pendingAccount)
        return if (newId > 0L) {
            AccountResolution.PendingDiscovery(pendingAccount.copy(id = newId))
        } else {
            AccountResolution.IgnoredOrUnmatched
        }
    }

    /**
     * Smart manual account creation used by WalletSheet:
     * Normalizes bank name (e.g. "bob" -> "Bank of Baroda", nickname = "bob"),
     * adopts/confirms an existing pending/blank account if one matches, and avoids duplicates.
     */
    suspend fun addOrMergeManualAccount(
        bankAccountDao: BankAccountDao,
        transactionDao: TransactionDao,
        rawBankName: String,
        rawLast4Digits: String,
        openingBalance: Double
    ): Long {
        val normalized = BankNameNormalizer.normalizeWithNickname(rawBankName)
        val canonicalBank = normalized.canonicalBankName
        val mask = BankNameNormalizer.normalizeMask(rawLast4Digits)

        val existingForBank = bankAccountDao.findAllByBankName(canonicalBank)

        // Check if an exact or blank-mask pending/ignored/archived account already exists for this bank
        val reusable = existingForBank.firstOrNull { acc ->
            !acc.isArchived && (
                acc.accountMask == mask ||
                    (mask.isNotEmpty() && acc.accountMask.isBlank() && !acc.isConfirmed)
            )
        } ?: existingForBank.firstOrNull { acc ->
            acc.isArchived && acc.accountMask == mask
        }

        if (reusable != null) {
            val isFirst = bankAccountDao.getConfirmedCount() == 0
            val updated = reusable.copy(
                accountMask = mask.ifEmpty { reusable.accountMask },
                nickname = normalized.suggestedNickname ?: reusable.nickname,
                openingBalance = openingBalance,
                openingTimestamp = System.currentTimeMillis(),
                isArchived = false,
                isConfirmed = true,
                isIgnored = false,
                isDefault = reusable.isDefault || isFirst
            )
            bankAccountDao.update(updated)
            transactionDao.relinkUnassignedBankTransactions(canonicalBank, updated.id)
            return updated.id
        }

        val isFirst = bankAccountDao.getConfirmedCount() == 0
        val newId = bankAccountDao.insert(
            BankAccountEntity(
                bankName = canonicalBank,
                accountMask = mask,
                nickname = normalized.suggestedNickname,
                openingBalance = openingBalance,
                openingTimestamp = System.currentTimeMillis(),
                isDefault = isFirst,
                isConfirmed = true
            )
        )
        if (newId > 0L) {
            transactionDao.relinkUnassignedBankTransactions(canonicalBank, newId)
        }
        return newId
    }

    /**
     * Confirms a pending discovered account and backfills any unlinked transactions for that bank.
     */
    suspend fun confirmPendingAccount(
        bankAccountDao: BankAccountDao,
        transactionDao: TransactionDao,
        pending: BankAccountEntity
    ) {
        bankAccountDao.confirmAccount(pending.id)
        transactionDao.relinkUnassignedBankTransactions(pending.bankName, pending.id)
    }

    /**
     * Merges a pending discovered account into an existing confirmed account of the same bank:
     * appends the pending account's mask to the target's aliasMasks, re-links unlinked transactions,
     * and deletes the redundant pending row.
     */
    suspend fun mergePendingIntoExisting(
        bankAccountDao: BankAccountDao,
        transactionDao: TransactionDao,
        pending: BankAccountEntity,
        target: BankAccountEntity
    ) {
        val masksToAdd = buildList {
            if (pending.accountMask.isNotBlank()) add(pending.accountMask)
            addAll(pending.aliasMaskList())
        }
        var currentTarget = target
        for (m in masksToAdd) {
            if (currentTarget.accountMask.isBlank()) {
                bankAccountDao.updateAccountMask(currentTarget.id, m)
                currentTarget = currentTarget.copy(accountMask = m)
            } else {
                appendAliasIfMissing(bankAccountDao, currentTarget, m)
                val updatedAliases = (currentTarget.aliasMaskList() + m).distinct().joinToString(",")
                currentTarget = currentTarget.copy(aliasMasks = updatedAliases)
            }
        }
        transactionDao.relinkUnassignedBankTransactions(pending.bankName, target.id)
        bankAccountDao.deleteById(pending.id)
    }

    private suspend fun appendAliasIfMissing(
        bankAccountDao: BankAccountDao,
        account: BankAccountEntity,
        newMask: String
    ) {
        val clean = BankNameNormalizer.normalizeMask(newMask)
        if (clean.isEmpty() || account.accountMask == clean) return
        val existing = account.aliasMaskList()
        if (existing.any { it.equals(clean, ignoreCase = true) }) return
        val updated = (existing + clean).joinToString(",")
        bankAccountDao.updateAliasMasks(account.id, updated)
    }

    private fun matchesMaskOrAlias(account: BankAccountEntity, mask: String): Boolean {
        if (mask.isBlank()) return account.accountMask.isBlank()
        if (account.accountMask.equals(mask, ignoreCase = true)) return true
        return account.aliasMaskList().any { it.equals(mask, ignoreCase = true) }
    }
}
