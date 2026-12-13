package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val Migration_60_61 = object : Migration(60, 61) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE insight_configs ADD COLUMN blocked_urls TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE insight_configs ADD COLUMN blocked_keywords TEXT NOT NULL DEFAULT ''")
    }
}
