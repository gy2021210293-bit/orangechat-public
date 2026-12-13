/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.prompts

internal val DEFAULT_COMPRESS_PROMPT = """
    请以我的视角，为继续这段聊天写一份摘要。保留重要事实、彼此的感受、约定和未完话题，准确区分已确认与未确认的内容。使用 {locale}，新摘要总长度不得超过 {target_tokens} tokens，直接输出摘要。

    {previous_summary}

    {additional_context}

    <conversation>
    {content}
    </conversation>
""".trimIndent()

internal val LEGACY_DEFAULT_COMPRESS_PROMPT = """
    You are a conversation compression assistant. Compress the following conversation into a concise summary.

    Requirements:
    1. Preserve key facts, decisions, and important context that would be needed to continue the conversation
    2. Keep the summary in the same language as the original conversation
    3. Target approximately {target_tokens} tokens
    4. Output the summary directly without any explanations or meta-commentary
    5. Format the summary as context information that can be used to continue the conversation
    6. Use {locale} language
    7. Start the output with a clear indicator that this is a summary (e.g., "[Summary of previous conversation]" or equivalent in the target language)

    {additional_context}

    <conversation>
    {content}
    </conversation>
""".trimIndent()

// 历史版本的默认模板: 用户未修改过压缩提示词时, 静默迁移到最新默认值
internal val LEGACY_DEFAULT_COMPRESS_PROMPTS = listOf(
    // v2: 中文首版 (无 previous_summary 占位符)
    """
    请以我的视角，为继续这段聊天写一份摘要。保留重要事实、彼此的感受、约定和未完话题，准确区分已确认与未确认的内容。使用 {locale}，约 {target_tokens} tokens，直接输出摘要。

    {additional_context}

    <conversation>
    {content}
    </conversation>
""".trimIndent(),
    // v1: 英文首版
    LEGACY_DEFAULT_COMPRESS_PROMPT,
)

/**
 * 存量压缩提示词迁移: 与历史默认模板完全一致(即用户未修改过)时升级到最新默认值, 自定义内容保持不变
 */
internal fun migrateCompressPrompt(saved: String): String =
    if (saved in LEGACY_DEFAULT_COMPRESS_PROMPTS) DEFAULT_COMPRESS_PROMPT else saved
