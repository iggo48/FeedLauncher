package com.feedlauncher.app.ui.screens

import com.feedlauncher.app.ui.theme.safeTopPadding
import com.feedlauncher.app.R
import androidx.compose.ui.res.stringResource
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.feedlauncher.app.ui.theme.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.feedlauncher.app.data.AppThemeMode
import com.feedlauncher.app.data.FeedSubscription
import com.feedlauncher.app.data.PodcastChannel
import com.feedlauncher.app.data.PodcastEpisode
import com.feedlauncher.app.data.PodcastPlaybackState
import com.feedlauncher.app.data.PodcastSearchResult
import com.feedlauncher.app.data.PodcastSourceType
import com.feedlauncher.app.service.PlaybackControllerBridge
import com.feedlauncher.app.ui.YouTubePlaybackSnapshot
import com.feedlauncher.app.service.PlaybackForegroundService
import com.feedlauncher.app.ui.theme.LocalThemeMode

// Android-only: WebView-based YouTube / video players and YouTube sign-in.
// The desktop build supplies its own implementations of these declarations.

/** Google sign-in (for YouTube history) is available via the in-app WebView on Android. */
internal const val YouTubeAccountSupported = true

internal class YtPlayerJsBridge(
    private val onEmbedError: (Int) -> Unit,
    private val onStateChanged: (Int) -> Unit,
    private val onTimeUpdate: (Int) -> Unit = {},
    private val onDurationUpdate: (Int) -> Unit = {}
) {
    @JavascriptInterface
    fun onError(code: Int) {
        onEmbedError(code)
    }

    @JavascriptInterface
    fun onPlayState(state: Int) {
        onStateChanged(state)
    }

    @JavascriptInterface
    fun onDuration(seconds: Int) {
        if (seconds > 0) {
            onDurationUpdate(seconds)
        }
    }

    @JavascriptInterface
    fun onTime(seconds: Int) {
        if (seconds >= 0) {
            onTimeUpdate(seconds)
        }
    }
}

/**
 * Custom WebView that keeps media playback running when the app moves to the background
 * or the screen is locked by overriding Chromium's window visibility / focus signals.
 */
class BackgroundPlayWebView(context: android.content.Context) : WebView(context) {
    var allowBackgroundPlayback: Boolean = true

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (allowBackgroundPlayback && visibility != View.VISIBLE) {
            super.onWindowVisibilityChanged(View.VISIBLE)
            return
        }
        super.onWindowVisibilityChanged(visibility)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        if (allowBackgroundPlayback && !hasWindowFocus) {
            super.onWindowFocusChanged(true)
            return
        }
        super.onWindowFocusChanged(hasWindowFocus)
    }
}

internal val BACKGROUND_VISIBILITY_BYPASS_JS = """
    (function() {
        if (window.__fbBgPatched) return;
        window.__fbBgPatched = true;
        try {
            Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
            Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
            Object.defineProperty(document, 'webkitHidden', { get: function() { return false; }, configurable: true });
            Object.defineProperty(document, 'webkitVisibilityState', { get: function() { return 'visible'; }, configurable: true });
        } catch (_) {}
        var blockEvent = function(e) {
            try {
                e.stopImmediatePropagation();
                e.stopPropagation();
            } catch (_) {}
        };
        ['visibilitychange', 'webkitvisibilitychange', 'pagehide', 'freeze', 'blur'].forEach(function(evt) {
            window.addEventListener(evt, blockEvent, true);
            document.addEventListener(evt, blockEvent, true);
        });
    })();
""".trimIndent()

