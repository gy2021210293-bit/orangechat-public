/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.memory.v1

import me.rerere.ai.core.MessageRole
import me.rerere.rikkahub.data.memory.v1.db.MemoryImageSourceEntity
import java.security.MessageDigest
import java.time.LocalDate

internal object MemoryImagePolicy {
    fun shouldIndex(role: MessageRole, generatedImage: Boolean, temporaryToolImage: Boolean): Boolean {
        if (temporaryToolImage) return false
        return when (role) {
            MessageRole.USER -> true
            MessageRole.ASSISTANT -> generatedImage
            else -> false
        }
    }

    fun sourceVisible(sourceKind: String, sourceOwnerId: String, assistantId: String): Boolean =
        sourceKind == MemoryImageSourceEntity.SOURCE_JOURNAL ||
            sourceKind == MemoryImageSourceEntity.SOURCE_DIET ||
            (sourceKind == MemoryImageSourceEntity.SOURCE_CHAT && sourceOwnerId == assistantId)

    fun contentId(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    fun referencedJournalImageIds(documentJson: String): Set<String> =
        Regex("/_blob/([a-f0-9]{64})")
            .findAll(documentJson)
            .map { it.groupValues[1] }
            .toSet()

    fun normalizeDate(raw: String, today: LocalDate = LocalDate.now()): String {
        val clean = raw.trim()
        if (runCatching { LocalDate.parse(clean) }.isSuccess) return clean
        val parts = clean.split('.')
        if (parts.size == 2) {
            val month = parts[0].toIntOrNull() ?: return clean
            val day = parts[1].toIntOrNull() ?: return clean
            val year = if (month > today.monthValue) today.year - 1 else today.year
            return runCatching { LocalDate.of(year, month, day).toString() }.getOrDefault(clean)
        }
        return clean
    }
}
