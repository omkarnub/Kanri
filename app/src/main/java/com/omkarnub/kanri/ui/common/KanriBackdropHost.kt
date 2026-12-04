package com.omkarnub.kanri.ui.common

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.omkarnub.kanri.ui.common.agsl.AgslShaderLibrary
import com.omkarnub.kanri.ui.theme.LocalKanriGlass
import com.omkarnub.kanri.ui.theme.ThemePreferences

/**
 * Shared holder for the single pre-blurred backdrop texture ("Blur Once, Sample Everywhere").
 * Stores independent [layerScaleX] and [layerScaleY] so cards align 1:1 with the viewport
 * on every phone aspect ratio (9:16, 9:19.5, 9:20, 9:21).
 */
@Stable
class BlurredBackdropHolder {
    var blurredLayer: GraphicsLayer? = null
        internal set
    var fallbackBitmap: ImageBitmap? = null
        internal set
    var layerScaleX: Float = 0.25f
        internal set
    var layerScaleY: Float = 0.25f
        internal set
    var hostWidthPx: Int = 0
        internal set
    var hostHeightPx: Int = 0
        internal set

    private var rawVersion: Long = 0L

    // Observed strictly inside ContentDrawScope.draw() of child glass nodes
    var version by mutableLongStateOf(0L)
        private set

    internal fun notifyUpdated() {
        rawVersion += 1L
        version = rawVersion
    }
}

val LocalBlurredBackdrop = compositionLocalOf<BlurredBackdropHolder?> { null }

private const val NATIVE_BLUR_LAYER_SCALE = 0.35f

@Composable
fun KanriBackdropHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val glassTokens = LocalKanriGlass.current
    if (glassTokens != null) {
        val context = LocalContext.current
        val density = LocalDensity.current
        val themePrefs = remember { ThemePreferences.getInstance(context) }
        val selectedBackground by themePrefs.glassBackgroundFlow.collectAsState()

        val isNativeAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            AgslShaderLibrary.hasAgslShader(selectedBackground)

        val backdropHolder = remember { BlurredBackdropHolder() }
        val sharpLayer = rememberGraphicsLayer()
        val blurredLayer = rememberGraphicsLayer()

        var webViewSnapshot by remember(selectedBackground) { mutableStateOf<ImageBitmap?>(null) }
        val lastRecorded = remember(selectedBackground) {
            object {
                var snap: ImageBitmap? = null
                var blurPx: Float = -1f
                var scrim: Color = Color.Unspecified
                var hostW: Int = -1
                var hostH: Int = -1
            }
        }

        val blurRadiusPx = with(density) {
            glassTokens.blurRadius.coerceIn(0.dp, 36.dp).toPx()
        }
        // Subtle scrim on blurred layer so frosted glass stays luminous and never looks muddy
        val blurScrim = if (glassTokens.isDark) {
            Color.Black.copy(alpha = 0.08f)
        } else {
            Color.White.copy(alpha = 0.14f)
        }

        val backdropModifier = if (isNativeAgsl) {
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    val hostW = size.width.toInt().coerceAtLeast(1)
                    val hostH = size.height.toInt().coerceAtLeast(1)

                    sharpLayer.record(size = IntSize(hostW, hostH)) {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(sharpLayer)

                    val canReuseAgslBlur = com.omkarnub.kanri.MainActivity.isUserInteracting &&
                        backdropHolder.blurredLayer != null &&
                        backdropHolder.hostWidthPx == hostW &&
                        backdropHolder.hostHeightPx == hostH
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canReuseAgslBlur) {
                        val bw = (hostW * NATIVE_BLUR_LAYER_SCALE).toInt().coerceAtLeast(16)
                        val bh = (hostH * NATIVE_BLUR_LAYER_SCALE).toInt().coerceAtLeast(16)
                        val scaledBlur = blurRadiusPx * NATIVE_BLUR_LAYER_SCALE
                        blurredLayer.renderEffect = if (scaledBlur >= 0.5f) {
                            BlurEffect(scaledBlur, scaledBlur, TileMode.Clamp)
                        } else {
                            null
                        }
                        blurredLayer.record(size = IntSize(bw, bh)) {
                            withTransform({
                                scale(NATIVE_BLUR_LAYER_SCALE, NATIVE_BLUR_LAYER_SCALE, pivot = Offset.Zero)
                            }) {
                                drawLayer(sharpLayer)
                            }
                        }
                        backdropHolder.blurredLayer = blurredLayer
                        backdropHolder.fallbackBitmap = null
                        backdropHolder.layerScaleX = bw.toFloat() / hostW.toFloat()
                        backdropHolder.layerScaleY = bh.toFloat() / hostH.toFloat()
                        backdropHolder.hostWidthPx = hostW
                        backdropHolder.hostHeightPx = hostH
                        backdropHolder.notifyUpdated()
                    }
                }
        } else {
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    val snap = webViewSnapshot
                    val hostW = size.width.toInt().coerceAtLeast(1)
                    val hostH = size.height.toInt().coerceAtLeast(1)
                    if (snap != null && (
                            lastRecorded.snap !== snap ||
                            lastRecorded.blurPx != blurRadiusPx ||
                            lastRecorded.scrim != blurScrim ||
                            lastRecorded.hostW != hostW ||
                            lastRecorded.hostH != hostH
                        )
                    ) {
                        lastRecorded.snap = snap
                        lastRecorded.blurPx = blurRadiusPx
                        lastRecorded.scrim = blurScrim
                        lastRecorded.hostW = hostW
                        lastRecorded.hostH = hostH
                        val snapW = snap.width.coerceAtLeast(16)
                        val snapH = snap.height.coerceAtLeast(16)
                        val scaleX = snapW.toFloat() / hostW.toFloat()
                        val scaleY = snapH.toFloat() / hostH.toFloat()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val scaledBlurX = blurRadiusPx * scaleX
                            val scaledBlurY = blurRadiusPx * scaleY
                            blurredLayer.renderEffect = if (scaledBlurX >= 0.5f && scaledBlurY >= 0.5f) {
                                BlurEffect(scaledBlurX, scaledBlurY, TileMode.Clamp)
                            } else {
                                null
                            }
                            blurredLayer.record(size = IntSize(snapW, snapH)) {
                                drawImage(image = snap)
                                drawRect(color = blurScrim)
                            }
                            backdropHolder.blurredLayer = blurredLayer
                            backdropHolder.fallbackBitmap = null
                            backdropHolder.layerScaleX = scaleX
                            backdropHolder.layerScaleY = scaleY
                            backdropHolder.hostWidthPx = hostW
                            backdropHolder.hostHeightPx = hostH
                            backdropHolder.notifyUpdated()
                        } else {
                            backdropHolder.blurredLayer = null
                            backdropHolder.fallbackBitmap = snap
                            backdropHolder.layerScaleX = scaleX
                            backdropHolder.layerScaleY = scaleY
                            backdropHolder.hostWidthPx = hostW
                            backdropHolder.hostHeightPx = hostH
                            backdropHolder.notifyUpdated()
                        }
                    }
                }
        }

        Box(modifier = modifier.fillMaxSize()) {
            GlassBackdrop(
                modifier = backdropModifier,
                onWebViewSnapshot = { bmp ->
                    webViewSnapshot = bmp
                }
            )
            CompositionLocalProvider(LocalBlurredBackdrop provides backdropHolder) {
                content()
            }
        }
    } else {
        content()
    }
}
