package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migration_46_47 : Migration(46, 47) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE autonomous_wake_items ADD COLUMN recurrence_type TEXT NOT NULL DEFAULT 'none'")
        db.execSQL("ALTER TABLE autonomous_wake_items ADD COLUMN recurrence_day_of_week INTEGER")
        db.execSQL("ALTER TABLE autonomous_wake_items ADD COLUMN recurrence_time TEXT")
    }
}
