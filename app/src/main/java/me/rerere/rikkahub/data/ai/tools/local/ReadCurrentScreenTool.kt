/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.tools.local

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.text.InputType
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.service.ActionLogEntry
import me.rerere.rikkahub.service.RikkaAccessibilityService

/** 单次返回文本的最大字符上限（默认 1,500） */
private const val SCREEN_TEXT_CHAR_LIMIT = 1500

/**
 * 判断 InputType 是否为密码类型（结合 TYPE_MASK_CLASS 与 TYPE_MASK_VARIATION 正确提取枚举）。
 */
internal fun isPasswordInputType(inputType: Int): Boolean {
    val classType = inputType and InputType.TYPE_MASK_CLASS
    val variation = inputType and InputType.TYPE_MASK_VARIATION
    return (classType == InputType.TYPE_CLASS_TEXT && (
        variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
        variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
        variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
    )) || (classType == InputType.TYPE_CLASS_NUMBER && (
        variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
    ))
}

/**
 * 判断是否为密码类节点，涉及密码的节点或容器直接跳过。
 */
internal fun isPasswordNode(node: AccessibilityNodeInfo): Boolean {
    if (node.isPassword) return true
    if (isPasswordInputType(node.inputType)) return true
    val viewId = node.viewIdResourceName
    if (viewId != null && viewId.contains("password", ignoreCase = true)) return true
    return false
}

/**
 * 遍历无障碍节点树，按自然阅读顺序提取所有可见文字行。
 * 跳过密码输入节点与未暴露文字的节点。
 * 剪枝策略：遇到密码节点或密码容器时，直接剪枝跳过其整棵子树，避免子节点内容泄露。
 */
private fun collectVisibleTextCandidates(
    root: AccessibilityNodeInfo,
    skipTitle: String? = null,
    cap: Int = 2000,
): List<String> {
    val candidates = mutableListOf<String>()
    var count = 0

    fun walk(node: AccessibilityNodeInfo) {
        if (count >= cap) return
        if (!node.isVisibleToUser) return
        // 剪枝：密码节点（或包含 password 的控件/容器）整棵子树直接跳过
        if (isPasswordNode(node)) return

        val text = node.text?.toString()?.trim().orEmpty()
        val cd = node.contentDescription?.toString()?.trim().orEmpty()
        val line = when {
            text.isNotEmpty() && cd.isNotEmpty() -> {
                if (text.equals(cd, ignoreCase = true)) text
                else if (text.contains(cd, ignoreCase = true)) text
                else if (cd.contains(text, ignoreCase = true)) cd
                else "$text $cd"
            }
            text.isNotEmpty() -> text
            else -> cd
        }

        if (line.isNotEmpty()) {
            if (skipTitle == null || !line.equals(skipTitle, ignoreCase = true)) {
                if (candidates.lastOrNull() != line) {
                    candidates.add(line)
                    count++
                }
            }
        }

        for (i in 0 until node.childCount) {
            if (count >= cap) break
            val child = node.getChild(i) ?: continue
            walk(child)
        }
    }

    walk(root)
    return candidates
}

/**
 * 限制返回文字总量不超过 [maxChars] 字符。
 * 超出时截断并标记 truncated = true。
 */
internal fun truncateScreenText(candidates: List<String>, maxChars: Int = SCREEN_TEXT_CHAR_LIMIT): Pair<String, Boolean> {
    var charCount = 0
    var truncated = false
    val result = mutableListOf<String>()

    for (line in candidates) {
        val extra = if (result.isEmpty()) line.length else line.length + 1
        if (charCount + extra > maxChars) {
            val remaining = maxChars - charCount - (if (result.isEmpty()) 0 else 1)
            if (remaining > 20) {
                result.add(line.take(remaining))
            }
            truncated = true
            break
        }
        result.add(line)
        charCount += extra
    }

    return Pair(result.joinToString("\n"), truncated)
}

