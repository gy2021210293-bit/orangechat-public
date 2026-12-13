/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai

import android.content.Context
import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.rerere.rikkahub.data.ai.tools.XHS_DESKTOP_USER_AGENT
import me.rerere.rikkahub.data.ai.tools.normalizeXiaohongshuImageUrl
import me.rerere.rikkahub.data.ai.tools.preparePostImageForModel
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import me.rerere.rikkahub.ui.pages.share.handler.SharedPostImageDownloader
import me.rerere.rikkahub.ui.pages.share.handler.TogetherBrowsePlatform
import me.rerere.rikkahub.ui.pages.share.handler.TogetherBrowseRules
import java.io.File
import java.net.URI
import java.security.MessageDigest

data class ResolvedChatImage(
    val localUri: String,
    val sourceKind: String,
    val imageRef: String,
)

/**
 * 会话候选图片短引用登记与安全落盘服务。
 * 供聊天工具（如 send_image）与后续 AI 电台文稿配图等场景共用，不向模型回传图片像素。
 */
class ChatImageAssetService(
    private val storageRoot: File,
    private val memoryImageResolver: suspend (assistantId: String, imageId: String) -> String? = { _, _ -> null },
    private val xiaohongshuDownloader: suspend (sourceUrl: String, pageUrl: String) -> Pair<ByteArray, String>? = { _, _ -> null },
) {
    private sealed interface RegisteredCandidate {
        data class Xiaohongshu(
            val normalizedUrl: String,
            val pageUrl: String,
            var localFileUri: String?,
            var persistedUri: String? = null,
        ) : RegisteredCandidate

        data class Memory(
            val imageId: String,
        ) : RegisteredCandidate
    }

    private class ConversationCatalog {
        var nextXhsIndex = 1
        var nextMemIndex = 1
        val entries = LinkedHashMap<String, RegisteredCandidate>()
        val xhsUrlToRef = HashMap<String, String>()
        val memoryIdToRef = HashMap<String, String>()

        fun trimIfNeeded() {
            while (entries.size > MAX_REFS_PER_CONVERSATION) {
                val oldestKey = entries.entries.firstOrNull()?.key ?: break
                val removed = entries.remove(oldestKey)
                when (removed) {
                    is RegisteredCandidate.Xiaohongshu -> xhsUrlToRef.remove(removed.normalizedUrl)
                    is RegisteredCandidate.Memory -> memoryIdToRef.remove(removed.imageId)
                    null -> Unit
                }
            }
        }
    }

    private val registryLock = Any()
    private val downloadMutex = Mutex()
    private val catalogs = object : LinkedHashMap<String, ConversationCatalog>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ConversationCatalog>?): Boolean =
            size > MAX_CONVERSATION_CATALOGS
    }

    fun registerXiaohongshuImage(
        conversationId: String,
        localFileUri: String?,
        sourceUrl: String,
        pageUrl: String,
    ): String {
        val cleanConversationId = conversationId.trim()
        require(cleanConversationId.isNotEmpty()) { "conversationId is required" }
        val normalizedUrl = normalizeXiaohongshuImageUrl(sourceUrl.trim())
        synchronized(registryLock) {
            val catalog = catalogs.getOrPut(cleanConversationId) { ConversationCatalog() }
            catalog.xhsUrlToRef[normalizedUrl]?.let { existingRef ->
                val entry = catalog.entries[existingRef] as? RegisteredCandidate.Xiaohongshu
                if (entry != null && entry.localFileUri.isNullOrBlank() && !localFileUri.isNullOrBlank()) {
                    entry.localFileUri = localFileUri
                }
                return existingRef
            }
            val ref = "xhs_${catalog.nextXhsIndex++}"
            catalog.entries[ref] = RegisteredCandidate.Xiaohongshu(
                normalizedUrl = normalizedUrl,
                pageUrl = pageUrl.trim(),
                localFileUri = localFileUri?.takeIf { it.isNotBlank() },
            )
            catalog.xhsUrlToRef[normalizedUrl] = ref
            catalog.trimIfNeeded()
            return ref
        }
    }

    fun registerMemoryImage(
        conversationId: String,
        imageId: String,
    ): String {
        val cleanConversationId = conversationId.trim()
        require(cleanConversationId.isNotEmpty()) { "conversationId is required" }
        val cleanId = imageId.trim().lowercase()
        require(MEMORY_IMAGE_ID_REGEX.matches(cleanId)) { "invalid memory image id" }
        synchronized(registryLock) {
            val catalog = catalogs.getOrPut(cleanConversationId) { ConversationCatalog() }
            catalog.memoryIdToRef[cleanId]?.let { return it }
            val ref = "mem_${catalog.nextMemIndex++}"
            catalog.entries[ref] = RegisteredCandidate.Memory(cleanId)
            catalog.memoryIdToRef[cleanId] = ref
            catalog.trimIfNeeded()
            return ref
        }
    }

    suspend fun resolveAndPersist(
        conversationId: String,
        assistantId: String,
        imageRef: String,
    ): Result<ResolvedChatImage> = runCatching {
        val cleanConversationId = conversationId.trim()
        val cleanAssistantId = assistantId.trim()
        val cleanRef = imageRef.trim()
        require(cleanRef.isNotEmpty()) { "image_ref 不能为空" }

        val candidate = synchronized(registryLock) {
            catalogs[cleanConversationId]?.entries?.get(cleanRef)
        }

        when (candidate) {
            is RegisteredCandidate.Xiaohongshu -> {
                val uri = persistXiaohongshuCandidate(candidate)
                ResolvedChatImage(
                    localUri = uri,
                    sourceKind = SOURCE_XIAOHONGSHU,
                    imageRef = cleanRef,
                )
            }

            is RegisteredCandidate.Memory -> {
                val uri = resolveMemoryUri(cleanAssistantId, candidate.imageId)
                ResolvedChatImage(
                    localUri = uri,
                    sourceKind = SOURCE_MEMORY,
                    imageRef = cleanRef,
                )
            }

            null -> {
                if (MEMORY_IMAGE_ID_REGEX.matches(cleanRef.lowercase())) {
                    val uri = resolveMemoryUri(cleanAssistantId, cleanRef.lowercase())
                    ResolvedChatImage(
                        localUri = uri,
                        sourceKind = SOURCE_MEMORY,
                        imageRef = cleanRef.lowercase(),
                    )
                } else {
                    error("未找到图片引用 '$cleanRef'：仅支持当前会话通过工具获取的 image_ref 或当前助手可见的记忆库 image_id")
                }
            }
        }
    }

    private suspend fun resolveMemoryUri(assistantId: String, imageId: String): String {
        require(assistantId.isNotEmpty()) { "缺少助手标识，无法校验记忆图片权限" }
        val uri = memoryImageResolver(assistantId, imageId)
            ?: error("记忆库中不存在图片 '$imageId' 或当前助手无权访问")
        val file = runCatching { File(URI(uri)) }.getOrNull()
        require(file != null && file.isFile) { "记忆图片本地文件缺失：$imageId" }
        return withContext(Dispatchers.IO) {
            val bytes = file.readBytes()
            val ext = inferExtensionFromFileOrBytes(file.name, bytes)
            persistBytes(bytes, ext)
        }
    }

    private suspend fun persistXiaohongshuCandidate(candidate: RegisteredCandidate.Xiaohongshu): String {
        synchronized(registryLock) {
            candidate.persistedUri?.takeIf(::isExistingFileUri)?.let { return it }
        }
        return downloadMutex.withLock {
            synchronized(registryLock) {
                candidate.persistedUri?.takeIf(::isExistingFileUri)?.let { return@withLock it }
            }

            val cachedFile = synchronized(registryLock) {
                candidate.localFileUri?.let { uriString ->
                    runCatching { File(URI(uriString)) }.getOrNull()?.takeIf(File::isFile)
                }
            }
            val persistedUri = if (cachedFile != null) {
                withContext(Dispatchers.IO) {
                    val bytes = cachedFile.readBytes()
                    val ext = inferExtensionFromFileOrBytes(cachedFile.name, bytes)
                    persistBytes(bytes, ext)
                }
            } else {
                val (bytes, mimeType) = xiaohongshuDownloader(candidate.normalizedUrl, candidate.pageUrl)
                    ?: error("小红书图片下载失败：${candidate.normalizedUrl.substringBefore('?')}")
                withContext(Dispatchers.IO) {
                    val ext = extensionForMime(mimeType, bytes)
                    persistBytes(bytes, ext)
                }
            }

            synchronized(registryLock) {
                candidate.persistedUri = persistedUri
            }
            persistedUri
        }
    }

    private fun persistBytes(bytes: ByteArray, extension: String): String {
        require(bytes.isNotEmpty()) { "图片数据为空" }
        if (!storageRoot.exists()) {
            storageRoot.mkdirs()
        }
        val hash = sha256(bytes)
        val target = File(storageRoot, "$hash.$extension")
        if (!target.isFile || target.length() == 0L) {
            val temp = File(storageRoot, "$hash.$extension.tmp-${System.nanoTime()}")
            temp.writeBytes(bytes)
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
        return target.toCanonicalFileUri()
    }

    private fun File.toCanonicalFileUri(): String {
        val raw = toURI().toString()
        return if (raw.startsWith("file:/") && !raw.startsWith("file:///")) {
            "file:///" + raw.removePrefix("file:/")
        } else raw
    }

    private fun isExistingFileUri(uri: String): Boolean =
        runCatching { File(URI(uri)).isFile }.getOrDefault(false)

    private fun inferExtensionFromFileOrBytes(fileName: String, bytes: ByteArray): String {
        val detected = detectImageExtension(bytes)
        if (detected != null) return detected
        return fileName.substringAfterLast('.', "").lowercase()
            .takeIf { it in SUPPORTED_EXTENSIONS }
            ?: "jpg"
    }

    private fun extensionForMime(mimeType: String, bytes: ByteArray): String = when (mimeType.lowercase()) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/jpeg", "image/jpg" -> "jpg"
        else -> detectImageExtension(bytes) ?: "jpg"
    }

    private fun detectImageExtension(bytes: ByteArray): String? = when {
        bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(
            byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
        ) -> "png"
        bytes.size >= 3 && bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte() && bytes[2] == 0xff.toByte() -> "jpg"
        bytes.size >= 12 && String(bytes, 0, 4) == "RIFF" && String(bytes, 8, 4) == "WEBP" -> "webp"
        bytes.size >= 6 && (String(bytes, 0, 6) == "GIF89a" || String(bytes, 0, 6) == "GIF87a") -> "gif"
        else -> null
    }

    companion object {
        const val SOURCE_XIAOHONGSHU = "xiaohongshu"
        const val SOURCE_MEMORY = "memory"
        private const val MAX_REFS_PER_CONVERSATION = 200
        private const val MAX_CONVERSATION_CATALOGS = 50
        private val MEMORY_IMAGE_ID_REGEX = Regex("^[a-f0-9]{64}$")
        private val SUPPORTED_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif")

        fun create(
            context: Context,
            memoryImageService: MemoryImageService,
            imageDownloader: SharedPostImageDownloader,
        ): ChatImageAssetService = ChatImageAssetService(
            storageRoot = File(context.filesDir, "ai_sent_images"),
            memoryImageResolver = { assistantId, imageId ->
                memoryImageService.resolveVisibleImageFileUri(imageId, assistantId)
            },
            xiaohongshuDownloader = { sourceUrl, pageUrl ->
                val result = imageDownloader.downloadWithReport(
                    urls = listOf(sourceUrl),
                    pageUrl = pageUrl,
                    userAgent = XHS_DESKTOP_USER_AGENT,
                    cookieForUrl = { url -> runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull() },
                    isAllowedImageUrl = { url ->
                        TogetherBrowseRules.isTrustedImageUrl(TogetherBrowsePlatform.XIAOHONGSHU, url)
                    },
                    blockPrivateAddresses = false,
                )
                val downloaded = result.images.firstOrNull()
                    ?: error(result.failures.firstOrNull() ?: "download_failed")
                preparePostImageForModel(downloaded)
                    ?: error("decode_failed(${downloaded.mimeType})")
            },
        )

        private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
    }
}
