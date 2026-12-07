package com.omkarnub.kanri.data.parser

import com.omkarnub.kanri.util.MoneyMath
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.regex.Pattern

enum class TransactionType {
    DEBIT,
    CREDIT
}

enum class SourceType {
    UPI,
    ATM,
    CARD,
    BANK_TRANSFER,
    UNKNOWN,
    WALLET_TRANSFER
}

data class ParsedTransaction(
    val type: TransactionType,
    val amount: Double,
    val sourceType: SourceType,
    val counterparty: String?,
    val bank: String?,
    val refNo: String?,
    val account: String?,
    val rawText: String,
    val timestamp: Long = System.currentTimeMillis(),
    val balance: Double? = null,
    val creditLimit: Double? = null,
    val isCard: Boolean = false,
    val isRefund: Boolean = false,
    val isTrustedSender: Boolean = true,
    val sender: String = "",
    val cardMask: String? = null,
    val isAccountFromCard: Boolean = false
)

object SmsParser {

    private val KNOWN_BANKS = mapOf(
        "SBI" to "State Bank of India",
        "BOB" to "Bank of Baroda",
        "BARODA" to "Bank of Baroda",
        "HDFC" to "HDFC Bank",
        "ICICI" to "ICICI Bank",
        "AXIS" to "Axis Bank",
        "KOTAK" to "Kotak Mahindra Bank",
        "PNB" to "Punjab National Bank",
        "CANARA" to "Canara Bank",
        "UNIONB" to "Union Bank of India",
        "BOI" to "Bank of India",
        "IDFC" to "IDFC First Bank",
        "YESBNK" to "Yes Bank",
        "INDUS" to "IndusInd Bank",
        "FEDBNK" to "Federal Bank",
        "RBLBNK" to "RBL Bank",
        "IDBI" to "IDBI Bank",
        "CENTBK" to "Central Bank of India",
        "UCO" to "UCO Bank",
        "MAHA" to "Bank of Maharashtra",
        "PAYTM" to "Paytm Payments Bank",
        "AIRTEL" to "Airtel Payments Bank",
        "JIO" to "Jio Payments Bank",
        "SRSWAT" to "Saraswat Bank",
        "COSMOS" to "Cosmos Bank",
        "FAMPAY" to "FamPay",
        "CRED" to "CRED",
        "ONECRD" to "OneCard",
        "SLICEC" to "Slice"
    )

    // Pre-compiled regexes for zero per-SMS compilation overhead
    private val BALANCE_PATTERN = Pattern.compile(
        """(?i)(?:avl(?:bl)?\s*(?:bal|amt|balance)|available\s*(?:bal|balance|limit)|a/c\s*bal|ac\s*bal|total\s*bal|clear\s*bal|bal(?:ance)?|updated\s*bal(?:ance)?|new\s*bal(?:ance)?|remaining\s*bal(?:ance)?)[\s:]+(?:(?:is\s+)?(?:rs\.?|inr\.?|₹)\s*[:.\-]?\s*)?([0-9,]+(?:\.\d{1,2})?)"""
    )

    private val CREDIT_LIMIT_PATTERN = Pattern.compile(
        """(?i)(?:available\s*credit\s*limit|avl\s*limit|available\s*limit|credit\s*limit)[\s:]+(?:(?:rs\.?|inr\.?|₹)\s*[:.\-]?\s*)?([0-9,]+(?:\.\d{1,2})?)"""
    )

    private val ACCOUNT_PATTERN = Pattern.compile(
        """(?i)\b(?:a/c|account|acct|acc|ac|card)\b(?:\s+no\.?:?)?(?:\s+ending\s+(?:in\s+|with\s+)?)?(?:\s+with)?[\s.*X\u2022-]*?(\d{3,6})"""
    )

    private val BANK_ACCOUNT_ONLY_PATTERN = Pattern.compile(
        """(?i)\b(?:a/c|account|acct|acc|ac)\b(?:\s+no\.?:?)?(?:\s+ending\s+(?:in\s+|with\s+)?)?(?:\s+with)?[\s.*X\u2022-]*?(\d{3,6})"""
    )

    private val CARD_MASK_PATTERN = Pattern.compile(
        """(?i)\bcard\b(?:\s+no\.?:?)?(?:\s+ending\s+(?:in\s+|with\s+)?)?(?:\s+with)?[\s.*X\u2022-]*?(\d{3,6})"""
    )

    private val DR_PATTERN = Pattern.compile(
        """(?i)(?:\bdr\.?\s+(?:from|by|for|with|of|to)\b|(?:rs\.?|inr\.?|₹)\s*[\d,]+(?:\.\d{1,2})?\s+(?:is\s+)?dr\.?\b|\bdr\.?\s*(?:by|for|with|of|:)?\s*(?:rs\.?|inr\.?|₹)\b|\b(?:a/c|ac|account)\b[^\n\r]*?\b(?:is\s+)?dr\.?\b|\bdr\s*:\s*(?:rs\.?|inr\.?|₹)?\s*[\d,]+)"""
    )

