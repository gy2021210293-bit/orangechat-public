package me.rerere.rikkahub.data.ai.desire

import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

/** Resolves a local clock time to the next occurrence and validates the requested wait. */
internal fun resolveWakeTimeTarget(value: String, now: ZonedDateTime): ZonedDateTime {
    require(Regex("[0-9]{2}:[0-9]{2}").matches(value)) { "时间格式必须为 HH:mm" }
    val time = runCatching { LocalTime.parse(value) }.getOrElse { throw IllegalArgumentException("时间无效") }
    var target = now.toLocalDate().atTime(time).atZone(now.zone)
    if (!target.isAfter(now)) target = now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
    val wait = Duration.between(now.toInstant(), target.toInstant())
    require(wait < Duration.ofHours(24) &&
        ((wait >= Duration.ofMinutes(15) && wait <= Duration.ofMinutes(180)) || wait >= Duration.ofMinutes(420))) {
        "唤醒时间须在15至180分钟或7小时以上、不足24小时后"
    }
    return target
}
