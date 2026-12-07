package com.omkarnub.kanri.ui.settings

import android.app.Activity
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Widgets
import com.omkarnub.kanri.ui.common.CategoryIcon
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.withTransaction
import com.omkarnub.kanri.BuildConfig
import com.omkarnub.kanri.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.omkarnub.kanri.widget.KanriWidgetsUpdater
import com.omkarnub.kanri.data.backup.BackupRepository
import com.omkarnub.kanri.data.db.CategoryEntity
import com.omkarnub.kanri.data.db.KanriDatabase
import com.omkarnub.kanri.data.export.ExportScheduler
import com.omkarnub.kanri.data.reset.FactoryResetManager
import com.omkarnub.kanri.data.security.SecurityPreferences
import com.omkarnub.kanri.data.update.AppUpdateInfo
import com.omkarnub.kanri.data.update.AppUpdateManager
import com.omkarnub.kanri.data.wallet.AtmWithdrawalMode
import com.omkarnub.kanri.data.wallet.WalletPreferences
import com.omkarnub.kanri.data.wallet.WalletRepository
import com.omkarnub.kanri.ui.common.KanriGlassAlertDialog
import com.omkarnub.kanri.ui.common.kanriGlassTextFieldColors
import com.omkarnub.kanri.ui.common.kanriPrimaryButtonColors
import com.omkarnub.kanri.ui.export.ExportStatementSheet
import com.omkarnub.kanri.ui.home.isCustomCategory
import com.omkarnub.kanri.ui.theme.AppIconManager
import com.omkarnub.kanri.ui.theme.AppIconStyle
import com.omkarnub.kanri.ui.theme.GoogleSansFlex
import com.omkarnub.kanri.ui.theme.KanriMotion
import com.omkarnub.kanri.ui.theme.KanriTheme
import com.omkarnub.kanri.ui.theme.LocalKanriGlass
import com.omkarnub.kanri.ui.theme.ThemeMode
import com.omkarnub.kanri.ui.theme.ThemePreferences
import com.omkarnub.kanri.ui.update.AppUpdateDialog
import com.omkarnub.kanri.ui.wallet.CorrectBalanceDialog
import com.omkarnub.kanri.ui.wallet.WalletSetupDialog
import com.omkarnub.kanri.util.CurrencyPreferences
import com.omkarnub.kanri.util.CurrencyUtils
import com.omkarnub.kanri.util.rememberKanriHaptics
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsSubScreen(val depth: Int) {
    ROOT(0),
    THEMES(1),
    MERCHANT_RULES(1),
    WIDGETS(1),
    POPUP_CUSTOMIZER(1),
    GLASS_CUSTOMIZER(2)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onReplayOnboarding: () -> Unit = {},
    onTestLockScreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberKanriHaptics()
    val tokens = LocalKanriGlass.current

    // -------------------------------------------------------------------------
    // Preferences & State Holders
    // -------------------------------------------------------------------------
    val themePrefs = remember { ThemePreferences.getInstance(context) }
    val currentThemeMode by themePrefs.themeModeFlow.collectAsStateWithLifecycle()
    val currentIconStyle by themePrefs.appIconStyleFlow.collectAsStateWithLifecycle()
    val currentGlassBg by themePrefs.glassBackgroundFlow.collectAsStateWithLifecycle()



    val securityPrefs = remember { SecurityPreferences.getInstance(context) }
    var isLockEnabled by remember { mutableStateOf(securityPrefs.isLockEnabled) }

    val currencyPrefs = remember { CurrencyPreferences.getInstance(context) }
    val currentCurrency by currencyPrefs.currencyFlow.collectAsStateWithLifecycle()
    val budgetPrefs = remember { com.omkarnub.kanri.data.budget.BudgetPreferences.getInstance(context) }
    val budgetCycleStartDay by budgetPrefs.budgetCycleStartDayFlow.collectAsStateWithLifecycle()

    val walletRepo = remember { WalletRepository(context) }
    val walletPrefs = remember { WalletPreferences.getInstance(context) }
    val isWalletConfigured by walletRepo.isConfigured().collectAsStateWithLifecycle(initialValue = false)
    val balances by walletRepo.observeBalances().collectAsStateWithLifecycle(initialValue = null)
    val atmMode by walletPrefs.atmWithdrawalModeFlow.collectAsStateWithLifecycle()
    val isBalanceSpoilerEnabled by walletPrefs.isBalanceSpoilerEnabledFlow.collectAsStateWithLifecycle()

    val exportSchedule by ExportScheduler.scheduleFlow.collectAsStateWithLifecycle()
    val isAutoMonthly = (exportSchedule == ExportScheduler.ExportSchedule.MONTHLY)

    val db = remember { KanriDatabase.getDatabase(context) }
    val allCategories by db.categoryDao().getAllCategories().collectAsStateWithLifecycle(initialValue = emptyList())
    val customCategories = remember(allCategories) { allCategories.filter { isCustomCategory(it) } }
    val merchantRules by db.categoryDao().getAllMappingsFlow().collectAsStateWithLifecycle(initialValue = emptyList())

    val backupRepository = remember { BackupRepository(context) }
    val appUpdateManager = remember { AppUpdateManager.getInstance(context) }

    // -------------------------------------------------------------------------
    // Sub-Screen & Dialog States
    // -------------------------------------------------------------------------
    var showPaymentAppRouting by remember { mutableStateOf(false) }
    var showMoreCustomization by remember { mutableStateOf(false) }
    var showThemeSettingsScreen by rememberSaveable { mutableStateOf(false) }
    var showGlassCustomizerScreen by rememberSaveable { mutableStateOf(false) }
    var showMerchantRulesScreen by rememberSaveable { mutableStateOf(false) }
    var showWidgetsScreen by rememberSaveable { mutableStateOf(false) }
    var showPopupCustomizerScreen by rememberSaveable { mutableStateOf(false) }
    val customFontManager = remember { com.omkarnub.kanri.ui.theme.CustomFontManager.getInstance(context) }
    val customFontState by customFontManager.fontStateFlow.collectAsStateWithLifecycle()
    val customFontLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            customFontManager.importFontFromUri(uri)
                .onSuccess { name ->
                    Toast.makeText(context, "App font updated: $name", Toast.LENGTH_SHORT).show()
                }
                .onFailure { err ->
                    Toast.makeText(context, err.message ?: "Invalid font file", Toast.LENGTH_SHORT).show()
                }
        }
    }

    var showCurrencyDialog by rememberSaveable { mutableStateOf(false) }
    var showBudgetCycleDialog by rememberSaveable { mutableStateOf(false) }
    var showExportStatementSheet by rememberSaveable { mutableStateOf(false) }
    var showPrivacyPolicyDialog by rememberSaveable { mutableStateOf(false) }
    var showCrashLogsDialog by rememberSaveable { mutableStateOf(false) }
    var showSuggestFeatureDialog by rememberSaveable { mutableStateOf(false) }
    var showContactDialog by rememberSaveable { mutableStateOf(false) }
    var showBuyMeCoffeeSheet by rememberSaveable { mutableStateOf(false) }

    var pendingIconStyle by rememberSaveable { mutableStateOf<AppIconStyle?>(null) }
    var showIconRestartDialog by rememberSaveable { mutableStateOf(false) }

    var categoryToEdit by remember { mutableStateOf<CategoryEntity?>(null) }
    var categoryToDelete by remember { mutableStateOf<CategoryEntity?>(null) }
    var showCreateCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var showCategoryReorderSheet by rememberSaveable { mutableStateOf(false) }

    var showWalletSetupDialog by rememberSaveable { mutableStateOf(false) }
    var walletToCorrect by rememberSaveable { mutableStateOf<String?>(null) }
    var showResetWalletsDialog by rememberSaveable { mutableStateOf(false) }

    var showKillAppDialog by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var resetConfirmationInput by rememberSaveable { mutableStateOf("") }
    var isResetting by rememberSaveable { mutableStateOf(false) }

    var isCheckingForUpdates by rememberSaveable { mutableStateOf(false) }
    var activeUpdateDialogInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }

    // Direct Offline Backup Export & Restore
    var showExportBackupDialog by rememberSaveable { mutableStateOf(false) }
    var exportPassphraseInput by remember { mutableStateOf("") }
    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }

    var pendingRestoreUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var isPendingRestoreEncrypted by rememberSaveable { mutableStateOf(false) }
    var restorePassphraseInput by remember { mutableStateOf("") }
    var restoreReplaceExisting by rememberSaveable { mutableStateOf(false) }

    // Launcher for exporting offline backup JSON
    val exportDataLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val pass = pendingExportPassphrase
                val result = backupRepository.exportBackupToUri(uri, pass)
                result.onSuccess {
                    haptics.success()
                    val msg = if (pass != null) "Encrypted backup exported" else "Offline backup exported"
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }.onFailure {
                    haptics.warning()
                    Toast.makeText(context, "Could not export backup. Please try again.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Launcher for selecting an existing backup to restore
    val importDataLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            scope.launch {
                isPendingRestoreEncrypted = backupRepository.isBackupFileEncrypted(uri)
                restorePassphraseInput = ""
                restoreReplaceExisting = false
            }
        }
    }

    val currentSubScreen = when {
        showGlassCustomizerScreen -> SettingsSubScreen.GLASS_CUSTOMIZER
        showThemeSettingsScreen -> SettingsSubScreen.THEMES
        showMerchantRulesScreen -> SettingsSubScreen.MERCHANT_RULES
        showWidgetsScreen -> SettingsSubScreen.WIDGETS
        showPopupCustomizerScreen -> SettingsSubScreen.POPUP_CUSTOMIZER
        else -> SettingsSubScreen.ROOT
    }

    // -------------------------------------------------------------------------
    // Dialogs & Sheets
    // -------------------------------------------------------------------------
    if (showCurrencyDialog) {
        SelectCurrencyDialog(
            currentCurrency = currentCurrency,
            onSelectCurrency = { selected ->
                haptics.success()
                currencyPrefs.currency = selected
                showCurrencyDialog = false
            },
            onDismiss = { showCurrencyDialog = false }
        )
    }

    if (showBudgetCycleDialog) {
        BudgetCycleStartDialog(
            currentDay = budgetCycleStartDay,
            onSelectDay = { selectedDay ->
                haptics.success()
                budgetPrefs.budgetCycleStartDay = selectedDay
                showBudgetCycleDialog = false
                Toast.makeText(context, "Budget cycle updated to Day $selectedDay", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showBudgetCycleDialog = false }
        )
    }

    if (showExportStatementSheet) {
        ExportStatementSheet(onDismiss = { showExportStatementSheet = false })
    }

    if (showPrivacyPolicyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyPolicyDialog = false })
    }

    if (showCrashLogsDialog) {
        CrashLogsDialog(onDismiss = { showCrashLogsDialog = false })
    }

    if (showSuggestFeatureDialog) {
        SuggestFeatureDialog(onDismiss = { showSuggestFeatureDialog = false })
    }

    if (showContactDialog) {
        ContactUsDialog(onDismiss = { showContactDialog = false })
    }

    if (showBuyMeCoffeeSheet) {
        BuyMeCoffeeSheet(onDismiss = { showBuyMeCoffeeSheet = false })
    }

    if (showIconRestartDialog && pendingIconStyle != null) {
        val targetStyle = pendingIconStyle!!
        KanriGlassAlertDialog(
            onDismissRequest = {
                showIconRestartDialog = false
                pendingIconStyle = null
            },
            icon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Restart App?", fontWeight = FontWeight.Bold, fontFamily = GoogleSansFlex) },
            text = {
                Text(
                    text = "Switching launcher icon to ${targetStyle.label} requires restarting Kanri so the home screen updates.\n\nRestart now?",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.5.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showIconRestartDialog = false
                        themePrefs.appIconStyle = targetStyle
                        AppIconManager.restartApp(context, targetStyle, currentThemeMode)
                    }
                ) {
                    Text("Restart Now")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showIconRestartDialog = false
                        pendingIconStyle = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (categoryToEdit != null) {
        CategoryEditCreateDialog(
            category = categoryToEdit,
            onDismiss = { categoryToEdit = null },
            onSave = { newName, newIcon ->
                val target = categoryToEdit!!
                categoryToEdit = null
                scope.launch {
                    db.categoryDao().updateCategory(target.copy(name = newName, iconName = newIcon))
                    Toast.makeText(context, "Category updated", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if (showCreateCategoryDialog) {
        CategoryEditCreateDialog(
            category = null,
            onDismiss = { showCreateCategoryDialog = false },
            onSave = { newName, newIcon ->
                showCreateCategoryDialog = false
                scope.launch {
                    db.categoryDao().insertCategory(
                        CategoryEntity(
                            name = newName,
                            colorHex = "#6366F1",
                            iconName = newIcon,
                            isCustom = true
                        )
                    )
                    Toast.makeText(context, "Category created", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if (showCategoryReorderSheet) {
        CategoryReorderSheet(
            allCategories = allCategories,
            onMoveUp = { cat ->
                val idx = allCategories.indexOfFirst { it.id == cat.id }
                if (idx > 0) {
                    val prev = allCategories[idx - 1]
                    scope.launch {
                        val order1 = if (prev.displayOrder != 0) prev.displayOrder else idx
                        val order2 = if (cat.displayOrder != 0) cat.displayOrder else (idx + 1)
                        db.categoryDao().updateCategoryOrder(cat.id, order1)
                        db.categoryDao().updateCategoryOrder(prev.id, order2)
                    }
                }
            },
            onMoveDown = { cat ->
                val idx = allCategories.indexOfFirst { it.id == cat.id }
                if (idx < allCategories.size - 1) {
                    val next = allCategories[idx + 1]
                    scope.launch {
                        val order1 = if (next.displayOrder != 0) next.displayOrder else (idx + 2)
                        val order2 = if (cat.displayOrder != 0) cat.displayOrder else (idx + 1)
                        db.categoryDao().updateCategoryOrder(cat.id, order1)
                        db.categoryDao().updateCategoryOrder(next.id, order2)
                    }
                }
            },
            onReorder = { reorderedList ->
                scope.launch {
                    reorderedList.forEachIndexed { i, c ->
                        db.categoryDao().updateCategoryOrder(c.id, i + 1)
                    }
                }
            },
            onResetOrder = {
                scope.launch {
                    allCategories.forEachIndexed { i, c ->
                        db.categoryDao().updateCategoryOrder(c.id, i + 1)
                    }
                    Toast.makeText(context, "Order reset to default", Toast.LENGTH_SHORT).show()
                }
            },
            onEditCategory = { cat ->
                categoryToEdit = cat
            },
            onDeleteCategory = { cat ->
                categoryToDelete = cat
            },
            onCreateNewCategory = {
                showCreateCategoryDialog = true
            },
            onDismiss = { showCategoryReorderSheet = false }
        )
    }

    if (categoryToDelete != null) {
        val cat = categoryToDelete!!
        KanriGlassAlertDialog(
            onDismissRequest = { categoryToDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Delete '${cat.name}'?",
                    fontWeight = FontWeight.Bold,
                    fontFamily = GoogleSansFlex,
                    color = MaterialTheme.colorScheme.error
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete this category? Any transactions currently assigned to '${cat.name}' will be safely reassigned to 'Other'.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val catId = cat.id
                        categoryToDelete = null
                        scope.launch {
                            if (cat.name.equals("Other", ignoreCase = true) && !cat.isCustom) {
                                Toast.makeText(context, "Default 'Other' category cannot be deleted", Toast.LENGTH_SHORT).show()
                                return@launch
                            }
                            withContext(Dispatchers.IO) {
                                db.withTransaction {
                                    val otherCat = db.categoryDao().getCategoryByName("Other")
                                    val fallbackId = otherCat?.id?.takeIf { it != catId }
                                    db.transactionDao().reassignTransactionsCategory(catId, fallbackId)
                                    db.categoryDao().deleteMappingsForCategory(catId)
                                    db.categoryDao().deleteCategoryById(catId)
                                }
                                KanriWidgetsUpdater.updateAllWidgets(context.applicationContext)
                            }
                            Toast.makeText(context, "Category '${cat.name}' deleted", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { categoryToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showWalletSetupDialog) {
        WalletSetupDialog(
            initialCash = balances?.cash ?: 0.0,
            initialOnline = balances?.online ?: 0.0,
            initialAtmMode = atmMode,
            isInitialSetup = !isWalletConfigured,
            onDismiss = { showWalletSetupDialog = false },
            onConfirm = { cash, online, mode ->
                scope.launch {
                    walletRepo.setup(cash, online, mode)
                    showWalletSetupDialog = false
                    Toast.makeText(context, "Wallet opening balances configured", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if (walletToCorrect != null) {
        val targetWallet = walletToCorrect!!
        val currentBal = if (targetWallet == "CASH") balances?.cash ?: 0.0 else balances?.online ?: 0.0
        CorrectBalanceDialog(
            wallet = targetWallet,
            currentBalance = currentBal,
            onDismiss = { walletToCorrect = null },
            onConfirm = { desired ->
                scope.launch {
                    walletRepo.correct(targetWallet, desired)
                    walletToCorrect = null
                    Toast.makeText(context, "Balance corrected successfully", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if (showResetWalletsDialog) {
        KanriGlassAlertDialog(
            onDismissRequest = { showResetWalletsDialog = false },
            icon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Reset Opening Balances?", fontWeight = FontWeight.Bold, fontFamily = GoogleSansFlex) },
            text = {
                Text("This will clear your Cash and Online opening balances and return to the unconfigured state. None of your recorded transactions will be deleted.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.warning()
                        scope.launch {
                            walletRepo.reset()
                            showResetWalletsDialog = false
                            Toast.makeText(context, "Opening balances cleared", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetWalletsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Direct Export Dialog
    if (showExportBackupDialog) {
        KanriGlassAlertDialog(
            onDismissRequest = { showExportBackupDialog = false },
            icon = { Icon(Icons.Default.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp)) },
            title = { Text("Export Offline Backup", fontWeight = FontWeight.Bold, fontFamily = GoogleSansFlex) },
            text = {
                Column {
                    Text(
                        text = "Set an optional passphrase to encrypt your backup file with AES-GCM. Leave blank to export as plain JSON.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = exportPassphraseInput,
                        onValueChange = { exportPassphraseInput = it },
                        label = { Text("Passphrase (optional)") },
                        singleLine = true,
                        colors = kanriGlassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExportBackupDialog = false
                        pendingExportPassphrase = exportPassphraseInput.trim().ifEmpty { null }
                        val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                        exportDataLauncher.launch("kanri_backup_$timestamp.json")
                    },
                    colors = kanriPrimaryButtonColors()
                ) {
                    Text("Choose Destination")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportBackupDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Direct Restore Dialog
    if (pendingRestoreUri != null) {
        val targetUri = pendingRestoreUri!!
        KanriGlassAlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            icon = { Icon(Icons.Default.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp)) },
            title = {
                Text(
                    text = if (isPendingRestoreEncrypted) "Restore Encrypted Backup" else "Restore Backup File",
                    fontWeight = FontWeight.Bold,
                    fontFamily = GoogleSansFlex
                )
            },
            text = {
                Column {
                    Text(
                        text = if (isPendingRestoreEncrypted)
                            "This backup is protected with AES-GCM encryption. Enter the passphrase used during export to decrypt."
                        else
                            "Restoring will import all transactions and categories. Existing local records will be merged safely.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isPendingRestoreEncrypted) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = restorePassphraseInput,
                            onValueChange = { restorePassphraseInput = it },
                            label = { Text("Passphrase") },
                            singleLine = true,
                            colors = kanriGlassTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { restoreReplaceExisting = !restoreReplaceExisting }
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = restoreReplaceExisting,
                            onCheckedChange = { restoreReplaceExisting = it }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Replace all existing local data",
                            fontSize = 12.sp,
                            color = if (restoreReplaceExisting) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestoreUri = null
                        scope.launch {
                            val pass = restorePassphraseInput.trim().ifEmpty { null }
                            val result = backupRepository.restoreBackupFromUri(
                                uri = targetUri,
                                passphrase = pass,
                                clearExisting = restoreReplaceExisting
                            )
                            result.onSuccess { stats ->
                                haptics.success()
                                Toast.makeText(context, "Restored ${stats.transactionCount} transactions successfully", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                haptics.warning()
                                Toast.makeText(context, "Could not restore backup. Check your passphrase and file.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = kanriPrimaryButtonColors()
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showKillAppDialog) {
        KanriGlassAlertDialog(
            onDismissRequest = { showKillAppDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.PowerSettingsNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text("Force Close App?", fontWeight = FontWeight.Bold, fontFamily = GoogleSansFlex, color = MaterialTheme.colorScheme.error)
            },
            text = {
                Text(
                    text = "Kanri will terminate immediately and release background runtime memory.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showKillAppDialog = false
                        haptics.tick()
                        (context as? Activity)?.finishAffinity()
                        android.os.Process.killProcess(android.os.Process.myPid())
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Terminate App")
                }
            },
            dismissButton = {
                TextButton(onClick = { showKillAppDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showResetDialog) {
        KanriGlassAlertDialog(
            onDismissRequest = { if (!isResetting) showResetDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Factory Reset Kanri?",
                    fontWeight = FontWeight.Bold,
                    fontFamily = GoogleSansFlex,
                    color = MaterialTheme.colorScheme.error
                )
            },
            text = {
                Column {
                    Text(
                        text = "This will permanently wipe ALL transactions, categories, budgets, and savings goals. Database encryption keys will be rotated and Kanri will restart into the fresh setup walkthrough.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Type \"DELETE\" below to confirm wipe:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = resetConfirmationInput,
                        onValueChange = { resetConfirmationInput = it },
                        placeholder = { Text("DELETE") },
                        singleLine = true,
                        colors = kanriGlassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (resetConfirmationInput.trim() == "DELETE") {
                            haptics.warning()
                            isResetting = true
                            scope.launch {
                                FactoryResetManager.executeFactoryReset(context)
                                isResetting = false
                                showResetDialog = false
                                Toast.makeText(context, "Kanri has been reset to factory defaults.", Toast.LENGTH_LONG).show()
                                onReplayOnboarding()
                            }
                        } else {
                            Toast.makeText(context, "Please type DELETE to confirm reset", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    enabled = resetConfirmationInput.trim() == "DELETE" && !isResetting
                ) {
                    Text(if (isResetting) "Resetting..." else "Permanently Wipe")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    enabled = !isResetting
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (activeUpdateDialogInfo != null) {
        AppUpdateDialog(
            updateInfo = activeUpdateDialogInfo!!,
            onDismiss = { activeUpdateDialogInfo = null }
        )
    }

    // -------------------------------------------------------------------------
    // Main Settings & Animated Sub-Screens (Smooth Push/Pop Spring Transitions)
    // -------------------------------------------------------------------------
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler(enabled = currentSubScreen == SettingsSubScreen.ROOT) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                predictiveBackProgress = backEvent.progress.coerceIn(0f, 1f)
            }
            predictiveBackProgress = 0f
            onBack()
        } catch (_: CancellationException) {
            predictiveBackProgress = 0f
        }
    }

    AnimatedContent(
        targetState = currentSubScreen,
        modifier = Modifier.graphicsLayer {
            val p = predictiveBackProgress
            if (p > 0f) {
                val scale = 1f - (0.07f * p)
                scaleX = scale
                scaleY = scale
                shape = RoundedCornerShape((24f * p).dp)
                clip = true
            }
        },
        transitionSpec = {
            val isPush = targetState.depth >= initialState.depth
            if (isPush) {
                KanriMotion.screenPushEnter() togetherWith KanriMotion.screenPushExit()
            } else {
                KanriMotion.screenPopEnter() togetherWith KanriMotion.screenPopExit()
            }
        },
        label = "settings_subscreen_transition"
    ) { subScreen ->
        when (subScreen) {
            SettingsSubScreen.THEMES -> {
                ThemeSettingsScreen(
                    onBack = { showThemeSettingsScreen = false },
                    onNavigateToGlassCustomizer = {
                        showThemeSettingsScreen = false
                        showGlassCustomizerScreen = true
                    },
                    modifier = modifier
                )
            }
            SettingsSubScreen.GLASS_CUSTOMIZER -> {
                GlassCustomizerScreen(
                    onBack = {
                        showGlassCustomizerScreen = false
                        showThemeSettingsScreen = true
                    },
                    modifier = modifier
                )
            }
            SettingsSubScreen.POPUP_CUSTOMIZER -> {
                PopupCustomizerScreen(
                    onBack = { showPopupCustomizerScreen = false },
                    modifier = modifier
                )
            }
            SettingsSubScreen.MERCHANT_RULES -> {
                SmartMerchantRulesScreen(
                    onBack = { showMerchantRulesScreen = false },
                    modifier = modifier
                )
            }
            SettingsSubScreen.WIDGETS -> {
                WidgetsScreen(
                    onBack = { showWidgetsScreen = false },
                    modifier = modifier
                )
            }
            SettingsSubScreen.ROOT -> {
    BackHandler(enabled = showMoreCustomization) { showMoreCustomization = false }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = if (tokens != null) Color.Transparent else MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (showMoreCustomization) "More Customisation" else "Settings",
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        color = tokens?.textPrimary ?: MaterialTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { if (showMoreCustomization) showMoreCustomization = false else onBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = tokens?.textPrimary ?: MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (!showMoreCustomization) {
                // =================================================================
                // TIER 1: CALM, EVERYDAY ESSENTIALS (Non-tech-savvy friendly)
                // =================================================================
                SettingsGroup(title = "ESSENTIALS") {
                    val themeLabel = when (currentThemeMode) {
                        ThemeMode.MATERIAL_YOU -> "Material You"
                        ThemeMode.LIGHT -> "Light Theme"
                        ThemeMode.DARK -> "Dark Theme"
                        ThemeMode.AMOLED -> "AMOLED Black"
                        ThemeMode.GLASS -> "Glass (${currentGlassBg.displayName})"
                    }
                    SettingsRow(
                        title = "Appearance",
                        subtitle = themeLabel,
                        icon = Icons.Default.ColorLens,
                        onClick = {
                            haptics.click()
                            showThemeSettingsScreen = true
                        }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Popup Customization",
                        subtitle = "Layout, frost, pill shapes & font",
                        icon = Icons.Default.Tune,
                        onClick = {
                            haptics.click()
                            showPopupCustomizerScreen = true
                        }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "App Font (.ttf / .otf)",
                        subtitle = customFontState.displayName,
                        icon = Icons.Default.TextFields,
                        trailing = if (customFontState.isCustomActive) {
                            {
                                Text(
                                    text = "Reset",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            haptics.click()
                                            customFontManager.resetToDefault()
                                            Toast.makeText(context, "Reverted to Google Sans Flex", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            haptics.click()
                            customFontLauncher.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-opentype", "*/*"))
                        }
                    )

                    SettingsDivider()

                    val currencyFlag = if (currentCurrency.flag.isNotBlank()) "${currentCurrency.flag} " else ""
                    SettingsRow(
                        title = "Currency",
                        subtitle = "$currencyFlag${currentCurrency.displayName} (${currentCurrency.symbol} ${currentCurrency.code})",
                        icon = Icons.Default.Paid,
                        onClick = { showCurrencyDialog = true }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Cash Balance",
                        subtitle = CurrencyUtils.formatCurrency(balances?.cash ?: 0.0),
                        icon = Icons.Default.Payments,
                        trailing = {
                            Text(
                                text = "Adjust",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = { walletToCorrect = "CASH" }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Online / Bank Balance",
                        subtitle = CurrencyUtils.formatCurrency(balances?.online ?: 0.0),
                        icon = Icons.Default.AccountBalance,
                        trailing = {
                            Text(
                                text = "Adjust",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = { walletToCorrect = "ONLINE" }
                    )
                }

                SettingsGroup(title = "SECURITY & PRIVACY") {
                    SettingsSwitchRow(
                        title = "App Lock (Fingerprint / PIN)",
                        subtitle = "Require verification when opening Kanri",
                        icon = Icons.Default.Lock,
                        checked = isLockEnabled,
                        onCheckedChange = { enabled ->
                            securityPrefs.isLockEnabled = enabled
                            isLockEnabled = enabled
                        }
                    )

                    SettingsDivider()

                    SettingsSwitchRow(
                        title = "Hide Balances",
                        subtitle = "Blur wallet amounts until you tap to reveal",
                        icon = if (isBalanceSpoilerEnabled) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        checked = isBalanceSpoilerEnabled,
                        onCheckedChange = { walletPrefs.isBalanceSpoilerEnabled = it }
                    )
                }

                SettingsGroup(title = "BACKUP & EXPORT") {
                    SettingsRow(
                        title = "Export Statement (PDF / CSV)",
                        subtitle = "Download your monthly or custom spending report",
                        icon = Icons.Default.FileDownload,
                        onClick = { showExportStatementSheet = true }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Save Offline Backup",
                        subtitle = "Export an encrypted backup file to your phone",
                        icon = Icons.Default.CloudUpload,
                        onClick = {
                            exportPassphraseInput = ""
                            showExportBackupDialog = true
                        }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Restore Backup",
                        subtitle = "Import transactions & settings from a backup file",
                        icon = Icons.Default.CloudDownload,
                        onClick = {
                            importDataLauncher.launch(arrayOf("application/json", "*/*"))
                        }
                    )
                }

                SettingsGroup(title = "ADVANCED") {
                    SettingsRow(
                        title = "More Customisation & Advanced",
                        subtitle = "Widgets, app icons, UPI app routing, rules, categories & diagnostics",
                        icon = Icons.Default.Tune,
                        trailing = {
                            Text(
                                text = "Open",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            haptics.click()
                            showMoreCustomization = true
                        }
                    )
                }

                SettingsGroup(title = "ABOUT & SUPPORT") {
                    SettingsRow(
                        title = "Kanri Version",
                        subtitle = "v${BuildConfig.VERSION_NAME}",
                        icon = Icons.Default.Info,
                        trailing = {
                            if (isCheckingForUpdates) {
                                Text(
                                    text = "Checking...",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Text(
                                    text = "Check Updates",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        onClick = {
                            if (!isCheckingForUpdates) {
                                isCheckingForUpdates = true
                                scope.launch {
                                    try {
                                        val info = appUpdateManager.checkForUpdate().getOrNull()
                                        if (info != null) activeUpdateDialogInfo = info
                                        else Toast.makeText(context, "You are on the latest version", Toast.LENGTH_SHORT).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Update check failed", Toast.LENGTH_SHORT).show()
                                    } finally {
                                        isCheckingForUpdates = false
                                    }
                                }
                            }
                        }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Privacy Policy",
                        subtitle = "100% offline-first with zero tracking",
                        icon = Icons.Default.Policy,
                        onClick = { showPrivacyPolicyDialog = true }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Suggest a Feature",
                        subtitle = "Share ideas directly with the developer",
                        icon = Icons.Default.Lightbulb,
                        onClick = { showSuggestFeatureDialog = true }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Contact Support",
                        subtitle = "Send a question or feedback by email",
                        icon = Icons.Default.Email,
                        onClick = { showContactDialog = true }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = stringResource(R.string.buy_me_coffee_title),
                        subtitle = stringResource(R.string.buy_me_coffee_subtitle),
                        icon = Icons.Default.LocalCafe,
                        onClick = { showBuyMeCoffeeSheet = true }
                    )
                }
            } else {
                // =================================================================
                // TIER 2: MORE CUSTOMISATION & ADVANCED
                // =================================================================
                SettingsGroup(title = "VISUAL & WIDGETS") {
                    SettingsRow(
                        title = "Home Screen Widgets",
                        subtitle = "Pixel DotTiles • 12 Interactive Widgets",
                        icon = Icons.Default.Widgets,
                        trailing = {
                            Text(
                                text = "⠶ Pixel DotTiles",
                                fontFamily = GoogleSansFlex,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            haptics.click()
                            showWidgetsScreen = true
                        }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "App Launcher Icon",
                        subtitle = "Currently using ${currentIconStyle.label} icon",
                        icon = Icons.Default.AutoAwesome,
                        trailing = {
                            Text(
                                text = currentIconStyle.label,
                                fontFamily = GoogleSansFlex,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            val nextStyle = if (currentIconStyle == AppIconStyle.DARK) AppIconStyle.LIGHT else AppIconStyle.DARK
                            pendingIconStyle = nextStyle
                            showIconRestartDialog = true
                        }
                    )
                }

                SettingsGroup(title = "AUTOMATION & ROUTING") {
                    SettingsRow(
                        title = "Payment Apps & Routing",
                        subtitle = "Choose which UPI apps to detect & map to accounts",
                        icon = Icons.Default.AccountBalance,
                        onClick = { showPaymentAppRouting = true }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Auto-Categorize Merchants",
                        subtitle = "${merchantRules.size} smart merchant rules active",
                        icon = Icons.Default.AutoFixHigh,
                        onClick = { showMerchantRulesScreen = true }
                    )

                    SettingsDivider()

                    val cycleSubtitle = if (budgetCycleStartDay == 1) {
                        "Day 1 of month (Calendar Cycle)"
                    } else {
                        "Day $budgetCycleStartDay of every month (Salary Cycle)"
                    }
                    SettingsRow(
                        title = "Budget Cycle Start Day",
                        subtitle = cycleSubtitle,
                        icon = Icons.Default.CalendarToday,
                        onClick = { showBudgetCycleDialog = true }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "ATM Withdrawal Flow",
                        subtitle = if (atmMode == AtmWithdrawalMode.SPENDING) "Treated as Spending (Expense)" else "Treated as Internal Transfer (Bank to Cash)",
                        icon = Icons.Default.AccountBalanceWallet,
                        trailing = {
                            Text(
                                text = if (atmMode == AtmWithdrawalMode.SPENDING) "Spending" else "Transfer",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            val next = if (atmMode == AtmWithdrawalMode.SPENDING) AtmWithdrawalMode.TRANSFER else AtmWithdrawalMode.SPENDING
                            walletPrefs.atmWithdrawalMode = next
                            haptics.click()
                            Toast.makeText(context, "ATM mode: ${next.name}", Toast.LENGTH_SHORT).show()
                        }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Reconfigure Wallets",
                        subtitle = "Reset opening Cash & Online balances",
                        icon = Icons.Default.Edit,
                        onClick = { showWalletSetupDialog = true }
                    )

                    SettingsDivider()

                    SettingsSwitchRow(
                        title = "Monthly Automated Statement",
                        subtitle = "Automatically compile statement on the 1st of each month",
                        icon = Icons.Default.Refresh,
                        checked = isAutoMonthly,
                        onCheckedChange = { checked ->
                            val newSched = if (checked) ExportScheduler.ExportSchedule.MONTHLY else ExportScheduler.ExportSchedule.OFF
                            ExportScheduler.setSchedule(context, newSched)
                            Toast.makeText(context, if (checked) "Monthly automated statement scheduled" else "Automated statement disabled", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                SettingsGroup(title = "CATEGORIES") {
                    SettingsRow(
                        title = "Edit Category Order",
                        subtitle = "Choose which categories appear first and last",
                        icon = Icons.Default.SwapVert,
                        onClick = { showCategoryReorderSheet = true }
                    )

                    SettingsDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Custom Categories",
                                fontFamily = GoogleSansFlex,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.5.sp,
                                color = tokens?.textPrimary ?: MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${customCategories.size} custom categories created",
                                fontSize = 12.sp,
                                color = tokens?.textSecondary ?: MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Button(
                            onClick = { showCreateCategoryDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", fontSize = 12.sp)
                        }
                    }

                    if (customCategories.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "Default categories are active. Tap Add to create custom tags.",
                                fontSize = 12.sp,
                                color = tokens?.textSecondary ?: MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        customCategories.forEach { cat ->
                            SettingsDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryIcon(
                                    categoryName = cat.name,
                                    iconName = cat.iconName,
                                    tint = tokens?.textPrimary ?: MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = cat.name,
                                    fontFamily = GoogleSansFlex,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    color = tokens?.textPrimary ?: MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        categoryToEdit = cat
                                    },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit ${cat.name}",
                                        tint = tokens?.textSecondary ?: MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { categoryToDelete = cat },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete ${cat.name}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsGroup(title = "SYSTEM & DIAGNOSTICS") {
                    Box(modifier = Modifier.padding(16.dp)) {
                        PermissionsStatusOverview(context = context)
                    }

                    SettingsDivider()

                    SettingsRow(
                        title = "App Health & Crash Logs",
                        subtitle = "Inspect recorded error logs and tracking diagnostics",
                        icon = Icons.Default.BugReport,
                        onClick = { showCrashLogsDialog = true }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Replay Intro Walkthrough",
                        subtitle = "Restart the onboarding slides and feature tour",
                        icon = Icons.Default.Replay,
                        onClick = onReplayOnboarding
                    )
                }

                SettingsGroup(title = "DANGER ZONE", titleColor = MaterialTheme.colorScheme.error) {
                    SettingsRow(
                        title = "Reset Opening Balances",
                        subtitle = "Clear Cash & Online opening balances without deleting transactions",
                        icon = Icons.Default.Refresh,
                        iconTint = MaterialTheme.colorScheme.error,
                        onClick = { showResetWalletsDialog = true }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Terminate App Process",
                        subtitle = "Force close Kanri background process immediately",
                        icon = Icons.Default.PowerSettingsNew,
                        iconTint = MaterialTheme.colorScheme.error,
                        onClick = { showKillAppDialog = true }
                    )

                    SettingsDivider()

                    SettingsRow(
                        title = "Reset Entire App",
                        subtitle = "Permanently wipe database and all user settings",
                        icon = Icons.Default.DeleteForever,
                        iconTint = MaterialTheme.colorScheme.error,
                        onClick = { showResetDialog = true }
                    )
                }
            }

            Spacer(modifier = Modifier.height(100.dp))
        }
    }
            }
        }
    }

    if (showPaymentAppRouting) {
        PaymentAppRoutingSheet(
            onDismiss = { showPaymentAppRouting = false }
        )
    }
}

// =============================================================================
// COMPOSE PREVIEWS FOR EVERY THEME
// =============================================================================
@Preview(name = "Settings - Light Theme", showBackground = true)
@Composable
fun SettingsScreenPreview_Light() {
    KanriTheme(themeMode = ThemeMode.LIGHT) {
        SettingsScreen(onBack = {})
    }
}

@Preview(name = "Settings - Dark Theme", showBackground = true)
@Composable
fun SettingsScreenPreview_Dark() {
    KanriTheme(themeMode = ThemeMode.DARK) {
        SettingsScreen(onBack = {})
    }
}

@Preview(name = "Settings - AMOLED Theme", showBackground = true)
@Composable
fun SettingsScreenPreview_Amoled() {
    KanriTheme(themeMode = ThemeMode.AMOLED) {
        SettingsScreen(onBack = {})
    }
}

@Preview(name = "Settings - Glass Theme", showBackground = true)
@Composable
fun SettingsScreenPreview_Glass() {
    KanriTheme(themeMode = ThemeMode.GLASS) {
        SettingsScreen(onBack = {})
    }
}
