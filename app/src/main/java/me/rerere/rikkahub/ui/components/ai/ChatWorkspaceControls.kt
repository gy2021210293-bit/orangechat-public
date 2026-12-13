package me.rerere.rikkahub.ui.components.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.File02
import me.rerere.hugeicons.stroke.Folder01
import androidx.compose.ui.text.TextRange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import me.rerere.rikkahub.data.repository.WorkspaceRepository
import me.rerere.rikkahub.ui.components.ai.completion.WorkspaceIgnoreMatcher
import me.rerere.workspace.WorkspaceFileEntry
import me.rerere.workspace.WorkspaceStorageArea
import kotlin.uuid.Uuid

private val workspaceMention = Regex("""(?:^|\s)@(?:"((?:\\.|[^"\\])*)|([^\s@"\\]*))\z""")
private val escapedPathCharacter = Regex("""\\(["\\])""")

@Composable
internal fun WorkspacePathSuggestions(
    repository: WorkspaceRepository,
    workspaceId: Uuid?,
    cwd: String?,
    input: TextFieldState,
) {
    val cursor = input.selection.end
    val prefix = input.text.take(cursor).toString()
    val mention = workspaceMention.find(prefix)
    val quoted = mention?.groups?.get(1)
    val query = quoted?.value?.let { escapedPathCharacter.replace(it) { match -> match.groupValues[1] } }
        ?: mention?.groups?.get(2)?.value
    val entries by produceState(emptyList<WorkspaceFileEntry>(), workspaceId, cwd, query) {
        value = emptyList()
        val id = workspaceId ?: return@produceState
        val filter = query ?: return@produceState
        delay(120)
        try {
            value = findWorkspacePaths(repository, id.toString(), cwd.orEmpty(), filter)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            value = emptyList()
        }
    }
    if (mention == null || !input.selection.collapsed || entries.isEmpty()) return
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    val position = remember(gap) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize,
            ) = IntOffset(
                ((windowSize.width - popupContentSize.width) / 2).coerceAtLeast(0),
                (anchorBounds.top - popupContentSize.height - gap).coerceAtLeast(0),
            )
        }
    }
    Popup(popupPositionProvider = position, properties = PopupProperties(focusable = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 6.dp,
        ) {
            LazyColumn(Modifier.heightIn(max = 168.dp).padding(vertical = 4.dp)) {
                items(entries, key = { it.path }) { entry ->
                    Surface(onClick = {
                        if (input.text.take(cursor).toString() == prefix && input.selection.end == cursor) {
                            val start = mention.range.first + if (mention.value.first().isWhitespace()) 1 else 0
                            val path = "/workspace/${entry.path}" + if (entry.isDirectory) "/" else ""
                            val needsQuotes = quoted != null || path.any { it.isWhitespace() || it in "@\"\\" }
                            val escaped = if (needsQuotes) path.replace("\\", "\\\\").replace("\"", "\\\"") else path
                            val replacement = buildString {
                                append('@')
                                if (needsQuotes) append('"')
                                append(escaped)
                                if (!entry.isDirectory) {
                                    if (needsQuotes) append('"')
                                    append(' ')
                                }
                            }
                            input.edit {
                                replace(start, cursor, replacement)
                                selection = TextRange(start + replacement.length)
                            }
                        }
                    }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                if (entry.isDirectory) HugeIcons.Folder01 else HugeIcons.File02,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(entry.name, style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "/workspace" + entry.path.substringBeforeLast('/', "").let {
                                        if (it.isEmpty()) "" else "/$it"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private suspend fun findWorkspacePaths(
    repository: WorkspaceRepository,
    id: String,
    cwd: String,
    input: String,
): List<WorkspaceFileEntry> {
    val base = cwd.removePrefix("/workspace/").removePrefix("/workspace").trim('/')
    val absolute = input.startsWith("/")
    val normalized = input.removePrefix("/workspace/").trimStart('/')
    val query = if (absolute || base.isEmpty()) normalized else "$base/$normalized"
    val collected = mutableListOf<WorkspaceFileEntry>()
    val queue = ArrayDeque<Pair<String, WorkspaceIgnoreMatcher>>().apply { add("" to WorkspaceIgnoreMatcher()) }
    repeat(80) {
        val (directory, inherited) = queue.removeFirstOrNull() ?: return@repeat
        val ignorePath = if (directory.isEmpty()) ".gitignore" else "$directory/.gitignore"
        val matcher = try {
            inherited.withGitignore(directory, repository.readText(id, ignorePath))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            inherited
        }
        for (entry in repository.listFiles(id, WorkspaceStorageArea.FILES, directory)) {
            if (matcher.isIgnored(entry.path, entry.isDirectory)) continue
            if (entry.isDirectory && (query.startsWith("${entry.path}/", ignoreCase = true) ||
                    entry.path.startsWith(query.substringBeforeLast('/', ""), ignoreCase = true))) {
                queue.add(entry.path to matcher)
            }
            if (entry.path.startsWith(query, ignoreCase = true) ||
                (!query.contains('/') && entry.name.contains(query, ignoreCase = true))) {
                collected += entry
            }
        }
    }
    return collected.sortedWith(compareBy({ !it.path.startsWith(query, ignoreCase = true) }, { it.path.length }))
        .take(5)
}
