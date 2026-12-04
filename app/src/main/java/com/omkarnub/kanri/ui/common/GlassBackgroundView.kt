package com.omkarnub.kanri.ui.common

import android.annotation.SuppressLint
import androidx.annotation.Keep
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Base64
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.omkarnub.kanri.MainActivity
import com.omkarnub.kanri.ui.common.agsl.AgslShaderBackground
import com.omkarnub.kanri.ui.common.agsl.AgslShaderLibrary
import com.omkarnub.kanri.ui.theme.GlassCapabilities
import com.omkarnub.kanri.ui.theme.KanriMotion
import com.omkarnub.kanri.ui.theme.ThemePreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

enum class GlassBackgroundType(val id: String, val displayName: String, val fileName: String) {
    PIXEL_KITCHEN("pixel_kitchen", "Pixel Kitchen", "pixel_kitchen.html"),
    AURORA("aurora", "Gemini Aurora", "aurora.html"),
    GRAIN_GRADIENT("grain_gradient", "Grain Gradient", "grain_gradient.html"),
    HERO_GEOMETRIC("hero_geometric", "Hero Geometric", "hero_geometric.html"),
    PRISM_GRADIENT("prism_gradient", "Prism Swirl", "prism_gradient.html"),
    CLOUD_SHADER("cloud_shader", "Cloudscape", "cloud_shader.html"),
    INK_RIDGES("ink_ridges", "Ink Ridges", "ink_ridges.html"),
    FUJI_SAKURA("fuji_sakura", "Fuji & Sakura", "fuji_sakura.html"),
    SUMI_E_MIST("sumi_e_mist", "Sumi-e Mist", "sumi_e_mist.html"),
    THISTLE_PORTICO("thistle_portico", "Thistle Portico", "thistle_portico.html"),
    SUNSET_MEADOW("sunset_meadow", "Still Sunset Meadow", "sunset_meadow.html"),
    TWILIGHT_MEADOW("twilight_meadow", "Twilight Meadow", "twilight_meadow.html"),
    TOKYO_NIGHT("tokyo_night", "Tokyo Night", "tokyo_night.html"),
    SNOWY_MOUNTAIN_ROAD("snowy_mountain_road", "Snowy Mountain Road", "snowy_mountain_road.html"),
    SUNLIT_BALCONY("sunlit_balcony", "Sunlit Balcony", "sunlit_balcony.html"),
    ALPINE_VALLEY("alpine_valley", "Alpine Valley", "alpine_valley.html"),
    SHIGANSHINA_WINDMILL("shiganshina_windmill", "Shiganshina Windmill", "shiganshina_windmill.html"),
    CHIBI_COFFEE_SHOP("chibi_coffee_shop", "Chibi Coffee Shop", "chibi_coffee_shop.html"),
    FUJI_TORII("fuji_torii", "Fuji Torii Gate", "fuji_torii.html"),
    CHERRY_CANYON("cherry_canyon", "Cherry Blossom Canyon", "cherry_canyon.html"),
    PIXEL_MISTY_ALLEY("pixel_misty_alley", "Pixel Misty Alley", "pixel_misty_alley.html"),
    GLOWING_BAMBOO_FOREST("glowing_bamboo_forest", "Glowing Bamboo Forest", "glowing_bamboo_forest.html");

    companion object {
        fun fromId(id: String?): GlassBackgroundType {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PIXEL_KITCHEN
        }
    }
}

/**
 * Background-thread bridge receiving downscaled (~144x320, ~6KB JPEG) frames directly
 * from the HTML <canvas> inside WebView.
 *
 * Why JS canvas capture instead of WebView.draw(softwareCanvas)?
 * On Android, hardware-accelerated Chromium WebViews (LAYER_TYPE_HARDWARE) composite
 * 2D/WebGL canvases out-of-process on GPU and skip painting them into a software Canvas.
 * Capturing the downscaled <canvas> right inside RAF gives 100% authentic pixels for
 * Pixel Kitchen and all 22 scenes with 0ms main-thread work.
 */
