package com.omkarnub.kanri.ui.settings

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omkarnub.kanri.data.db.BankAccountEntity
import com.omkarnub.kanri.data.db.CategoryEntity
import com.omkarnub.kanri.ui.common.GlassLevel
import com.omkarnub.kanri.ui.common.KanriGlassCard
import com.omkarnub.kanri.ui.popup.InstantPopupCard
import com.omkarnub.kanri.ui.popup.InstantPopupService
import com.omkarnub.kanri.ui.popup.OverlayPermissionHelper
import com.omkarnub.kanri.ui.popup.PopupCustomizerPreferences
import com.omkarnub.kanri.ui.popup.PopupFontChoice
import com.omkarnub.kanri.ui.popup.PopupLayoutStyle
import com.omkarnub.kanri.ui.popup.PopupPillShape
import com.omkarnub.kanri.ui.theme.CustomFontManager
import com.omkarnub.kanri.ui.theme.LocalKanriGlass
import com.omkarnub.kanri.util.rememberKanriHaptics

@Composable
fun PopupCustomizerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val haptics = rememberKanriHaptics()
    val tokens = LocalKanriGlass.current
    val popupPrefs = remember { PopupCustomizerPreferences.getInstance(context) }
    val customFontManager = remember { CustomFontManager.getInstance(context) }

    val config by popupPrefs.customizationFlow.collectAsStateWithLifecycle()
    val fontState by customFontManager.fontStateFlow.collectAsStateWithLifecycle()

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val res = customFontManager.importFontFromUri(uri)
            res.onSuccess { name ->
                popupPrefs.update { it.copy(fontChoice = PopupFontChoice.CUSTOM_FONT) }
                Toast.makeText(context, "Loaded custom font: $name", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Failed to load font", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val previewCategories = remember {
        listOf(
            CategoryEntity(id = 1L, name = "Food & Dining", colorHex = "#FF7043", iconName = "restaurant"),
            CategoryEntity(id = 2L, name = "Groceries", colorHex = "#10B981", iconName = "shopping_cart"),
            CategoryEntity(id = 3L, name = "Shopping", colorHex = "#8B5CF6", iconName = "shopping_bag"),
            CategoryEntity(id = 4L, name = "Auto / Taxi", colorHex = "#F59E0B", iconName = "taxi")
        )
    }
    val previewAccounts = remember {
        listOf(
            BankAccountEntity(id = 1L, bankName = "Bank of Baroda", accountMask = "••4567", isDefault = true),
            BankAccountEntity(id = 2L, bankName = "HDFC Bank", accountMask = "••1122"),
            BankAccountEntity(id = 3L, bankName = "FamPay", accountMask = "")
        )
    }

    val screenBg = if (tokens != null) Color.Transparent else MaterialTheme.colorScheme.background

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        haptics.click()
                        onBack()
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Popup Customizer",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Layout, frost, pill shapes & font",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = {
                        haptics.click()
                        if (OverlayPermissionHelper.canDrawOverlays(context)) {
                            InstantPopupService.triggerTestPopup(context, isDebit = true)
                        } else {
                            Toast.makeText(context, "Enable overlay permission to test live popup", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Test live overlay",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = {
                        haptics.click()
                        popupPrefs.resetToDefaults()
                        Toast.makeText(context, "Popup reset to defaults", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset defaults",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Preview Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF1D263B),
                                Color(0xFF3E2C41),
                                Color(0xFF1B3B36)
                            )
                        )
                    )
                    .padding(vertical = 8.dp)
            ) {
                InstantPopupCard(
                    amount = 380.0,
                    isDebit = true,
                    counterparty = "Swiggy",
                    bank = "Bank of Baroda",
                    sourceType = "UPI",
                    categories = previewCategories,
                    initialCategoryId = 1L,
                    bankAccounts = previewAccounts,
                    initialAccountId = 1L,
                    customizationOverride = config,
                    onDone = { _, _, _, _ -> },
                    onSplitBill = {},
                    onDismiss = {}
                )
            }

            // 1. Layout Style
            KanriGlassCard(
                level = GlassLevel.Flat,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Layout Density",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PopupLayoutStyle.entries.forEach { style ->
                            val selected = config.layoutStyle == style
                            PopupOptionChip(
                                label = style.displayName,
                                selected = selected,
                                onClick = {
                                    haptics.click()
                                    popupPrefs.update { it.copy(layoutStyle = style) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Pill Shape
            KanriGlassCard(
                level = GlassLevel.Flat,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Pill & Input Shape",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PopupPillShape.entries.forEach { shape ->
                            val selected = config.pillShape == shape
                            PopupOptionChip(
                                label = shape.displayName,
                                selected = selected,
                                onClick = {
                                    haptics.click()
                                    popupPrefs.update { it.copy(pillShape = shape) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 3. Frost & Corner Radius Sliders
            KanriGlassCard(
                level = GlassLevel.Flat,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Frost Intensity",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${(config.frostIntensity * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = config.frostIntensity,
                            onValueChange = { v -> popupPrefs.update { it.copy(frostIntensity = v) } },
                            valueRange = 0f..1f
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Card Corner Radius",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${config.cardCornerRadiusDp} dp",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = config.cardCornerRadiusDp.toFloat(),
                            onValueChange = { v -> popupPrefs.update { it.copy(cardCornerRadiusDp = v.toInt()) } },
                            valueRange = 14f..36f
                        )
                    }
                }
            }

            // 4. Popup Font Selector + Custom .ttf / .otf import
            KanriGlassCard(
                level = GlassLevel.Flat,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Popup Font",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (fontState.isCustomActive) {
                                Text(
                                    text = "Custom font loaded: ${fontState.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .clickable {
                                    haptics.click()
                                    fontPickerLauncher.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-opentype", "*/*"))
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.UploadFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Import .ttf/.otf",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PopupFontChoice.entries.forEach { choice ->
                            val selected = config.fontChoice == choice
                            PopupOptionChip(
                                label = choice.displayName,
                                selected = selected,
                                onClick = {
                                    haptics.click()
                                    if (choice == PopupFontChoice.CUSTOM_FONT && !fontState.isCustomActive) {
                                        fontPickerLauncher.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-opentype", "*/*"))
                                    } else {
                                        popupPrefs.update { it.copy(fontChoice = choice) }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 5. Visible Elements Toggles
            KanriGlassCard(
                level = GlassLevel.Flat,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Elements",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    PopupToggleRow(
                        title = "Bank Account Pills",
                        subtitle = "Auto-selects detected bank & lets you switch",
                        checked = config.showAccountPills,
                        onCheckedChange = { v -> popupPrefs.update { it.copy(showAccountPills = v) } }
                    )
                    PopupToggleRow(
                        title = "Notes Input",
                        subtitle = "Quick optional note box",
                        checked = config.showNotesField,
                        onCheckedChange = { v -> popupPrefs.update { it.copy(showNotesField = v) } }
                    )
                    PopupToggleRow(
                        title = "Split Expense Action",
                        subtitle = "Quick shortcut to split debit bills",
                        checked = config.showSplitExpense,
                        onCheckedChange = { v -> popupPrefs.update { it.copy(showSplitExpense = v) } }
                    )
                    PopupToggleRow(
                        title = "Timestamp Header",
                        subtitle = "Show date & time at top of popup",
                        checked = config.showTimestamp,
                        onCheckedChange = { v -> popupPrefs.update { it.copy(showTimestamp = v) } }
                    )
                    PopupToggleRow(
                        title = "Balance After Save",
                        subtitle = "Animated balance reveal after sliding",
                        checked = config.showBalanceAfterSave,
                        onCheckedChange = { v -> popupPrefs.update { it.copy(showBalanceAfterSave = v) } }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PopupOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun PopupToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