internal fun buildMobileYtBridgeAndCleanupJs(initialStartSeconds: Int): String = """
    (function() {
        try {
            var style = document.getElementById('fb-yt-clean') || document.createElement('style');
            style.id = 'fb-yt-clean';
            style.innerHTML = 'ytm-app-banner, .open-app-button, ytm-pivot-bar-renderer, .mobile-topbar-header-endpoint { display: none !important; }';
            document.head.appendChild(style);
        } catch (_) {}

        window.__fbDesiredStart = $initialStartSeconds;
        window.fbTogglePlay = function() {
            var v = document.querySelector('video');
            if (!v) return;
            if (v.paused) v.play();
            else v.pause();
        };
        window.fbSeekBy = function(sec) {
            var v = document.querySelector('video');
            if (!v) return;
            var next = Math.max(0, (v.currentTime || 0) + sec);
            if (!isNaN(v.duration) && v.duration > 0) next = Math.min(v.duration, next);
            v.currentTime = next;
        };
        window.fbSeekTo = function(sec) {
            var v = document.querySelector('video');
            if (!v) return;
            var next = Math.max(0, sec);
            if (!isNaN(v.duration) && v.duration > 0) next = Math.min(v.duration, next);
            v.currentTime = next;
        };
        window.fbSetRate = function(rate) {
            var v = document.querySelector('video');
            if (!v) return;
            v.playbackRate = rate;
        };
        window.fbGetTime = function() {
            var v = document.querySelector('video');
            if (!v || isNaN(v.currentTime)) return 0;
            return Math.floor(v.currentTime || 0);
        };

        var applyStartSeek = function(v) {
            if (!v || window.__fbStartApplied || window.__fbDesiredStart <= 2) return;
            try {
                if (!isNaN(v.duration) && v.duration > 0 && v.currentTime < window.__fbDesiredStart - 2) {
                    v.currentTime = Math.min(window.__fbDesiredStart, Math.max(0, v.duration - 2));
                    window.__fbStartApplied = true;
                } else if (v.currentTime >= window.__fbDesiredStart - 2) {
                    window.__fbStartApplied = true;
                }
            } catch (_) {}
        };

        var attachVideoListeners = function() {
            var v = document.querySelector('video');
            if (!v) return;
            applyStartSeek(v);
            if (v.__fbHooked) return;
            v.__fbHooked = true;
            v.addEventListener('loadedmetadata', function() { applyStartSeek(v); });
            v.addEventListener('canplay', function() { applyStartSeek(v); });
            v.addEventListener('play', function() {
                applyStartSeek(v);
                if (window.AndroidBridge) window.AndroidBridge.onPlayState(1);
            });
            v.addEventListener('pause', function() {
                if (window.AndroidBridge) {
                    window.AndroidBridge.onPlayState(2);
                    if (!isNaN(v.currentTime) && v.currentTime > 0) {
                        window.AndroidBridge.onTime(Math.floor(v.currentTime));
                    }
                }
            });
            v.addEventListener('ended', function() {
                if (window.AndroidBridge) window.AndroidBridge.onPlayState(0);
            });
            v.addEventListener('timeupdate', function() {
                if (window.AndroidBridge && !isNaN(v.duration) && v.duration > 0 && window.__fbLastDur !== Math.floor(v.duration)) {
                    window.__fbLastDur = Math.floor(v.duration);
                    window.AndroidBridge.onDuration(window.__fbLastDur);
                }
                if (window.AndroidBridge && !isNaN(v.currentTime) && v.currentTime > 0) {
                    var sec = Math.floor(v.currentTime);
                    if (sec !== window.__fbLastReportedSec) {
                        window.__fbLastReportedSec = sec;
                        window.AndroidBridge.onTime(sec);
                    }
                }
            });
            if (!v.paused && window.AndroidBridge) {
                window.AndroidBridge.onPlayState(1);
            }
        };
        attachVideoListeners();
        if (!window.__fbVideoObserver) {
            window.__fbVideoObserver = setInterval(attachVideoListeners, 1000);
        }
    })();
""".trimIndent()

internal fun buildCleanMobileUserAgent(context: android.content.Context): String {
    return try {
        val defaultUa = WebSettings.getDefaultUserAgent(context)
        defaultUa
            .replace("; wv)", ")")
            .replace("; wv;", ";")
            .replace("Version/4.0 ", "")
    } catch (_: Exception) {
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
    }
}

