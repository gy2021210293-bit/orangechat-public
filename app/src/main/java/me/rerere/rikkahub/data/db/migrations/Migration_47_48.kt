package me.rerere.rikkahub.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import me.rerere.rikkahub.data.ai.desire.AutonomousToolReplayPolicy

object Migration_47_48 : Migration(47, 48) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE autonomous_wake_state ADD COLUMN uncertain_tool_keys_json TEXT NOT NULL DEFAULT '[]'")

        val keysByAssistant = mutableMapOf<String, MutableSet<String>>()
        db.query("SELECT assistant_id, tool_calls_json FROM autonomous_wake_runs").use { cursor ->
            val assistantIdIndex = cursor.getColumnIndexOrThrow("assistant_id")
            val toolCallsIndex = cursor.getColumnIndexOrThrow("tool_calls_json")
            while (cursor.moveToNext()) {
                val assistantId = cursor.getString(assistantIdIndex)
                val toolCallsJson = cursor.getString(toolCallsIndex)
                val keys = AutonomousToolReplayPolicy.uncertainCallKeys(listOf(toolCallsJson))
                if (keys.isNotEmpty()) keysByAssistant.getOrPut(assistantId) { mutableSetOf() }.addAll(keys)
            }
        }

        keysByAssistant.forEach { (assistantId, keys) ->
            val existingState = db.query(
                "SELECT uncertain_tool_keys_json FROM autonomous_wake_state WHERE assistant_id = ?",
                arrayOf(assistantId),
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            if (existingState == null) {
                db.execSQL(
                    "INSERT INTO autonomous_wake_state " +
                        "(assistant_id, current_item, latest_run_id, uncertain_tool_keys_json, updated_at) " +
                        "VALUES (?, '', '', ?, ?)",
                    arrayOf<Any?>(
                        assistantId,
                        AutonomousToolReplayPolicy.encodeUncertainKeys(keys),
                        System.currentTimeMillis(),
                    ),
                )
            } else {
                val mergedKeys = AutonomousToolReplayPolicy.decodeUncertainKeys(existingState) + keys
                db.execSQL(
                    "UPDATE autonomous_wake_state SET uncertain_tool_keys_json = ? WHERE assistant_id = ?",
                    arrayOf(AutonomousToolReplayPolicy.encodeUncertainKeys(mergedKeys), assistantId),
                )
            }
        }

        db.execSQL("DELETE FROM autonomous_wake_runs")
    }
}
