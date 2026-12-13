/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.memory.v1.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryImageDao {
    @Query("SELECT * FROM memory_image_assets WHERE id = :id LIMIT 1")
    suspend fun getAsset(id: String): MemoryImageAssetEntity?

    @Query("SELECT * FROM memory_image_assets WHERE analysis_status IN ('PENDING', 'FAILED') ORDER BY created_at LIMIT :limit")
    suspend fun getPendingAssets(limit: Int): List<MemoryImageAssetEntity>

    @Query("SELECT * FROM memory_image_assets WHERE analysis_status IN ('PENDING', 'FAILED') AND (created_at > :afterCreatedAt OR (created_at = :afterCreatedAt AND id > :afterId)) ORDER BY created_at, id LIMIT :limit")
    suspend fun getPendingAssetsAfter(afterCreatedAt: Long, afterId: String, limit: Int): List<MemoryImageAssetEntity>

    @Query("UPDATE memory_image_assets SET analysis_status = 'PENDING' WHERE analysis_status = 'PROCESSING'")
    suspend fun resetProcessingAssets()

    @Query("UPDATE memory_image_assets SET analysis_status = 'PROCESSING', description = NULL, recognized_text = NULL, analysis_model_id = :modelId, analysis_model_name = :modelName, updated_at = :updatedAt WHERE id = :id AND analysis_status IN ('PENDING', 'FAILED')")
    suspend fun claimForProcessing(id: String, modelId: String, modelName: String, updatedAt: Long): Int

    @Query("SELECT * FROM memory_image_assets WHERE retained_memory_id = :memoryId")
    suspend fun getAssetsForMemory(memoryId: String): List<MemoryImageAssetEntity>

    @Query("SELECT * FROM memory_image_assets WHERE id IN (:ids)")
    suspend fun getAssets(ids: List<String>): List<MemoryImageAssetEntity>

    @Query("SELECT * FROM memory_image_assets WHERE analysis_status = 'READY'")
    suspend fun getReadyAssets(): List<MemoryImageAssetEntity>

    @Query("SELECT * FROM memory_image_assets")
    suspend fun getAllAssets(): List<MemoryImageAssetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAsset(asset: MemoryImageAssetEntity)

    @Query("UPDATE memory_image_assets SET analysis_status = :status, description = :description, recognized_text = :recognizedText, analysis_model_id = :modelId, analysis_model_name = :modelName, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateAnalysis(
        id: String,
        status: String,
        description: String?,
        recognizedText: String?,
        modelId: String?,
        modelName: String?,
        updatedAt: Long,
    )

    @Query("UPDATE memory_image_assets SET retained_memory_id = :memoryId, updated_at = :updatedAt WHERE id = :imageId")
    suspend fun retainForMemory(imageId: String, memoryId: String?, updatedAt: Long)

    @Query("SELECT * FROM memory_image_sources WHERE id = :id LIMIT 1")
    suspend fun getSource(id: String): MemoryImageSourceEntity?

    @Query("SELECT * FROM memory_image_sources WHERE source_kind = :kind AND owner_id = :ownerId AND source_date = :date ORDER BY created_at, image_ordinal")
    suspend fun getSourcesForDate(kind: String, ownerId: String, date: String): List<MemoryImageSourceEntity>

    @Query("SELECT * FROM memory_image_sources WHERE source_kind = :kind AND owner_id = :ownerId AND source_date = :date ORDER BY created_at, image_ordinal")
    fun observeSourcesForDate(kind: String, ownerId: String, date: String): Flow<List<MemoryImageSourceEntity>>

    @Query("SELECT * FROM memory_image_sources WHERE image_id = :imageId")
    suspend fun getSourcesForImage(imageId: String): List<MemoryImageSourceEntity>

    @Query("SELECT * FROM memory_image_sources WHERE conversation_id = :conversationId")
    suspend fun getSourcesForConversation(conversationId: String): List<MemoryImageSourceEntity>

    @Query("SELECT * FROM memory_image_sources WHERE source_kind = :kind AND source_date = :date ORDER BY created_at, image_ordinal")
    suspend fun getSourcesByDate(kind: String, date: String): List<MemoryImageSourceEntity>

    @Query("SELECT * FROM memory_image_sources WHERE source_kind = :kind AND owner_id = :ownerId ORDER BY source_date, created_at")
    suspend fun getSources(kind: String, ownerId: String): List<MemoryImageSourceEntity>

    @Query("SELECT * FROM memory_image_sources ORDER BY source_date, created_at")
    suspend fun getAllSources(): List<MemoryImageSourceEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSource(source: MemoryImageSourceEntity): Long

    @Query("DELETE FROM memory_image_sources WHERE id = :id")
    suspend fun deleteSource(id: String)

    @Query("DELETE FROM memory_image_sources WHERE conversation_id = :conversationId AND message_id = :messageId")
    suspend fun deleteChatSources(conversationId: String, messageId: String)

    @Query("DELETE FROM memory_image_sources WHERE conversation_id = :conversationId")
    suspend fun deleteConversationSources(conversationId: String)

    @Query("SELECT COUNT(*) FROM memory_image_sources WHERE image_id = :imageId")
    suspend fun countSources(imageId: String): Int

    @Query("SELECT * FROM memory_image_embeddings WHERE image_id = :imageId AND owner_id = :ownerId AND embedding_provider = :provider AND embedding_model = :model LIMIT 1")
    suspend fun getEmbedding(imageId: String, ownerId: String, provider: String, model: String): MemoryImageEmbeddingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmbedding(embedding: MemoryImageEmbeddingEntity)

    @Query("SELECT * FROM memory_image_embeddings WHERE owner_id = :ownerId AND embedding_provider = :provider AND embedding_model = :model")
    suspend fun getEmbeddings(ownerId: String, provider: String, model: String): List<MemoryImageEmbeddingEntity>

    @Query("DELETE FROM memory_image_embeddings WHERE image_id = :imageId")
    suspend fun deleteEmbeddings(imageId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMemoryLink(link: MemoryImageMemoryLinkEntity)

    @Query("SELECT * FROM memory_image_memory_links WHERE owner_type = :ownerType AND owner_id = :ownerId AND memory_id IN (:memoryIds)")
    suspend fun getMemoryLinks(ownerType: String, ownerId: String, memoryIds: List<String>): List<MemoryImageMemoryLinkEntity>

    @Query("SELECT COUNT(*) FROM memory_image_memory_links WHERE image_id = :imageId")
    suspend fun countMemoryLinks(imageId: String): Int

    @Query("DELETE FROM memory_image_memory_links WHERE image_id = :imageId")
    suspend fun deleteMemoryLinks(imageId: String)

    @Query("SELECT * FROM memory_image_memory_links ORDER BY created_at")
    suspend fun getAllMemoryLinks(): List<MemoryImageMemoryLinkEntity>

    @Query("SELECT * FROM memory_image_memory_links WHERE memory_id = :memoryId")
    suspend fun getMemoryLinksForMemory(memoryId: String): List<MemoryImageMemoryLinkEntity>

    @Query("DELETE FROM memory_image_memory_links WHERE owner_type = :ownerType AND owner_id = :ownerId AND memory_id = :memoryId")
    suspend fun deleteMemoryLinks(ownerType: String, ownerId: String, memoryId: String)

    @Query("DELETE FROM memory_image_memory_links WHERE memory_id = :memoryId")
    suspend fun deleteMemoryLinksForMemory(memoryId: String)

    @Query("DELETE FROM memory_image_assets WHERE id = :id")
    suspend fun deleteAsset(id: String)

    @Query("SELECT * FROM journal_documents WHERE collection = :collection AND document_id = :documentId LIMIT 1")
    suspend fun getDocument(collection: String, documentId: String): JournalDocumentEntity?

    @Query("SELECT * FROM journal_documents WHERE collection = :collection AND document_id = :documentId LIMIT 1")
    fun observeDocument(collection: String, documentId: String): Flow<JournalDocumentEntity?>

    @Query("SELECT * FROM journal_documents WHERE collection = :collection ORDER BY document_id")
    suspend fun getDocuments(collection: String): List<JournalDocumentEntity>

    @Query("SELECT * FROM journal_documents ORDER BY collection, document_id")
    suspend fun getAllDocuments(): List<JournalDocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(document: JournalDocumentEntity)

    @Query("DELETE FROM journal_documents WHERE collection = :collection AND document_id = :documentId")
    suspend fun deleteDocument(collection: String, documentId: String)
}
