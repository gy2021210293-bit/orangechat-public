/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */
package me.rerere.rikkahub.data.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.rerere.ai.core.MessageRole
import me.rerere.ai.provider.Modality
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.TextGenerationParams
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.ai.UsageRecorder
import me.rerere.rikkahub.data.ai.UsageSource
import me.rerere.rikkahub.data.ai.UsageTag
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.findModelById
import me.rerere.rikkahub.data.datastore.findProvider
import me.rerere.rikkahub.data.model.Sticker
import java.io.File

data class StickerDescribeState(
    val pendingUrls: Set<String> = emptySet(),
    val currentUrl: String? = null,
    val completed: Int = 0,
    val total: Int = 0,
    val errors: Map<String, String> = emptyMap(),
)

data class ImportResult(val imported: List<Sticker>, val errors: List<String>)

class StickerRepository(
    private val settingsStore: SettingsStore,
    private val context: Context,
    private val providerManager: ProviderManager,
    private val usageRecorder: UsageRecorder,
) {
    private val catalog = LocalStickerCatalog(File(context.filesDir, "stickers"))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val catalogMutex = Mutex()
    private val _stickers = MutableStateFlow<List<Sticker>>(emptyList())
    val stickers = _stickers.asStateFlow()
    private val _loading = MutableStateFlow(true)
    val loading = _loading.asStateFlow()
    private val _loadError = MutableStateFlow<String?>(null)
    val loadError = _loadError.asStateFlow()
    private val _describeState = MutableStateFlow(StickerDescribeState())
    val describeState = _describeState.asStateFlow()

    private data class DescribeRequest(
        val url: String,
        val entry: StickerCatalogEntry?,
        val result: CompletableDeferred<Result<String>> = CompletableDeferred(),
    )

    private val queue = Channel<DescribeRequest>(Channel.UNLIMITED)
    private val pending = mutableMapOf<String, DescribeRequest>()
    private val queueLock = Any()
    private val ready = scope.async {
        val result = stickerResult {
            catalog.load()
            publish()
        }
        _loadError.value = result.exceptionOrNull()?.let { "无法读取表情包库，请重启应用后重试" }
        _loading.value = false
        result
    }

    init {
        scope.launch {
            for (request in queue) {
                val url = request.url
                synchronized(queueLock) {
                    _describeState.value = _describeState.value.copy(currentUrl = url)
                }
                val result = stickerResult { generateDescription(request) }
                synchronized(queueLock) {
                    val state = _describeState.value
                    val error = result.exceptionOrNull()
                    _describeState.value = state.copy(
                        pendingUrls = state.pendingUrls - url,
                        currentUrl = null,
                        completed = state.completed + 1,
                        errors = if (error != null && catalog.entry(url) != null) {
                            state.errors + (url to (error.message ?: "识图失败"))
                        } else state.errors - url,
                    )
                    pending.remove(url)
                    request.result.complete(result)
                }
            }
        }
    }

    suspend fun awaitLoaded() {
        ready.await()
    }

    fun localFile(url: String): File? = catalog.localFile(url)

    suspend fun importFromUris(uris: List<Uri>, autoDescribe: Boolean = true): ImportResult =
        withContext(Dispatchers.IO) {
            ready.await().getOrThrow()
            val result = catalogMutex.withLock {
                val imported = mutableListOf<StickerCatalogEntry>()
                val errors = mutableListOf<String>()
                var committed = false
                try {
                    uris.distinct().forEachIndexed { index, uri ->
                        stickerResult {
                            val stream = context.contentResolver.openInputStream(uri)
                                ?: error("无法读取图片")
                            stream.use { catalog.copyImage(it) }
                        }.fold(imported::add) { errors.add("第 ${index + 1} 张：${it.message ?: "导入失败"}") }
                    }
                    if (imported.isNotEmpty()) {
                        catalog.commit(catalog.entries + imported.associateBy { it.id })
                    }
                    committed = true
                    publish()
                } finally {
                    if (!committed) imported.forEach { catalog.file(it).delete() }
                }
                ImportResult(imported.map { it.toSticker() }, errors)
            }
            if (autoDescribe && result.imported.isNotEmpty()) {
                val settings = settingsStore.settingsFlow.first { !it.init }
                if (settings.findModelById(settings.ocrModelId) != null) {
                    enqueue(result.imported.map { it.url }, onlyUnnamed = true)
                }
            }
            result
        }

    fun describeStickers(urls: List<String>) {
        enqueue(urls)
    }

    suspend fun describeOne(url: String): Result<String> {
        val loadResult = ready.await()
        loadResult.exceptionOrNull()?.let { return Result.failure(it) }
        return enqueue(listOf(url)).single().result.await()
    }

    private fun enqueue(urls: List<String>, onlyUnnamed: Boolean = false) = synchronized(queueLock) {
        val state = _describeState.value
        val requests = urls.distinct().mapNotNull { url ->
            pending[url] ?: run {
                val entry = catalog.entry(url)
                if (onlyUnnamed && entry?.name != "") null else DescribeRequest(url, entry)
            }
        }
        val added = requests.filterNot { it.url in pending }
        if (added.isNotEmpty()) {
            val idle = pending.isEmpty()
            added.forEach { pending[it.url] = it }
            _describeState.value = state.copy(
                pendingUrls = pending.keys.toSet(),
                completed = if (idle) 0 else state.completed,
                total = if (idle) added.size else state.total + added.size,
                errors = state.errors - added.map { it.url }.toSet(),
            )
            added.forEach { queue.trySend(it).getOrThrow() }
        }
        requests
    }

    suspend fun updateDescription(url: String, description: String) = withContext(Dispatchers.IO) {
        ready.await().getOrThrow()
        catalogMutex.withLock {
            val entry = catalog.entry(url) ?: error("表情包已移出当前库")
            saveDescription(entry, cleanStickerDescription(description))
            clearError(url)
        }
    }

    suspend fun removeFromLibrary(url: String) = withContext(Dispatchers.IO) {
        ready.await().getOrThrow()
        catalogMutex.withLock {
            catalog.archive(url)
            publish()
            clearError(url)
        }
    }

    private fun clearError(url: String) = synchronized(queueLock) {
        _describeState.value = _describeState.value.copy(errors = _describeState.value.errors - url)
    }

    private fun publish() {
        _stickers.value = catalog.activeStickers()
    }

    private fun saveDescription(entry: StickerCatalogEntry, description: String) {
        catalog.commit(catalog.entries + (entry.id to entry.copy(name = description)))
        publish()
    }

    private suspend fun generateDescription(request: DescribeRequest): String {
        val entry = request.entry ?: error("表情包已移出当前库")
        val current = catalog.entry(request.url) ?: error("表情包已移出当前库")
        if (current !== entry) return current.name
        val settings = settingsStore.settingsFlow.first { !it.init }
        val model = settings.findModelById(settings.ocrModelId)
            ?: error("可在设置 → 模型配置 OCR 模型，也可以手动填写描述")
        val providerSetting = model.findProvider(settings.providers)
            ?: error("OCR 模型的服务商不可用，请检查设置")
        val provider = usageRecorder.wrap(
            providerManager.getProviderByType(providerSetting), UsageTag(UsageSource.OCR),
        )
        val temporary = File.createTempFile("sticker-ocr-", ".jpg", context.cacheDir)
        try {
            writePreview(catalog.file(entry), temporary)
            val result = provider.generateText(
                providerSetting = providerSetting,
                messages = listOf(
                    UIMessage.system(
                        "只输出20字以内的中文表情包描述，概括情绪、动作或画面梗。" +
                            "可以使用标点，例如：哈？猫猫震惊！只输出描述正文。"
                    ),
                    UIMessage(role = MessageRole.USER, parts = listOf(UIMessagePart.Image(Uri.fromFile(temporary).toString()))),
                ),
                params = TextGenerationParams(
                    model = model.copy(inputModalities = (model.inputModalities + Modality.IMAGE).distinct()),
                    customHeaders = model.customHeaders,
                    customBody = model.customBodies,
                ),
            )
            val description = cleanStickerDescription(result.choices.firstOrNull()?.message?.toText().orEmpty())
            require(description.isNotBlank()) { "OCR 模型没有返回描述" }
            return catalogMutex.withLock {
                val latest = catalog.entry(request.url) ?: error("表情包已移出当前库")
                // A manual edit made after this request was queued wins.
                if (latest !== entry) return@withLock latest.name
                saveDescription(entry, description)
                description
            }
        } finally {
            temporary.delete()
        }
    }
}

