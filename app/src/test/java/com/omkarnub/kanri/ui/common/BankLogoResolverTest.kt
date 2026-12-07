package com.omkarnub.kanri.ui.common

import com.omkarnub.kanri.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankLogoResolverTest {

    @Test
    fun resolveDedicatedDrawableOrNull_mapsExpandedV3LogosAccurately() {
        val cases = mapOf(
            "India Post Payments Bank" to R.drawable.ic_bank_ippb,
            "IPPB" to R.drawable.ic_bank_ippb,
            "American Express" to R.drawable.ic_bank_amex,
            "AMEX" to R.drawable.ic_bank_amex,
            "BOBCARD" to R.drawable.ic_bank_bob,
            "PayZapp" to R.drawable.ic_bank_hdfc,
            "Jammu & Kashmir Bank" to R.drawable.ic_bank_jkbank,
            "J&K Bank" to R.drawable.ic_bank_jkbank,
            "Indian Overseas Bank" to R.drawable.ic_bank_iob,
            "Indian Bank" to R.drawable.ic_bank_indianbank,
            "UCO Bank" to R.drawable.ic_bank_uco,
            "Bank of Maharashtra" to R.drawable.ic_bank_bom,
            "Central Bank of India" to R.drawable.ic_bank_cbi,
            "AU Small Finance Bank" to R.drawable.ic_bank_au,
            "Bandhan Bank" to R.drawable.ic_bank_bandhan,
            "HSBC Bank" to R.drawable.ic_bank_hsbc,
            "Standard Chartered Bank" to R.drawable.ic_bank_sc,
            "DBS Bank" to R.drawable.ic_bank_dbs,
            "Citi Bank" to R.drawable.ic_bank_citi,
            "Equitas Small Finance Bank" to R.drawable.ic_bank_equitas,
            "Ujjivan Small Finance Bank" to R.drawable.ic_bank_ujjivan,
            "Fino Payments Bank" to R.drawable.ic_bank_fino,
            "South Indian Bank" to R.drawable.ic_bank_sib,
            "Saraswat Bank" to R.drawable.ic_bank_saraswat,
            "Jupiter" to R.drawable.ic_bank_jupiter,
            "Fi Money" to R.drawable.ic_bank_fi,
            "Niyo" to R.drawable.ic_bank_niyo,
            "Slice" to R.drawable.ic_bank_slice,
            "MobiKwik" to R.drawable.ic_bank_mobikwik,
            "Navi" to R.drawable.ic_bank_navi,
            "super.money" to R.drawable.ic_bank_supermoney,
            "BharatPe" to R.drawable.ic_bank_bharatpe,
            "Freecharge" to R.drawable.ic_bank_freecharge,
            "Bajaj Finserv" to R.drawable.ic_bank_bajaj,
            "Tata Neu" to R.drawable.ic_bank_tataneu
        )

        for ((bankName, expectedRes) in cases) {
            assertEquals("Expected drawable mismatch for '$bankName'", expectedRes, BankLogoResolver.resolveDrawableRes(bankName))
        }
    }

    @Test
    fun resolveDedicatedDrawableOrNull_fallsBackToMonogramOrDefault() {
        assertNull(BankLogoResolver.resolveDedicatedDrawableOrNull(null))
        assertNull(BankLogoResolver.resolveDedicatedDrawableOrNull("   "))
        assertNull(BankLogoResolver.resolveDedicatedDrawableOrNull("Jana Small Finance Bank"))
        assertNull(BankLogoResolver.resolveDedicatedDrawableOrNull("City Union Bank"))
        assertEquals(R.drawable.ic_bank_default, BankLogoResolver.resolveDrawableRes(null))
        assertEquals(R.drawable.ic_bank_default, BankLogoResolver.resolveDrawableRes("Jana Small Finance Bank"))
    }

    @Test
    fun resolveMonogram_generatesCleanInitialsForMonogramBanks() {
        assertEquals("JANA", BankLogoResolver.resolveMonogram("Jana Small Finance Bank").initials)
        assertEquals("JS", BankLogoResolver.resolveMonogram("Janata Sahakari Bank").initials)
        assertEquals("CUB", BankLogoResolver.resolveMonogram("City Union Bank").initials)
        assertEquals("PSB", BankLogoResolver.resolveMonogram("Punjab & Sind Bank").initials)
        assertEquals("KIWI", BankLogoResolver.resolveMonogram("Kiwi").initials)
        assertEquals("SCP", BankLogoResolver.resolveMonogram("Scapia").initials)
        assertEquals("POP", BankLogoResolver.resolveMonogram("POP UPI").initials)
        assertEquals("SAM", BankLogoResolver.resolveMonogram("Samsung Wallet").initials)
        assertEquals("NSDL", BankLogoResolver.resolveMonogram("NSDL Payments Bank").initials)
        assertEquals("KG", BankLogoResolver.resolveMonogram("Kerala Gramin Bank").initials)
    }
}
