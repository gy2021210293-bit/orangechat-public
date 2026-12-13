package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val Migration_54_55 = object : Migration(54, 55) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS insight_items (id TEXT NOT NULL PRIMARY KEY, assistant_id TEXT NOT NULL, batchId TEXT NOT NULL, title TEXT NOT NULL, summary TEXT NOT NULL, source TEXT NOT NULL, url TEXT NOT NULL, dedupe_key TEXT NOT NULL, event_key TEXT NOT NULL, is_novel INTEGER NOT NULL, created_at INTEGER NOT NULL, expires_at INTEGER NOT NULL, delete_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_insight_items_assistant_id ON insight_items(assistant_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_insight_items_expires_at ON insight_items(expires_at)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_insight_items_dedupe_key ON insight_items(dedupe_key)")
        db.execSQL("CREATE TABLE IF NOT EXISTS insight_configs (assistant_id TEXT NOT NULL PRIMARY KEY, keywords TEXT NOT NULL, sources TEXT NOT NULL, intervalHours INTEGER NOT NULL, batchSize INTEGER NOT NULL, last_collected_at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS insight_feedback (id TEXT NOT NULL PRIMARY KEY, assistant_id TEXT NOT NULL, keyword TEXT NOT NULL, action TEXT NOT NULL, created_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_insight_feedback_assistant_id ON insight_feedback(assistant_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_insight_feedback_created_at ON insight_feedback(created_at)")
    }
}
