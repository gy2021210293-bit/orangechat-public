/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.studio

import kotlinx.serialization.Serializable
import java.io.File
import java.net.URI
import kotlin.math.roundToInt

internal const val MAX_RADIO_IMAGES = 12
private const val MAX_RADIO_CAPTION_LENGTH = 40
private const val RADIO_SEGMENT_SILENCE_MS = 1000
private val RADIO_ALLOWED_IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif")

private val RADIO_IMG_TAG_REGEX = Regex("""\[\s*img\s*[:：]\s*([a-zA-Z0-9_-]*)(?:\s*[|｜]\s*([^\]\r\n]*))?]""", RegexOption.IGNORE_CASE)
private val RADIO_STAGE_TAG_REGEX = Regex("""\[[^\[\]\r\n]{1,48}]""")
private val RADIO_MULTI_SPACE_REGEX = Regex("""[ \t]+""")

internal data class RadioScriptImageAnchor(
    val ref: String,
    val caption: String,
    val charOffset: Int,
)

internal data class ParsedRadioScript(
    val cleanScript: String,
    val anchors: List<RadioScriptImageAnchor>,
    val warnings: List<String>,
)

internal data class TimedScriptLine(
    val index: Int,
    val text: String,
    val startMs: Int,
    val endMs: Int,
    val isParagraphStart: Boolean,
    val charStart: Int = 0,
    val charEnd: Int = 0,
)

@Serializable
internal data class ResolvedRadioImage(
    val ref: String,
    val localUri: String,
    val caption: String,
    val sourceKind: String,
    val charOffset: Int,
)

internal data class RadioEpisodeImageMeta(
    val fileName: String,
    val filePath: String,
    val caption: String,
    val sourceKind: String,
    val charOffset: Int,
)

internal fun persistRadioEpisodeImages(
    folder: File,
    resolvedImages: List<ResolvedRadioImage>,
): List<RadioEpisodeImageMeta> {
    if (resolvedImages.isEmpty()) return emptyList()
    val persisted = mutableListOf<RadioEpisodeImageMeta>()
    var outIndex = 0
    for (item in resolvedImages) {
        if (outIndex >= MAX_RADIO_IMAGES) break
        val localUri = item.localUri.trim()
        if (localUri.isEmpty()) continue
        val srcFile = runCatching { File(URI(localUri)) }.getOrNull()
            ?.takeIf { it.isFile && it.length() > 0L }
            ?: continue
        val ext = srcFile.extension.lowercase().takeIf { it in RADIO_ALLOWED_IMAGE_EXTS } ?: "jpg"
        val fileName = "img-$outIndex.$ext"
        val dstFile = File(folder, fileName)
        runCatching {
            srcFile.copyTo(dstFile, overwrite = true)
            outIndex++
            persisted += RadioEpisodeImageMeta(
                fileName = fileName,
                filePath = dstFile.absolutePath,
                caption = item.caption,
                sourceKind = item.sourceKind,
                charOffset = item.charOffset,
            )
        }
    }
    return persisted
}

internal sealed interface RadioTranscriptItem {
    data class Line(val line: TimedScriptLine) : RadioTranscriptItem
    data class Image(
        val index: Int,
        val image: RadioEpisodeImageMeta,
        val anchorLineIndex: Int,
        val startMs: Int,
        val endMs: Int,
    ) : RadioTranscriptItem
}

/**
 * 解析并剥离主持稿中的 `[img:ref]` / `[img:ref|caption]` 标记，
 * 保留 Fish Audio 等情绪/语速方括号标签，并记录每张图在纯净稿件中的精确字符位置。
 */
