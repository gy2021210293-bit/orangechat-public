package me.rerere.rikkahub.data.memory.v1

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import me.rerere.rikkahub.data.ai.userPromptName
import me.rerere.rikkahub.data.memory.v1.db.MemoryCardEntity

@Serializable
data class ProfileSourceReferences(
    val verified: List<String> = emptyList(),
    val unverified: List<String> = emptyList(),
)

object ProfileSourceReferencesJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(jsonStr: String?): ProfileSourceReferences {
        if (jsonStr.isNullOrBlank() || jsonStr == "[]") return ProfileSourceReferences()
        return try {
            json.decodeFromString<ProfileSourceReferences>(jsonStr)
        } catch (e: Exception) {
            try {
                val list = json.decodeFromString<List<String>>(jsonStr)
                ProfileSourceReferences(verified = list)
            } catch (e2: Exception) {
                ProfileSourceReferences()
            }
        }
    }

    fun encode(refs: ProfileSourceReferences): String = json.encodeToString(refs)
}

@Serializable
data class ProfileDraftSaveMetadata(
    val sourceMessageRefsJson: String? = null,
    val sourceCardRefsJson: String? = null,
)

object ProfileDraftMetadataJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(jsonStr: String?): ProfileDraftSaveMetadata {
        if (jsonStr.isNullOrBlank()) return ProfileDraftSaveMetadata()
        return try {
            json.decodeFromString<ProfileDraftSaveMetadata>(jsonStr)
        } catch (e: Exception) {
            ProfileDraftSaveMetadata()
        }
    }

    fun encode(data: ProfileDraftSaveMetadata): String = json.encodeToString(data)
}

/** One saved, editable overview per assistant. Invalid model revisions leave the previous overview intact. */
object UserProfileRules {
    fun buildPrompt(content: String?, nickname: String = ""): String {
        val profile = content?.trim().orEmpty()
        if (profile.isEmpty()) return ""
        val userName = userPromptName(nickname)
        return "<user_profile>\n这是我目前对${userName}的简要了解，可能过时；与当前明确表达冲突时，以当前表达为准。\n$profile\n</user_profile>"
    }

    /**
     * 只要 REPLACE 的画像文字非空，就接受该提议为待审核草稿。
     * 无效来源 ID 不会导致整份提议被丢弃，来源有效性由 partitionSources 分别区分供审核。
     */
    fun acceptedProposal(
        proposal: UserProfileProposal?,
        userMessageIds: Set<String> = emptySet(),
        profileCards: List<MemoryCardEntity> = emptyList(),
    ): UserProfileProposal? {
        if (proposal?.action != "REPLACE") return null
        val content = proposal.content.trim()
        if (content.isEmpty()) return null
        return proposal.copy(content = content)
    }

    /**
     * 区分来源原话及卡片中可核验与无法核验的部分
     */
    fun partitionSources(
        sourceMessageIds: List<String>,
        sourceCardIds: List<String>,
        userMessageIds: Set<String>,
        profileCards: List<MemoryCardEntity>,
    ): Pair<ProfileSourceReferences, ProfileSourceReferences> {
        val now = System.currentTimeMillis()
        val validCardIds = profileCards.filter {
            it.status == MemoryConstants.STATUS_ACTIVE &&
                (it.validFrom == null || it.validFrom <= now) &&
                (it.validTo == null || it.validTo > now) &&
                it.category in setOf(MemoryConstants.CATEGORY_PROFILE, MemoryConstants.CATEGORY_PREFERENCE, MemoryConstants.CATEGORY_BOUNDARY)
        }.mapTo(mutableSetOf()) { it.id }

        val (verifiedMsgs, unverifiedMsgs) = sourceMessageIds.distinct().partition { it in userMessageIds }
        val (verifiedCards, unverifiedCards) = sourceCardIds.distinct().partition { it in validCardIds }

        return ProfileSourceReferences(verifiedMsgs, unverifiedMsgs) to
            ProfileSourceReferences(verifiedCards, unverifiedCards)
    }
}
