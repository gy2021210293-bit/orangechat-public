package me.rerere.rikkahub.data.ai.affect

import kotlinx.serialization.Serializable

// Kept only so old assistant configuration can be decoded; it no longer affects behavior.
@Serializable
enum class AffectiveMode { FRIEND, LOVER }

@Serializable
enum class AffectiveEvent {
    NONE,
    AFFECTION, FIGHT, APOLOGY, REJECT, INTIMACY_ACTION, INTIMACY_END,
    DISAPPOINTMENT, RECONCILIATION, HEART_SHARING, ASK_ONCE, INITIATE_TOPIC, CASUAL,
}
