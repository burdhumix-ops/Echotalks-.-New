package co.znxdnd.echotalk.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Build
import android.util.Log
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.media.PlaybackEngine
import co.znxdnd.echotalk.media.PlayerHostCommand

private const val TAG = "EmbeddedYouTubeAudioHost"
private const val EMBED_ORIGIN = "https://co.znxdnd.echotalk"
private const val EMBED_BASE_URL = "https://co.znxdnd.echotalk/"
private const val CHROME_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private const val YOUTUBE_IFRAME_PLAYER_HTML = """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<meta name="referrer" content="strict-origin-when-cross-origin">
<style>
  html, body, #player { margin: 0; padding: 0; width: 100%; height: 100%; background: #000000; overflow: hidden; }
</style>
</head>
<body>
<div id="player"></div>
<script>
  var player = null;
  var playerReady = false;
  var pendingVideoId = null;
  var pendingStartSec = 0;
  var shouldBePlaying = false;
  var progressTimer = null;

  function onIframeApiScriptError() {
    if (window.EchoMusicBridge) { window.EchoMusicBridge.onError(-1); }
  }

  function onYouTubeIframeAPIReady() {
    player = new YT.Player('player', {
      height: '100%',
      width: '100%',
      playerVars: {
        'autoplay': 1,
        'playsinline': 1,
        'controls': 0,
        'disablekb': 1,
        'fs': 0,
        'rel': 0,
        'enablejsapi': 1,
        'origin': '$EMBED_ORIGIN',
        'widget_referrer': '$EMBED_BASE_URL'
      },
      events: {
        'onReady': function() {
          playerReady = true;
          if (window.EchoMusicBridge) { window.EchoMusicBridge.onReady(); }
          if (pendingVideoId) {
            var vid = pendingVideoId;
            var start = pendingStartSec || 0;
            pendingVideoId = null;
            player.loadVideoById({ videoId: vid, startSeconds: start });
            if (shouldBePlaying && typeof player.playVideo === 'function') {
              player.playVideo();
            }
          }
          startProgressLoop();
        },
        'onStateChange': function(event) {
          if (event.data === 5 && shouldBePlaying && player && typeof player.playVideo === 'function') {
            player.playVideo();
          }
          if (window.EchoMusicBridge) { window.EchoMusicBridge.onStateChange(event.data); }
        },
        'onError': function(event) {
          shouldBePlaying = false;
          if (window.EchoMusicBridge) { window.EchoMusicBridge.onError(event.data); }
        }
      }
    });
  }

  function startProgressLoop() {
    if (progressTimer) clearInterval(progressTimer);
    progressTimer = setInterval(function() {
      if (player && playerReady && typeof player.getCurrentTime === 'function') {
        try {
          var state = player.getPlayerState();
          if (state === 1) {
            var cur = player.getCurrentTime() || 0;
            var dur = player.getDuration() || 0;
            if (window.EchoMusicBridge) {
              window.EchoMusicBridge.onTimeUpdate(cur, dur);
            }
          }
        } catch (e) {}
      }
    }, 500);
  }

  window.echoLoadTrack = function(videoId, startSeconds) {
    shouldBePlaying = true;
    if (!player || !playerReady) {
      pendingVideoId = videoId;
      pendingStartSec = startSeconds || 0;
      return;
    }
    try {
      player.unMute();
      player.setVolume(100);
    } catch (e) {}
    player.loadVideoById({ videoId: videoId, startSeconds: startSeconds || 0 });
    player.playVideo();
  };

  window.echoPlay = function() {
    shouldBePlaying = true;
    if (player && playerReady) {
      try { player.unMute(); } catch (e) {}
      player.playVideo();
    }
  };

  window.echoPause = function() {
    shouldBePlaying = false;
    if (player && playerReady) player.pauseVideo();
  };

  window.echoSeekTo = function(seconds) {
    if (player && playerReady) player.seekTo(seconds, true);
  };

  window.echoStop = function() {
    shouldBePlaying = false;
    pendingVideoId = null;
    if (player && playerReady) player.stopVideo();
  };
</script>
<script src="https://www.youtube.com/iframe_api" onerror="onIframeApiScriptError()"></script>
</body>
</html>
"""

