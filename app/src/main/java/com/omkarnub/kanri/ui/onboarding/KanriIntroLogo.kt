package com.omkarnub.kanri.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser
import kotlin.math.pow

// ChapterPlayer exact math helpers (Louis Studios)
private fun clamp01(x: Float): Float = x.coerceIn(0f, 1f)
private fun seg(t: Float, a: Float, b: Float): Float = clamp01((t - a) / (b - a))
private fun eExpo(x: Float): Float = if (x >= 1f) 1f else 1f - 2f.pow(-10f * clamp01(x))
private fun eInOut(x: Float): Float {
    val c = clamp01(x)
    return if (c < 0.5f) 4f * c * c * c else 1f - (-2f * c + 2f).pow(3) / 2f
}

// Exact Panchang vector glyph path data matching official brand assets
private const val PATH_K = "M32.97,90.72L32.97,77.68L49.09,67.07L75.01,90.72L96.8,90.72L61.88,58.89L95.18,35.48L72.58,35.48L42.69,55.24L32.97,63.1L32.97,35.48L16.52,35.48L16.52,90.72Z"
private const val PATH_A = "M172.45,90.72L192.38,90.72L156.41,35.48L134.54,35.48L98.5,90.72L118.26,90.72L124.99,80.03L165.81,80.03ZM132.11,68.61L145.4,47.39L158.6,68.61Z"
private const val PATH_N = "M212.3,90.72L212.3,52.73L260.17,90.72L278.56,90.72L278.56,35.48L262.11,35.48L262.11,72.82L214.65,35.48L195.85,35.48L195.85,90.72Z"
private const val PATH_R = "M303.75,90.72L303.75,74.68L324.73,74.68L344.57,90.72L365.23,90.72L347.08,76.46L342.71,73.79L346.27,73.71C358.5,72.74 365.71,66.91 365.71,54.76C365.71,40.26 356.24,35.48 342.63,35.48L287.3,35.48L287.3,90.72ZM303.75,49.57L341.01,49.57C346.43,49.57 348.7,51.11 348.7,56.05C348.7,60.59 346.43,62.37 341.01,62.37L303.75,62.37Z"
private const val PATH_I = "M389.37,90.72L389.37,35.48L372.92,35.48L372.92,90.72Z"

// SVG bounding boxes for Panchang wordmark
private const val SVG_TOTAL_MIN_X = 16.52f
private const val SVG_TOTAL_MAX_X = 389.37f
private const val SVG_TOTAL_MIN_Y = 35.48f
private const val SVG_TOTAL_MAX_Y = 90.72f
private const val SVG_TOTAL_WIDTH = SVG_TOTAL_MAX_X - SVG_TOTAL_MIN_X // 372.85f
private const val SVG_TOTAL_HEIGHT = SVG_TOTAL_MAX_Y - SVG_TOTAL_MIN_Y // 55.24f

// Slicing X intervals in SVG coordinate space for clipping each letter
private val SLICE_BOUNDS_X = floatArrayOf(
    16.52f, 97.5f,   // Letter K
    97.5f, 194.0f,   // Letter A
    194.0f, 282.0f,  // Letter N
    282.0f, 369.0f,  // Letter R
    369.0f, 392.0f   // Letter I
)

/**
 * Kinetic Panchang KANRI Wordmark Intro Animation.
 *
 * Sequence:
 * 1. lt = 0.0s..0.95s: Panchang KANRI letters emerge smoothly (stagger = 45ms, dur = 700ms, eExpo rise & sharpen).
 * 2. Continuous slow push-in (push = 1 + 0.03 * eInOut(seg(lt, 0, 4))) keeps the frame alive.
 * 3. On Exit: dy = -eInOut(out) * 14px, alpha = 1 - eInOut(out) (duration 320ms).
 */
