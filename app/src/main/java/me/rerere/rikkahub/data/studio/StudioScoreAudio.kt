package me.rerere.rikkahub.data.studio

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean

internal const val MELODY_RESOURCES = "builtin_plugins/com.orangechat.plugin.pocket-melody/ui/js"

private const val TAG = "StudioScoreAudio"
private const val SCORE_HOST = "score.studio.local"
private val scoreScripts = mapOf(
    "/abcjs-basic-min.js" to "$MELODY_RESOURCES/abcjs-basic-min.js",
    "/instrument-samples.js" to "$MELODY_RESOURCES/instrument-samples.js",
    "/score-renderer.js" to "html/studio/score-renderer.js",
)

@SuppressLint("SetJavaScriptEnabled")
internal suspend fun renderStudioScoreAudio(context: Context, tune: JSONObject): String =
    withContext(Dispatchers.Main.immediate) {
        val abc = JSONObject.quote(tune.getString("abc_code"))
        val instrument = JSONObject.quote(tune.optString("instrument", "guzheng").ifBlank { "guzheng" })
        val bpm = tune.optInt("bpm", 88).takeIf { it > 0 } ?: 88
        val result = CompletableDeferred<String>()
        val started = AtomicBoolean(false)
        val scripts = scoreScripts.keys.joinToString("") { """<script src="$it"></script>""" }
        val indexHtml = "<!doctype html><html><head><meta charset=\"utf-8\">$scripts</head><body></body></html>"
            .toByteArray(Charsets.UTF_8)
        val view = WebView(context)
        try {
            view.settings.javaScriptEnabled = true
            view.settings.domStorageEnabled = true
            view.settings.allowFileAccess = false
            view.settings.allowContentAccess = false
            view.webChromeClient = WebChromeClient()
            view.addJavascriptInterface(ScoreAudioBridge(result), "ScoreAudio")
            view.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                    val uri = request.url
                    if (uri.scheme == "https" && uri.host == SCORE_HOST) {
                        if (uri.path == "/index.html") {
                            return WebResourceResponse("text/html", "UTF-8", ByteArrayInputStream(indexHtml))
                        }
                        val asset = scoreScripts[uri.path]
                        if (asset != null) {
                            return WebResourceResponse("application/javascript", "UTF-8", context.assets.open(asset))
                        }
                    }
                    return WebResourceResponse(
                        "text/plain", "UTF-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(byteArrayOf()),
                    )
                }

                override fun onPageFinished(view: WebView, url: String) {
                    if (!url.startsWith("https://$SCORE_HOST/")) return
                    if (!started.compareAndSet(false, true)) return
                    view.evaluateJavascript(
                        """
                        (function() {
                            try {
                                var b64 = renderStudioScore($abc, $instrument, $bpm).base64;
                                var chunkSize = 262144;
                                for (var i = 0; i < b64.length; i += chunkSize) {
                                    ScoreAudio.appendChunk(b64.slice(i, i + chunkSize));
                                }
                                ScoreAudio.complete();
                            } catch (err) {
                                var msg = (err && err.message) ? String(err.message) : String(err || 'unknown');
                                ScoreAudio.fail(msg);
                            }
                        })();
                        """.trimIndent(),
                        null,
                    )
                }
            }
            view.loadUrl("https://$SCORE_HOST/index.html")
            withTimeoutOrNull(30_000) { result.await() } ?: error("乐谱渲染超时")
        } finally {
            view.removeJavascriptInterface("ScoreAudio")
            view.stopLoading()
            view.destroy()
        }
    }

private class ScoreAudioBridge(private val result: CompletableDeferred<String>) {
    private val buffer = StringBuilder()

    @JavascriptInterface
    fun appendChunk(chunk: String) {
        synchronized(buffer) {
            buffer.append(chunk)
        }
    }

    @JavascriptInterface
    fun complete() {
        val base64 = synchronized(buffer) { buffer.toString() }
        result.complete(base64)
    }

    @JavascriptInterface
    fun fail(reason: String?) {
        val detail = reason?.trim().takeIf { !it.isNullOrEmpty() }
        Log.e(TAG, "Score audio render failed: ${detail ?: "unknown"}")
        val message = if (detail != null) "乐谱无法渲染为音频：$detail" else "乐谱无法渲染为音频"
        result.completeExceptionally(IllegalArgumentException(message))
    }
}