    private val CR_PATTERN = Pattern.compile(
        """(?i)(?:\bcr\.?\s+(?:to|in|by|for|with|of)\s+(?:your\s+)?(?:a/c|ac|account)\b|(?:rs\.?|inr\.?|₹)\s*[\d,]+(?:\.\d{1,2})?\s+(?:is\s+)?cr\.?\b|\bcr\.?\s*(?:by|for|with|of|:)?\s*(?:rs\.?|inr\.?|₹)\b|\b(?:a/c|ac|account)\b[^\n\r]*?\b(?:is\s+)?cr\.?\b|\bcr\s*:\s*(?:rs\.?|inr\.?|₹)?\s*[\d,]+)"""
    )

    private val USER_DEBITED_PATTERN_1 = Pattern.compile("""(?i)\bdebited\s+from\s+(?:a/c|ac|account)\b""")
    private val USER_DEBITED_PATTERN_2 = Pattern.compile("""(?i)\bdr\.?\s+from\s+(?:a/c|ac|account)\b""")
    private val USER_DEBITED_PATTERN_3 = Pattern.compile("""(?i)\b(?:a/c|ac|account)\b(?:\s+(?:no\.?|number|ending\s+(?:in|with)))?\s*[:\s]*[0-9*xX.-]*\s+(?:is\s+)?dr\.?\b""")
    private val USER_CREDITED_PATTERN_1 = Pattern.compile("""(?i)\bcr\.?\s+(?:to|in)\s+(?:your\s+)?(?:a/c|ac|account)\b""")
    private val USER_CREDITED_PATTERN_2 = Pattern.compile("""(?i)\b(?:a/c|ac|account)\b(?:\s+(?:no\.?|number|ending\s+(?:in|with)))?\s*[:\s]*[0-9*xX.-]*\s+(?:is\s+)?cr\.?\b""")

    private val OTP_CODE_PATTERN = Pattern.compile("""(?i)\b(?:otp|one[\s-]time\s+password|verification\s+code|security\s+code)\b.*\b\d{4,8}\b|\b\d{4,8}\b.*\b(?:otp|one[\s-]time\s+password|verification\s+code)\b""")
    private val FAILED_TXN_PATTERN = Pattern.compile(
        """(?i)\b(?:has\s+failed|was\s+failed|is\s+failed|txn\s+failed|transaction\s+failed|payment\s+failed|transfer\s+failed|failed\s+to\s+(?:transfer|pay|process|debit|credit)|unsuccessful|not\s+successful|could\s+not\s+be\s+(?:completed|processed)|declined|rejected|was\s+not\s+debited|not\s+debited|no\s+amount\s+(?:was\s+|has\s+been\s+)?debited)\b"""
    )

    private val VPA_STRIP_REGEX = Regex("""[A-Z0-9.\-_]+@[A-Z0-9.\-_]+""")
    private val POS_WORD_PATTERN = Pattern.compile("""\bpos\b""", Pattern.CASE_INSENSITIVE)
    private val UPI_VPA_PATTERN = Pattern.compile(
        """(?i)\b[a-z0-9.\-_]{2,}@(?!gmail\.com|yahoo\.|outlook\.|hotmail\.|[a-z0-9.\-]+\.(?:com|in|co\.in|org|net|edu|gov)\b)[a-z0-9]{2,}\b"""
    )
    private val KNOWN_BANK_WORD_REGEXES = KNOWN_BANKS.keys.associateWith { code ->
        Regex("""\b${Regex.escape(code)}\b""")
    }

    private val AMOUNT_PREFIX_PATTERN = Pattern.compile(
        """(?i)(?:Rs\.?|INR\.?|₹)\s*[:.\-]?\s*([\d,]+(?:\.\d{1,2})?)"""
    )
    private val AMOUNT_VERB_PATTERN = Pattern.compile(
        """(?i)(?:debited|credited|withdrawn|spent|paid|sent|received|transferred|deducted)\s+(?:by|for|with|of)\s*(?:Rs\.?|INR\.?|₹)?\s*[:.\-]?\s*([0-9,]+(?:\.\d{1,2})?)"""
    )
    private val AMOUNT_SUFFIX_PATTERN = Pattern.compile(
        """(?i)([\d,]+(?:\.\d{1,2})?)\s*(?:Rs\.?|INR|₹)\b"""
    )

    private val REF_NO_PATTERN = Pattern.compile(
        """(?i)\b(?:UPI\s+Ref(?:\s*no\.?)?|UPI\s*[:/]|Ref(?:\s*no\.?|\.)?|UTR|Txn\s*ID|Transaction\s*ID|RRN)\b\s*[:#./-]?\s*([0-9a-zA-Z]{6,25})"""
    )

    private val NUM_DATE_PATTERN = Pattern.compile(
        """(?i)\b(\d{1,2})[-/](\d{1,2})[-/](\d{2,4})(?:(?:\s+at|\s*,)?\s+(\d{1,2}):(\d{2})(?::(\d{2}))?(?:\s*(AM|PM))?)?\b"""
    )
    private val YEAR_FIRST_DATE_PATTERN = Pattern.compile(
        """(?i)\b(\d{4})[:\-/](\d{1,2})[:\-/](\d{1,2})(?:(?:\s+at|\s*,)?\s+(\d{1,2}):(\d{2})(?::(\d{2}))?(?:\s*(AM|PM))?)?\b"""
    )
    private val ALPHA_DATE_PATTERN = Pattern.compile(
        """(?i)\b(\d{1,2})[-/\s]?(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*[-/\s]?(\d{2,4})?(?:(?:\s+at|\s*,)?\s+(\d{1,2}):(\d{2})(?::(\d{2}))?(?:\s*(AM|PM))?)?\b"""
    )

