package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migration_52_53 : Migration(52, 53) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE autonomous_wake_plans ADD COLUMN requested_autonomous_at INTEGER")
        db.execSQL("ALTER TABLE autonomous_wake_plans ADD COLUMN user_not_before_at INTEGER")
    }
}
