package me.rerere.rikkahub.data.sync

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.migration.SettingsJsonMigrator
import me.rerere.rikkahub.data.db.AppDatabase
import me.rerere.rikkahub.data.sync.LocalRestoreTransaction.exists
import me.rerere.rikkahub.data.sync.LocalRestoreTransaction.remove
import me.rerere.rikkahub.data.memory.v1.db.JournalDocumentEntity
import me.rerere.rikkahub.data.memory.v1.restoreImageBackupMetadata
import me.rerere.rikkahub.di.openAppDatabase
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.file.Files
import java.util.zip.CRC32
import java.util.zip.CheckedInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** The local archive owns these paths only. Cloud backup and plugin stores have their own formats. */
class LocalBackup(
    private val context: Context,
    private val database: AppDatabase,
    private val settingsStore: SettingsStore,
    private val json: Json,
) {
    private val root get() = File(context.applicationInfo.dataDir)

    suspend fun export(): File = ioLock.withLock {
        withContext(Dispatchers.IO) {
            val archive = File.createTempFile("orangechat-backup-", ".zip", context.cacheDir)
            val snapshot = File.createTempFile("orangechat-database-", ".db", context.cacheDir)
            try {
                check(snapshot.delete()) { "无法准备数据库快照" }
                val settings = settingsStore.settingsFlowRaw.first()
                snapshotDatabase(snapshot)
                ZipOutputStream(archive.outputStream().buffered()).use { zip ->
                    zip.putNextEntry(ZipEntry(MANIFEST))
                    zip.write(FORMAT.encodeToByteArray())
                    zip.closeEntry()
                    zip.add(snapshot, DATABASE)
                    for (path in appPaths + workspacePaths(root)) {
                        val file = File(root, path)
                        if (path == SETTINGS && !file.isFile) {
                            val scratch = File(snapshot.path + ".preferences_pb")
                            try {
                                withSettingsFile(scratch) { settingsStore.writeSettings(it, settings) }
                                zip.add(scratch, SETTINGS)
                            } finally {
                                scratch.delete()
                            }
                        } else {
                            zip.add(file, path)
                        }
                    }
                }
                archive
            } catch (error: Throwable) {
                archive.delete()
                throw error
            } finally {
                snapshot.delete()
            }
        }
    }

    suspend fun stageRestore(archive: File) = ioLock.withLock {
        withContext(Dispatchers.IO) {
            require(!LocalRestoreTransaction.hasPending(root)) { "已有等待重启的本地备份" }
            val staging = Files.createTempDirectory(root.toPath(), STAGING).toFile()
            try {
                val incoming = File(staging, "incoming").apply { mkdir() }
                val paths = ZipFile(archive).use { zip ->
                    if (zip.getEntry(MANIFEST) != null) {
                        val marker = zip.getEntry(MANIFEST)
                        require(marker.size == FORMAT.length.toLong()) { "不支持这个备份版本" }
                        val version = zip.getInputStream(marker).use { it.readBytes().decodeToString() }
                        require(version == FORMAT) { "不支持这个备份版本" }
                        extractFull(zip, incoming)
                    } else {
                        extractLegacy(zip, incoming)
                    }
                }
                if (DATABASE in paths) {
                    validateDatabase(File(incoming, DATABASE))
                }
                if (SETTINGS in paths) {
                    withSettingsFile(File(incoming, SETTINGS)) { it.data.first() }
                }
                LocalRestoreTransaction.publish(root, staging, paths)
            } finally {
                remove(staging)
            }
        }
    }

    private fun extractFull(zip: ZipFile, incoming: File): List<String> {
        val workspaces = linkedSetOf<String>()
        val entries = hashSetOf<String>()
        for (entry in zip.entries()) {
            val name = archivePath(entry)
            require(entries.add(name)) { "备份包含重复数据项：$name" }
            if (name == MANIFEST) continue
            val workspace = workspacePath(name)
            require(workspace != null || name == DATABASE || name in appPaths ||
                directoryPaths.any { name.startsWith("$it/") }) {
                "备份包含不支持的数据项：$name"
            }
            require((name !in filePaths && name != DATABASE) || !entry.isDirectory) {
                "备份包含无效的文件类型"
            }
            require((name !in directoryPaths && name != workspace) || entry.isDirectory) {
                "备份包含无效的目录类型"
            }
            if (workspace != null) workspaces += workspace
            extract(zip, entry, File(incoming, name))
        }
        require(File(incoming, DATABASE).isFile) { "备份缺少数据库" }
        require(File(incoming, SETTINGS).isFile) { "备份缺少应用设置" }
        return databasePaths + appPaths + workspaces
    }

    private suspend fun extractLegacy(zip: ZipFile, incoming: File): List<String> {
        val settingsEntry = zip.getEntry("settings.json")
            ?: throw IllegalArgumentException("无法识别这个橘瓣备份文件")
        val paths = mutableListOf(SETTINGS)
        val oldSettings = File(incoming, "legacy-settings.json")
        extract(zip, settingsEntry, oldSettings)
        val settings = json.decodeFromString<Settings>(SettingsJsonMigrator.migrate(oldSettings.readText()))
        val preferenceFile = File(incoming, SETTINGS)
        preferenceFile.parentFile?.mkdirs()
        withSettingsFile(preferenceFile) { settingsStore.writeSettings(it, settings) }

        val oldDb = zip.getEntry("rikka_hub.db")
        val metadata = zip.getEntry("orangechat_journal.json")
        val stagedDatabase = File(incoming, DATABASE)
        if (oldDb != null || metadata != null) {
            paths += databasePaths
            stagedDatabase.parentFile?.mkdirs()
            if (oldDb == null) {
                snapshotDatabase(stagedDatabase)
            } else {
                extract(zip, oldDb, stagedDatabase)
                zip.getEntry("rikka_hub-wal")?.let { extract(zip, it, File(incoming, "$DATABASE-wal")) }
            }
        }

        for (entry in zip.entries()) {
            if (!entry.name.startsWith("upload/") && !entry.name.startsWith("skills/")) continue
            val name = archivePath(entry)
            val directory = name.substringBefore('/')
            val path = "files/$directory"
            if (path !in paths) {
                paths += path
                copyTree(File(root, path), File(incoming, path))
            }
            extract(zip, entry, File(incoming, "files/$name"), replace = true)
        }

        if (metadata != null && oldDb == null) {
            val oldMetadata = File(incoming, "legacy-journal.json")
            extract(zip, metadata, oldMetadata)
            val files = File(incoming, "files")
            val upload = "files/upload"
            if (upload !in paths) {
                copyTree(File(root, upload), File(incoming, upload))
            }
            withStagedDatabase(stagedDatabase) { staged ->
                staged.withTransaction {
                    val dao = staged.memoryImageDao()
                    restoreImageBackupMetadata(json.parseToJsonElement(oldMetadata.readText()), dao, files, json) {
                            collection, id, value ->
                        dao.upsertDocument(JournalDocumentEntity(collection, id, value.toString(), System.currentTimeMillis()))
                    }
                }
                checkpoint(staged)
            }
        }
        return paths
    }

    private fun snapshotDatabase(target: File) {
        // Use the same SQLite engine and extensions as Room. SQLite holds a read snapshot throughout VACUUM.
        database.openHelper.writableDatabase.execSQL("VACUUM INTO ?", arrayOf(target.absolutePath))
        check(target.isFile && target.length() > 0L) { "未能生成数据库快照" }
    }

    private fun validateDatabase(file: File) {
        require(file.isFile && file.length() >= 100L) { "备份数据库为空" }
        if (!File(file.path + "-wal").isFile) {
            RandomAccessFile(file, "r").use {
                it.seek(60) // SQLite header field PRAGMA user_version.
                require(it.readInt() > 0) { "备份缺少橘瓣数据库版本" }
            }
        }
        withStagedDatabase(file) { staged ->
            val db = staged.openHelper.writableDatabase
            db.query("PRAGMA quick_check").use { cursor ->
                check(cursor.moveToFirst() && cursor.getString(0) == "ok" && !cursor.moveToNext()) {
                    "备份数据库校验失败"
                }
            }
            checkpoint(staged)
        }
        remove(File(file.path + "-shm"))
        remove(File(file.path + "-wal"))
        remove(File(file.path + "-journal"))
    }

    private inline fun <T> withStagedDatabase(file: File, block: (AppDatabase) -> T): T {
        val staged = openAppDatabase(context, file.absolutePath)
        return try {
            block(staged)
        } finally {
            staged.close()
        }
    }

    private fun checkpoint(database: AppDatabase) {
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
            check(cursor.moveToFirst() && cursor.getInt(0) == 0) { "无法合并备份数据库日志" }
        }
    }

    private suspend fun <T> withSettingsFile(
        file: File,
        block: suspend (androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>) -> T,
    ): T {
        val job: Job = SupervisorJob()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
        return try {
            block(store)
        } finally {
            withContext(NonCancellable) { job.cancelAndJoin() }
        }
    }

    companion object {
        private const val TAG = "LocalBackup"
        private const val MANIFEST = "orangechat-local-backup"
        private const val FORMAT = "1"
        private const val STAGING = ".local-backup-stage-"
        private const val DATABASE = "databases/rikka_hub"
        private const val SETTINGS = "files/datastore/settings.preferences_pb"
        private val ioLock = Mutex()

        private val databasePaths = listOf(DATABASE, "$DATABASE-wal", "$DATABASE-shm", "$DATABASE-journal")
        private val directoryPaths = listOf(
            "upload", "skills", "studio", "stickers", "images", "input_backgrounds", "drawer_backgrounds",
            "avatar_frames", "bubble_backgrounds", "custom_fonts", "camera_captures", "workspace-agent",
        ).map { "files/$it" }
        private val filePaths = listOf("files/known_hosts", SETTINGS) + listOf(
            "rikkahub.preferences", "radio_studio_prefs", "orangechat_studio", "assistant_wake_queue",
            "autonomous_wake_prefs", "daily_checkin_reminder", "period_reminder", "insight_source_cooldowns",
            "aisay_poll_schedule", "aisay_poll_state", "music_credentials", "app_lock_store",
            "proactive_message_prefs", "diary_summary_prefs", "supabase_sync_prefs", "color_picker_memory",
        ).map { "shared_prefs/$it.xml" }

        private val appPaths = directoryPaths + filePaths

        fun applyPending(context: Context): Boolean? = LocalRestoreTransaction.applyPending(
            root = File(context.applicationInfo.dataDir),
            isDataPath = { it in databasePaths || it in appPaths || workspacePath(it) == it },
            onFailure = { Log.e(TAG, "Could not apply local restore", it) },
        )

        fun cleanCompletedRestore(context: Context) {
            runCatching { LocalRestoreTransaction.cleanCompleted(File(context.applicationInfo.dataDir)) }
                .onFailure { Log.w(TAG, "Could not clear finished restore", it) }
        }

        private fun workspacePaths(root: File): List<String> =
            File(root, "files/workspaces").listFiles().orEmpty()
                .filter { !Files.isSymbolicLink(it.toPath()) && it.isDirectory }
                .map { "files/workspaces/${it.name}/files" }

        private fun workspacePath(name: String): String? {
            val parts = name.split('/')
            if (parts.size < 4 || parts[0] != "files" || parts[1] != "workspaces" || parts[3] != "files") return null
            if (parts[2].isEmpty() || parts[2] == "." || parts[2] == "..") return null
            return parts.take(4).joinToString("/")
        }

        private fun archivePath(entry: ZipEntry): String {
            val name = entry.name.removeSuffix("/")
            require('\\' !in name && name.none(Char::isISOControl) && name.split('/').none { it.isEmpty() || it == "." || it == ".." }) {
                "备份中的路径无效"
            }
            return name
        }

        private fun extract(zip: ZipFile, entry: ZipEntry, target: File, replace: Boolean = false) {
            if (entry.isDirectory) {
                check(target.isDirectory || target.mkdirs()) { "无法创建备份目录" }
                return
            }
            require(replace || !exists(target)) { "备份包含重复文件" }
            target.parentFile?.mkdirs()
            CheckedInputStream(zip.getInputStream(entry), CRC32()).use { input ->
                val count = FileOutputStream(target).use(input::copyTo)
                require(count == entry.size && input.checksum.value == entry.crc) { "备份文件损坏：${entry.name}" }
            }
        }

        private fun ZipOutputStream.add(file: File, path: String) {
            if (Files.isSymbolicLink(file.toPath())) return
            if (file.isDirectory) {
                putNextEntry(ZipEntry("$path/"))
                closeEntry()
                val children = checkNotNull(file.listFiles()) { "无法读取 $path" }
                children.forEach { add(it, "$path/${it.name}") }
            } else if (file.isFile) {
                file.inputStream().buffered().use { input ->
                    putNextEntry(ZipEntry(path))
                    input.copyTo(this)
                    closeEntry()
                }
            }
        }

        private fun copyTree(source: File, destination: File) {
            if (Files.isSymbolicLink(source.toPath())) return
            if (source.isDirectory) {
                check(destination.isDirectory || destination.mkdirs())
                checkNotNull(source.listFiles()).forEach { copyTree(it, File(destination, it.name)) }
            } else if (source.isFile) {
                source.copyTo(destination, overwrite = true)
            }
        }

    }
}