    private val ATM_TID_PATTERN = Pattern.compile("""(?i)at\s+ATM\s+(?:TID\s+)?([A-Za-z0-9]+)""")
    private val ATM_LOC_PATTERN = Pattern.compile("""(?i)at\s+ATM\s+([A-Za-z0-9\s]+?)(?:\s+Ref|\s+Avl|\s*\.|$)""")
    private val VPA_DISPLAY_PATTERN = Pattern.compile("""(?i)VPA\s+([^@\s]+@[^\s]+)\s*\(([^)]+)\)""")

    private const val COUNTERPARTY_DELIMITER =
        """(?=\s+(?:on|via|ref|refno|upi|using|from|order|purchase|avl|avail|bal|balance|clear\s+bal|total\s+bal|a\/c|acct|txn|utr|rrn|\()|\.\s+|\s*[\.,;]|$)"""

    private val COUNTERPARTY_PATTERNS = listOf(
        Pattern.compile("""(?:\bCr\.?\s+to|\bDr\.?\s+to)\s+(?!A/C|A\/c|Account|ac\b)([A-Za-z0-9.\-_@]+(?:\s+[A-Za-z0-9.\-_&']+)*?)$COUNTERPARTY_DELIMITER""", Pattern.CASE_INSENSITIVE),
        Pattern.compile("""(?:\bCr\.?\s+from|\bDr\.?\s+from)\s+(?!A/C|A\/c|Account|ac\b)([A-Za-z0-9.\-_@]+(?:\s+[A-Za-z0-9.\-_&']+)*?)$COUNTERPARTY_DELIMITER""", Pattern.CASE_INSENSITIVE),
        Pattern.compile("""(?:Info:\s*UPI\/|Info:\s*)([A-Za-z0-9.\-_&']+(?:\s+[A-Za-z0-9.\-_&']+)*?)$COUNTERPARTY_DELIMITER""", Pattern.CASE_INSENSITIVE),
        Pattern.compile("""(?:by\s+transfer\s+to|transfer\s+to)\s+([A-Za-z0-9.\-_@]+(?:\s+[A-Za-z0-9.\-_&']+)*?)$COUNTERPARTY_DELIMITER""", Pattern.CASE_INSENSITIVE),
        Pattern.compile("""(?:trf\s+to|towards\s+|paid\s+to|to\s+(?:VPA\s+)?|to\s+)([A-Za-z0-9.\-_@]+(?:\s+[A-Za-z0-9.\-_&']+)*?)$COUNTERPARTY_DELIMITER""", Pattern.CASE_INSENSITIVE),
        Pattern.compile("""(?:Transferred\s+to\s+)([A-Za-z0-9.\-_&']+(?:\s+[A-Za-z0-9.\-_&']+)*?)$COUNTERPARTY_DELIMITER""", Pattern.CASE_INSENSITIVE),
        Pattern.compile("""(?:refund\s+for|for\s+)([A-Za-z0-9.\-_@]+(?:\s+[A-Za-z0-9.\-_&']+)*?)$COUNTERPARTY_DELIMITER""", Pattern.CASE_INSENSITIVE),
        Pattern.compile("""(?:by\s+transfer\s+from|transfer\s+from|from\s+)(?!A/C|A\/c|Account|ac\b)([A-Za-z0-9.\-_@]+(?:\s+[A-Za-z0-9.\-_&']+)*?)$COUNTERPARTY_DELIMITER""", Pattern.CASE_INSENSITIVE),
        Pattern.compile("""(?:by\s+(?!Rs|INR|₹|\d))([A-Za-z0-9.\-_&']+(?:\s+[A-Za-z0-9.\-_&']+)*?)$COUNTERPARTY_DELIMITER""", Pattern.CASE_INSENSITIVE),
        Pattern.compile("""at\s+([A-Za-z0-9.\-_&']+(?:\s+[A-Za-z0-9.\-_&']+)*?)$COUNTERPARTY_DELIMITER""", Pattern.CASE_INSENSITIVE)
    )

    private val SENTENCE_SPLIT_REGEX = Regex("""\.\s+""")
    private val COUNTERPARTY_NOISE_REGEX = Regex(
        """(?i)(?:[.,\s]+|^)(?:avl(?:[\s.]*bal(?:ance)?)?|available\s+bal(?:ance)?|avail\s+bal|clear\s+bal|total\s+bal|a\/c\s+bal|bal(?:ance)?[\s:]*(?:rs|inr|₹|\d)|limit|lmt|a\/c\b|acct\b|ref(?:[\s.]*no)?|rrn\b|utr\b|txn(?:\s*id)?|upi\s+ref|on\s+\d{1,2}[-/]|at\s+\d{1,2}:\d{2})\b.*$"""
    )

