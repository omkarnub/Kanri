@file:OptIn(dev.chrisbanes.haze.ExperimentalHazeApi::class)

package com.omkarnub.kanri.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omkarnub.kanri.ui.common.KanriGlassTheme
import com.omkarnub.kanri.ui.common.rememberKanriGlassTheme
import com.omkarnub.kanri.ui.theme.DarkOffWhite
import com.omkarnub.kanri.ui.theme.GlassCapabilities
import com.omkarnub.kanri.ui.theme.KanriMotion
import com.omkarnub.kanri.ui.theme.LocalKanriGlass
import com.omkarnub.kanri.ui.theme.ThemeMode
import com.omkarnub.kanri.util.rememberKanriHaptics
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.launch

/**
 * Minimalist Frosted Glass Navigation Dock:
 * - Consumes unified KanriGlassTokens (zero duplicated color/tint math).
 * - Uses scoped live Haze at 0.35x inputScale to blur scrolling tab content behind the dock.
 * - Zero-layout graphicsLayer press & entrance animations for locked 120 FPS.
 */
@Composable
fun KanriFloatingDock(
    selectedTab: KanriTab,
    onTabSelected: (KanriTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAddMenuOpen: Boolean = false,
    hazeState: HazeState? = null,
    themeMode: ThemeMode? = null
) {
    val dockTheme = rememberKanriGlassTheme(themeMode)
    val tokens = LocalKanriGlass.current
    val isBlurCapable = GlassCapabilities.isBlurEnabled()

    val dockEntrance = remember { Animatable(0f) }
    val addButtonEntrance = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            dockEntrance.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f)
            )
        }
        launch {
            addButtonEntrance.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f)
            )
        }
    }

    Row(
        modifier = modifier
            .padding(horizontal = 10.dp)
            .padding(bottom = 8.dp)
            .navigationBarsPadding(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        val pillShape = RoundedCornerShape(32.dp)
        val pillModifier = if (tokens != null) {
            val dockBlur = (tokens.blurRadius * 0.75f).coerceIn(0.dp, 18.dp)
            val useHaze = isBlurCapable && hazeState != null && dockBlur > 0.dp
            val dockGradient = remember(tokens.dockTopSurface, tokens.dockBottomSurface) {
                Brush.verticalGradient(listOf(tokens.dockTopSurface, tokens.dockBottomSurface))
            }
            val glassHazeStyle = remember(tokens.dockBottomSurface, tokens.dockTint, dockBlur) {
                HazeStyle(
                    backgroundColor = tokens.dockBottomSurface,
                    tint = HazeTint(tokens.dockTint),
                    blurRadius = dockBlur,
                    noiseFactor = 0f
                )
            }
            val borderBrush = remember(tokens.borderStart, tokens.borderEnd) {
                Brush.linearGradient(listOf(tokens.borderStart, tokens.borderEnd))
            }

            Modifier
                .weight(1f)
                .height(64.dp)
                .graphicsLayer {
                    translationY = (1f - dockEntrance.value) * 60.dp.toPx()
                    alpha = dockEntrance.value
                    scaleX = 0.94f + 0.06f * dockEntrance.value
                    scaleY = 0.94f + 0.06f * dockEntrance.value
                }
                .clip(pillShape)
                .then(
                    if (useHaze && hazeState != null) {
                        Modifier
                            .hazeEffect(state = hazeState, style = glassHazeStyle) {
                                inputScale = HazeInputScale.Fixed(0.35f)
                            }

                    } else {
                        Modifier.background(dockGradient)
                    }
                )
                .border(
                    width = tokens.borderWidth,
                    brush = borderBrush,
                    shape = pillShape
                )
        } else {
            val isDark = dockTheme.activeContentColor == DarkOffWhite
            val useDarkFrost = isDark && isBlurCapable && hazeState != null
            val darkFrostStyle = remember {
                HazeStyle(
                    backgroundColor = Color(0xFF161618).copy(alpha = 0.34f),
                    tint = HazeTint(Color.White.copy(alpha = 0.08f)),
                    blurRadius = 18.dp,
                    noiseFactor = 0f
                )
            }
            val dockBg = if (isDark) {
                Color(0xFF18181B).copy(alpha = 0.72f)
            } else {
                Color(0xFFFAF9F5).copy(alpha = 0.92f)
            }
            val dockBorder = if (isDark) {
                BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f))
            } else {
                BorderStroke(0.8.dp, Color(0xFF161616).copy(alpha = 0.10f))
            }
            Modifier
                .weight(1f)
                .height(64.dp)
                .graphicsLayer {
                    translationY = (1f - dockEntrance.value) * 60.dp.toPx()
                    alpha = dockEntrance.value
                    scaleX = 0.96f + 0.04f * dockEntrance.value
                    scaleY = 0.96f + 0.04f * dockEntrance.value
                }
                .clip(pillShape)
                .then(
                    if (useDarkFrost && hazeState != null) {
                        Modifier.hazeEffect(state = hazeState, style = darkFrostStyle) {
                            inputScale = HazeInputScale.Fixed(0.35f)
                        }
                    } else {
                        Modifier.background(dockBg)
                    }
                )
                .border(dockBorder, shape = pillShape)
        }

        val tabs = KanriTab.entries
        val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
        val latestSelectedTab by rememberUpdatedState(selectedTab)
        val latestOnTabSelected by rememberUpdatedState(onTabSelected)
        val dockHaptics = rememberKanriHaptics()
        var trackWidthPx by remember { mutableFloatStateOf(0f) }

        val animatedTabIndex by animateFloatAsState(
            targetValue = selectedIndex.toFloat(),
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 460f),
            label = "dockSlidingPill"
        )
        val isLightDockSurface = tokens == null && dockTheme.activeContentColor != DarkOffWhite
        val slidingPillColor = if (isLightDockSurface) {
            Color(0xFF161616).copy(alpha = 0.08f)
        } else {
            Color.White.copy(alpha = 0.11f)
        }

        Box(
            modifier = pillModifier
                .onSizeChanged { trackWidthPx = it.width.toFloat() }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        val w = trackWidthPx
                        if (w > 0f) {
                            val idx = ((change.position.x / w) * tabs.size).toInt().coerceIn(0, tabs.lastIndex)
                            val target = tabs[idx]
                            if (target != latestSelectedTab) {
                                dockHaptics.tick()
                                latestOnTabSelected(target)
                            }
                        }
                    }
                }
        ) {
            // Fluid sliding active indicator pill (pure graphicsLayer translation, zero relayout)
            if (trackWidthPx > 0f) {
                val insetPx = with(androidx.compose.ui.platform.LocalDensity.current) { 5.dp.toPx() }
                val usableW = (trackWidthPx - insetPx * 2f).coerceAtLeast(1f)
                val slotW = usableW / tabs.size
                val slotWDp = with(androidx.compose.ui.platform.LocalDensity.current) { slotW.toDp() }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(vertical = 5.dp)
                        .fillMaxHeight()
                        .width(slotWDp)
                        .graphicsLayer {
                            translationX = insetPx + animatedTabIndex * slotW
                        }
                        .clip(RoundedCornerShape(26.dp))
                        .background(slidingPillColor)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                tabs.forEach { tab ->
                    DockTabItem(
                        tab = tab,
                        isSelected = selectedTab == tab,
                        onClick = { onTabSelected(tab) },
                        dockTheme = dockTheme,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        DockAddButton(
            onClick = onAddClick,
            isAddMenuOpen = isAddMenuOpen,
            dockTheme = dockTheme,
            hazeState = hazeState,
            modifier = Modifier
                .size(64.dp)
                .graphicsLayer {
                    translationY = (1f - addButtonEntrance.value) * 60.dp.toPx()
                    alpha = addButtonEntrance.value
                    scaleX = 0.90f + 0.10f * addButtonEntrance.value
                    scaleY = 0.90f + 0.10f * addButtonEntrance.value
                }
        )
    }
}

@Composable
private fun DockTabItem(
    tab: KanriTab,
    isSelected: Boolean,
    onClick: () -> Unit,
    dockTheme: KanriGlassTheme,
    modifier: Modifier = Modifier
) {
    val tokens = LocalKanriGlass.current
    val haptics = rememberKanriHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1.0f,
        animationSpec = KanriMotion.PressSpring,
        label = "tabScale"
    )

    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
        label = "tabIconScale"
    )

    val dotScale by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 460f),
        label = "tabDotScale"
    )

    val isLightDock = tokens == null && dockTheme.activeContentColor != DarkOffWhite
    val targetAlpha = if (isSelected) 1.0f else if (isLightDock) 0.60f else 0.75f
    val baseColor = if (isLightDock) dockTheme.activeContentColor else Color.White

    val contentColor by animateColorAsState(
        targetValue = baseColor.copy(alpha = targetAlpha),
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "tabColor"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (!isSelected) {
                        haptics.tick()
                    }
                    onClick()
                }
            )
            .padding(horizontal = 2.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                scaleX = iconScale
                scaleY = iconScale
            }
        ) {
            when (tab) {
                KanriTab.HOME -> HomeDockIcon(tint = contentColor, isSelected = isSelected, size = 22.dp)
                KanriTab.INSIGHTS -> AnalyticsDockIcon(tint = contentColor, isSelected = isSelected, size = 22.dp)
                KanriTab.LEND_BORROW -> LendBorrowDockIcon(tint = contentColor, isSelected = isSelected, size = 22.dp)
                KanriTab.GOALS -> GoalsDockIcon(tint = contentColor, isSelected = isSelected, size = 22.dp)
            }

            Spacer(modifier = Modifier.height(2.dp))

            val isLendBorrow = tab == KanriTab.LEND_BORROW
            AnimatedContent(
                targetState = tab.title,
                transitionSpec = {
                    (slideInVertically(
                        initialOffsetY = { it / 4 },
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                    ) + fadeIn(animationSpec = tween(200))).togetherWith(
                        slideOutVertically(
                            targetOffsetY = { -it / 4 },
                            animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
                        ) + fadeOut(animationSpec = tween(150))
                    )
                },
                label = "tabTextMotion"
            ) { titleText ->
                Text(
                    text = titleText,
                    color = contentColor,
                    fontSize = if (isLendBorrow) 8.5.sp else 9.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                    letterSpacing = if (isLendBorrow) (-0.5).sp else (-0.2).sp
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Box(
                modifier = Modifier
                    .size(4.dp)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                        alpha = dotScale
                    }
                    .background(color = baseColor, shape = CircleShape)
            )
        }
    }
}

