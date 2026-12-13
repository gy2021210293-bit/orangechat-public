package me.rerere.workspace

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

class WorkspaceBackgroundCommand internal constructor(
    private val process: Process,
    private val output: File,
    private val pidFile: File,
) : AutoCloseable {
    private val collector = Thread({
        try {
            process.inputStream.use { input ->
                output.outputStream().use { log ->
                    val buffer = ByteArray(8192)
                    var remaining = MAX_LOG_BYTES
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        val written = minOf(count, remaining)
                        if (written > 0) log.write(buffer, 0, written)
                        remaining -= written
                    }
                }
            }
        } catch (_: IOException) {
            // The stream may be closed while the task is stopped.
        } finally {
            process.waitFor()
            pidFile.delete()
        }
    }, "Workspace task log").apply { isDaemon = true; start() }

    val exitCode: Int?
        get() = if (process.isAlive || collector.isAlive) null else process.exitValue()

    fun readOutput(offset: Long, limit: Int): ByteArray {
        if (!output.isFile) return byteArrayOf()
        return RandomAccessFile(output, "r").use { file ->
            val start = offset.coerceIn(0, file.length())
            file.seek(start)
            ByteArray(minOf(limit.toLong(), file.length() - start).toInt()).also(file::readFully)
        }
    }

    @Synchronized
    fun stop() {
        terminateProot(process, pidFile)
        if (!process.isAlive) pidFile.delete()
    }

    override fun close() {
        stop()
        collector.join(1000)
        output.delete()
    }

    private companion object {
        const val MAX_LOG_BYTES = 8 * 1024 * 1024
    }
}
