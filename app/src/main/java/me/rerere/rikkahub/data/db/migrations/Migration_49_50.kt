/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migration_49_50 : Migration(49, 50) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS memory_image_memory_links (" +
                "image_id TEXT NOT NULL, owner_type TEXT NOT NULL, owner_id TEXT NOT NULL, memory_id TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL, PRIMARY KEY(image_id, owner_type, owner_id, memory_id))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_memory_image_memory_links_owner_type_owner_id_memory_id ON memory_image_memory_links(owner_type, owner_id, memory_id)")
    }
}
