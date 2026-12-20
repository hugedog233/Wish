package com.mt.wish.ui.gacha

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import com.mt.wish.data.net.CloudGacha
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.WebKit.WKNavigation
import platform.WebKit.WKNavigationAction
import platform.WebKit.WKNavigationActionPolicy
import platform.WebKit.WKNavigationDelegateProtocol
import platform.WebKit.WKScriptMessage
import platform.WebKit.WKScriptMessageHandlerProtocol
import platform.WebKit.WKUserContentController
import platform.WebKit.WKUserScript
import platform.WebKit.WKUserScriptInjectionTime
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.darwin.NSObject

actual fun isCloudGachaSupported(): Boolean = true

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun PlatformCloudGachaView(
    url: String,
    onUrlDetected: (String) -> Unit,
    modifier: Modifier,
) {
    val currentOnUrlDetected by rememberUpdatedState(onUrlDetected)
    val bridge = remember {
        CloudCaptureBridge().apply {
            onUrl = { raw ->
                val link = CloudGacha.extractLink(raw)
                if (link != null) currentOnUrlDetected(link)
            }
        }
    }
    val holder = remember {
        val scriptHandler = CloudScriptHandler(bridge)
        val navigationDelegate = CloudNavigationDelegate(bridge)
        val configuration = WKWebViewConfiguration()
        configuration.userContentController.addUserScript(
            WKUserScript(
                source = captureScript,
                injectionTime = WKUserScriptInjectionTime.WKUserScriptInjectionTimeAtDocumentStart,
                forMainFrameOnly = false,
            ),
        )
        configuration.userContentController.addScriptMessageHandler(scriptHandler, "wishCloud")
        val view = WKWebView(
            frame = CGRectMake(0.0, 0.0, 0.0, 0.0),
            configuration = configuration,
        )
        view.navigationDelegate = navigationDelegate
        view.loadRequest(NSURLRequest(uRL = NSURL(string = url)))
        CloudWebHolder(view, scriptHandler, navigationDelegate)
    }
    UIKitView(
        factory = { holder.webView },
        modifier = modifier,
        update = { view ->
            if (view.URL?.absoluteString != url) {
                view.loadRequest(NSURLRequest(uRL = NSURL(string = url)))
            }
        },
        onRelease = { view ->
            view.stopLoading()
            view.navigationDelegate = null
        },
    )
}

private class CloudWebHolder(
    val webView: WKWebView,
    @Suppress("unused") val scriptHandler: CloudScriptHandler,
    @Suppress("unused") val navigationDelegate: CloudNavigationDelegate,
)

private class CloudCaptureBridge {
    var onUrl: (String) -> Unit = {}
    fun handle(raw: String?) {
        if (raw != null) onUrl(raw)
    }
}

private class CloudScriptHandler(
    private val bridge: CloudCaptureBridge,
) : NSObject(), WKScriptMessageHandlerProtocol {
    override fun userContentController(
        userContentController: WKUserContentController,
        didReceiveScriptMessage: WKScriptMessage,
    ) {
        bridge.handle(didReceiveScriptMessage.body as? String)
    }
}

private class CloudNavigationDelegate(
    private val bridge: CloudCaptureBridge,
) : NSObject(), WKNavigationDelegateProtocol {
    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationAction: WKNavigationAction,
        decisionHandler: (WKNavigationActionPolicy) -> Unit,
    ) {
        bridge.handle(decidePolicyForNavigationAction.request.URL?.absoluteString)
        decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyAllow)
    }

    override fun webView(webView: WKWebView, didFinishNavigation: WKNavigation?) {
        bridge.handle(webView.URL?.absoluteString)
    }
}

private const val captureScript = """
(function(){
  function report(u){
    try {
      if (typeof u === 'string' && u.indexOf('authkey') >= 0 &&
          window.webkit && window.webkit.messageHandlers && window.webkit.messageHandlers.wishCloud) {
        window.webkit.messageHandlers.wishCloud.postMessage(u);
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
