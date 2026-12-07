package com.omkarnub.kanri.data.wallet

import com.omkarnub.kanri.data.parser.BankSmsPatterns
import java.util.Locale

/**
 * Single source of truth for normalizing bank names and masked account digits
 * across manual user entry, SMS parsing, and payment app notifications.
 *
 * Ensures inputs like "bob", "BOB", "Baroda", and "Bank of Baroda" all map
 * to the exact same canonical bank name so duplicate accounts are never created.
 */
object BankNameNormalizer {

    data class NormalizedBankInput(
        val canonicalBankName: String,
        val suggestedNickname: String?
    )

    private val COMMON_ALIASES: Map<String, String> = mapOf(
        "bob" to "Bank of Baroda",
        "baroda" to "Bank of Baroda",
        "bank of baroda" to "Bank of Baroda",
        "sbi" to "State Bank of India",
        "state bank" to "State Bank of India",
        "state bank of india" to "State Bank of India",
        "hdfc" to "HDFC Bank",
        "hdfc bank" to "HDFC Bank",
        "icici" to "ICICI Bank",
        "icici bank" to "ICICI Bank",
        "axis" to "Axis Bank",
        "axis bank" to "Axis Bank",
        "kotak" to "Kotak Mahindra Bank",
        "kotak bank" to "Kotak Mahindra Bank",
        "kotak mahindra" to "Kotak Mahindra Bank",
        "pnb" to "Punjab National Bank",
        "canara" to "Canara Bank",
        "idfc" to "IDFC First Bank",
        "idfc first" to "IDFC First Bank",
        "idfc first bank" to "IDFC First Bank",
        "indusind" to "IndusInd Bank",
        "yes" to "Yes Bank",
        "yes bank" to "Yes Bank",
        "federal" to "Federal Bank",
        "union" to "Union Bank of India",
        "union bank" to "Union Bank of India",
        "ubi" to "Union Bank of India",
        "boi" to "Bank of India",
        "iob" to "Indian Overseas Bank",
        "uco" to "UCO Bank",
        "cbi" to "Central Bank of India",
        "indian bank" to "Indian Bank",
        "bom" to "Bank of Maharashtra",
        "mahabank" to "Bank of Maharashtra",
        "psb" to "Punjab & Sind Bank",
        "rbl" to "RBL Bank",
        "idbi" to "IDBI Bank",
        "sib" to "South Indian Bank",
        "kvb" to "Karur Vysya Bank",
        "cub" to "City Union Bank",
        "bandhan" to "Bandhan Bank",
        "au" to "AU Small Finance Bank",
        "au bank" to "AU Small Finance Bank",
        "equitas" to "Equitas Small Finance Bank",
        "ujjivan" to "Ujjivan Small Finance Bank",
        "utkarsh" to "Utkarsh Small Finance Bank",
        "fi" to "Fi Money",
        "fi money" to "Fi Money",
        "jupiter" to "Jupiter",
        "fampay" to "FamPay",
        "famx" to "FamPay",
        "fam" to "FamPay",
        "paytm" to "Paytm",
        "paytm bank" to "Paytm Payments Bank",
        "paytm payments bank" to "Paytm Payments Bank",
        "ppbl" to "Paytm Payments Bank",
        "airtel" to "Airtel Payments Bank",
        "airtel bank" to "Airtel Payments Bank",
        "jio" to "Jio Payments Bank",
        "ippb" to "India Post Payments Bank",
        "saraswat" to "Saraswat Bank",
        "cosmos" to "Cosmos Bank",
        "hsbc" to "HSBC Bank",
        "citi" to "Citi Bank",
        "citibank" to "Citi Bank",
        "citi bank" to "Citi Bank",
        "sc" to "Standard Chartered Bank",
        "stanchart" to "Standard Chartered Bank",
        "standard chartered" to "Standard Chartered Bank",
        "standard chartered bank" to "Standard Chartered Bank",
        "dbs" to "DBS Bank",
        "sbi card" to "SBI Card",
        "amex" to "American Express",
        "bobcard" to "BOBCARD",
        "bob card" to "BOBCARD",
        "j&k bank" to "Jammu & Kashmir Bank",
        "jkbank" to "Jammu & Kashmir Bank",
        "jana" to "Jana Small Finance Bank",
        "jana bank" to "Jana Small Finance Bank",
        "jana sfb" to "Jana Small Finance Bank",
        "jsfb" to "Jana Small Finance Bank",
        "fino" to "Fino Payments Bank",
        "fino bank" to "Fino Payments Bank",
        "finopb" to "Fino Payments Bank",
        "super.money" to "super.money",
        "supermoney" to "super.money",
        "supmon" to "super.money",
        "navi" to "Navi",
        "navi upi" to "Navi",
        "slice" to "Slice",
        "onecard" to "OneCard"
    )

    /**
     * Resolves any bank abbreviation, sender code, or full name to a canonical bank name.
     */
    fun normalize(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""

        val lower = trimmed.lowercase(Locale.ROOT)
        COMMON_ALIASES[lower]?.let { return it }

        // Check BankSmsPatterns by exact bankName (case-insensitive)
        BankSmsPatterns.ALL_PATTERNS.firstOrNull {
            it.bankName.equals(trimmed, ignoreCase = true) ||
                it.bankCode.equals(trimmed, ignoreCase = true)
        }?.let { return it.bankName }

        // Check BankSmsPatterns by sender or body keywords
        BankSmsPatterns.findBySender(trimmed)?.let { return it.bankName }
        BankSmsPatterns.findByBody(trimmed)?.let { return it.bankName }

        return trimmed
    }

    /**
     * Normalizes manual user input (e.g. "bob" -> canonical "Bank of Baroda", nickname "bob").
     * If the user already typed the canonical name, nickname stays null.
     */
    fun normalizeWithNickname(rawInput: String): NormalizedBankInput {
        val trimmed = rawInput.trim()
        val canonical = normalize(trimmed)
        val nickname = if (canonical.isNotEmpty() && !canonical.equals(trimmed, ignoreCase = true)) {
            trimmed
        } else {
            null
        }
        return NormalizedBankInput(
            canonicalBankName = canonical.ifEmpty { trimmed },
            suggestedNickname = nickname
        )
    }

    /**
     * Normalizes any raw mask or digits ("1234", "XX1234", "••1234", "567") to "••1234" / "••567" or "".
     */
    fun normalizeMask(rawMask: String?): String {
        val digits = rawMask?.filter { it.isDigit() }.orEmpty()
        if (digits.isEmpty()) return ""
        return if (digits.length >= 4) "••${digits.takeLast(4)}" else "••$digits"
    }

    /**
     * Extracts pure digits from a mask string.
     */
    fun maskDigits(mask: String?): String = mask?.filter { it.isDigit() }.orEmpty()
}
