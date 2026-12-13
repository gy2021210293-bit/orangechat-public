package me.rerere.rikkahub.data.sync

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

internal object LocalRestoreTransaction {
    private const val PENDING = ".local-backup-pending"
    private const val FINISHED = ".local-backup-finished"
    private const val PLAN = "paths"

    fun hasPending(root: File) = File(root, PENDING).exists()

    fun publish(root: File, staging: File, paths: List<String>) {
        File(staging, PLAN).writeText(paths.joinToString("\n"))
        move(staging, File(root, PENDING))
    }

    fun cleanCompleted(root: File) = remove(File(root, FINISHED))

    /** Runs before Koin or any app workers open storage. Returns the result for startup feedback. */
    fun applyPending(
        root: File,
        isDataPath: (String) -> Boolean,
        onFailure: (Exception) -> Unit,
    ): Boolean? {
        val pending = File(root, PENDING)
        val finished = File(root, FINISHED)
        if (!pending.isDirectory) return null
        if (finished.exists()) remove(finished)
        val incoming = File(pending, "incoming")
        val previous = File(pending, "previous").apply { mkdir() }
        val paths = File(pending, PLAN).readLines()
        require(paths.isNotEmpty() && paths.distinct() == paths && paths.all {
            isDataPath(it)
        }) { "Invalid restore plan" }
        try {
            // An interrupted apply rolls back first. A staged restore is never replayed over a partial apply.
            if (previous.list().orEmpty().isNotEmpty()) {
                rollback(root, previous, paths)
                move(pending, finished)
                return false
            }
            paths.forEach { path ->
                val parent = checkNotNull(File(root, path).parentFile)
                require(parent.canonicalFile.toPath().startsWith(root.canonicalFile.toPath())) {
                    "备份目标目录无效"
                }
            }
            paths.forEachIndexed { index, path ->
                val target = File(root, path)
                val saved = File(previous, "$index.data")
                if (exists(target)) {
                    move(target, saved)
                } else {
                    check(File(previous, "$index.absent").createNewFile())
                }
                val source = File(incoming, path)
                if (exists(source)) move(source, target)
            }
            move(pending, finished)
            return true
        } catch (error: Exception) {
            onFailure(error)
            rollback(root, previous, paths)
            move(pending, finished)
            return false
        }
    }

    private fun rollback(root: File, previous: File, paths: List<String>) {
        for (index in paths.indices.reversed()) {
            val target = File(root, paths[index])
            val saved = File(previous, "$index.data")
            val absent = File(previous, "$index.absent")
            if (!exists(saved) && !absent.exists()) continue
            if (exists(target)) {
                move(target, File(previous.parentFile, "discarded/$index"))
            }
            if (exists(saved)) {
                move(saved, target)
            } else {
                check(absent.delete())
            }
        }
    }

    fun exists(file: File) = Files.exists(file.toPath(), LinkOption.NOFOLLOW_LINKS)

    fun move(source: File, target: File) {
        target.parentFile?.mkdirs()
        check(source.renameTo(target)) { "无法移动 ${source.name}" }
    }

    fun remove(file: File) {
        if (!exists(file)) return
        if (!Files.isSymbolicLink(file.toPath()) && file.isDirectory) {
            checkNotNull(file.listFiles()).forEach(::remove)
        }
        check(file.delete()) { "无法移除 ${file.name}" }
    }
}
