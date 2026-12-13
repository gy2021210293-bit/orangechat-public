package me.rerere.rikkahub.data.insight

import java.text.Normalizer
import java.util.Locale
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal class InsightBlocklist(config: InsightConfigEntity) {
    private val keywords = entries(config.blockedKeywords).map(::normalize)
    private val urls = entries(config.blockedUrls).mapNotNull {
        val address = if ("://" in it) it else "https://$it"
        address.toHttpUrlOrNull()
    }

    val isConfigured: Boolean get() = keywords.isNotEmpty() || urls.isNotEmpty()

    fun blocksText(vararg text: String): Boolean =
        keywords.isNotEmpty() && text.any { value -> keywords.any { it in normalize(value) } }

    fun blocksUrl(url: String): Boolean {
        val target = url.toHttpUrlOrNull() ?: return false
        return urls.any { rule ->
            val path = rule.encodedPath.trimEnd('/')
            (target.host == rule.host || target.host.endsWith(".${rule.host}")) &&
                (path.isEmpty() || target.encodedPath == path || target.encodedPath.startsWith("$path/")) &&
                (rule.query == null || rule.query == target.query) &&
                (rule.fragment == null || rule.fragment == target.fragment)
        }
    }

    fun blocks(candidate: InsightCandidate): Boolean =
        blocksUrl(candidate.url) || blocksText(candidate.title, candidate.summary) ||
            candidate.sourceReferences.any { blocksUrl(it.url) || blocksText(it.title) }

    private fun entries(value: String) = value.split('\n', ',', '，').map(String::trim).filter(String::isNotEmpty)

    private fun normalize(value: String) =
        Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
}
