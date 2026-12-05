@file:OptIn(dev.chrisbanes.haze.ExperimentalHazeApi::class)

package com.omkarnub.kanri.ui.common

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.View
import android.view.ViewParent
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.PopupProperties
import com.omkarnub.kanri.ui.theme.DarkOffWhite
import com.omkarnub.kanri.ui.theme.GlassCapabilities
import com.omkarnub.kanri.ui.theme.KanriGlassTokens
import com.omkarnub.kanri.ui.theme.LocalKanriGlass
import com.omkarnub.kanri.ui.theme.ThemeMode
import com.omkarnub.kanri.ui.theme.ThemePreferences
import com.omkarnub.kanri.util.rememberKanriHaptics
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.launch

enum class GlassLevel {
    Blur,
    Flat,
    Strong,
    Dock,
    EntrySheet
}

/**
 * Scoped CompositionLocal for live scrolling-content HazeState (used ONLY by floating
 * in-window overlays like KanriFloatingDock and AddExpenseIncomePopup).
 */
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/**
 * High-performance Modifier.Node implementing "Blur Once, Sample Everywhere".
 *
 * - Reads [positionInRoot] in onGloballyPositioned and invalidates ONLY the Draw phase
 *   (zero recomposition, zero relayout during 120Hz scrolling).
 * - Samples the single pre-blurred backdrop texture from [BlurredBackdropHolder] in ~0.05ms.
 * - Draws calibrated surface tint, subtle top-edge specular sheen, and crisp specular rim border
 *   in a single draw pass with zero extra offscreen shadow layers.
 */
private data class KanriGlassSurfaceElement(
    val backdropHolder: BlurredBackdropHolder?,
    val shape: Shape,
    val baseFill: Color,
    val tintFill: Color,
    val topSheenColor: Color,
    val borderStart: Color,
    val borderEnd: Color,
    val borderWidth: Dp,
    val sampleBackdrop: Boolean,
    val isPressed: Boolean
) : ModifierNodeElement<KanriGlassSurfaceNode>() {

    override fun create(): KanriGlassSurfaceNode = KanriGlassSurfaceNode(
        backdropHolder = backdropHolder,
        shape = shape,
        baseFill = baseFill,
        tintFill = tintFill,
        topSheenColor = topSheenColor,
        borderStart = borderStart,
        borderEnd = borderEnd,
        borderWidth = borderWidth,
        sampleBackdrop = sampleBackdrop,
        isPressed = isPressed
    )

    override fun update(node: KanriGlassSurfaceNode) {
        val shapeChanged = node.shape != shape
        val colorsChanged = node.borderStart != borderStart ||
            node.borderEnd != borderEnd ||
            node.topSheenColor != topSheenColor
        node.backdropHolder = backdropHolder
        node.shape = shape
        node.baseFill = baseFill
        node.tintFill = tintFill
        node.topSheenColor = topSheenColor
        node.borderStart = borderStart
        node.borderEnd = borderEnd
        node.borderWidth = borderWidth
        node.sampleBackdrop = sampleBackdrop
        node.isPressed = isPressed
        if (shapeChanged) node.invalidateGeometry()
        if (colorsChanged) node.invalidateBrushes()
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "kanriGlassSurface"
        properties["sampleBackdrop"] = sampleBackdrop
        properties["borderWidth"] = borderWidth
    }
}

