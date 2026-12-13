package me.rerere.rikkahub.ui.components.message

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens

internal data class AutonomousWakeSummary(
    val nextStep: String?,
    val wakeDelayMinutes: Int?,
    val wakeReason: String?,
) {
    val hasContent: Boolean
        get() = nextStep != null || wakeDelayMinutes != null || wakeReason != null
}

@Composable
internal fun AutonomousWakeSummaryBlock(
    summary: AutonomousWakeSummary,
    modifier: Modifier = Modifier,
) {
    if (!summary.hasContent) return

    val isDark = LocalDarkMode.current
    val colors = MaterialTheme.colorScheme
    val tokens = MaterialTheme.chatUiTokens
    val accentText = remember(isDark, tokens.accentHighlight) {
        if (isDark) lerp(tokens.accentHighlight, Color.White, 0.28f)
        else lerp(tokens.accentHighlight, Color.Black, 0.12f)
    }
    val hairline = if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFF3C3046).copy(alpha = 0.10f)

    Column(
        modifier = modifier
            .widthIn(min = 220.dp, max = 320.dp)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "唤醒小结",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accentText,
            )
            summary.wakeDelayMinutes?.let { minutes ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.accentHighlight.copy(alpha = if (isDark) 0.22f else 0.13f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "${formatWakeDelay(minutes)}后再醒",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Medium,
                        color = accentText,
                    )
                }
            }
        }

        summary.nextStep?.let { thought ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(1.dp))
                        .background(tokens.accentHighlight.copy(alpha = 0.78f)),
                )
                Text(
                    text = thought,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface,
                    lineHeight = 19.sp,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        summary.wakeReason?.let { reason ->
            HorizontalDivider(color = hairline)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "原因",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = reason,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    lineHeight = 16.sp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun formatWakeDelay(minutes: Int): String {
    val hours = minutes / 60
    val remainingMinutes = minutes % 60
    return when {
        hours == 0 -> "$minutes 分钟"
        remainingMinutes == 0 -> "$hours 小时"
        else -> "$hours 小时 $remainingMinutes 分钟"
    }
}