internal fun parseRadioScriptImages(rawScript: String): ParsedRadioScript {
    val normalized = rawScript.replace("\r\n", "\n")
    val matches = RADIO_IMG_TAG_REGEX.findAll(normalized).toList()
    if (matches.isEmpty()) {
        val clean = normalized.trim()
        return ParsedRadioScript(cleanScript = clean, anchors = emptyList(), warnings = emptyList())
    }

    val sb = StringBuilder(normalized.length)
    val rawAnchors = mutableListOf<RadioScriptImageAnchor>()
    val warnings = mutableListOf<String>()
    var truncatedCount = 0
    var cursor = 0

    for (match in matches) {
        if (match.range.first > cursor) {
            sb.append(normalized, cursor, match.range.first)
        }
        val ref = match.groupValues[1].trim()
        val caption = match.groupValues.getOrNull(2).orEmpty().trim().take(MAX_RADIO_CAPTION_LENGTH)

        // 检查标记是否独占一行：只包含水平空白直到行首/字符串首，以及行尾/字符串尾
        val afterIdx = match.range.last + 1
        var lineStartInSb = sb.lastIndexOf('\n') + 1
        val prefixIsBlank = (lineStartInSb until sb.length).all { sb[it] == ' ' || sb[it] == '\t' }
        var scanAfter = afterIdx
        while (scanAfter < normalized.length && (normalized[scanAfter] == ' ' || normalized[scanAfter] == '\t')) {
            scanAfter++
        }
        val suffixAtLineEnd = scanAfter >= normalized.length || normalized[scanAfter] == '\n'

        if (prefixIsBlank && suffixAtLineEnd) {
            // 抹掉当前行已写入的前导空格；如果后面紧跟换行符则连带吞掉，避免留出多余空白行
            sb.setLength(lineStartInSb)
            cursor = if (scanAfter < normalized.length && normalized[scanAfter] == '\n') {
                scanAfter + 1
            } else {
                scanAfter
            }
        } else {
            cursor = afterIdx
        }

        if (ref.isEmpty()) {
            warnings += "忽略无效图片标记：缺少引用 ID"
        } else if (rawAnchors.size < MAX_RADIO_IMAGES) {
            rawAnchors += RadioScriptImageAnchor(
                ref = ref,
                caption = caption,
                charOffset = sb.length,
            )
        } else {
            truncatedCount++
        }
    }
    if (cursor < normalized.length) {
        sb.append(normalized, cursor, normalized.length)
    }

    val rawClean = sb.toString()
    val leadingTrim = rawClean.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) rawClean.length else it }
    val cleanScript = rawClean.trim { it.isWhitespace() }
    val adjustedAnchors = rawAnchors.map { anchor ->
        anchor.copy(charOffset = (anchor.charOffset - leadingTrim).coerceIn(0, cleanScript.length))
    }
    if (truncatedCount > 0) {
        warnings += "每期电台最多支持 $MAX_RADIO_IMAGES 张配图，已自动忽略超出的 $truncatedCount 张"
    }
    return ParsedRadioScript(
        cleanScript = cleanScript,
        anchors = adjustedAnchors,
        warnings = warnings,
    )
}

internal fun cleanRadioScriptText(raw: String): String =
    parseRadioScriptImages(raw).cleanScript
        .replace(RADIO_STAGE_TAG_REGEX, "")
        .replace(RADIO_MULTI_SPACE_REGEX, " ")
        .trim()

internal fun buildScriptExcerpt(script: String): String =
    cleanRadioScriptText(script)
        .replace('\n', ' ')
        .replace(RADIO_MULTI_SPACE_REGEX, " ")
        .trim()

private data class RawScriptPiece(
    val text: String,
    val isParagraphStart: Boolean,
    val rawStart: Int,
    val rawEnd: Int,
)

