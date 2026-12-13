package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val Migration_59_60 = object : Migration(59, 60) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE insight_items ADD COLUMN hook TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_items ADD COLUMN category TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_items ADD COLUMN source_refs TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_items ADD COLUMN published_at INTEGER")
        db.execSQL("ALTER TABLE insight_items ADD COLUMN matched_interests TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_items ADD COLUMN feedback_effect TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_items ADD COLUMN selection_reason TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_items ADD COLUMN curation_mode TEXT NOT NULL DEFAULT 'local'")
        db.execSQL("ALTER TABLE insight_configs ADD COLUMN direction_cursor INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE insight_configs ADD COLUMN last_run_plan TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_configs ADD COLUMN pending_event_batch_id TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_configs ADD COLUMN last_run_diagnostics TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_feedback ADD COLUMN topic_snapshot TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_feedback ADD COLUMN category_snapshot TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_feedback ADD COLUMN facts_snapshot TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_feedback ADD COLUMN topic_id TEXT NOT NULL DEFAULT ''")
    }
}
