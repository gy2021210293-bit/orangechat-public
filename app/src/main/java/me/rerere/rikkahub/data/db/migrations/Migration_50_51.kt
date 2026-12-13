package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migration_50_51 : Migration(50, 51) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS memory_user_profiles (owner_id TEXT NOT NULL PRIMARY KEY, content TEXT NOT NULL, revision INTEGER NOT NULL, updated_at INTEGER NOT NULL, updated_by TEXT NOT NULL, source_message_ids_json TEXT NOT NULL, source_card_ids_json TEXT NOT NULL, pending_content TEXT, pending_source_message_ids_json TEXT NOT NULL, pending_source_card_ids_json TEXT NOT NULL)")
    }
}