private fun cleanWithIndexMapping(raw: String): Pair<String, IntArray> {
    val noTags = StringBuilder(raw.length)
    val noTagsMap = ArrayList<Int>(raw.length)
    var i = 0
    while (i < raw.length) {
        if (raw[i] == '[') {
            val match = RADIO_STAGE_TAG_REGEX.matchAt(raw, i)
            if (match != null) {
                i = match.range.last + 1
                continue
            }
        }
        val ch = if (raw[i] == '\r') {
            if (i + 1 < raw.length && raw[i + 1] == '\n') {
                i++
            }
            '\n'
        } else {
            raw[i]
        }
        noTags.append(ch)
        noTagsMap.add(i)
        i++
    }

    val collapsed = StringBuilder(noTags.length)
    val collapsedMap = ArrayList<Int>(noTags.length)
    var inSpaces = false
    for (idx in noTags.indices) {
        val ch = noTags[idx]
        if (ch == ' ' || ch == '\t') {
            if (!inSpaces) {
                collapsed.append(' ')
                collapsedMap.add(noTagsMap[idx])
                inSpaces = true
            }
        } else {
            inSpaces = false
            collapsed.append(ch)
            collapsedMap.add(noTagsMap[idx])
        }
    }
    val str = collapsed.toString()
    val start = str.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) str.length else it }
    val end = str.indexOfLast { !it.isWhitespace() }.let { if (it < start) start else it + 1 }
    val trimmed = str.substring(start, end)
    val trimmedMap = IntArray(trimmed.length) { offset -> collapsedMap[start + offset] }
    return trimmed to trimmedMap
}

private fun splitTextIntoReadablePieces(raw: String, baseOffset: Int = 0): List<RawScriptPiece> {
    val (cleaned, indexMap) = cleanWithIndexMapping(raw)
    if (cleaned.isBlank()) return emptyList()

    val pieces = mutableListOf<RawScriptPiece>()
    var searchFrom = 0
    val rawParagraphs = cleaned.split(Regex("""\n+"""))
    for (rawPara in rawParagraphs) {
        val para = rawPara.trim()
        if (para.isEmpty()) continue
        val paraStartInClean = cleaned.indexOf(para, searchFrom).coerceAtLeast(searchFrom)
        searchFrom = paraStartInClean + para.length

        var firstInPara = true
        data class SentenceSlice(val text: String, val startInPara: Int, val endInPara: Int)
        val sentences = mutableListOf<SentenceSlice>()
        val buf = StringBuilder()
        var bufStartInPara = -1

        for (i in para.indices) {
            val ch = para[i]
            if (buf.isEmpty() && ch.isWhitespace()) continue
            if (bufStartInPara < 0) bufStartInPara = i
            buf.append(ch)
            val isSentenceEnd = ch == '。' || ch == '！' || ch == '？' || ch == '；' ||
                ((ch == '.' || ch == '!' || ch == '?') && (i == para.lastIndex || para[i + 1].isWhitespace()))
            if (isSentenceEnd && buf.length >= 12) {
                val trimmed = buf.toString().trim()
                sentences.add(SentenceSlice(trimmed, bufStartInPara, i + 1))
                buf.clear()
                bufStartInPara = -1
            } else if (buf.length >= 56 && (ch == '，' || ch == '、' || ch == ',')) {
                val trimmed = buf.toString().trim()
                sentences.add(SentenceSlice(trimmed, bufStartInPara, i + 1))
                buf.clear()
                bufStartInPara = -1
            }
        }
        val tail = buf.toString().trim()
        if (tail.isNotEmpty()) {
            if (tail.length < 10 && sentences.isNotEmpty()) {
                val prev = sentences.last()
                sentences[sentences.lastIndex] = SentenceSlice(
                    text = prev.text + tail,
                    startInPara = prev.startInPara,
                    endInPara = para.length,
                )
            } else {
                val start = if (bufStartInPara >= 0) bufStartInPara else 0
                sentences.add(SentenceSlice(tail, start, para.length))
            }
        }

        for (slice in sentences) {
            if (slice.text.isBlank()) continue
            val cleanStart = (paraStartInClean + slice.startInPara).coerceIn(0, indexMap.lastIndex)
            val cleanLast = (paraStartInClean + slice.endInPara - 1).coerceIn(cleanStart, indexMap.lastIndex)
            pieces.add(
                RawScriptPiece(
                    text = slice.text,
                    isParagraphStart = firstInPara,
                    rawStart = baseOffset + indexMap[cleanStart],
                    rawEnd = baseOffset + indexMap[cleanLast] + 1,
                )
            )
            firstInPara = false
        }
    }
    return pieces
}