private class KanriGlassSurfaceNode(
    var backdropHolder: BlurredBackdropHolder?,
    var shape: Shape,
    var baseFill: Color,
    var tintFill: Color,
    var topSheenColor: Color,
    var borderStart: Color,
    var borderEnd: Color,
    var borderWidth: Dp,
    var sampleBackdrop: Boolean,
    var isPressed: Boolean
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    private var positionInRoot: Offset = Offset.Zero
    private var cachedSize: Size = Size.Unspecified
    private var cachedOutline: Outline? = null
    private var cachedPath: Path? = null
    private var cachedBorderBrush: Brush? = null
    private var cachedSheenBrush: Brush? = null

    fun invalidateGeometry() {
        cachedSize = Size.Unspecified
        cachedOutline = null
        cachedPath = null
    }

    fun invalidateBrushes() {
        cachedBorderBrush = null
        cachedSheenBrush = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val newPos = coordinates.positionInRoot()
        if (newPos != positionInRoot) {
            positionInRoot = newPos
            if (sampleBackdrop) {
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        if (size.width <= 0f || size.height <= 0f) {
            drawContent()
            return
        }

        if (cachedSize != size || cachedOutline == null) {
            cachedSize = size
            val outline = shape.createOutline(size, layoutDirection, this)
            cachedOutline = outline
            cachedPath = Path().apply { addOutline(outline) }
            cachedBorderBrush = null
            cachedSheenBrush = null
        }

        val outline = cachedOutline ?: return
        val clipPath = cachedPath ?: return

        val borderBrush = cachedBorderBrush ?: Brush.linearGradient(
            colors = listOf(borderStart, borderEnd),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        ).also { cachedBorderBrush = it }

        val sheenBrush = cachedSheenBrush ?: Brush.verticalGradient(
            colors = listOf(topSheenColor, Color.Transparent),
            startY = 0f,
            endY = (size.height * 0.34f).coerceAtLeast(1f)
        ).also { cachedSheenBrush = it }

        clipPath(clipPath) {
            if (sampleBackdrop) {
                val holder = backdropHolder
                if (holder != null) {
                    // Observe backdrop updates strictly in Draw phase (0 recompositions)
                    @Suppress("UNUSED_VARIABLE")
                    val tick = holder.version
                    val layer = holder.blurredLayer
                    val bmp = holder.fallbackBitmap
                    val scaleX = holder.layerScaleX.coerceAtLeast(0.02f)
                    val scaleY = holder.layerScaleY.coerceAtLeast(0.02f)
                    if (layer != null) {
                        val invScaleX = 1f / scaleX
                        val invScaleY = 1f / scaleY
                        withTransform({
                            translate(left = -positionInRoot.x, top = -positionInRoot.y)
                            scale(invScaleX, invScaleY, pivot = Offset.Zero)
                        }) {
                            drawLayer(layer)
                        }
                    } else if (bmp != null && holder.hostWidthPx > 0 && holder.hostHeightPx > 0) {
                        withTransform({
                            translate(left = -positionInRoot.x, top = -positionInRoot.y)
                        }) {
                            drawImage(
                                image = bmp,
                                dstSize = IntSize(holder.hostWidthPx, holder.hostHeightPx)
                            )
                        }
                    }
                }
            }

            if (baseFill.alpha > 0f) {
                drawRect(color = baseFill)
            }
            if (tintFill.alpha > 0f) {
                drawRect(color = tintFill)
            }
            // Top white sheen removed for clean, uniform frosted glass
            if (isPressed) {
                drawRect(color = Color.White.copy(alpha = 0.06f))
            }

            this@draw.drawContent()
        }

        val strokePx = borderWidth.toPx()
        if (strokePx > 0f && (borderStart.alpha > 0f || borderEnd.alpha > 0f)) {
            drawOutline(
                outline = outline,
                brush = borderBrush,
                style = Stroke(width = strokePx)
            )
        }
    }
}

/**
 * Unified glass modifier supporting all hierarchy levels with zero per-card GPU blur avalanche:
 * - [GlassLevel.Blur]: Samples the single pre-blurred backdrop texture in Draw phase (120 FPS).
 * - [GlassLevel.Flat]: Performant translucent fill + hairline rim border, no backdrop sampling.
 * - [GlassLevel.Dock]: Live Haze over scrolling tab content (strictly for the floating dock).
 * - [GlassLevel.Strong]: Live Haze when in-window [hazeState] is provided, or pre-blurred backdrop/fallback.
 * - [GlassLevel.EntrySheet]: Deep frosted glass for amount pads and entry drawers.
 *
 * When no glass theme is active (LocalKanriGlass == null), seamlessly renders calibrated
 * solid Material surfaces to preserve Light, Dark, AMOLED, and System themes regression-free.
 */
fun Modifier.kanriGlass(
    level: GlassLevel = GlassLevel.Blur,
    shape: Shape? = null,
    hazeState: HazeState? = null,
    onClick: (() -> Unit)? = null
): Modifier = composed {
    val tokens = LocalKanriGlass.current
    val isBlurCapable = GlassCapabilities.isBlurEnabled()
    val backdropHolder = LocalBlurredBackdrop.current
    val overlayHaze = hazeState ?: LocalHazeState.current

    val effectiveShape = remember(tokens?.cornerRadius, shape) {
        when {
            tokens != null && (shape == null || shape == RoundedCornerShape(24.dp) || shape == RoundedCornerShape(20.dp)) -> {
                RoundedCornerShape(tokens.cornerRadius)
            }
            else -> shape ?: RoundedCornerShape(24.dp)
        }
    }

    val haptics = if (onClick != null) rememberKanriHaptics() else null
    val interactionSource = if (onClick != null) remember { MutableInteractionSource() } else null
    val isPressed = if (interactionSource != null) {
        interactionSource.collectIsPressedAsState().value
    } else {
        false
    }

    val animScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glass_press_scale"
    )

    val scaleModifier = if (onClick != null) {
        Modifier.graphicsLayer {
            scaleX = animScale
            scaleY = animScale
        }
    } else {
        Modifier
    }

    if (tokens != null) {
        val wantsBlur = isBlurCapable && tokens.blurRadius > 0.dp
        val glassBorderWidth = tokens.borderWidth.coerceIn(0.6.dp, 1.2.dp)

        // Live Haze is reserved strictly for floating overlays (Dock / in-window Strong popup / EntrySheet)
        // when a scrolling-content HazeState is explicitly available.
        val activeOverlayHaze = if (
            wantsBlur &&
            (level == GlassLevel.Dock || level == GlassLevel.Strong || level == GlassLevel.EntrySheet)
        ) {
            overlayHaze
        } else {
            null
        }

        val surfaceModifier = if (activeOverlayHaze != null) {
            val hazeBlur = when (level) {
                GlassLevel.Dock -> (tokens.blurRadius * 0.75f).coerceIn(8.dp, 18.dp)
                GlassLevel.Strong -> (tokens.blurRadius * 0.90f).coerceIn(10.dp, 22.dp)
                GlassLevel.EntrySheet -> 24.dp
                else -> tokens.blurRadius.coerceAtMost(20.dp)
            }
            val (bg, tint) = when (level) {
                GlassLevel.Dock -> tokens.dockBottomSurface to tokens.dockTint
                GlassLevel.Strong -> tokens.strongSurface to tokens.strongTint
                GlassLevel.EntrySheet -> tokens.entrySheetSurface to tokens.entrySheetTint
                else -> tokens.cardSurface to tokens.cardTint
            }
            val hazeStyle = remember(bg, tint, hazeBlur) {
                HazeStyle(
                    backgroundColor = bg,
                    tint = HazeTint(tint),
                    blurRadius = hazeBlur,
                    noiseFactor = 0f
                )
            }
            val borderBrush = remember(tokens.borderStart, tokens.borderEnd) {
                Brush.linearGradient(
                    colors = listOf(tokens.borderStart, tokens.borderEnd),
                    start = Offset.Zero,
                    end = Offset.Infinite
                )
            }
            this
                .then(scaleModifier)
                .clip(effectiveShape)
                .hazeEffect(state = activeOverlayHaze, style = hazeStyle) {
                    inputScale = HazeInputScale.Fixed(0.35f)
                }
                .border(width = glassBorderWidth, brush = borderBrush, shape = effectiveShape)
        } else {
            // Fast 120 FPS DrawModifierNode path: samples single pre-blurred backdrop layer (0 blur passes on scroll)
            val sampleBackdrop = isBlurCapable && level != GlassLevel.Flat && backdropHolder != null
            val (baseFill, tintFill, topSheen) = when (level) {
                GlassLevel.Blur -> {
                    if (sampleBackdrop) {
                        Triple(tokens.cardSurface, tokens.cardTint, tokens.topSheenColor)
                    } else if (isBlurCapable) {
                        Triple(tokens.cardSurface, tokens.cardTint, tokens.topSheenColor * 0.7f)
                    } else {
                        Triple(tokens.fallbackSurface, Color.Transparent, Color.Transparent)
                    }
                }
                GlassLevel.Flat -> Triple(tokens.flatSurface, Color.Transparent, Color.Transparent)
                GlassLevel.Dock -> Triple(tokens.dockBottomSurface, tokens.dockTint, tokens.topSheenColor)
                GlassLevel.Strong -> {
                    if (sampleBackdrop) {
                        Triple(tokens.strongSurface, tokens.strongTint, tokens.topSheenColor * 0.8f)
                    } else {
                        Triple(tokens.fallbackSurface, tokens.strongTint, tokens.topSheenColor * 0.5f)
                    }
                }
                GlassLevel.EntrySheet -> {
                    if (sampleBackdrop) {
                        Triple(tokens.entrySheetSurface, tokens.entrySheetTint, tokens.topSheenColor * 0.7f)
                    } else {
                        Triple(tokens.fallbackSurface, tokens.entrySheetTint, Color.Transparent)
                    }
                }
            }

            this
                .then(scaleModifier)
                .then(
                    KanriGlassSurfaceElement(
                        backdropHolder = backdropHolder,
                        shape = effectiveShape,
                        baseFill = baseFill,
                        tintFill = tintFill,
                        topSheenColor = topSheen,
                        borderStart = tokens.borderStart,
                        borderEnd = tokens.borderEnd,
                        borderWidth = glassBorderWidth,
                        sampleBackdrop = sampleBackdrop,
                        isPressed = isPressed
                    )
                )
        }

        if (onClick != null && interactionSource != null) {
            surfaceModifier.clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics?.click()
                    onClick()
                }
            )
        } else {
            surfaceModifier
        }
    } else {
        // Solid themes (Light, Dark, AMOLED, System):
        val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

        val cardBg = when (level) {
            GlassLevel.Strong, GlassLevel.EntrySheet -> if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color(0xFFFFFFFF)
            GlassLevel.Blur -> if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFFFFFFF)
            GlassLevel.Dock -> if (isDark) MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f) else Color(0xFFFAF9F5).copy(alpha = 0.88f)
            GlassLevel.Flat -> if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainer
        }

        val borderBrush = if (isDark) {
            Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.04f))
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.15f)
                )
            )
        }

        val shadowElevation = when (level) {
            GlassLevel.Strong, GlassLevel.EntrySheet -> if (isDark) 6.dp else 2.5.dp
            GlassLevel.Blur, GlassLevel.Dock -> if (isDark) 3.dp else 1.dp
            GlassLevel.Flat -> 0.dp
        }

        val spotShadow = if (isDark) Color.Black.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.035f)
        val ambientShadow = if (isDark) Color.Black.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.015f)

        this
            .then(scaleModifier)
            .then(
                if (shadowElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = shadowElevation,
                        shape = effectiveShape,
                        spotColor = spotShadow,
                        ambientColor = ambientShadow
                    )
                } else Modifier
            )
            .clip(effectiveShape)
            .background(cardBg)
            .border(
                width = 0.8.dp,
                brush = borderBrush,
                shape = effectiveShape
            )
            .then(
                if (onClick != null && interactionSource != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClick = onClick
                    )
                } else Modifier
            )
    }
}