    fun parse(body: String, sender: String? = null, timestamp: Long = System.currentTimeMillis()): ParsedTransaction? {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return null

        // 1. Strict Negative Filtering (Ignore OTP, payment requests, bills due, pre-approved loans, mandates, failed txns)
        if (isNonTransactional(trimmed)) return null

        // 2. Transaction Type Detection (Debit vs Credit vs Refund)
        val type = detectTransactionType(trimmed) ?: return null
        val isRefund = detectIsRefund(trimmed)

        // 3. Balance and Limit Extraction (Disambiguate by stripping balance/limit spans before extracting amount)
        val balance = extractBalance(trimmed)
        val creditLimit = extractCreditLimit(trimmed)

        // 4. Amount Extraction
        val amount = extractAmount(trimmed, balance, creditLimit) ?: return null

        // 5. Metadata Extraction
        val sourceType = detectSourceType(trimmed)
        val isCard = sourceType == SourceType.CARD || trimmed.contains("Card", ignoreCase = true)
        val bank = detectBank(trimmed, sender)?.let {
            com.omkarnub.kanri.data.wallet.BankNameNormalizer.normalize(it).ifBlank { it }
        }
        val refNo = extractRefNo(trimmed)
        val bankAccountOnly = extractBankAccountOnly(trimmed)
        val cardMask = extractCardMask(trimmed)
        val account = bankAccountOnly ?: cardMask
        val isAccountFromCard = bankAccountOnly == null && cardMask != null
        val counterparty = extractCounterparty(trimmed, sourceType)
        val resolvedTimestamp = extractTimestamp(trimmed, timestamp)

        val isTrusted = sender.isNullOrBlank() || BankSmsPatterns.isTrustedSender(sender)

        return ParsedTransaction(
            type = type,
            amount = amount,
            sourceType = sourceType,
            counterparty = counterparty,
            bank = bank,
            refNo = refNo,
            account = account,
            rawText = trimmed,
            timestamp = resolvedTimestamp,
            balance = balance,
            creditLimit = creditLimit,
            isCard = isCard,
            isRefund = isRefund,
            isTrustedSender = isTrusted,
            sender = sender ?: "",
            cardMask = cardMask,
            isAccountFromCard = isAccountFromCard
        )
    }

    private fun detectIsRefund(body: String): Boolean {
        val lower = body.lowercase()
        return lower.contains("refunded to") ||
                lower.contains("refund of") ||
                lower.contains("refund for") ||
                lower.contains("refund processed") ||
                lower.contains("credited back") ||
                lower.contains("has been reversed") ||
                lower.contains("is reversed") ||
                lower.contains("reversal of") ||
                (lower.contains("reversal") && lower.contains("credited"))
    }

    private fun detectTransactionType(body: String): TransactionType? {
        val lower = body.lowercase()

        // 1. Reversals & Refunds are always credited to user
        if (detectIsRefund(body)) {
            return TransactionType.CREDIT
        }

        // Exclude disclaimers like "will be automatically reversed within 48 hours"
        val isActualReversal = (lower.contains("reversed") || lower.contains("reversal")) &&
                !lower.contains("will be") &&
                !lower.contains("in case") &&
                !lower.contains("if not") &&
                !lower.contains("if debited")

        if (isActualReversal) {
            return TransactionType.CREDIT
        }

        val hasDrPattern = DR_PATTERN.matcher(body).find()
        val hasCrPattern = CR_PATTERN.matcher(body).find()

        val isDebit = hasDrPattern ||
                lower.contains("debited") ||
                lower.contains("auto-debited") ||
                lower.contains("autodebited") ||
                lower.contains("withdrawn") ||
                lower.contains("withdrew") ||
                lower.contains("spent") ||
                lower.contains("sent rs") ||
                lower.contains("sent inr") ||
                lower.contains("sent ₹") ||
                lower.contains("sent to") ||
                lower.contains("you sent") ||
                lower.contains("money sent") ||
                lower.contains("transferred rs") ||
                lower.contains("transferred inr") ||
                lower.contains("transferred ₹") ||
                (lower.contains("paid rs") && !lower.contains("fampaid")) ||
                (lower.contains("paid inr") && !lower.contains("fampaid")) ||
                (lower.contains("paid ₹") && !lower.contains("fampaid")) ||
                (lower.contains("paid to") && !lower.contains("fampaid")) ||
                (lower.startsWith("paid ") && !lower.contains("fampaid")) ||
                lower.contains("paying to") ||
                lower.contains("deducted") ||
                lower.contains("purchase of") ||
                lower.contains("used at") ||
                lower.contains("charged")

        val isCredit = hasCrPattern ||
                lower.contains("credited") ||
                lower.contains("deposited") ||
                lower.contains("received rs") ||
                lower.contains("received inr") ||
                lower.contains("received ₹") ||
                lower.contains("received from") ||
                lower.contains("you received") ||
                lower.contains("money received") ||
                lower.contains("salary credited") ||
                lower.contains("cashback received") ||
                lower.contains("added to your account") ||
                lower.contains("added to a/c") ||
                lower.contains("fampaid") ||
                lower.contains("#fampaid") ||
                lower.contains("you got") ||
                lower.contains("sent you") ||
                lower.contains("sent to you") ||
                lower.contains("paid you")

        return when {
            isDebit && isCredit -> {
                val userAccountDebited = lower.contains("debited from your") ||
                    lower.contains("debited from a/c") ||
                    lower.contains("debited from account") ||
                    lower.contains("debited from ac") ||
                    lower.contains("a/c is debited") ||
                    lower.contains("a/c debited") ||
                    lower.contains("is debited for") ||
                    lower.contains("debited with") ||
                    lower.contains("debited for") ||
                    lower.contains("account debited") ||
                    USER_DEBITED_PATTERN_1.matcher(body).find() ||
                    USER_DEBITED_PATTERN_2.matcher(body).find() ||
                    USER_DEBITED_PATTERN_3.matcher(body).find()

                val userAccountCredited = lower.contains("credited to your") ||
                    lower.contains("credited to a/c") ||
                    lower.contains("credited to account") ||
                    lower.contains("credited to ac") ||
                    lower.contains("a/c is credited") ||
                    lower.contains("a/c credited") ||
                    lower.contains("credited with") ||
                    lower.contains("fampaid") ||
                    lower.contains("sent you") ||
                    USER_CREDITED_PATTERN_1.matcher(body).find() ||
                    USER_CREDITED_PATTERN_2.matcher(body).find()

                when {
                    userAccountDebited && !userAccountCredited -> TransactionType.DEBIT
                    userAccountCredited && !userAccountDebited -> TransactionType.CREDIT
                    userAccountDebited -> TransactionType.DEBIT
                    else -> TransactionType.DEBIT
                }
            }
            isDebit -> TransactionType.DEBIT
            isCredit -> TransactionType.CREDIT
            else -> null
        }
    }

