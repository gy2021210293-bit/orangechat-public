/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.workspace

import java.io.File
import java.nio.file.Files
import java.util.UUID

fun isUsableRootfs(linuxDir: File): Boolean =
    linuxDir.isDirectory && File(linuxDir, "bin/sh").isRootfsShell()

fun rootfsShell(linuxDir: File): String =
    if (File(linuxDir, "bin/bash").isRootfsShell()) "/bin/bash" else "/bin/sh"

private fun File.isRootfsShell(): Boolean = isFile || Files.isSymbolicLink(toPath())

fun WorkspaceBindMount.prootArgument(): String {
    require(source.isDirectory && source.canRead()) { "挂载目录不可访问：${source.absolutePath}" }
    return "${source.absolutePath}:${target.trimEnd('/')}"
}

data class WorkspaceBindMount(
    val source: File,
    val target: String,
) {
    init {
        require(target.startsWith("/")) { "Bind mount target must be absolute: $target" }
    }
}

class ProotShellRunner(
    private val nativeLibraryDir: File,
    internal val extraBindMounts: List<WorkspaceBindMount> = emptyList(),
    private val patcher: RootfsPatcher = RootfsPatcher(),
) : WorkspaceShellRunner {
    override fun execute(context: WorkspaceShellContext): WorkspaceCommandResult {
        if (!isUsableRootfs(context.linuxDir)) {
            return WorkspaceCommandResult(
                exitCode = 127,
                stdout = "",
                stderr = "Rootfs is not installed",
            )
        }

        val proot = File(nativeLibraryDir, PROOT_EXEC)
        val loader = File(nativeLibraryDir, PROOT_LOADER)
        if (!proot.isFile) {
            return WorkspaceCommandResult(
                exitCode = 127,
                stdout = "",
                stderr = "proot executable not found: ${proot.absolutePath}",
            )
        }
        if (!loader.isFile) {
            return WorkspaceCommandResult(
                exitCode = 127,
                stdout = "",
                stderr = "proot loader not found: ${loader.absolutePath}",
            )
        }

        val (builder, pidFile) = trackedProcess(context)
        try {
            return builder.start().readResult(context.timeoutMillis, context.stdin) {
                terminateProot(this, pidFile)
            }
        } finally {
            pidFile.delete()
        }
    }

    internal fun startBackground(context: WorkspaceShellContext): WorkspaceBackgroundCommand {
        check(isUsableRootfs(context.linuxDir)) { "Rootfs is not installed" }
        val (builder, pidFile) = trackedProcess(context)
        val logFile = File(context.tempDir, "${UUID.randomUUID()}.log")
        try {
            val process = builder.redirectErrorStream(true).redirectInput(File("/dev/null")).start()
            return WorkspaceBackgroundCommand(process, logFile, pidFile)
        } catch (e: Exception) {
            pidFile.delete()
            logFile.delete()
            throw e
        }
    }

    private fun trackedProcess(context: WorkspaceShellContext): Pair<ProcessBuilder, File> {
        val proot = File(nativeLibraryDir, PROOT_EXEC)
        val loader = File(nativeLibraryDir, PROOT_LOADER)
        check(proot.isFile && loader.isFile) { "PRoot runtime is missing" }
        context.tempDir.mkdirs()
        patcher.patch(context.linuxDir)
        val pidDir = File(context.linuxDir, "tmp").apply { mkdirs() }
        val pidFile = File(pidDir, "orangechat-${UUID.randomUUID()}.pid")
        val builder = ProcessBuilder(buildCommand(context, proot, "/tmp/${pidFile.name}"))
            .directory(context.filesDir)
            .apply {
                if (context.shellCompatibilityMode) environment()["PROOT_NO_SECCOMP"] = "1"
                environment()["PROOT_LOADER"] = loader.absolutePath
                environment()["PROOT_TMP_DIR"] = context.tempDir.absolutePath
                environment()["TMPDIR"] = context.tempDir.absolutePath
            }
        return builder to pidFile
    }

    private fun buildCommand(
        context: WorkspaceShellContext,
        proot: File,
        pidPath: String,
    ): List<String> {
        val command = mutableListOf(
            proot.absolutePath,
            "--root-id",
            "--link2symlink",
            "--kill-on-exit",
            "-r",
            context.linuxDir.absolutePath,
            "-w",
            context.prootCwd(),
            "-b",
            "${context.filesDir.absolutePath}:$WORKSPACE_DIR",
        )

        extraBindMounts.forEach { mount ->
            if (mount.source.exists()) {
                command += "-b"
                command += "${mount.source.absolutePath}:${mount.target.trimEnd('/')}"
            }
        }

        context.bindMounts.forEach { mount ->
            command += "-b"
            command += mount.prootArgument()
        }

        listOf("/dev", "/proc", "/sys").forEach { path ->
            if (File(path).exists()) {
                command += "-b"
                command += path
            }
        }

        command += listOf(
            "/usr/bin/env",
            "-i",
            "HOME=/root",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "TERM=xterm-256color",
            "LANG=C.UTF-8",
            "LC_ALL=C.UTF-8",
            "CI=true",
            "NO_COLOR=1",
            "PAGER=cat",
            rootfsShell(context.linuxDir),
            "-l",
            "-c",
            // 命令通过位置参数传入, 避免任何转义; eval "$2" 对命令文本只求值一次, 等价于 bash -c "$cmd"
            "printf '%s %s\\n' \"\$\$\" \"\$PPID\" > \"\$3\"; cd -- \"\$1\" && eval \"\$2\"",
            "rikkahub",
            context.prootCwd(),
            context.command,
            pidPath,
        )
        return command
    }

    private fun WorkspaceShellContext.prootCwd(): String {
        val normalized = cwd.trim().trim('/')
        return if (normalized.isBlank()) {
            WORKSPACE_DIR
        } else {
            "$WORKSPACE_DIR/$normalized"
        }
    }

    private companion object {
        private const val PROOT_EXEC = "libproot_exec.so"
        private const val PROOT_LOADER = "libproot_loader.so"
        private const val WORKSPACE_DIR = "/workspace"
    }
}
