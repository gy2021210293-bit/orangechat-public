/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.memory.v1

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.core.MessageRole
import me.rerere.ai.provider.Modality
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.TextGenerationParams
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.findModelById
import me.rerere.rikkahub.data.datastore.findProvider
import me.rerere.rikkahub.data.datastore.getCurrentAssistant
import me.rerere.rikkahub.data.datastore.getAssistantById
import me.rerere.rikkahub.data.memory.v1.db.JournalDocumentEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryImageAssetEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryImageDao
import me.rerere.rikkahub.data.memory.v1.db.MemoryImageEmbeddingEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryImageMemoryLinkEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryImageSourceEntity
import me.rerere.rikkahub.data.model.Assistant
import me.rerere.rikkahub.utils.ImageUtils
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.Instant
import kotlin.math.sqrt
import kotlin.uuid.Uuid

data class MemoryImageSearchHit(
    val asset: MemoryImageAssetEntity,
    val source: MemoryImageSourceEntity,
    val score: Float,
)

data class MemoryImageConsolidationCandidate(
    val imageId: String,
    val description: String,
    val recognizedText: String,
    val sourceKind: String,
    val sourceDate: String,
)

data class MemoryImageRecallAttachment(
    val fileUri: String,
    val imageId: String,
    val memoryId: String,
    val description: String,
    val sourceKind: String,
    val sourceDate: String,
)

data class MemoryImageStatusRow(
    val imageId: String,
    val imageUri: String?,
    val sources: List<String>,
    val status: String,
    val modelName: String?,
    val description: String?,
)

