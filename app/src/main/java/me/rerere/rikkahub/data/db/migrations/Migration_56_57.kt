package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val Migration_56_57 = object : Migration(56, 57) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS insight_dedupe (assistant_id TEXT NOT NULL, dedupe_key TEXT NOT NULL, created_at INTEGER NOT NULL, PRIMARY KEY(assistant_id, dedupe_key))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_insight_dedupe_created_at ON insight_dedupe(created_at)")
        db.execSQL("INSERT OR IGNORE INTO insight_dedupe (assistant_id, dedupe_key, created_at) SELECT assistant_id, dedupe_key, created_at FROM insight_items")
    }
}