private operator fun Color.times(alphaScale: Float): Color =
    this.copy(alpha = (this.alpha * alphaScale).coerceIn(0f, 1f))

/**
 * Convenience composable for a glass card.
 */
@Composable
fun KanriGlassCard(
    modifier: Modifier = Modifier,
    level: GlassLevel = GlassLevel.Blur,
    shape: Shape? = null,
    hazeState: HazeState? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.kanriGlass(
            level = level,
            shape = shape,
            hazeState = hazeState,
            onClick = onClick
        )
    ) {
        content()
    }
}

/**
 * Convenience composable for a glass pill.
 */
@Composable
fun KanriGlassPill(
    modifier: Modifier = Modifier,
    level: GlassLevel = GlassLevel.Flat,
    hazeState: HazeState? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    KanriGlassCard(
        modifier = modifier,
        level = level,
        shape = CircleShape,
        hazeState = hazeState,
        onClick = onClick,
        content = content
    )
}

/**
 * Convenience composable for a text glass pill.
 */
@Composable
fun KanriGlassPill(
    text: String,
    modifier: Modifier = Modifier,
    level: GlassLevel = GlassLevel.Flat,
    hazeState: HazeState? = null,
    onClick: (() -> Unit)? = null
) {
    KanriGlassPill(
        modifier = modifier,
        level = level,
        hazeState = hazeState,
        onClick = onClick
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Legacy theme tokens preserved for backwards compatibility with existing UI components.
 * Driven directly by [KanriGlassTokens] so values never drift from the main glass engine.
 */
data class KanriGlassTheme(
    val glassBorder: BorderStroke,
    val activeContentColor: Color,
    val inactiveContentColor: Color,
    val addButtonIconColor: Color,
    val shadowColor: Color,
    val shadowElevation: Dp,
    val hazeStyle: HazeStyle,
    val popupHazeStyle: HazeStyle,
    val fallbackBackgroundColor: Color
)

fun getKanriGlassTheme(
    themeMode: ThemeMode,
    glassTokens: KanriGlassTokens? = null
): KanriGlassTheme {
    return when (themeMode) {
        ThemeMode.GLASS -> {
            val tokens = glassTokens ?: com.omkarnub.kanri.ui.theme.GlassTokens
            val isBlurZero = tokens.blurRadius <= 0.dp
            val dockBlur = if (isBlurZero) 0.dp else (tokens.blurRadius * 0.75f).coerceIn(8.dp, 18.dp)
            val popupBlur = if (isBlurZero) 0.dp else (tokens.blurRadius * 0.95f).coerceIn(10.dp, 22.dp)
            KanriGlassTheme(
                glassBorder = BorderStroke(
                    tokens.borderWidth,
                    Brush.linearGradient(listOf(tokens.borderStart, tokens.borderEnd))
                ),
                activeContentColor = DarkOffWhite,
                inactiveContentColor = Color(0x99FFFFFF),
                addButtonIconColor = DarkOffWhite,
                shadowColor = tokens.shadow,
                shadowElevation = 4.dp,
                hazeStyle = HazeStyle(
                    backgroundColor = tokens.dockBottomSurface,
                    tint = HazeTint(tokens.dockTint),
                    blurRadius = dockBlur,
                    noiseFactor = 0f
                ),
                popupHazeStyle = HazeStyle(
                    backgroundColor = tokens.strongSurface,
                    tint = HazeTint(tokens.strongTint),
                    blurRadius = popupBlur,
                    noiseFactor = 0f
                ),
                fallbackBackgroundColor = tokens.fallbackSurface
            )
        }

        ThemeMode.DARK, ThemeMode.MATERIAL_YOU -> KanriGlassTheme(
            glassBorder = BorderStroke(0.8.dp, Color(0x38FFFFFF)),
            activeContentColor = DarkOffWhite,
            inactiveContentColor = Color(0x99FFFFFF),
            addButtonIconColor = DarkOffWhite,
            shadowColor = Color.Black.copy(alpha = 0.40f),
            shadowElevation = 10.dp,
            hazeStyle = HazeStyle(
                backgroundColor = Color(0xFF141414).copy(alpha = 0.80f),
                tint = HazeTint(Color.White.copy(alpha = 0.08f)),
                blurRadius = 18.dp,
                noiseFactor = 0f
            ),
            popupHazeStyle = HazeStyle(
                backgroundColor = Color(0xFF141414).copy(alpha = 0.90f),
                tint = HazeTint(Color(0xFF0A0A0A).copy(alpha = 0.45f)),
                blurRadius = 22.dp,
                noiseFactor = 0f
            ),
            fallbackBackgroundColor = Color(0xFF161616).copy(alpha = 0.86f)
        )

        ThemeMode.AMOLED -> KanriGlassTheme(
            glassBorder = BorderStroke(0.8.dp, Color(0x40FFFFFF)),
            activeContentColor = DarkOffWhite,
            inactiveContentColor = Color(0x99FFFFFF),
            addButtonIconColor = DarkOffWhite,
            shadowColor = Color.Black.copy(alpha = 0.55f),
            shadowElevation = 10.dp,
            hazeStyle = HazeStyle(
                backgroundColor = Color(0xFF000000).copy(alpha = 0.84f),
                tint = HazeTint(Color.White.copy(alpha = 0.06f)),
                blurRadius = 18.dp,
                noiseFactor = 0f
            ),
            popupHazeStyle = HazeStyle(
                backgroundColor = Color(0xFF000000).copy(alpha = 0.92f),
                tint = HazeTint(Color(0xFF000000).copy(alpha = 0.55f)),
                blurRadius = 22.dp,
                noiseFactor = 0f
            ),
            fallbackBackgroundColor = Color(0xFF000000).copy(alpha = 0.88f)
        )

        ThemeMode.LIGHT -> KanriGlassTheme(
            glassBorder = BorderStroke(0.8.dp, Color(0xFF161616).copy(alpha = 0.12f)),
            activeContentColor = Color(0xFF000000),
            inactiveContentColor = Color(0x80000000),
            addButtonIconColor = Color(0xFF000000),
            shadowColor = Color.Black.copy(alpha = 0.06f),
            shadowElevation = 6.dp,
            hazeStyle = HazeStyle(
                backgroundColor = Color(0xFFFAF9F5).copy(alpha = 0.82f),
                tint = HazeTint(Color.White.copy(alpha = 0.18f)),
                blurRadius = 18.dp,
                noiseFactor = 0f
            ),
            popupHazeStyle = HazeStyle(
                backgroundColor = Color(0xFFFAF9F5).copy(alpha = 0.94f),
                tint = HazeTint(Color.White.copy(alpha = 0.45f)),
                blurRadius = 22.dp,
                noiseFactor = 0f
            ),
            fallbackBackgroundColor = Color(0xFFFAF9F5).copy(alpha = 0.88f)
        )
    }
}

@Composable
fun rememberKanriGlassTheme(
    themeMode: ThemeMode? = null
): KanriGlassTheme {
    val context = LocalContext.current
    val themePrefs = remember { ThemePreferences.getInstance(context) }
    val currentThemeMode by themePrefs.themeModeFlow.collectAsStateWithLifecycle()
    val effectiveThemeMode = themeMode ?: currentThemeMode
    val glassTokens = LocalKanriGlass.current

    return remember(effectiveThemeMode, glassTokens) {
        getKanriGlassTheme(effectiveThemeMode, glassTokens)
    }
}

fun Modifier.frostedGlass(
    glassTheme: KanriGlassTheme,
    hazeState: HazeState? = null,
    shape: Shape = RoundedCornerShape(20.dp),
    applyShadow: Boolean = true
): Modifier = this
    .then(
        if (applyShadow) {
            Modifier.shadow(
                elevation = glassTheme.shadowElevation,
                shape = shape,
                spotColor = glassTheme.shadowColor,
                ambientColor = glassTheme.shadowColor.copy(alpha = glassTheme.shadowColor.alpha * 0.6f)
            )
        } else {
            Modifier
        }
    )
    .clip(shape)
    .background(glassTheme.fallbackBackgroundColor)
    .then(
        if (hazeState != null) {
            Modifier.hazeEffect(
                state = hazeState,
                style = glassTheme.hazeStyle
            ) {
                inputScale = HazeInputScale.Fixed(0.35f)
            }
        } else {
            Modifier
        }
    )
    .border(
        border = glassTheme.glassBorder,
        shape = shape
    )

/**
 * DropdownMenu opens a separate Android Popup Window, so we intentionally avoid
 * cross-window Haze here and use a crisp frosted surface + specular rim border.
 */
@Composable
fun KanriDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    shape: Shape = RoundedCornerShape(20.dp),
    properties: PopupProperties = PopupProperties(focusable = true),
    content: @Composable ColumnScope.() -> Unit
) {
    val glassTheme = rememberKanriGlassTheme()
    val tokens = LocalKanriGlass.current

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        properties = properties,
        shape = shape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        modifier = modifier
            .clip(shape)
            .background(tokens?.fallbackSurface ?: glassTheme.fallbackBackgroundColor)
            .border(glassTheme.glassBorder, shape)
    ) {
        content()
    }
}

