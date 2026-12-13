/*
 * 橘瓣 OrangeChat
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */
package me.rerere.rikkahub.data.insight

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "insight_dedupe", primaryKeys = ["assistant_id", "dedupe_key"], indices = [Index("created_at")])
data class InsightDedupeEntity(
    @ColumnInfo("assistant_id") val assistantId: String,
    @ColumnInfo("dedupe_key") val dedupeKey: String,
    @ColumnInfo("created_at") val createdAt: Long,
)

@Entity(tableName = "insight_items", indices = [Index("assistant_id"), Index("expires_at"), Index("dedupe_key")])
data class InsightItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("assistant_id") val assistantId: String,
    val batchId: String,
    val title: String,
    val summary: String,
    val source: String,
    val url: String,
    @ColumnInfo("dedupe_key") val dedupeKey: String,
    @ColumnInfo("event_key") val eventKey: String,
    @ColumnInfo("is_novel") val isNovel: Boolean,
    @ColumnInfo("created_at") val createdAt: Long,
    @ColumnInfo("expires_at") val expiresAt: Long,
    @ColumnInfo("delete_at") val deleteAt: Long,
    @ColumnInfo(defaultValue = "''") val hook: String = "",
    @ColumnInfo(defaultValue = "''") val category: String = "",
    @ColumnInfo("source_refs", defaultValue = "''") val sourceRefs: String = "",
    @ColumnInfo("published_at") val publishedAt: Long? = null,
    @ColumnInfo("matched_interests", defaultValue = "''") val matchedInterests: String = "",
    @ColumnInfo("feedback_effect", defaultValue = "''") val feedbackEffect: String = "",
    @ColumnInfo("selection_reason", defaultValue = "''") val selectionReason: String = "",
    @ColumnInfo("curation_mode", defaultValue = "'local'") val curationMode: String = "local",
)

@Entity(tableName = "insight_configs")
data class InsightConfigEntity(
    @PrimaryKey @ColumnInfo("assistant_id") val assistantId: String,
    val keywords: String = "",
    val sources: String = "rss,github,arxiv,xiaohongshu,netease",
    val intervalHours: Int = 12,
    val batchSize: Int = 5,
    @ColumnInfo("last_collected_at") val lastCollectedAt: Long = 0,
    @ColumnInfo("last_error") val lastError: String = "",
    @ColumnInfo("curation_model_id") val curationModelId: String? = null,
    @ColumnInfo("last_run_started_at") val lastRunStartedAt: Long = 0,
    @ColumnInfo("last_run_completed_at") val lastRunCompletedAt: Long = 0,
    @ColumnInfo("last_run_status") val lastRunStatus: String = "",
    @ColumnInfo("last_run_summary") val lastRunSummary: String = "",
    @ColumnInfo("direction_cursor", defaultValue = "0") val directionCursor: Int = 0,
    @ColumnInfo("last_run_plan", defaultValue = "''") val lastRunPlan: String = "",
    @ColumnInfo("pending_event_batch_id", defaultValue = "''") val pendingEventBatchId: String = "",
    @ColumnInfo("last_run_diagnostics", defaultValue = "''") val lastRunDiagnostics: String = "",
    @ColumnInfo("blocked_urls", defaultValue = "''") val blockedUrls: String = "",
    @ColumnInfo("blocked_keywords", defaultValue = "''") val blockedKeywords: String = "",
)

@Entity(tableName = "insight_feedback", indices = [Index("assistant_id"), Index("created_at")])
data class InsightFeedbackEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("assistant_id") val assistantId: String,
    val keyword: String,
    val action: String,
    @ColumnInfo("created_at") val createdAt: Long,
    @ColumnInfo("topic_snapshot", defaultValue = "''") val topicSnapshot: String = "",
    @ColumnInfo("category_snapshot", defaultValue = "''") val categorySnapshot: String = "",
    @ColumnInfo("facts_snapshot", defaultValue = "''") val factsSnapshot: String = "",
    @ColumnInfo("topic_id", defaultValue = "''") val topicId: String = "",
)
