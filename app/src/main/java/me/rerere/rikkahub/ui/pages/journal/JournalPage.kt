/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.journal

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.getAssistantById
import me.rerere.rikkahub.data.db.dao.MessageNodeDAO
import me.rerere.rikkahub.data.db.dao.getMessageCountPerDay
import me.rerere.rikkahub.data.journal.JournalExternalSources
import me.rerere.rikkahub.data.journal.JournalWeatherService
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import me.rerere.rikkahub.data.diet.DietRepository
import me.rerere.rikkahub.service.ChatService
import org.json.JSONObject
import org.koin.compose.koinInject
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlin.uuid.Uuid

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun JournalPage(
    conversationId: String,
    initialDate: String? = null,
    writeWithAi: Boolean = false,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imageService = koinInject<MemoryImageService>()
    val dietRepository = koinInject<DietRepository>()
    val chatService = koinInject<ChatService>()
    val messageNodeDao = koinInject<MessageNodeDAO>()
    val weatherService = koinInject<JournalWeatherService>()
    val settingsStore = koinInject<SettingsStore>()
    val appSettings by settingsStore.settingsFlow.collectAsState()
    val conversation = remember(conversationId) {
        chatService.getConversationFlow(Uuid.parse(conversationId)).value
    }
    val assistantId = conversation.assistantId.toString()
    val userName = appSettings.displaySetting.userNickname.ifBlank { "你" }
    val assistantName = appSettings.getAssistantById(conversation.assistantId)?.name?.ifBlank { "AI" } ?: "AI"
    val currentProfile = rememberUpdatedState(userName to assistantName)
    val webViewRef = remember { AtomicReference<WebView?>(null) }
    val chooserCallback = remember { AtomicReference<android.webkit.ValueCallback<Array<Uri>>?>(null) }
    var pendingExport by remember { mutableStateOf<ByteArray?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        chooserCallback.getAndSet(null)?.onReceiveValue(uris.toTypedArray())
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val bytes = pendingExport
        pendingExport = null
        if (uri != null && bytes != null) {
            scope.launch(Dispatchers.IO) {
                val saved = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("无法写入导出文件")
                }.isSuccess
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, if (saved) "手账图片已导出" else "导出失败", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val healthDbPath = appSettings.systemToolsSetting.gadgetbridgeDbPath
    val bridge = remember(context, conversationId, exportPicker, healthDbPath, messageNodeDao, dietRepository) {
        JournalBridge(context, conversationId, healthDbPath, dietRepository, imageService, chatService, messageNodeDao, weatherService, scope, onSaveExport = { name, bytes ->
            pendingExport = bytes
            exportPicker.launch(name)
        }) { script ->
            webViewRef.get()?.post { webViewRef.get()?.evaluateJavascript(script, null) }
        }
    }

    BackHandler {
        val webView = webViewRef.get()
        if (webView?.canGoBack() == true) webView.goBack() else onBack()
    }

    val activity = remember(context) { context.findActivity() }
    DisposableEffect(activity) {
        val window = activity?.window
        val wasFullscreen = window?.let {
            it.attributes.flags and WindowManager.LayoutParams.FLAG_FULLSCREEN != 0
        } ?: false
        window?.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        onDispose {
            if (window != null && wasFullscreen) {
                window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN)
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFFCF8F1)).statusBarsPadding().imePadding()) {
        AndroidView(
            modifier = Modifier.weight(1f),
            factory = { viewContext ->
                WebView(viewContext).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowContentAccess = true
                    settings.allowFileAccess = false
                    settings.allowFileAccessFromFileURLs = false
                    settings.allowUniversalAccessFromFileURLs = false
                    setBackgroundColor(AndroidColor.parseColor("#FCF8F1"))
                    addJavascriptInterface(bridge, "OrangeJournal")
                    webChromeClient = object : WebChromeClient() {
                        override fun onShowFileChooser(
                            webView: WebView?,
                            filePathCallback: android.webkit.ValueCallback<Array<Uri>>?,
                            fileChooserParams: FileChooserParams?,
                        ): Boolean {
                            chooserCallback.getAndSet(filePathCallback)?.onReceiveValue(null)
                            picker.launch("image/*")
                            return true
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            val (activeUserName, activeAssistantName) = currentProfile.value
                            val script = "if(window.__orangeJournalApplyProfile){window.__orangeJournalApplyProfile(${JSONObject.quote(activeUserName)},${JSONObject.quote(activeAssistantName)})}"
                            view?.evaluateJavascript(script, null)

                        }

                        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                            val uri = request?.url ?: return null
                            if (uri.host != "journal.local" || uri.path?.startsWith("/_blob/") != true) return null
                            val imageId = uri.lastPathSegment.orEmpty()
                            if (!imageId.matches(Regex("[a-f0-9]{64}"))) return WebResourceResponse("text/plain", "UTF-8", 404, "Not found", emptyMap(), null)
                            val image = File(context.filesDir, "upload/memory_image_$imageId.jpg")
                            if (!image.isFile) return WebResourceResponse("text/plain", "UTF-8", 404, "Not found", emptyMap(), null)
                            return WebResourceResponse("image/jpeg", "binary", image.inputStream())
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean =
                            request?.isForMainFrame == true && request.url.host != "journal.local"
                    }
                    val html = viewContext.assets.open("html/tongye/app.html").bufferedReader().use { it.readText() }
                    val profileJson = JSONObject()
                        .put("userName", userName)
                        .put("assistantName", assistantName)
                        .toString()
                        .replace("<", "\\u003c")
                    val profileLiteral = JSONObject.quote(profileJson)
                    val profileScript = "<script>window.__orangeJournalProfile=JSON.parse($profileLiteral);window.__orangeCalendarWriteWithAi=$writeWithAi;window.__orangeCalendarDate=${JSONObject.quote(initialDate.orEmpty())};</script>"
                    val htmlWithProfile = html.replaceFirst("</head>", "$profileScript</head>")
                    loadDataWithBaseURL("https://journal.local/", htmlWithProfile, "text/html", "UTF-8", null)
                    webViewRef.set(this)
                }
            },
            update = { webViewRef.set(it) },
        )
        LaunchedEffect(userName, assistantName) {
            val script = "if(window.__orangeJournalApplyProfile){window.__orangeJournalApplyProfile(${JSONObject.quote(userName)},${JSONObject.quote(assistantName)})}"
            webViewRef.get()?.evaluateJavascript(script, null)
        }
    }

    DisposableEffect(bridge) {
        onDispose {
            chooserCallback.getAndSet(null)?.onReceiveValue(null)
            webViewRef.getAndSet(null)?.apply {
                stopLoading()
                removeJavascriptInterface("OrangeJournal")
                destroy()
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private class JournalBridge(
    private val context: Context,
    private val conversationId: String,
    private val healthDbPath: String,
    private val dietRepository: DietRepository,
    private val imageService: MemoryImageService,
    private val chatService: ChatService,
    private val messageNodeDao: MessageNodeDAO,
    private val weatherService: JournalWeatherService,
    private val scope: CoroutineScope,
    private val onSaveExport: (String, ByteArray) -> Unit,
    private val evaluate: (String) -> Unit,
) {
    private val json = Json { ignoreUnknownKeys = true }

    @JavascriptInterface
    fun invoke(method: String, payloadJson: String, callbackId: String) {
        scope.launch(Dispatchers.IO) {
            val result = runCatching { dispatch(method, json.parseToJsonElement(payloadJson)) }
            val encoded = result.getOrNull()?.let { json.encodeToString(JsonElement.serializer(), it) } ?: "null"
            val error = result.exceptionOrNull()?.message
            val script = "window.__journalResolve(${JSONObject.quote(callbackId)},${JSONObject.quote(encoded)},${JSONObject.quote(error)})"
            withContext(Dispatchers.Main) { evaluate(script) }
        }
    }

    private suspend fun dispatch(method: String, payload: JsonElement): JsonElement {
        val values = payload as? kotlinx.serialization.json.JsonObject ?: buildJsonObject { }
        fun string(name: String) = values[name]?.jsonPrimitive?.contentOrNull.orEmpty()
        return when (method) {
            "get" -> {
                val (collection, id) = pathParts(string("path"))
                imageService.getDocument(collection, id) ?: JsonNull
            }
            "set" -> {
                val (collection, id) = pathParts(string("path"))
                val data = values["data"] ?: JsonNull
                imageService.setDocument(collection, id, data)
                buildJsonObject { put("success", true) }
            }
            "del" -> {
                val (collection, id) = pathParts(string("path"))
                imageService.deleteDocument(collection, id)
                buildJsonObject { put("success", true) }
            }
            "list" -> imageService.listDocuments(string("collection"))
            "upload" -> {
                val data = string("base64").substringAfter(',')
                val bytes = android.util.Base64.decode(data, android.util.Base64.DEFAULT)
                imageService.saveJournalImage(bytes, string("date").ifBlank { java.time.LocalDate.now().toString() })
            }
            "saveExport" -> {
                val data = string("base64").substringAfter(',')
                val bytes = android.util.Base64.decode(data, android.util.Base64.DEFAULT)
                val filename = string("filename").substringAfterLast('/').substringAfterLast('\\')
                    .replace(Regex("[^\\p{L}\\p{N}._-]"), "_")
                    .ifBlank { "orangechat-journal.png" }
                withContext(Dispatchers.Main) { onSaveExport(filename, bytes) }
                buildJsonObject { put("success", true) }
            }
            "removeAsset" -> {
                imageService.removeJournalImage(
                    string("id"),
                    string("date").ifBlank { null },
                    string("source_id").ifBlank { null },
                )
                buildJsonObject { put("success", true) }
            }
            "rememberWeatherCity" -> {
                val city = string("city").trim()
                if (city.isNotBlank()) rememberWeatherCity(city)
                buildJsonObject { put("success", city.isNotBlank()) }
            }
            "ensureWeather" -> ensureWeatherForDay(string("date"), string("city"))
            "chatHeat" -> buildJsonObject {
                messageNodeDao.getMessageCountPerDay(java.time.LocalDate.now().minusDays(120).toString())
                    .forEach { put(it.day, it.count) }
            }
            "latestChatQuote" -> {
                val message = chatService.getConversationFlow(Uuid.parse(conversationId)).value.currentMessages
                    .asReversed()
                    .firstOrNull { it.role == me.rerere.ai.core.MessageRole.USER &&
                        it.parts.filterIsInstance<UIMessagePart.Text>().any { part ->
                            part.text.isNotBlank() && part.metadata?.containsKey("orangechat_event") != true
                        } }
                if (message == null) JsonNull else buildJsonObject {
                    put("date", message.createdAt.date.toString())
                    put("p", message.parts.filterIsInstance<UIMessagePart.Text>()
                        .filter { it.metadata?.containsKey("orangechat_event") != true }
                        .joinToString("\n") { it.text }.trim())
                }
            }
            "foodDays" -> buildJsonObject {
                val year = string("year").toIntOrNull() ?: java.time.LocalDate.now().year
                put("days", JournalExternalSources.foodDays(context, year, dietRepository))
            }
            "foodDay" -> buildJsonObject {
                val date = java.time.LocalDate.parse(string("date")).toString()
                put("records", JournalExternalSources.foodRecords(context, date, dietRepository))
            }
            "sources" -> {
                val assistantId = chatService.getConversationFlow(Uuid.parse(conversationId)).value.assistantId.toString()
                val date = string("date").ifBlank { java.time.LocalDate.now().toString() }
                val imageSources = imageService.sourcesForDate(date, assistantId) as? JsonObject
                val availablePhotos = mutableListOf<JsonElement>()
                for (photo in imageSources?.get("photos")?.jsonArray.orEmpty()) {
                    val imageId = (photo as? JsonObject)?.get("id")?.jsonPrimitive?.contentOrNull ?: continue
                    if (imageService.imageFileUri(imageId) != null) availablePhotos.add(photo)
                }
                val conversation = chatService.getConversationFlow(Uuid.parse(conversationId)).value
                val visibleMessages = conversation.currentMessages
                    .filter { it.role == me.rerere.ai.core.MessageRole.USER || it.role == me.rerere.ai.core.MessageRole.ASSISTANT }
                    .filter { it.createdAt.date.toString() == date }
                    .mapNotNull { message ->
                        val text = message.parts.filterIsInstance<UIMessagePart.Text>()
                            .filter { it.metadata?.containsKey("orangechat_event") != true }
                            .joinToString("\n") { it.text }
                            .trim()
                        if (text.isBlank()) return@mapNotNull null
                        Triple(
                            if (message.role == me.rerere.ai.core.MessageRole.USER) "her" else "me",
                            message.createdAt.time.toString().take(5),
                            text,
                        )
                    }
                val externalSources = JournalExternalSources.read(context, date, healthDbPath, dietRepository)
                buildJsonObject {
                    put("date", date)
                    put("day", date)
                    put("chat_count", visibleMessages.size)
                    put("user_chat_count", visibleMessages.count { it.first == "her" })
                    put("photos", kotlinx.serialization.json.JsonArray(availablePhotos))
                    put("chat", buildJsonArray {
                        visibleMessages.forEach { (who, time, text) ->
                            add(buildJsonObject {
                                put("w", who)
                                put("t", time)
                                put("p", text)
                                put("src", "聊天原话")
                            })
                        }
                    })
                    put("food", externalSources.getValue("food"))
                    put("food_records", externalSources.getValue("food_records"))
                    put("weather", imageService.getDocument("wx", date) ?: JsonNull)
                    put("book", buildJsonArray { })
                    put("health", externalSources.getValue("health"))
                }
            }
            "weather" -> loadWeatherForecast(string("city"), string("date"))
            "callTool" -> dispatchPageTool(string("tool"), values["args"] ?: JsonNull)
            else -> error("Unsupported journal operation: $method")
        }
    }

    private suspend fun loadWeatherForecast(cityInput: String, dateInput: String): JsonElement {
        val city = cityInput.trim()
        val result = weatherService.forecast(city, dateInput)
        rememberWeatherCity(city)
        return result
    }

    private suspend fun ensureWeatherForDay(dateInput: String, cityInput: String): JsonElement {
        val date = java.time.LocalDate.parse(dateInput)
        val configuredCity = (imageService.getDocument("journal_settings", "last_weather_city") as? JsonObject)
            ?.get("city")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val city = cityInput.trim().ifBlank { configuredCity }
        if (city.isBlank()) {
            return buildJsonObject {
                put("success", false)
                put("skipped", true)
                put("error", "尚未设置天气地点")
            }
        }
        if (cityInput.isNotBlank()) rememberWeatherCity(city)

        val existing = imageService.getDocument("wx", date.toString()) as? JsonObject
        val existingSource = existing?.get("source")?.jsonPrimitive?.contentOrNull
            ?: existing?.get("src")?.jsonPrimitive?.contentOrNull.orEmpty()
        val existingCity = existing?.get("city")?.jsonPrimitive?.contentOrNull
            ?: existing?.get("at")?.jsonPrimitive?.contentOrNull.orEmpty()
        val isManualRecord = existingSource.contains("手动记录")
        val isCachedForecast = existing?.get("success")?.jsonPrimitive?.contentOrNull == "true"
        val hasTemperatures = existing?.get("hi")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() != null &&
            existing?.get("lo")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() != null
        if (existing != null && hasTemperatures && (isManualRecord || (isCachedForecast && existingCity == city))) return existing

        val weather = weatherService.forecast(city, date.toString())
        val saved = buildJsonObject {
            weather.forEach { (key, value) -> put(key, value) }
            put("fetched_at", System.currentTimeMillis())
            put("fetch_mode", "journal_background")
        }
        imageService.setDocument("wx", date.toString(), saved)
        return saved
    }

    private suspend fun rememberWeatherCity(city: String) {
        imageService.setDocument("journal_settings", "last_weather_city", buildJsonObject {
            put("city", city)
            put("updated_at", System.currentTimeMillis())
        })
    }

    private suspend fun dispatchPageTool(tool: String, args: JsonElement): JsonElement {
        if (tool == "get_kaomoji") return buildJsonObject { put("payload", buildJsonObject { put("kaomoji", kotlinx.serialization.json.JsonArray(emptyList())) }) }
        if (tool != "sync_talk") return JsonNull
        val turns = (args as? kotlinx.serialization.json.JsonObject)?.get("turns")?.jsonArray.orEmpty()
        val text = turns.mapNotNull { turn ->
            val item = turn as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
            val who = item["who"]?.jsonPrimitive?.contentOrNull ?: "手账"
            val body = item["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            body.takeIf(String::isNotBlank)?.let { "【手账 · $who】$it" }
        }.joinToString("\n\n")
        if (text.isBlank()) return buildJsonObject { put("success", false); put("error", "empty journal request") }
        chatService.sendMessageAndAwaitPersistence(
            conversationId = Uuid.parse(conversationId),
            content = listOf(
                UIMessagePart.Text(
                    text,
                    metadata = buildJsonObject {
                        put("orangechat_event", "journal")
                        put("journal_action", "page_request")
                        put("source", "journal_webview")
                    },
                )
            ),
            answer = true,
        )
        return buildJsonObject {
            put("success", true)
            put("status", "queued")
            put("conversation_id", conversationId)
        }
    }

    private fun pathParts(path: String): Pair<String, String> {
        val clean = path.trim('/').split('/', limit = 2)
        require(clean.size == 2 && clean.all(String::isNotBlank)) { "Invalid journal document path" }
        return clean[0] to clean[1]
    }
}
