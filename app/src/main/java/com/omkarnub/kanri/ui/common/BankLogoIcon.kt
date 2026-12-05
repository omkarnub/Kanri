package com.omkarnub.kanri.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.omkarnub.kanri.R

/**
 * Resolves a bank or UPI provider name to its dedicated bundled Vector Drawable logo.
 * 100% offline — zero remote image fetches.
 */
object BankLogoResolver {

    @DrawableRes
    fun resolveDrawableRes(bankName: String?): Int {
        if (bankName.isNullOrBlank()) return R.drawable.ic_bank_default
        val normalized = bankName.trim().lowercase()
        return when {
            normalized.contains("state bank") || normalized == "sbi" || normalized.startsWith("sbi ") || normalized.contains("sbicard") -> R.drawable.ic_bank_sbi
            normalized.contains("hdfc") -> R.drawable.ic_bank_hdfc
            normalized.contains("icici") -> R.drawable.ic_bank_icici
            normalized.contains("axis") -> R.drawable.ic_bank_axis
            normalized.contains("kotak") -> R.drawable.ic_bank_kotak
            normalized.contains("baroda") || normalized == "bob" || normalized.startsWith("bob ") -> R.drawable.ic_bank_bob
            normalized.contains("punjab national") || normalized == "pnb" || normalized.startsWith("pnb ") -> R.drawable.ic_bank_pnb
            normalized.contains("canara") -> R.drawable.ic_bank_canara
            normalized.contains("union bank") || normalized == "ubi" -> R.drawable.ic_bank_union
            normalized.contains("bank of india") || normalized == "boi" -> R.drawable.ic_bank_boi
            normalized.contains("idfc") -> R.drawable.ic_bank_idfc
            normalized.contains("indusind") || normalized == "indus" -> R.drawable.ic_bank_indusind
            normalized.contains("yes bank") || normalized == "yesbank" -> R.drawable.ic_bank_yes
            normalized.contains("federal") -> R.drawable.ic_bank_federal
            normalized.contains("rbl") || normalized.contains("ratnakar") -> R.drawable.ic_bank_rbl
            normalized.contains("idbi") -> R.drawable.ic_bank_idbi
            normalized.contains("paytm") -> R.drawable.ic_bank_paytm
            normalized.contains("phonepe") -> R.drawable.ic_bank_phonepe
            normalized.contains("google pay") || normalized == "gpay" -> R.drawable.ic_bank_gpay
            normalized.contains("amazon pay") || normalized == "amazon" -> R.drawable.ic_bank_amazonpay
            normalized.contains("airtel") -> R.drawable.ic_bank_airtel
            normalized.contains("jio") -> R.drawable.ic_bank_jio
            normalized.contains("cred") -> R.drawable.ic_bank_cred
            normalized.contains("onecard") || normalized.contains("one card") -> R.drawable.ic_bank_onecard
            normalized.contains("fampay") -> R.drawable.ic_bank_fampay
            normalized.contains("bhim") || normalized.contains("npci") -> R.drawable.ic_bank_bhim
            else -> R.drawable.ic_bank_default
        }
    }
}

@Composable
fun BankLogoIcon(
    bankName: String?,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val resId = BankLogoResolver.resolveDrawableRes(bankName)
    Image(
        painter = painterResource(id = resId),
        contentDescription = bankName?.takeIf { it.isNotBlank() }?.let { "$it logo" } ?: "Bank logo",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
    )
}