/** Stores local, content-addressed image copies and their separate provenance records. */
class MemoryImageService(
    private val context: Context,
    private val dao: MemoryImageDao,
    private val settingsStore: SettingsStore,
    private val providerManager: ProviderManager,
    private val embeddingService: MemoryEmbeddingService,
    private val appScope: CoroutineScope,
    private val json: Json,
) {
    private val imageRoot = File(context.filesDir, "upload")
    private val processingMutex = Mutex()
    private val batchSize = 4

    init {
        appScope.launch(Dispatchers.IO) {
            dao.resetProcessingAssets()
            rebuildJournalDocumentReferences()
            retryPending()
        }
        appScope.launch(Dispatchers.IO) { runNightlyBatchFlush() }
        appScope.launch(Dispatchers.IO) {
            var previousModelId: Uuid? = null
            settingsStore.settingsFlow.collect { settings ->
                if (settings.ocrModelId != previousModelId) {
                    previousModelId = settings.ocrModelId
                    retryPending()
                }
            }
        }
    }

    suspend fun indexChatMessage(
        assistantId: String,
        conversationId: String,
        message: UIMessage,
        generateEmbeddings: Boolean = true,
    ) {
        val assistantGenerated = message.role == MessageRole.ASSISTANT
        message.parts.filterIsInstance<UIMessagePart.Image>().forEachIndexed { ordinal, part ->
            val generated = part.metadata?.get("generated_image")?.jsonPrimitive?.booleanOrNull == true
            val temporaryToolImage = part.metadata?.get("temporary_tool_image")?.jsonPrimitive?.booleanOrNull == true
            if (!MemoryImagePolicy.shouldIndex(message.role, generated, temporaryToolImage)) return@forEachIndexed
            val bytes = readImageBytes(part.url) ?: return@forEachIndexed
            saveImage(
                bytes = bytes,
                generateEmbeddings = generateEmbeddings,
                source = MemoryImageSourceEntity(
                    id = "chat:$conversationId:${message.id}:$ordinal",
                    imageId = "",
                    sourceKind = MemoryImageSourceEntity.SOURCE_CHAT,
                    ownerId = assistantId,
                    conversationId = conversationId,
                    messageId = message.id.toString(),
                    sourceDate = message.createdAt.date.toString(),
                    imageOrdinal = ordinal,
                    role = if (assistantGenerated) MemoryImageSourceEntity.ROLE_ASSISTANT else MemoryImageSourceEntity.ROLE_USER,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun saveJournalImage(bytes: ByteArray, date: String): JsonElement = withContext(Dispatchers.IO) {
        val sourceDate = normalizeDate(date)
        val asset = storeImage(bytes)
        val sourceId = "journal:${asset.id}:$sourceDate:${Uuid.random()}"
        dao.insertSource(
            MemoryImageSourceEntity(
                id = sourceId,
                imageId = asset.id,
                sourceKind = MemoryImageSourceEntity.SOURCE_JOURNAL,
                ownerId = JOURNAL_OWNER_ID,
                sourceDate = sourceDate,
                imageOrdinal = 0,
                role = MemoryImageSourceEntity.ROLE_USER,
                createdAt = System.currentTimeMillis(),
            )
        )
        if (asset.analysisStatus == MemoryImageAssetEntity.STATUS_READY) {
            buildEmbeddings(asset.id, asset.description.orEmpty(), asset.recognizedText.orEmpty())
        } else {
            enqueue(asset.id)
        }
        buildJsonObject {
            put("id", asset.id)
            put("url", assetUrl(asset.id))
            put("source_id", sourceId)
        }
    }

    suspend fun saveDietImage(bytes: ByteArray): JsonElement = withContext(Dispatchers.IO) {
        val asset = storeImage(bytes)
        if (asset.analysisStatus == MemoryImageAssetEntity.STATUS_READY) {
            buildEmbeddings(asset.id, asset.description.orEmpty(), asset.recognizedText.orEmpty())
        } else {
            enqueue(asset.id)
        }
        buildJsonObject {
            put("id", asset.id)
            put("url", assetUrl(asset.id))
        }
    }

    suspend fun discardUnreferencedDietImage(imageId: String) {
        if (!imageId.matches(Regex("[a-f0-9]{64}"))) return
        removeOrphan(imageId)
    }

    suspend fun removeJournalImage(imageId: String, date: String?, sourceId: String? = null) {
        val sources = dao.getSourcesForImage(imageId).filter {
            it.sourceKind == MemoryImageSourceEntity.SOURCE_JOURNAL &&
                (sourceId != null && it.id == sourceId || sourceId == null && (date == null || it.sourceDate == normalizeDate(date)))
        }
        sources.forEach { dao.deleteSource(it.id) }
        removeOrphan(imageId)
    }

    suspend fun getDocument(collection: String, id: String): JsonElement? =
        dao.getDocument(collection, normalizeDocumentId(collection, id))?.dataJson?.let {
            runCatching { externalDocument(collection, json.parseToJsonElement(it)) }.getOrNull()
        }

    fun observeDocument(collection: String, id: String) =
        dao.observeDocument(collection, normalizeDocumentId(collection, id)).map { row ->
            row?.dataJson?.let {
                runCatching { externalDocument(collection, json.parseToJsonElement(it)) }.getOrNull()
            }
        }.distinctUntilChanged()

    suspend fun setDocument(collection: String, id: String, value: JsonElement) {
        val documentId = normalizeDocumentId(collection, id)
        val dataJson = json.encodeToString(JsonElement.serializer(), normalizeDocument(collection, value))
        dao.upsertDocument(
            JournalDocumentEntity(
                collection = collection,
                documentId = documentId,
                dataJson = dataJson,
                updatedAt = System.currentTimeMillis(),
            )
        )
        syncJournalDocumentReferences(collection, documentId, dataJson)
        if (collection == DIET_IMAGE_DOCUMENTS) syncDietDocumentReferences(documentId, dataJson)
    }

    suspend fun deleteDocument(collection: String, id: String) {
        val documentId = normalizeDocumentId(collection, id)
        dao.deleteDocument(collection, documentId)
        syncJournalDocumentReferences(collection, documentId, "{}")
        if (collection == DIET_IMAGE_DOCUMENTS) syncDietDocumentReferences(documentId, "[]")
    }

    private suspend fun syncJournalDocumentReferences(collection: String, documentId: String, dataJson: String) {
        if (collection !in JOURNAL_IMAGE_DOCUMENTS) return
        val prefix = "journal-ref:$collection:$documentId:"
        val referencedIds = MemoryImagePolicy.referencedJournalImageIds(dataJson)
        val existing = dao.getAllSources().filter {
            it.id.startsWith(prefix) && it.sourceKind in setOf(
                MemoryImageSourceEntity.SOURCE_JOURNAL,
                MemoryImageSourceEntity.SOURCE_JOURNAL_REFERENCE,
            )
        }
        existing.filter { it.imageId !in referencedIds }.forEach { source ->
            dao.deleteSource(source.id)
            removeOrphan(source.imageId)
        }
        referencedIds.forEachIndexed { ordinal, imageId ->
            val asset = dao.getAsset(imageId) ?: return@forEachIndexed
            val referenceId = "$prefix${MemoryImageSourceEntity.SOURCE_JOURNAL_REFERENCE}:$imageId"
            dao.insertSource(
                MemoryImageSourceEntity(
                    id = referenceId,
                    imageId = imageId,
                    sourceKind = MemoryImageSourceEntity.SOURCE_JOURNAL_REFERENCE,
                    ownerId = JOURNAL_OWNER_ID,
                    sourceDate = normalizeDate(documentId),
                    imageOrdinal = ordinal,
                    role = MemoryImageSourceEntity.ROLE_USER,
                    createdAt = System.currentTimeMillis(),
                )
            )
            if (asset.analysisStatus != MemoryImageAssetEntity.STATUS_UNINDEXED && collection != "gens") {
                dao.insertSource(
                    MemoryImageSourceEntity(
                        id = "$prefix${MemoryImageSourceEntity.SOURCE_JOURNAL}:$imageId",
                        imageId = imageId,
                        sourceKind = MemoryImageSourceEntity.SOURCE_JOURNAL,
                        ownerId = JOURNAL_OWNER_ID,
                        sourceDate = normalizeDate(documentId),
                        imageOrdinal = ordinal,
                        role = MemoryImageSourceEntity.ROLE_USER,
                        createdAt = System.currentTimeMillis(),
                    )
                )
                if (asset.analysisStatus == MemoryImageAssetEntity.STATUS_READY) {
                    buildEmbeddings(imageId, asset.description.orEmpty(), asset.recognizedText.orEmpty())
                }
            }
        }
    }

    private suspend fun syncDietDocumentReferences(documentId: String, dataJson: String) {
        val records = runCatching { json.parseToJsonElement(dataJson).jsonArray }.getOrDefault(JsonArray(emptyList()))
        val desired = records.mapNotNull { element ->
            val record = element as? JsonObject ?: return@mapNotNull null
            val recordId = record["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val ids = (record["image_ids"] as? JsonArray).orEmpty().mapNotNull {
                it.jsonPrimitive.contentOrNull?.takeIf { id -> id.matches(Regex("[a-f0-9]{64}")) }
            }
            recordId to ids
        }.toMap()
        val prefix = "diet-ref:$documentId:"
        val existing = dao.getAllSources().filter { it.id.startsWith(prefix) && it.sourceKind == MemoryImageSourceEntity.SOURCE_DIET }
        val desiredSourceIds = desired.flatMap { (recordId, imageIds) ->
            imageIds.distinct().map { imageId -> "$prefix$recordId:$imageId" }
        }.toSet()
        existing.filter { it.id !in desiredSourceIds }.forEach { source ->
            dao.deleteSource(source.id)
            removeOrphan(source.imageId)
        }
        desired.forEach { (recordId, imageIds) ->
            imageIds.distinct().forEachIndexed { ordinal, imageId ->
                if (dao.getAsset(imageId) == null) return@forEachIndexed
                dao.insertSource(
                    MemoryImageSourceEntity(
                        id = "$prefix$recordId:$imageId",
                        imageId = imageId,
                        sourceKind = MemoryImageSourceEntity.SOURCE_DIET,
                        ownerId = DIET_OWNER_ID,
                        sourceDate = normalizeDate(documentId),
                        imageOrdinal = ordinal,
                        role = MemoryImageSourceEntity.ROLE_USER,
                        createdAt = System.currentTimeMillis(),
                    )
                )
            }
        }
    }

    private suspend fun rebuildJournalDocumentReferences() {
        dao.getAllDocuments()
            .forEach { document ->
                if (document.collection in JOURNAL_IMAGE_DOCUMENTS) {
                    syncJournalDocumentReferences(document.collection, document.documentId, document.dataJson)
                } else if (document.collection == DIET_IMAGE_DOCUMENTS) {
                    syncDietDocumentReferences(document.documentId, document.dataJson)
                }
            }
    }

    suspend fun listDocuments(collection: String, preserveDate: Boolean = false): JsonElement {
        val docs = dao.getDocuments(collection)
        return kotlinx.serialization.json.buildJsonArray {
            docs.forEach { doc ->
                    val data = runCatching {
                    val parsed = json.parseToJsonElement(doc.dataJson)
                    if (preserveDate) parsed else externalDocument(collection, parsed)
                }.getOrNull() ?: JsonNull
                add(buildJsonObject {
                    put("id", doc.documentId)
                    put("data", data)
                })
            }
        }
    }

    suspend fun imageBytes(id: String): ByteArray? = withContext(Dispatchers.IO) {
        val asset = dao.getAsset(id) ?: return@withContext null
        val file = File(context.filesDir, asset.relativePath)
        file.takeIf(File::isFile)?.readBytes()
    }

    suspend fun imageFileUri(id: String): String? {
        val asset = dao.getAsset(id) ?: return null
        val file = File(context.filesDir, asset.relativePath)
        return file.takeIf(File::isFile)?.let { Uri.fromFile(it).toString() }
    }

    suspend fun resolveVisibleImageFileUri(imageId: String, assistantId: String): String? {
        val cleanId = imageId.trim().lowercase()
        if (!cleanId.matches(Regex("[a-f0-9]{64}"))) return null
        val asset = dao.getAsset(cleanId) ?: return null
        val visible = dao.getSourcesForImage(cleanId).any {
            MemoryImagePolicy.sourceVisible(it.sourceKind, it.ownerId, assistantId)
        }
        if (!visible) return null
        val file = File(context.filesDir, asset.relativePath)
        return file.takeIf(File::isFile)?.let {
            val raw = it.toURI().toString()
            if (raw.startsWith("file:/") && !raw.startsWith("file:///")) {
                "file:///" + raw.removePrefix("file:/")
            } else raw
        }
    }

    suspend fun indexedImageFiles(): List<File> = dao.getAllAssets()
        .map { File(context.filesDir, it.relativePath) }
        .filter(File::isFile)

    suspend fun consolidationCandidates(assistantId: String, date: String): List<MemoryImageConsolidationCandidate> {
        val day = normalizeDate(date)
        val sources = dao.getSourcesByDate(MemoryImageSourceEntity.SOURCE_CHAT, day)
            .filter { it.ownerId == assistantId } + dao.getSourcesByDate(MemoryImageSourceEntity.SOURCE_JOURNAL, day)
        return sources.distinctBy { it.imageId }.mapNotNull { source ->
            val asset = dao.getAsset(source.imageId) ?: return@mapNotNull null
            if (asset.analysisStatus != MemoryImageAssetEntity.STATUS_READY || asset.description.isNullOrBlank()) return@mapNotNull null
            MemoryImageConsolidationCandidate(asset.id, asset.description, asset.recognizedText.orEmpty(), source.sourceKind, source.sourceDate)
        }
    }

    suspend fun retainForMemory(imageId: String, ownerId: String, memoryId: String) {
        val asset = dao.getAsset(imageId) ?: return
        if (asset.analysisStatus != MemoryImageAssetEntity.STATUS_READY) return
        val hasVisibleSource = dao.getSourcesForImage(imageId).any {
            MemoryImagePolicy.sourceVisible(it.sourceKind, it.ownerId, ownerId)
        }
        if (!hasVisibleSource) return
        dao.insertMemoryLink(
            MemoryImageMemoryLinkEntity(
                imageId = imageId,
                ownerType = MemoryConstants.OWNER_TYPE_ASSISTANT,
                ownerId = ownerId,
                memoryId = memoryId,
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun imagesForMemories(ownerId: String, memoryIds: List<String>, limit: Int = 2): List<MemoryImageRecallAttachment> {
        if (memoryIds.isEmpty()) return emptyList()
        return dao.getMemoryLinks(MemoryConstants.OWNER_TYPE_ASSISTANT, ownerId, memoryIds)
            .distinctBy { it.imageId }
            .mapNotNull { link ->
                val asset = dao.getAsset(link.imageId) ?: return@mapNotNull null
                if (asset.analysisStatus != MemoryImageAssetEntity.STATUS_READY) return@mapNotNull null
                val source = dao.getSourcesForImage(asset.id).firstOrNull {
                    MemoryImagePolicy.sourceVisible(it.sourceKind, it.ownerId, ownerId)
                } ?: return@mapNotNull null
                val fileUri = imageFileUri(asset.id) ?: return@mapNotNull null
                MemoryImageRecallAttachment(fileUri, asset.id, link.memoryId, asset.description.orEmpty(), source.sourceKind, source.sourceDate)
            }.take(limit.coerceIn(0, 20))
    }

    suspend fun exportBackupMetadata(): JsonElement {
        val assets = dao.getAllAssets()
        val sources = dao.getAllSources()
        val documents = dao.getAllDocuments()
        return buildJsonObject {
        put("schema", 1)
        put("assets", kotlinx.serialization.json.buildJsonArray {
            assets.forEach { asset -> add(buildJsonObject {
                put("id", asset.id); put("relative_path", asset.relativePath); put("mime_type", asset.mimeType)
                put("analysis_status", asset.analysisStatus); put("description", asset.description ?: "")
                put("recognized_text", asset.recognizedText ?: ""); put("analysis_model_id", asset.analysisModelId ?: "")
                put("analysis_model_name", asset.analysisModelName ?: ""); put("retained_memory_id", asset.retainedMemoryId ?: "")
                put("created_at", asset.createdAt); put("updated_at", asset.updatedAt)
            }) }
        })
        put("sources", kotlinx.serialization.json.buildJsonArray {
            sources.forEach { source -> add(buildJsonObject {
                put("id", source.id); put("image_id", source.imageId); put("source_kind", source.sourceKind)
                put("owner_id", source.ownerId); put("conversation_id", source.conversationId ?: "")
                put("message_id", source.messageId ?: ""); put("source_date", source.sourceDate)
                put("image_ordinal", source.imageOrdinal); put("role", source.role); put("created_at", source.createdAt)
            }) }
        })
        put("documents", kotlinx.serialization.json.buildJsonArray {
            documents.forEach { document -> add(buildJsonObject {
                put("collection", document.collection); put("document_id", document.documentId)
                put("data_json", document.dataJson); put("updated_at", document.updatedAt)
            }) }
        })
        put("memory_links", kotlinx.serialization.json.buildJsonArray {
            dao.getAllMemoryLinks().forEach { link -> add(buildJsonObject {
                put("image_id", link.imageId); put("owner_type", link.ownerType); put("owner_id", link.ownerId)
                put("memory_id", link.memoryId); put("created_at", link.createdAt)
            }) }
        })
        }
    }

    suspend fun restoreBackupMetadata(data: JsonElement) = withContext(Dispatchers.IO) {
        restoreImageBackupMetadata(data, dao, context.filesDir, json, ::setDocument)
        appScope.launch(Dispatchers.IO) { rebuildMissingEmbeddings() }
    }

    suspend fun asset(id: String): MemoryImageAssetEntity? = dao.getAsset(id)

    suspend fun sourcesForDate(date: String, assistantId: String): JsonElement {
        val normalized = normalizeDate(date)
        val chatSources = dao.getSourcesByDate(MemoryImageSourceEntity.SOURCE_CHAT, normalized)
            .filter { it.ownerId == assistantId }
        val journalSources = dao.getSourcesByDate(MemoryImageSourceEntity.SOURCE_JOURNAL, normalized)
        val dietSources = dao.getSourcesByDate(MemoryImageSourceEntity.SOURCE_DIET, normalized)
        val allSources = chatSources + journalSources + dietSources
        val assets = dao.getAssets(allSources.map { it.imageId }.distinct())
        val byId = assets.associateBy { it.id }
        return buildJsonObject {
            put("date", normalized)
            put("day", normalized)
            put("photos", kotlinx.serialization.json.buildJsonArray {
                allSources.groupBy { it.imageId }.forEach { (imageId, imageSources) ->
                    val asset = byId[imageId] ?: return@forEach
                    val primary = imageSources.maxByOrNull { it.createdAt } ?: return@forEach
                    add(buildJsonObject {
                        put("id", asset.id)
                        put("description", asset.description ?: "")
                        put("text", asset.recognizedText ?: "")
                        put("status", asset.analysisStatus)
                        put("analysis_model", asset.analysisModelName ?: asset.analysisModelId ?: "")
                        put("source", primary.sourceKind.lowercase())
                        put("source_date", primary.sourceDate)
                        put("owner", primary.ownerId)
                        put("message_id", primary.messageId ?: "")
                        put("sources", kotlinx.serialization.json.buildJsonArray {
                            imageSources.distinctBy { it.id }.forEach { source ->
                                add(buildJsonObject {
                                    put("kind", source.sourceKind.lowercase())
                                    put("date", source.sourceDate)
                                    put("conversation_id", source.conversationId ?: "")
                                    put("message_id", source.messageId ?: "")
                                })
                            }
                        })
                        put("url", assetUrl(asset.id))
                        put("src", assetUrl(asset.id))
                    })
                }
            })
            put("chat", kotlinx.serialization.json.JsonArray(emptyList()))
            put("food", JsonNull)
            put("book", kotlinx.serialization.json.JsonArray(emptyList()))
            put("health", kotlinx.serialization.json.JsonArray(emptyList()))
        }
    }

    suspend fun photosByIds(imageIds: List<String>, assistantId: String): JsonElement = buildJsonArray {
        val sourcesByImage = dao.getAllSources()
            .filter { it.imageId in imageIds && MemoryImagePolicy.sourceVisible(it.sourceKind, it.ownerId, assistantId) }
            .groupBy { it.imageId }
        val assets = dao.getAssets(imageIds.distinct()).associateBy { it.id }
        imageIds.distinct().forEach { imageId ->
            val asset = assets[imageId] ?: return@forEach
            val sources = sourcesByImage[imageId].orEmpty()
            if (sources.isEmpty() || imageFileUri(imageId) == null) return@forEach
            val primary = sources.maxByOrNull { it.createdAt } ?: return@forEach
            add(buildJsonObject {
                put("id", asset.id)
                put("description", asset.description ?: "")
                put("text", asset.recognizedText ?: "")
                put("status", asset.analysisStatus)
                put("analysis_model", asset.analysisModelName ?: asset.analysisModelId ?: "")
                put("source", primary.sourceKind.lowercase())
                put("source_date", primary.sourceDate)
                put("src", assetUrl(asset.id))
                put("owner", primary.ownerId)
                put("message_id", primary.messageId ?: "")
                put("sources", buildJsonArray {
                    sources.forEach { source ->
                        add(buildJsonObject {
                            put("kind", source.sourceKind.lowercase())
                            put("date", source.sourceDate)
                            put("conversation_id", source.conversationId ?: "")
                            put("message_id", source.messageId ?: "")
                        })
                    }
                })
                put("url", assetUrl(asset.id))
            })
        }
    }

    suspend fun search(
        query: String,
        assistant: Assistant,
        limit: Int = 5,
    ): List<MemoryImageSearchHit> = withContext(Dispatchers.IO) {
        val settings = settingsStore.settingsFlow.value
        val embeddingModelId = assistant.memoryEmbeddingModelId ?: return@withContext lexicalSearch(query, assistant.id.toString(), limit)
        val model = settings.findModelById(embeddingModelId) ?: return@withContext lexicalSearch(query, assistant.id.toString(), limit)
        val provider = model.findProvider(settings.providers) ?: return@withContext lexicalSearch(query, assistant.id.toString(), limit)
        val queryVector = embeddingService.generateEmbedding(query, model, provider)
            ?: return@withContext lexicalSearch(query, assistant.id.toString(), limit)
        val rows = (dao.getEmbeddings(assistant.id.toString(), provider.id.toString(), model.modelId) +
            dao.getEmbeddings(JOURNAL_OWNER_ID, provider.id.toString(), model.modelId)).distinctBy { it.imageId }
        val visibleSources = rows.mapNotNull { row ->
            val sources = dao.getSourcesForImage(row.imageId).filter { source ->
                MemoryImagePolicy.sourceVisible(source.sourceKind, source.ownerId, assistant.id.toString())
            }
            val source = sources.maxByOrNull { it.createdAt } ?: return@mapNotNull null
            val asset = dao.getAsset(row.imageId) ?: return@mapNotNull null
            Triple(asset, source, cosine(queryVector, row.vectorBlob))
        }
        visibleSources.sortedByDescending { it.third }.take(limit).map { MemoryImageSearchHit(it.first, it.second, it.third) }
            .ifEmpty { lexicalSearch(query, assistant.id.toString(), limit) }
    }

    suspend fun retry(imageId: String) {
        val target = dao.getAsset(imageId)?.takeIf {
            it.analysisStatus == MemoryImageAssetEntity.STATUS_FAILED || it.analysisStatus == MemoryImageAssetEntity.STATUS_PENDING
        } ?: return
        val peers = dao.getPendingAssets(batchSize * 4)
            .filter { it.id != imageId }
            .take(batchSize - 1)
        processBatch(peers + target)
    }

    suspend fun statusesForAssistant(assistantId: String, limit: Int = 100): List<MemoryImageStatusRow> {
        val visibleSources = dao.getAllSources()
            .filter { it.sourceKind == MemoryImageSourceEntity.SOURCE_JOURNAL ||
                (it.sourceKind == MemoryImageSourceEntity.SOURCE_CHAT && (assistantId == "*" || it.ownerId == assistantId)) }
            .sortedWith(compareByDescending<MemoryImageSourceEntity> { it.sourceDate }.thenByDescending { it.createdAt })
        return visibleSources.groupBy { it.imageId }.entries.take(limit.coerceIn(1, 500)).mapNotNull { (imageId, sources) ->
            val asset = dao.getAsset(imageId) ?: return@mapNotNull null
            MemoryImageStatusRow(
                imageId = asset.id,
                imageUri = imageFileUri(asset.id),
                sources = sources.distinctBy { it.id }.map {
                    "${if (it.sourceKind == MemoryImageSourceEntity.SOURCE_JOURNAL) "手账" else "聊天"} · ${it.sourceDate}"
                }.distinct(),
                status = asset.analysisStatus,
                modelName = asset.analysisModelName ?: asset.analysisModelId,
                description = asset.description,
            )
        }
    }

    suspend fun deleteImageIndex(imageId: String) {
        dao.getSourcesForImage(imageId)
            .filter { it.sourceKind != MemoryImageSourceEntity.SOURCE_JOURNAL_REFERENCE }
            .forEach { dao.deleteSource(it.id) }
        dao.deleteMemoryLinks(imageId)
        val now = System.currentTimeMillis()
        dao.retainForMemory(imageId, null, now)
        dao.getAsset(imageId)?.let { asset ->
            dao.upsertAsset(asset.copy(
                analysisStatus = MemoryImageAssetEntity.STATUS_UNINDEXED,
                description = null,
                recognizedText = null,
                analysisModelId = null,
                analysisModelName = null,
                retainedMemoryId = null,
                updatedAt = now,
            ))
        }
        dao.deleteEmbeddings(imageId)
        removeOrphan(imageId)
    }

    suspend fun deleteConversationImages(conversationId: String) {
        val imageIds = dao.getSourcesForConversation(conversationId).map { it.imageId }.distinct()
        dao.deleteConversationSources(conversationId)
        imageIds.forEach { removeOrphan(it) }
    }

    suspend fun deleteMessageImages(conversationId: String, messageId: String) {
        val imageIds = dao.getSourcesForConversation(conversationId)
            .filter { it.messageId == messageId }
            .map { it.imageId }
            .distinct()
        dao.deleteChatSources(conversationId, messageId)
        imageIds.forEach { removeOrphan(it) }
    }

    private suspend fun lexicalSearch(query: String, assistantId: String, limit: Int): List<MemoryImageSearchHit> {
        val words = query.lowercase().split(Regex("\\s+")).filter(String::isNotBlank).toSet()
        val sources = dao.getSources(MemoryImageSourceEntity.SOURCE_CHAT, assistantId) +
            dao.getSources(MemoryImageSourceEntity.SOURCE_JOURNAL, JOURNAL_OWNER_ID) +
            dao.getSources(MemoryImageSourceEntity.SOURCE_DIET, DIET_OWNER_ID)
        return sources.mapNotNull { source ->
            val asset = dao.getAsset(source.imageId) ?: return@mapNotNull null
            if (asset.analysisStatus != MemoryImageAssetEntity.STATUS_READY) return@mapNotNull null
            val caption = "${asset.description.orEmpty()} ${asset.recognizedText.orEmpty()}".lowercase()
            val score = words.count { it in caption }.toFloat() / words.size.coerceAtLeast(1)
            if (score <= 0f) null else MemoryImageSearchHit(asset, source, score)
        }.sortedByDescending { it.score }.take(limit)
    }

    private suspend fun saveImage(
        bytes: ByteArray,
        source: MemoryImageSourceEntity,
        generateEmbeddings: Boolean = true,
    ) = withContext(Dispatchers.IO) {
        val asset = storeImage(bytes)
        dao.insertSource(source.copy(imageId = asset.id))
        if (asset.analysisStatus == MemoryImageAssetEntity.STATUS_READY) {
            if (generateEmbeddings) buildEmbeddings(asset.id, asset.description.orEmpty(), asset.recognizedText.orEmpty())
        } else {
            enqueue(asset.id)
        }
    }

    private suspend fun storeImage(input: ByteArray): MemoryImageAssetEntity {
        imageRoot.mkdirs()
        val bitmap = BitmapFactory.decodeByteArray(input, 0, input.size) ?: error("无法读取图片")
        val compressed = try {
            ImageUtils.compressBitmapForAI(bitmap, maxSize = INDEX_MAX_DIMENSION, quality = INDEX_JPEG_QUALITY)
        } finally {
            bitmap.recycle()
        }
        val id = MemoryImagePolicy.contentId(compressed)
        val file = File(imageRoot, "memory_image_$id.jpg")
        if (!file.exists()) file.writeBytes(compressed)
        val now = System.currentTimeMillis()
        val current = dao.getAsset(id)
        val saved = current?.let { asset ->
            if (asset.analysisStatus == MemoryImageAssetEntity.STATUS_UNINDEXED) {
                asset.copy(
                    analysisStatus = MemoryImageAssetEntity.STATUS_PENDING,
                    description = null,
                    recognizedText = null,
                    analysisModelId = null,
                    analysisModelName = null,
                    updatedAt = now,
                )
            } else asset
        } ?: MemoryImageAssetEntity(
            id = id,
            relativePath = "upload/memory_image_$id.jpg",
            mimeType = "image/jpeg",
            createdAt = now,
            updatedAt = now,
        )
        dao.upsertAsset(saved)
        return saved
    }

    private suspend fun enqueue(imageId: String) {
        appScope.launch(Dispatchers.IO) {
            val pending = dao.getPendingAssets(100).filter {
                it.analysisStatus == MemoryImageAssetEntity.STATUS_PENDING || it.analysisStatus == MemoryImageAssetEntity.STATUS_FAILED
            }
            if (pending.isNotEmpty()) processPendingBatches(forceAll = shouldForcePendingFlush(pending))
        }
    }

    private suspend fun retryPending() {
        val pending = dao.getPendingAssets(100).filter {
            it.analysisStatus == MemoryImageAssetEntity.STATUS_PENDING || it.analysisStatus == MemoryImageAssetEntity.STATUS_FAILED
        }
        if (pending.isNotEmpty()) processPendingBatches(forceAll = shouldForcePendingFlush(pending))
    }

    private fun shouldForcePendingFlush(pending: List<MemoryImageAssetEntity>): Boolean {
        val now = ZonedDateTime.now()
        return now.hour >= 21 || pending.any {
            Instant.ofEpochMilli(it.createdAt).atZone(now.zone).toLocalDate().isBefore(now.toLocalDate())
        }
    }

    suspend fun processPendingImagesNow(imageIds: List<String>) {
        val requested = imageIds.distinct().take(100).mapNotNull { dao.getAsset(it) }
            .filter { it.analysisStatus == MemoryImageAssetEntity.STATUS_PENDING || it.analysisStatus == MemoryImageAssetEntity.STATUS_FAILED }
        requested.chunked(batchSize).forEach { processBatch(it) }
    }

    private suspend fun runNightlyBatchFlush() {
        while (true) {
            val now = ZonedDateTime.now()
            if (now.hour >= 21) processPendingBatches(forceAll = true)
            var nextFlush = now.withHour(21).withMinute(0).withSecond(0).withNano(0)
            if (!nextFlush.isAfter(now)) nextFlush = nextFlush.plusDays(1)
            delay(java.time.Duration.between(now, nextFlush).toMillis().coerceAtLeast(1L))
            processPendingBatches(forceAll = true)
        }
    }

    private suspend fun processPendingBatches(forceAll: Boolean) = processingMutex.withLock {
        var cursorCreatedAt = Long.MIN_VALUE
        var cursorId = ""
        while (true) {
            val batch = dao.getPendingAssetsAfter(cursorCreatedAt, cursorId, batchSize)
            if (batch.isEmpty() || (!forceAll && batch.size < batchSize)) break
            val last = batch.last()
            cursorCreatedAt = last.createdAt
            cursorId = last.id
            processBatchLocked(batch)
        }
    }

    private suspend fun processBatch(batch: List<MemoryImageAssetEntity>) = processingMutex.withLock {
        processBatchLocked(batch)
    }

    private suspend fun processBatchLocked(batch: List<MemoryImageAssetEntity>) = withContext(Dispatchers.IO) {
        val settings = settingsStore.settingsFlow.value
        val model = settings.findModelById(settings.ocrModelId)
        val providerSetting = model?.findProvider(settings.providers)
        if (model == null || providerSetting == null) return@withContext
        val eligible = batch.distinctBy { it.id }.filter {
            it.analysisStatus == MemoryImageAssetEntity.STATUS_PENDING || it.analysisStatus == MemoryImageAssetEntity.STATUS_FAILED
        }
        if (eligible.isEmpty()) return@withContext
        val claimed = eligible.filter {
            dao.claimForProcessing(it.id, model.modelId, model.displayName, System.currentTimeMillis()) > 0
        }
        if (claimed.isEmpty()) return@withContext
        try {
            val parts = buildList {
                claimed.forEachIndexed { index, asset ->
                    val imageFile = File(context.filesDir, asset.relativePath)
                    check(imageFile.isFile) { "本地图片文件缺失: ${asset.id}" }
                    add(UIMessagePart.Text("图片 ${index + 1}，ID=${asset.id}"))
                    add(UIMessagePart.Image(Uri.fromFile(imageFile).toString()))
                }
            }
            val provider = providerManager.getProviderByType(providerSetting)
            val result = provider.generateText(
                providerSetting = providerSetting,
                messages = listOf(
                    UIMessage.system(
                        "请逐张识别用户消息中的图片。只输出 JSON：{\"images\":[{\"id\":\"原样复制图片标签中的ID\",\"description\":\"简洁客观画面描述\",\"text\":\"可辨认文字\"}]}。" +
                            "每张输入图片必须恰好对应一个对象并原样返回 ID；不要猜人物身份、地点或经历。描述区分可见事实与推断。"
                    ),
                    UIMessage(role = MessageRole.USER, parts = parts),
                ),
                params = TextGenerationParams(
                    model = model.copy(inputModalities = (model.inputModalities + Modality.IMAGE).distinct()),
                    customHeaders = model.customHeaders,
                    customBody = model.customBodies,
                ),
            )
            val content = result.choices.firstOrNull()?.message?.toText()?.trim().orEmpty()
            check(content.isNotBlank()) { "识图模型未返回内容" }
            val jsonContent = content.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val rows = json.parseToJsonElement(jsonContent).jsonObject["images"]?.jsonArray.orEmpty()
                .mapNotNull { it as? JsonObject }
                .associateBy { it["id"]?.jsonPrimitive?.contentOrNull.orEmpty() }
            claimed.forEach { asset ->
                val row = rows[asset.id]
                val description = row?.get("description")?.jsonPrimitive?.contentOrNull.orEmpty().trim().take(4000)
                if (description.isBlank()) {
                    dao.updateAnalysis(asset.id, MemoryImageAssetEntity.STATUS_FAILED, null, null, model.modelId, model.displayName, System.currentTimeMillis())
                } else {
                    val recognized = row?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty().trim().take(4000)
                    dao.updateAnalysis(asset.id, MemoryImageAssetEntity.STATUS_READY, description, recognized, model.modelId, model.displayName, System.currentTimeMillis())
                    buildEmbeddings(asset.id, description, recognized)
                }
            }
        } catch (e: Exception) {
            claimed.forEach { asset ->
                dao.updateAnalysis(asset.id, MemoryImageAssetEntity.STATUS_FAILED, null, null, model.modelId, model.displayName, System.currentTimeMillis())
            }
        }
    }

    private suspend fun buildEmbeddings(imageId: String, description: String, recognized: String) {
        val sources = dao.getSourcesForImage(imageId)
        if (sources.isEmpty()) return
        val settings = settingsStore.settingsFlow.value
        val caption = listOf(description, recognized.takeIf(String::isNotBlank)?.let { "可辨文字：$it" })
            .filterNotNull().joinToString("\n")
        val hash = sha256(caption.toByteArray())
        for (ownerId in sources.map { it.ownerId }.distinct()) {
            val assistants = embeddingAssistants(ownerId, settings)
            for (assistant in assistants) {
            val modelId = assistant.memoryEmbeddingModelId ?: continue
            val model = settings.findModelById(modelId) ?: continue
            val provider = model.findProvider(settings.providers) ?: continue
            val existing = dao.getEmbedding(imageId, ownerId, provider.id.toString(), model.modelId)
            if (existing?.captionHash == hash) continue
            val vector = embeddingService.generateEmbedding(caption, model, provider) ?: continue
            dao.upsertEmbedding(
                MemoryImageEmbeddingEntity(
                    id = "imgemb_${imageId}_${ownerId}_${provider.id}_${model.modelId}",
                    imageId = imageId,
                    ownerId = ownerId,
                    embeddingProvider = provider.id.toString(),
                    embeddingModel = model.modelId,
                    dimension = vector.size,
                    captionHash = hash,
                    vectorBlob = floatArrayToBlob(vector),
                    updatedAt = System.currentTimeMillis(),
                )
            )
            }
        }
    }

    private suspend fun rebuildMissingEmbeddings() {
        val settings = settingsStore.settingsFlow.value
        for (asset in dao.getReadyAssets()) {
            val sources = dao.getSourcesForImage(asset.id)
            if (sources.isEmpty()) continue
            val caption = listOf(asset.description, asset.recognizedText?.takeIf(String::isNotBlank)?.let { "可辨文字：$it" })
                .filterNotNull().joinToString("\n")
            if (caption.isBlank()) continue
            for (ownerId in sources.map { it.ownerId }.distinct()) {
                for (assistant in embeddingAssistants(ownerId, settings)) {
                val modelId = assistant.memoryEmbeddingModelId ?: continue
                val model = settings.findModelById(modelId) ?: continue
                val provider = model.findProvider(settings.providers) ?: continue
                val saved = dao.getEmbedding(asset.id, ownerId, provider.id.toString(), model.modelId)
                if (saved == null) buildEmbeddings(asset.id, asset.description.orEmpty(), asset.recognizedText.orEmpty())
                }
            }
        }
    }

    private fun embeddingAssistants(ownerId: String, settings: me.rerere.rikkahub.data.datastore.Settings): List<Assistant> =
        if (ownerId == JOURNAL_OWNER_ID) {
            settings.assistants.filter { it.memoryEmbeddingModelId != null }
                .distinctBy { it.memoryEmbeddingModelId }
                .ifEmpty { listOf(settings.getCurrentAssistant()) }
        } else {
            listOfNotNull(runCatching { settings.getAssistantById(Uuid.parse(ownerId)) }.getOrNull())
        }

    private suspend fun removeOrphan(imageId: String) {
        val asset = dao.getAsset(imageId) ?: return
        if (dao.countSources(imageId) > 0 || dao.countMemoryLinks(imageId) > 0 || asset.retainedMemoryId != null) return
        if (hasDietAiRequestReference(imageId)) return
        if (hasJournalDocumentReference(imageId)) {
            if (asset.analysisStatus != MemoryImageAssetEntity.STATUS_UNINDEXED) {
                dao.upsertAsset(asset.copy(
                    analysisStatus = MemoryImageAssetEntity.STATUS_UNINDEXED,
                    description = null,
                    recognizedText = null,
                    analysisModelId = null,
                    analysisModelName = null,
                    retainedMemoryId = null,
                    updatedAt = System.currentTimeMillis(),
                ))
            }
            dao.deleteEmbeddings(imageId)
            return
        }
        File(context.filesDir, asset.relativePath).delete()
        dao.deleteEmbeddings(imageId)
        dao.deleteAsset(imageId)
    }

    private suspend fun hasJournalDocumentReference(imageId: String): Boolean =
        dao.getAllDocuments().any { document ->
            document.collection in JOURNAL_IMAGE_DOCUMENTS &&
                MemoryImagePolicy.referencedJournalImageIds(document.dataJson).contains(imageId)
        }

    private suspend fun hasDietAiRequestReference(imageId: String): Boolean =
        dao.getDocuments("diet_ai_requests").any { document ->
            val request = runCatching { json.parseToJsonElement(document.dataJson) as? JsonObject }.getOrNull()
            val status = request?.get("status")?.jsonPrimitive?.contentOrNull
            status != "done" && (request?.get("image_ids") as? JsonArray)
                ?.any { it.jsonPrimitive.contentOrNull == imageId } == true
        }

    private fun readImageBytes(url: String): ByteArray? = runCatching {
        when {
            url.startsWith("data:") -> {
                val data = url.substringAfter(',')
                Base64.decode(data, Base64.DEFAULT)
            }
            else -> {
                val imageUri = Uri.parse(url)
                when (imageUri.scheme) {
                    "file" -> File(imageUri.path ?: return null).readBytes()
                    "content" -> context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
                    else -> null
                }
            }
        }
    }.getOrNull()

    private fun normalizeDate(raw: String): String = MemoryImagePolicy.normalizeDate(raw)

    private fun normalizeDocumentId(collection: String, id: String): String =
        if (collection in setOf("page", "day", "gens", "wx")) normalizeDate(id) else id

    private fun normalizeDocument(collection: String, value: JsonElement): JsonElement {
        if (value !is kotlinx.serialization.json.JsonObject) return value
        if (collection != "notes" && collection !in setOf("day", "page", "gens", "wx")) return value
        val day = value["day"]?.jsonPrimitive?.contentOrNull ?: return value
        val normalized = normalizeDate(day)
        return kotlinx.serialization.json.buildJsonObject {
            value.forEach { (key, v) -> put(key, if (key == "day") kotlinx.serialization.json.JsonPrimitive(normalized) else v) }
        }
    }

    private fun externalDocument(collection: String, value: JsonElement): JsonElement {
        if (collection != "notes" || value !is kotlinx.serialization.json.JsonObject) return value
        val day = value["day"]?.jsonPrimitive?.contentOrNull ?: return value
        val displayDay = runCatching { LocalDate.parse(day).let { "${it.monthValue}.${it.dayOfMonth}" } }.getOrDefault(day)
        return kotlinx.serialization.json.buildJsonObject {
            value.forEach { (key, v) -> put(key, if (key == "day") kotlinx.serialization.json.JsonPrimitive(displayDay) else v) }
        }
    }

    private fun assetUrl(id: String) = "https://journal.local/_blob/$id"

    companion object {
        const val JOURNAL_OWNER_ID = "journal"
        const val DIET_OWNER_ID = "diet"
        private val JOURNAL_IMAGE_DOCUMENTS = setOf("day", "page", "gens")
        private const val DIET_IMAGE_DOCUMENTS = "diet_records"
        private const val INDEX_MAX_DIMENSION = 1280
        private const val INDEX_JPEG_QUALITY = 78

        private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it) }

        private fun floatArrayToBlob(values: FloatArray): ByteArray = ByteBuffer
            .allocate(values.size * Float.SIZE_BYTES)
            .order(ByteOrder.LITTLE_ENDIAN)
            .apply { values.forEach(::putFloat) }
            .array()

        private fun cosine(query: FloatArray, blob: ByteArray): Float {
            if (blob.size != query.size * Float.SIZE_BYTES) return 0f
            val buffer = ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN)
            var dot = 0.0
            var queryNorm = 0.0
            var candidateNorm = 0.0
            query.forEach { q ->
                val v = buffer.float
                dot += q * v
                queryNorm += q * q
                candidateNorm += v * v
            }
            val denominator = sqrt(queryNorm) * sqrt(candidateNorm)
            return if (denominator <= 1e-12) 0f else (dot / denominator).toFloat()
        }
    }
}

internal suspend fun restoreImageBackupMetadata(
    data: JsonElement,
    dao: MemoryImageDao,
    filesDir: File,
    json: Json,
    setDocument: suspend (String, String, JsonElement) -> Unit,
) {
    val root = data as? kotlinx.serialization.json.JsonObject ?: return
    val assets = root["assets"] as? kotlinx.serialization.json.JsonArray ?: kotlinx.serialization.json.JsonArray(emptyList())
    for (item in assets) {
        val row = item as? kotlinx.serialization.json.JsonObject ?: continue
        val id = row["id"]?.jsonPrimitive?.contentOrNull ?: continue
        if (!id.matches(Regex("[a-f0-9]{64}"))) continue
        val relativePath = "upload/memory_image_$id.jpg"
        val fileExists = File(filesDir, relativePath).isFile
        dao.upsertAsset(
            MemoryImageAssetEntity(
                id = id,
                relativePath = relativePath,
                mimeType = row["mime_type"]?.jsonPrimitive?.contentOrNull ?: "image/jpeg",
                analysisStatus = if (fileExists) row["analysis_status"]?.jsonPrimitive?.contentOrNull ?: MemoryImageAssetEntity.STATUS_PENDING else MemoryImageAssetEntity.STATUS_FAILED,
                description = if (fileExists) row["description"]?.jsonPrimitive?.contentOrNull else null,
                recognizedText = if (fileExists) row["recognized_text"]?.jsonPrimitive?.contentOrNull else null,
                analysisModelId = row["analysis_model_id"]?.jsonPrimitive?.contentOrNull,
                analysisModelName = row["analysis_model_name"]?.jsonPrimitive?.contentOrNull,
                retainedMemoryId = row["retained_memory_id"]?.jsonPrimitive?.contentOrNull,
                createdAt = row["created_at"]?.jsonPrimitive?.content?.toLongOrNull() ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
            )
        )
        if (!fileExists) dao.deleteEmbeddings(id)
    }
    val sources = root["sources"] as? kotlinx.serialization.json.JsonArray ?: kotlinx.serialization.json.JsonArray(emptyList())
    for (item in sources) {
        val row = item as? kotlinx.serialization.json.JsonObject ?: continue
        val id = row["id"]?.jsonPrimitive?.contentOrNull ?: continue
        val imageId = row["image_id"]?.jsonPrimitive?.contentOrNull ?: continue
        if (dao.getAsset(imageId) == null) continue
        dao.insertSource(
            MemoryImageSourceEntity(
                id = id, imageId = imageId,
                sourceKind = row["source_kind"]?.jsonPrimitive?.contentOrNull ?: MemoryImageSourceEntity.SOURCE_JOURNAL,
                ownerId = row["owner_id"]?.jsonPrimitive?.contentOrNull ?: MemoryImageService.JOURNAL_OWNER_ID,
                conversationId = row["conversation_id"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank),
                messageId = row["message_id"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank),
                sourceDate = row["source_date"]?.jsonPrimitive?.contentOrNull ?: "",
                imageOrdinal = row["image_ordinal"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
                role = row["role"]?.jsonPrimitive?.contentOrNull ?: MemoryImageSourceEntity.ROLE_USER,
                createdAt = row["created_at"]?.jsonPrimitive?.content?.toLongOrNull() ?: System.currentTimeMillis(),
            )
        )
    }
    val documents = root["documents"] as? kotlinx.serialization.json.JsonArray ?: kotlinx.serialization.json.JsonArray(emptyList())
    for (item in documents) {
        val row = item as? kotlinx.serialization.json.JsonObject ?: continue
        val collection = row["collection"]?.jsonPrimitive?.contentOrNull ?: continue
        val id = row["document_id"]?.jsonPrimitive?.contentOrNull ?: continue
        val body = row["data_json"]?.jsonPrimitive?.contentOrNull ?: continue
        setDocument(collection, id, json.parseToJsonElement(body))
    }
    val memoryLinks = root["memory_links"] as? kotlinx.serialization.json.JsonArray ?: kotlinx.serialization.json.JsonArray(emptyList())
    for (item in memoryLinks) {
        val row = item as? kotlinx.serialization.json.JsonObject ?: continue
        val imageId = row["image_id"]?.jsonPrimitive?.contentOrNull ?: continue
        val asset = dao.getAsset(imageId) ?: continue
        if (!File(filesDir, asset.relativePath).isFile) continue
        val ownerId = row["owner_id"]?.jsonPrimitive?.contentOrNull ?: continue
        val memoryId = row["memory_id"]?.jsonPrimitive?.contentOrNull ?: continue
        dao.insertMemoryLink(MemoryImageMemoryLinkEntity(
            imageId = imageId,
            ownerType = row["owner_type"]?.jsonPrimitive?.contentOrNull ?: MemoryConstants.OWNER_TYPE_ASSISTANT,
            ownerId = ownerId,
            memoryId = memoryId,
            createdAt = row["created_at"]?.jsonPrimitive?.content?.toLongOrNull() ?: System.currentTimeMillis(),
        ))
    }
}
