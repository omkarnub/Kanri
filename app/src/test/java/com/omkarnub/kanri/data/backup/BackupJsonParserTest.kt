package com.omkarnub.kanri.data.backup

import com.omkarnub.kanri.data.db.BudgetEntity
import com.omkarnub.kanri.data.db.CategoryEntity
import com.omkarnub.kanri.data.db.CounterpartyCategoryMapEntity
import com.omkarnub.kanri.data.db.LendingEntity
import com.omkarnub.kanri.data.db.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonParserTest {

    @Test
    fun testSerializationAndDeserializationIntegrity() {
        val transactions = listOf(
            TransactionEntity(
                id = 1L,
                type = "DEBIT",
                amount = 450.0,
                sourceType = "UPI",
                counterparty = "swiggy@kotak",
                displayName = "Swiggy",
                bank = "Kotak",
                refNo = "REF123456",
                timestamp = 1726500000000L,
                categoryId = 2L,
                rawSms = "Rs 450 debited at swiggy",
                isDuplicate = false,
                isManualEntry = false
            ),
            TransactionEntity(
                id = 2L,
                type = "CREDIT",
                amount = 2500.0,
                sourceType = "UPI",
                counterparty = "boss@upi",
                displayName = null,
                bank = "HDFC",
                refNo = null,
                timestamp = 1726550000000L,
                categoryId = null,
                rawSms = "Rs 2500 credited",
                isDuplicate = false,
                isManualEntry = true
            )
        )

        val categories = listOf(
            CategoryEntity(id = 1L, name = "Food & Dining", colorHex = "#FF7043", iconName = "restaurant"),
            CategoryEntity(id = 2L, name = "Groceries", colorHex = "#4CAF50", iconName = "shopping_cart")
        )

        val budgets = listOf(
            BudgetEntity(monthKey = "2026-09", monthlyLimit = 25000.0)
        )

        val lendingRecords = listOf(
            LendingEntity(
                id = 10L,
                personName = "Rahul Sharma",
                amount = 1200.0,
                type = "LENT",
                date = 1726500000000L,
                dueDate = 1727500000000L,
                isSettled = false,
                notes = "Lunch share",
                linkedTransactionId = null
            ),
            LendingEntity(
                id = 11L,
                personName = "Amit Verma",
                amount = 500.0,
                type = "BORROWED",
                date = 1726510000000L,
                dueDate = null,
                isSettled = true,
                notes = null,
                linkedTransactionId = null
            )
        )

        val mappings = listOf(
            CounterpartyCategoryMapEntity(counterparty = "swiggy@kotak", categoryId = 1L)
        )

        val originalPayload = BackupPayload(
            version = 1,
            createdAt = 1726560000000L,
            appVersion = "1.0.0",
            transactions = transactions,
            categories = categories,
            budgets = budgets,
            lendingRecords = lendingRecords,
            counterpartyMappings = mappings
        )

        // Serialize to JSON
        val json = BackupJsonParser.toJson(originalPayload)
        assertNotNull(json)
        assertTrue(json.contains("REF123456"))
        assertTrue(json.contains("Rahul Sharma"))
        assertTrue(json.contains("2026-09"))

        // Deserialize back from JSON
        val restored = BackupJsonParser.fromJson(json)

        // Verify metadata
        assertEquals(1, restored.version)
        assertEquals(1726560000000L, restored.createdAt)
        assertEquals("1.0.0", restored.appVersion)

        // Verify transactions
        assertEquals(2, restored.transactions.size)
        val t1 = restored.transactions[0]
        assertEquals("DEBIT", t1.type)
        assertEquals(450.0, t1.amount, 0.001)
        assertEquals("swiggy@kotak", t1.counterparty)
        assertEquals("REF123456", t1.refNo)
        assertEquals(2L, t1.categoryId)

        val t2 = restored.transactions[1]
        assertEquals("CREDIT", t2.type)
        assertEquals(2500.0, t2.amount, 0.001)
        assertNull(t2.refNo)
        assertNull(t2.categoryId)
        assertTrue(t2.isManualEntry)

        // Verify categories
        assertEquals(2, restored.categories.size)
        assertEquals("Food & Dining", restored.categories[0].name)
        assertEquals("#4CAF50", restored.categories[1].colorHex)

        // Verify budgets
        assertEquals(1, restored.budgets.size)
        assertEquals("2026-09", restored.budgets[0].monthKey)
        assertEquals(25000.0, restored.budgets[0].monthlyLimit, 0.001)

        // Verify lending records
        assertEquals(2, restored.lendingRecords.size)
        val l1 = restored.lendingRecords[0]
        assertEquals("Rahul Sharma", l1.personName)
        assertEquals(1200.0, l1.amount, 0.001)
        assertEquals("LENT", l1.type)
        assertEquals(false, l1.isSettled)
        assertEquals("Lunch share", l1.notes)

        val l2 = restored.lendingRecords[1]
        assertEquals("Amit Verma", l2.personName)
        assertEquals(500.0, l2.amount, 0.001)
        assertEquals("BORROWED", l2.type)
        assertEquals(true, l2.isSettled)

        // Verify counterparty mappings
        assertEquals(1, restored.counterpartyMappings.size)
        assertEquals("swiggy@kotak", restored.counterpartyMappings[0].counterparty)
        assertEquals(1L, restored.counterpartyMappings[0].categoryId)
    }

    @Test
    fun testEmptyPayloadIntegrity() {
        val emptyPayload = BackupPayload(
            transactions = emptyList(),
            categories = emptyList(),
            budgets = emptyList(),
            lendingRecords = emptyList(),
            counterpartyMappings = emptyList()
        )

        val json = BackupJsonParser.toJson(emptyPayload)
        val restored = BackupJsonParser.fromJson(json)

        assertEquals(0, restored.transactions.size)
        assertEquals(0, restored.categories.size)
        assertEquals(0, restored.budgets.size)
        assertEquals(0, restored.lendingRecords.size)
        assertEquals(0, restored.counterpartyMappings.size)
    }

    @Test
    fun testWalletBalancesSerializationAndDeserialization() {
        val payload = BackupPayload(
            version = 3,
            createdAt = 1726560000000L,
            appVersion = "1.1.0",
            transactions = listOf(
                TransactionEntity(
                    id = 1L,
                    type = "DEBIT",
                    amount = 500.0,
                    sourceType = "ATM",
                    counterparty = "ATM Cash",
                    wallet = "ONLINE",
                    transferToWallet = "CASH",
                    timestamp = 1726500000000L
                ),
                TransactionEntity(
                    id = 2L,
                    type = "CREDIT",
                    amount = 1000.0,
                    sourceType = "CASH",
                    counterparty = "Friend",
                    wallet = "CASH",
                    transferToWallet = null,
                    timestamp = 1726500001000L
                )
            ),
            categories = emptyList(),
            budgets = emptyList(),
            lendingRecords = emptyList(),
            counterpartyMappings = emptyList(),
            walletBalances = listOf(
                com.omkarnub.kanri.data.db.WalletBalanceEntity(
                    walletId = "CASH",
                    openingAmount = 2500.0,
                    openingTimestamp = 1726400000000L
                ),
                com.omkarnub.kanri.data.db.WalletBalanceEntity(
                    walletId = "ONLINE",
                    openingAmount = 15000.0,
                    openingTimestamp = 1726400000000L
                )
            )
        )

        val json = BackupJsonParser.toJson(payload)
        assertTrue(json.contains("walletBalances"))
        assertTrue(json.contains("ONLINE"))
        assertTrue(json.contains("CASH"))
        assertTrue(json.contains("transferToWallet"))

        val restored = BackupJsonParser.fromJson(json)
        assertEquals(2, restored.transactions.size)
        assertEquals("ONLINE", restored.transactions[0].wallet)
        assertEquals("CASH", restored.transactions[0].transferToWallet)
        assertEquals("CASH", restored.transactions[1].wallet)
        assertNull(restored.transactions[1].transferToWallet)

        assertEquals(2, restored.walletBalances.size)
        val cashWallet = restored.walletBalances.find { it.walletId == "CASH" }
        assertNotNull(cashWallet)
        assertEquals(2500.0, cashWallet!!.openingAmount, 0.001)

        val onlineWallet = restored.walletBalances.find { it.walletId == "ONLINE" }
        assertNotNull(onlineWallet)
        assertEquals(15000.0, onlineWallet!!.openingAmount, 0.001)
    }

    @Test
    fun testLegacyBackupTolerantOfMissingWalletFields() {
        val legacyJson = """
            {
                "version": 1,
                "createdAt": 1726560000000,
                "appVersion": "1.0.0",
                "transactions": [
                    {
                        "id": 1,
                        "type": "DEBIT",
                        "amount": 200.0,
                        "sourceType": "UPI",
                        "timestamp": 1726500000000
                    }
                ],
                "categories": [],
                "budgets": [],
                "lendingRecords": [],
                "counterpartyMappings": []
            }
        """.trimIndent()

        val restored = BackupJsonParser.fromJson(legacyJson)
        assertEquals(1, restored.transactions.size)
        // Default values should be assigned safely
        assertEquals("ONLINE", restored.transactions[0].wallet)
        assertNull(restored.transactions[0].transferToWallet)
        assertTrue(restored.walletBalances.isEmpty())
        assertTrue(restored.recurringPayments.isEmpty())
        assertTrue(restored.savingsGoals.isEmpty())
        assertTrue(restored.savingsGoalContributions.isEmpty())
    }

    @Test
    fun testRecurringPaymentsAndSavingsGoalsRoundTrip() {
        val payload = BackupPayload(
            transactions = emptyList(),
            categories = emptyList(),
            budgets = emptyList(),
            lendingRecords = emptyList(),
            counterpartyMappings = emptyList(),
            recurringPayments = listOf(
                com.omkarnub.kanri.data.db.RecurringPaymentEntity(
                    id = 5,
                    title = "Netflix",
                    amount = 649.0,
                    billingCycle = "MONTHLY",
                    categoryId = 2L,
                    counterparty = "NETFLIX",
                    nextDueTimestamp = 1790000000000L,
                    autoDetectKeyword = "netflix",
                    isActive = true,
                    lastPaidTimestamp = 1787321600000L
                )
            ),
            savingsGoals = listOf(
                com.omkarnub.kanri.data.db.SavingsGoalEntity(
                    id = 9,
                    title = "Emergency Fund",
                    targetAmount = 100000.0,
                    currentAmount = 25000.0,
                    targetDate = 1800000000000L,
                    colorHex = "#06D6A0",
                    emoji = "shield",
                    isCompleted = false
                )
            ),
            savingsGoalContributions = listOf(
                com.omkarnub.kanri.data.db.SavingsGoalContributionEntity(
                    id = 12,
                    goalId = 9L,
                    amount = 5000.0,
                    timestamp = 1789632000000L,
                    note = "Monthly stash",
                    sourceTransactionId = null
                )
            )
        )

        val json = BackupJsonParser.toJson(payload)
        assertTrue(json.contains("recurringPayments"))
        assertTrue(json.contains("savingsGoals"))
        assertTrue(json.contains("savingsGoalContributions"))

        val restored = BackupJsonParser.fromJson(json)
        assertEquals(1, restored.recurringPayments.size)
        val rp = restored.recurringPayments.first()
        assertEquals(5L, rp.id)
        assertEquals("Netflix", rp.title)
        assertEquals(649.0, rp.amount, 0.001)
        assertEquals("MONTHLY", rp.billingCycle)
        assertEquals(2L, rp.categoryId)
        assertEquals("netflix", rp.autoDetectKeyword)
        assertTrue(rp.isActive)
        assertEquals(1787321600000L, rp.lastPaidTimestamp)

        assertEquals(1, restored.savingsGoals.size)
        val goal = restored.savingsGoals.first()
        assertEquals(9L, goal.id)
        assertEquals("Emergency Fund", goal.title)
        assertEquals(100000.0, goal.targetAmount, 0.001)
        assertEquals(25000.0, goal.currentAmount, 0.001)
        assertEquals(1800000000000L, goal.targetDate)
        assertEquals("shield", goal.emoji)

        assertEquals(1, restored.savingsGoalContributions.size)
        val contrib = restored.savingsGoalContributions.first()
        assertEquals(12L, contrib.id)
        assertEquals(9L, contrib.goalId)
        assertEquals(5000.0, contrib.amount, 0.001)
        assertEquals("Monthly stash", contrib.note)
        assertNull(contrib.sourceTransactionId)
    }

    @Test
    fun testBankAccountsAndAccountIdsRoundTripAndLegacyTolerance() {
        val payload = BackupPayload(
            transactions = listOf(
                TransactionEntity(
                    id = 10L,
                    type = "DEBIT",
                    amount = 750.0,
                    sourceType = "UPI",
                    counterparty = "Swiggy",
                    bank = "Bank of Baroda",
                    wallet = "ONLINE",
                    accountId = 3L,
                    transferToAccountId = null,
                    timestamp = 1726500000000L
                ),
                TransactionEntity(
                    id = 11L,
                    type = "DEBIT",
                    amount = 2000.0,
                    sourceType = "WALLET_TRANSFER",
                    counterparty = "Transfer",
                    wallet = "ONLINE",
                    transferToWallet = "ONLINE",
                    accountId = 3L,
                    transferToAccountId = 4L,
                    timestamp = 1726505000000L
                )
            ),
            categories = emptyList(),
            budgets = emptyList(),
            lendingRecords = emptyList(),
            counterpartyMappings = emptyList(),
            bankAccounts = listOf(
                com.omkarnub.kanri.data.db.BankAccountEntity(
                    id = 3L,
                    bankName = "Bank of Baroda",
                    accountMask = "••4567",
                    nickname = "bob",
                    openingBalance = 12500.50,
                    openingTimestamp = 1726400000000L,
                    isDefault = true,
                    colorHex = "#F97316",
                    isArchived = false,
                    isConfirmed = true,
                    aliasMasks = "••567,••9876",
                    isIgnored = false
                ),
                com.omkarnub.kanri.data.db.BankAccountEntity(
                    id = 4L,
                    bankName = "HDFC Bank",
                    accountMask = "••8899",
                    nickname = null,
                    openingBalance = 0.0,
                    openingTimestamp = 1726400000000L,
                    isDefault = false,
                    colorHex = "#3B82F6",
                    isArchived = false,
                    isConfirmed = false,
                    aliasMasks = "",
                    isIgnored = true
                )
            )
        )

        val json = BackupJsonParser.toJson(payload)
        assertTrue(json.contains("bankAccounts"))
        assertTrue(json.contains("aliasMasks"))
        assertTrue(json.contains("isIgnored"))
        assertTrue(json.contains("accountId"))
        assertTrue(json.contains("transferToAccountId"))

        val restored = BackupJsonParser.fromJson(json)
        assertEquals(2, restored.transactions.size)
        assertEquals(3L, restored.transactions[0].accountId)
        assertNull(restored.transactions[0].transferToAccountId)
        assertEquals(3L, restored.transactions[1].accountId)
        assertEquals(4L, restored.transactions[1].transferToAccountId)

        assertEquals(2, restored.bankAccounts.size)
        val acc1 = restored.bankAccounts[0]
        assertEquals(3L, acc1.id)
        assertEquals("Bank of Baroda", acc1.bankName)
        assertEquals("••4567", acc1.accountMask)
        assertEquals("bob", acc1.nickname)
        assertEquals(12500.50, acc1.openingBalance, 0.001)
        assertTrue(acc1.isDefault)
        assertTrue(acc1.isConfirmed)
        assertEquals("••567,••9876", acc1.aliasMasks)
        assertEquals(false, acc1.isIgnored)

        val acc2 = restored.bankAccounts[1]
        assertEquals(4L, acc2.id)
        assertEquals("HDFC Bank", acc2.bankName)
        assertEquals(false, acc2.isConfirmed)
        assertTrue(acc2.isIgnored)

        // Older backup that has bankAccounts without aliasMasks/isIgnored and transactions without accountId
        val v15Json = """
            {
                "version": 3,
                "createdAt": 1726560000000,
                "appVersion": "1.4.2",
                "transactions": [
                    {
                        "id": 1,
                        "type": "DEBIT",
                        "amount": 100.0,
                        "sourceType": "UPI",
                        "timestamp": 1726500000000
                    }
                ],
                "categories": [],
                "budgets": [],
                "lendingRecords": [],
                "counterpartyMappings": [],
                "bankAccounts": [
                    {
                        "id": 1,
                        "bankName": "FamPay",
                        "accountMask": "••1122"
                    }
                ]
            }
        """.trimIndent()
        val restoredLegacy = BackupJsonParser.fromJson(v15Json)
        assertNull(restoredLegacy.transactions[0].accountId)
        assertNull(restoredLegacy.transactions[0].transferToAccountId)
        assertEquals(1, restoredLegacy.bankAccounts.size)
        assertEquals("FamPay", restoredLegacy.bankAccounts[0].bankName)
        assertEquals("", restoredLegacy.bankAccounts[0].aliasMasks)
        assertEquals(false, restoredLegacy.bankAccounts[0].isIgnored)
        assertEquals(true, restoredLegacy.bankAccounts[0].isConfirmed)
    }
}