@Composable
fun KanriDropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .clickable(
                enabled = enabled,
                onClick = onClick,
                interactionSource = interactionSource,
                indication = ripple(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        Box(modifier = Modifier.weight(1f)) {
            text()
        }
        if (trailingIcon != null) {
            trailingIcon()
        }
    }
}

/**
 * Resolves the underlying native Dialog Window from Compose hierarchy.
 */
fun View.findDialogWindow(): Window? {
    var p: ViewParent? = parent
    while (p != null) {
        if (p is DialogWindowProvider) {
            return p.window
        }
        if (p is View) {
            val ctx = p.context
            if (ctx is DialogWindowProvider) {
                return ctx.window
            }
            if (ctx is android.app.Dialog) {
                return ctx.window
            }
        }
        p = p.parent
    }
    var ctx: Context? = context
    while (ctx is ContextWrapper) {
        if (ctx is DialogWindowProvider) {
            return ctx.window
        }
        if (ctx is android.app.Dialog) {
            return ctx.window
        }
        ctx = ctx.baseContext
    }
    return null
}

fun applyWindowBlur(window: Window?, blurRadiusPx: Int = 96) {
    if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        try {
            if (blurRadiusPx > 0) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                val params = window.attributes
                params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                params.blurBehindRadius = blurRadiusPx.coerceIn(0, 160)
                window.attributes = params
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            }
        } catch (_: Exception) {}
    }
}

