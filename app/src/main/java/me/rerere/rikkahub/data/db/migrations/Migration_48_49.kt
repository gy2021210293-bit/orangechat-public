/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migration_48_49 : Migration(48, 49) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS memory_image_assets (" +
                "id TEXT NOT NULL, relative_path TEXT NOT NULL, mime_type TEXT NOT NULL, " +
                "analysis_status TEXT NOT NULL, description TEXT, recognized_text TEXT, " +
                "analysis_model_id TEXT, analysis_model_name TEXT, retained_memory_id TEXT, " +
                "created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, PRIMARY KEY(id))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_memory_image_assets_analysis_status ON memory_image_assets(analysis_status)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_memory_image_assets_retained_memory_id ON memory_image_assets(retained_memory_id)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS memory_image_sources (" +
                "id TEXT NOT NULL, image_id TEXT NOT NULL, source_kind TEXT NOT NULL, owner_id TEXT NOT NULL, " +
                "conversation_id TEXT, message_id TEXT, source_date TEXT NOT NULL, image_ordinal INTEGER NOT NULL, " +
                "role TEXT NOT NULL, created_at INTEGER NOT NULL, PRIMARY KEY(id))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_memory_image_sources_image_id ON memory_image_sources(image_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_memory_image_sources_source_kind_owner_id_source_date ON memory_image_sources(source_kind, owner_id, source_date)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_memory_image_sources_conversation_id_message_id ON memory_image_sources(conversation_id, message_id)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS memory_image_embeddings (" +
                "id TEXT NOT NULL, image_id TEXT NOT NULL, owner_id TEXT NOT NULL, embedding_provider TEXT NOT NULL, " +
                "embedding_model TEXT NOT NULL, dimension INTEGER NOT NULL, caption_hash TEXT NOT NULL, " +
                "vector_blob BLOB NOT NULL, updated_at INTEGER NOT NULL, PRIMARY KEY(id))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_memory_image_embeddings_image_id ON memory_image_embeddings(image_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_memory_image_embeddings_owner_id_embedding_provider_embedding_model ON memory_image_embeddings(owner_id, embedding_provider, embedding_model)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS journal_documents (" +
                "collection TEXT NOT NULL, document_id TEXT NOT NULL, data_json TEXT NOT NULL, updated_at INTEGER NOT NULL, " +
                "PRIMARY KEY(collection, document_id))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_journal_documents_updated_at ON journal_documents(updated_at)")
    }
}
