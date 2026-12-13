package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val Migration_63_64 = object : Migration(63, 64) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE ConversationEntity ADD COLUMN workspace_id TEXT")
        db.execSQL("ALTER TABLE ConversationEntity ADD COLUMN workspace_cwd TEXT")
    }
}
