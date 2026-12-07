package com.omkarnub.kanri.data.backup

import com.omkarnub.kanri.data.db.BankAccountEntity
import com.omkarnub.kanri.data.db.BudgetEntity
import com.omkarnub.kanri.data.db.CategoryEntity
import com.omkarnub.kanri.data.db.CounterpartyCategoryMapEntity
import com.omkarnub.kanri.data.db.LendingEntity
import com.omkarnub.kanri.data.db.LendingRepaymentEntity
import com.omkarnub.kanri.data.db.RecurringPaymentEntity
import com.omkarnub.kanri.data.db.SavingsGoalContributionEntity
import com.omkarnub.kanri.data.db.SavingsGoalEntity
import com.omkarnub.kanri.data.db.TransactionEntity
import com.omkarnub.kanri.data.db.WalletBalanceEntity
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val version: Int = CURRENT_VERSION,
    val createdAt: Long = System.currentTimeMillis(),
    val appVersion: String = "1.0.0",
    val transactions: List<TransactionEntity>,
    val categories: List<CategoryEntity>,
    val budgets: List<BudgetEntity>,
    val lendingRecords: List<LendingEntity>,
    val counterpartyMappings: List<CounterpartyCategoryMapEntity>,
    val lendingRepayments: List<LendingRepaymentEntity> = emptyList(),
    val walletBalances: List<WalletBalanceEntity> = emptyList(),
    val recurringPayments: List<RecurringPaymentEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val savingsGoalContributions: List<SavingsGoalContributionEntity> = emptyList(),
    val bankAccounts: List<BankAccountEntity> = emptyList()
) {
    companion object {
        const val CURRENT_VERSION = 3
    }
}

data class BackupStats(
    val transactionCount: Int,
    val categoryCount: Int,
    val budgetCount: Int,
    val lendingCount: Int,
    val mappingCount: Int,
    val repaymentCount: Int = 0,
    val walletCount: Int = 0,
    val recurringCount: Int = 0,
    val goalCount: Int = 0
)

object BackupJsonParser {

