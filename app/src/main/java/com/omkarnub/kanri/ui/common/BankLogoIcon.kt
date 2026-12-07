package com.omkarnub.kanri.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.omkarnub.kanri.R
import java.util.Locale

/**
 * Resolves a bank, card, or UPI provider name to its dedicated bundled Vector Drawable logo,
 * or null if it should render a crisp brand-colored monogram badge.
 * 100% offline — zero remote image fetches.
 */
object BankLogoResolver {

    @DrawableRes
    fun resolveDedicatedDrawableOrNull(bankName: String?): Int? {
        if (bankName.isNullOrBlank()) return null
        val normalized = bankName.trim().lowercase(Locale.ROOT)
        return when {
            normalized.contains("state bank") || normalized == "sbi" || normalized.startsWith("sbi ") || normalized.contains("sbicard") -> R.drawable.ic_bank_sbi
            normalized.contains("hdfc") || normalized.contains("payzapp") -> R.drawable.ic_bank_hdfc
            normalized.contains("icici") -> R.drawable.ic_bank_icici
            normalized.contains("axis") -> R.drawable.ic_bank_axis
            normalized.contains("kotak") -> R.drawable.ic_bank_kotak
            normalized.contains("baroda") || normalized == "bob" || normalized.startsWith("bob ") || normalized.contains("bobcard") -> R.drawable.ic_bank_bob
            normalized.contains("punjab national") || normalized == "pnb" || normalized.startsWith("pnb ") -> R.drawable.ic_bank_pnb
            normalized.contains("canara") -> R.drawable.ic_bank_canara
            normalized.contains("union bank") && !normalized.contains("city union") || normalized == "ubi" -> R.drawable.ic_bank_union
            normalized.contains("central bank") || normalized == "cbi" -> R.drawable.ic_bank_cbi
            normalized.contains("bank of india") || normalized == "boi" -> R.drawable.ic_bank_boi
            normalized.contains("south indian") || normalized == "sib" -> R.drawable.ic_bank_sib
            normalized.contains("indian overseas") || normalized == "iob" -> R.drawable.ic_bank_iob
            normalized.contains("indian bank") -> R.drawable.ic_bank_indianbank
            normalized.contains("uco") -> R.drawable.ic_bank_uco
            normalized.contains("maharashtra") || normalized == "bom" || normalized.contains("mahabank") -> R.drawable.ic_bank_bom
            normalized.contains("idfc") -> R.drawable.ic_bank_idfc
            normalized.contains("indusind") || normalized == "indus" -> R.drawable.ic_bank_indusind
            normalized.contains("yes bank") || normalized == "yesbank" -> R.drawable.ic_bank_yes
            normalized.contains("federal") -> R.drawable.ic_bank_federal
            normalized.contains("rbl") || normalized.contains("ratnakar") -> R.drawable.ic_bank_rbl
            normalized.contains("idbi") -> R.drawable.ic_bank_idbi
            normalized.contains("india post") || normalized == "ippb" -> R.drawable.ic_bank_ippb
            normalized.contains("american express") || normalized == "amex" -> R.drawable.ic_bank_amex
            normalized.contains("au small") || normalized == "au" || normalized.startsWith("au ") -> R.drawable.ic_bank_au
            normalized.contains("bandhan") -> R.drawable.ic_bank_bandhan
            normalized.contains("hsbc") -> R.drawable.ic_bank_hsbc
            normalized.contains("standard chartered") || normalized == "sc" || normalized.contains("stanchart") -> R.drawable.ic_bank_sc
            normalized.contains("dbs") -> R.drawable.ic_bank_dbs
            normalized.contains("citi") -> R.drawable.ic_bank_citi
            normalized.contains("equitas") -> R.drawable.ic_bank_equitas
            normalized.contains("ujjivan") -> R.drawable.ic_bank_ujjivan
            normalized.contains("fino") -> R.drawable.ic_bank_fino
            normalized.contains("kashmir") || normalized.contains("j&k") || normalized == "jkbank" -> R.drawable.ic_bank_jkbank
            normalized.contains("saraswat") -> R.drawable.ic_bank_saraswat
            normalized.contains("jupiter") -> R.drawable.ic_bank_jupiter
            normalized.contains("fi money") || normalized == "fi" -> R.drawable.ic_bank_fi
            normalized.contains("niyo") -> R.drawable.ic_bank_niyo
            normalized.contains("slice") -> R.drawable.ic_bank_slice
            normalized.contains("mobikwik") -> R.drawable.ic_bank_mobikwik
            normalized.contains("navi") -> R.drawable.ic_bank_navi
            normalized.contains("super.money") || normalized.contains("supermoney") -> R.drawable.ic_bank_supermoney
            normalized.contains("bharatpe") -> R.drawable.ic_bank_bharatpe
            normalized.contains("freecharge") -> R.drawable.ic_bank_freecharge
            normalized.contains("bajaj") -> R.drawable.ic_bank_bajaj
            normalized.contains("tata neu") || normalized.contains("neucard") -> R.drawable.ic_bank_tataneu
            normalized.contains("paytm") -> R.drawable.ic_bank_paytm
            normalized.contains("phonepe") -> R.drawable.ic_bank_phonepe
            normalized.contains("google pay") || normalized == "gpay" -> R.drawable.ic_bank_gpay
            normalized.contains("amazon pay") || normalized == "amazon" -> R.drawable.ic_bank_amazonpay
            normalized.contains("airtel") -> R.drawable.ic_bank_airtel
            normalized.contains("jio") -> R.drawable.ic_bank_jio
            normalized.contains("cred") -> R.drawable.ic_bank_cred
            normalized.contains("onecard") || normalized.contains("one card") -> R.drawable.ic_bank_onecard
            normalized.contains("fampay") || normalized == "famx" -> R.drawable.ic_bank_fampay
            normalized.contains("bhim") || normalized.contains("npci") -> R.drawable.ic_bank_bhim
            else -> null
        }
    }

