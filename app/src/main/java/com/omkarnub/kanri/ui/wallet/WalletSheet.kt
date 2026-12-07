package com.omkarnub.kanri.ui.wallet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.omkarnub.kanri.data.db.BankAccountEntity
import com.omkarnub.kanri.data.db.KanriDatabase
import com.omkarnub.kanri.data.wallet.WalletBalanceCalculator
import com.omkarnub.kanri.data.wallet.WalletPreferences
import com.omkarnub.kanri.data.wallet.WalletTxnRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import com.omkarnub.kanri.ui.theme.LocalKanriGlass
import com.omkarnub.kanri.ui.common.GlassLevel
import com.omkarnub.kanri.ui.common.KanriGlassAlertDialog
import com.omkarnub.kanri.ui.common.KanriGlassCard
import com.omkarnub.kanri.ui.common.KanriGlassDialog
import com.omkarnub.kanri.ui.common.KanriModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omkarnub.kanri.data.db.TransactionWithCategory
import com.omkarnub.kanri.data.wallet.WalletBalances
import com.omkarnub.kanri.ui.common.AnimatedNumberText
import com.omkarnub.kanri.ui.common.BankLogoIcon
import com.omkarnub.kanri.ui.home.TransactionListItem
import com.omkarnub.kanri.util.CurrencyUtils
import com.omkarnub.kanri.ui.search.WalletFilter
import com.omkarnub.kanri.ui.theme.ExpenseRed
import com.omkarnub.kanri.util.rememberKanriHaptics

