package com.meth.music.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.meth.music.R
import com.meth.music.data.sources.MonochromeSession
import com.meth.music.ui.theme.MethTheme
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean

/**
 * METH: the one thing Monochrome needs a browser for. Its public site solves
 * the challenge and stores a short playback session; this page reads that
 * session back and closes. Nothing is injected into the site and the listener
 * sees exactly what monochrome.st shows them.
 */
class MonochromeSessionActivity : ComponentActivity() {

    private var webView: WebView? = null
    private val saved = AtomicBoolean(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MethTheme(darkTheme = isSystemInDarkTheme()) {
                Browser()
            }
        }
    }

    private fun finishWith(token: String, expires: String) {
        if (!MonochromeSession.save(token, expires)) return
        if (!saved.compareAndSet(false, true)) return
        setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_CONNECTED, true))
        finish()
    }

    override fun onDestroy() {
        webView?.let { view ->
            runCatching {
                view.stopLoading()
                view.removeJavascriptInterface(BRIDGE)
                view.loadUrl("about:blank")
                view.destroy()
            }
        }
        webView = null
        super.onDestroy()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @SuppressLint("SetJavaScriptEnabled")
    @Composable
    private fun Browser() {
        BackHandler {
            val view = webView
            if (view != null && view.canGoBack()) view.goBack() else finish()
        }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.meth_mono_session_title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        TextButton(onClick = { finish() }) { Text(stringResource(R.string.cancel)) }
                    },
                )
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                Text(
                    stringResource(R.string.meth_mono_session_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            webView = this
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                cacheMode = WebSettings.LOAD_DEFAULT
                                userAgentString = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                            }
                            addJavascriptInterface(
                                object {
                                    @JavascriptInterface
                                    fun onSession(token: String, expires: String) = runOnUiThread { finishWith(token, expires) }
                                },
                                BRIDGE,
                            )
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    view?.evaluateJavascript(SCRIPT, null)
                                }
                            }
                            loadUrl("https://monochrome.st/")
                        }
                    },
                )
            }
        }
        LaunchedEffect(Unit) {
            while (!saved.get()) {
                delay(1_000)
                webView?.evaluateJavascript(SCRIPT, null)
            }
        }
    }

    private companion object {
        const val EXTRA_CONNECTED = "connected"
        const val BRIDGE = "MethMonoSession"

        /** Finds the playback session in localStorage, or in the site's own /session answer. */
        val SCRIPT = """
            (function() {
              try {
                var re = /([0-9]{10}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,})/;
                function emit(raw) {
                  if (!raw) return false;
                  var m = String(raw).match(re);
                  if (!m) return false;
                  var exp = 0;
                  try { var p = JSON.parse(String(raw)); if (p && p.expires) exp = Number(p.expires) || 0; } catch (_) {}
                  if (window.MethMonoSession) window.MethMonoSession.onSession(m[1], String(exp));
                  return true;
                }
                function scan() {
                  try {
                    if (emit(window.localStorage.getItem('playback-session'))) return;
                    for (var i = 0; i < window.localStorage.length; i++) {
                      var k = window.localStorage.key(i);
                      if (k && emit(window.localStorage.getItem(k))) return;
                    }
                  } catch (_) {}
                }
                if (!window.__methMonoHooked) {
                  window.__methMonoHooked = true;
                  try {
                    var set = Storage.prototype.setItem;
                    Storage.prototype.setItem = function(k, v) { set.apply(this, arguments); emit(v); };
                  } catch (_) {}
                }
                scan();
              } catch (_) {}
            })();
        """.trimIndent()
    }
}