@Composable
fun KanriIntroLogo(
    isLight: Boolean,
    startAnimation: Boolean,
    isExiting: Boolean,
    onIntroReadyForButton: () -> Unit = {},
    modifier: Modifier = Modifier,
    customInkColor: Color? = null,
    scaleFactor: Float = 1.0f
) {
    val letterPaths = remember {
        listOf(PATH_K, PATH_A, PATH_N, PATH_R, PATH_I).map {
            PathParser.createPathFromPathData(it).asComposePath()
        }
    }

    val ltAnim = remember { Animatable(0f) }
    val exitAnim = remember { Animatable(0f) }

    // Intro playback timeline (4.0 seconds total)
    LaunchedEffect(startAnimation) {
        if (startAnimation) {
            ltAnim.animateTo(
                targetValue = 4.0f,
                animationSpec = tween(durationMillis = 4000, easing = LinearEasing)
            )
        }
    }

    LaunchedEffect(ltAnim.value) {
        if (ltAnim.value >= 0.95f) {
            onIntroReadyForButton()
        }
    }

    LaunchedEffect(isExiting) {
        if (isExiting) {
            exitAnim.animateTo(1f, tween(320, easing = LinearEasing))
        } else {
            exitAnim.snapTo(0f)
        }
    }

    val lt = ltAnim.value
    val exitP = exitAnim.value

    val inkColor = customInkColor ?: if (isLight) Color(0xFF000000) else Color(0xFFFDFAEE)

    // Exit transforms (alpha = 1 - eInOut(out), dy = -eInOut(out) * 14)
    val out = seg(exitP, 0f, 1f)
    val exitAlpha = 1f - eInOut(out)
    val exitDyPx = -eInOut(out) * 14f

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Centered Panchang KANRI Wordmark Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height((86 * scaleFactor).dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((86 * scaleFactor).dp)
            ) {
                if (lt <= 0.001f || exitAlpha <= 0.001f) return@Canvas

                val canvasW = size.width
                val canvasH = size.height
                val cy = canvasH * 0.5f

                // Slow living push-in
                val push = 1f + 0.03f * eInOut(seg(lt, 0f, 4f))

                // Centered wordmark dimensions
                val desiredWordH = 34.dp.toPx() * scaleFactor
                val desiredWordW = (SVG_TOTAL_WIDTH / SVG_TOTAL_HEIGHT) * desiredWordH
                val wordStartX = (canvasW - desiredWordW) / 2f
                val wordScaleX = desiredWordW / SVG_TOTAL_WIDTH
                val wordScaleY = desiredWordH / SVG_TOTAL_HEIGHT

                letterPaths.forEachIndexed { i, path ->
                    val p = seg(lt, i * 0.045f, i * 0.045f + 0.70f)
                    if (p > 0f) {
                        val e = eExpo(p)
                        val lAlpha = clamp01(p * 1.8f) * exitAlpha
                        val dy = (1f - e) * desiredWordH * 0.55f + exitDyPx * density

                        val sliceMinX = SLICE_BOUNDS_X[i * 2]
                        val sliceMaxX = SLICE_BOUNDS_X[i * 2 + 1]

                        val clipLeft = wordStartX + (sliceMinX - SVG_TOTAL_MIN_X) * wordScaleX
                        val clipRight = wordStartX + (sliceMaxX - SVG_TOTAL_MIN_X) * wordScaleX
                        val clipTop = cy - (desiredWordH / 2f) - 30f + exitDyPx * density
                        val clipBottom = cy + (desiredWordH / 2f) + 30f + exitDyPx * density

                        clipRect(
                            left = clipLeft - 1f,
                            top = clipTop,
                            right = clipRight + 1f,
                            bottom = clipBottom
                        ) {
                            scale(
                                scale = push,
                                pivot = Offset(canvasW / 2f, cy + dy)
                            ) {
                                translate(
                                    left = wordStartX - SVG_TOTAL_MIN_X * wordScaleX,
                                    top = cy - (desiredWordH / 2f) - SVG_TOTAL_MIN_Y * wordScaleY + dy
                                ) {
                                    scale(
                                        scaleX = wordScaleX,
                                        scaleY = wordScaleY,
                                        pivot = Offset.Zero
                                    ) {
                                        drawPath(
                                            path = path,
                                            color = inkColor.copy(alpha = lAlpha)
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

/**
 * Crisp static Panchang KANRI wordmark in pure black ink,
 * used on the final "You're all set" onboarding summary slide.
 */
@Composable
fun KanriLogoLockup(
    modifier: Modifier = Modifier
) {
    val letterPaths = remember {
        listOf(PATH_K, PATH_A, PATH_N, PATH_R, PATH_I).map {
            PathParser.createPathFromPathData(it).asComposePath()
        }
    }

    val inkColor = Color(0xFF000000)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            val canvasW = size.width
            val cy = size.height * 0.5f

            val desiredWordH = 30.dp.toPx()
            val desiredWordW = (SVG_TOTAL_WIDTH / SVG_TOTAL_HEIGHT) * desiredWordH
            val wordStartX = (canvasW - desiredWordW) / 2f
            val wordScaleX = desiredWordW / SVG_TOTAL_WIDTH
            val wordScaleY = desiredWordH / SVG_TOTAL_HEIGHT

            letterPaths.forEach { path ->
                translate(
                    left = wordStartX - SVG_TOTAL_MIN_X * wordScaleX,
                    top = cy - (desiredWordH / 2f) - SVG_TOTAL_MIN_Y * wordScaleY
                ) {
                    scale(
                        scaleX = wordScaleX,
                        scaleY = wordScaleY,
                        pivot = Offset.Zero
                    ) {
                        drawPath(
                            path = path,
                            color = inkColor
                        )
                    }
                }
            }
        }
    }
}