    private fun isNonTransactional(body: String): Boolean {
        val lower = body.lowercase()

        // 1. Declined, failed, rejected, or explicitly "not debited" alerts
        // Note: Failed UPI SMS often say "If debited, it will be reversed within 3 days" -> MUST still be rejected!
        if (FAILED_TXN_PATTERN.matcher(body).find()) {
            val isActualRefundOfFailed = detectIsRefund(body) &&
                    !lower.contains("will be reversed") &&
                    !lower.contains("will be refunded") &&
                    !lower.contains("if debited")
            if (!isActualRefundOfFailed) {
                return true
            }
        }

        // 1b. Collect requests & payment requests from strangers/scammers
        if (lower.contains("requested") || lower.contains("request from") || lower.contains("payment request") || lower.contains("collect request")) {
            if (!lower.contains("debited") && !lower.contains("credited")) {
                return true
            }
        }

        // 2. OTP or login authentication messages
        if (OTP_CODE_PATTERN.matcher(body).find()) {
            return true
        }
        val hasOtp = lower.contains("otp") ||
                lower.contains("one time password") ||
                lower.contains("verification code") ||
                lower.contains("security code") ||
                lower.contains("login pin") ||
                lower.contains("secret code") ||
                lower.contains("do not share with anyone")

        if (hasOtp && !lower.contains("debited") && !lower.contains("credited") && !lower.contains("withdrawn")) {
            return true
        }

        // 3. Payment Request & Collect Request Messages
        val isPaymentRequest = lower.contains("has requested") ||
                lower.contains("payment request") ||
                lower.contains("collect request") ||
                lower.contains("requesting payment") ||
                lower.contains("requested money") ||
                lower.contains("request to pay") ||
                lower.contains("requests rs") ||
                lower.contains("approve payment") ||
                lower.contains("ignore if already paid")

        if (isPaymentRequest) return true

        // 4. Credit Card Bill Due & Minimum Amount Due Reminders
        val isBillReminder = (lower.contains("is due") ||
                lower.contains("bill due") ||
                lower.contains("payment due") ||
                lower.contains("min amount due") ||
                lower.contains("minimum amount due") ||
                lower.contains("min due") ||
                lower.contains("minimum due") ||
                lower.contains("total due") ||
                lower.contains("is overdue") ||
                lower.contains("in arrears") ||
                lower.contains("pls pay min") ||
                (lower.contains("pay by") && lower.contains("due"))) &&
                !lower.contains("debited") && !lower.contains("withdrawn") && !lower.contains("credited")

        if (isBillReminder) return true

        // 5. Mandate & Subscription Creation / Future Scheduled Debits or Credits
        val isMandateAlert = (lower.contains("e-mandate") ||
                lower.contains("upi-mandate") ||
                (lower.contains("mandate") && (lower.contains("created") || lower.contains("set for") || lower.contains("registered")))) &&
                !lower.contains("debited") && !lower.contains("withdrawn") && !lower.contains("credited")

        if (isMandateAlert) return true

        val isFutureDebit = (lower.contains("will be debited") ||
                lower.contains("will be auto-debited") ||
                lower.contains("will be autodebited") ||
                lower.contains("to be debited")) &&
                !lower.contains("has been debited") && !lower.contains("is debited")
        if (isFutureDebit) return true

        val isFutureCredit = (lower.contains("will be credited") ||
                lower.contains("to be credited") ||
                lower.contains("will be refunded")) &&
                !lower.contains("has been credited") && !lower.contains("is credited") && !lower.contains("debited")
        if (isFutureCredit) return true

        // 6. E-Statements
        if ((lower.contains("e-statement") || lower.contains("statement of your") || lower.contains("stmt")) &&
            !lower.contains("debited") && !lower.contains("credited") && !lower.contains("withdrawn")
        ) {
            return true
        }

        // 7. Promotional / Loans / Marketing / Cashback Offers
        if (lower.contains("pre-approved loan") ||
            lower.contains("pre-approved personal loan") ||
            lower.contains("apply now") ||
            lower.contains("win cash") ||
            lower.contains("cashback offer") ||
            lower.contains("cashback offers") ||
            lower.contains("get cashback") ||
            lower.contains("earn cashback") ||
            lower.contains("avail cashback") ||
            lower.contains("win cashback") ||
            lower.contains("claim cashback") ||
            lower.contains("unlock cashback") ||
            lower.contains("flat cashback") ||
            lower.contains("cashback awaits") ||
            lower.contains("cashback on ") ||
            lower.contains("cashback for you") ||
            lower.contains("spin & win") ||
            lower.contains("scratch card awaits") ||
            lower.contains("use coupon") ||
            lower.contains("use code") ||
            lower.contains("promo code") ||
            lower.contains("coupon code") ||
            lower.contains("up to ₹") ||
            lower.contains("upto ₹") ||
            lower.contains("flat ₹") ||
            lower.contains("flat rs") ||
            lower.contains("congratulations! you are eligible")
        ) {
            return true
        }

        // 8. Account Opening Confirmation
        if (lower.contains("we are pleased to inform that") || lower.contains("account has been opened")) {
            return true
        }

        return false
    }

