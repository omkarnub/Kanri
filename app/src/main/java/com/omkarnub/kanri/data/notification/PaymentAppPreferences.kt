package com.omkarnub.kanri.data.notification

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SupportedPaymentApp(
    val packageName: String,
    val displayName: String,
    val logoKey: String
)

data class PaymentAppRule(
    val app: SupportedPaymentApp,
    val isEnabled: Boolean = true,
    /**
     * Routing target:
     * - "AUTO" (default auto-detect)
     * - "ONLINE" (Primary Online)
     * - "CASH" (Cash Wallet)
     * - "BANK:<accountId>" (Specific BankAccountEntity)
     * - "GOAL:<goalId>" (Route incoming credit to a Savings Goal)
     */
    val routeTarget: String = ROUTE_AUTO
) {
    companion object {
        const val ROUTE_AUTO = "AUTO"
        const val ROUTE_ONLINE = "ONLINE"
        const val ROUTE_CASH = "CASH"
    }
}

/**
 * 100% offline per-app notification capture & account/goal routing preferences.
 * Defaults to ALL supported apps enabled + AUTO routing so zero configuration is needed on first launch.
 */
class PaymentAppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _rulesFlow = MutableStateFlow(loadAllRules())
    val rulesFlow: StateFlow<List<PaymentAppRule>> = _rulesFlow.asStateFlow()

    companion object {
        private const val PREFS_NAME = "kanri_payment_app_prefs"

        val SUPPORTED_APPS = listOf(
            SupportedPaymentApp("com.google.android.apps.nbu.paisa.user", "Google Pay", "Google Pay"),
            SupportedPaymentApp("com.phonepe.app", "PhonePe", "PhonePe"),
            SupportedPaymentApp("net.one97.paytm", "Paytm", "Paytm"),
            SupportedPaymentApp("in.amazon.mShop.android.shopping", "Amazon Pay", "Amazon Pay"),
            SupportedPaymentApp("com.fampay.in", "FamPay", "FamPay"),
            SupportedPaymentApp("in.org.npci.upiapp", "BHIM UPI", "BHIM UPI"),
            SupportedPaymentApp("com.dreamplug.androidapp", "CRED", "CRED"),
            SupportedPaymentApp("com.naviapp", "Navi", "Navi"),
            SupportedPaymentApp("money.super.payments", "super.money", "super.money"),
            SupportedPaymentApp("com.mobikwik_new", "MobiKwik", "MobiKwik"),
            SupportedPaymentApp("indwin.c3.shareapp", "Slice", "Slice"),
            SupportedPaymentApp("money.jupiter", "Jupiter", "Jupiter"),
            SupportedPaymentApp("co.epifi.gro", "Fi Money", "Fi Money"),
            SupportedPaymentApp("com.bharatpe.app", "BharatPe", "BharatPe"),
            SupportedPaymentApp("com.freecharge.android", "Freecharge", "Freecharge"),
            SupportedPaymentApp("com.enstage.wibmo.hdfc", "PayZapp", "PayZapp"),
            SupportedPaymentApp("com.popclub.android", "POP UPI", "POP UPI"),
            SupportedPaymentApp("in.gokiwi.kiwitpap", "Kiwi", "Kiwi"),
            SupportedPaymentApp("com.samsung.android.spay", "Samsung Wallet", "Samsung Wallet")
        )

        @Volatile
        private var INSTANCE: PaymentAppPreferences? = null

        fun getInstance(context: Context): PaymentAppPreferences {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PaymentAppPreferences(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }

    fun isAppEnabled(packageName: String): Boolean {
        return prefs.getBoolean("enabled_$packageName", true)
    }

    fun getRouteTarget(packageName: String): String {
        return prefs.getString("route_$packageName", PaymentAppRule.ROUTE_AUTO) ?: PaymentAppRule.ROUTE_AUTO
    }

    fun setAppEnabled(packageName: String, enabled: Boolean) {
        prefs.edit().putBoolean("enabled_$packageName", enabled).apply()
        _rulesFlow.value = loadAllRules()
    }

    fun setRouteTarget(packageName: String, routeTarget: String) {
        prefs.edit().putString("route_$packageName", routeTarget).apply()
        _rulesFlow.value = loadAllRules()
    }

    /** Clears all per-app enable/routing overrides and restores default rules in memory. */
    fun reset() {
        prefs.edit().clear().apply()
        _rulesFlow.value = loadAllRules()
    }

    private fun loadAllRules(): List<PaymentAppRule> {
        return SUPPORTED_APPS.map { app ->
            PaymentAppRule(
                app = app,
                isEnabled = isAppEnabled(app.packageName),
                routeTarget = getRouteTarget(app.packageName)
            )
        }
    }
}
