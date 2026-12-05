package com.omkarnub.kanri.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import com.omkarnub.kanri.ui.common.GlassLevel
import com.omkarnub.kanri.ui.common.KanriGlassCard
import com.omkarnub.kanri.ui.common.KanriGlassAlertDialog
import com.omkarnub.kanri.ui.common.kanriPrimaryButtonColors
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omkarnub.kanri.ui.theme.Panchang

@Composable
fun PrivacyPolicyDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    KanriGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "PRIVACY POLICY",
                    fontFamily = Panchang,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "100% Offline-First • Zero Telemetry Guarantee",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Feature Pillars Banner
                KanriGlassCard(
                    shape = RoundedCornerShape(12.dp),
                    level = GlassLevel.Flat,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PolicyBadgeRow(icon = Icons.Default.VisibilityOff, text = "Zero Trackers & Zero Analytics SDKs")
                        PolicyBadgeRow(icon = Icons.Default.Lock, text = "100% On-Device Financial Storage")
                    }
                }

                // Section 1: Core Philosophy
                PolicySection(
                    title = "1. Data Sovereignty & Offline Architecture",
                    body = "Kanri is architected with strict data sovereignty. We do not operate proprietary user servers. All transactions, accounts, budgets, and categories are stored solely inside your device's private sandbox database. Balances are entered by the user and calculated locally; no balance data leaves the device. Your financial records are never harvested, monitored, sold, or shared."
                )

                // Section 2: Permissions Transparency
                Text(
                    text = "2. Device Permissions Breakdown",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )

                PermissionCard(
                    permissionName = "BIND_NOTIFICATION_LISTENER_SERVICE",
                    purpose = "Local Payment & Transaction Detection",
                    detail = "Parsed strictly on-device using local regex engines to auto-detect spend alerts and inbound payments from banking and UPI notifications. Never uploaded or saved on external servers."
                )

                PermissionCard(
                    permissionName = "SYSTEM_ALERT_WINDOW",
                    purpose = "Instant Category Popups",
                    detail = "Displays floating 1-tap categorization chips right after spending. Purely a local window manager display."
                )

                PermissionCard(
                    permissionName = "USE_BIOMETRIC",
                    purpose = "Ledger Security Lock",
                    detail = "Authenticates you via Android BiometricPrompt hardware security (TEE/Keystore). Kanri never reads biometric raw data."
                )

                PermissionCard(
                    permissionName = "INTERNET",
                    purpose = "Optional App Update Checks",
                    detail = "Used only when checking GitHub Releases for newer APK versions. Financial data never leaves your device."
                )

                // Section 3: Telemetry & Third Parties
                PolicySection(
                    title = "3. Zero Third-Party Telemetry",
                    body = "Kanri contains ZERO advertising SDKs (no AdMob) and ZERO analytics platforms (no Firebase Analytics, Google Analytics, or Facebook SDK). Local crash diagnostics remain exclusively on your device."
                )

                // Section 4: Data Deletion & Exports
                PolicySection(
                    title = "4. User Deletion & Export Rights",
                    body = "You have full ownership of your data. You can export complete records anytime as JSON, PDF, or CSV. You can also permanently wipe all databases and profile data with 1 tap via Settings > Danger Zone > Reset All Data."
                )

                // Contact
                KanriGlassCard(
                    shape = RoundedCornerShape(10.dp),
                    level = GlassLevel.Flat,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Developer Support",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "support@kanri.app • https://github.com/omkarnub/Kanri",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                colors = kanriPrimaryButtonColors()
            ) {
                Text("Got It")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    val browserIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://omkarnub.github.io/Kanri/")
                    )
                    try {
                        context.startActivity(browserIntent)
                    } catch (_: Exception) {
                        android.widget.Toast.makeText(
                            context,
                            "No browser app found to open link",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.OpenInBrowser,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Web Policy")
            }
        }
    )
}

@Composable
private fun PolicyBadgeRow(
    icon: ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PolicySection(
    title: String,
    body: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = body,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PermissionCard(
    permissionName: String,
    purpose: String,
    detail: String
) {
    KanriGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        level = GlassLevel.Flat
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = purpose,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = permissionName,
                    fontSize = 10.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = detail,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
