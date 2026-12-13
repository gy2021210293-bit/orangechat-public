package me.rerere.rikkahub.data.service

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import me.rerere.rikkahub.data.model.Sticker
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.security.SecureRandom

private const val STICKER_URL_PREFIX = "https://sticker.local/"
internal const val STICKER_MAX_BYTES = 20 * 1024 * 1024
internal const val STICKER_DESCRIPTION_LIMIT = 20
private const val ID_ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"

internal fun cleanStickerDescription(text: String): String {
    val cleaned = text.filterNot { it.isISOControl() || it == '\u2028' || it == '\u2029' }.trim()
    val length = minOf(cleaned.codePointCount(0, cleaned.length), STICKER_DESCRIPTION_LIMIT)
    return cleaned.substring(0, cleaned.offsetByCodePoints(0, length)).trimEnd()
}

@Serializable
internal data class StickerCatalogEntry(
    val id: String,
    val name: String,
    val fileName: String,
    val archived: Boolean = false,
) {
    fun toSticker() = Sticker(name, STICKER_URL_PREFIX + id)
}

/** Disk mutations are serialized by StickerRepository. Readers see a complete immutable index. */
internal class LocalStickerCatalog(private val directory: File) {
    private val index = File(directory, "catalog.json")
    private val random = SecureRandom()

    @Volatile
    var entries: Map<String, StickerCatalogEntry> = emptyMap()
        private set

    fun load() {
        if (!index.exists()) return
        entries = Json.decodeFromString<List<StickerCatalogEntry>>(index.readText())
            .filter { validId.matches(it.id) && it.fileName.substringBeforeLast('.') == it.id &&
                it.fileName.substringAfterLast('.') in extensions && file(it).isFile }
            .associateBy { it.id }
    }

    fun file(entry: StickerCatalogEntry): File = File(directory, entry.fileName)

    fun activeStickers(): List<Sticker> = entries.values.filterNot { it.archived }.map { it.toSticker() }

    fun entry(url: String): StickerCatalogEntry? = findEntry(url)?.takeUnless { it.archived }

    private fun findEntry(url: String): StickerCatalogEntry? {
        if (!url.startsWith(STICKER_URL_PREFIX)) return null
        return entries[url.removePrefix(STICKER_URL_PREFIX)]
    }

    fun localFile(url: String): File? = findEntry(url)?.let(::file)?.takeIf { it.isFile }

    fun archive(url: String) {
        val entry = entry(url) ?: return
        commit(entries + (entry.id to entry.copy(archived = true)))
    }

    fun copyImage(input: InputStream): StickerCatalogEntry {
        ensureDirectory()
        val source = input.buffered()
        source.mark(12)
        val extension = imageExtension(source.readNBytesCompat(12))
        source.reset()

        var id: String
        do {
            id = buildString { repeat(8) { append(ID_ALPHABET[random.nextInt(ID_ALPHABET.length)]) } }
        } while (id in entries || extensions.any { File(directory, "$id.$it").exists() })

        val entry = StickerCatalogEntry(id, "", "$id.$extension")
        val destination = file(entry)
        val temporary = File.createTempFile("image-", ".tmp", directory)
        try {
            temporary.outputStream().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var size = 0
                while (true) {
                    val count = source.read(buffer)
                    if (count < 0) break
                    size += count
                    require(size <= STICKER_MAX_BYTES) { "单张图片不能超过 20 MB" }
                    output.write(buffer, 0, count)
                }
                output.fd.sync()
            }
            check(temporary.renameTo(destination)) { "无法保存图片" }
            return entry
        } finally {
            temporary.delete()
        }
    }

    fun commit(next: Map<String, StickerCatalogEntry>) {
        ensureDirectory()
        val temporary = File.createTempFile("catalog-", ".tmp", directory)
        try {
            temporary.outputStream().use { output ->
                output.write(Json.encodeToString(next.values.toList()).toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            if (!temporary.renameTo(index)) {
                // Some JVM filesystems require the explicit replacement option for an existing target.
                Files.move(temporary.toPath(), index.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            }
            entries = next.toMap()
        } finally {
            temporary.delete()
        }
    }

    private fun ensureDirectory() {
        check(directory.isDirectory || directory.mkdirs()) { "无法创建表情包目录" }
    }

    private companion object {
        val extensions = setOf("png", "jpg", "gif", "webp")
        val validId = Regex("[A-Za-z0-9]{8}")
    }
}

private fun InputStream.readNBytesCompat(size: Int): ByteArray {
    val header = ByteArray(size)
    var offset = 0
    while (offset < size) {
        val count = read(header, offset, size - offset)
        if (count < 0) break
        offset += count
    }
    return header.copyOf(offset)
}

private fun imageExtension(header: ByteArray): String {
    val signature = header.toString(Charsets.ISO_8859_1)
    return when {
        signature.startsWith("\u0089PNG\r\n\u001a\n") -> "png"
        signature.startsWith("\u00ff\u00d8\u00ff") -> "jpg"
        signature.startsWith("GIF87a") || signature.startsWith("GIF89a") -> "gif"
        signature.startsWith("RIFF") && signature.getOrNull(11) != null && signature.substring(8, 12) == "WEBP" ->
            "webp"
        else -> error("请选择 PNG、JPG、GIF 或 WebP 图片")
    }
}
