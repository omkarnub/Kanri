package com.omkarnub.kanri.ui.profile

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.omkarnub.kanri.ui.common.KanriGlassAlertDialog
import com.omkarnub.kanri.ui.common.kokonut.KokonutAvatarSelectorDialog
import com.omkarnub.kanri.ui.common.KanriGlassDatePickerDialog
import com.omkarnub.kanri.ui.common.kanriGlassTextFieldColors
import com.omkarnub.kanri.ui.common.kanriPrimaryButtonColors
import com.omkarnub.kanri.ui.theme.LocalKanriGlass
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.omkarnub.kanri.ui.common.GlassLevel
import com.omkarnub.kanri.ui.common.KanriGlassCard
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omkarnub.kanri.data.backup.BackupRepository
import com.omkarnub.kanri.data.export.ExportScheduler
import com.omkarnub.kanri.data.profile.UserProfilePreferences
import com.omkarnub.kanri.ui.backup.BackupRestoreSheet
import com.omkarnub.kanri.ui.export.ExportStatementSheet
import com.omkarnub.kanri.ui.theme.Panchang
import com.omkarnub.kanri.util.rememberKanriHaptics
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberKanriHaptics()

    androidx.activity.compose.BackHandler {
        onClose()
    }

    val profilePrefs = remember { UserProfilePreferences.getInstance(context) }
    val currentUserName by profilePrefs.userNameFlow.collectAsState()
    val currentUserDob by profilePrefs.userDobFlow.collectAsState()
    val profilePhotoPath by profilePrefs.profilePhotoPathFlow.collectAsState()
    val avatarVariant by profilePrefs.avatarVariantFlow.collectAsState()

    val exportSchedule by ExportScheduler.scheduleFlow.collectAsState()
    val isAutoMonthly = exportSchedule == ExportScheduler.ExportSchedule.MONTHLY

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showBirthdayPicker by remember { mutableStateOf(false) }
    var showPhotoOptionsDialog by remember { mutableStateOf(false) }
    var showExportStatementSheet by remember { mutableStateOf(false) }
    var showBackupRestoreSheet by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val backupRepository = remember { BackupRepository(context) }

    // Launcher for picking profile image
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val success = profilePrefs.savePhotoFromUri(uri)
            if (success) {
                haptics.success()
                Toast.makeText(context, "Profile picture updated", Toast.LENGTH_SHORT).show()
            } else {
                haptics.warning()
                Toast.makeText(context, "Failed to load picture", Toast.LENGTH_SHORT).show()
            }
        }
    }

    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportPassphraseInput by remember { mutableStateOf("") }

    var isPendingRestoreEncrypted by remember { mutableStateOf(false) }
    var restorePassphraseInput by remember { mutableStateOf("") }
    var restoreReplaceExisting by remember { mutableStateOf(false) }

    // Direct Export Launcher
    val exportDataLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val pass = pendingExportPassphrase
                val result = backupRepository.exportBackupToUri(uri, pass)
                result.onSuccess {
                    haptics.success()
                    val msg = if (pass != null) "Encrypted backup exported successfully" else "Data exported successfully"
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }.onFailure {
                    haptics.warning()
                    Toast.makeText(context, "Could not export backup. Please try again.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Direct Import Launcher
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

    // Export Passphrase Dialog
    if (showExportDialog) {
        KanriGlassAlertDialog(
            onDismissRequest = { showExportDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.CloudUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text("Export Backup", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    Text(
                        "Set a passphrase to encrypt your backup file with AES-GCM (recommended). Leave blank to export as plain JSON.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = exportPassphraseInput,
                        onValueChange = { exportPassphraseInput = it },
                        label = { Text("Backup Passphrase (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExportDialog = false
                        pendingExportPassphrase = exportPassphraseInput.trim().ifEmpty { null }
                        val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                        exportDataLauncher.launch("kanri_backup_$timestamp.json")
                    },
                    colors = kanriPrimaryButtonColors()
                ) {
                    Text("Export")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Restore confirmation dialog
    if (pendingRestoreUri != null) {
        val targetUri = pendingRestoreUri!!
        KanriGlassAlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    if (isPendingRestoreEncrypted) "Restore Encrypted Backup" else "Restore Data Backup?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        if (isPendingRestoreEncrypted)
                            "This backup is protected with AES-GCM encryption. Enter the passphrase to decrypt and restore."
                        else
                            "Restoring will import all transactions and categories. Existing local records will be merged safely without deletion.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isPendingRestoreEncrypted) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = restorePassphraseInput,
                            onValueChange = { restorePassphraseInput = it },
                            label = { Text("Enter Passphrase") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        modifier = Modifier.clickable { restoreReplaceExisting = !restoreReplaceExisting }
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = restoreReplaceExisting,
                            onCheckedChange = { restoreReplaceExisting = it }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Replace all existing local data",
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
                                Toast.makeText(
                                    context,
                                    "Restored ${stats.transactionCount} transactions successfully",
                                    Toast.LENGTH_SHORT
                                ).show()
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

    // Reusable Sheets
    if (showExportStatementSheet) {
        ExportStatementSheet(onDismiss = { showExportStatementSheet = false })
    }

    if (showBackupRestoreSheet) {
        BackupRestoreSheet(onDismiss = { showBackupRestoreSheet = false })
    }

    // Birthday Date Picker Dialog
    if (showBirthdayPicker) {
        val initialDateMillis = remember(currentUserDob) {
            try {
                if (currentUserDob.isNotBlank()) {
                    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                    sdf.parse(currentUserDob)?.time ?: System.currentTimeMillis()
                } else System.currentTimeMillis()
            } catch (_: Exception) {
                System.currentTimeMillis()
            }
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialDateMillis)
        KanriGlassDatePickerDialog(
            onDismissRequest = { showBirthdayPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                            val formatted = formatter.format(Date(millis))
                            profilePrefs.userDob = formatted
                            haptics.success()
                            Toast.makeText(context, "Birthday saved: $formatted", Toast.LENGTH_SHORT).show()
                            com.omkarnub.kanri.util.BirthdayHelper.checkAndTriggerBirthdayNotification(context)
                        }
                        showBirthdayPicker = false
                    }
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBirthdayPicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Kokonut Avatar Selector Dialog (12 Presets + Custom Photo Upload)
    if (showPhotoOptionsDialog) {
        KokonutAvatarSelectorDialog(
            onDismiss = { showPhotoOptionsDialog = false },
            onAvatarSelected = {
                showPhotoOptionsDialog = false
                haptics.success()
                Toast.makeText(context, "Avatar updated", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Edit Profile Modal Sheet / Dialog
    if (showEditProfileDialog) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showEditProfileDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable { showEditProfileDialog = false },
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = false) {}
                ) {
                    com.omkarnub.kanri.ui.common.kokonut.KokonutAvatarPicker(
                        title = "Edit Profile",
                        submitLabel = "Save",
                        initialName = currentUserName,
                        initialVariant = avatarVariant,
                        onComplete = { newName, newVariant, pickedPhoto ->
                            showEditProfileDialog = false
                            profilePrefs.userName = newName
                            profilePrefs.avatarVariant = newVariant
                            if (pickedPhoto == null) {
                                profilePrefs.removeProfilePhoto()
                            }
                            haptics.success()
                            Toast.makeText(context, "Profile details saved", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                    )
                }
            }
        }
    }

    val tokens = LocalKanriGlass.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = if (tokens != null) Color.Transparent else MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "PROFILE",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = Panchang,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                            fontSize = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    // Back button on Top Left as requested
                    IconButton(
                        onClick = {
                            haptics.tick()
                            onClose()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                actions = {
                    // Settings icon on Top Right as requested
                    IconButton(
                        onClick = {
                            haptics.tick()
                            onOpenSettings()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Open Settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (tokens != null) Color.Transparent else MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // =========================================================================
            // 1. USER DETAILS HERO CARD (Avatar, Name, DOB)
            // =========================================================================
            KanriGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                level = GlassLevel.Blur
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Circular Avatar with Photo or Monogram
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .clickable {
                                haptics.click()
                                showEditProfileDialog = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        com.omkarnub.kanri.ui.common.kokonut.KanriUserAvatar(
                            name = currentUserName,
                            variant = avatarVariant,
                            photoPath = profilePhotoPath,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Camera / Edit badge
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Change photo",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // User Name
                    Text(
                        text = currentUserName,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Date of Birth row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                haptics.click()
                                showBirthdayPicker = true
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cake,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (currentUserDob.isNotBlank()) currentUserDob else "Set Date of Birth",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (currentUserDob.isNotBlank())
                                MaterialTheme.colorScheme.onSurfaceVariant
                            else
                                MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Quick Edit Profile Action Button
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                haptics.click()
                                showEditProfileDialog = true
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Edit Details",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // 2. STATEMENTS & REPORTS SECTION
            // =========================================================================
            ProfileSectionHeader(title = "STATEMENTS & REPORTS")
            KanriGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                level = GlassLevel.Blur
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Generate Statement
                    ProfileMenuRow(
                        icon = Icons.Default.PictureAsPdf,
                        title = "Generate Statement",
                        subtitle = "Export custom PDF or CSV report with category breakdowns",
                        onClick = {
                            haptics.click()
                            showExportStatementSheet = true
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(12.dp))

                    // Monthly Automatic Statement Toggle Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EventRepeat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Monthly Automatic Statement",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Automatically compile and save monthly financial statement on the 1st",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Switch(
                            checked = isAutoMonthly,
                            onCheckedChange = { checked ->
                                haptics.tick()
                                val newSched = if (checked) {
                                    ExportScheduler.ExportSchedule.MONTHLY
                                } else {
                                    ExportScheduler.ExportSchedule.OFF
                                }
                                ExportScheduler.setSchedule(context, newSched)
                                Toast.makeText(
                                    context,
                                    if (checked) "Monthly automated statements enabled" else "Monthly statements disabled",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.primary,
                                checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }

            // =========================================================================
            // 3. DATA MANAGEMENT (Export & Import)
            // =========================================================================
            ProfileSectionHeader(title = "DATA MANAGEMENT")
            KanriGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                level = GlassLevel.Blur
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Export Data
                    ProfileMenuRow(
                        icon = Icons.Default.CloudUpload,
                        title = "Export Data",
                        subtitle = "Create encrypted offline JSON backup file of all records",
                        onClick = {
                            haptics.click()
                            exportPassphraseInput = ""
                            showExportDialog = true
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(12.dp))

                    // Import Data
                    ProfileMenuRow(
                        icon = Icons.Default.CloudDownload,
                        title = "Import Data",
                        subtitle = "Restore database and categories from an existing backup",
                        onClick = {
                            haptics.click()
                            importDataLauncher.launch(arrayOf("application/json", "*/*"))
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ProfileSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.Bold
        ),
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileDialog(
    currentName: String,
    currentDob: String,
    onDismiss: () -> Unit,
    onSave: (newName: String, newDob: String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var dob by remember { mutableStateOf(currentDob) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        KanriGlassDatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                            dob = formatter.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    KanriGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Edit Profile Details", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    placeholder = { Text("Your name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = kanriGlassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = dob,
                    onValueChange = { dob = it },
                    label = { Text("Date of Birth") },
                    placeholder = { Text("e.g. 14 Aug 2000") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = kanriGlassTextFieldColors(),
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(
                                imageVector = Icons.Default.Cake,
                                contentDescription = "Pick date",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name.trim(), dob.trim())
                },
                enabled = name.trim().isNotBlank(),
                colors = kanriPrimaryButtonColors()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
