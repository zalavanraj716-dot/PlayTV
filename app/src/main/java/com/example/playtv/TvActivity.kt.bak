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
                // PLAYTV_HIDE_MASTHEAD_FIX
                view?.evaluateJavascript("""
                    (function(){
                      try {
                        if (!document.getElementById('playtv-no-masthead-css')) {
                          var st = document.createElement('style');
                          st.id = 'playtv-no-masthead-css';
                          st.innerHTML = 'ytlr-tv-masthead-renderer, ytlr-masthead-renderer, ytlr-ad-slot-renderer, ytlr-hero-shelf-renderer, ytlr-promoted-sparkles-web-renderer, [class*="masthead"], [class*="ad-slot"] { display: none !important; height: 0 !important; min-height: 0 !important; max-height: 0 !important; margin: 0 !important; padding: 0 !important; overflow: hidden !important; pointer-events: none !important; }';
                          (document.head || document.documentElement).appendChild(st);
                        }
                        var hideMasthead = function() {
                          var nodes = document.querySelectorAll('ytlr-tv-masthead-renderer, ytlr-masthead-renderer, ytlr-ad-slot-renderer, ytlr-hero-shelf-renderer');
                          for (var i = 0; i < nodes.length; i++) {
                            var shelf = nodes[i].closest('ytlr-shelf-renderer, ytlr-surface-header-renderer') || nodes[i];
                            shelf.style.display = 'none';
                            shelf.style.height = '0px';
                            shelf.style.margin = '0px';
                          }
                        };
                        hideMasthead();
                        if (!window.__playtvMastheadObs) {
                          window.__playtvMastheadObs = new MutationObserver(hideMasthead);
                          window.__playtvMastheadObs.observe(document.documentElement, { childList: true, subtree: true });
                        }
                      } catch(e) {}
                    })();
                """.trimIndent(), null)

                // PLAYTV_NO_DEPRECATION_FIX
                view?.evaluateJavascript("""
                    (function(){
                      try {
                        if (!document.getElementById('playtv-no-warn-css')) {
                          var st = document.createElement('style');
                          st.id = 'playtv-no-warn-css';
                          st.innerHTML = 'ytlr-device-deprecation-dialog, ytlr-upgrade-dialog, [class*="deprecation"], [class*="device-upgrade"] { display: none !important; visibility: hidden !important; pointer-events: none !important; }';
                          (document.head || document.documentElement).appendChild(st);
                        }
                        var hideWarn = function() {
                          var els = document.querySelectorAll('ytlr-toast-manager, ytlr-popup-container, div, span');
                          for (var i = 0; i < els.length; i++) {
                            var t = els[i].innerText || '';
                            if (t.indexOf('device-upgrade') !== -1 || t.indexOf('no longer fully supports') !== -1 || t.indexOf('સંપૂર્ણપણે YouTubeને સપોર્ટ') !== -1 || t.indexOf('સંપૂર્ણ રીતે સપોર્ટેડ નથી') !== -1) {
                              var box = els[i].closest('ytlr-dialog-layout, ytlr-overlay-renderer, ytlr-toast-renderer, ytlr-notification-action-renderer');
                              if (box) box.style.display = 'none';
                            }
                          }
                        };
                        hideWarn();
                        if (!window.__playtvWarnObs) {
                          window.__playtvWarnObs = new MutationObserver(hideWarn);
                          window.__playtvWarnObs.observe(document.documentElement, { childList: true, subtree: true });
                        }
                      } catch(e) {}
                    })();
                """.trimIndent(), null)

                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(buildTvCoreJs(), null)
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

            // 1. Unlock 240p -> 1080p60fps based on TV hardware support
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

            // 2. Deep Ad-Stripper (Response.prototype.json + JSON.parse + XHR)
            function stripAds(obj) {
                if (!obj || typeof obj !== 'object') return obj;
                try {
                    if (obj.adPlacements) obj.adPlacements = [];
                    if (obj.playerAds) obj.playerAds = [];
                    if (obj.adSlots) obj.adSlots = [];
                    if (obj.adBreakParams) delete obj.adBreakParams;
                    if (obj.adBreakHeartbeatParams) delete obj.adBreakHeartbeatParams;
                    if (obj.playerResponse && typeof obj.playerResponse === 'object') {
                        stripAds(obj.playerResponse);
                    }
                } catch(e) {}
                return obj;
            }
            if (window.ytInitialPlayerResponse) stripAds(window.ytInitialPlayerResponse);

            var origParse = JSON.parse;
            JSON.parse = function() {
                var res = origParse.apply(this, arguments);
                if (res && typeof res === 'object' && (res.adPlacements || res.playerAds || res.adSlots || res.playerResponse)) {
                    stripAds(res);
                }
                return res;
            };

            if (window.Response && Response.prototype && Response.prototype.json) {
                var origResJson = Response.prototype.json;
                Response.prototype.json = function() {
                    return origResJson.apply(this, arguments).then(function(data) {
                        if (data && typeof data === 'object') stripAds(data);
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

            // 3. Dark Mode + Cyan-White Glow Border (Video stays clean)
            function injectGlowCss() {
                if (!document.head || document.getElementById('pt-tv-glow-css')) return;
                var s = document.createElement('style');
                s.id = 'pt-tv-glow-css';
                s.textContent =
                    'ytlr-tile-renderer.focused, ytlr-tile-renderer.focused ytlr-thumbnail-details, ' +
                    'ytlr-button.focused, ytlr-button-renderer.focused, ' +
                    'ytlr-guide-entry-renderer.focused, ytlr-compact-link-renderer.focused, ' +
                    'ytlr-chip-cloud-chip-renderer.focused, ytlr-keyboard-key.focused, ' +
                    'ytlr-toggle-button-renderer.focused, ytlr-pivot-tab-renderer.focused { ' +
                    '  outline: 4px solid #00E5FF !important; ' +
                    '  outline-offset: 2px !important; ' +
                    '  box-shadow: none !important; ' +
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
                    '.ad-showing .ytp-ad-overlay-container, .ytp-ad-module, ytlr-ad-slot-renderer { display: none !important; }';
                document.head.appendChild(s);
            }
            injectGlowCss();

            // 4. Fast Fallback Ad-Skipper
            var wasAd = false;
            setInterval(function() {
                injectGlowCss();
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
}