/**
 * Frosted Glass Bottom Sheet matching Kanri's glass tokens across all screens.
 * Uses native API 31+ SurfaceFlinger window blur (zero cross-window Haze conflicts)
 * and automatically boosts opacity to [KanriGlassTokens.fallbackSurface] if the OS/OEM
 * has disabled cross-window blur.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KanriModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState? = null,
    dragHandle: @Composable (() -> Unit)? = {
        val tokens = LocalKanriGlass.current
        Box(
            modifier = Modifier
                .padding(vertical = 12.dp)
                .size(width = 44.dp, height = 5.dp)
                .clip(CircleShape)
                .background(
                    if (tokens != null) tokens.textTertiary.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
                )
        )
    },
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalKanriGlass.current
    val crossWindowBlurOk = GlassCapabilities.isCrossWindowBlurEnabled()

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        contentColor = tokens?.textPrimary ?: MaterialTheme.colorScheme.onSurface,
        scrimColor = if (tokens != null) {
            Color.Black.copy(alpha = if (crossWindowBlurOk) 0.40f else 0.55f)
        } else {
            BottomSheetDefaults.ScrimColor
        },
        shape = shape,
        dragHandle = null,
        modifier = modifier
    ) {
        val view = LocalView.current
        val density = LocalDensity.current
        val blurRadiusPx = remember(tokens, density, crossWindowBlurOk) {
            if (!crossWindowBlurOk) 0
            else {
                val dpVal = (tokens?.blurRadius ?: 28.dp).coerceAtMost(36.dp)
                if (dpVal <= 0.dp) 0 else with(density) { dpVal.roundToPx() }.coerceIn(0, 160)
            }
        }
        DisposableEffect(view, blurRadiusPx) {
            fun attachBlur() {
                val window = view.findDialogWindow()
                if (window != null) {
                    applyWindowBlur(window, blurRadiusPx)
                }
            }
            attachBlur()
            val listener = object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    attachBlur()
                }
                override fun onViewDetachedFromWindow(v: View) {}
            }
            view.addOnAttachStateChangeListener(listener)
            view.post { attachBlur() }
            onDispose {
                view.removeOnAttachStateChangeListener(listener)
            }
        }

        val sheetBg = if (tokens != null) {
            if (crossWindowBlurOk) tokens.strongSurface else tokens.fallbackSurface
        } else {
            val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color(0xFFFFFFFF)
        }

        val sheetBorder = if (tokens != null) {
            Brush.linearGradient(
                colors = listOf(tokens.borderStart, tokens.borderEnd),
                start = Offset.Zero,
                end = Offset.Infinite
            )
        } else {
            val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            if (isDark) {
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.04f)))
            } else {
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.15f)
                    )
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(sheetBg)
                .then(
                    if (tokens != null) {
                        Modifier.background(
                            Brush.verticalGradient(
                                listOf(tokens.topSheenColor, Color.Transparent)
                            )
                        )
                    } else Modifier
                )
                .border(
                    width = tokens?.borderWidth ?: 0.8.dp,
                    brush = sheetBorder,
                    shape = shape
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                if (dragHandle != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        dragHandle()
                    }
                }
                CompositionLocalProvider(
                    LocalBlurredBackdrop provides null,
                    LocalHazeState provides null
                ) {
                    content()
                }
            }
        }
    }
}

/**
 * Standardized Frosted Glass Dialog with native SurfaceFlinger window blur,
 * unified KanriGlassTokens surface color, and spring entrance animation.
 */