@Keep
internal class BackdropSnapshotBridge(
    private val onDecoded: (ImageBitmap) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var disposed: Boolean = false

    @JavascriptInterface
    fun onFrame(dataUrl: String?) {
        if (disposed || dataUrl.isNullOrEmpty()) return
        val commaIdx = dataUrl.indexOf(',')
        if (commaIdx < 0 || commaIdx + 1 >= dataUrl.length) return
        try {
            val bytes = Base64.decode(dataUrl.substring(commaIdx + 1), Base64.DEFAULT)
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inMutable = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                fastBoxBlurInPlace(decoded, radius = 6)
            }
            val img = decoded.asImageBitmap()
            if (!disposed) {
                mainHandler.post {
                    if (!disposed) {
                        onDecoded(img)
                    }
                }
            }
        } catch (_: Exception) {
            // Ignore malformed or mid-transition frames
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun GlassShaderBackground(
    backgroundType: GlassBackgroundType,
    modifier: Modifier = Modifier,
    onWebViewSnapshot: ((ImageBitmap) -> Unit)? = null
) {
    val context = LocalContext.current
    val themePrefs = remember { ThemePreferences.getInstance(context) }
    val isAnimationEnabled by themePrefs.animateBackgroundFlow.collectAsState()
    val isMotionCapable = GlassCapabilities.isMotionEnabled()

    val powerManager = remember(context) { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var isPowerSaveMode by remember { mutableStateOf(powerManager?.isPowerSaveMode == true) }
    var isScreenOff by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                        isPowerSaveMode = powerManager?.isPowerSaveMode == true
                    }
                    Intent.ACTION_SCREEN_OFF -> isScreenOff = true
                    Intent.ACTION_SCREEN_ON -> isScreenOff = false
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {}
        }
    }

    val baseShouldAnimate = isAnimationEnabled && isMotionCapable && !isPowerSaveMode && !isScreenOff

    // Fast path: Use native AGSL hardware shaders on Android 13+ for procedural backgrounds.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        AgslShaderLibrary.hasAgslShader(backgroundType)
    ) {
        AgslShaderBackground(
            backgroundType = backgroundType,
            shouldAnimate = baseShouldAnimate,
            modifier = modifier.fillMaxSize()
        )
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var pageLoadedUrl by remember { mutableStateOf<String?>(null) }
    var renderCrashRecoveryKey by remember { mutableIntStateOf(0) }

    val latestSnapshotCallback by rememberUpdatedState(onWebViewSnapshot)
    val snapshotBridge = remember {
        BackdropSnapshotBridge { bmp ->
            latestSnapshotCallback?.invoke(bmp)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            snapshotBridge.disposed = true
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    isResumed = false
                    webViewInstance?.onPause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    webViewInstance?.onResume()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Zero-latency, zero-recomposition touch-pause bridge: pauses WebView on the exact
    // same frame as ACTION_DOWN so 120Hz scrolling & flings have 0% WebView GPU contention.
    DisposableEffect(webViewInstance, baseShouldAnimate, isResumed, pageLoadedUrl) {
        val wv = webViewInstance
        var lastPaused: Boolean? = null
        fun syncPause(interacting: Boolean) {
            val shouldPause = !baseShouldAnimate || !isResumed || interacting
            if (wv != null && shouldPause != lastPaused) {
                lastPaused = shouldPause
                try {
                    wv.evaluateJavascript("window.__kanriSetPause?.($shouldPause);", null)
                } catch (_: Exception) {}
            }
        }
        syncPause(MainActivity.isUserInteracting)
        MainActivity.setInteractionListener { interacting ->
            syncPause(interacting)
        }
        onDispose {
            MainActivity.setInteractionListener(null)
        }
    }

    val crossfadeAlpha by animateFloatAsState(
        targetValue = if (isAnimationEnabled) 1f else 0.96f,
        animationSpec = tween(durationMillis = 220, easing = KanriMotion.EaseOut),
        label = "bg_crossfade"
    )

    Box(modifier = modifier.fillMaxSize()) {
        key(renderCrashRecoveryKey) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewInstance = this
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
                        }
                        overScrollMode = View.OVER_SCROLL_NEVER
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = false
                            allowFileAccess = false
                            allowContentAccess = false
                            @Suppress("DEPRECATION")
                            allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            allowUniversalAccessFromFileURLs = false
                            cacheMode = WebSettings.LOAD_NO_CACHE
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            mediaPlaybackRequiresUserGesture = false
                        }
                        addJavascriptInterface(snapshotBridge, "KanriBackdropBridge")
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val url = request?.url?.toString().orEmpty()
                                return !url.startsWith("file:///android_asset/")
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                webViewInstance = null
                                pageLoadedUrl = null
                                renderCrashRecoveryKey += 1
                                return true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                view?.evaluateJavascript(
                                    """
                                    (function() {
                                        if (window.__kanriHooked) return;
                                        window.__kanriHooked = true;
                                        window.__kanriPause = false;
                                        let pendingCbs = [];
                                        const origRAF = window.requestAnimationFrame.bind(window);
                                        let lastT = 0;
                                        const interval = 1000 / 24;

                                        let offCv = null;
                                        let offCtx = null;
                                        let hasValidSnap = false;
                                        let wantSnap = true;
                                        let paintedFrames = 0;

                                        function isNonBlankFrame(ctx, w, h) {
                                            try {
                                                const d = ctx.getImageData(0, 0, w, h).data;
                                                const pts = [
                                                    [0.2, 0.2], [0.5, 0.2], [0.8, 0.2],
                                                    [0.2, 0.5], [0.5, 0.5], [0.8, 0.5],
                                                    [0.2, 0.8], [0.5, 0.8], [0.8, 0.8]
                                                ];
                                                for (let i = 0; i < pts.length; i++) {
                                                    const px = Math.floor(pts[i][0] * (w - 1));
                                                    const py = Math.floor(pts[i][1] * (h - 1));
                                                    const idx = (py * w + px) * 4;
                                                    const r = d[idx], g = d[idx + 1], b = d[idx + 2];
                                                    // Reject untouched #0B0B0E (11,11,14) or pure black (0,0,0) cleared WebGL buffer
                                                    if ((Math.abs(r - 11) + Math.abs(g - 11) + Math.abs(b - 14)) > 12 &&
                                                        (r + g + b) > 12) {
                                                        return true;
                                                    }
                                                }
                                            } catch (e) {
                                                return true;
                                            }
                                            return false;
                                        }

                                        window.__kanriCaptureSnap = function() {
                                            if (!window.KanriBackdropBridge || !window.KanriBackdropBridge.onFrame) return false;
                                            const canvases = document.querySelectorAll('canvas');
                                            if (!canvases || canvases.length === 0) return false;

                                            const vw = window.innerWidth || 360;
                                            const vh = window.innerHeight || 800;
                                            const outW = 144;
                                            const outH = Math.max(64, Math.round(outW * (vh / vw)));
                                            if (!offCv || offCv.width !== outW || offCv.height !== outH) {
                                                offCv = document.createElement('canvas');
                                                offCv.width = outW;
                                                offCv.height = outH;
                                                offCtx = offCv.getContext('2d', { alpha: false, willReadFrequently: true });
                                            }
                                            if (!offCtx) return false;

                                            offCtx.fillStyle = '#0B0B0E';
                                            offCtx.fillRect(0, 0, outW, outH);

                                            let drewAny = false;
                                            for (let i = 0; i < canvases.length; i++) {
                                                const src = canvases[i];
                                                if (!src || src.width <= 0 || src.height <= 0) continue;
                                                const rect = src.getBoundingClientRect();
                                                if (rect.width < 16 || rect.height < 16) continue;
                                                try {
                                                    const fit = window.getComputedStyle(src).objectFit;
                                                    if (fit === 'cover') {
                                                        const scale = Math.max(vw / src.width, vh / src.height);
                                                        const cropW = vw / scale;
                                                        const cropH = vh / scale;
                                                        const sx = (src.width - cropW) * 0.5;
                                                        const sy = (src.height - cropH) * 0.5;
                                                        offCtx.drawImage(src, sx, sy, cropW, cropH, 0, 0, outW, outH);
                                                    } else {
                                                        const dx = (rect.left / vw) * outW;
                                                        const dy = (rect.top / vh) * outH;
                                                        const dw = (rect.width / vw) * outW;
                                                        const dh = (rect.height / vh) * outH;
                                                        offCtx.drawImage(src, 0, 0, src.width, src.height, dx, dy, dw, dh);
                                                    }
                                                    drewAny = true;
                                                } catch (e) {}
                                            }

                                            if (drewAny && isNonBlankFrame(offCtx, outW, outH)) {
                                                hasValidSnap = true;
                                                wantSnap = false;
                                                try {
                                                    const dataUrl = offCv.toDataURL('image/png');
                                                    window.KanriBackdropBridge.onFrame(dataUrl);
                                                    return true;
                                                } catch (e) {}
                                            }
                                            return false;
                                        };

                                        function scheduleWrapped(cb) {
                                            return origRAF(function tick(time) {
                                                // Always let the first valid frame paint & capture even if animation is paused
                                                if (window.__kanriPause && hasValidSnap) {
                                                    pendingCbs.push(cb);
                                                    return;
                                                }
                                                if (hasValidSnap && (time - lastT < interval)) {
                                                    origRAF(tick);
                                                    return;
                                                }
                                                lastT = time;
                                                paintedFrames++;
                                                cb(time);
                                                // Capture SYNCHRONOUSLY right after cb(time) while WebGL/Three.js buffer is hot
                                                if (wantSnap || !hasValidSnap) {
                                                    window.__kanriCaptureSnap();
                                                }
                                            });
                                        }

                                        window.__kanriSetPause = function(pause) {
                                            const wasPaused = window.__kanriPause;
                                            window.__kanriPause = !!pause;
                                            if (wasPaused && !pause && pendingCbs.length > 0) {
                                                const list = pendingCbs.slice();
                                                pendingCbs = [];
                                                list.forEach(function(cb) { scheduleWrapped(cb); });
                                            }
                                        };

                                        window.requestAnimationFrame = function(cb) {
                                            if (window.__kanriPause && hasValidSnap) {
                                                pendingCbs.push(cb);
                                                return 0;
                                            }
                                            return scheduleWrapped(cb);
                                        };

                                        // Request a fresh in-RAF settled capture after textures/shaders finish booting
                                        setTimeout(function() { wantSnap = true; }, 450);
                                        setTimeout(function() { wantSnap = true; }, 1100);
                                        // Fallback ONLY for static non-RAF 2D scenes if RAF never fired
                                        setTimeout(function() {
                                            if (!hasValidSnap && paintedFrames === 0) {
                                                window.__kanriCaptureSnap();
                                            }
                                        }, 700);
                                        window.addEventListener('resize', function() {
                                            wantSnap = true;
                                        });
                                    })();
                                    """.trimIndent(),
                                    null
                                )
                                val shouldPause = !baseShouldAnimate || MainActivity.isUserInteracting
                                view?.evaluateJavascript("window.__kanriSetPause?.($shouldPause);", null)
                                pageLoadedUrl = url
                            }
                        }
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        isClickable = false
                        isFocusable = false
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        setOnTouchListener { view, event ->
                            if (event.action == MotionEvent.ACTION_UP) {
                                view.performClick()
                            }
                            true
                        }
                        loadUrl("file:///android_asset/backgrounds/${backgroundType.fileName}")
                    }
                },
                update = { webView ->
                    webViewInstance = webView
                    val targetUrl = "file:///android_asset/backgrounds/${backgroundType.fileName}"
                    if (webView.url != targetUrl) {
                        pageLoadedUrl = null
                        webView.loadUrl(targetUrl)
                    }
                },
                onRelease = { webView ->
                    if (webViewInstance === webView) {
                        webViewInstance = null
                    }
                    try {
                        webView.removeJavascriptInterface("KanriBackdropBridge")
                    } catch (_: Exception) {}
                    webView.stopLoading()
                    webView.destroy()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = crossfadeAlpha
                    }
            )
        }
    }
}