    private fun detectBank(body: String, sender: String?): String? {
        if (!sender.isNullOrBlank()) {
            val matchedBank = BankSmsPatterns.findBySender(sender)
            if (matchedBank != null) {
                return matchedBank.bankName
            }
        }

        val matchedByBody = BankSmsPatterns.findByBody(body)
        if (matchedByBody != null) {
            return matchedByBody.bankName
        }

        val bodyWithoutVpa = body.uppercase().replace(VPA_STRIP_REGEX, " ")
        for ((code, name) in KNOWN_BANKS) {
            if (bodyWithoutVpa.contains("$code BANK") || bodyWithoutVpa.contains("BANK OF $code") || bodyWithoutVpa.contains(" $code ")) {
                return name
            }
        }
        for ((code, name) in KNOWN_BANKS) {
            val regex = KNOWN_BANK_WORD_REGEXES[code] ?: continue
            if (regex.containsMatchIn(bodyWithoutVpa)) {
                return name
            }
        }
        return null
    }

    private fun detectSourceType(body: String): SourceType {
        val lower = body.lowercase()
        val hasUpiVpa = UPI_VPA_PATTERN.matcher(body).find()
        return when {
            lower.contains("atm") || lower.contains("cash withdrawal") || lower.contains("cash wdl") -> SourceType.ATM
            lower.contains("upi") || lower.contains("vpa") || hasUpiVpa || lower.contains("gpay") || lower.contains("phonepe") || lower.contains("bhim") -> SourceType.UPI
            lower.contains("credit card") || lower.contains("debit card") || lower.contains("spent") || lower.contains("card ending") || POS_WORD_PATTERN.matcher(body).find() || lower.contains("swipe") -> SourceType.CARD
            lower.contains("imps") || lower.contains("neft") || lower.contains("rtgs") || lower.contains("netbanking") || lower.contains("inb") || lower.contains("fund transfer") -> SourceType.BANK_TRANSFER
            else -> SourceType.UNKNOWN
        }
    }

    fun extractBalance(body: String): Double? {
        val m = BALANCE_PATTERN.matcher(body)
        if (m.find()) {
            return parseAmount(m.group(1))
        }
        return null
    }

    fun extractCreditLimit(body: String): Double? {
        val m = CREDIT_LIMIT_PATTERN.matcher(body)
        if (m.find()) {
            return parseAmount(m.group(1))
        }
        return null
    }

    private fun extractAmount(body: String, balance: Double?, creditLimit: Double?): Double? {
        // Strip balance and credit-limit clauses by span so equal-value balances (e.g. spent 500, bal 500)
        // never suppress the real transaction amount or leak into amount matching.
        val bodyWithoutBalances = CREDIT_LIMIT_PATTERN.matcher(
            BALANCE_PATTERN.matcher(body).replaceAll(" ")
        ).replaceAll(" ")

        // Pattern 1: Explicit currency symbol prefix (Rs. / INR / ₹)
        val m1 = AMOUNT_PREFIX_PATTERN.matcher(bodyWithoutBalances)
        while (m1.find()) {
            val amt = parseAmount(m1.group(1))
            if (amt != null && amt > 0.0) {
                return amt
            }
        }

        // Pattern 2: Verb-coupled without currency (e.g. "debited by 500.00")
        val vm = AMOUNT_VERB_PATTERN.matcher(bodyWithoutBalances)
        while (vm.find()) {
            val amt = parseAmount(vm.group(1))
            if (amt != null && amt > 0.0) {
                return amt
            }
        }

        // Pattern 3: Trailing currency symbol (e.g. "500.00 Rs" or "250 INR")
        val m3 = AMOUNT_SUFFIX_PATTERN.matcher(bodyWithoutBalances)
        while (m3.find()) {
            val amt = parseAmount(m3.group(1))
            if (amt != null && amt > 0.0) {
                return amt
            }
        }

        // Fallback on original body if stripping removed everything (rare malformed SMS)
        val fallbackMatcher = AMOUNT_PREFIX_PATTERN.matcher(body)
        while (fallbackMatcher.find()) {
            val amt = parseAmount(fallbackMatcher.group(1))
            if (amt != null && amt > 0.0 && amt != balance && amt != creditLimit) {
                return amt
            }
        }

        return null
    }