    @DrawableRes
    fun resolveDrawableRes(bankName: String?): Int {
        return resolveDedicatedDrawableOrNull(bankName) ?: R.drawable.ic_bank_default
    }

    internal data class MonogramStyle(val initials: String, val bgColor: Color, val fgColor: Color = Color.White)

    private val MONOGRAM_PALETTE = listOf(
        Color(0xFF1E3A8A),
        Color(0xFF0F766E),
        Color(0xFF7C2D12),
        Color(0xFF581C87),
        Color(0xFF0369A1),
        Color(0xFF065F46),
        Color(0xFF9F1239),
        Color(0xFF3730A3)
    )

    internal fun resolveMonogram(bankName: String): MonogramStyle {
        val clean = bankName.trim()
        val lower = clean.lowercase(Locale.ROOT)
        return when {
            lower.contains("tamilnad") || lower == "tmb" -> MonogramStyle("TMB", Color(0xFF7A1C7C))
            lower.contains("dcb") -> MonogramStyle("DCB", Color(0xFF0057A8))
            lower.contains("csb") -> MonogramStyle("CSB", Color(0xFF005DAA))
            lower.contains("dhanlaxmi") -> MonogramStyle("DLB", Color(0xFF5C2D91))
            lower.contains("jana small") || lower.contains("jana bank") || lower == "jana" || lower == "jsfb" -> MonogramStyle("JANA", Color(0xFF00529B))
            lower.contains("esaf") -> MonogramStyle("ESAF", Color(0xFF007A3D))
            lower.contains("utkarsh") -> MonogramStyle("UTK", Color(0xFF1D4ED8))
            lower.contains("suryoday") -> MonogramStyle("SUR", Color(0xFFEA580C))
            lower.contains("shivalik") -> MonogramStyle("SHV", Color(0xFF0E7490))
            lower.contains("unity") -> MonogramStyle("UNI", Color(0xFF4338CA))
            lower.contains("nsdl") -> MonogramStyle("NSDL", Color(0xFF1E40AF))
            lower.contains("cosmos") -> MonogramStyle("COS", Color(0xFF0B4F6C))
            lower.contains("kiwi") -> MonogramStyle("KIWI", Color(0xFF15803D))
            lower.contains("scapia") -> MonogramStyle("SCP", Color(0xFF111827))
            lower.contains("pop") -> MonogramStyle("POP", Color(0xFFE11D48))
            lower.contains("samsung") -> MonogramStyle("SAM", Color(0xFF1428A0))
            lower.contains("karur") -> MonogramStyle("KVB", Color(0xFF006B3F))
            lower.contains("karnataka bank") -> MonogramStyle("KBL", Color(0xFF8E1B4B))
            lower.contains("city union") -> MonogramStyle("CUB", Color(0xFF1E3A8A))
            lower.contains("punjab & sind") || lower == "psb" -> MonogramStyle("PSB", Color(0xFF006B3F))
            else -> {
                val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() && !it.equals("of", true) && !it.equals("the", true) && !it.equals("bank", true) }
                val letters = when {
                    words.size >= 2 -> "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
                    words.size == 1 -> words[0].take(3).uppercase(Locale.ROOT)
                    else -> clean.take(2).uppercase(Locale.ROOT).ifBlank { "BK" }
                }
                val color = MONOGRAM_PALETTE[(clean.hashCode().and(0x7FFFFFFF)) % MONOGRAM_PALETTE.size]
                MonogramStyle(letters, color)
            }
        }
    }
}

@Composable
fun BankLogoIcon(
    bankName: String?,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val dedicatedRes = BankLogoResolver.resolveDedicatedDrawableOrNull(bankName)
    if (dedicatedRes != null) {
        Image(
            painter = painterResource(id = dedicatedRes),
            contentDescription = bankName?.takeIf { it.isNotBlank() }?.let { "$it logo" } ?: "Bank logo",
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
        )
    } else if (!bankName.isNullOrBlank()) {
        val style = remember(bankName) { BankLogoResolver.resolveMonogram(bankName) }
        val fontSize = (size.value * (if (style.initials.length >= 4) 0.24f else if (style.initials.length == 3) 0.30f else 0.38f)).sp
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(style.bgColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = style.initials,
                color = style.fgColor,
                fontSize = fontSize,
                lineHeight = fontSize,
                fontWeight = FontWeight.Bold,
                softWrap = false,
                maxLines = 1
            )
        }
    } else {
        Image(
            painter = painterResource(id = R.drawable.ic_bank_default),
            contentDescription = "Bank logo",
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
        )
    }
}

/**
 * Loads the official installed Android application icon for a payment app directly
 * from PackageManager, falling back seamlessly to BankLogoIcon if unavailable.
 */
@Composable
fun InstalledAppLogoIcon(
    packageName: String,
    fallbackName: String,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appBitmap = remember(packageName) {
        try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawable.toBitmap(width = 96, height = 96).asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
    if (appBitmap != null) {
        Image(
            bitmap = appBitmap,
            contentDescription = "$fallbackName icon",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
        )
    } else {
        BankLogoIcon(bankName = fallbackName, size = size, modifier = modifier)
    }
}
