package com.omkarnub.kanri.data.export

import com.omkarnub.kanri.data.db.TransactionWithCategory
import com.omkarnub.kanri.util.CurrencyUtils
import com.omkarnub.kanri.util.MoneyMath
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ExportSummary(
    val transactionCount: Int,
    val totalDebit: Double,
    val totalCredit: Double,
    val netAmount: Double
)

object CsvExporter {

    private val DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)
    private val TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)

    fun generateCsv(
        transactions: List<TransactionWithCategory>,
        periodTitle: String
    ): String {
        val sb = StringBuilder()
        val zone = ZoneId.systemDefault()
        val amountFormat = DecimalFormat("0.00", DecimalFormatSymbols(Locale.US))
        val currencyCode = CurrencyUtils.getCurrencyCode()

        // Metadata Header
        val generatedAt = LocalDateTime.now(zone).format(TIMESTAMP_FORMAT)
        sb.append("# Kanri Financial Statement\n")
        sb.append("# Period: ").append(escapeCsv(periodTitle)).append("\n")
        sb.append("# Generated At: ").append(generatedAt).append("\n")
        sb.append("# Total Records: ").append(transactions.size).append("\n#\n")

        // Column Headers
        sb.append("Date,Time,Type,Amount ($currencyCode),Category,Counterparty,Source,Bank,Reference No,Notes,Wallet,Transfer To Wallet\n")

        var totalDebitPaise = 0L
        var totalCreditPaise = 0L

        // Rows
        for (item in transactions) {
            val t = item.transaction
            val catName = if (t.isTransfer) {
                "Transfer (${t.wallet} → ${t.transferToWallet ?: ""})"
            } else {
                item.category?.name ?: "Uncategorized"
            }

            val localDateTime = Instant.ofEpochMilli(t.timestamp).atZone(zone).toLocalDateTime()
            val dateStr = localDateTime.format(DATE_FORMAT)
            val timeStr = localDateTime.format(TIME_FORMAT)
            val typeStr = if (t.isTransfer) "TRANSFER" else t.type
            val amountStr = amountFormat.format(MoneyMath.roundTo2Decimals(t.amount))
            val counterpartyStr = t.counterparty ?: ""
            val sourceStr = t.sourceType
            val bankStr = t.bank ?: ""
            val refNoStr = t.refNo ?: ""
            val notesStr = t.notes ?: t.displayName ?: ""
            val walletStr = t.wallet
            val transferToStr = t.transferToWallet ?: ""

            if (!t.isTransfer && !t.isDuplicate) {
                val amountPaise = MoneyMath.toPaise(t.amount)
                if (t.type.equals("DEBIT", ignoreCase = true)) {
                    totalDebitPaise += amountPaise
                } else if (t.type.equals("CREDIT", ignoreCase = true)) {
                    totalCreditPaise += amountPaise
                }
            }

            sb.append(escapeCsv(dateStr)).append(",")
                .append(escapeCsv(timeStr)).append(",")
                .append(escapeCsv(typeStr)).append(",")
                .append(amountStr).append(",")
                .append(escapeCsv(catName)).append(",")
                .append(escapeCsv(counterpartyStr)).append(",")
                .append(escapeCsv(sourceStr)).append(",")
                .append(escapeCsv(bankStr)).append(",")
                .append(escapeCsv(refNoStr)).append(",")
                .append(escapeCsv(notesStr)).append(",")
                .append(escapeCsv(walletStr)).append(",")
                .append(escapeCsv(transferToStr)).append("\n")
        }

        // Summary Rows
        val totalDebit = MoneyMath.fromPaise(totalDebitPaise)
        val totalCredit = MoneyMath.fromPaise(totalCreditPaise)
        val net = MoneyMath.fromPaise(totalCreditPaise - totalDebitPaise)
        sb.append("#\n")
        sb.append("# SUMMARY\n")
        sb.append("# Total Spent (Debit): $currencyCode ").append(amountFormat.format(totalDebit)).append("\n")
        sb.append("# Total Received (Credit): $currencyCode ").append(amountFormat.format(totalCredit)).append("\n")
        sb.append("# Net Cash Flow: $currencyCode ").append(amountFormat.format(net)).append("\n")
        sb.append("# Total Transactions: ").append(transactions.size).append("\n")

        return sb.toString()
    }

    fun calculateSummary(transactions: List<TransactionWithCategory>): ExportSummary {
        var debitPaise = 0L
        var creditPaise = 0L
        for (item in transactions) {
            if (item.transaction.isTransfer || item.transaction.isDuplicate) continue
            val amountPaise = MoneyMath.toPaise(item.transaction.amount)
            if (item.transaction.type.equals("DEBIT", ignoreCase = true)) {
                debitPaise += amountPaise
            } else if (item.transaction.type.equals("CREDIT", ignoreCase = true)) {
                creditPaise += amountPaise
            }
        }
        return ExportSummary(
            transactionCount = transactions.size,
            totalDebit = MoneyMath.fromPaise(debitPaise),
            totalCredit = MoneyMath.fromPaise(creditPaise),
            netAmount = MoneyMath.fromPaise(creditPaise - debitPaise)
        )
    }

    /**
     * RFC 4180 CSV Escaping rule with spreadsheet formula injection mitigation (CWE-1236).
     */
    fun escapeCsv(value: String): String {
        var str = value.trim()
        if (str.startsWith("=") || str.startsWith("+") || str.startsWith("-") || str.startsWith("@") || str.startsWith("\t") || str.startsWith("\r")) {
            str = "'$str"
        }
        val containsSpecial = str.contains(',') || str.contains('"') || str.contains('\n') || str.contains('\r')
        return if (containsSpecial) {
            "\"" + str.replace("\"", "\"\"") + "\""
        } else {
            str
        }
    }
}
