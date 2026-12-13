/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.tools

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private fun getDefaultCalendarId(context: Context): Long? {
    val cursor = context.contentResolver.query(
        CalendarContract.Calendars.CONTENT_URI,
        arrayOf(CalendarContract.Calendars._ID),
        "${CalendarContract.Calendars.IS_PRIMARY} = 1",
        null,
        null
    )
    cursor?.use {
        if (it.moveToFirst()) return it.getLong(0)
    }
    // Fallback: get first writable calendar
    val cursor2 = context.contentResolver.query(
        CalendarContract.Calendars.CONTENT_URI,
        arrayOf(CalendarContract.Calendars._ID),
        null, null, null
    )
    cursor2?.use {
        if (it.moveToFirst()) return it.getLong(0)
    }
    return null
}

fun createCalendarTool(context: Context, store: me.rerere.rikkahub.data.datastore.SettingsStore? = null): Tool = Tool(
    name = "calendar_tool",
    needsApproval = true,
    description = "Read and manage calendar events on the device. " +
        "Supports reading events in a time range, creating new events, updating existing events by ID, deleting events by ID, and setting the reply rhythm of an identified event on explicit request. " +
        "Requires READ_CALENDAR and WRITE_CALENDAR permissions.",
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                putJsonObject("action") {
                    put("type", JsonPrimitive("string"))
                    put("description", JsonPrimitive("Action to perform: 'read' (query events), 'create' (add new event), 'update' (edit existing event by ID), 'delete' (remove event by ID)"))
                    put("enum", buildJsonArray {
                        add(JsonPrimitive("read"))
                        add(JsonPrimitive("create"))
                        add(JsonPrimitive("update"))
                        add(JsonPrimitive("delete"))
                        if (store != null) add(JsonPrimitive("set_reply_rhythm"))
                    })
                }
                putJsonObject("start_time_ms") {
                    put("type", JsonPrimitive("integer"))
                    put("description", JsonPrimitive("Start time in ms since epoch. For 'read': query start (default: now). For 'create': event start (required). For 'update': optional new start; the duration is kept if end is omitted."))
                }
                putJsonObject("end_time_ms") {
                    put("type", JsonPrimitive("integer"))
                    put("description", JsonPrimitive("End time in ms since epoch. For 'read': query end (default: 7 days from now). For 'create': event end (required). For 'update': optional new end."))
                }
                putJsonObject("title") {
                    put("type", JsonPrimitive("string"))
                    put("description", JsonPrimitive("Event title. Required for 'create', optional for 'update'."))
                }
                putJsonObject("description") {
                    put("type", JsonPrimitive("string"))
                    put("description", JsonPrimitive("Event description. Optional for 'create' and 'update'. Pass an empty string to clear it on update."))
                }
                putJsonObject("calendar_id") {
                    put("type", JsonPrimitive("integer"))
                    put("description", JsonPrimitive("Calendar ID. For 'create': target calendar (default: primary). For 'read': filter by calendar (optional)."))
                }
                putJsonObject("event_id") {
                    put("type", JsonPrimitive("integer"))
                    put("description", JsonPrimitive("Event ID. Required for 'update' and 'delete'. Read first to identify the event."))
                }
                if (store != null) putJsonObject("reply_rhythm") {
                    put("type", JsonPrimitive("string"))
                    put("description", JsonPrimitive("After reading and uniquely identifying the event, set CHAT, GLANCE, SLOW, NONE or CLEAR. Pass calendar_id and event_id from read. For this occurrence only, also pass its start_time_ms."))
                    put("enum", buildJsonArray {
                        listOf("CHAT", "GLANCE", "SLOW", "NONE", "CLEAR").forEach { add(JsonPrimitive(it)) }
                    })
                }
                putJsonObject("limit") {
                    put("type", JsonPrimitive("integer"))
                    put("description", JsonPrimitive("Max events to return for 'read' action (default 20)"))
                }
            },
            required = listOf("action")
        )
    },
    execute = { args ->
        val params = args.jsonObject
        val action = params["action"]?.jsonPrimitive?.contentOrNull ?: ""
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

        try {
            when (action) {
                "read" -> {
                    val now = System.currentTimeMillis()
                    val startTimeMs = params["start_time_ms"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: now
                    val endTimeMs = params["end_time_ms"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: (now + 7L * 24 * 60 * 60 * 1000)
                    val limit = params["limit"]?.jsonPrimitive?.intOrNull ?: 20
                    val calendarId = params["calendar_id"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()

                    val instancesUri = CalendarContract.Instances.CONTENT_URI.buildUpon()
                        .appendPath(startTimeMs.toString())
                        .appendPath(endTimeMs.toString())
                        .build()

                    val cursor = context.contentResolver.query(
                        instancesUri,
                        arrayOf(
                            CalendarContract.Instances.EVENT_ID,
                            CalendarContract.Instances.TITLE,
                            CalendarContract.Instances.DESCRIPTION,
                            CalendarContract.Instances.BEGIN,
                            CalendarContract.Instances.END,
                            CalendarContract.Instances.CALENDAR_ID,
                            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
                            CalendarContract.Instances.EVENT_LOCATION
                        ),
                        if (calendarId != null) "${CalendarContract.Instances.CALENDAR_ID} = ?" else null,
                        if (calendarId != null) arrayOf(calendarId.toString()) else null,
                        "${CalendarContract.Instances.BEGIN} ASC"
                    )

                    if (cursor == null) {
                        return@Tool listOf(UIMessagePart.Text(
                            buildJsonObject {
                                put("success", false)
                                put("error", JsonPrimitive("Unable to access calendar. Permission may not be granted."))
                            }.toString()
                        ))
                    }

                    val events = buildJsonArray {
                        cursor.use {
                            var count = 0
                            while (it.moveToNext() && count < limit) {
                                add(buildJsonObject {
                                    put("event_id", it.getLong(0))
                                    put("title", JsonPrimitive(it.getString(1) ?: ""))
                                    put("description", JsonPrimitive(it.getString(2) ?: ""))
                                    put("start_time", JsonPrimitive(dateFormat.format(Date(it.getLong(3)))))
                                    put("end_time", JsonPrimitive(dateFormat.format(Date(it.getLong(4)))))
                                    put("start_time_ms", it.getLong(3))
                                    put("end_time_ms", it.getLong(4))
                                    put("calendar_id", it.getLong(5))
                                    put("calendar_name", JsonPrimitive(it.getString(6) ?: ""))
                                    put("location", JsonPrimitive(it.getString(7) ?: ""))
                                })
                                count++
                            }
                        }
                    }

                    listOf(UIMessagePart.Text(
                        buildJsonObject {
                            put("success", true)
                            put("action", JsonPrimitive("read"))
                            put("count", events.size)
                            put("events", events)
                        }.toString()
                    ))
                }

                "create" -> {
                    val title = params["title"]?.jsonPrimitive?.contentOrNull
                    if (title.isNullOrBlank()) {
                        return@Tool listOf(UIMessagePart.Text(
                            buildJsonObject {
                                put("success", false)
                                put("error", JsonPrimitive("Title is required for creating an event"))
                            }.toString()
                        ))
                    }
                    val startTimeMs = params["start_time_ms"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                    val endTimeMs = params["end_time_ms"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                    if (startTimeMs == null || endTimeMs == null) {
                        return@Tool listOf(UIMessagePart.Text(
                            buildJsonObject {
                                put("success", false)
                                put("error", JsonPrimitive("start_time_ms and end_time_ms are required for creating an event"))
                            }.toString()
                        ))
                    }
                    val description = params["description"]?.jsonPrimitive?.contentOrNull ?: ""
                    val calendarId = params["calendar_id"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                        ?: getDefaultCalendarId(context)
                        ?: return@Tool listOf(UIMessagePart.Text(
                            buildJsonObject {
                                put("success", false)
                                put("error", JsonPrimitive("No writable calendar found on device"))
                            }.toString()
                        ))

                    val values = ContentValues().apply {
                        put(CalendarContract.Events.CALENDAR_ID, calendarId)
                        put(CalendarContract.Events.TITLE, title)
                        put(CalendarContract.Events.DESCRIPTION, description)
                        put(CalendarContract.Events.DTSTART, startTimeMs)
                        put(CalendarContract.Events.DTEND, endTimeMs)
                        put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
                    }
                    val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                    if (uri != null) {
                        listOf(UIMessagePart.Text(
                            buildJsonObject {
                                put("success", true)
                                put("action", JsonPrimitive("create"))
                                put("event_id", uri.lastPathSegment?.toLongOrNull() ?: -1)
                                put("title", JsonPrimitive(title))
                                put("start_time", JsonPrimitive(dateFormat.format(Date(startTimeMs))))
                                put("end_time", JsonPrimitive(dateFormat.format(Date(endTimeMs))))
                                put("calendar_id", calendarId)
                                put("message", JsonPrimitive("Event created successfully"))
                            }.toString()
                        ))
                    } else {
                        listOf(UIMessagePart.Text(
                            buildJsonObject {
                                put("success", false)
                                put("error", JsonPrimitive("Failed to create event"))
                            }.toString()
                        ))
                    }
                }

                "update" -> {
                    val eventId = requireNotNull(params["event_id"]?.jsonPrimitive?.contentOrNull?.toLongOrNull())
                    require(eventId > 0) { "Invalid event ID" }
                    val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
                    val values = ContentValues()
                    params["title"]?.jsonPrimitive?.contentOrNull?.let { title ->
                        require(title.isNotBlank()) { "Event title cannot be blank" }
                        values.put(CalendarContract.Events.TITLE, title)
                    }
                    params["description"]?.jsonPrimitive?.contentOrNull?.let {
                        values.put(CalendarContract.Events.DESCRIPTION, it)
                    }
                    val newStart = params["start_time_ms"]?.jsonPrimitive?.contentOrNull?.toLong()
                    val newEnd = params["end_time_ms"]?.jsonPrimitive?.contentOrNull?.toLong()
                    if (newStart != null || newEnd != null) {
                        val columns = arrayOf(
                            CalendarContract.Events.DTSTART,
                            CalendarContract.Events.DTEND,
                            CalendarContract.Events.RRULE,
                            CalendarContract.Events.RDATE,
                            CalendarContract.Events.ORIGINAL_ID,
                            CalendarContract.Events.ORIGINAL_SYNC_ID,
                            CalendarContract.Events.ALL_DAY,
                        )
                        context.contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
                            require(cursor.moveToFirst()) { "Event not found" }
                            require(cursor.getString(2).isNullOrBlank() && cursor.getString(3).isNullOrBlank() &&
                                cursor.isNull(4) && cursor.getString(5).isNullOrBlank() && cursor.getInt(6) == 0
                            ) { "Use the system calendar to reschedule recurring or all-day events" }
                            val oldStart = cursor.getLong(0)
                            val oldEnd = cursor.getLong(1)
                            val start = newStart ?: oldStart
                            val end = newEnd ?: Math.addExact(start, Math.subtractExact(oldEnd, oldStart))
                            require(end > start) { "Event end must be after its start" }
                            values.put(CalendarContract.Events.DTSTART, start)
                            values.put(CalendarContract.Events.DTEND, end)
                        } ?: error("Unable to read event")
                    }
                    require(values.size() > 0) { "Supply a title, description, or new event time" }
                    val updated = context.contentResolver.update(uri, values, null, null) == 1
                    listOf(UIMessagePart.Text(buildJsonObject {
                        put("success", updated)
                        put("action", "update")
                        put("event_id", eventId)
                        if (!updated) put("error", "Event not found or calendar is not writable")
                    }.toString()))
                }

                "set_reply_rhythm" -> {
                    requireNotNull(store)
                    val calendarId = requireNotNull(params["calendar_id"]?.jsonPrimitive?.contentOrNull?.toLongOrNull())
                    val eventId = requireNotNull(params["event_id"]?.jsonPrimitive?.contentOrNull?.toLongOrNull())
                    val start = params["start_time_ms"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                    val rhythm = requireNotNull(params["reply_rhythm"]?.jsonPrimitive?.contentOrNull)
                    val uri = if (start == null) CalendarContract.Events.CONTENT_URI else
                        CalendarContract.Instances.CONTENT_URI.buildUpon()
                            .appendPath(start.toString()).appendPath((start + 1).toString()).build()
                    val idField = if (start == null) CalendarContract.Events._ID else CalendarContract.Instances.EVENT_ID
                    val filter = "$idField = ? AND calendar_id = ?" + if (start == null) "" else " AND begin = ?"
                    val filterArgs = listOfNotNull(eventId.toString(), calendarId.toString(), start?.toString()).toTypedArray()
                    val key = context.contentResolver.query(
                        uri,
                        arrayOf(CalendarContract.Events.ORIGINAL_ID, CalendarContract.Events.ORIGINAL_INSTANCE_TIME),
                        filter,
                        filterArgs,
                        null,
                    )?.use { cursor ->
                        if (!cursor.moveToFirst()) return@use null
                        val series = if (cursor.isNull(0)) eventId else cursor.getLong(0)
                        val original = if (cursor.isNull(1)) start else cursor.getLong(1)
                        if (start == null) "$calendarId:$series" else "$calendarId:$series:$original"
                    } ?: error("未找到对应的日历事项")
                    store.setCalendarReplyRhythm(
                        key, if (rhythm == "CLEAR") null else
                            me.rerere.rikkahub.data.datastore.ReplyRhythm.valueOf(rhythm)
                    )
                    listOf(UIMessagePart.Text("已更新该事项的回复节奏"))
                }

                "delete" -> {
                    val eventId = params["event_id"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                    if (eventId == null) {
                        return@Tool listOf(UIMessagePart.Text(
                            buildJsonObject {
                                put("success", false)
                                put("error", JsonPrimitive("event_id is required for deleting an event"))
                            }.toString()
                        ))
                    }

                    val uri = CalendarContract.Events.CONTENT_URI.buildUpon()
                        .appendPath(eventId.toString())
                        .build()
                    val deletedRows = context.contentResolver.delete(uri, null, null)

                    listOf(UIMessagePart.Text(
                        buildJsonObject {
                            put("success", deletedRows > 0)
                            put("action", JsonPrimitive("delete"))
                            put("event_id", eventId)
                            if (deletedRows > 0) put("message", JsonPrimitive("Event deleted successfully")) else put("error", JsonPrimitive("Event not found or already deleted"))
                        }.toString()
                    ))
                }

                else -> listOf(UIMessagePart.Text(
                    buildJsonObject {
                        put("success", false)
                        put("error", JsonPrimitive("Unknown action: $action. Supported: read, create, update, delete"))
                    }.toString()
                ))
            }
        } catch (e: SecurityException) {
            listOf(UIMessagePart.Text(
                buildJsonObject {
                    put("success", false)
                    put("error", JsonPrimitive("Calendar permission not granted: ${e.message}"))
                }.toString()
            ))
        } catch (e: Exception) {
            listOf(UIMessagePart.Text(
                buildJsonObject {
                    put("success", false)
                    put("error", JsonPrimitive(e.message ?: "Unknown error"))
                }.toString()
            ))
        }
    }
)