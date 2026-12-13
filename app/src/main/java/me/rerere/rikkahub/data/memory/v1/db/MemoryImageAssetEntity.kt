/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.memory.v1.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "memory_image_assets",
    indices = [Index(value = ["analysis_status"]), Index(value = ["retained_memory_id"])],
)
data class MemoryImageAssetEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("relative_path") val relativePath: String,
    @ColumnInfo("mime_type") val mimeType: String,
    @ColumnInfo("analysis_status") val analysisStatus: String = STATUS_PENDING,
    @ColumnInfo("description") val description: String? = null,
    @ColumnInfo("recognized_text") val recognizedText: String? = null,
    @ColumnInfo("analysis_model_id") val analysisModelId: String? = null,
    @ColumnInfo("analysis_model_name") val analysisModelName: String? = null,
    @ColumnInfo("retained_memory_id") val retainedMemoryId: String? = null,
    @ColumnInfo("created_at") val createdAt: Long,
    @ColumnInfo("updated_at") val updatedAt: Long,
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_PROCESSING = "PROCESSING"
        const val STATUS_READY = "READY"
        const val STATUS_FAILED = "FAILED"
        const val STATUS_UNINDEXED = "UNINDEXED"
    }
}

@Entity(
    tableName = "memory_image_sources",
    indices = [
        Index(value = ["image_id"]),
        Index(value = ["source_kind", "owner_id", "source_date"]),
        Index(value = ["conversation_id", "message_id"]),
    ],
)
data class MemoryImageSourceEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("image_id") val imageId: String,
    @ColumnInfo("source_kind") val sourceKind: String,
    @ColumnInfo("owner_id") val ownerId: String,
    @ColumnInfo("conversation_id") val conversationId: String? = null,
    @ColumnInfo("message_id") val messageId: String? = null,
    @ColumnInfo("source_date") val sourceDate: String,
    @ColumnInfo("image_ordinal") val imageOrdinal: Int,
    @ColumnInfo("role") val role: String,
    @ColumnInfo("created_at") val createdAt: Long,
) {
    companion object {
        const val SOURCE_CHAT = "CHAT"
        const val SOURCE_JOURNAL = "JOURNAL"
        const val SOURCE_JOURNAL_REFERENCE = "JOURNAL_REFERENCE"
        const val SOURCE_DIET = "DIET"
        const val ROLE_USER = "USER"
        const val ROLE_ASSISTANT = "ASSISTANT"
    }
}

@Entity(
    tableName = "memory_image_embeddings",
    indices = [Index(value = ["image_id"]), Index(value = ["owner_id", "embedding_provider", "embedding_model"])],
)
data class MemoryImageEmbeddingEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("image_id") val imageId: String,
    @ColumnInfo("owner_id") val ownerId: String,
    @ColumnInfo("embedding_provider") val embeddingProvider: String,
    @ColumnInfo("embedding_model") val embeddingModel: String,
    @ColumnInfo("dimension") val dimension: Int,
    @ColumnInfo("caption_hash") val captionHash: String,
    @ColumnInfo("vector_blob") val vectorBlob: ByteArray,
    @ColumnInfo("updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "memory_image_memory_links",
    primaryKeys = ["image_id", "owner_type", "owner_id", "memory_id"],
    indices = [Index(value = ["owner_type", "owner_id", "memory_id"])],
)
data class MemoryImageMemoryLinkEntity(
    @ColumnInfo("image_id") val imageId: String,
    @ColumnInfo("owner_type") val ownerType: String,
    @ColumnInfo("owner_id") val ownerId: String,
    @ColumnInfo("memory_id") val memoryId: String,
    @ColumnInfo("created_at") val createdAt: Long,
)

@Entity(
    tableName = "journal_documents",
    primaryKeys = ["collection", "document_id"],
    indices = [Index(value = ["updated_at"])],
)
data class JournalDocumentEntity(
    val collection: String,
    @ColumnInfo("document_id") val documentId: String,
    @ColumnInfo("data_json") val dataJson: String,
    @ColumnInfo("updated_at") val updatedAt: Long,
)