/**
 * Fast 2-pass separable box blur for API 26-30 fallback on small (~144x320) bitmaps.
 */
private fun fastBoxBlurInPlace(bitmap: Bitmap, radius: Int) {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0 || radius <= 0) return
    val pixels = IntArray(w * h)
    val temp = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

    repeat(2) {
        val div = radius * 2 + 1
        for (y in 0 until h) {
            val row = y * w
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val px = pixels[row + i.coerceIn(0, w - 1)]
                rSum += (px shr 16) and 0xFF
                gSum += (px shr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (x in 0 until w) {
                temp[row + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val addIdx = (x + radius + 1).coerceAtMost(w - 1)
                val remIdx = (x - radius).coerceAtLeast(0)
                val pAdd = pixels[row + addIdx]
                val pRem = pixels[row + remIdx]
                rSum += ((pAdd shr 16) and 0xFF) - ((pRem shr 16) and 0xFF)
                gSum += ((pAdd shr 8) and 0xFF) - ((pRem shr 8) and 0xFF)
                bSum += (pAdd and 0xFF) - (pRem and 0xFF)
            }
        }
        for (x in 0 until w) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val px = temp[i.coerceIn(0, h - 1) * w + x]
                rSum += (px shr 16) and 0xFF
                gSum += (px shr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (y in 0 until h) {
                pixels[y * w + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val addIdx = (y + radius + 1).coerceAtMost(h - 1)
                val remIdx = (y - radius).coerceAtLeast(0)
                val pAdd = temp[addIdx * w + x]
                val pRem = temp[remIdx * w + x]
                rSum += ((pAdd shr 16) and 0xFF) - ((pRem shr 16) and 0xFF)
                gSum += ((pAdd shr 8) and 0xFF) - ((pRem shr 8) and 0xFF)
                bSum += (pAdd and 0xFF) - (pRem and 0xFF)
            }
        }
    }
    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
}