    fun toJson(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("version", payload.version)
        root.put("createdAt", payload.createdAt)
        root.put("appVersion", payload.appVersion)

        // Transactions
        val txArray = JSONArray()
        payload.transactions.forEach { tx ->
            val obj = JSONObject()
            obj.put("id", tx.id)
            obj.put("type", tx.type)
            obj.put("amount", tx.amount)
            obj.put("sourceType", tx.sourceType)
            obj.put("counterparty", tx.counterparty ?: JSONObject.NULL)
            obj.put("displayName", tx.displayName ?: JSONObject.NULL)
            obj.put("bank", tx.bank ?: JSONObject.NULL)
            obj.put("refNo", tx.refNo ?: JSONObject.NULL)
            obj.put("timestamp", tx.timestamp)
            obj.put("categoryId", tx.categoryId ?: JSONObject.NULL)
            obj.put("rawSms", tx.rawSms)
            obj.put("isDuplicate", tx.isDuplicate)
            obj.put("isManualEntry", tx.isManualEntry)
            obj.put("notes", tx.notes ?: JSONObject.NULL)
            obj.put("wallet", tx.wallet)
            obj.put("transferToWallet", tx.transferToWallet ?: JSONObject.NULL)
            obj.put("accountId", tx.accountId ?: JSONObject.NULL)
            obj.put("transferToAccountId", tx.transferToAccountId ?: JSONObject.NULL)
            txArray.put(obj)
        }
        root.put("transactions", txArray)

        // Categories
        val catArray = JSONArray()
        payload.categories.forEach { cat ->
            val obj = JSONObject()
            obj.put("id", cat.id)
            obj.put("name", cat.name)
            obj.put("colorHex", cat.colorHex)
            obj.put("iconName", cat.iconName)
            obj.put("isCustom", cat.isCustom)
            catArray.put(obj)
        }
        root.put("categories", catArray)

        // Budgets
        val budgetArray = JSONArray()
        payload.budgets.forEach { b ->
            val obj = JSONObject()
            obj.put("monthKey", b.monthKey)
            obj.put("monthlyLimit", b.monthlyLimit)
            budgetArray.put(obj)
        }
        root.put("budgets", budgetArray)

        // Lending Records
        val lendingArray = JSONArray()
        payload.lendingRecords.forEach { l ->
            val obj = JSONObject()
            obj.put("id", l.id)
            obj.put("personName", l.personName)
            obj.put("amount", l.amount)
            obj.put("type", l.type)
            obj.put("date", l.date)
            obj.put("dueDate", l.dueDate ?: JSONObject.NULL)
            obj.put("isSettled", l.isSettled)
            obj.put("notes", l.notes ?: JSONObject.NULL)
            obj.put("linkedTransactionId", l.linkedTransactionId ?: JSONObject.NULL)
            obj.put("originalAmount", l.originalAmount ?: JSONObject.NULL)
            lendingArray.put(obj)
        }
        root.put("lendingRecords", lendingArray)

        // Lending Repayments
        val repaymentArray = JSONArray()
        payload.lendingRepayments.forEach { r ->
            val obj = JSONObject()
            obj.put("id", r.id)
            obj.put("lendingId", r.lendingId)
            obj.put("amount", r.amount)
            obj.put("paidAt", r.paidAt)
            obj.put("note", r.note ?: JSONObject.NULL)
            repaymentArray.put(obj)
        }
        root.put("lendingRepayments", repaymentArray)

        // Counterparty Mappings
        val mapArray = JSONArray()
        payload.counterpartyMappings.forEach { m ->
            val obj = JSONObject()
            obj.put("counterparty", m.counterparty)
            obj.put("categoryId", m.categoryId)
            mapArray.put(obj)
        }
        root.put("counterpartyMappings", mapArray)

        // Wallet Balances
        val walletArray = JSONArray()
        payload.walletBalances.forEach { wb ->
            val obj = JSONObject()
            obj.put("walletId", wb.walletId)
            obj.put("openingAmount", wb.openingAmount)
            obj.put("openingTimestamp", wb.openingTimestamp)
            walletArray.put(obj)
        }
        root.put("walletBalances", walletArray)

        // Recurring Payments
        val recurringArray = JSONArray()
        payload.recurringPayments.forEach { rp ->
            val obj = JSONObject()
            obj.put("id", rp.id)
            obj.put("title", rp.title)
            obj.put("amount", rp.amount)
            obj.put("billingCycle", rp.billingCycle)
            obj.put("categoryId", rp.categoryId ?: JSONObject.NULL)
            obj.put("counterparty", rp.counterparty ?: JSONObject.NULL)
            obj.put("nextDueTimestamp", rp.nextDueTimestamp)
            obj.put("autoDetectKeyword", rp.autoDetectKeyword ?: JSONObject.NULL)
            obj.put("isActive", rp.isActive)
            obj.put("lastPaidTimestamp", rp.lastPaidTimestamp ?: JSONObject.NULL)
            recurringArray.put(obj)
        }
        root.put("recurringPayments", recurringArray)

        // Savings Goals
        val goalArray = JSONArray()
        payload.savingsGoals.forEach { g ->
            val obj = JSONObject()
            obj.put("id", g.id)
            obj.put("title", g.title)
            obj.put("targetAmount", g.targetAmount)
            obj.put("currentAmount", g.currentAmount)
            obj.put("targetDate", g.targetDate ?: JSONObject.NULL)
            obj.put("colorHex", g.colorHex)
            obj.put("emoji", g.emoji)
            obj.put("isCompleted", g.isCompleted)
            goalArray.put(obj)
        }
        root.put("savingsGoals", goalArray)

        // Savings Goal Contributions
        val contribArray = JSONArray()
        payload.savingsGoalContributions.forEach { c ->
            val obj = JSONObject()
            obj.put("id", c.id)
            obj.put("goalId", c.goalId)
            obj.put("amount", c.amount)
            obj.put("timestamp", c.timestamp)
            obj.put("note", c.note ?: JSONObject.NULL)
            obj.put("sourceTransactionId", c.sourceTransactionId ?: JSONObject.NULL)
            contribArray.put(obj)
        }
        root.put("savingsGoalContributions", contribArray)

        // Bank Accounts
        val bankAccountArray = JSONArray()
        payload.bankAccounts.forEach { acc ->
            val obj = JSONObject()
            obj.put("id", acc.id)
            obj.put("bankName", acc.bankName)
            obj.put("accountMask", acc.accountMask)
            obj.put("nickname", acc.nickname ?: JSONObject.NULL)
            obj.put("openingBalance", acc.openingBalance)
            obj.put("openingTimestamp", acc.openingTimestamp)
            obj.put("isDefault", acc.isDefault)
            obj.put("colorHex", acc.colorHex)
            obj.put("isArchived", acc.isArchived)
            obj.put("isConfirmed", acc.isConfirmed)
            obj.put("aliasMasks", acc.aliasMasks)
            obj.put("isIgnored", acc.isIgnored)
            bankAccountArray.put(obj)
        }
        root.put("bankAccounts", bankAccountArray)

        return root.toString(2)
    }