    fun extractRefNo(body: String): String? {
        val matcher = REF_NO_PATTERN.matcher(body)
        while (matcher.find()) {
            val candidate = matcher.group(1) ?: continue
            // Real UTR / RRN / UPI Ref IDs always contain at least 4 digits (avoids capturing words like "number")
            if (candidate.count { it.isDigit() } >= 4) {
                return candidate
            }
        }
        return null
    }

    /**
     * Extracts explicit transaction date/time from SMS text using strict java.time validation
     * (preventing lenient Calendar rollovers like Feb 30 -> Mar 2) and supporting AM/PM times.
     */
    fun extractTimestamp(body: String, fallback: Long = System.currentTimeMillis()): Long {
        val zone = ZoneId.systemDefault()
        val fallbackDt = Instant.ofEpochMilli(fallback).atZone(zone).toLocalDateTime()

        fun buildEpochMillis(
            year: Int,
            month: Int,
            day: Int,
            rawHour: Int?,
            rawMin: Int?,
            rawSec: Int?,
            amPm: String?
        ): Long? {
            if (year !in 2015..2050 || month !in 1..12 || day !in 1..31) return null
            val date = try {
                LocalDate.of(year, month, day)
            } catch (_: Exception) {
                return null
            }
            val isToday = date == fallbackDt.toLocalDate()
            var hour = rawHour ?: if (isToday) fallbackDt.hour else 12
            val min = rawMin ?: if (isToday) fallbackDt.minute else 0
            val sec = rawSec ?: if (isToday) fallbackDt.second else 0

            if (!amPm.isNullOrBlank() && rawHour != null) {
                when (amPm.uppercase()) {
                    "PM" -> if (hour in 1..11) hour += 12
                    "AM" -> if (hour == 12) hour = 0
                }
            }
            if (hour !in 0..23 || min !in 0..59 || sec !in 0..59) return null
            return LocalDateTime.of(date.year, date.monthValue, date.dayOfMonth, hour, min, sec)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        }

        // Pattern 1: dd-MM-yyyy / dd/MM/yy with optional HH:mm[:ss] [AM|PM]
        val nm = NUM_DATE_PATTERN.matcher(body)
        if (nm.find()) {
            val day = nm.group(1)?.toIntOrNull()
            val month = nm.group(2)?.toIntOrNull()
            val rawYear = nm.group(3)?.toIntOrNull()
            if (day != null && month != null && rawYear != null) {
                val year = if (rawYear < 100) rawYear + 2000 else rawYear
                buildEpochMillis(
                    year, month, day,
                    nm.group(4)?.toIntOrNull(),
                    nm.group(5)?.toIntOrNull(),
                    nm.group(6)?.toIntOrNull(),
                    nm.group(7)
                )?.let { return it }
            }
        }

        // Pattern 1b: yyyy-MM-dd / yyyy:MM:dd
        val ym = YEAR_FIRST_DATE_PATTERN.matcher(body)
        if (ym.find()) {
            val year = ym.group(1)?.toIntOrNull()
            val month = ym.group(2)?.toIntOrNull()
            val day = ym.group(3)?.toIntOrNull()
            if (year != null && month != null && day != null) {
                buildEpochMillis(
                    year, month, day,
                    ym.group(4)?.toIntOrNull(),
                    ym.group(5)?.toIntOrNull(),
                    ym.group(6)?.toIntOrNull(),
                    ym.group(7)
                )?.let { return it }
            }
        }

        // Pattern 2: 15Sep26, 15-Sep-2026, 15 Sep 2026 [at HH:mm AM/PM]
        val am = ALPHA_DATE_PATTERN.matcher(body)
        if (am.find()) {
            val day = am.group(1)?.toIntOrNull()
            val monthStr = am.group(2)?.lowercase()
            val month = when (monthStr) {
                "jan" -> 1; "feb" -> 2; "mar" -> 3; "apr" -> 4
                "may" -> 5; "jun" -> 6; "jul" -> 7; "aug" -> 8
                "sep" -> 9; "oct" -> 10; "nov" -> 11; "dec" -> 12
                else -> null
            }
            val rawYear = am.group(3)?.toIntOrNull() ?: fallbackDt.year
            val year = if (rawYear < 100) rawYear + 2000 else rawYear
            if (day != null && month != null) {
                buildEpochMillis(
                    year, month, day,
                    am.group(4)?.toIntOrNull(),
                    am.group(5)?.toIntOrNull(),
                    am.group(6)?.toIntOrNull(),
                    am.group(7)
                )?.let { return it }
            }
        }

        return fallback
    }

    fun extractAccount(body: String): String? {
        return extractMaskWithPattern(body, ACCOUNT_PATTERN)
    }