private class YouTubeBridge(private val manager: MusicPlaybackManager) {
    @JavascriptInterface
    fun onReady() {
        manager.onHostPlayerReady()
    }

    @JavascriptInterface
    fun onStateChange(state: Int) {
        manager.onHostStateChanged(state)
    }

    @JavascriptInterface
    fun onTimeUpdate(currentSeconds: Float, durationSeconds: Float) {
        manager.onHostTimeUpdate(currentSeconds, durationSeconds)
    }

    @JavascriptInterface
    fun onError(errorCode: Int) {
        manager.onHostError(errorCode)
    }
}

/**
 * Single root-mounted hardware-accelerated YouTube IFrame Player host (used automatically
 * as a failover/companion to Media3 direct stream playback).
 * Uses a valid package HTTPS origin, strict-origin referrer policy, post-page-load command
 * gating, and an uncollapsed 240x136dp viewport inside a 1dp clipped invisible box so Android
 * WebView media decoding and YouTube embed verification succeed reliably.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmbeddedYouTubeAudioHost(
    playbackManager: MusicPlaybackManager = remember { MusicPlaybackManager.getInstance() }
) {
    val isInspection = LocalInspectionMode.current
    val isRobolectric = remember { Build.FINGERPRINT.equals("robolectric", ignoreCase = true) }
    if (isInspection || isRobolectric) {
        Box(modifier = Modifier.size(0.dp))
        return
    }

    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageScriptsLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(playbackManager, webViewRef, pageScriptsLoaded) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageScriptsLoaded) return@LaunchedEffect
        playbackManager.playerCommands.collect { command ->
            val nativeActive = playbackManager.playbackState.value.activeEngine == PlaybackEngine.NATIVE_STREAM
            val script = when (command) {
                is PlayerHostCommand.LoadAndPlay -> {
                    if (nativeActive) {
                        "window.echoStop();"
                    } else {
                        val safeId = command.videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
                        "window.echoLoadTrack('$safeId', ${command.startSeconds});"
                    }
                }
                PlayerHostCommand.Play -> {
                    if (nativeActive) "window.echoStop();" else "window.echoPlay();"
                }
                PlayerHostCommand.Pause -> "window.echoPause();"
                is PlayerHostCommand.SeekTo -> {
                    if (nativeActive) return@collect else "window.echoSeekTo(${command.seconds});"
                }
                PlayerHostCommand.Stop -> "window.echoStop();"
            }
            wv.post {
                runCatching { wv.evaluateJavascript(script, null) }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.apply {
                    stopLoading()
                    onPause()
                    destroy()
                }
            }
            webViewRef = null
            pageScriptsLoaded = false
        }
    }

    Box(
        modifier = Modifier
            .size(1.dp)
            .clipToBounds()
            .alpha(0.01f)
    ) {
        AndroidView(
            modifier = Modifier.requiredSize(240.dp, 136.dp),
            factory = {
                runCatching {
                    WebView(context).apply {
                        setBackgroundColor(AndroidColor.TRANSPARENT)
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        isFocusable = false
                        isFocusableInTouchMode = false
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.apply {
                            javaScriptEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            userAgentString = CHROME_MOBILE_USER_AGENT
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            cacheMode = WebSettings.LOAD_DEFAULT
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                safeBrowsingEnabled = true
                            }
                        }
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                pageScriptsLoaded = true
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    playbackManager.onHostError(-1)
                                }
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                // Block external browser navigation on main frame and block unsafe schemes in subframes
                                if (request?.isForMainFrame == true) return true
                                val scheme = request?.url?.scheme?.lowercase()
                                return scheme != "https" && scheme != "about"
                            }
                        }
                        addJavascriptInterface(YouTubeBridge(playbackManager), "EchoMusicBridge")
                        loadDataWithBaseURL(
                            EMBED_BASE_URL,
                            YOUTUBE_IFRAME_PLAYER_HTML,
                            "text/html",
                            "UTF-8",
                            null
                        )
                        webViewRef = this
                    }
                }.getOrElse { err ->
                    Log.w(TAG, "WebView unavailable on this device: ${err.message}")
                    playbackManager.onHostUnavailable()
                    View(context)
                }
            }
        )
    }
}
