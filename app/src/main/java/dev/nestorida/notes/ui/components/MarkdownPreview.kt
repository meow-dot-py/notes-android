package dev.nestorida.notes.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MarkdownPreview(
    markdown: String,
    modifier: Modifier = Modifier
) {
    var pageLoaded by remember { mutableStateOf(false) }
    var latestMarkdown by remember { mutableStateOf(markdown) }
    latestMarkdown = markdown

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(Color.parseColor("#0F1115"))
                settings.apply {
                    javaScriptEnabled = true
                    allowFileAccess = true
                    domStorageEnabled = false
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    builtInZoomControls = true
                    displayZoomControls = false
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        pageLoaded = true
                        view?.evaluateJavascript(
                            "window.renderMarkdown(${JSONObject.quote(latestMarkdown)})",
                            null
                        )
                    }
                }
                loadUrl("file:///android_asset/renderer/preview.html")
            }
        },
        update = { webView ->
            if (pageLoaded) {
                webView.evaluateJavascript(
                    "window.renderMarkdown(${JSONObject.quote(markdown)})",
                    null
                )
            }
        }
    )
}