    fun extractBankAccountOnly(body: String): String? {
        return extractMaskWithPattern(body, BANK_ACCOUNT_ONLY_PATTERN)
    }

    fun extractCardMask(body: String): String? {
        return extractMaskWithPattern(body, CARD_MASK_PATTERN)
    }

    private fun extractMaskWithPattern(body: String, pattern: Pattern): String? {
        val bounded = if (body.length > 350) body.take(350) else body
        val matcher = pattern.matcher(bounded)
        if (matcher.find()) {
            val digits = matcher.group(1)?.trim() ?: return null
            val cleanDigits = digits.filter { it.isDigit() }
            if (cleanDigits.isEmpty()) return null
            return if (cleanDigits.length >= 4) "••" + cleanDigits.takeLast(4) else "••$cleanDigits"
        }
        return null
    }

    private fun extractCounterparty(body: String, sourceType: SourceType): String? {
        if (sourceType == SourceType.ATM) {
            val tidMatcher = ATM_TID_PATTERN.matcher(body)
            if (tidMatcher.find()) {
                return "ATM TID ${tidMatcher.group(1)}"
            }
            val locMatcher = ATM_LOC_PATTERN.matcher(body)
            if (locMatcher.find()) {
                val loc = locMatcher.group(1)?.trim() ?: ""
                return if (loc.isNotEmpty()) "ATM $loc" else "ATM"
            }
            return "ATM"
        }

        val vpaDisplayMatcher = VPA_DISPLAY_PATTERN.matcher(body)
        if (vpaDisplayMatcher.find()) {
            val vpa = vpaDisplayMatcher.group(1)
            val insideParens = vpaDisplayMatcher.group(2)?.trim()
            val lowerParens = insideParens?.lowercase() ?: ""
            val isReferenceInParens = lowerParens.contains("ref") ||
                    lowerParens.contains("upi") ||
                    lowerParens.contains("rrn") ||
                    lowerParens.contains("txn") ||
                    (insideParens != null && insideParens.count { it.isDigit() } >= 6)

            if (!isReferenceInParens && !insideParens.isNullOrBlank()) {
                val rawName = cleanCounterparty(insideParens)
                if (isValidCounterparty(rawName)) {
                    return rawName
                }
            } else if (!vpa.isNullOrBlank()) {
                return cleanCounterparty(vpa)
            }
        }

        for (pattern in COUNTERPARTY_PATTERNS) {
            val matcher = pattern.matcher(body)
            if (matcher.find()) {
                val candidate = cleanCounterparty(matcher.group(1))
                if (isValidCounterparty(candidate)) {
                    return candidate
                }
            }
        }

        return null
    }

    private fun isValidCounterparty(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val lower = name.lowercase().trim()
        val junkKeywords = setOf("atm", "upi", "inr", "rs", "bank", "account", "a/c", "card", "transaction", "payment", "customer", "dear")
        if (junkKeywords.contains(lower)) return false
        if (lower.startsWith("rs") || lower.startsWith("inr") || lower.startsWith("₹")) return false
        if (name.all { it.isDigit() || it == '-' || it == '.' }) return false
        return true
    }

    private fun parseAmount(str: String?): Double? {
        val paise = MoneyMath.parseToPaise(str) ?: return null
        return MoneyMath.fromPaise(paise)
    }

    private fun cleanCounterparty(party: String?): String? {
        if (party == null) return null
        var cleaned = party.trim()

        val removePrefixes = listOf(
            "Cr. to ", "Cr to ", "Dr. to ", "Dr to ", "Cr. from ", "Cr from ", "Dr. from ", "Dr from ",
            "to ", "from ", "VPA ", "vpa ", "by transfer to ", "transfer to ", "by transfer from ", "transfer from ", "by ",
            "through UPI from ", "through UPI to ", "UPI/", "UPI-", "POS/", "ECOM/", "INB/", "NEFT/", "IMPS/"
        )
        for (prefix in removePrefixes) {
            if (cleaned.startsWith(prefix, ignoreCase = true)) {
                cleaned = cleaned.substring(prefix.length).trim()
            }
        }

        if (cleaned.contains(". ")) {
            val parts = cleaned.split(SENTENCE_SPLIT_REGEX)
            if (parts.isNotEmpty() && parts[0].isNotBlank()) {
                val candidate = parts[0].trim()
                if (isValidCounterparty(candidate)) {
                    cleaned = candidate
                }
            }
        }

        cleaned = cleaned.replace(COUNTERPARTY_NOISE_REGEX, "").trim()

        if (cleaned.contains("/")) {
            val segments = cleaned.split("/")
            val validSeg = segments.firstOrNull { isValidCounterparty(it) && !it.contains("@") }
            if (validSeg != null) {
                cleaned = validSeg.trim()
            }
        }

        val corporateSuffixes = listOf(" Pvt Ltd", " Private Limited", " Pvt. Ltd.", " LLP", " Ltd.", " Ltd")
        for (suffix in corporateSuffixes) {
            if (cleaned.endsWith(suffix, ignoreCase = true)) {
                cleaned = cleaned.substring(0, cleaned.length - suffix.length).trim()
            }
        }

        cleaned = cleaned.trimEnd('.', ',', '(', ')', ';', ':')

        return cleaned.ifEmpty { null }
    }
}