/**
 * 读取屏幕工具。
 *
 * 无需参数，只在 AI 明确调用时读取当前活动窗口：
 * - `app`      : App 名称（包名解析为应用名，解析失败时返回包名）
 * - `title`    : 页面标题（能识别到时返回，拿不到时省略）
 * - `text`     : 屏幕上可见文字（按阅读顺序，换行分隔，上限 1,500 字符）
 * - `truncated`: 是否达到字符上限截断
 *
 * 锁屏、权限未开、窗口不可读时返回明确的错误原因。
 * 全程无点击、无滑动、无截图，不调用二次模型做摘要。
 */
fun readCurrentScreenTool(context: Context): Tool = Tool(
    name = "read_current_screen",
    description = "Read the visible text and window info of the current active screen. Returns app name, page title (if available), and visible text in reading order. No screenshot, no gesture interaction, password fields skipped.",
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {},
            required = emptyList(),
        )
    },
    execute = execute@ { _ ->
        // 1. 检查锁屏状态
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguardManager?.isKeyguardLocked == true) {
            return@execute listOf(
                UIMessagePart.Text(
                    buildJsonObject {
                        put("error", "screen_locked")
                        put("reason", "手机当前处于锁屏状态，无法读取屏幕内容")
                    }.toString()
                )
            )
        }

        // 2. 检查无障碍权限是否开启
        if (!AccessibilityServiceHandle.isEnabledInSettings(context)) {
            return@execute listOf(
                UIMessagePart.Text(
                    buildJsonObject {
                        put("error", "permission_not_granted")
                        put("reason", "无障碍权限未开启，请在系统设置中为橘瓣开启无障碍服务")
                    }.toString()
                )
            )
        }

        // 3. 检查无障碍服务是否正在运行
        if (!AccessibilityServiceHandle.isRunning()) {
            return@execute listOf(
                UIMessagePart.Text(
                    buildJsonObject {
                        put("error", "service_not_running")
                        put("reason", "无障碍服务未处于运行状态")
                    }.toString()
                )
            )
        }

        val payload = AccessibilityServiceHandle.withService { svc ->
            val root = svc.rootInActiveWindow
            if (root == null) {
                svc.appendLog(
                    ActionLogEntry(
                        type = "read_current_screen",
                        paramsSummary = "window_not_readable",
                        success = false,
                        timestampMs = System.currentTimeMillis(),
                    )
                )
                return@withService buildJsonObject {
                    put("error", "window_not_readable")
                    put("reason", "当前活动窗口不可读，可能处于系统界面、安全防护页面或自绘界面")
                }
            }

            val pkg = root.packageName?.toString().orEmpty()

            // 包名解析为可见应用名
            val appLabel: String = if (pkg.isNotEmpty()) {
                try {
                    val pm = context.packageManager
                    val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getApplicationInfo(pkg, 0)
                    }
                    pm.getApplicationLabel(appInfo).toString()
                } catch (_: Exception) {
                    pkg
                }
            } else {
                "未知应用"
            }

            // 识别页面标题（root.window?.title 或 API 28+ 的 paneTitle）
            val windowTitle = root.window?.title?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    root.paneTitle?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                } else {
                    null
                }

            val candidates = collectVisibleTextCandidates(root, skipTitle = windowTitle)
            val (text, truncated) = truncateScreenText(candidates)

            svc.appendLog(
                ActionLogEntry(
                    type = "read_current_screen",
                    paramsSummary = "app=$pkg lines=${candidates.size} chars=${text.length} truncated=$truncated",
                    success = true,
                    timestampMs = System.currentTimeMillis(),
                )
            )

            buildJsonObject {
                put("app", appLabel)
                if (windowTitle != null) {
                    put("title", windowTitle)
                }
                put("text", text)
                put("truncated", truncated)
            }
        }

        listOf(UIMessagePart.Text(payload.toString()))
    }
)