internal fun isLocalStickerUrl(url: String): Boolean =
    url.startsWith("http", ignoreCase = true) && Uri.parse(url).host.equals("sticker.local", ignoreCase = true)

private suspend inline fun <T> stickerResult(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    currentCoroutineContext().ensureActive()
    Result.failure(e)
} catch (e: Exception) {
    Result.failure(e)
}

private fun writePreview(source: File, destination: File) {
    val maxEdge = 512
    val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _ ->
            val (width, height) = previewSize(info.size.width, info.size.height, maxEdge)
            decoder.setTargetSize(width, height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.path, options)
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / sample > maxEdge * 2) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        BitmapFactory.decodeFile(source.path, options) ?: error("无法读取图片首帧")
    }
    val (width, height) = previewSize(decoded.width, decoded.height, maxEdge)
    val preview = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    try {
        Canvas(preview).apply {
            drawColor(Color.WHITE)
            drawBitmap(decoded, null, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        destination.outputStream().use {
            check(preview.compress(Bitmap.CompressFormat.JPEG, 82, it)) { "无法生成识图缩略图" }
        }
    } finally {
        preview.recycle()
        decoded.recycle()
    }
}

private fun previewSize(width: Int, height: Int, maxEdge: Int): Pair<Int, Int> {
    val scale = minOf(1.0, maxEdge.toDouble() / maxOf(width, height))
    return (width * scale).toInt().coerceAtLeast(1) to (height * scale).toInt().coerceAtLeast(1)
}
