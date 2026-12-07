package com.omkarnub.kanri.ui.popup

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PopupLayoutStyle(val displayName: String) {
    COMPACT("Compact"),
    DEFAULT("Balanced"),
    EXPANDED("Spacious")
}

enum class PopupPillShape(val displayName: String) {
    CAPSULE("Capsule"),
    ROUNDED("Rounded"),
    SHARP("Sharp");

    fun toShape(): Shape = when (this) {
        CAPSULE -> RoundedCornerShape(50)
        ROUNDED -> RoundedCornerShape(12.dp)
        SHARP -> RoundedCornerShape(6.dp)
    }
}

enum class PopupFontChoice(val displayName: String) {
    APP_DEFAULT("App Font"),
    GOOGLE_SANS("Google Sans"),
    SERIF("Editorial Serif"),
    MONOSPACE("Monospace"),
    CUSTOM_FONT("Custom Font")
}

data class PopupCustomization(
    val layoutStyle: PopupLayoutStyle = PopupLayoutStyle.DEFAULT,
    val pillShape: PopupPillShape = PopupPillShape.CAPSULE,
    val cardCornerRadiusDp: Int = 28,
    val frostIntensity: Float = 0.78f,
    val fontChoice: PopupFontChoice = PopupFontChoice.APP_DEFAULT,
    val showAccountPills: Boolean = true,
    val showNotesField: Boolean = true,
    val showSplitExpense: Boolean = true,
    val showTimestamp: Boolean = true,
    val showBalanceAfterSave: Boolean = true
)

/**
 * 100% offline preferences store for Instant Popup visual & layout customization.
 */
class PopupCustomizerPreferences private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _customizationFlow = MutableStateFlow(load())
    val customizationFlow: StateFlow<PopupCustomization> = _customizationFlow.asStateFlow()

    val current: PopupCustomization
        get() = _customizationFlow.value

    companion object {
        private const val PREFS_NAME = "kanri_popup_customizer_prefs"
        private const val KEY_LAYOUT = "layout_style"
        private const val KEY_PILL_SHAPE = "pill_shape"
        private const val KEY_CORNER_RADIUS = "card_corner_radius"
        private const val KEY_FROST = "frost_intensity"
        private const val KEY_FONT = "font_choice"
        private const val KEY_SHOW_ACCOUNTS = "show_account_pills"
        private const val KEY_SHOW_NOTES = "show_notes_field"
        private const val KEY_SHOW_SPLIT = "show_split_expense"
        private const val KEY_SHOW_TIMESTAMP = "show_timestamp"
        private const val KEY_SHOW_BALANCE = "show_balance_after_save"

        @Volatile
        private var INSTANCE: PopupCustomizerPreferences? = null

        fun getInstance(context: Context): PopupCustomizerPreferences {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PopupCustomizerPreferences(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }

    fun update(transform: (PopupCustomization) -> PopupCustomization) {
        val next = transform(_customizationFlow.value).let { c ->
            c.copy(
                cardCornerRadiusDp = c.cardCornerRadiusDp.coerceIn(14, 36),
                frostIntensity = c.frostIntensity.coerceIn(0f, 1f)
            )
        }
        save(next)
        _customizationFlow.value = next
    }

    fun resetToDefaults() {
        val defaults = PopupCustomization()
        save(defaults)
        _customizationFlow.value = defaults
    }

    private fun save(c: PopupCustomization) {
        prefs.edit()
            .putString(KEY_LAYOUT, c.layoutStyle.name)
            .putString(KEY_PILL_SHAPE, c.pillShape.name)
            .putInt(KEY_CORNER_RADIUS, c.cardCornerRadiusDp)
            .putFloat(KEY_FROST, c.frostIntensity)
            .putString(KEY_FONT, c.fontChoice.name)
            .putBoolean(KEY_SHOW_ACCOUNTS, c.showAccountPills)
            .putBoolean(KEY_SHOW_NOTES, c.showNotesField)
            .putBoolean(KEY_SHOW_SPLIT, c.showSplitExpense)
            .putBoolean(KEY_SHOW_TIMESTAMP, c.showTimestamp)
            .putBoolean(KEY_SHOW_BALANCE, c.showBalanceAfterSave)
            .apply()
    }

    private fun load(): PopupCustomization {
        val layout = prefs.getString(KEY_LAYOUT, null)
            ?.let { runCatching { PopupLayoutStyle.valueOf(it) }.getOrNull() }
            ?: PopupLayoutStyle.DEFAULT
        val pill = prefs.getString(KEY_PILL_SHAPE, null)
            ?.let { runCatching { PopupPillShape.valueOf(it) }.getOrNull() }
            ?: PopupPillShape.CAPSULE
        val font = prefs.getString(KEY_FONT, null)
            ?.let { runCatching { PopupFontChoice.valueOf(it) }.getOrNull() }
            ?: PopupFontChoice.APP_DEFAULT

        return PopupCustomization(
            layoutStyle = layout,
            pillShape = pill,
            cardCornerRadiusDp = prefs.getInt(KEY_CORNER_RADIUS, 28).coerceIn(14, 36),
            frostIntensity = prefs.getFloat(KEY_FROST, 0.78f).coerceIn(0f, 1f),
            fontChoice = font,
            showAccountPills = prefs.getBoolean(KEY_SHOW_ACCOUNTS, true),
            showNotesField = prefs.getBoolean(KEY_SHOW_NOTES, true),
            showSplitExpense = prefs.getBoolean(KEY_SHOW_SPLIT, true),
            showTimestamp = prefs.getBoolean(KEY_SHOW_TIMESTAMP, true),
            showBalanceAfterSave = prefs.getBoolean(KEY_SHOW_BALANCE, true)
        )
    }
}
