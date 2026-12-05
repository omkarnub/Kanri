package com.omkarnub.kanri.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import com.omkarnub.kanri.ui.common.BankLogoIcon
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import com.omkarnub.kanri.ui.common.GlassLevel
import com.omkarnub.kanri.ui.common.KanriGlassCard
import com.omkarnub.kanri.ui.theme.LocalKanriGlass
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omkarnub.kanri.data.wallet.WalletBalances
import com.omkarnub.kanri.data.wallet.WalletPreferences
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.blur
import com.omkarnub.kanri.ui.common.AnimatedNumberText
import com.omkarnub.kanri.ui.theme.ExpenseRed
import com.omkarnub.kanri.ui.theme.IncomeGreen
import com.omkarnub.kanri.util.CurrencyUtils
import com.omkarnub.kanri.util.rememberKanriHaptics
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * "Manage money Balance" Home Card.
 * Positioned below Expense Overview.
 * Displays Cash Balance and Online Balance with clean typography matching the app.
 * Tapping the card or arrow opens the full WalletSheet containing all tools & menus.
 */
@Composable
fun ManageMoneyBalanceCard(
    balances: WalletBalances,
    onClick: () -> Unit,
    onSetupClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val walletPrefs = remember { WalletPreferences.getInstance(context) }
    val isSpoilerEnabled by walletPrefs.isBalanceSpoilerEnabledFlow.collectAsState()
    val tokens = LocalKanriGlass.current
    val haptics = rememberKanriHaptics()

    // Independent reveal states for Cash and Online balances
    var isCashRevealed by remember(isSpoilerEnabled) { mutableStateOf(!isSpoilerEnabled) }
    var isOnlineRevealed by remember(isSpoilerEnabled) { mutableStateOf(!isSpoilerEnabled) }
    val areAllRevealed = isCashRevealed && isOnlineRevealed

    val secondaryLabelColor = tokens?.textPrimary?.copy(alpha = 0.80f)
        ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f)

    if (!balances.isConfigured) {
        // Unconfigured minimal setup card
        KanriGlassCard(
            modifier = modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "Wallets, tap to set up Cash and Online balances"
                },
            level = GlassLevel.Blur,
            shape = RoundedCornerShape(24.dp),
            onClick = onSetupClick
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Wallets",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp
                        ),
                        color = secondaryLabelColor
                    )

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Set Up Balances",
                        tint = secondaryLabelColor,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Text(
                        text = "Tap to set up Cash & Online balances",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        return
    }

    val zeroTodayText = "${CurrencyUtils.formatCurrency(0.0)} today"
    val cashTodayNet = balances.cashTodayNet
    val cashFlowText = when {
        cashTodayNet > 0.0001 -> "+${CurrencyUtils.formatCurrency(cashTodayNet)} today"
        cashTodayNet < -0.0001 -> "${CurrencyUtils.formatCurrency(cashTodayNet)} today"
        else -> zeroTodayText
    }
    val cashFlowColor = when {
        cashTodayNet > 0.0001 -> IncomeGreen
        cashTodayNet < -0.0001 -> ExpenseRed
        else -> secondaryLabelColor
    }

    val onlineTodayNet = balances.onlineTodayNet
    val onlineFlowText = when {
        onlineTodayNet > 0.0001 -> "+${CurrencyUtils.formatCurrency(onlineTodayNet)} today"
        onlineTodayNet < -0.0001 -> "${CurrencyUtils.formatCurrency(onlineTodayNet)} today"
        else -> zeroTodayText
    }
    val onlineFlowColor = when {
        onlineTodayNet > 0.0001 -> IncomeGreen
        onlineTodayNet < -0.0001 -> ExpenseRed
        else -> secondaryLabelColor
    }

    // Configured Minimalist Card
    KanriGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                val cashDesc = if (isCashRevealed) "${CurrencyUtils.formatCurrency(balances.cash)}, today: $cashFlowText" else "hidden"
                val onlineDesc = if (isOnlineRevealed) "${CurrencyUtils.formatCurrency(balances.online)}, today: $onlineFlowText" else "hidden"
                contentDescription = "Wallets. Cash: $cashDesc. Online: $onlineDesc." 
            },
        level = GlassLevel.Blur,
        shape = RoundedCornerShape(24.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            // Header Row: Title & Action Icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Wallets",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    ),
                    color = secondaryLabelColor
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            haptics.click()
                            val target = !areAllRevealed
                            isCashRevealed = target
                            isOnlineRevealed = target
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (areAllRevealed) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = if (areAllRevealed) "Hide all balances" else "Reveal all balances",
                            tint = secondaryLabelColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Open Full Wallet Window",
                        tint = secondaryLabelColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Minimalist Balances Row: Cash Balance & Online Balance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cash Balance
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = "Cash Balance",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryLabelColor
                        )
                        IconButton(
                            onClick = {
                                haptics.click()
                                isCashRevealed = !isCashRevealed
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = if (isCashRevealed) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (isCashRevealed) "Hide cash balance" else "Reveal cash balance",
                                tint = secondaryLabelColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    BlurredBalanceAmount(
                        amount = balances.cash,
                        isBlurred = !isCashRevealed,
                        onReveal = { isCashRevealed = !isCashRevealed },
                        horizontalAlignment = Alignment.Start
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = cashFlowText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        ),
                        color = cashFlowColor
                    )
                }

                // Online Balance (3D Vertical Flipboard when multiple bank accounts exist)
                val bankSlots = remember(balances.bankAccountSummaries, balances.online) {
                    val list = balances.bankAccountSummaries
                    if (list.size >= 2) {
                        // Cycle through individual bank accounts + an "All Online" summary slot
                        list.map { Triple(it.bankName as String?, it.displayLabel, it.balance) } +
                            listOf(Triple(null, "All Online", balances.online))
                    } else if (list.size == 1) {
                        listOf(Triple(list[0].bankName as String?, list[0].displayLabel, balances.online))
                    } else {
                        listOf(Triple(null, "Online Balance", balances.online))
                    }
                }
                var flipIndex by remember(bankSlots.size) { mutableIntStateOf(0) }
                var flipDirection by remember { mutableIntStateOf(1) } // +1 swipe up (next), -1 swipe down (prev)
                val safeIndex = flipIndex.coerceIn(0, (bankSlots.size - 1).coerceAtLeast(0))
                val canFlip = bankSlots.size > 1

                val flipGestureModifier = if (canFlip) {
                    Modifier.pointerInput(bankSlots.size) {
                        var accumulatedDy = 0f
                        var flippedThisGesture = false
                        detectVerticalDragGestures(
                            onDragStart = {
                                accumulatedDy = 0f
                                flippedThisGesture = false
                            },
                            onVerticalDrag = { change, dragAmount ->
                                if (!flippedThisGesture) {
                                    accumulatedDy += dragAmount
                                    if (accumulatedDy < -28f) {
                                        change.consume()
                                        flippedThisGesture = true
                                        flipDirection = 1
                                        flipIndex = (flipIndex + 1) % bankSlots.size
                                        haptics.tick()
                                    } else if (accumulatedDy > 28f) {
                                        change.consume()
                                        flippedThisGesture = true
                                        flipDirection = -1
                                        flipIndex = (flipIndex - 1 + bankSlots.size) % bankSlots.size
                                        haptics.tick()
                                    }
                                }
                            }
                        )
                    }
                } else Modifier

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .then(flipGestureModifier),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedContent(
                        targetState = safeIndex,
                        transitionSpec = {
                            val dir = flipDirection
                            ContentTransform(
                                targetContentEnter = slideInVertically(
                                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                                    initialOffsetY = { fullH -> if (dir >= 0) fullH / 2 else -fullH / 2 }
                                ) + fadeIn(tween(220)),
                                initialContentExit = slideOutVertically(
                                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                                    targetOffsetY = { fullH -> if (dir >= 0) -fullH / 2 else fullH / 2 }
                                ) + fadeOut(tween(180))
                            )
                        },
                        label = "onlineBankFlipboard",
                        modifier = Modifier.weight(1f)
                    ) { idx ->
                        val (slotBankName, slotLabel, slotAmount) = bankSlots[idx.coerceIn(0, bankSlots.lastIndex)]
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    cameraDistance = 14f * density
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = if (canFlip) {
                                    Modifier.clickable {
                                        flipDirection = 1
                                        flipIndex = (flipIndex + 1) % bankSlots.size
                                        haptics.tick()
                                    }
                                } else Modifier
                            ) {
                                if (slotBankName != null) {
                                    BankLogoIcon(bankName = slotBankName, size = 15.dp)
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.outline)
                                    )
                                }
                                Text(
                                    text = slotLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryLabelColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = {
                                        haptics.click()
                                        isOnlineRevealed = !isOnlineRevealed
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isOnlineRevealed) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = if (isOnlineRevealed) "Hide online balance" else "Reveal online balance",
                                        tint = secondaryLabelColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            BlurredBalanceAmount(
                                amount = slotAmount,
                                isBlurred = !isOnlineRevealed,
                                onReveal = { isOnlineRevealed = !isOnlineRevealed },
                                horizontalAlignment = Alignment.End
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = if (canFlip && slotBankName != null) "Swipe up for next bank" else onlineFlowText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp
                                ),
                                color = if (canFlip && slotBankName != null) secondaryLabelColor.copy(alpha = 0.7f) else onlineFlowColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Subtle vertical flipboard indicator dots when 2+ bank accounts exist
                    if (canFlip) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            bankSlots.indices.forEach { dotIdx ->
                                val active = dotIdx == safeIndex
                                Box(
                                    modifier = Modifier
                                        .size(width = 3.dp, height = if (active) 10.dp else 4.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (active) MaterialTheme.colorScheme.primary
                                            else secondaryLabelColor.copy(alpha = 0.35f)
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun BlurredBalanceAmount(
    amount: Double,
    isBlurred: Boolean,
    onReveal: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start
) {
    val haptics = rememberKanriHaptics()
    val animatedBlur by animateDpAsState(
        targetValue = if (isBlurred) 12.dp else 0.dp,
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "balanceBlurAnimation"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(
                onClick = {
                    haptics.click()
                    onReveal()
                }
            )
            .then(
                if (animatedBlur > 0.dp) {
                    Modifier.blur(animatedBlur)
                } else {
                    Modifier
                }
            ),
        contentAlignment = if (horizontalAlignment == Alignment.End) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && isBlurred) {
            Text(
                text = "••••••••",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        } else {
            AnimatedNumberText(
                text = CurrencyUtils.formatCurrency(amount),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = if (amount < 0) ExpenseRed else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