@Composable
private fun DockAddButton(
    onClick: () -> Unit,
    isAddMenuOpen: Boolean = false,
    dockTheme: KanriGlassTheme,
    hazeState: HazeState?,
    modifier: Modifier = Modifier
) {
    val tokens = LocalKanriGlass.current
    val isBlurCapable = GlassCapabilities.isBlurEnabled()
    val haptics = rememberKanriHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1.0f,
        animationSpec = KanriMotion.PressSpring,
        label = "addButtonScale"
    )

    val targetRotation = if (isAddMenuOpen) 45f else (if (isPressed) 45f else 0f)
    val rotation by animateFloatAsState(
        targetValue = targetRotation,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
        label = "addButtonRotation"
    )

    val buttonModifier = if (tokens != null) {
        val dockBlur = (tokens.blurRadius * 0.75f).coerceIn(0.dp, 18.dp)
        val useHaze = isBlurCapable && hazeState != null && dockBlur > 0.dp
        val dockGradient = remember(tokens.dockTopSurface, tokens.dockBottomSurface) {
            Brush.verticalGradient(listOf(tokens.dockTopSurface, tokens.dockBottomSurface))
        }
        val glassHazeStyle = remember(tokens.dockBottomSurface, tokens.dockTint, dockBlur) {
            HazeStyle(
                backgroundColor = tokens.dockBottomSurface,
                tint = HazeTint(tokens.dockTint),
                blurRadius = dockBlur,
                noiseFactor = 0f
            )
        }
        val borderBrush = remember(tokens.borderStart, tokens.borderEnd) {
            Brush.linearGradient(listOf(tokens.borderStart, tokens.borderEnd))
        }

        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .then(
                if (useHaze && hazeState != null) {
                    Modifier
                        .hazeEffect(state = hazeState, style = glassHazeStyle) {
                            inputScale = HazeInputScale.Fixed(0.35f)
                        }

                } else {
                    Modifier.background(dockGradient)
                }
            )
            .border(width = tokens.borderWidth, brush = borderBrush, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.click()
                    onClick()
                }
            )
    } else {
        val isDark = dockTheme.activeContentColor == DarkOffWhite
        val useDarkFrost = isDark && isBlurCapable && hazeState != null
        val darkFrostStyle = remember {
            HazeStyle(
                backgroundColor = Color(0xFF161618).copy(alpha = 0.34f),
                tint = HazeTint(Color.White.copy(alpha = 0.08f)),
                blurRadius = 18.dp,
                noiseFactor = 0f
            )
        }
        val dockBg = if (isDark) {
            Color(0xFF18181B).copy(alpha = 0.72f)
        } else {
            Color(0xFFFAF9F5).copy(alpha = 0.92f)
        }
        val dockBorder = if (isDark) {
            BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f))
        } else {
            BorderStroke(0.8.dp, Color(0xFF161616).copy(alpha = 0.10f))
        }
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .then(
                if (useDarkFrost && hazeState != null) {
                    Modifier.hazeEffect(state = hazeState, style = darkFrostStyle) {
                        inputScale = HazeInputScale.Fixed(0.35f)
                    }
                } else {
                    Modifier.background(dockBg)
                }
            )
            .border(dockBorder, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.click()
                    onClick()
                }
            )
    }

    Box(
        modifier = buttonModifier,
        contentAlignment = Alignment.Center
    ) {
        val addIconColor = if (tokens != null || dockTheme.activeContentColor == DarkOffWhite) {
            Color.White
        } else {
            dockTheme.addButtonIconColor
        }
        AddDockIcon(
            tint = addIconColor,
            size = 28.dp,
            strokeWidth = 2.2.dp,
            modifier = Modifier.graphicsLayer { rotationZ = rotation }
        )
    }
}