private fun estimateSpeechWeight(text: String, isParagraphStart: Boolean, indexInGroup: Int): Float {
    var w = 0f
    text.forEach { ch ->
        w += when {
            ch.isWhitespace() -> 0f
            ch == '，' || ch == '、' || ch == ',' || ch == '：' || ch == ':' -> 1.15f
            ch == '。' || ch == '！' || ch == '？' || ch == '；' || ch == '.' || ch == '!' || ch == '?' -> 2.1f
            ch in 'a'..'z' || ch in 'A'..'Z' -> 0.34f
            ch in '0'..'9' -> 0.85f
            else -> 1.0f
        }
    }
    if (isParagraphStart && indexInGroup > 0) w += 1.8f
    return w.coerceAtLeast(2f)
}

/**
 * 将主持稿按自然句/段切分，并优先对齐本机每段 TTS 音频的真实时长（+段间 1000ms 静音）构建时间轴，
 * 同时记录每句在纯净稿件中的原始字符范围以便图文同步插槽定位。
 */
internal fun buildTimedScriptLines(
    script: String,
    totalMs: Int,
    segmentDurationsMs: List<Int> = emptyList(),
): List<TimedScriptLine> {
    if (script.isBlank()) return emptyList()

    val rawParts = splitRadioScript(script)
    if (segmentDurationsMs.isNotEmpty() &&
        rawParts.size == segmentDurationsMs.size &&
        segmentDurationsMs.all { it > 0 }
    ) {
        val result = mutableListOf<TimedScriptLine>()
        var cursorMs = 0
        var globalIdx = 0
        var rawCursor = 0
        var prevPartEnd = 0
        rawParts.forEachIndexed { partIdx, partText ->
            val partStart = script.indexOf(partText, rawCursor).let { if (it >= 0) it else rawCursor }
            val crossedParagraph = partIdx > 0 && script.substring(prevPartEnd, partStart).contains('\n')
            rawCursor = partStart + partText.length
            prevPartEnd = rawCursor
            val segDur = segmentDurationsMs[partIdx]
            val pieces = splitTextIntoReadablePieces(partText, baseOffset = partStart)
            if (pieces.isNotEmpty()) {
                val leadPad = (segDur * 0.025f).roundToInt().coerceIn(0, 200)
                val tailPad = (segDur * 0.025f).roundToInt().coerceIn(0, 200)
                val innerDur = (segDur - leadPad - tailPad).coerceAtLeast(100)
                val weights = pieces.mapIndexed { idx, p -> estimateSpeechWeight(p.text, p.isParagraphStart, idx) }
                val totalWeight = weights.sum().coerceAtLeast(1f)
                var accum = 0f
                pieces.forEachIndexed { idx, piece ->
                    val startMs = if (idx == 0) {
                        cursorMs
                    } else {
                        cursorMs + leadPad + ((accum / totalWeight) * innerDur).roundToInt()
                    }
                    accum += weights[idx]
                    val endMs = if (idx == pieces.lastIndex) {
                        cursorMs + segDur
                    } else {
                        cursorMs + leadPad + ((accum / totalWeight) * innerDur).roundToInt()
                    }
                    val lineIsParagraphStart = if (partIdx > 0 && idx == 0) {
                        crossedParagraph
                    } else {
                        piece.isParagraphStart
                    }
                    result.add(
                        TimedScriptLine(
                            index = globalIdx++,
                            text = piece.text,
                            startMs = startMs,
                            endMs = endMs.coerceAtLeast(startMs),
                            isParagraphStart = lineIsParagraphStart,
                            charStart = piece.rawStart,
                            charEnd = piece.rawEnd,
                        ),
                    )
                }
            }
            cursorMs += segDur + if (partIdx < rawParts.lastIndex) RADIO_SEGMENT_SILENCE_MS else 0
        }
        if (result.isNotEmpty()) return result
    }

    val pieces = splitTextIntoReadablePieces(script)
    if (pieces.isEmpty()) return emptyList()
    val weights = pieces.mapIndexed { idx, p -> estimateSpeechWeight(p.text, p.isParagraphStart, idx) }
    val totalWeight = weights.sum().coerceAtLeast(1f)
    val safeDuration = totalMs.coerceAtLeast(1000)

    var accum = 0f
    return pieces.mapIndexed { idx, piece ->
        val startMs = ((accum / totalWeight) * safeDuration).roundToInt().coerceIn(0, safeDuration)
        accum += weights[idx]
        val endMs = if (idx == pieces.lastIndex) {
            safeDuration
        } else {
            ((accum / totalWeight) * safeDuration).roundToInt().coerceIn(startMs, safeDuration)
        }
        TimedScriptLine(
            index = idx,
            text = piece.text,
            startMs = startMs,
            endMs = endMs,
            isParagraphStart = piece.isParagraphStart,
            charStart = piece.rawStart,
            charEnd = piece.rawEnd,
        )
    }
}