/**
 * Frosted Glass Bottom Sheet for Wallets & Balances.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WalletSheet(
    balances: WalletBalances,
    recentTransactions: List<TransactionWithCategory>,
    onDismiss: () -> Unit,
    onCorrectBalanceClick: (wallet: String, currentBalance: Double) -> Unit,
    onMoveMoneyClick: () -> Unit,
    onEditOpeningBalancesClick: () -> Unit,
    onNavigateToFilteredHistory: (WalletFilter) -> Unit,
    onTransactionClick: (TransactionWithCategory) -> Unit
) {
    val haptics = rememberKanriHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { KanriDatabase.getDatabase(context) }
    val walletPrefs = remember { WalletPreferences.getInstance(context) }
    val isSpoilerEnabled by walletPrefs.isBalanceSpoilerEnabledFlow.collectAsStateWithLifecycle()
    var isCashRevealed by remember(isSpoilerEnabled) { mutableStateOf(!isSpoilerEnabled) }
    var isOnlineRevealed by remember(isSpoilerEnabled) { mutableStateOf(!isSpoilerEnabled) }
    val confirmedAccounts by remember { db.bankAccountDao().observeConfirmedAccounts() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val pendingAccounts by remember { db.bankAccountDao().observePendingAccounts() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val walletTxnRows = remember(recentTransactions) {
        recentTransactions.map { item ->
            val t = item.transaction
            WalletTxnRow(t.id, t.type, t.amount, t.wallet, t.transferToWallet, t.timestamp, t.isDuplicate, t.accountId, t.transferToAccountId)
        }
    }
    var showAddBankAccountDialog by remember { mutableStateOf(false) }
    var editingBankAccount by remember { mutableStateOf<Pair<BankAccountEntity, Double>?>(null) }
    val walletRepo = remember(context) { com.omkarnub.kanri.data.wallet.WalletRepository(context) }

    val tokens = LocalKanriGlass.current
    var showCorrectWalletPicker by remember { mutableStateOf(false) }

    KanriModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Manage Money Balance",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Cash in hand & online accounts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        haptics.tick()
                        onDismiss()
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Total Hero Card
            KanriGlassCard(
                level = GlassLevel.Flat,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "TOTAL LIQUID BALANCE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    AnimatedNumberText(
                        text = CurrencyUtils.formatCurrency(balances.total),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = if (balances.total < 0) ExpenseRed else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Dual Cards: Cash & Online
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Cash Card
                KanriGlassCard(
                    level = GlassLevel.Flat,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tick()
                        onCorrectBalanceClick("CASH", balances.cash)
                    }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cash",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { haptics.click(); isCashRevealed = !isCashRevealed },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isCashRevealed) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = if (isCashRevealed) "Hide cash balance" else "Reveal cash balance",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Correct Cash",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        AnimatedNumberText(
                            text = if (isCashRevealed) CurrencyUtils.formatCurrency(balances.cash) else "••••••••",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isCashRevealed && balances.cash < 0) ExpenseRed else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Online Card
                KanriGlassCard(
                    level = GlassLevel.Flat,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tick()
                        onCorrectBalanceClick("ONLINE", balances.online)
                    }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Online (Bank/UPI)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { haptics.click(); isOnlineRevealed = !isOnlineRevealed },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isOnlineRevealed) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = if (isOnlineRevealed) "Hide online balance" else "Reveal online balance",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Correct Online",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        AnimatedNumberText(
                            text = if (isOnlineRevealed) CurrencyUtils.formatCurrency(balances.online) else "••••••••",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isOnlineRevealed && balances.online < 0) ExpenseRed else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Pending Bank Account Discovery Banner (when a new account is detected in SMS)
            if (pendingAccounts.isNotEmpty()) {
                pendingAccounts.forEach { pending ->
                    val sameBankExisting = confirmedAccounts.firstOrNull {
                        it.bankName.equals(pending.bankName, ignoreCase = true)
                    }
                    KanriGlassCard(
                        level = GlassLevel.Flat,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BankLogoIcon(bankName = pending.bankName, size = 32.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "New account detected",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = pending.displayLabel,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                                verticalArrangement = Arrangement.Center
                            ) {
                                TextButton(onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        db.bankAccountDao().ignoreAccount(pending.id)
                                    }
                                }) { Text("Dismiss") }
                                if (sameBankExisting != null) {
                                    TextButton(onClick = {
                                        scope.launch(Dispatchers.IO) {
                                            com.omkarnub.kanri.data.wallet.BankAccountResolver.mergePendingIntoExisting(
                                                bankAccountDao = db.bankAccountDao(),
                                                transactionDao = db.transactionDao(),
                                                pending = pending,
                                                target = sameBankExisting
                                            )
                                            runCatching { com.omkarnub.kanri.widget.KanriWidgetsUpdater.updateAllWidgets(context) }
                                        }
                                    }) {
                                        Text(
                                            text = "Same as ${sameBankExisting.displayLabel}",
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                TextButton(onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        com.omkarnub.kanri.data.wallet.BankAccountResolver.confirmPendingAccount(
                                            bankAccountDao = db.bankAccountDao(),
                                            transactionDao = db.transactionDao(),
                                            pending = pending
                                        )
                                        runCatching { com.omkarnub.kanri.widget.KanriWidgetsUpdater.updateAllWidgets(context) }
                                    }
                                }) { Text("Add") }
                            }
                        }
                    }
                }
            }

            // Confirmed Bank Accounts Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BANK ACCOUNTS (${confirmedAccounts.size})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.0.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { showAddBankAccountDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Add bank account", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Account", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (confirmedAccounts.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    confirmedAccounts.forEach { acc ->
                        var isAccRevealed by remember(acc.id, isOnlineRevealed) { mutableStateOf(isOnlineRevealed) }
                        val accBalance = remember(acc, walletTxnRows) {
                            WalletBalanceCalculator.bankAccountBalance(
                                accountId = acc.id,
                                openingAmount = acc.openingBalance,
                                openingTimestamp = acc.openingTimestamp,
                                transactions = walletTxnRows
                            )
                        }
                        KanriGlassCard(
                            level = GlassLevel.Flat,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                haptics.click()
                                editingBankAccount = acc to accBalance
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BankLogoIcon(bankName = acc.bankName, size = 32.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = acc.displayLabel,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (acc.accountMask.isNotBlank() && !acc.nickname.isNullOrBlank()) {
                                        Text(
                                            text = "${acc.bankName} ${acc.accountMask}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (isAccRevealed) CurrencyUtils.formatCurrency(accBalance) else "••••••",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isAccRevealed && accBalance < 0) ExpenseRed else MaterialTheme.colorScheme.onSurface
                                    )
                                    IconButton(
                                        onClick = { haptics.click(); isAccRevealed = !isAccRevealed },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isAccRevealed) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Toggle ${acc.displayLabel} balance",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            haptics.click()
                                            editingBankAccount = acc to accBalance
                                        },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Tune,
                                            contentDescription = "Edit ${acc.displayLabel} balance",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Action Buttons Row: Correct Balance, Move Money, Edit Openings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Correct Balance Button
                KanriGlassCard(
                    level = GlassLevel.Flat,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.click()
                        showCorrectWalletPicker = true
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Correct",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Move Money Button (Strong/Primary Glass)
                KanriGlassCard(
                    level = GlassLevel.Strong,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.click()
                        onMoveMoneyClick()
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Move Money",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Edit Openings Button
                KanriGlassCard(
                    level = GlassLevel.Flat,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.click()
                        onEditOpeningBalancesClick()
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Baselines",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Recent Wallet Transactions Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RECENT TRANSACTIONS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "View all →",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        haptics.click()
                        onNavigateToFilteredHistory(WalletFilter.ALL)
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Recent 5 transactions
            if (recentTransactions.isEmpty()) {
                KanriGlassCard(
                    level = GlassLevel.Flat,
                    shape = RoundedCornerShape(tokens?.cornerRadius ?: 18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No recent transactions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                KanriGlassCard(
                    level = GlassLevel.Flat,
                    shape = RoundedCornerShape(tokens?.cornerRadius ?: 18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        recentTransactions.take(5).forEachIndexed { index, item ->
                            TransactionListItem(
                                item = item,
                                onClick = {
                                    haptics.click()
                                    onTransactionClick(item)
                                },
                                showDivider = index < recentTransactions.take(5).size - 1
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCorrectWalletPicker) {
        KanriGlassDialog(
            onDismissRequest = { showCorrectWalletPicker = false },
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Select Wallet to Correct",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))

                KanriGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    level = GlassLevel.Flat,
                    onClick = {
                        showCorrectWalletPicker = false
                        onCorrectBalanceClick("CASH", balances.cash)
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Cash Balance", fontWeight = FontWeight.SemiBold)
                        Text(CurrencyUtils.formatCurrency(balances.cash), fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                KanriGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    level = GlassLevel.Flat,
                    onClick = {
                        showCorrectWalletPicker = false
                        onCorrectBalanceClick("ONLINE", balances.online)
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Online (Bank/UPI) Balance", fontWeight = FontWeight.SemiBold)
                        Text(CurrencyUtils.formatCurrency(balances.online), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showAddBankAccountDialog) {
        var bankNameInput by remember { mutableStateOf("") }
        var maskInput by remember { mutableStateOf("") }
        var openingInput by remember { mutableStateOf("") }
        KanriGlassAlertDialog(
            onDismissRequest = { showAddBankAccountDialog = false },
            title = { Text("Add Bank Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bankNameInput,
                        onValueChange = { bankNameInput = it },
                        label = { Text("Bank name (e.g. HDFC Bank)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = maskInput,
                        onValueChange = { maskInput = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Last 4 digits (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = openingInput,
                        onValueChange = { openingInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Opening balance (${CurrencyUtils.getCurrencySymbol()})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = bankNameInput.isNotBlank(),
                    onClick = {
                        val opening = openingInput.toDoubleOrNull() ?: 0.0
                        val rawName = bankNameInput.trim()
                        val rawDigits = maskInput.trim()
                        scope.launch(Dispatchers.IO) {
                            com.omkarnub.kanri.data.wallet.BankAccountResolver.addOrMergeManualAccount(
                                bankAccountDao = db.bankAccountDao(),
                                transactionDao = db.transactionDao(),
                                rawBankName = rawName,
                                rawLast4Digits = rawDigits,
                                openingBalance = opening
                            )
                            runCatching { com.omkarnub.kanri.widget.KanriWidgetsUpdater.updateAllWidgets(context) }
                        }
                        showAddBankAccountDialog = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddBankAccountDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingBankAccount?.let { (targetAcc, currentAccBalance) ->
        var desiredBalanceText by remember(targetAcc.id) {
            mutableStateOf(
                if (kotlin.math.abs(currentAccBalance - currentAccBalance.toLong()) < 0.005) {
                    currentAccBalance.toLong().toString()
                } else {
                    String.format(java.util.Locale.US, "%.2f", currentAccBalance)
                }
            )
        }
        var nicknameInput by remember(targetAcc.id) { mutableStateOf(targetAcc.nickname ?: "") }
        var maskInput by remember(targetAcc.id) { mutableStateOf(targetAcc.accountMask.filter { it.isDigit() }.takeLast(4)) }
        var makeDefault by remember(targetAcc.id) { mutableStateOf(targetAcc.isDefault) }

        KanriGlassAlertDialog(
            onDismissRequest = { editingBankAccount = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BankLogoIcon(bankName = targetAcc.bankName, size = 28.dp)
                    Text(targetAcc.displayLabel)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Adjusting balance reconciles the opening baseline without altering transaction history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = desiredBalanceText,
                        onValueChange = { raw ->
                            val filtered = buildString {
                                var hasDot = false
                                raw.forEachIndexed { i, ch ->
                                    when {
                                        ch == '-' && i == 0 -> append(ch)
                                        ch.isDigit() -> append(ch)
                                        ch == '.' && !hasDot -> { hasDot = true; append(ch) }
                                    }
                                }
                            }
                            desiredBalanceText = filtered
                        },
                        label = { Text("Current balance (${CurrencyUtils.getCurrencySymbol()})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nicknameInput,
                        onValueChange = { nicknameInput = it },
                        label = { Text("Nickname (optional, e.g. Salary HDFC)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = maskInput,
                        onValueChange = { maskInput = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Last 4 digits (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!targetAcc.isDefault) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { makeDefault = !makeDefault }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Set as default online account",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (makeDefault) "Yes" else "No",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                walletRepo.archiveBankAccount(targetAcc.id)
                            }
                            editingBankAccount = null
                        }
                    ) {
                        Text("Remove Bank Account", color = ExpenseRed)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsedBalance = desiredBalanceText.toDoubleOrNull()
                        val cleanMask = if (maskInput.isNotBlank()) "••$maskInput" else ""
                        val cleanNick = nicknameInput.trim().ifBlank { null }
                        scope.launch(Dispatchers.IO) {
                            db.bankAccountDao().updateAccountDetails(targetAcc.id, cleanNick, cleanMask)
                            if (parsedBalance != null && parsedBalance.isFinite()) {
                                walletRepo.correctBankAccountBalance(targetAcc.id, parsedBalance)
                            }
                            if (makeDefault && !targetAcc.isDefault) {
                                walletRepo.setDefaultBankAccount(targetAcc.id)
                            }
                            com.omkarnub.kanri.widget.KanriWidgetsUpdater.updateAllWidgets(context)
                        }
                        editingBankAccount = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingBankAccount = null }) { Text("Cancel") }
            }
        )
    }
}
