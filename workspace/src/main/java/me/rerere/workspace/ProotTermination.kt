package me.rerere.workspace

import android.system.Os
import android.system.OsConstants
import java.io.File
import java.util.concurrent.TimeUnit

internal fun terminateProot(process: Process, pidFile: File) {
    if (!process.isAlive) return
    val tracer = runCatching {
        Process::class.java.getMethod("pid").invoke(process) as Long
    }.getOrNull()?.takeIf { it in 2..Int.MAX_VALUE }?.toInt() ?: awaitTrackedProcessPid(process) {
        val ids = runCatching { pidFile.readText().trim().split(' ').map(String::toInt) }.getOrNull()
        val shell = ids?.getOrNull(0)
        val parent = ids?.getOrNull(1)
        parent?.takeIf {
            shell != null && shell > 1 && it > 1 &&
                processStatus(shell, "TracerPid") == it &&
                processStatus(it, "PPid") == android.os.Process.myPid() &&
                runCatching { File("/proc/$it/cmdline").inputStream().use { input ->
                    input.readBytes().decodeToString().substringBefore('\u0000').endsWith("/libproot_exec.so")
                } }.getOrDefault(false)
        }
    }
    if (tracer != null) {
        repeat(8) {
            if (!process.isAlive) return
            File("/proc").listFiles()?.forEach { dir ->
                val pid = dir.name.toIntOrNull() ?: return@forEach
                if (pid > 1 && processStatus(pid, "TracerPid") == tracer) {
                    runCatching { Os.kill(pid, OsConstants.SIGKILL) }
                }
            }
            if (process.waitFor(150, TimeUnit.MILLISECONDS)) return
        }
    }
    process.destroyForcibly()
}

internal fun awaitTrackedProcessPid(process: Process, readPid: () -> Int?): Int? {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1)
    while (process.isAlive) {
        readPid()?.let { return it }
        val remaining = deadline - System.nanoTime()
        if (remaining <= 0 || process.waitFor(minOf(remaining, TimeUnit.MILLISECONDS.toNanos(40)), TimeUnit.NANOSECONDS)) {
            return null
        }
    }
    return null
}

private fun processStatus(pid: Int, key: String): Int? = runCatching {
    File("/proc/$pid/status").useLines { lines ->
        lines.firstOrNull { it.startsWith("$key:") }?.substringAfter(':')?.trim()?.toIntOrNull()
    }
}.getOrNull()