internal fun findActiveScriptLineIndex(lines: List<TimedScriptLine>, positionMs: Int): Int {
    if (lines.isEmpty()) return -1
    if (positionMs <= 0) return 0
    val idx = lines.indexOfFirst { positionMs < it.endMs }
    return if (idx >= 0) idx else lines.lastIndex
}

/**
 * 将已落盘的电台配图按字符锚点插入同步跟读稿件流中；老节目无配图时直接透传原句列表。
 */
internal fun buildRadioTranscriptItems(
    lines: List<TimedScriptLine>,
    images: List<RadioEpisodeImageMeta>,
): List<RadioTranscriptItem> {
    if (images.isEmpty()) return lines.map { RadioTranscriptItem.Line(it) }
    if (lines.isEmpty()) {
        return images.mapIndexed { idx, img ->
            RadioTranscriptItem.Image(
                index = idx,
                image = img,
                anchorLineIndex = 0,
                startMs = 0,
                endMs = 0,
            )
        }
    }

    val beforeFirst = mutableListOf<Pair<Int, RadioEpisodeImageMeta>>()
    val afterLine = HashMap<Int, MutableList<Pair<Int, RadioEpisodeImageMeta>>>()

    images.forEachIndexed { imgIndex, image ->
        val firstStart = lines.first().charStart
        if (image.charOffset <= firstStart) {
            beforeFirst += imgIndex to image
        } else {
            val anchorIdx = lines.indexOfLast { it.charStart < image.charOffset }
                .coerceIn(0, lines.lastIndex)
            afterLine.getOrPut(anchorIdx) { mutableListOf() }.add(imgIndex to image)
        }
    }

    val result = ArrayList<RadioTranscriptItem>(lines.size + images.size)
    beforeFirst.forEach { (imgIndex, image) ->
        val firstLine = lines.first()
        result += RadioTranscriptItem.Image(
            index = imgIndex,
            image = image,
            anchorLineIndex = 0,
            startMs = firstLine.startMs,
            endMs = firstLine.endMs,
        )
    }
    lines.forEach { line ->
        result += RadioTranscriptItem.Line(line)
        afterLine[line.index]?.forEach { (imgIndex, image) ->
            result += RadioTranscriptItem.Image(
                index = imgIndex,
                image = image,
                anchorLineIndex = line.index,
                startMs = line.startMs,
                endMs = line.endMs,
            )
        }
    }
    return result
}
