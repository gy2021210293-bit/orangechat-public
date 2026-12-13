package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val Migration_58_59 = object : Migration(58, 59) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE insight_configs ADD COLUMN last_run_started_at INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE insight_configs ADD COLUMN last_run_completed_at INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE insight_configs ADD COLUMN last_run_status TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_configs ADD COLUMN last_run_summary TEXT NOT NULL DEFAULT ''")
    }
}
