package com.omkarnub.kanri.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omkarnub.kanri.data.db.KanriDatabase
import com.omkarnub.kanri.data.notification.PaymentAppPreferences
import com.omkarnub.kanri.data.notification.PaymentAppRule
import com.omkarnub.kanri.ui.common.InstalledAppLogoIcon
import com.omkarnub.kanri.ui.common.GlassLevel
import com.omkarnub.kanri.ui.common.KanriGlassCard
import com.omkarnub.kanri.ui.common.KanriModalBottomSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentAppRoutingSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val appPrefs = remember { PaymentAppPreferences.getInstance(context) }
    val allRules by appPrefs.rulesFlow.collectAsStateWithLifecycle()
    val installedPackageNames = remember(context) {
        val pm = context.packageManager
        PaymentAppPreferences.SUPPORTED_APPS
            .map { it.packageName }
            .filter { pkg ->
                try {
                    pm.getPackageInfo(pkg, 0)
                    true
                } catch (_: Exception) {
                    false
                }
            }
            .toSet()
    }
    val rules = remember(allRules, installedPackageNames) {
        allRules.filter { it.app.packageName in installedPackageNames }
    }
    val db = remember { KanriDatabase.getDatabase(context) }
    val confirmedAccounts by remember { db.bankAccountDao().observeConfirmedAccounts() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val goals by remember { db.savingsGoalDao().getActiveGoals() }.collectAsStateWithLifecycle(initialValue = emptyList())

    val routeOptions = remember(confirmedAccounts, goals) {
        buildList {
            add(PaymentAppRule.ROUTE_AUTO to "Auto")
            add(PaymentAppRule.ROUTE_ONLINE to "Online")
            add(PaymentAppRule.ROUTE_CASH to "Cash")
            confirmedAccounts.forEach { acc -> add("BANK:${acc.id}" to acc.displayLabel) }
            goals.forEach { goal -> add("GOAL:${goal.id}" to "Goal: ${goal.title}") }
        }
    }

    KanriModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Payment Apps & Routing",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Choose which UPI apps Kanri listens to and optionally route an app (like FamPay) to a specific account or savings goal.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (rules.isEmpty()) {
                KanriGlassCard(
                    level = GlassLevel.Flat,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No supported UPI or payment apps are currently installed on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(rules, key = { it.app.packageName }) { rule ->
                    KanriGlassCard(
                        level = GlassLevel.Flat,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    InstalledAppLogoIcon(packageName = rule.app.packageName, fallbackName = rule.app.logoKey, size = 32.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = rule.app.displayName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (rule.isEnabled) "Detecting notifications" else "Ignored",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = rule.isEnabled,
                                    onCheckedChange = { enabled ->
                                        appPrefs.setAppEnabled(rule.app.packageName, enabled)
                                    }
                                )
                            }

                            if (rule.isEnabled) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    routeOptions.forEach { (key, label) ->
                                        val selected = rule.routeTarget == key
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { appPrefs.setRouteTarget(rule.app.packageName, key) }
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}
