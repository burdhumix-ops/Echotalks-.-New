package co.znxdnd.echotalk.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Build
import android.util.Log
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.media.PlayerHostCommand

private const val TAG = "EmbeddedYouTubeAudioHost"
private const val CHROME_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

private const val YOUTUBE_IFRAME_PLAYER_HTML = """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<style>
  html, body, #player { margin: 0; padding: 0; width: 100%; height: 100%; background: #000000; overflow: hidden; }
</style>
</head>
<body>
<div id="player"></div>
<script src="https://www.youtube.com/iframe_api"></script>
<script>
  var player = null;
  var playerReady = false;
  var pendingVideoId = null;
  var pendingStartSec = 0;
  var progressTimer = null;

  function onYouTubeIframeAPIReady() {
    player = new YT.Player('player', {
      height: '100%',
      width: '100%',
      playerVars: {
        'playsinline': 1,
        'controls': 0,
        'disablekb': 1,
        'fs': 0,
        'rel': 0,
        'modestbranding': 1,
        'enablejsapi': 1,
        'origin': 'https://www.youtube.com'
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
          }
          startProgressLoop();
        },
        'onStateChange': function(event) {
          if (window.EchoMusicBridge) { window.EchoMusicBridge.onStateChange(event.data); }
        },
        'onError': function(event) {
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
    if (!player || !playerReady) {
      pendingVideoId = videoId;
      pendingStartSec = startSeconds || 0;
      return;
    }
    player.loadVideoById({ videoId: videoId, startSeconds: startSeconds || 0 });
  };

  window.echoPlay = function() {
    if (player && playerReady) player.playVideo();
  };

  window.echoPause = function() {
    if (player && playerReady) player.pauseVideo();
  };

  window.echoSeekTo = function(seconds) {
    if (player && playerReady) player.seekTo(seconds, true);
  };

  window.echoStop = function() {
    pendingVideoId = null;
    if (player && playerReady) player.stopVideo();
  };
</script>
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
 * Single root-mounted hardware-accelerated 1dp YouTube IFrame Player host.
 * Persists across tab switches and chat transitions so playback and the Floating Mini-Player
 * stay uninterrupted without opening external apps.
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

    LaunchedEffect(playbackManager, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        playbackManager.playerCommands.collect { command ->
            val script = when (command) {
                is PlayerHostCommand.LoadAndPlay -> {
                    val safeId = command.videoId.replace("'", "")
                    "window.echoLoadTrack('$safeId', ${command.startSeconds});"
                }
                PlayerHostCommand.Play -> "window.echoPlay();"
                PlayerHostCommand.Pause -> "window.echoPause();"
                is PlayerHostCommand.SeekTo -> "window.echoSeekTo(${command.seconds});"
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
        }
    }

    AndroidView(
        modifier = Modifier
            .size(1.dp)
            .alpha(0.01f),
        factory = {
            runCatching {
                WebView(context).apply {
                    setBackgroundColor(AndroidColor.TRANSPARENT)
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.apply {
                        javaScriptEnabled = true
                        userAgentString = CHROME_MOBILE_USER_AGENT
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        cacheMode = WebSettings.LOAD_DEFAULT
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            // Keep embedded playback strictly inside our player host; never launch external browser
                            return true
                        }
                    }
                    addJavascriptInterface(YouTubeBridge(playbackManager), "EchoMusicBridge")
                    loadDataWithBaseURL(
                        "https://www.youtube.com",
                        YOUTUBE_IFRAME_PLAYER_HTML,
                        "text/html",
                        "UTF-8",
                        null
                    )
                    webViewRef = this
                }
            }.getOrElse { err ->
                Log.w(TAG, "WebView unavailable on this device: ${err.message}")
                View(context)
            }
        }
    )
}
