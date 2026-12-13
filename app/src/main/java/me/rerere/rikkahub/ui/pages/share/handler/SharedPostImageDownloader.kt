package me.rerere.rikkahub.ui.pages.share.handler

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Dns
import okhttp3.ConnectionPool
import okhttp3.Request
import java.net.InetAddress
import java.net.Proxy
import java.net.URL
import java.util.concurrent.TimeUnit

import android.util.Log

data class DownloadedPostImage(
    val bytes: ByteArray,
    val mimeType: String,
    val sourceUrl: String,
    val requestedUrl: String = sourceUrl,
)

internal fun <T : Any> saveDownloadedPostImages(
    images: List<DownloadedPostImage>,
    save: (DownloadedPostImage) -> T?,
): List<Pair<String, T>> = images.mapNotNull { image ->
    save(image)?.let { image.requestedUrl to it }
}

data class PostImageDownloadResult(
    val images: List<DownloadedPostImage>,
    val failures: List<String>,
)

private const val TAG = "PostImageDownloader"

class SharedPostImageDownloader(private val client: OkHttpClient) {
    suspend fun download(
        urls: List<String>,
        pageUrl: String,
        userAgent: String,
        cookieForUrl: (String) -> String?,
        isAllowedImageUrl: (String) -> Boolean = { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) },
        blockPrivateAddresses: Boolean = false,
    ): List<DownloadedPostImage> = downloadWithReport(
        urls = urls,
        pageUrl = pageUrl,
        userAgent = userAgent,
        cookieForUrl = cookieForUrl,
        isAllowedImageUrl = isAllowedImageUrl,
        blockPrivateAddresses = blockPrivateAddresses,
    ).images

    suspend fun downloadWithReport(
        urls: List<String>,
        pageUrl: String,
        userAgent: String,
        cookieForUrl: (String) -> String?,
        isAllowedImageUrl: (String) -> Boolean = { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) },
        blockPrivateAddresses: Boolean = false,
    ): PostImageDownloadResult = withContext(Dispatchers.IO) {
        val deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(MAX_TOTAL_DOWNLOAD_MILLIS)
        val semaphore = Semaphore(MAX_CONCURRENT_DOWNLOADS)
        val distinctUrls = urls.distinct().take(MAX_IMAGES)
        val results = coroutineScope {
            distinctUrls.map { initialUrl ->
                async {
                    semaphore.withPermit {
                        runCatching {
                            downloadOne(initialUrl, pageUrl, userAgent, cookieForUrl, deadlineNanos, isAllowedImageUrl, blockPrivateAddresses)
                        }.onFailure { e ->
                            Log.w(TAG, "下载图片异常: ${sanitizeUrlForLog(initialUrl)}", e)
                        }
                    }
                }
            }.awaitAll()
        }
        val images = mutableListOf<DownloadedPostImage>()
        val failures = mutableListOf<String>()
        results.forEachIndexed { index, result ->
            val requestedUrl = distinctUrls.getOrNull(index).orEmpty()
            val cleanUrl = sanitizeUrlForLog(requestedUrl)
            result.fold(
                onSuccess = { downloaded ->
                    images.add(downloaded.copy(requestedUrl = requestedUrl))
                },
                onFailure = { error ->
                    val reason = error.message?.take(60) ?: error.javaClass.simpleName
                    failures.add("download_failed($reason): $cleanUrl")
                }
            )
        }
        PostImageDownloadResult(images, failures)
    }

    private fun downloadOne(
        initialUrl: String,
        pageUrl: String,
        userAgent: String,
        cookieForUrl: (String) -> String?,
        deadlineNanos: Long,
        isAllowedImageUrl: (String) -> Boolean,
        blockPrivateAddresses: Boolean,
    ): DownloadedPostImage {
        var url = initialUrl
        repeat(6) {
            val remainingNanos = deadlineNanos - System.nanoTime()
            if (remainingNanos <= 0) {
                Log.w(TAG, "下载图片超时 (deadline): ${sanitizeUrlForLog(url)}")
                error("timeout")
            }
            if (!isAllowedImageUrl(url) || URL(url).protocol !in setOf("http", "https")) {
                Log.w(TAG, "图片地址不被允许或协议不受支持: ${sanitizeUrlForLog(url)}")
                error("untrusted_or_invalid_url")
            }
            val safeClient = client.newBuilder()
                .apply {
                    if (blockPrivateAddresses) {
                        proxy(Proxy.NO_PROXY)
                        connectionPool(ConnectionPool(0, 1, TimeUnit.MILLISECONDS))
                        dns(publicImageDns(client.dns))
                    }
                }
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(remainingNanos, TimeUnit.NANOSECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8")
            if (pageUrl.isNotBlank()) {
                builder.header("Referer", pageUrl)
            }
            cookieForUrl(url)?.takeIf(String::isNotBlank)?.let { builder.header("Cookie", it) }
            safeClient.newCall(builder.build()).execute().use { response ->
                if (response.code in 300..399) {
                    val location = response.header("Location") ?: run {
                        Log.w(TAG, "重定向缺少 Location 头: ${sanitizeUrlForLog(url)}")
                        error("redirect_missing_location")
                    }
                    val redirectedUrl = response.request.url.resolve(location)?.toString() ?: run {
                        Log.w(TAG, "重定向 Location 解析失败: $location, baseUrl: ${sanitizeUrlForLog(url)}")
                        error("redirect_resolve_failed")
                    }
                    if (!isAllowedImageUrl(redirectedUrl)) {
                        Log.w(TAG, "重定向目标不被允许: ${sanitizeUrlForLog(redirectedUrl)}")
                        error("redirect_untrusted_url")
                    }
                    url = redirectedUrl
                    return@repeat
                }
                if (!response.isSuccessful) {
                    Log.w(TAG, "图片下载响应非 2xx: HTTP ${response.code}, url: ${sanitizeUrlForLog(url)}")
                    error("HTTP ${response.code}")
                }
                val body = response.body ?: run {
                    Log.w(TAG, "图片响应 body 为空: ${sanitizeUrlForLog(url)}")
                    error("empty_body")
                }
                if (body.contentLength() > MAX_BYTES) {
                    Log.w(TAG, "图片内容超出最大限制: ${body.contentLength()} > $MAX_BYTES, url: ${sanitizeUrlForLog(url)}")
                    error("exceeds_max_bytes")
                }
                val bytes = body.byteStream().use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_BYTES) {
                            Log.w(TAG, "图片数据流超出大小限制: $total > $MAX_BYTES, url: ${sanitizeUrlForLog(url)}")
                            error("exceeds_max_bytes")
                        }
                        output.write(buffer, 0, read)
                    }
                    output.toByteArray()
                }
                val mime = imageMime(bytes) ?: run {
                    val sample = bytes.take(16).joinToString(" ") { "%02X".format(it) }
                    Log.w(TAG, "未识别图片 MIME 类型, 大小: ${bytes.size}, 前16字节: $sample, url: ${sanitizeUrlForLog(url)}")
                    error("unknown_mime_type")
                }
                return DownloadedPostImage(bytes, mime, url)
            }
        }
        Log.w(TAG, "图片重定向次数超过限制: ${sanitizeUrlForLog(initialUrl)}")
        error("too_many_redirects")
    }

    private fun imageMime(bytes: ByteArray): String? = when {
        bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(
            byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
        ) -> "image/png"
        bytes.size >= 3 && bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte() && bytes[2] == 0xff.toByte() -> "image/jpeg"
        bytes.size >= 12 && String(bytes, 0, 4) == "RIFF" && String(bytes, 8, 4) == "WEBP" -> "image/webp"
        bytes.size >= 12 && String(bytes, 4, 4) == "ftyp" && (
            String(bytes, 8, 4).startsWith("avif") || String(bytes, 8, 4).startsWith("avis")
        ) -> "image/avif"
        bytes.size >= 6 && (String(bytes, 0, 6) == "GIF89a" || String(bytes, 0, 6) == "GIF87a") -> "image/gif"
        else -> null
    }

    private fun sanitizeUrlForLog(rawUrl: String): String = runCatching {
        val uri = URL(rawUrl)
        "${uri.protocol}://${uri.host}${uri.path}"
    }.getOrDefault(rawUrl.substringBefore('?'))

    companion object {
        const val MAX_IMAGES = 9
        const val MAX_BYTES = 10 * 1024 * 1024
        const val MAX_CONCURRENT_DOWNLOADS = 3
        const val MAX_TOTAL_DOWNLOAD_MILLIS = 30_000L
    }
}

internal fun publicImageDns(delegate: Dns): Dns = Dns { hostname ->
    delegate.lookup(hostname).also { addresses ->
        require(addresses.isNotEmpty() && addresses.all(::isPublicImageAddress)) {
            "图片地址解析到非公网地址"
        }
    }
}

internal fun isPublicImageAddress(address: InetAddress): Boolean {
    if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
        address.isSiteLocalAddress || address.isMulticastAddress) return false
    val bytes = address.address.map { it.toInt() and 0xff }
    if (bytes.size == 4) {
        val (a, b, c) = bytes
        return !(a == 0 || a == 100 && b in 64..127 || a == 192 && b == 0 && c == 0 ||
            a == 192 && b == 0 && c == 2 || a == 198 && b in 18..19 ||
            a == 198 && b == 51 && c == 100 || a == 203 && b == 0 && c == 113 || a >= 224)
    }
    if (bytes.size == 16) {
        if (bytes[0] and 0xfe == 0xfc) return false
        if (bytes.take(10).all { it == 0 } && bytes[10] == 0xff && bytes[11] == 0xff) {
            return isPublicImageAddress(InetAddress.getByAddress(bytes.drop(12).map(Int::toByte).toByteArray()))
        }
        return true
    }
    return false
}
