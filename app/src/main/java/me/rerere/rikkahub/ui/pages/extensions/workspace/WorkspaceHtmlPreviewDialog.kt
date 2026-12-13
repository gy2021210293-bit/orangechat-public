package me.rerere.rikkahub.ui.pages.extensions.workspace

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal fun String.isWorkspaceHtml(): Boolean =
    substringAfterLast('.', "").lowercase() in setOf("html", "htm")

@Composable
internal fun WorkspaceHtmlPreviewDialog(file: File, onDismiss: () -> Unit) {
    val html by produceState<Result<String>?>(null, file) {
        value = withContext(Dispatchers.IO) { runCatching { file.readText() } }
    }
    val result = html
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("网页预览") },
        text = {
            when {
                result == null -> Text("正在加载…")
                result.isFailure -> Text("无法读取网页文件")
                else -> AndroidView(
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                    factory = { context ->
                        WebView(context).apply {
                            settings.javaScriptEnabled = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.blockNetworkLoads = true
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
                            }
                            loadDataWithBaseURL(null, result.getOrThrow(), "text/html", "UTF-8", null)
                        }
                    },
                    onReset = null,
                    onRelease = { it.destroy() },
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}
