package com.omkarnub.kanri.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf

@Immutable
data class GlassCapabilityState(
    val isBlurSupported: Boolean = true,
    val isMotionAllowed: Boolean = true,
    val isCrossWindowBlurSupported: Boolean = false
)

/**
 * Hoisted once at KanriTheme root so individual glass cards never allocate
 * ThemePreferences or Flow.collectAsState() instances.
 */
val LocalGlassCapabilities = compositionLocalOf { GlassCapabilityState() }

object GlassCapabilities {

    /**
     * Verifies if backdrop blur is supported and performant on this device:
     * 1. Device is not low RAM (ActivityManager.isLowRamDevice)
     * 2. Battery saver is not active
     * 3. User has not enabled "Reduce transparency"
     *
     * Note: Our pre-blurred backdrop engine supports both API 31+ GPU BlurEffect
     * and API 26–30 downscaled software box blur, so we only disable blur for
     * low-RAM, battery saver, or Reduce Transparency.
     */
    fun isBlurSupported(context: Context, isReduceTransparency: Boolean = false): Boolean {
        if (isReduceTransparency) {
            return false
        }
        try {
            val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (actManager?.isLowRamDevice == true) {
                return false
            }
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (powerManager?.isPowerSaveMode == true) {
                return false
            }
        } catch (_: Exception) {
            // Fail safe
        }
        return true
    }

    /**
     * Checks whether the OS & OEM compositor currently allows cross-window
     * SurfaceFlinger blur (FLAG_BLUR_BEHIND) for Dialogs and BottomSheets.
     */
    fun isCrossWindowBlurSupported(context: Context, isReduceTransparency: Boolean = false): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        if (!isBlurSupported(context, isReduceTransparency)) return false
        return try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            wm?.isCrossWindowBlurEnabled == true
        } catch (_: Exception) {
            false
        }
    }

    fun isMotionAllowed(context: Context, isReduceTransparency: Boolean = false): Boolean {
        if (!isBlurSupported(context, isReduceTransparency)) return false
        return try {
            val scale = android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale > 0f
        } catch (_: Exception) {
            true
        }
    }

    fun resolve(context: Context, isReduceTransparency: Boolean): GlassCapabilityState {
        return GlassCapabilityState(
            isBlurSupported = isBlurSupported(context, isReduceTransparency),
            isMotionAllowed = isMotionAllowed(context, isReduceTransparency),
            isCrossWindowBlurSupported = isCrossWindowBlurSupported(context, isReduceTransparency)
        )
    }

    @Composable
    fun isBlurEnabled(): Boolean = LocalGlassCapabilities.current.isBlurSupported

    @Composable
    fun isMotionEnabled(): Boolean = LocalGlassCapabilities.current.isMotionAllowed

    @Composable
    fun isCrossWindowBlurEnabled(): Boolean = LocalGlassCapabilities.current.isCrossWindowBlurSupported
}
