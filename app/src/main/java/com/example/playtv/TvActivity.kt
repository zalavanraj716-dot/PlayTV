package com.example.playtv

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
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
import android.widget.TextView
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

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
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
            setBackgroundColor(Color.BLACK)
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isFocusable = true
            isFocusableInTouchMode = true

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
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(buildTvCoreJs(), null)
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
        if (event.action == KeyEvent.ACTION_DOWN &&
            (code == KeyEvent.KEYCODE_0 ||
             code == KeyEvent.KEYCODE_MENU ||
             code == KeyEvent.KEYCODE_INFO)
        ) {
            checkAndInstallPlayTvUpdate()
            return true
        }

        // PLAYTV_THEME_TOGGLE_KEY: Remote '1' toggles Light Mode / Dark Mode
        if (event.action == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_1) {
            isLightMode = !isLightMode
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
                target.dispatchEvent(new KeyboardEvent('keydown', opts));
                target.dispatchEvent(new KeyboardEvent('keyup', opts));
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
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
        val tvW = maxOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels).coerceAtLeast(1920)
        val tvH = minOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels).coerceAtLeast(1080)
        return """
        (function() {
            if (window.__ptTvCoreReady) return;
            window.__ptTvCoreReady = true;

            // 1. Unlock 1080p60fps + Block AV1 software decoding (Force smooth H.264/VP9)
            var tvW = $tvW;
            var tvH = $tvH;
            try {
                var targetDpr = (window.innerWidth && window.innerWidth > 0) ? (tvW / window.innerWidth) : 2;
                if (targetDpr < 1) targetDpr = 1;
                Object.defineProperty(window.screen, 'width', { get: function() { return tvW; }, configurable: true });
                Object.defineProperty(window.screen, 'height', { get: function() { return tvH; }, configurable: true });
                Object.defineProperty(window.screen, 'availWidth', { get: function() { return tvW; }, configurable: true });
                Object.defineProperty(window.screen, 'availHeight', { get: function() { return tvH; }, configurable: true });
                Object.defineProperty(window, 'outerWidth', { get: function() { return tvW; }, configurable: true });
                Object.defineProperty(window, 'outerHeight', { get: function() { return tvH; }, configurable: true });
                Object.defineProperty(window, 'devicePixelRatio', { get: function() { return targetDpr; }, configurable: true });
            } catch(e) {}

            try {
                if (navigator.mediaCapabilities && navigator.mediaCapabilities.decodingInfo) {
                    var origDecode = navigator.mediaCapabilities.decodingInfo.bind(navigator.mediaCapabilities);
                    navigator.mediaCapabilities.decodingInfo = function(cfg) {
                        try {
                            var ct = (cfg && cfg.video && cfg.video.contentType) ? String(cfg.video.contentType).toLowerCase() : '';
                            if (ct.indexOf('av01') !== -1 || ct.indexOf('av1') !== -1) {
                                return Promise.resolve({ supported: false, smooth: false, powerEfficient: false });
                            }
                        } catch(e) {}
                        return origDecode(cfg).then(function(res) {
                            if (cfg && cfg.video && cfg.video.height && cfg.video.height <= tvH) {
                                return { supported: true, smooth: true, powerEfficient: true };
                            }
                            return res;
                        }).catch(function() {
                            return { supported: true, smooth: true, powerEfficient: true };
                        });
                    };
                }
            } catch(e) {}

            try {
                localStorage.removeItem('yt-player-quality');
                var nowTs = Date.now();
                localStorage.setItem('yt-player-bandwidth', JSON.stringify({
                    data: JSON.stringify({ delay: 0.05, bps: 35000000 }),
                    expiration: nowTs + 2592000000,
                    creation: nowTs
                }));
            } catch(e) {}

            // 2. Deep Ad + Home Masthead/Hero Banner Stripper (at JSON API level before rendering!)
            var BANNER_KEYS = [
                'adSlotRenderer', 'tvMastheadRenderer', 'mastheadRenderer',
                'promotedSparklesWebRenderer', 'bannerPromoRenderer',
                'statementBannerRenderer', 'primetimePromoRenderer',
                'tvBannerRenderer', 'carouselHeaderRenderer',
                'featuredVideoRenderer', 'spotlightRenderer',
                'heroShelfRenderer', 'tvHeroShelfRenderer',
                'surfaceMastheadRenderer', 'tvSurfaceMastheadRenderer'
            ];

            function isBannerItem(item) {
                if (!item || typeof item !== 'object') return false;
                for (var i = 0; i < BANNER_KEYS.length; i++) {
                    if (item[BANNER_KEYS[i]]) return true;
                }
                if (item.shelfRenderer && item.shelfRenderer.content) {
                    var c = item.shelfRenderer.content;
                    for (var j = 0; j < BANNER_KEYS.length; j++) {
                        if (c[BANNER_KEYS[j]]) return true;
                    }
                    if (c.horizontalListRenderer && Array.isArray(c.horizontalListRenderer.items) && c.horizontalListRenderer.items.length === 1) {
                        var first = c.horizontalListRenderer.items[0];
                        if (first && (first.tvMastheadRenderer || first.adSlotRenderer || first.featuredVideoRenderer || first.carouselItemRenderer || first.tvBannerRenderer)) {
                            return true;
                        }
                    }
                }
                return false;
            }

            function cleanYouTubeJson(obj, depth) {
                if (!obj || typeof obj !== 'object' || depth > 14) return obj;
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
                        var kn = objKeys[k];
                        var kl = kn.toLowerCase();
                        if (kl.indexOf('masthead') !== -1 || kl.indexOf('bannerpromo') !== -1 ||
                            kl.indexOf('tvbanner') !== -1 || kl.indexOf('spotlight') !== -1 ||
                            kl.indexOf('heroshelf') !== -1 || kl.indexOf('adslot') !== -1 ||
                            kl.indexOf('featuredvideo') !== -1 || kl.indexOf('carouselheader') !== -1) {
                            delete obj[kn];
                        }
                    }

                    if (obj.header && typeof obj.header === 'object') {
                        if (isBannerItem(obj.header) || obj.header.tvSurfaceHeaderRenderer || obj.header.carouselHeaderRenderer) {
                            delete obj.header;
                        }
                    }

                    var keys = ['playerResponse', 'contents', 'tvBrowseRenderer', 'content', 'tvSurfaceContentRenderer', 'sectionListRenderer', 'twoColumnBrowseResultsRenderer', 'tabs', 'tabRenderer', 'onResponseReceivedActions', 'onResponseReceivedEndpoints', 'reloadContinuationItemsCommand', 'appendContinuationItemsAction', 'continuationContents', 'sectionListContinuation', 'continuationItems', 'items', 'shelves', 'richGridRenderer'];
                    for (var m = 0; m < keys.length; m++) {
                        var prop = keys[m];
                        if (obj[prop] && typeof obj[prop] === 'object') {
                            cleanYouTubeJson(obj[prop], depth + 1);
                        }
                    }
                } catch(e) {}
                return obj;
            }

            if (window.ytInitialPlayerResponse) cleanYouTubeJson(window.ytInitialPlayerResponse, 0);
            if (window.ytInitialData) cleanYouTubeJson(window.ytInitialData, 0);

            var origParse = JSON.parse;
            JSON.parse = function() {
                var res = origParse.apply(this, arguments);
                if (res && typeof res === 'object') {
                    cleanYouTubeJson(res, 0);
                }
                return res;
            };

            if (window.Response && Response.prototype && Response.prototype.json) {
                var origResJson = Response.prototype.json;
                Response.prototype.json = function() {
                    return origResJson.apply(this, arguments).then(function(data) {
                        if (data && typeof data === 'object') cleanYouTubeJson(data, 0);
                        return data;
                    });
                };
            }

            if (window.XMLHttpRequest) {
                var origOpen = XMLHttpRequest.prototype.open;
                XMLHttpRequest.prototype.open = function(method, url) {
                    this.__ptUrl = String(url || '');
                    return origOpen.apply(this, arguments);
                };
                var origSend = XMLHttpRequest.prototype.send;
                XMLHttpRequest.prototype.send = function() {
                    if (this.__ptUrl && (this.__ptUrl.indexOf('/player/ad_break') !== -1 || this.__ptUrl.indexOf('/get_midroll_info') !== -1)) {
                        try { this.abort(); } catch(e) {}
                        return;
                    }
                    return origSend.apply(this, arguments);
                };
            }

                        // 3. Dark Mode + White Focus Glow + Clean Text/Time Badges
            function injectTvCss() {
                if (!document.head || document.getElementById('pt-tv-core-css')) return;
                var s = document.createElement('style');
                s.id = 'pt-tv-core-css';
                s.textContent =
                    'ytlr-tile-renderer.focused, ytlr-tile-renderer.focused ytlr-thumbnail-details { ' +
                    '  outline: 4px solid #FFFFFF !important; ' +
                    '  outline-offset: 2px !important; ' +
                    '  box-shadow: 0 0 18px 4px rgba(255, 255, 255, 0.95), 0 0 34px 8px rgba(255, 255, 255, 0.55) !important; ' +
                    '  border-radius: 12px !important; ' +
                    '  z-index: 999 !important; ' +
                    '}' +
                    'ytlr-button.focused, ytlr-button-renderer.focused, ' +
                    'ytlr-guide-entry-renderer.focused, ytlr-compact-link-renderer.focused, ' +
                    'ytlr-chip-cloud-chip-renderer.focused, ytlr-keyboard-key.focused, ' +
                    'ytlr-toggle-button-renderer.focused, ytlr-pivot-tab-renderer.focused { ' +
                    '  outline: 3px solid #FFFFFF !important; ' +
                    '  outline-offset: 2px !important; ' +
                    '  box-shadow: 0 0 12px 2px rgba(255, 255, 255, 0.75) !important; ' +
                    '  border-radius: 10px !important; ' +
                    '  z-index: 999 !important; ' +
                    '}' +
                    'video, .html5-main-video, .html5-video-player, .html5-video-container, #movie_player, ' +
                    'ytlr-player, ytlr-watch-page, ytlr-watch-metadata, .ytlr-watch-page, ' +
                    'html, body, ytlr-app, ytlr-browse-page, ytlr-search-page { ' +
                    '  outline: none !important; ' +
                    '  box-shadow: none !important; ' +
                    '  border-radius: 0 !important; ' +
                    '}' +
                    '.ad-showing .ytp-ad-overlay-container, .ytp-ad-module, ' +
                    'ytlr-ad-slot-renderer, ytlr-tv-masthead-renderer, ytlr-masthead-renderer, ' +
                    'ytlr-hero-shelf-renderer, ytlr-spotlight-renderer, ytlr-carousel-header-renderer, ' +
                    'ytlr-tv-banner-renderer, ytlr-featured-video-renderer, ytlr-surface-header-renderer, ' +
                    'ytlr-device-deprecation-dialog, ytlr-upgrade-dialog, [class*="deprecation"], [class*="device-upgrade"] { ' +
                    '  display: none !important; height: 0 !important; min-height: 0 !important; margin: 0 !important; padding: 0 !important; pointer-events: none !important; ' +
                    '}' +
                    // Remove background behind text & video duration badges (34:51)
                    'ytlr-watch-metadata yt-formatted-string, ytlr-watch-metadata span, ' +
                    'ytlr-player-overlay yt-formatted-string, ytlr-player-overlay span, ' +
                    'ytlr-tile-metadata-renderer yt-formatted-string, ytlr-tile-metadata-renderer span, ' +
                    'ytlr-tile-renderer yt-formatted-string, ytlr-tile-renderer .ytlr-tile-metadata-renderer, ' +
                    'ytlr-shelf-renderer .ytlr-shelf-header-renderer yt-formatted-string, ' +
                    'ytlr-video-title, ytlr-line-renderer, ytlr-line-renderer *, ' +
                    'ytlr-metadata-line-renderer, ytlr-metadata-line-renderer *, ' +
                    'ytlr-thumbnail-overlay-time-status-renderer, ytlr-thumbnail-overlay-time-status-renderer *, ' +
                    'ytlr-time-status-renderer, ytlr-time-status-renderer *, [class*="time-status"] { ' +
                    '  background: transparent !important; ' +
                    '  background-color: transparent !important; ' +
                    '  box-shadow: none !important; ' +
                    '}' +
                    // Remove unwanted glow behind small play icon (▷) in metadata
                    'ytlr-metadata-line-renderer svg, ytlr-line-renderer svg, ytlr-tile-metadata-renderer yt-icon, ytlr-tile-metadata-renderer svg { ' +
                    '  filter: none !important; ' +
                    '  box-shadow: none !important; ' +
                    '  background: transparent !important; ' +
                    '}' +
                    // Pure black background in Dark Mode (hide big backdrop image)
                    'html, body, ytlr-app, ytlr-browse-page, ytlr-surface-content-renderer, ytlr-search-page { ' +
                    '  background-color: #000000 !important; ' +
                    '  background-image: none !important; ' +
                    '}' +
                    'ytlr-background-renderer, ytlr-entity-background-renderer, ytlr-surface-background-renderer, ' +
                    'ytlr-browse-page > .ytlr-background, [class*="entity-background"] { ' +
                    '  display: none !important; ' +
                    '  background: #000000 !important; ' +
                    '}';
                document.head.appendChild(s);
            }
            injectTvCss();

            // 4. Lightweight Ad-Skipper + Deprecation Toast Guard
            var wasAd = false;
            setInterval(function() {
                injectTvCss();
                var p = document.querySelector('#movie_player, .html5-video-player');
                var isAd = (p && (p.classList.contains('ad-showing') || p.classList.contains('ad-interrupting'))) ||
                           !!document.querySelector('.ytp-ad-player-overlay, ytlr-ad-overlay');
                var v = document.querySelector('video');
                if (v && v.preload !== 'auto') { try { v.preload = 'auto'; } catch(e) {} }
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
                    } else if (v.playbackRate !== 1.0) {
                        try { v.playbackRate = 1.0; } catch(e) {}
                    }
                }
            }, 900);
        })();
        """.trimIndent()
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

    private fun applyThemeMode() {
        val enable = if (isLightMode) "true" else "false"
        val js = """
            (function(){
                var id = 'pt-tv-light-css';
                var existing = document.getElementById(id);
                if ($enable) {
                    if (!existing && document.head) {
                        var s = document.createElement('style');
                        s.id = id;
                        s.textContent =
                            // Proper YouTube Light Mode for Browse / Home / Search / Sidebar ONLY
                            'html, body, ytlr-app, ytlr-browse-page, ytlr-surface-content-renderer, ytlr-search-page, ytlr-guide-renderer, ytlr-pivot-bar-renderer { ' +
                            '  background-color: #FFFFFF !important; ' +
                            '  background: #FFFFFF !important; ' +
                            '  color: #0F0F0F !important; ' +
                            '}' +
                            'ytlr-browse-page yt-formatted-string, ytlr-browse-page span, ' +
                            'ytlr-search-page yt-formatted-string, ytlr-search-page span, ' +
                            'ytlr-guide-renderer yt-formatted-string, ytlr-guide-renderer span, ' +
                            'ytlr-shelf-renderer .ytlr-shelf-header-renderer yt-formatted-string { ' +
                            '  color: #0F0F0F !important; ' +
                            '  text-shadow: none !important; ' +
                            '}' +
                            'ytlr-browse-page ytlr-metadata-line-renderer, ytlr-browse-page ytlr-metadata-line-renderer *, ' +
                            'ytlr-search-page ytlr-metadata-line-renderer, ytlr-search-page ytlr-metadata-line-renderer * { ' +
                            '  color: #606060 !important; ' +
                            '}' +
                            'ytlr-guide-renderer svg, ytlr-guide-renderer yt-icon, ytlr-browse-page yt-icon { ' +
                            '  color: #0F0F0F !important; fill: #0F0F0F !important; ' +
                            '}' +
                            // Keep duration text (34:51) white & readable over thumbnails without box
                            'ytlr-thumbnail-overlay-time-status-renderer, ytlr-thumbnail-overlay-time-status-renderer *, ' +
                            'ytlr-time-status-renderer, ytlr-time-status-renderer * { ' +
                            '  color: #FFFFFF !important; ' +
                            '  background: transparent !important; ' +
                            '  text-shadow: 0 1px 4px rgba(0, 0, 0, 0.95) !important; ' +
                            '}' +
                            // Keep Video Player & Red Progress Bar 100% Native YouTube
                            'ytlr-watch-page, ytlr-player, ytlr-player-overlay { ' +
                            '  background-color: transparent !important; ' +
                            '}' +
                            'ytlr-watch-page yt-formatted-string, ytlr-watch-page span, ' +
                            'ytlr-player-overlay yt-formatted-string, ytlr-player-overlay span { ' +
                            '  color: #FFFFFF !important; ' +
                            '  text-shadow: 0 1px 4px rgba(0, 0, 0, 0.9) !important; ' +
                            '}' +
                            '.ytp-play-progress, .ytlr-progress-bar__played, [class*="progress-bar-played"] { ' +
                            '  background-color: #FF0000 !important; ' +
                            '}' +
                            // Keep Focused Video Tile Border WHITE with strong glow in Light Mode too
                            'ytlr-tile-renderer.focused, ytlr-tile-renderer.focused ytlr-thumbnail-details { ' +
                            '  outline: 4px solid #FFFFFF !important; ' +
                            '  box-shadow: 0 0 18px 4px rgba(255, 255, 255, 0.95), 0 0 28px 8px rgba(0, 0, 0, 0.45) !important; ' +
                            '}';
                        document.head.appendChild(s);
                    }
                } else {
                    if (existing) existing.remove();
                }
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

}