    fun fromJson(jsonString: String): BackupPayload {
        val root = JSONObject(jsonString)
        val version = root.optInt("version", 1)
        val createdAt = root.optLong("createdAt", System.currentTimeMillis())
        val appVersion = root.optString("appVersion", "1.0.0")

        // Parse transactions
        val txList = mutableListOf<TransactionEntity>()
        val txArray = root.optJSONArray("transactions") ?: JSONArray()
        for (i in 0 until txArray.length()) {
            val obj = txArray.getJSONObject(i)
            val sourceType = obj.getString("sourceType")

            val wallet = if (obj.has("wallet") && !obj.isNull("wallet")) {
                obj.getString("wallet")
            } else {
                if (sourceType.equals("CASH", ignoreCase = true)) "CASH" else "ONLINE"
            }

            val transferToWallet = if (obj.has("transferToWallet") && !obj.isNull("transferToWallet")) {
                obj.getString("transferToWallet")
            } else {
                null
            }

            val rawTimestamp = obj.getLong("timestamp")
            val nowMs = System.currentTimeMillis()
            val minAllowedMs = 946684800000L // Jan 1, 2000
            val maxAllowedMs = nowMs + 365L * 24 * 60 * 60 * 1000L // 1 year future
            val validatedTimestamp = when {
                rawTimestamp < minAllowedMs -> minAllowedMs
                rawTimestamp > maxAllowedMs -> nowMs
                else -> rawTimestamp
            }

            txList.add(
                TransactionEntity(
                    id = obj.optLong("id", 0),
                    type = obj.getString("type"),
                    amount = obj.getDouble("amount"),
                    sourceType = sourceType,
                    counterparty = if (obj.isNull("counterparty")) null else obj.getString("counterparty"),
                    displayName = if (obj.isNull("displayName")) null else obj.getString("displayName"),
                    bank = if (obj.isNull("bank")) null else obj.getString("bank"),
                    refNo = if (obj.isNull("refNo")) null else obj.getString("refNo"),
                    timestamp = validatedTimestamp,
                    categoryId = if (obj.isNull("categoryId")) null else obj.getLong("categoryId"),
                    rawSms = obj.optString("rawSms", "").take(2000),
                    isDuplicate = obj.optBoolean("isDuplicate", false),
                    isManualEntry = obj.optBoolean("isManualEntry", false),
                    notes = if (obj.isNull("notes")) null else obj.getString("notes"),
                    wallet = wallet,
                    transferToWallet = transferToWallet,
                    accountId = if (!obj.has("accountId") || obj.isNull("accountId")) null else obj.getLong("accountId"),
                    transferToAccountId = if (!obj.has("transferToAccountId") || obj.isNull("transferToAccountId")) null else obj.getLong("transferToAccountId")
                )
            )
        }

        // Parse categories
        val catList = mutableListOf<CategoryEntity>()
        val catArray = root.optJSONArray("categories") ?: JSONArray()
        for (i in 0 until catArray.length()) {
            val obj = catArray.getJSONObject(i)
            val catName = obj.getString("name")
            catList.add(
                CategoryEntity(
                    id = obj.optLong("id", 0),
                    name = catName,
                    colorHex = obj.getString("colorHex"),
                    iconName = obj.optString("iconName", "category"),
                    isCustom = obj.optBoolean("isCustom", false)
                )
            )
        }

        // Parse budgets
        val budgetList = mutableListOf<BudgetEntity>()
        val budgetArray = root.optJSONArray("budgets") ?: JSONArray()
        for (i in 0 until budgetArray.length()) {
            val obj = budgetArray.getJSONObject(i)
            budgetList.add(
                BudgetEntity(
                    monthKey = obj.getString("monthKey"),
                    monthlyLimit = obj.getDouble("monthlyLimit")
                )
            )
        }

        // Parse lending records
        val lendingList = mutableListOf<LendingEntity>()
        val lendingArray = root.optJSONArray("lendingRecords") ?: JSONArray()
        for (i in 0 until lendingArray.length()) {
            val obj = lendingArray.getJSONObject(i)
            lendingList.add(
                LendingEntity(
                    id = obj.optLong("id", 0),
                    personName = obj.getString("personName"),
                    amount = obj.getDouble("amount"),
                    type = obj.getString("type"),
                    date = obj.optLong("date", System.currentTimeMillis()),
                    dueDate = if (obj.isNull("dueDate")) null else obj.getLong("dueDate"),
                    isSettled = obj.optBoolean("isSettled", false),
                    notes = if (obj.isNull("notes")) null else obj.getString("notes"),
                    linkedTransactionId = if (obj.isNull("linkedTransactionId")) null else obj.getLong("linkedTransactionId"),
                    originalAmount = if (obj.isNull("originalAmount")) null else obj.optDouble("originalAmount")
                )
            )
        }

        // Parse lending repayments
        val repaymentList = mutableListOf<LendingRepaymentEntity>()
        val repaymentArray = root.optJSONArray("lendingRepayments") ?: JSONArray()
        for (i in 0 until repaymentArray.length()) {
            val obj = repaymentArray.getJSONObject(i)
            repaymentList.add(
                LendingRepaymentEntity(
                    id = obj.optLong("id", 0),
                    lendingId = obj.getLong("lendingId"),
                    amount = obj.getDouble("amount"),
                    paidAt = obj.optLong("paidAt", System.currentTimeMillis()),
                    note = if (obj.isNull("note")) null else obj.getString("note")
                )
            )
        }

        // Parse counterparty mappings
        val mapList = mutableListOf<CounterpartyCategoryMapEntity>()
        val mapArray = root.optJSONArray("counterpartyMappings") ?: JSONArray()
        for (i in 0 until mapArray.length()) {
            val obj = mapArray.getJSONObject(i)
            mapList.add(
                CounterpartyCategoryMapEntity(
                    counterparty = obj.getString("counterparty"),
                    categoryId = obj.getLong("categoryId")
                )
            )
        }

        // Parse wallet balances
        val walletList = mutableListOf<WalletBalanceEntity>()
        val walletArray = root.optJSONArray("walletBalances") ?: JSONArray()
        for (i in 0 until walletArray.length()) {
            val obj = walletArray.getJSONObject(i)
            walletList.add(
                WalletBalanceEntity(
                    walletId = obj.getString("walletId"),
                    openingAmount = obj.getDouble("openingAmount"),
                    openingTimestamp = obj.getLong("openingTimestamp")
                )
            )
        }

        // Parse recurring payments
        val recurringList = mutableListOf<RecurringPaymentEntity>()
        val recurringArray = root.optJSONArray("recurringPayments") ?: JSONArray()
        for (i in 0 until recurringArray.length()) {
            val obj = recurringArray.getJSONObject(i)
            recurringList.add(
                RecurringPaymentEntity(
                    id = obj.optLong("id", 0),
                    title = obj.getString("title"),
                    amount = obj.getDouble("amount"),
                    billingCycle = obj.optString("billingCycle", "MONTHLY"),
                    categoryId = if (obj.isNull("categoryId")) null else obj.getLong("categoryId"),
                    counterparty = if (obj.isNull("counterparty")) null else obj.getString("counterparty"),
                    nextDueTimestamp = obj.getLong("nextDueTimestamp"),
                    autoDetectKeyword = if (obj.isNull("autoDetectKeyword")) null else obj.getString("autoDetectKeyword"),
                    isActive = obj.optBoolean("isActive", true),
                    lastPaidTimestamp = if (obj.isNull("lastPaidTimestamp")) null else obj.getLong("lastPaidTimestamp")
                )
            )
        }

        // Parse savings goals
        val goalList = mutableListOf<SavingsGoalEntity>()
        val goalArray = root.optJSONArray("savingsGoals") ?: JSONArray()
        for (i in 0 until goalArray.length()) {
            val obj = goalArray.getJSONObject(i)
            goalList.add(
                SavingsGoalEntity(
                    id = obj.optLong("id", 0),
                    title = obj.getString("title"),
                    targetAmount = obj.getDouble("targetAmount"),
                    currentAmount = obj.optDouble("currentAmount", 0.0),
                    targetDate = if (obj.isNull("targetDate")) null else obj.getLong("targetDate"),
                    colorHex = obj.optString("colorHex", "#06D6A0"),
                    emoji = obj.optString("emoji", "target"),
                    isCompleted = obj.optBoolean("isCompleted", false)
                )
            )
        }

        // Parse savings goal contributions
        val contributionList = mutableListOf<SavingsGoalContributionEntity>()
        val contributionArray = root.optJSONArray("savingsGoalContributions") ?: JSONArray()
        for (i in 0 until contributionArray.length()) {
            val obj = contributionArray.getJSONObject(i)
            contributionList.add(
                SavingsGoalContributionEntity(
                    id = obj.optLong("id", 0),
                    goalId = obj.getLong("goalId"),
                    amount = obj.getDouble("amount"),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    note = if (obj.isNull("note")) null else obj.getString("note"),
                    sourceTransactionId = if (obj.isNull("sourceTransactionId")) null else obj.getLong("sourceTransactionId")
                )
            )
        }

        // Parse bank accounts
        val bankAccountList = mutableListOf<BankAccountEntity>()
        val bankAccountArray = root.optJSONArray("bankAccounts") ?: JSONArray()
        for (i in 0 until bankAccountArray.length()) {
            val obj = bankAccountArray.getJSONObject(i)
            bankAccountList.add(
                BankAccountEntity(
                    id = obj.optLong("id", 0),
                    bankName = obj.getString("bankName"),
                    accountMask = obj.optString("accountMask", ""),
                    nickname = if (!obj.has("nickname") || obj.isNull("nickname")) null else obj.getString("nickname"),
                    openingBalance = obj.optDouble("openingBalance", 0.0),
                    openingTimestamp = obj.optLong("openingTimestamp", System.currentTimeMillis()),
                    isDefault = obj.optBoolean("isDefault", false),
                    colorHex = obj.optString("colorHex", "#3B82F6"),
                    isArchived = obj.optBoolean("isArchived", false),
                    isConfirmed = obj.optBoolean("isConfirmed", true),
                    aliasMasks = obj.optString("aliasMasks", ""),
                    isIgnored = obj.optBoolean("isIgnored", false)
                )
            )
        }

        return BackupPayload(
            version = version,
            createdAt = createdAt,
            appVersion = appVersion,
            transactions = txList,
            categories = catList,
            budgets = budgetList,
            lendingRecords = lendingList,
            counterpartyMappings = mapList,
            lendingRepayments = repaymentList,
            walletBalances = walletList,
            recurringPayments = recurringList,
            savingsGoals = goalList,
            savingsGoalContributions = contributionList,
            bankAccounts = bankAccountList
        )
    }
}
