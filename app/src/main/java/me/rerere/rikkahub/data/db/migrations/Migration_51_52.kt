package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migration_51_52 : Migration(51, 52) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE memory_consolidation_runs ADD COLUMN error_message TEXT")
        db.execSQL("ALTER TABLE memory_consolidation_runs ADD COLUMN failure_stage TEXT")
        db.execSQL("ALTER TABLE memory_consolidation_runs ADD COLUMN failure_batch INTEGER")
        db.execSQL("ALTER TABLE memory_consolidation_runs ADD COLUMN retry_count INTEGER NOT NULL DEFAULT 0")
    }
}
