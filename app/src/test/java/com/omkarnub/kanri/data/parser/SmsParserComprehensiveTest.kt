package com.omkarnub.kanri.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class SmsParserComprehensiveTest {

    data class SmsCase(
        val id: String,
        val sender: String,
        val body: String,
        val expectedType: TransactionType?, // null => must be ignored
        val expectedAmount: Double? = null,
        val expectedSource: SourceType? = null,
        val expectedBankContains: String? = null,
        val expectedRefund: Boolean = false
    )

    private val realWorldCases = listOf(
        // --- SBI (1..6) ---
        SmsCase("SBI_UPI_DEBIT", "VM-SBIUPI-S", "Dear UPI user A/C X1234 debited by 245.50 on date 05Dec26 trf to ZOMATO Refno 412345678901. If not u? call 1800111109 -SBI", TransactionType.DEBIT, 245.50, SourceType.UPI, "State Bank of India"),
        SmsCase("SBI_UPI_CREDIT", "AD-SBIUPI-S", "Your A/C XXXXX5678 has been credited with Rs.1,500.00 on 04-12-2026 by transfer from RAHUL SHARMA (UPI Ref No 412398765432) -SBI", TransactionType.CREDIT, 1500.00, SourceType.UPI, "State Bank of India"),
        SmsCase("SBI_ATM_WDL", "VM-ATMSBI-S", "Dear SBI Customer, Rs. 5,000.00 withdrawn at ATM TID S1AB0042 from A/c XX1234 on 03-12-26. Avl Bal Rs. 24,500.75", TransactionType.DEBIT, 5000.00, SourceType.ATM, "State Bank of India"),
        SmsCase("SBI_NEFT_CREDIT", "VM-SBIINB-S", "Your A/c XX4321 is credited with INR 65,000.00 on 01-12-2026 via NEFT from ACME TECH PVT LTD UTR SBIN226335001234", TransactionType.CREDIT, 65000.00, SourceType.BANK_TRANSFER, "State Bank of India"),
        SmsCase("SBI_CARD_SPENT", "VM-SBICRD-S", "Rs.1,299.00 spent on your SBI Credit Card ending 9087 at AMAZON INDIA on 02-12-26. Avl Credit Limit Rs. 88,701.00", TransactionType.DEBIT, 1299.00, SourceType.CARD, "SBI Card"),
        SmsCase("SBI_EQUAL_BAL", "VM-SBISMS-S", "A/c XX1234 debited by Rs 500.00 on 05-12-26 to SWIGGY. Avl Bal Rs 500.00 -SBI", TransactionType.DEBIT, 500.00, null, "State Bank of India"),

        // --- HDFC (7..12) ---
        SmsCase("HDFC_UPI_DEBIT", "AD-HDFCBK-S", "Sent Rs.180.00 From HDFC Bank A/C *4567 To swiggy@icici On 05/12/26 Ref 433912345678", TransactionType.DEBIT, 180.00, SourceType.UPI, "HDFC Bank"),
        SmsCase("HDFC_UPI_CREDIT", "VM-HDFCBK-S", "Rs.2,500.00 credited to HDFC Bank A/c XX4567 on 04-12-26 from VPA priya@okhdfcbank (UPI Ref No 433812345678)", TransactionType.CREDIT, 2500.00, SourceType.UPI, "HDFC Bank"),
        SmsCase("HDFC_CARD_EMAIL_NOT_UPI", "VM-HDFCBK-S", "Spent Rs.3,499.00 on HDFC Bank Credit Card XX7788 at CROMA on 04-12-26. For help email support@hdfcbank.com", TransactionType.DEBIT, 3499.00, SourceType.CARD, "HDFC Bank"),
        SmsCase("HDFC_IMPS_DEBIT", "VM-HDFCBK-S", "INR 12,000.00 debited from HDFC Bank A/c XX4567 on 03-12-26 via IMPS to LANDLORD Ref 433700112233. Avl bal: INR 45,210.50", TransactionType.DEBIT, 12000.00, SourceType.BANK_TRANSFER, "HDFC Bank"),
        SmsCase("HDFC_SALARY", "AD-HDFCBK-S", "Update: INR 1,25,000.00 deposited in HDFC Bank A/c XX4567 on 01-12-26 for NEFT Cr-GOOGLE INDIA. Avl Bal INR 2,10,450.25", TransactionType.CREDIT, 125000.00, SourceType.BANK_TRANSFER, "HDFC Bank"),
        SmsCase("HDFC_REFUND", "VM-HDFCBK-S", "Rs.450.00 refunded to your HDFC Bank A/c XX4567 for Swiggy order on 04-12-26. Ref 433899887766", TransactionType.CREDIT, 450.00, null, "HDFC Bank", expectedRefund = true),

        // --- ICICI (13..18) ---
        SmsCase("ICICI_UPI_DEBIT", "VM-ICICIB-S", "ICICI Bank Acct XX8901 debited for Rs 620.00 on 05-Dec-26; BLINKIT credited. UPI:433955443322. Call 18002662 for dispute.", TransactionType.DEBIT, 620.00, SourceType.UPI, "ICICI Bank"),
        SmsCase("ICICI_UPI_CREDIT", "AD-ICICIB-S", "Dear Customer, Acct XX8901 is credited with Rs 750.00 on 05-Dec-26 from VPA amit@okicici. UPI Ref 433966778899.", TransactionType.CREDIT, 750.00, SourceType.UPI, "ICICI Bank"),
        SmsCase("ICICI_CARD_POS", "VM-ICICIB-S", "INR 2,150.00 spent using ICICI Bank Card XX3344 on 04-Dec-26 on STARBUCKS. Avl Limit: INR 1,47,850.00.", TransactionType.DEBIT, 2150.00, SourceType.CARD, "ICICI Bank"),
        SmsCase("ICICI_ATM", "VM-ICICIB-S", "Rs 2,000.00 withdrawn from ICICI Bank Acct XX8901 at ATM PUNE FC ROAD on 03-Dec-26. Avl Bal Rs 18,400.00.", TransactionType.DEBIT, 2000.00, SourceType.ATM, "ICICI Bank"),
        SmsCase("ICICI_REVERSAL", "VM-ICICIB-S", "Reversal of Rs 399.00 credited to ICICI Bank Acct XX8901 on 04-Dec-26. UPI Ref 433811223344", TransactionType.CREDIT, 399.00, SourceType.UPI, "ICICI Bank", expectedRefund = true),
        SmsCase("ICICI_TRAILING_INR", "VM-ICICIB-S", "ICICI Bank Acct XX8901 debited for 95.50 INR on 05-Dec-26 to UBER INDIA. UPI:433912341234", TransactionType.DEBIT, 95.50, SourceType.UPI, "ICICI Bank"),

        // --- Axis (19..23) ---
        SmsCase("AXIS_UPI_DEBIT", "VM-AXISBK-S", "INR 340.00 debited from A/c no. XX2211 on 05-12-26 14:22:10 IST. Info: UPI/DOMINOS PIZZA/433977665544. Avl Bal INR 15,660.00 -Axis Bank", TransactionType.DEBIT, 340.00, SourceType.UPI, "Axis Bank"),
        SmsCase("AXIS_UPI_CREDIT", "AD-AXISBK-S", "INR 1,200.00 credited to A/c no. XX2211 on 04-12-26. Info: UPI/ROHAN VERMA/433877665544 -Axis Bank", TransactionType.CREDIT, 1200.00, SourceType.UPI, "Axis Bank"),
        SmsCase("AXIS_CARD", "VM-AXISBK-S", "Spent INR 4,999.00 on Axis Bank Credit Card no. XX6655 at DECATHLON on 03-12-26. Avl Lmt INR 75,001.00", TransactionType.DEBIT, 4999.00, SourceType.CARD, "Axis Bank"),
        SmsCase("AXIS_AUTODEBIT", "VM-AXISBK-S", "INR 199.00 auto-debited from Axis Bank A/c XX2211 towards NETFLIX on 01-12-26. Ref 433500112233", TransactionType.DEBIT, 199.00, null, "Axis Bank"),
        SmsCase("AXIS_NEFT", "VM-AXISBK-S", "INR 15,000.00 debited from Axis Bank A/c XX2211 via NEFT to HDFC HOME LOAN Ref UTIB226335998877", TransactionType.DEBIT, 15000.00, SourceType.BANK_TRANSFER, "Axis Bank"),

        // --- Kotak (24..27) ---
        SmsCase("KOTAK_UPI_DEBIT", "VM-KOTAKB-S", "Sent Rs.85.00 from Kotak Bank AC X9988 to chaiwala@paytm on 05-12-26. UPI Ref 433988776655.", TransactionType.DEBIT, 85.00, SourceType.UPI, "Kotak Mahindra Bank"),
        SmsCase("KOTAK_UPI_CREDIT", "AD-KOTAKB-S", "Received Rs.4,500.00 in your Kotak Bank AC X9988 from sneha@okaxis on 04-12-26. UPI Ref 433888776655.", TransactionType.CREDIT, 4500.00, SourceType.UPI, "Kotak Mahindra Bank"),
        SmsCase("KOTAK_CARD", "VM-KOTAKB-S", "Rs.1,850.00 spent on Kotak Debit Card XX1122 at DMART on 03-12-26. Avl Bal Rs.32,100.00", TransactionType.DEBIT, 1850.00, SourceType.CARD, "Kotak Mahindra Bank"),
        SmsCase("KOTAK_RUPEE_SYMBOL", "VM-KOTAKB-S", "Sent ₹420.75 from Kotak Bank AC X9988 to zomato@hdfcbank on 05-12-26. UPI Ref 433911112222", TransactionType.DEBIT, 420.75, SourceType.UPI, "Kotak Mahindra Bank"),

        // --- PNB & BoB (28..33) ---
        SmsCase("PNB_DEBIT", "VM-PNBSMS-S", "A/c XX3321 debited by Rs. 750.00 on 05-12-2026 via UPI to BIGBASKET Ref 433944556677. Bal Rs. 19,250.00 -PNB", TransactionType.DEBIT, 750.00, SourceType.UPI, "Punjab National Bank"),
        SmsCase("PNB_CREDIT", "AD-PNBSMS-S", "Your A/c XX3321 is credited with Rs. 3,000.00 on 04-12-2026 by IMPS from ANKIT Ref 433844556677 -PNB", TransactionType.CREDIT, 3000.00, SourceType.BANK_TRANSFER, "Punjab National Bank"),
        SmsCase("BOB_DR_CR_VPA", "VM-BOBTXN-S", "Rs.120.00 Dr. from A/C XXXXXX7890 and Cr. to 9876543210@ybl. Ref:433922334455. AvlBal:Rs.8,450.00-BOB", TransactionType.DEBIT, 120.00, SourceType.UPI, "Bank of Baroda"),
        SmsCase("BOB_CREDIT", "AD-BOBTXN-S", "Rs.5,000.00 Cr. to A/C XXXXXX7890 by transfer from VIKRAM. Ref:433822334455. AvlBal:Rs.13,450.00-BOB", TransactionType.CREDIT, 5000.00, null, "Bank of Baroda"),
        SmsCase("BOB_COLON_RS", "VM-BOBSMS-S", "Your A/c XX7890 debited with Rs:299.00 on 05-12-26 towards JIO PREPAID. Bal Rs:13,151.00 -BOB", TransactionType.DEBIT, 299.00, null, "Bank of Baroda"),
        SmsCase("CANARA_DEBIT", "VM-CANBNK-S", "An amount of INR 1,100.00 has been DEBITED to your account XXX6789 on 05/12/2026 via UPI Ref 433900998877 -Canara Bank", TransactionType.DEBIT, 1100.00, SourceType.UPI, "Canara Bank"),

        // --- Paytm, PhonePe, GPay, FamPay, Other Banks (34..42) ---
        SmsCase("PAYTM_PAID", "VM-PAYTMB-S", "Paid Rs.65.00 to METRO RAIL using Paytm UPI on 05-12-26. UPI Ref 433955667788.", TransactionType.DEBIT, 65.00, SourceType.UPI, "Paytm"),
        SmsCase("PAYTM_RECEIVED", "AD-PAYTMB-S", "Received Rs.250.00 from ARJUN on Paytm UPI. Ref 433955667799.", TransactionType.CREDIT, 250.00, SourceType.UPI, "Paytm"),
        SmsCase("PHONEPE_DEBIT", "VM-PHONPE-S", "You paid ₹199.00 to SPOTIFY via PhonePe UPI. UTR 433966554433", TransactionType.DEBIT, 199.00, SourceType.UPI, "PhonePe"),
        SmsCase("GPAY_CREDIT", "AD-GPAY-S", "You received ₹500.00 from Neha on Google Pay. UPI Ref 433977553311", TransactionType.CREDIT, 500.00, SourceType.UPI, "Google Pay"),
        SmsCase("FAMPAY_CREDIT", "VM-FAMPAY-S", "You got #FamPaid ₹300 from Mom on FamPay!", TransactionType.CREDIT, 300.00, null, "FamPay"),
        SmsCase("IDFC_DEBIT", "VM-IDFCFB-S", "Your IDFC FIRST Bank A/c XX4411 is debited by INR 890.00 on 05-12-26 at APOLLO PHARMACY. Avl Bal INR 11,110.00", TransactionType.DEBIT, 890.00, null, "IDFC First Bank"),
        SmsCase("INDUS_CARD", "VM-INDUSB-S", "INR 2,499.50 spent on IndusInd Bank Credit Card XX5500 at MYNTRA on 04-12-26. Avl Credit Limit INR 97,500.50", TransactionType.DEBIT, 2499.50, SourceType.CARD, "IndusInd Bank"),
        SmsCase("FED_UPI", "VM-FEDBNK-S", "Rs 150.00 debited via UPI on 05-12-2026 to VPA uber@axisbank (Uber India). Ref 433933221100 -Federal Bank", TransactionType.DEBIT, 150.00, SourceType.UPI, "Federal Bank"),
        SmsCase("ONECARD_SPENT", "VM-ONECRD-S", "You spent Rs. 799.00 on your OneCard ending 8821 at BOOKMYSHOW on 05-12-26.", TransactionType.DEBIT, 799.00, SourceType.CARD, "OneCard"),

        // --- NEGATIVE CASES: Must be IGNORED (43..55) ---
        SmsCase("IGNORE_OTP_DEBIT", "VM-HDFCBK-S", "849201 is your OTP for Rs 2,500.00 debit transaction on HDFC Bank Card XX1234. Do not share with anyone.", null),
        SmsCase("IGNORE_OTP_LOGIN", "VM-SBISMS-S", "Your One Time Password (OTP) for SBI NetBanking login is 654321. Valid for 5 mins.", null),
        SmsCase("IGNORE_FAILED_UPI_IF_DEBITED", "VM-SBIUPI-S", "Your UPI txn of Rs 500.00 to Zomato has failed. If debited, it will be reversed within 3 working days -SBI", null),
        SmsCase("IGNORE_DECLINED_CARD", "VM-ICICIB-S", "Transaction of Rs 4,500.00 on ICICI Bank Card XX3344 at AMAZON was declined due to insufficient funds.", null),
        SmsCase("IGNORE_NOT_DEBITED", "VM-HDFCBK-S", "Dear Customer, Rs. 1,000.00 was not debited from your HDFC Bank A/c XX4567 as the merchant rejected the request.", null),
        SmsCase("IGNORE_COLLECT_REQ", "VM-PHONPE-S", "Rahul has requested Rs. 500.00 on PhonePe. Approve payment in app. Ignore if already paid.", null),
        SmsCase("IGNORE_BILL_DUE", "VM-HDFCBK-S", "HDFC Bank Credit Card XX7788 statement generated. Total Due Rs 18,450.00, Min Due Rs 925.00. Pay by 20-Dec-26.", null),
        SmsCase("IGNORE_MANDATE_SETUP", "VM-AXISBK-S", "Your UPI-Mandate of Rs 299.00 for SPOTIFY is created successfully on Axis Bank A/c XX2211.", null),
        SmsCase("IGNORE_FUTURE_AUTODEBIT", "VM-ICICIB-S", "Reminder: Rs. 1,499.00 will be auto-debited from your ICICI Bank A/c XX8901 on 10-Dec-26 for JioFiber.", null),
        SmsCase("IGNORE_FUTURE_CASHBACK", "AD-PAYTMB-S", "Congrats! Cashback of Rs. 50 will be credited to your Paytm wallet within 48 hours.", null),
        SmsCase("IGNORE_PROMO_LOAN", "AD-HDFCBK-S", "Congratulations! You are eligible for a pre-approved personal loan of Rs 5,00,000. Apply now!", null),
        SmsCase("IGNORE_PROMO_CASHBACK", "AD-GPAY-S", "Earn cashback up to ₹500 on your next recharge! Use code GPAY500.", null),
        SmsCase("IGNORE_ESTATEMENT", "VM-KOTAKB-S", "Your e-statement for Kotak Bank A/c X9988 for Nov 2026 has been sent to your registered email.", null)
    )

    @Test
    fun `verify all 55 real-world Indian bank and UPI SMS formats`() {
        assertTrue("Expected at least 50 test cases", realWorldCases.size >= 50)
        for (tc in realWorldCases) {
            val result = SmsParser.parse(tc.body, tc.sender)
            if (tc.expectedType == null) {
                assertNull("Case ${tc.id} should be ignored but parsed as $result", result)
            } else {
                assertNotNull("Case ${tc.id} failed to parse", result)
                assertEquals("Case ${tc.id} type mismatch", tc.expectedType, result!!.type)
                tc.expectedAmount?.let {
                    assertEquals("Case ${tc.id} amount mismatch", it, result.amount, 0.001)
                }
                tc.expectedSource?.let {
                    assertEquals("Case ${tc.id} source mismatch", it, result.sourceType)
                }
                tc.expectedBankContains?.let {
                    assertEquals("Case ${tc.id} bank mismatch", it, result.bank)
                }
                assertEquals("Case ${tc.id} refund mismatch", tc.expectedRefund, result.isRefund)
            }
        }
    }

    @Test
    fun `extractRefNo ignores pure English words without digits`() {
        assertNull(SmsParser.extractRefNo("Please check your Ref number for details"))
        assertEquals("433912345678", SmsParser.extractRefNo("UPI Ref no 433912345678"))
        assertEquals("SBIN226335001234", SmsParser.extractRefNo("UTR SBIN226335001234"))
    }

    @Test
    fun `extractTimestamp handles AM PM and rejects invalid calendar dates`() {
        val fallback = 1_700_000_000_000L
        val pmTs = SmsParser.extractTimestamp("Debited Rs 100 on 05-12-2026 02:30 PM", fallback)
        val pmDt = Instant.ofEpochMilli(pmTs).atZone(ZoneId.systemDefault()).toLocalDateTime()
        assertEquals(2026, pmDt.year)
        assertEquals(12, pmDt.monthValue)
        assertEquals(5, pmDt.dayOfMonth)
        assertEquals(14, pmDt.hour)
        assertEquals(30, pmDt.minute)

        // Feb 30 is invalid -> must NOT roll over to March 2, must return fallback
        val invalidTs = SmsParser.extractTimestamp("Debited Rs 100 on 30-02-2026", fallback)
        assertEquals(fallback, invalidTs)
    }

    @Test
    fun `extractCounterparty handles VPA display name vs ref in parens`() {
        val r1 = SmsParser.parse("Rs 150 debited to VPA swiggy@icici (Bundl Technologies) on 05-12-26", "VM-HDFCBK-S")
        assertNotNull(r1)
        assertEquals("Bundl Technologies", r1!!.counterparty)

        val r2 = SmsParser.parse("Rs 150 debited to VPA swiggy@icici (UPI Ref 433912345678) on 05-12-26", "VM-HDFCBK-S")
        assertNotNull(r2)
        assertEquals("swiggy@icici", r2!!.counterparty)
    }
}
