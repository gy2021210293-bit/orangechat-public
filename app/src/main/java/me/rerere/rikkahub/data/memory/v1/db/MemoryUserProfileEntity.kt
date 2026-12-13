package me.rerere.rikkahub.data.memory.v1.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memory_user_profiles")
data class MemoryUserProfileEntity(
    @PrimaryKey @ColumnInfo(name = "owner_id") val ownerId: String,
    val content: String,
    val revision: Int,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "updated_by") val updatedBy: String,
    @ColumnInfo(name = "source_message_ids_json") val sourceMessageIdsJson: String = "[]",
    @ColumnInfo(name = "source_card_ids_json") val sourceCardIdsJson: String = "[]",
    @ColumnInfo(name = "pending_content") val pendingContent: String? = null,
    @ColumnInfo(name = "pending_source_message_ids_json") val pendingSourceMessageIdsJson: String = "[]",
    @ColumnInfo(name = "pending_source_card_ids_json") val pendingSourceCardIdsJson: String = "[]",
)
