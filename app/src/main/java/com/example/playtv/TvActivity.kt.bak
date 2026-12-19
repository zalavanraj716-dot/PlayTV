package com.example.playtv

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class TvActivity : AppCompatActivity() {

    private lateinit var rootLayout: FrameLayout
    private lateinit var webView: WebView
    private var isLightMode = false

    @Volatile
    private var isUpdating = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 201)
        }

        isLightMode = getSharedPreferences("playtv_prefs", MODE_PRIVATE).getBoolean("light_mode", false)
        val bgCol = if (isLightMode) Color.WHITE else Color.BLACK
        val root = FrameLayout(this).apply {
            rootLayout = this
            setBackgroundColor(bgCol)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(bgCol)
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isFocusable = true
            isFocusableInTouchMode = true
            isHorizontalScrollBarEnabled = false
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER

            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.setSupportZoom(false)
            settings.builtInZoomControls = false
            settings.displayZoomControls = false
            settings.textZoom = 100
            settings.userAgentString =
                "Mozilla/5.0 (SMART-TV; LINUX; Tizen 8.0) AppleWebKit/537.36 (KHTML, like Gecko) 128.0.6613.138/8.0 TV Safari/537.36"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }

            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webChromeClient = object : WebChromeClient() {
                override fun getDefaultVideoPoster(): Bitmap {
                    return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    runOnUiThread {
                        try {
                            request?.grant(request.resources)
                        } catch (_: Exception) {
                            request?.deny()
                        }
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val u = request?.url?.toString().orEmpty()
                    if (isAdUrl(u)) {
                        return WebResourceResponse(
                            "text/plain", "utf-8", 204, "No Content",
                            emptyMap(), ByteArrayInputStream(ByteArray(0))
                        )
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val u = request?.url?.toString().orEmpty().lowercase(Locale.US)
                    return u.startsWith("intent://") || u.startsWith("vnd.youtube") || u.startsWith("market://")
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    view?.evaluateJavascript(buildTvCoreJs(), null)
                    if (isLightMode) applyThemeMode()
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(buildTvCoreJs(), null)
                    if (isLightMode) applyThemeMode()
                    view?.requestFocus()
                }
            }
        }

        root.addView(webView)
        setContentView(root)

        webView.requestFocus()
        webView.loadUrl(resolveStartUrl(intent))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val url = resolveStartUrl(intent)
        if (url != "https://www.youtube.com/tv#/") {
            webView.loadUrl(url)
        }
    }

    private fun resolveStartUrl(intent: Intent?): String {
        val data = intent?.data ?: return "https://www.youtube.com/tv#/"
        val v = data.getQueryParameter("v")
        if (!v.isNullOrBlank()) {
            return "https://www.youtube.com/tv#/watch?v=$v"
        }
        if (data.host?.contains("youtu.be") == true) {
            val id = data.lastPathSegment
            if (!id.isNullOrBlank()) {
                return "https://www.youtube.com/tv#/watch?v=$id"
            }
        }
        return "https://www.youtube.com/tv#/"
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
            if (::webView.isInitialized) webView.requestFocus()
        }
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode

        // Remote '0', 'Menu', or 'Info' triggers GitHub App Update
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 &&
            (code == KeyEvent.KEYCODE_0 ||
             code == KeyEvent.KEYCODE_MENU ||
             code == KeyEvent.KEYCODE_INFO)
        ) {
            checkAndInstallPlayTvUpdate()
            return true
        }

        // Remote '1' toggles Native Light / Dark Mode
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && code == KeyEvent.KEYCODE_1) {
            isLightMode = !isLightMode
            getSharedPreferences("playtv_prefs", MODE_PRIVATE).edit().putBoolean("light_mode", isLightMode).apply()
            applyThemeMode()
            val msg = if (isLightMode) "લાઈટ મોડ ચાલુ" else "ડાર્ક મોડ ચાલુ"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            return true
        }

        if (code == KeyEvent.KEYCODE_DPAD_CENTER) {
            val enterEvent = KeyEvent(
                event.downTime, event.eventTime, event.action,
                KeyEvent.KEYCODE_ENTER, event.repeatCount, event.metaState
            )
            return super.dispatchKeyEvent(enterEvent)
        }

        if (code == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (event.repeatCount > 4) {
                    finish()
                    return true
                }
                if (event.repeatCount == 0) {
                    sendJsKey("Escape", 27)
                }
            }
            return true
        }

        if (event.action == KeyEvent.ACTION_DOWN) {
            when (code) {
                KeyEvent.KEYCODE_SEARCH, KeyEvent.KEYCODE_VOICE_ASSIST -> {
                    webView.evaluateJavascript(
                        "(function(){var m=document.querySelector('ytlr-voice-search-button, button[aria-label*=\"Voice\"], button[aria-label*=\"Search\"]');if(m)m.click();})();",
                        null
                    )
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    webView.evaluateJavascript(
                        "(function(){var v=document.querySelector('video');if(v){if(v.paused)v.play().catch(function(){});else v.pause();}})();",
                        null
                    )
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                    webView.evaluateJavascript(
                        "(function(){var v=document.querySelector('video');if(v)v.play().catch(function(){});})();",
                        null
                    )
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    webView.evaluateJavascript(
                        "(function(){var v=document.querySelector('video');if(v)v.pause();})();",
                        null
                    )
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    webView.evaluateJavascript(
                        "(function(){var v=document.querySelector('video');if(v&&isFinite(v.duration))v.currentTime=Math.min(v.duration,v.currentTime+10);})();",
                        null
                    )
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    webView.evaluateJavascript(
                        "(function(){var v=document.querySelector('video');if(v)v.currentTime=Math.max(0,v.currentTime-10);})();",
                        null
                    )
                    return true
                }
            }
        }

        return super.dispatchKeyEvent(event)
    }

    private fun sendJsKey(key: String, keyCode: Int) {
        val js = """
            (function(){
                var target = document.activeElement || document.body || document;
                var opts = { key: '$key', code: '$key', keyCode: $keyCode, which: $keyCode, bubbles: true, cancelable: true };
                ['keydown', 'keyup'].forEach(function(type) {
                    var ev = new KeyboardEvent(type, opts);
                    try { Object.defineProperty(ev, 'keyCode', { get: function() { return $keyCode; } }); } catch(e) {}
                    try { Object.defineProperty(ev, 'which', { get: function() { return $keyCode; } }); } catch(e) {}
                    target.dispatchEvent(ev);
                });
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    override fun onResume() {
        super.onResume()
        if (::webView.isInitialized) webView.onResume()
    }

    override fun onPause() {
        super.onPause()
        if (::webView.isInitialized) webView.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }

    private fun isAdUrl(url: String): Boolean {
        val u = url.lowercase(Locale.US)
        return u.contains("doubleclick.net") ||
            u.contains("googlesyndication.com") ||
            u.contains("googleadservices.com") ||
            u.contains("adservice.google.") ||
            u.contains("/pagead/") ||
            u.contains("/api/stats/ads") ||
            u.contains("/youtubei/v1/player/ad_break") ||
            u.contains("/get_midroll_info") ||
            u.contains("/api/stats/qoe") ||
            u.contains("/csi_204") ||
            u.contains("/ptracking") ||
            u.contains("/youtubei/v1/log_event") ||
            u.contains("play.google.com/log")
    }

    private fun buildTvCoreJs(): String {
        return """
        (function() {
            if (window.__ptTvCoreReady) return;
            window.__ptTvCoreReady = true;

            // 1. Block AV1 software decoding only (keeps 144p to 1080p H.264/VP9 smooth in hardware)
            try {
                localStorage.removeItem('yt-player-bandwidth');
                if (window.MediaSource && MediaSource.isTypeSupported) {
                    var origMs = MediaSource.isTypeSupported.bind(MediaSource);
                    MediaSource.isTypeSupported = function(t) {
                        var s = String(t || '').toLowerCase();
                        if (s.indexOf('av01') !== -1 || s.indexOf('av1') !== -1) return false;
                        return origMs(t);
                    };
                }
                if (navigator.mediaCapabilities && navigator.mediaCapabilities.decodingInfo) {
                    var origDecode = navigator.mediaCapabilities.decodingInfo.bind(navigator.mediaCapabilities);
                    navigator.mediaCapabilities.decodingInfo = function(cfg) {
                        try {
                            var ct = (cfg && cfg.video && cfg.video.contentType) ? String(cfg.video.contentType).toLowerCase() : '';
                            if (ct.indexOf('av01') !== -1 || ct.indexOf('av1') !== -1) {
                                return Promise.resolve({ supported: false, smooth: false, powerEfficient: false });
                            }
                        } catch(e) {}
                        return origDecode(cfg);
                    };
                }
            } catch(e) {}

            // 2. Fast, Zero-Lag Ad & Home Banner Stripper (runs ONLY on YouTube API payloads)
            function isBannerKey(k) {
                var l = k.toLowerCase();
                return l.indexOf('masthead') !== -1 || l.indexOf('bannerpromo') !== -1 ||
                       l.indexOf('tvbanner') !== -1 || l.indexOf('spotlight') !== -1 ||
                       l.indexOf('heroshelf') !== -1 || l.indexOf('adslot') !== -1 ||
                       l.indexOf('featuredvideo') !== -1 || l.indexOf('carouselheader') !== -1;
            }

            function isBannerItem(item) {
                if (!item || typeof item !== 'object') return false;
                var ks = Object.keys(item);
                for (var i = 0; i < ks.length; i++) {
                    if (isBannerKey(ks[i])) return true;
                }
                if (item.shelfRenderer && item.shelfRenderer.content) {
                    var c = item.shelfRenderer.content;
                    var cks = Object.keys(c);
                    for (var j = 0; j < cks.length; j++) {
                        if (isBannerKey(cks[j])) return true;
                    }
                }
                return false;
            }

            function cleanYouTubeJson(obj, depth) {
                if (!obj || typeof obj !== 'object' || depth > 12) return obj;
                try {
                    if (Array.isArray(obj)) {
                        for (var i = obj.length - 1; i >= 0; i--) {
                            if (isBannerItem(obj[i])) {
                                obj.splice(i, 1);
                            } else {
                                cleanYouTubeJson(obj[i], depth + 1);
                            }
                        }
                        return obj;
                    }

                    if (obj.adPlacements) obj.adPlacements = [];
                    if (obj.playerAds) obj.playerAds = [];
                    if (obj.adSlots) obj.adSlots = [];
                    if (obj.adBreakParams) delete obj.adBreakParams;
                    if (obj.adBreakHeartbeatParams) delete obj.adBreakHeartbeatParams;

                    var objKeys = Object.keys(obj);
                    for (var k = 0; k < objKeys.length; k++) {
                        if (isBannerKey(objKeys[k])) delete obj[objKeys[k]];
                    }

                    if (obj.header && typeof obj.header === 'object') {
                        if (isBannerItem(obj.header) || obj.header.carouselHeaderRenderer) {
                            delete obj.header;
                        }
                    }

                    var keys = ['playerResponse', 'contents', 'tvBrowseRenderer', 'content', 'tvSurfaceContentRenderer', 'sectionListRenderer', 'twoColumnBrowseResultsRenderer', 'tabs', 'tabRenderer', 'onResponseReceivedActions', 'onResponseReceivedEndpoints', 'reloadContinuationItemsCommand', 'appendContinuationItemsAction', 'continuationContents', 'sectionListContinuation', 'continuationItems', 'items', 'shelves'];
                    for (var m = 0; m < keys.length; m++) {
                        var prop = keys[m];
                        if (obj[prop] && typeof obj[prop] === 'object') {
                            cleanYouTubeJson(obj[prop], depth + 1);
                        }
                    }
                } catch(e) {}
                return obj;
            }

            function shouldClean(res) {
                return res && typeof res === 'object' && (
                    res.adPlacements || res.playerAds || res.adSlots || res.playerResponse ||
                    res.contents || res.onResponseReceivedActions || res.onResponseReceivedEndpoints || res.continuationContents ||
                    res.tvBrowseRenderer || res.header
                );
            }

            if (window.ytInitialPlayerResponse) cleanYouTubeJson(window.ytInitialPlayerResponse, 0);
            if (window.ytInitialData) cleanYouTubeJson(window.ytInitialData, 0);

            var origParse = JSON.parse;
            JSON.parse = function() {
                var res = origParse.apply(this, arguments);
                if (shouldClean(res)) cleanYouTubeJson(res, 0);
                return res;
            };

            if (window.Response && Response.prototype && Response.prototype.json) {
                var origResJson = Response.prototype.json;
                Response.prototype.json = function() {
                    return origResJson.apply(this, arguments).then(function(data) {
                        if (shouldClean(data)) cleanYouTubeJson(data, 0);
                        return data;
                    });
                };
            }

            // 3. Proper Fullscreen Fit + Lightweight White Focus Glow + Clean Text/Badges
            function injectTvCss() {
                var host = document.head || document.documentElement; if (!host || document.getElementById('pt-tv-core-css')) return;
                var s = document.createElement('style');
                s.id = 'pt-tv-core-css';
                s.textContent =
                    'html, body { width: 100vw !important; height: 100vh !important; margin: 0 !important; padding: 0 !important; overflow: hidden !important; background-color: #000000 !important; }' +
                    'ytlr-app { width: 100vw !important; height: 100vh !important; margin: 0 !important; padding: 0 !important; overflow: visible !important; ' +
                    '  background-color: #000000 !important; background-image: none !important; ' +
                    '}' +
                    'ytlr-browse-page, ytlr-surface-content-renderer, ytlr-search-page { ' +
                    '  background-color: #000000 !important; background-image: none !important; ' +
                    '}' +
                    'ytlr-background-renderer, ytlr-entity-background-renderer, ytlr-surface-background-renderer, ' +
                    'ytlr-browse-page > .ytlr-background, [class*="entity-background"] { ' +
                    '  display: none !important; background: #000000 !important; ' +
                    '}' +
                    // Fast GPU-friendly white focus glow on tiles
                    'ytlr-tile-renderer.focused { outline: none !important; box-shadow: none !important; z-index: 999 !important; }' +
                    'ytlr-tile-renderer.focused ytlr-thumbnail-details { ' +
                    '  outline: 5px solid #FFFFFF !important; ' +
                    '  outline-offset: 2px !important; ' +
                    '  box-shadow: 0 0 22px 6px rgba(255, 255, 255, 0.98), 0 0 42px 12px rgba(255, 255, 255, 0.55) !important; ' +
                    '  border-radius: 12px !important; ' +
                    '}' +
                    'ytlr-button.focused, ytlr-button-renderer.focused, ' +
                    'ytlr-guide-entry-renderer.focused, ytlr-compact-link-renderer.focused, ' +
                    'ytlr-chip-cloud-chip-renderer.focused, ytlr-keyboard-key.focused, ' +
                    'ytlr-toggle-button-renderer.focused, ytlr-pivot-tab-renderer.focused { ' +
                    '  outline: 3px solid #FFFFFF !important; ' +
                    '  outline-offset: 2px !important; ' +
                    '  box-shadow: 0 0 10px 2px rgba(255, 255, 255, 0.7) !important; ' +
                    '  border-radius: 10px !important; ' +
                    '  z-index: 999 !important; ' +
                    '}' +
                    'video, .html5-main-video, .html5-video-player, .html5-video-container, #movie_player, ' +
                    'ytlr-player, ytlr-watch-page, ytlr-watch-metadata, .ytlr-watch-page { ' +
                    '  outline: none !important; box-shadow: none !important; border-radius: 0 !important; ' +
                    '}' +
                    '.ad-showing .ytp-ad-overlay-container, .ytp-ad-module, ' +
                    'ytlr-ad-slot-renderer, ytlr-tv-masthead-renderer, ytlr-masthead-renderer, ' +
                    'ytlr-hero-shelf-renderer, ytlr-spotlight-renderer, ytlr-carousel-header-renderer, ' +
                    'ytlr-tv-banner-renderer, ytlr-featured-video-renderer, ytlr-surface-header-renderer, ' +
                    'ytlr-device-deprecation-dialog, ytlr-upgrade-dialog, [class*="deprecation"], [class*="device-upgrade"] { ' +
                    '  display: none !important; height: 0 !important; min-height: 0 !important; margin: 0 !important; padding: 0 !important; pointer-events: none !important; ' +
                    '}' +
                    // Clean text & time badges (no black boxes, no Settings menu interference)
                    'ytlr-watch-metadata yt-formatted-string, ytlr-watch-metadata span, ' +
                    'ytlr-player-overlay yt-formatted-string, ytlr-player-overlay span, ' +
                    'ytlr-tile-metadata-renderer yt-formatted-string, ytlr-tile-metadata-renderer span, ' +
                    'ytlr-tile-renderer yt-formatted-string, ytlr-tile-renderer .ytlr-tile-metadata-renderer, ' +
                    'ytlr-shelf-renderer .ytlr-shelf-header-renderer yt-formatted-string, ' +
                    'ytlr-video-title, ytlr-line-renderer, ytlr-line-renderer *, ' +
                    'ytlr-metadata-line-renderer, ytlr-metadata-line-renderer *, ' +
                    'ytlr-thumbnail-overlay-time-status-renderer, ytlr-thumbnail-overlay-time-status-renderer *, ' +
                    'ytlr-time-status-renderer, ytlr-time-status-renderer *, [class*="time-status"], ' +
                    'ytlr-tooltip, ytlr-tooltip *, ytlr-tooltip-renderer, ytlr-tooltip-renderer *, ' +
                    'ytlr-button yt-formatted-string, ytlr-button yt-formatted-string *, ' +
                    'ytlr-toggle-button-renderer yt-formatted-string, ytlr-toggle-button-renderer yt-formatted-string *, ' +
                    'ytlr-watch-page yt-formatted-string, ytlr-watch-page yt-formatted-string *, ' +
                    'ytlr-line-renderer *::before, ytlr-line-renderer *::after, ' +
                    'ytlr-metadata-line-renderer *::before, ytlr-metadata-line-renderer *::after, ' +
                    'yt-formatted-string::before, yt-formatted-string::after { ' +
                    '  background: transparent !important; background-color: transparent !important; box-shadow: none !important; ' +
                    '}' +
                    'ytlr-badge-supported-renderer [class*="live"], ytlr-badge-supported-renderer [class*="LIVE"] { background-color: #CC0000 !important; color: #FFFFFF !important; }' +
                    'ytlr-metadata-line-renderer svg, ytlr-line-renderer svg, ytlr-tile-metadata-renderer yt-icon, ytlr-tile-metadata-renderer svg { ' +
                    '  filter: none !important; box-shadow: none !important; background: transparent !important; ' +
                    '}';
                host.appendChild(s); var lt = document.getElementById('pt-tv-light-css'); if (lt) host.appendChild(lt);
            }
            injectTvCss();

            // 4. Lightweight Ad-Skipper
            var wasAd = false;
            setInterval(function() {
                if (!document.getElementById('pt-tv-core-css')) injectTvCss();
                var p = document.querySelector('#movie_player, .html5-video-player');
                var isAd = (p && (p.classList.contains('ad-showing') || p.classList.contains('ad-interrupting'))) ||
                           !!document.querySelector('.ytp-ad-player-overlay, ytlr-ad-overlay');
                var v = document.querySelector('video');
                if (isAd) {
                    wasAd = true;
                    var skip = document.querySelector('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, ytlr-skip-button, button[class*="skip"]');
                    if (skip) try { skip.click(); } catch(e) {}
                    if (v && isFinite(v.duration) && v.duration > 0.2) {
                        v.muted = true;
                        try { v.currentTime = v.duration; v.playbackRate = 16.0; } catch(e) {}
                    }
                } else if (v) {
                    if (wasAd) {
                        wasAd = false;
                        try {
                            v.playbackRate = 1.0;
                            v.muted = false;
                            if (v.paused && !v.ended) v.play().catch(function(){});
                        } catch(e) {}
                    } else if (v.playbackRate > 2.0) {
                        try { v.playbackRate = 1.0; } catch(e) {}
                    }
                }
            }, 1000);
        })();
        """.trimIndent()
    }

    private fun applyThemeMode() {
        val enable = if (isLightMode) "true" else "false"
        val bgCol = if (isLightMode) Color.WHITE else Color.BLACK
        if (::rootLayout.isInitialized) rootLayout.setBackgroundColor(bgCol)
        if (::webView.isInitialized) webView.setBackgroundColor(bgCol)
        val js = """
            (function(){
                var id = 'pt-tv-light-css';
                var host = document.head || document.documentElement;
                var existing = document.getElementById(id);
                if ($enable) {
                    if (!existing && host) {
                        var s = document.createElement('style');
                        s.id = id;
                        s.textContent =
                            // 1. ONLY root & sidebar surfaces white (NEVER shelves/lists so thumbnails never hide!)
                            'html, body, ytlr-app, ytlr-browse-page, ytlr-tv-browse-renderer, ' +
                            'ytlr-search-page, ytlr-settings-page, ' +
                            'ytlr-guide-renderer, ytlr-guide-response-renderer, ytlr-guide-section-renderer, ' +
                            'ytlr-pivot-bar-renderer, ytlr-navigation-bar, [class*="guide-background"] { ' +
                            '  background-color: #FFFFFF !important; color: #0F0F0F !important; ' +
                            '}' +
                            // 2. Keep shelves transparent & protect all video thumbnails
                            'ytlr-section-list-renderer, ytlr-shelf-renderer, ytlr-horizontal-list-renderer, ytlr-tile-renderer { ' +
                            '  background-color: transparent !important; ' +
                            '}' +
                            'ytlr-thumbnail-details, yt-img-shadow, ytlr-tile-renderer img { ' +
                            '  opacity: 1 !important; visibility: visible !important; ' +
                            '}' +
                            // 3. Readable dark text on Browse / Search / Sidebar / Settings
                            'ytlr-browse-page yt-formatted-string, ytlr-browse-page span, ' +
                            'ytlr-search-page yt-formatted-string, ytlr-search-page span, ' +
                            'ytlr-settings-page yt-formatted-string, ytlr-settings-page span, ' +
                            'ytlr-guide-renderer yt-formatted-string, ytlr-guide-renderer span { ' +
                            '  color: #0F0F0F !important; text-shadow: none !important; ' +
                            '}' +
                            'ytlr-browse-page ytlr-metadata-line-renderer, ytlr-browse-page ytlr-metadata-line-renderer *, ' +
                            'ytlr-search-page ytlr-metadata-line-renderer, ytlr-search-page ytlr-metadata-line-renderer * { ' +
                            '  color: #555555 !important; ' +
                            '}' +
                            // 4. Dark icons while keeping YouTube Red Logo intact
                            'ytlr-guide-renderer yt-icon, ytlr-guide-response-renderer yt-icon, ytlr-pivot-bar-renderer yt-icon, ' +
                            'ytlr-browse-page yt-icon, ytlr-settings-page yt-icon { ' +
                            '  color: #0F0F0F !important; fill: #0F0F0F !important; ' +
                            '}' +
                            'ytlr-logo-renderer, ytlr-logo-renderer *, ytlr-logo-renderer svg, ytlr-logo-renderer path { ' +
                            '  fill: revert !important; color: revert !important; ' +
                            '}' +
                            // 5. Search bar, Chips & Keyboard light gray; focused item dark with white text
                            'ytlr-chip-cloud-chip-renderer, ytlr-search-text-box, ytlr-keyboard-key, ' +
                            'ytlr-browse-page ytlr-button, ytlr-browse-page ytlr-button-renderer { ' +
                            '  background-color: #EAEAEA !important; color: #0F0F0F !important; ' +
                            '}' +
                            'ytlr-guide-entry-renderer.focused, ytlr-chip-cloud-chip-renderer.focused, ytlr-keyboard-key.focused, ' +
                            'ytlr-browse-page ytlr-button.focused, ytlr-browse-page ytlr-button-renderer.focused { ' +
                            '  background-color: #1F1F1F !important; outline: 3px solid #0F0F0F !important; ' +
                            '}' +
                            'ytlr-guide-entry-renderer.focused *, ytlr-chip-cloud-chip-renderer.focused *, ytlr-keyboard-key.focused *, ' +
                            'ytlr-browse-page ytlr-button.focused *, ytlr-browse-page ytlr-button-renderer.focused * { ' +
                            '  color: #FFFFFF !important; fill: #FFFFFF !important; ' +
                            '}' +
                            // 6. Time badge white over thumbnail without box
                            'ytlr-thumbnail-overlay-time-status-renderer, ytlr-thumbnail-overlay-time-status-renderer *, ' +
                            'ytlr-time-status-renderer, ytlr-time-status-renderer * { ' +
                            '  color: #FFFFFF !important; background: transparent !important; text-shadow: 0 1px 4px rgba(0,0,0,0.95) !important; ' +
                            '}' +
                            // 7. Video Player 100% Native Dark + Red Progress Bar
                            'ytlr-watch-page, ytlr-player, #movie_player { background-color: #000000 !important; }' +
                            'ytlr-player-overlay, ytlr-watch-page ytlr-shelf-renderer { background-color: transparent !important; }' +
                            'ytlr-watch-metadata yt-formatted-string, ytlr-watch-metadata span, ' +
                            'ytlr-watch-page ytlr-tile-metadata-renderer yt-formatted-string, ' +
                            'ytlr-watch-page ytlr-tile-metadata-renderer span { ' +
                            '  color: #FFFFFF !important; text-shadow: 0 1px 4px rgba(0,0,0,0.9) !important; ' +
                            '}' +
                            'ytlr-watch-page ytlr-button.focused *, ytlr-watch-page ytlr-button-renderer.focused * { ' +
                            '  color: #0F0F0F !important; text-shadow: none !important; ' +
                            '}' +
                            '.ytp-play-progress, .ytlr-progress-bar__played, [class*="progress-bar-played"] { background-color: #FF0000 !important; }' +
                            // 8. Extra-strong White Border + Glow clearly visible from far away in Light Mode too
                            'ytlr-tile-renderer.focused { outline: none !important; box-shadow: none !important; z-index: 999 !important; }' +
                            'ytlr-tile-renderer.focused ytlr-thumbnail-details { ' +
                            '  outline: 5px solid #FFFFFF !important; ' +
                            '  outline-offset: 2px !important; ' +
                            '  box-shadow: 0 0 18px 5px rgba(255,255,255,1), 0 0 34px 10px rgba(0,0,0,0.65) !important; ' +
                            '  border-radius: 12px !important; ' +
                            '}';
                        host.appendChild(s);
                    }
                } else {
                    if (existing) existing.remove();
                }
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun checkAndInstallPlayTvUpdate() {
        if (isUpdating) {
            Toast.makeText(this, "અપડેટ પહેલેથી ચાલુ છે...", Toast.LENGTH_SHORT).show()
            return
        }

        isUpdating = true
        Toast.makeText(this, "અપડેટ ચેક થાય છે...", Toast.LENGTH_SHORT).show()

        Thread {
            try {
                val url = URL("https://api.github.com/repos/zalavanraj716-dot/PlayTV/releases/latest")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.github.v3+json")
                    setRequestProperty("User-Agent", "PlayTV-AndroidTV-Updater")
                    connectTimeout = 12000
                    readTimeout = 12000
                }
                if (conn.responseCode != 200) {
                    runOnUiThread {
                        Toast.makeText(this, "GitHub પર નવું Release મળ્યું નથી (Code: ${conn.responseCode}).", Toast.LENGTH_LONG).show()
                    }
                    return@Thread
                }

                val json = JSONObject(conn.inputStream.bufferedReader().readText())
                val assets = json.optJSONArray("assets")
                var apkUrl: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                            apkUrl = a.optString("browser_download_url")
                            break
                        }
                    }
                }
                if (apkUrl == null) {
                    runOnUiThread {
                        Toast.makeText(this, "Release માં APK ફાઇલ નથી.", Toast.LENGTH_LONG).show()
                    }
                    return@Thread
                }

                runOnUiThread {
                    Toast.makeText(this, "નવું અપડેટ ડાઉનલોડ થાય છે...", Toast.LENGTH_SHORT).show()
                }

                val outFile = File(externalCacheDir ?: cacheDir, "PlayTV_update.apk")
                val dlConn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "PlayTV-AndroidTV-Updater")
                    connectTimeout = 15000
                    readTimeout = 30000
                }
                dlConn.inputStream.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }

                runOnUiThread {
                    val uri = FileProvider.getUriForFile(this, "${packageName}.provider", outFile)
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(intent)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "અપડેટ એરર: ${e.message}", Toast.LENGTH_LONG).show()
                }
            } finally {
                isUpdating = false
            }
        }.start()
    }
}
