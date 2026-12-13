/* 橘瓣 OrangeChat */
package me.rerere.rikkahub.data.insight

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface InsightDao {
    @Query("SELECT * FROM insight_items WHERE assistant_id = :assistantId AND delete_at > :now ORDER BY created_at DESC")
    fun observeItems(assistantId: String, now: Long): Flow<List<InsightItemEntity>>

    @Query("SELECT * FROM insight_items WHERE assistant_id = :assistantId AND expires_at > :now ORDER BY created_at DESC")
    suspend fun getActiveItems(assistantId: String, now: Long): List<InsightItemEntity>

    @Query("SELECT * FROM insight_items WHERE assistant_id = :assistantId AND delete_at > :now ORDER BY created_at DESC")
    suspend fun getRetainedItems(assistantId: String, now: Long): List<InsightItemEntity>

    @Query("SELECT * FROM insight_items WHERE assistant_id = :assistantId AND batchId = :batchId ORDER BY created_at")
    suspend fun getBatch(assistantId: String, batchId: String): List<InsightItemEntity>

    @Query("SELECT * FROM insight_items WHERE assistant_id = :assistantId AND id = :itemId")
    suspend fun getItem(assistantId: String, itemId: String): InsightItemEntity?

    @Query("DELETE FROM insight_items WHERE assistant_id = :assistantId AND id = :itemId")
    suspend fun deleteItem(assistantId: String, itemId: String)

    @androidx.room.Transaction
    suspend fun removeItem(assistantId: String, itemId: String) {
        val item = getItem(assistantId, itemId) ?: return
        insertDedupeKeys(listOf(InsightDedupeEntity(assistantId, item.dedupeKey, item.createdAt)))
        deleteFeedback(assistantId, itemId)
        deleteItem(assistantId, itemId)
    }

    @Query("SELECT COUNT(DISTINCT batchId) FROM insight_items WHERE assistant_id = :assistantId AND expires_at > :now")
    suspend fun activeBatchCount(assistantId: String, now: Long): Int

    @Query("SELECT dedupe_key FROM insight_items WHERE assistant_id = :assistantId AND delete_at > :now")
    suspend fun getDedupeKeys(assistantId: String, now: Long): List<String>

    @Query("SELECT dedupe_key FROM insight_dedupe WHERE assistant_id = :assistantId")
    suspend fun getPersistentDedupeKeys(assistantId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDedupeKeys(keys: List<InsightDedupeEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItems(items: List<InsightItemEntity>): List<Long>

    @androidx.room.Transaction
    suspend fun publishBatch(items: List<InsightItemEntity>, keys: List<InsightDedupeEntity>) {
        insertItems(items)
        insertDedupeKeys(keys)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveConfig(config: InsightConfigEntity)

    @Query("SELECT * FROM insight_configs WHERE assistant_id = :assistantId")
    fun observeConfig(assistantId: String): Flow<InsightConfigEntity?>

    @Query("SELECT * FROM insight_configs WHERE assistant_id = :assistantId")
    suspend fun getConfig(assistantId: String): InsightConfigEntity?

    @Query("UPDATE insight_configs SET last_collected_at = :time WHERE assistant_id = :assistantId")
    suspend fun setLastCollected(assistantId: String, time: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFeedback(feedback: InsightFeedbackEntity)

    @Query("SELECT * FROM insight_feedback WHERE assistant_id = :assistantId ORDER BY created_at DESC LIMIT 200")
    suspend fun getFeedback(assistantId: String): List<InsightFeedbackEntity>

    @Query("SELECT * FROM insight_feedback WHERE assistant_id = :assistantId ORDER BY created_at DESC LIMIT 200")
    fun observeFeedback(assistantId: String): Flow<List<InsightFeedbackEntity>>

    @Query("DELETE FROM insight_feedback WHERE assistant_id = :assistantId AND (keyword = :keyword OR topic_id = :keyword)")
    suspend fun deleteFeedback(assistantId: String, keyword: String)

    @androidx.room.Transaction
    suspend fun replaceFeedback(entry: InsightFeedbackEntity) {
        if (entry.topicId.isNotBlank() && getItem(entry.assistantId, entry.topicId) == null) return
        deleteFeedback(entry.assistantId, entry.topicId.ifBlank { entry.keyword })
        addFeedback(entry)
    }

    @Query("DELETE FROM insight_items WHERE delete_at <= :now")
    suspend fun deleteExpired(now: Long)
}