internal fun seedYouTubeConsentCookies(webView: WebView) {
    try {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(webView, true)
        val cookies = listOf(
            "SOCS=CAESEwgDEgk2ODE3MTM5MjQaAmVuIAEaBgiA_LyaBg; domain=.youtube.com; path=/; Secure",
            "CONSENT=YES+cb.20230531-07-p0.en+FX+999; domain=.youtube.com; path=/; Secure",
            "PREF=f6=40000000&hl=pl; domain=.youtube.com; path=/; Secure"
        )
        for (c in cookies) {
            cm.setCookie("https://www.youtube.com", c)
            cm.setCookie("https://m.youtube.com", c)
            cm.setCookie("https://www.youtube-nocookie.com", c)
        }
        cm.flush()
    } catch (_: Exception) {}
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppYouTubePlayerBox(
    videoId: String,
    useMobileFallback: Boolean,
    startSeconds: Int = 0,
    onTimeUpdate: (Int) -> Unit = {},
    onDurationUpdate: (Int) -> Unit = {},
    onEmbedRestrictedError: (Int) -> Unit,
    onPlayStateChanged: (Boolean) -> Unit,
    onWebViewReady: (WebView) -> Unit,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appOrigin = "https://com.feedlauncher.app"
    val encodedOrigin = "https%3A%2F%2Fcom.feedlauncher.app"
    val safeStart = startSeconds.coerceAtLeast(0)

    val embedHtml = remember(videoId, useMobileFallback, safeStart) {
        val startParam = if (safeStart > 0) "&start=$safeStart" else ""
        """
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <meta name="referrer" content="strict-origin-when-cross-origin">
            <style>
                html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
                #ytframe { width: 100%; height: 100%; border: 0; display: block; }
            </style>
            <script>
                $BACKGROUND_VISIBILITY_BYPASS_JS
            </script>
        </head>
        <body>
            <iframe
                id="ytframe"
                src="https://www.youtube.com/embed/$videoId?enablejsapi=1&playsinline=1&rel=0&modestbranding=1&fs=1&origin=$encodedOrigin&widget_referrer=$encodedOrigin$startParam"
                referrerpolicy="strict-origin-when-cross-origin"
                allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen"
                allowfullscreen>
            </iframe>
            <script src="https://www.youtube.com/iframe_api"></script>
            <script>
                var ytPlayer = null;
                var __fbLastSec = -1;
                var __fbLastDur = -1;
                var __fbTimer = null;
                function __fbReportTime() {
                    try {
                        if (ytPlayer && ytPlayer.getDuration && window.AndroidBridge) {
                            var d = Math.floor(ytPlayer.getDuration() || 0);
                            if (d > 0 && d !== __fbLastDur) {
                                __fbLastDur = d;
                                window.AndroidBridge.onDuration(d);
                            }
                        }
                        if (ytPlayer && ytPlayer.getCurrentTime && window.AndroidBridge) {
                            var t = Math.floor(ytPlayer.getCurrentTime() || 0);
                            if (t > 0 && t !== __fbLastSec) {
                                __fbLastSec = t;
                                window.AndroidBridge.onTime(t);
                            }
                        }
                    } catch (_) {}
                }
                function onYouTubeIframeAPIReady() {
                    try {
                        ytPlayer = new YT.Player('ytframe', {
                            events: {
                                onReady: function(e) {
                                    try {
                                        if ($safeStart > 0 && e.target.seekTo) {
                                            e.target.seekTo($safeStart, true);
                                        }
                                        e.target.playVideo();
                                    } catch (_) {}
                                    if (!__fbTimer) {
                                        __fbTimer = setInterval(__fbReportTime, 1000);
                                    }
                                },
                                onStateChange: function(e) {
                                    __fbReportTime();
                                    if (window.AndroidBridge) {
                                        window.AndroidBridge.onPlayState(e.data);
                                    }
                                },
                                onError: function(e) {
                                    if (window.AndroidBridge) {
                                        window.AndroidBridge.onError(e.data);
                                    }
                                }
                            }
                        });
                    } catch (_) {}
                }
                window.fbTogglePlay = function() {
                    if (!ytPlayer || !ytPlayer.getPlayerState) return;
                    if (ytPlayer.getPlayerState() === 1) ytPlayer.pauseVideo();
                    else ytPlayer.playVideo();
                };
                window.fbSeekBy = function(sec) {
                    if (!ytPlayer || !ytPlayer.getCurrentTime) return;
                    var t = Math.max(0, ytPlayer.getCurrentTime() + sec);
                    ytPlayer.seekTo(t, true);
                    __fbReportTime();
                };
                window.fbSeekTo = function(sec) {
                    if (!ytPlayer || !ytPlayer.seekTo) return;
                    ytPlayer.seekTo(Math.max(0, sec), true);
                    __fbReportTime();
                };
                window.fbSetRate = function(rate) {
                    if (!ytPlayer || !ytPlayer.setPlaybackRate) return;
                    ytPlayer.setPlaybackRate(rate);
                };
                window.fbGetTime = function() {
                    try {
                        if (ytPlayer && ytPlayer.getCurrentTime) {
                            return Math.floor(ytPlayer.getCurrentTime() || 0);
                        }
                    } catch (_) {}
                    return __fbLastSec > 0 ? __fbLastSec : $safeStart;
                };
            </script>
        </body>
        </html>
        """.trimIndent()
    }

    val boxModifier = if (useMobileFallback) {
        modifier
            .fillMaxWidth()
            .background(Color.Black)
    } else {
        modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
    }

    Box(modifier = boxModifier) {
        key(videoId, useMobileFallback) {
            AndroidView(
                factory = { ctx ->
                    val startAtMount = safeStart
                    val mobileBridgeJs = buildMobileYtBridgeAndCleanupJs(startAtMount)
                    BackgroundPlayWebView(ctx).apply {
                        allowBackgroundPlayback = true
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.BLACK)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.setSupportMultipleWindows(false)
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.userAgentString = buildCleanMobileUserAgent(ctx)

                        seedYouTubeConsentCookies(this)

                        addJavascriptInterface(
                            YtPlayerJsBridge(
                                onEmbedError = { code ->
                                    if (code == 101 || code == 150 || code == 152 || code == 153 || code == 5) {
                                        post { onEmbedRestrictedError(code) }
                                    }
                                },
                                onStateChanged = { st ->
                                    post { onPlayStateChanged(st == 1) }
                                },
                                onTimeUpdate = { sec ->
                                    post { onTimeUpdate(sec) }
                                },
                                onDurationUpdate = { sec ->
                                    post { onDurationUpdate(sec) }
                                }
                            ),
                            "AndroidBridge"
                        )

                        webChromeClient = object : WebChromeClient() {
                            override fun getDefaultVideoPoster(): Bitmap {
                                return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                            }

                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                if (view != null && callback != null) {
                                    onEnterFullscreen(view, callback)
                                }
                            }

                            override fun onHideCustomView() {
                                onExitFullscreen()
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val target = request?.url?.toString().orEmpty()
                                val lower = target.lowercase()
                                if (target.isBlank()) return true
                                if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
                                    return true
                                }
                                if (useMobileFallback) {
                                    val allowed = lower.contains("youtube.com") ||
                                        lower.contains("youtu.be") ||
                                        lower.contains("google.com") ||
                                        lower.contains("gstatic.com") ||
                                        lower.contains("googlevideo.com") ||
                                        lower.contains("ytimg.com")
                                    return !allowed
                                }
                                if (lower.contains("youtube.com/embed/") || lower.contains("youtube-nocookie.com/embed/")) {
                                    return false
                                }
                                return true
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                view?.evaluateJavascript(BACKGROUND_VISIBILITY_BYPASS_JS, null)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                view?.evaluateJavascript(BACKGROUND_VISIBILITY_BYPASS_JS, null)
                                if (useMobileFallback && view != null) {
                                    view.evaluateJavascript(mobileBridgeJs, null)
                                }
                            }
                        }

                        if (useMobileFallback) {
                            val mobileUrl = if (startAtMount > 0) {
                                "https://m.youtube.com/watch?v=$videoId&t=${startAtMount}s"
                            } else {
                                "https://m.youtube.com/watch?v=$videoId"
                            }
                            loadUrl(mobileUrl)
                        } else {
                            loadDataWithBaseURL(
                                "$appOrigin/",
                                embedHtml,
                                "text/html",
                                "utf-8",
                                null
                            )
                        }

                        onWebViewReady(this)
                    }
                },
                onRelease = { wv ->
                    try {
                        wv.allowBackgroundPlayback = false
                        wv.onPause()
                        wv.stopLoading()
                        wv.loadUrl("about:blank")
                        wv.removeAllViews()
                        wv.destroy()
                    } catch (_: Exception) {}
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun InAppHtml5VideoPlayerBox(
    videoUrl: String,
    posterUrl: String?,
    onPlayStateChanged: (Boolean) -> Unit,
    onWebViewReady: (WebView) -> Unit,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safePosterAttr = if (!posterUrl.isNullOrBlank()) "poster=\"$posterUrl\"" else ""
    val html = remember(videoUrl, posterUrl) {
        """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0">
            <style>
                html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; display: flex; align-items: center; justify-content: center; }
                video { width: 100%; height: 100%; background: #000; }
            </style>
            <script>
                $BACKGROUND_VISIBILITY_BYPASS_JS
            </script>
        </head>
        <body>
            <video id="fbvid" src="$videoUrl" $safePosterAttr controls autoplay playsinline controlsList="nodownload"></video>
            <script>
                var v = document.getElementById('fbvid');
                if (v) {
                    v.addEventListener('play', function() { if (window.AndroidBridge) window.AndroidBridge.onPlayState(1); });
                    v.addEventListener('pause', function() { if (window.AndroidBridge) window.AndroidBridge.onPlayState(2); });
                    v.addEventListener('ended', function() { if (window.AndroidBridge) window.AndroidBridge.onPlayState(0); });
                }
                window.fbTogglePlay = function() {
                    if (!v) return;
                    if (v.paused) v.play(); else v.pause();
                };
                window.fbSeekBy = function(sec) {
                    if (!v) return;
                    v.currentTime = Math.max(0, (v.currentTime || 0) + sec);
                };
            </script>
        </body>
        </html>
        """.trimIndent()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
    ) {
        key(videoUrl) {
            AndroidView(
                factory = { ctx ->
                    BackgroundPlayWebView(ctx).apply {
                        allowBackgroundPlayback = true
                        setBackgroundColor(android.graphics.Color.BLACK)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        addJavascriptInterface(
                            YtPlayerJsBridge(
                                onEmbedError = {},
                                onStateChanged = { st -> post { onPlayStateChanged(st == 1) } }
                            ),
                            "AndroidBridge"
                        )
                        webChromeClient = object : WebChromeClient() {
                            override fun getDefaultVideoPoster(): Bitmap {
                                return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                            }

                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                if (view != null && callback != null) {
                                    onEnterFullscreen(view, callback)
                                }
                            }

                            override fun onHideCustomView() {
                                onExitFullscreen()
                            }
                        }
                        webViewClient = WebViewClient()
                        loadDataWithBaseURL(videoUrl, html, "text/html", "utf-8", null)
                        onWebViewReady(this)
                    }
                },
                onRelease = { wv ->
                    try {
                        wv.allowBackgroundPlayback = false
                        wv.onPause()
                        wv.stopLoading()
                        wv.loadUrl("about:blank")
                        wv.removeAllViews()
                        wv.destroy()
                    } catch (_: Exception) {}
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun YouTubeEpisodePlayerScreen(
    episode: PodcastEpisode,
    startSeconds: Int = 0,
    onProgress: (positionMs: Long, durationMs: Long) -> Unit = { _, _ -> },
    visible: Boolean = true,
    onPlaybackSnapshot: (isPlaying: Boolean, positionSec: Int, durationSec: Int) -> Unit = { _, _, _ -> },
    onStop: () -> Unit = {},
    isPlayed: Boolean,
    onBack: () -> Unit,
    onTogglePlayed: () -> Unit,
    onShare: () -> Unit
) {
    val context = LocalContext.current
    val videoId = episode.videoId
    val isYouTube = !videoId.isNullOrBlank()
    val artworkUrl = remember(episode.id, episode.imageUrl, videoId) {
        episode.imageUrl?.takeIf { it.isNotBlank() }
            ?: videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
    }

    var useMobileFallback by remember(episode.id) { mutableStateOf(false) }
    var isVideoPlaying by remember(episode.id) { mutableStateOf(true) }
    var videoSpeed by remember(episode.id) { mutableFloatStateOf(1.0f) }
    var activeWebView by remember(episode.id) { mutableStateOf<WebView?>(null) }
    var embedFallbackNotice by remember(episode.id) { mutableStateOf<String?>(null) }
    var resumeSeconds by remember(episode.id) { mutableIntStateOf(startSeconds) }
    var lastReportedSeconds by remember(episode.id) { mutableIntStateOf(startSeconds) }
    var durationSeconds by remember(episode.id) { mutableIntStateOf(0) }
    var lastSavedSeconds by remember(episode.id) { mutableIntStateOf(startSeconds) }

    val currentOnProgress by rememberUpdatedState(onProgress)
    val saveProgressNow: () -> Unit = {
        lastSavedSeconds = lastReportedSeconds
        currentOnProgress(lastReportedSeconds * 1000L, durationSeconds * 1000L)
    }
    // Same bookkeeping the audio player does: persist position regularly so the card can resume it.
    val handleTimeUpdate: (Int) -> Unit = { sec ->
        lastReportedSeconds = sec
        if (kotlin.math.abs(sec - lastSavedSeconds) >= 5) saveProgressNow()
    }
    LaunchedEffect(isVideoPlaying) {
        if (!isVideoPlaying && lastReportedSeconds > 0) saveProgressNow()
    }

    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val switchPlayerModePreservingTime: (Boolean, String?) -> Unit = { targetMobile, notice ->
        val wv = activeWebView
        if (wv != null) {
            try {
                wv.evaluateJavascript("window.fbGetTime ? window.fbGetTime() : 0;") { raw ->
                    val parsed = raw?.trim()?.trim('"')?.toDoubleOrNull()?.toInt() ?: 0
                    val chosen = maxOf(parsed, lastReportedSeconds)
                    resumeSeconds = chosen
                    embedFallbackNotice = notice
                    useMobileFallback = targetMobile
                }
            } catch (_: Exception) {
                resumeSeconds = lastReportedSeconds
                embedFallbackNotice = notice
                useMobileFallback = targetMobile
            }
        } else {
            resumeSeconds = lastReportedSeconds
            embedFallbackNotice = notice
            useMobileFallback = targetMobile
        }
    }

    // Keep Foreground Service (mediaPlayback + WakeLock + thumbnail + lock screen controls) alive
    LaunchedEffect(episode.id, isVideoPlaying, activeWebView, artworkUrl) {
        PlaybackControllerBridge.register(
            ownerTag = "video_player_${episode.id}",
            onPlayPause = {
                activeWebView?.evaluateJavascript("if(window.fbTogglePlay) window.fbTogglePlay();", null)
            },
            onRewind10 = {
                activeWebView?.evaluateJavascript("if(window.fbSeekBy) window.fbSeekBy(-10);", null)
            },
            onForward30 = {
                activeWebView?.evaluateJavascript("if(window.fbSeekBy) window.fbSeekBy(30);", null)
            },
            onStop = {
                onStop()
            }
        )
        PlaybackForegroundService.startOrUpdate(
            context = context,
            title = episode.title,
            subtitle = episode.channelTitle.ifBlank { "YouTube" },
            isPlaying = isVideoPlaying,
            artworkUrl = artworkUrl
        )
    }

    DisposableEffect(episode.id) {
        onDispose {
            if (lastReportedSeconds > 0) saveProgressNow()
            val tag = "video_player_${episode.id}"
            val wasOwner = PlaybackControllerBridge.activeOwnerTag == tag
            PlaybackControllerBridge.clearIfOwner(tag)
            if (wasOwner) {
                PlaybackForegroundService.stop(context)
            }
        }
    }

    val exitFullscreen: () -> Unit = {
        try {
            fullscreenCallback?.onCustomViewHidden()
        } catch (_: Exception) {}
        fullscreenView = null
        fullscreenCallback = null
    }

    BackHandler(enabled = visible && fullscreenView != null) {
        exitFullscreen()
    }

    // Let the now-playing widget mirror this player's state.
    LaunchedEffect(isVideoPlaying, lastReportedSeconds, durationSeconds) {
        onPlaybackSnapshot(isVideoPlaying, lastReportedSeconds, durationSeconds)
    }
    LaunchedEffect(visible) {
        if (!visible) exitFullscreen()
    }

    // When minimized the player stays composed (so the video keeps playing) but is moved off-screen.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (visible) Modifier else Modifier.offset(x = 5000.dp))
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                PlayerTopBar(
                    channelTitle = episode.channelTitle,
                    isPlayed = isPlayed,
                    playedContentDescription = stringResource(R.string.podcasts_watched_cd),
                    onBack = onBack,
                    onTogglePlayed = onTogglePlayed,
                    onShare = onShare
                )
            }
        ) { innerPadding ->
            if (isYouTube && videoId != null && useMobileFallback) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.podcasts_player_mode_label),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { switchPlayerModePreservingTime(false, null) },
                                    label = { Text(stringResource(R.string.podcasts_mode_light), fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = true,
                                    onClick = {},
                                    label = { Text(stringResource(R.string.podcasts_mode_full_yt), fontSize = 11.sp) }
                                )
                            }
                            if (!embedFallbackNotice.isNullOrBlank()) {
                                Text(
                                    text = embedFallbackNotice.orEmpty(),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    InAppYouTubePlayerBox(
                        videoId = videoId,
                        useMobileFallback = true,
                        startSeconds = resumeSeconds,
                        onTimeUpdate = handleTimeUpdate,
                        onDurationUpdate = { durationSeconds = it },
                        onEmbedRestrictedError = {},
                        onPlayStateChanged = { playing -> isVideoPlaying = playing },
                        onWebViewReady = { wv -> activeWebView = wv },
                        onEnterFullscreen = { view, cb ->
                            fullscreenView = view
                            fullscreenCallback = cb
                        },
                        onExitFullscreen = exitFullscreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                ) {
                    if (isYouTube && videoId != null) {
                        InAppYouTubePlayerBox(
                            videoId = videoId,
                            useMobileFallback = false,
                            startSeconds = resumeSeconds,
                            onTimeUpdate = handleTimeUpdate,
                            onDurationUpdate = { durationSeconds = it },
                            onEmbedRestrictedError = { code ->
                                switchPlayerModePreservingTime(
                                    true,
                                    context.getString(R.string.podcasts_yt_fallback_notice, code)
                                )
                            },
                            onPlayStateChanged = { playing -> isVideoPlaying = playing },
                            onWebViewReady = { wv -> activeWebView = wv },
                            onEnterFullscreen = { view, cb ->
                                fullscreenView = view
                                fullscreenCallback = cb
                            },
                            onExitFullscreen = exitFullscreen
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PlayerTitleBlock(episode = episode, centered = true)

                            Spacer(modifier = Modifier.height(18.dp))

                            PlayerTransportControls(
                                resetKey = episode.id,
                                positionMs = lastReportedSeconds * 1000L,
                                durationMs = durationSeconds * 1000L,
                                isPlaying = isVideoPlaying,
                                isBuffering = false,
                                playbackSpeed = videoSpeed,
                                onTogglePlayPause = {
                                    activeWebView?.evaluateJavascript("window.fbTogglePlay();", null)
                                },
                                onSeekTo = { ms ->
                                    val sec = (ms / 1000L).toInt()
                                    lastReportedSeconds = sec
                                    activeWebView?.evaluateJavascript("window.fbSeekTo($sec);", null)
                                    saveProgressNow()
                                },
                                onSeekBy = { deltaMs ->
                                    val deltaSec = (deltaMs / 1000L).toInt()
                                    lastReportedSeconds = (lastReportedSeconds + deltaSec).coerceAtLeast(0)
                                    activeWebView?.evaluateJavascript("window.fbSeekBy($deltaSec);", null)
                                },
                                onCycleSpeed = {
                                    val rates = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
                                    val idx = rates.indexOfFirst { kotlin.math.abs(it - videoSpeed) < 0.05f }
                                    val next = rates[(idx + 1) % rates.size]
                                    videoSpeed = next
                                    activeWebView?.evaluateJavascript("window.fbSetRate($next);", null)
                                }
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.podcasts_player_mode_label),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FilterChip(
                                    selected = true,
                                    onClick = {},
                                    label = { Text(stringResource(R.string.podcasts_mode_light), fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { switchPlayerModePreservingTime(true, null) },
                                    label = { Text(stringResource(R.string.podcasts_mode_full_yt), fontSize = 11.sp) }
                                )
                            }

                            PlayerDescription(
                                header = stringResource(R.string.podcasts_episode_desc),
                                text = episode.description
                            )
                        }
                    } else if (!episode.videoUrl.isNullOrBlank()) {
                        InAppHtml5VideoPlayerBox(
                            videoUrl = episode.videoUrl,
                            posterUrl = episode.imageUrl,
                            onPlayStateChanged = { playing -> isVideoPlaying = playing },
                            onWebViewReady = { wv -> activeWebView = wv },
                            onEnterFullscreen = { view, cb ->
                                fullscreenView = view
                                fullscreenCallback = cb
                            },
                            onExitFullscreen = exitFullscreen
                        )
                    }

                    if (!(isYouTube && videoId != null)) Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = episode.title,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            lineHeight = 24.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "${episode.channelTitle} · ${formatRelativeTimePl(episode.publishedSeconds)}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (episode.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.podcasts_desc_header),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = episode.description,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        val fsView = fullscreenView
        if (fsView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            (fsView.parent as? ViewGroup)?.removeView(fsView)
                            addView(
                                fsView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/** Full-screen Google sign-in inside a WebView; the session cookies are shared with the in-app YouTube players. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun YouTubeSignInDialog(onDismiss: () -> Unit, onSignedIn: () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().safeTopPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.common_close)
                        )
                    }
                    Text(
                        text = stringResource(R.string.podcasts_yt_sign_in_title),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                }
                Text(
                    text = stringResource(R.string.podcasts_yt_sign_in_hint),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.userAgentString = buildCleanMobileUserAgent(ctx)
                            seedYouTubeConsentCookies(this)
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    val host = try { android.net.Uri.parse(url).host.orEmpty() } catch (_: Exception) { "" }
                                    if (host.endsWith("youtube.com") && isYouTubeSignedIn()) {
                                        CookieManager.getInstance().flush()
                                        onSignedIn()
                                    }
                                }
                            }
                            loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F")
                        }
                    },
                    onRelease = { wv ->
                        try {
                            wv.stopLoading()
                            wv.destroy()
                        } catch (_: Exception) {}
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

internal fun isYouTubeSignedIn(): Boolean {
    return try {
        val cookies = CookieManager.getInstance().getCookie("https://www.youtube.com").orEmpty()
        cookies.contains("SAPISID=") || cookies.contains("__Secure-3PSID=")
    } catch (_: Exception) {
        false
    }
}

internal fun signOutOfYouTube() {
    try {
        val cm = CookieManager.getInstance()
        cm.removeAllCookies(null)
        cm.flush()
    } catch (_: Exception) {}
}
