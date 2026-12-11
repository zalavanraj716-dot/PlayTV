package com.example.playtv

import android.Manifest
import android.annotation.SuppressLint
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
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.ByteArrayInputStream
import java.util.Locale

class TvActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        // Request Mic permission for TV remote voice search
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 201)
        }

        // Safe TV overscan padding so top search bar & corners never get cut off
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#F4F5F7"))
            setPadding(dp(16), dp(14), dp(16), dp(14))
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
            setBackgroundColor(Color.parseColor("#F4F5F7"))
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
                "Mozilla/5.0 (Web0S; Linux/SmartTV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36 SmartTV"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }

            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webChromeClient = object : WebChromeClient() {
                override fun getDefaultVideoPoster(): Bitmap {
                    return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                }

                // Grant Microphone access to YouTube TV for Voice Search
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
                    view?.evaluateJavascript(buildTvEnhanceJs(), null)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(buildTvEnhanceJs(), null)
                    view?.requestFocus()
                }
            }
        }

        root.addView(webView)
        setContentView(root)
        webView.requestFocus()
        webView.loadUrl("https://www.youtube.com/tv#/")
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode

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
            u.contains("/api/stats/ads")
    }

    private fun buildTvEnhanceJs(): String = """
        (function() {
            // 1. Unlock 1080p 60fps by reporting 1920x1080 screen to YouTube TV
            try {
                Object.defineProperty(window.screen, 'width', { get: function() { return 1920; }, configurable: true });
                Object.defineProperty(window.screen, 'height', { get: function() { return 1080; }, configurable: true });
                Object.defineProperty(window.screen, 'availWidth', { get: function() { return 1920; }, configurable: true });
                Object.defineProperty(window.screen, 'availHeight', { get: function() { return 1080; }, configurable: true });
                Object.defineProperty(window, 'devicePixelRatio', { get: function() { return 2; }, configurable: true });
            } catch(e) {}

            // Set default quality preference to 1080p (hd1080)
            try {
                var exp = Date.now() + 31536000000;
                localStorage.setItem('yt-player-quality', JSON.stringify({ data: 'hd1080', expiration: exp, creation: Date.now() }));
            } catch(e) {}

            if (window.__ptTvInjected) return;
            window.__ptTvInjected = true;

            // 2. Light Mode UI + High-Contrast Blue Glow Border (Video stays untouched)
            function injectGlowAndLightCss() {
                if (!document.head || document.getElementById('pt-tv-glow-css')) return;
                var s = document.createElement('style');
                s.id = 'pt-tv-glow-css';
                s.textContent =
                    'html, body, ytlr-app, ytlr-browse-page, ytlr-search-page, ytlr-guide-response, ' +
                    'ytlr-surface-renderer, ytlr-tv-surface-content-renderer, ytlr-pivot-shelf-renderer, ' +
                    'ytlr-guide-renderer, ytlr-search-text-box-renderer { ' +
                    '  background-color: #F4F5F7 !important; ' +
                    '  color: #111111 !important; ' +
                    '}' +
                    'yt-formatted-string, .ytlr-tile-metadata-renderer, .ytlr-shelf-header-renderer, ' +
                    'ytlr-guide-entry-renderer, ytlr-chip-cloud-chip-renderer, ytlr-keyboard-key { ' +
                    '  color: #111111 !important; ' +
                    '}' +
                    'ytlr-guide-entry-renderer yt-icon, ytlr-browse-page yt-icon, ytlr-search-page yt-icon { ' +
                    '  color: #1A1A1A !important; fill: #1A1A1A !important; ' +
                    '}' +
                    'ytlr-tile-renderer.focused, ytlr-tile-renderer.focused ytlr-thumbnail-details, ' +
                    'ytlr-button.focused, ytlr-button-renderer.focused, ' +
                    'ytlr-guide-entry-renderer.focused, ytlr-compact-link-renderer.focused, ' +
                    'ytlr-chip-cloud-chip-renderer.focused, ytlr-keyboard-key.focused, ' +
                    'ytlr-toggle-button-renderer.focused, ytlr-pivot-tab-renderer.focused { ' +
                    '  outline: 4px solid #0066FF !important; ' +
                    '  outline-offset: 2px !important; ' +
                    '  box-shadow: 0 0 18px 4px rgba(0, 102, 255, 0.85), 0 0 6px 2px rgba(0, 102, 255, 0.5) !important; ' +
                    '  border-radius: 10px !important; ' +
                    '  z-index: 999 !important; ' +
                    '}' +
                    'video, .html5-main-video, .html5-video-player, .html5-video-container, #movie_player, ' +
                    'ytlr-player, ytlr-watch-page, ytlr-watch-metadata, .ytlr-watch-page { ' +
                    '  background-color: #000000 !important; ' +
                    '  outline: none !important; ' +
                    '  box-shadow: none !important; ' +
                    '  border-radius: 0 !important; ' +
                    '}' +
                    'ytlr-watch-page yt-formatted-string, ytlr-player yt-formatted-string, ytlr-player yt-icon { ' +
                    '  color: #FFFFFF !important; fill: #FFFFFF !important; ' +
                    '}' +
                    '.ad-showing .ytp-ad-overlay-container, .ytp-ad-module, ytlr-ad-slot-renderer { display: none !important; }';
                document.head.appendChild(s);
            }
            injectGlowAndLightCss();

            // 3. Strip Ads directly from /youtubei/v1/player JSON
            function stripAds(obj) {
                if (!obj || typeof obj !== 'object') return obj;
                try {
                    if (obj.adPlacements) obj.adPlacements = [];
                    if (obj.playerAds) obj.playerAds = [];
                    if (obj.adSlots) obj.adSlots = [];
                    if (obj.adBreakHeartbeatParams) delete obj.adBreakHeartbeatParams;
                } catch(e) {}
                return obj;
            }
            if (window.ytInitialPlayerResponse) stripAds(window.ytInitialPlayerResponse);

            var origFetch = window.fetch;
            if (origFetch) {
                window.fetch = function() {
                    var url = (arguments[0] && arguments[0].url) ? arguments[0].url : String(arguments[0] || '');
                    if (url.indexOf('/youtubei/v1/player') !== -1) {
                        return origFetch.apply(this, arguments).then(function(res) {
                            return res.clone().json().then(function(data) {
                                stripAds(data);
                                return new Response(JSON.stringify(data), {
                                    status: res.status, statusText: res.statusText, headers: res.headers
                                });
                            }).catch(function() { return res; });
                        });
                    }
                    return origFetch.apply(this, arguments);
                };
            }

            // 4. Auto-select 1080p once per video + Fast Ad-Skipper
            var lastVid = '';
            var wasAd = false;
            setInterval(function() {
                injectGlowAndLightCss();
                var p = document.querySelector('#movie_player, .html5-video-player');
                var isAd = p && (p.classList.contains('ad-showing') || p.classList.contains('ad-interrupting'));
                var v = document.querySelector('video');
                if (isAd) {
                    wasAd = true;
                    var skip = document.querySelector('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, button[class*="skip"]');
                    if (skip) try { skip.click(); } catch(e) {}
                    if (v && isFinite(v.duration) && v.duration > 0.2) {
                        v.muted = true;
                        try { v.currentTime = v.duration; v.playbackRate = 16.0; } catch(e) {}
                    }
                } else if (v) {
                    if (p && typeof p.getVideoData === 'function') {
                        try {
                            var vd = p.getVideoData();
                            var vid = vd && vd.video_id ? vd.video_id : '';
                            if (vid && vid !== lastVid) {
                                lastVid = vid;
                                if (typeof p.setPlaybackQualityRange === 'function') p.setPlaybackQualityRange('hd1080', 'hd1080');
                                if (typeof p.setPlaybackQuality === 'function') p.setPlaybackQuality('hd1080');
                            }
                        } catch(e) {}
                    }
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
            }, 700);
        })();
    """.trimIndent()
}
