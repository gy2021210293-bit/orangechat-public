package me.rerere.rikkahub.data.ai.affect

import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.db.AppDatabase
import me.rerere.rikkahub.data.db.dao.getLatestUserMessageTime
import me.rerere.rikkahub.data.model.Assistant
import java.util.concurrent.ConcurrentHashMap

class AffectiveRepository(private val database: AppDatabase, private val settingsStore: SettingsStore) {
    private val json = Json { ignoreUnknownKeys = true }
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val generations = ConcurrentHashMap<String, Long>()
    private fun lock(id: String) = locks.computeIfAbsent(id) { Mutex() }
    fun generation(assistant: Assistant): Long = generations[assistant.id.toString()] ?: 0L
    fun invalidatePending(assistant: Assistant) { generations.merge(assistant.id.toString(), 1L, Long::plus) }

    // Legacy state JSON also contains lastUserAt. Unknown numerical fields are discarded on the next save.
    private suspend fun read(id: String): CompanionState = database.affectiveDao().get(id)?.let {
        runCatching { json.decodeFromString<CompanionState>(it.stateJson) }.getOrNull()
    } ?: CompanionState()

    private suspend fun save(id: String, state: CompanionState) {
        database.affectiveDao().save(AffectiveStateEntity(id, json.encodeToString(state)))
    }

    suspend fun state(assistant: Assistant): CompanionState? {
        if (!assistant.isCompanionEnabled) return null
        val id = assistant.id.toString()
        return lock(id).withLock { read(id) }
    }

    suspend fun reset(assistant: Assistant) {
        val id = assistant.id.toString()
        invalidatePending(assistant)
        lock(id).withLock {
            database.withTransaction {
                save(id, CompanionState())
                database.affectiveDao().clearReceipts(id)
            }
        }
    }

    suspend fun onUserMessage(
        assistant: Assistant,
        messageId: String,
        text: String,
        now: Long = System.currentTimeMillis(),
        generation: Long = generation(assistant),
        classify: suspend () -> JevEventClassifier.Result? = { null },
    ) {
        if (!assistant.isCompanionEnabled) return
        val id = assistant.id.toString()
        lock(id).withLock {
            if (generation != generation(assistant)) return@withLock
            if (settingsStore.settingsFlow.value.assistants.none { it.id == assistant.id && it.isCompanionEnabled }) return@withLock
            val result = classify()
            if (generation != generation(assistant)) return@withLock
            database.withTransaction {
                if (database.affectiveDao().claim(AffectiveEventReceiptEntity(id, "user:$messageId", now)) == -1L) return@withTransaction
                val current = read(id)
                val event = if (result != null) {
                    result.event
                } else {
                    CompanionSentinel.classify(text)
                }
                val next = CompanionSentinel.onMessage(current, text, event, maxOf(now, current.lastUserAt))
                    .copy(lastMessageId = messageId)
                val snapshots = (current.messageSnapshots + (messageId to CompanionSentinel.snapshot(next)))
                    .entries.toList().takeLast(64).associate { it.key to it.value }
                save(id, next.copy(messageSnapshots = snapshots))
            }
        }
    }

    suspend fun context(assistant: Assistant, userName: String, messageId: String?, now: Long = System.currentTimeMillis()): String {
        val current = state(assistant) ?: return ""
        if (messageId == null) return ""
        val turn = CompanionSentinel.stateForMessage(current, messageId)
        return CompanionSentinel.buildContext(assistant, turn, userName, now, lastUserMessageAt(assistant))
    }

    suspend fun lastUserMessageAt(assistant: Assistant): Long {
        val timestamp = database.messageNodeDao().getLatestUserMessageTime(assistant.id.toString()) ?: return 0L
        return runCatching { LocalDateTime.parse(timestamp).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds() }
            .getOrDefault(0L)
    }

    suspend fun wakeContext(assistant: Assistant, userName: String, now: Long = System.currentTimeMillis()): String {
        val current = state(assistant) ?: return ""
        return CompanionSentinel.buildContext(assistant, current, userName, now, lastUserMessageAt(assistant))
    }

    suspend fun onAssistantReply(assistant: Assistant, messageId: String) {
        if (!assistant.isCompanionEnabled) return
        val id = assistant.id.toString()
        lock(id).withLock {
            val current = read(id)
            if (current.lastMessageId == messageId && current.conflictPhase != CompanionConflictPhase.NONE) {
                save(id, current.copy(phaseReplyDelivered = true))
            }
        }
    }

}