@Composable
fun KanriGlassDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState? = null,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalKanriGlass.current
    val crossWindowBlurOk = GlassCapabilities.isCrossWindowBlurEnabled()

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties
    ) {
        val view = LocalView.current
        val density = LocalDensity.current
        val blurRadiusPx = remember(tokens, density, crossWindowBlurOk) {
            if (!crossWindowBlurOk) 0
            else {
                val dpVal = (tokens?.blurRadius ?: 28.dp).coerceAtMost(36.dp)
                if (dpVal <= 0.dp) 0 else with(density) { dpVal.roundToPx() }.coerceIn(0, 160)
            }
        }
        DisposableEffect(view, blurRadiusPx) {
            fun attachBlur() {
                val window = view.findDialogWindow()
                if (window != null) {
                    applyWindowBlur(window, blurRadiusPx)
                    if (tokens != null) {
                        window.setDimAmount(if (crossWindowBlurOk) 0.35f else 0.50f)
                    }
                }
            }
            attachBlur()
            val listener = object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    attachBlur()
                }
                override fun onViewDetachedFromWindow(v: View) {}
            }
            view.addOnAttachStateChangeListener(listener)
            view.post { attachBlur() }
            onDispose {
                view.removeOnAttachStateChangeListener(listener)
            }
        }

        val dialogEntrance = remember { Animatable(0.94f) }
        val dialogAlpha = remember { Animatable(0f) }

        LaunchedEffect(Unit) {
            launch {
                dialogEntrance.animateTo(
                    1f,
                    animationSpec = spring(
                        dampingRatio = 0.80f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                dialogAlpha.animateTo(
                    1f,
                    animationSpec = tween(durationMillis = 180, easing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f))
                )
            }
        }

        val dialogBg = if (tokens != null) {
            if (crossWindowBlurOk) tokens.strongSurface else tokens.fallbackSurface
        } else {
            MaterialTheme.colorScheme.surface
        }

        val dialogBorder = if (tokens != null) {
            Brush.linearGradient(
                listOf(tokens.borderStart, tokens.borderEnd),
                Offset.Zero,
                Offset.Infinite
            )
        } else {
            val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            if (isDark) {
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.05f))
                )
            } else {
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f),
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.15f)
                    )
                )
            }
        }

        val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = modifier
                    .graphicsLayer {
                        scaleX = dialogEntrance.value
                        scaleY = dialogEntrance.value
                        alpha = dialogAlpha.value
                    }
                    .then(
                        if (tokens == null) {
                            Modifier.shadow(
                                elevation = if (isDarkSurface) 16.dp else 6.dp,
                                shape = shape,
                                spotColor = Color.Black.copy(alpha = if (isDarkSurface) 0.35f else 0.04f)
                            )
                        } else Modifier
                    )
                    .border(
                        width = (tokens?.borderWidth ?: 1.dp).coerceIn(0.6.dp, 1.0.dp),
                        brush = dialogBorder,
                        shape = shape
                    ),
                shape = shape,
                color = dialogBg
            ) {
                Box(
                    modifier = Modifier.background(
                        if (tokens != null) {
                            Brush.verticalGradient(
                                listOf(tokens.topSheenColor, Color.Transparent)
                            )
                        } else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                    )
                ) {
                    CompositionLocalProvider(
                    LocalBlurredBackdrop provides null,
                    LocalHazeState provides null
                ) {
                    content()
                }
                }
            }
        }
    }
}

