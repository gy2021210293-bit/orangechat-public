/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.provider

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import kotlinx.coroutines.runBlocking
import me.rerere.rikkahub.R
import me.rerere.rikkahub.data.db.dao.WorkspaceDAO
import me.rerere.workspace.WorkspaceManager
import org.koin.java.KoinJavaComponent.getKoin
import java.io.File
import java.nio.file.Files

/**
 * 通过 Storage Access Framework 暴露各 Workspace 的「files」区域，
 * 让系统「文件」App / 文档选择器可以浏览、读写工作区文件。
 *
 * Document ID 约定：
 * - 根：`<workspaceRoot>`
 * - 文件/目录：`<workspaceRoot>/<relativePath>`
 */
class WorkspaceDocumentsProvider : DocumentsProvider() {

    private val manager: WorkspaceManager by lazy { getKoin().get() }
    private val dao: WorkspaceDAO by lazy { getKoin().get() }

    override fun onCreate(): Boolean = true

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_ROOT_PROJECTION)
        val context = context ?: return result
        val workspaces = runCatching { runBlocking { dao.getAll() } }.getOrDefault(emptyList())
        for (workspace in workspaces) {
            result.newRow().apply {
                add(Root.COLUMN_ROOT_ID, workspace.root)
                add(Root.COLUMN_DOCUMENT_ID, workspace.root)
                add(Root.COLUMN_TITLE, context.getString(R.string.app_name))
                add(Root.COLUMN_SUMMARY, workspace.name)
                add(Root.COLUMN_FLAGS, Root.FLAG_SUPPORTS_CREATE or Root.FLAG_SUPPORTS_IS_CHILD)
                add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
                add(Root.COLUMN_MIME_TYPES, "*/*")
            }
        }
        return result
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val (root, file) = resolve(documentId)
        includeFile(result, root, file)
        return result
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val (root, parent) = resolve(parentDocumentId)
        parent.listFiles()?.sortedWith(
            compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() }
        )?.forEach { child ->
            includeFile(result, root, child)
        }
        val resolver = context?.contentResolver
        val uri = context?.let { DocumentsContract.buildChildDocumentsUri("${it.packageName}.workspace.documents", parentDocumentId) }
        if (resolver != null && uri != null) result.setNotificationUri(resolver, uri)
        return result
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?,
    ): ParcelFileDescriptor {
        val (_, file) = resolve(documentId)
        val accessMode = ParcelFileDescriptor.parseMode(mode)
        return ParcelFileDescriptor.open(file, accessMode)
    }

    override fun createDocument(
        parentDocumentId: String,
        mimeType: String,
        displayName: String,
    ): String {
        val (root, parent) = resolve(parentDocumentId)
        val target = uniqueChild(parent, displayName)
        if (mimeType == Document.MIME_TYPE_DIR) {
            Files.createDirectory(target.toPath())
        } else {
            Files.createFile(target.toPath())
        }
        notifyChildrenChanged(parentDocumentId)
        return documentIdOf(root, target)
    }

    override fun deleteDocument(documentId: String) {
        val (_, file) = resolve(documentId)
        require('/' in documentId) { "Cannot delete a workspace root" }
        Files.walk(file.toPath()).use { paths ->
            paths.sorted(Comparator.reverseOrder()).forEach(Files::delete)
        }
        notifyChildrenChanged(documentId.substringBeforeLast('/'))
    }

    override fun copyDocument(sourceDocumentId: String, targetParentDocumentId: String): String {
        val (source, targetRoot, destination) = transferPaths(sourceDocumentId, targetParentDocumentId)
        val staging = Files.createTempDirectory(destination.parentFile!!.toPath(), ".copy-").toFile()
        try {
            val payload = File(staging, "payload")
            copyTree(source, payload)
            Files.move(payload.toPath(), destination.toPath())
        } finally {
            staging.deleteRecursively()
        }
        notifyChildrenChanged(targetParentDocumentId)
        return documentIdOf(targetRoot, destination)
    }

    override fun moveDocument(
        sourceDocumentId: String,
        sourceParentDocumentId: String?,
        targetParentDocumentId: String,
    ): String {
        val actualParent = sourceDocumentId.substringBeforeLast('/')
        require(sourceParentDocumentId == null || sourceParentDocumentId == actualParent) {
            "Source parent does not match document"
        }
        val (source, targetRoot, destination) = transferPaths(sourceDocumentId, targetParentDocumentId)
        if (targetParentDocumentId == actualParent) return sourceDocumentId
        Files.move(source.toPath(), destination.toPath())
        notifyChildrenChanged(actualParent)
        notifyChildrenChanged(targetParentDocumentId)
        return documentIdOf(targetRoot, destination)
    }

    private fun transferPaths(sourceId: String, parentId: String): Triple<File, String, File> {
        require('/' in sourceId) { "Cannot transfer a workspace root" }
        val (_, source) = resolve(sourceId)
        val (targetRoot, parent) = resolve(parentId)
        require(source.exists() && !Files.isSymbolicLink(source.toPath())) { "Source is unavailable" }
        require(!parent.canonicalFile.toPath().startsWith(source.canonicalFile.toPath())) {
            "Cannot transfer a directory into itself"
        }
        return Triple(source, targetRoot, uniqueChild(parent, source.name))
    }

    private fun copyTree(source: File, destination: File) {
        require(!Files.isSymbolicLink(source.toPath())) { "Cannot copy a symbolic link" }
        if (source.isDirectory) {
            Files.createDirectory(destination.toPath())
            val children = source.listFiles() ?: error("Cannot read directory")
            children.forEach { copyTree(it, File(destination, it.name)) }
        } else {
            require(source.isFile) { "Cannot copy a special file" }
            Files.copy(source.toPath(), destination.toPath())
        }
    }

    private fun uniqueChild(parent: File, name: String): File {
        require(parent.isDirectory && name.isNotBlank() && name != "." && name != ".." &&
            name.none { it == '/' || it == '\\' || it == '\u0000' }) { "Invalid destination name" }
        val stem = name.substringBeforeLast('.', name)
        val suffix = name.removePrefix(stem)
        var candidate = File(parent, name)
        var index = 1
        while (Files.exists(candidate.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            candidate = File(parent, "$stem (${index++})$suffix")
        }
        return candidate
    }

    private fun notifyChildrenChanged(parentId: String) {
        val context = context ?: return
        val uri = DocumentsContract.buildChildDocumentsUri("${context.packageName}.workspace.documents", parentId)
        context.contentResolver.notifyChange(uri, null)
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        return documentId.startsWith("$parentDocumentId/")
    }

    private fun includeFile(cursor: MatrixCursor, root: String, file: File) {
        if (!file.exists() || Files.isSymbolicLink(file.toPath())) return
        var flags = 0
        if (file.isDirectory && file.canWrite()) {
            flags = flags or Document.FLAG_DIR_SUPPORTS_CREATE
        }
        if (documentIdOf(root, file) != root) {
            if (file.canRead()) flags = flags or Document.FLAG_SUPPORTS_COPY
            if (file.canWrite()) {
                flags = flags or Document.FLAG_SUPPORTS_WRITE or Document.FLAG_SUPPORTS_DELETE or
                    Document.FLAG_SUPPORTS_MOVE
            }
        }
        val mime = if (file.isDirectory) Document.MIME_TYPE_DIR else mimeOf(file)
        cursor.newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, documentIdOf(root, file))
            add(Document.COLUMN_DISPLAY_NAME, file.name.ifBlank { root })
            add(Document.COLUMN_MIME_TYPE, mime)
            add(Document.COLUMN_SIZE, file.length())
            add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
            add(Document.COLUMN_FLAGS, flags)
        }
    }

    /** documentId -> (workspaceRoot, 实际文件) */
    private fun resolve(documentId: String): Pair<String, File> {
        val root = documentId.substringBefore('/')
        val relative = documentId.substringAfter('/', "")
        require(documentId == root || relative.split('/').none { it.isEmpty() || it == "." || it == ".." }) {
            "Invalid document path"
        }
        val filesDir = manager.filesDir(root)
        val target = if (relative.isBlank()) {
            filesDir
        } else {
            File(filesDir, relative)
        }
        // 防止越界访问
        val canonicalRoot = filesDir.canonicalFile
        val canonicalTarget = target.canonicalFile
        require(
            canonicalTarget.path == canonicalRoot.path ||
                canonicalTarget.path.startsWith(canonicalRoot.path + File.separator)
        ) { "Path escapes workspace: $documentId" }
        return root to target
    }

    private fun documentIdOf(root: String, file: File): String {
        val filesDir = manager.filesDir(root).canonicalFile
        val canonical = file.canonicalFile
        val relative = canonical.path.removePrefix(filesDir.path).trimStart(File.separatorChar)
        return if (relative.isBlank()) root else "$root/$relative"
    }

    private fun mimeOf(file: File): String {
        val ext = file.extension.lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    companion object {
        private val DEFAULT_ROOT_PROJECTION = arrayOf(
            Root.COLUMN_ROOT_ID,
            Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_TITLE,
            Root.COLUMN_SUMMARY,
            Root.COLUMN_FLAGS,
            Root.COLUMN_ICON,
            Root.COLUMN_MIME_TYPES,
        )

        private val DEFAULT_DOCUMENT_PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_FLAGS,
        )
    }
}