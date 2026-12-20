package com.mt.wish.ui.gacha

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.widget.FrameLayout
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.mt.wish.data.net.CloudGacha

actual fun isCloudGachaSupported(): Boolean = true

@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun PlatformCloudGachaView(
    url: String,
    onUrlDetected: (String) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val currentOnUrlDetected by rememberUpdatedState(onUrlDetected)

    DisposableEffect(activity) {
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose {
            if (activity != null) {
                activity.requestedOrientation =
                    previous ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val mainHandler = Handler(Looper.getMainLooper())
            var lastReported: String? = null
            fun report(rawUrl: String?) {
                val found = rawUrl?.let { CloudGacha.extractLink(it) } ?: return
                mainHandler.post {
                    if (found != lastReported) {
                        lastReported = found
                        currentOnUrlDetected(found)
                    }
                }
            }

            val webView = WebView(ctx)
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
            webView.apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                settings.allowContentAccess = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.userAgentString =
                    "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) " +
                        "Version/4.0 Chrome/120.0 Mobile Safari/537.36"
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        val message = consoleMessage?.message().orEmpty()
                        if (message.startsWith(ANDROID_CAPTURE_PREFIX)) {
                            report(message.removePrefix(ANDROID_CAPTURE_PREFIX))
                            return true
                        }
                        return super.onConsoleMessage(consoleMessage)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        report(url)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        report(url)
                        view?.evaluateJavascript(androidCaptureScript, null)
                    }

                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                        super.doUpdateVisitedHistory(view, url, isReload)
                        report(url)
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        report(request?.url?.toString())
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val target = request?.url?.toString().orEmpty()
                        if (target.startsWith("http://") || target.startsWith("https://")) {
                            return false
                        }
                        if (target.startsWith("weixin://") ||
                            target.startsWith("alipays://") ||
                            target.startsWith("intent://")
                        ) {
                            runCatching {
                                val intent = Intent.parseUri(target, Intent.URI_INTENT_SCHEME)
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                ctx.startActivity(intent)
                            }
                        }
                        return true
                    }
                }
                loadUrl(url)
            }
            RotatedCloudWebViewContainer(ctx, webView)
        },
        update = { container ->
            if (container.webView.url != url) container.webView.loadUrl(url)
        },
        onRelease = { container ->
            runCatching {
                container.webView.stopLoading()
                container.webView.loadUrl("about:blank")
                container.webView.destroy()
            }
        },
    )
}

private const val ANDROID_CAPTURE_PREFIX = "WISH_CLOUD:"

/** Mirrors the iOS hook set so SPA route changes and JS requests expose both Genshin/UGC links. */
private const val androidCaptureScript = """
(function(){
  if (window.__wishCloudInstalled) return;
  window.__wishCloudInstalled = true;
  function report(u){
    try {
      if (typeof u === 'string' && u.indexOf('authkey') >= 0) {
        console.log('WISH_CLOUD:' + u);
      }
    } catch(e) {}
  }
  var xopen = XMLHttpRequest.prototype.open;
  XMLHttpRequest.prototype.open = function(method, url){
    report(String(url));
    return xopen.apply(this, arguments);
  };
  if (window.fetch) {
    var fetchOrigin = window.fetch;
    window.fetch = function(input){
      try {
        report(typeof input === 'string' ? input : (input && input.url) || '');
      } catch(e) {}
      return fetchOrigin.apply(this, arguments);
    };
  }
  if (window.open) {
    var openOrigin = window.open;
    window.open = function(url){
      report(String(url));
      return openOrigin.apply(this, arguments);
    };
  }
  try {
    var setAttr = Element.prototype.setAttribute;
    Element.prototype.setAttribute = function(name, value){
      if (String(name).toLowerCase() === 'src') report(String(value));
      return setAttr.apply(this, arguments);
    };
  } catch(e) {}
  try {
    var srcDesc = Object.getOwnPropertyDescriptor(HTMLIFrameElement.prototype, 'src');
    if (srcDesc && srcDesc.set) {
      Object.defineProperty(HTMLIFrameElement.prototype, 'src', {
        get: function(){ return srcDesc.get.call(this); },
        set: function(value){
          report(String(value));
          return srcDesc.set.call(this, value);
        }
      });
    }
  } catch(e) {}
  try {
    var push = history.pushState;
    history.pushState = function(){
      var result = push.apply(this, arguments);
      report(String(location.href));
      return result;
    };
    var replace = history.replaceState;
    history.replaceState = function(){
      var result = replace.apply(this, arguments);
      report(String(location.href));
      return result;
    };
    window.addEventListener('hashchange', function(){ report(String(location.href)); });
    window.addEventListener('popstate', function(){ report(String(location.href)); });
  } catch(e) {}
})();
"""

/**
 * Keeps the Compose page in portrait while laying the WebView out as a landscape surface rotated
 * 90 degrees, so the cloud site gets full landscape dimensions without turning the app top bar.
 */
private class RotatedCloudWebViewContainer(
    context: Context,
    val webView: WebView,
) : FrameLayout(context) {
    init {
        addView(
            webView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        webView.measure(
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
        )
        setMeasuredDimension(width, height)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val width = right - left
        val height = bottom - top
        webView.layout(0, 0, height, width)
        webView.pivotX = height / 2f
        webView.pivotY = width / 2f
        webView.rotation = 90f
        webView.translationX = (width - height) / 2f
        webView.translationY = (height - width) / 2f
    }
}