/**
 * Glass-styled text field colors for OutlinedTextField inputs.
 */
@Composable
fun kanriGlassTextFieldColors(): TextFieldColors {
    val tokens = LocalKanriGlass.current
    return if (tokens != null) {
        val containerColor = Color.White.copy(alpha = 0.06f)
        val focusedBorder = tokens.accent
        val unfocusedBorder = Color.White.copy(alpha = 0.20f)
        val textColor = tokens.textPrimary
        val placeholderColor = tokens.textTertiary

        OutlinedTextFieldDefaults.colors(
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            disabledContainerColor = containerColor.copy(alpha = 0.02f),
            focusedBorderColor = focusedBorder,
            unfocusedBorderColor = unfocusedBorder,
            focusedTextColor = textColor,
            unfocusedTextColor = textColor,
            focusedLabelColor = focusedBorder,
            unfocusedLabelColor = placeholderColor,
            focusedPlaceholderColor = placeholderColor,
            unfocusedPlaceholderColor = placeholderColor,
            cursorColor = focusedBorder
        )
    } else {
        OutlinedTextFieldDefaults.colors()
    }
}

/**
 * High-contrast primary button colors helper for Glass and Solid themes.
 */
@Composable
fun kanriPrimaryButtonColors(): ButtonColors {
    val tokens = LocalKanriGlass.current
    return if (tokens != null) {
        ButtonDefaults.buttonColors(
            containerColor = if (tokens.isDark) Color(0xFFEDEDED) else Color(0xFF171717),
            contentColor = if (tokens.isDark) Color(0xFF121212) else Color.White,
            disabledContainerColor = if (tokens.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
            disabledContentColor = if (tokens.isDark) Color.White.copy(alpha = 0.38f) else Color.Black.copy(alpha = 0.35f)
        )
    } else {
        ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.onSurface,
            contentColor = MaterialTheme.colorScheme.surface,
            disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        )
    }
}

/**
 * Interactive glass button with haptic feedback, zero-layout spring press scale, and specular border.
 */
@Composable
fun KanriGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    level: GlassLevel = GlassLevel.Flat,
    shape: Shape = RoundedCornerShape(14.dp),
    hazeState: HazeState? = null,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val tokens = LocalKanriGlass.current
    val buttonFill = if (tokens != null) {
        val baseAlpha = when (level) {
            GlassLevel.Strong, GlassLevel.EntrySheet -> 0.18f
            GlassLevel.Blur, GlassLevel.Dock -> 0.12f
            GlassLevel.Flat -> 0.08f
        }
        if (tokens.isDark) Color.White.copy(alpha = baseAlpha) else Color.Black.copy(alpha = baseAlpha * 0.7f)
    } else null

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .kanriGlass(
                level = level,
                shape = shape,
                hazeState = hazeState,
                onClick = if (enabled) onClick else null
            )
            .then(if (buttonFill != null) Modifier.background(buttonFill, shape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        val defaultContentColor = tokens?.textPrimary ?: MaterialTheme.colorScheme.onSurface
        CompositionLocalProvider(LocalContentColor provides defaultContentColor) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                content()
            }
        }
    }
}

/**
 * Convenience overload of KanriGlassButton accepting text and optional leading icon.
 */
@Composable
fun KanriGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    level: GlassLevel = GlassLevel.Flat,
    shape: Shape = RoundedCornerShape(14.dp),
    hazeState: HazeState? = null,
    enabled: Boolean = true,
    textColor: Color? = null,
    icon: (@Composable () -> Unit)? = null
) {
    KanriGlassButton(
        onClick = onClick,
        modifier = modifier,
        level = level,
        shape = shape,
        hazeState = hazeState,
        enabled = enabled
    ) {
        val tokens = LocalKanriGlass.current
        val color = textColor ?: tokens?.textPrimary ?: MaterialTheme.colorScheme.onSurface
        if (icon != null) {
            CompositionLocalProvider(LocalContentColor provides color) {
                icon()
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = color,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

/**
 * Frosted Glass Alert Dialog with native window blur and tactile glass card surface.
 */
@Composable
fun KanriGlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = RoundedCornerShape(28.dp),
    @Suppress("UNUSED_PARAMETER") containerColor: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") textContentColor: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") titleContentColor: Color = Color.Unspecified,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false)
) {
    KanriGlassDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth(0.92f),
        shape = shape,
        properties = properties
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    icon()
                }
            }
            if (title != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (text != null) 12.dp else 16.dp)
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides MaterialTheme.colorScheme.onSurface
                    ) {
                        ProvideTextStyle(
                            value = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        ) {
                            title()
                        }
                    }
                }
            }
            if (text != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(bottom = 20.dp)
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
                    ) {
                        ProvideTextStyle(
                            value = MaterialTheme.typography.bodyMedium
                        ) {
                            text()
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dismissButton != null) {
                    dismissButton()
                    Spacer(modifier = Modifier.width(8.dp))
                }
                confirmButton()
            }
        }
    }
}

/**
 * Frosted Glass DatePicker Dialog with native window blur and tactile glass surface.
 */
@Composable
fun KanriGlassDatePickerDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    shape: Shape = RoundedCornerShape(28.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    KanriGlassDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth(0.95f),
        shape = shape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            content()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dismissButton != null) {
                    dismissButton()
                    Spacer(modifier = Modifier.width(8.dp))
                }
                confirmButton()
            }
        }
    }
}
