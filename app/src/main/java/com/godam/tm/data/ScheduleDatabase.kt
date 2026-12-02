package com.godam.tm.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.godam.tm.BuildConfig
import com.godam.tm.domain.*
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class ScheduleDatabase(context: Context, name: String = BuildConfig.DATABASE_NAME) : SQLiteOpenHelper(context, name, null, 11) {
    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE schedules (
                id TEXT PRIMARY KEY NOT NULL,
                title TEXT NOT NULL CHECK(length(trim(title)) BETWEEN 1 AND 100),
                date INTEGER NOT NULL,
                start_minute INTEGER NOT NULL CHECK(start_minute BETWEEN 0 AND 1439),
                end_minute INTEGER NOT NULL CHECK(end_minute > start_minute AND end_minute <= 1439),
                location TEXT NOT NULL DEFAULT '' CHECK(length(location) <= 200),
                repeat_mask INTEGER NOT NULL DEFAULT 0 CHECK(repeat_mask BETWEEN 0 AND 127),
                departure TEXT,
                alert_enabled INTEGER NOT NULL DEFAULT 1,
                display_color TEXT NOT NULL DEFAULT 'AUTO',
                repeat_start INTEGER,
                repeat_end INTEGER
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX schedules_date ON schedules(date, start_minute)")
        createDepartureTables(db)
        createAlarmTable(db)
        createPreparationTables(db)
        createTaskTables(db)
        createOccurrenceExclusions(db)
        createOccurrenceTimes(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        check(oldVersion in 1..10 && newVersion == 11) { "Missing database migration: $oldVersion to $newVersion" }
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE schedules ADD COLUMN departure TEXT")
            createDepartureTables(db)
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE schedules ADD COLUMN alert_enabled INTEGER NOT NULL DEFAULT 1")
            createAlarmTable(db)
        }
        if (oldVersion < 4) createPreparationTables(db)
        if (oldVersion < 5) createTaskTables(db)
        if (oldVersion < 6) createOccurrenceExclusions(db)
        if (oldVersion in 5..6) db.execSQL("ALTER TABLE suggestion_draft ADD COLUMN request_id TEXT")
        if (oldVersion < 8) db.execSQL("ALTER TABLE schedules ADD COLUMN display_color TEXT NOT NULL DEFAULT 'AUTO'")
        if (oldVersion < 9) createOccurrenceTimes(db)
        if (oldVersion < 10) {
            db.execSQL("ALTER TABLE schedules ADD COLUMN repeat_start INTEGER")
            db.execSQL("ALTER TABLE schedules ADD COLUMN repeat_end INTEGER")
        }
        if (oldVersion >= 5) db.execSQL("ALTER TABLE tasks ADD COLUMN due_minute INTEGER CHECK(due_minute BETWEEN 0 AND 1439)")
    }

    private fun createOccurrenceExclusions(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE schedule_exclusions (
            schedule_id TEXT NOT NULL REFERENCES schedules(id) ON DELETE CASCADE,
            day INTEGER NOT NULL, PRIMARY KEY (schedule_id, day))""")
    }

    fun excludeOccurrence(id: String, day: LocalDate) {
        val schedule = checkNotNull(find(id))
        if (schedule.repeatMask != 0 && day in schedule.excludedDays) return
        check(schedule.repeatMask != 0 && schedule.occursOn(day)) { "Not a recurring occurrence" }
        writableDatabase.insertOrThrow("schedule_exclusions", null, ContentValues().apply {
            put("schedule_id", id)
            put("day", day.toEpochDay())
        })
    }

    private fun createOccurrenceTimes(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE schedule_occurrence_times (
            schedule_id TEXT NOT NULL REFERENCES schedules(id) ON DELETE CASCADE,
            day INTEGER NOT NULL,
            start_minute INTEGER NOT NULL CHECK(start_minute BETWEEN 0 AND 1439),
            end_minute INTEGER NOT NULL CHECK(end_minute > start_minute AND end_minute <= 1439),
            PRIMARY KEY (schedule_id, day))""")
    }

    internal fun setOccurrenceTime(id: String, day: LocalDate, time: ScheduleTime) {
        val schedule = checkNotNull(find(id)) { "Schedule no longer exists" }
        check(schedule.repeatMask != 0 && schedule.occursOn(day)) { "Not a recurring occurrence" }
        val values = ContentValues().apply {
            put("schedule_id", id)
            put("day", day.toEpochDay())
            put("start_minute", time.startMinute)
            put("end_minute", time.endMinute)
        }
        check(writableDatabase.insertWithOnConflict("schedule_occurrence_times", null, values,
            SQLiteDatabase.CONFLICT_REPLACE) != -1L)
    }

    private fun createTaskTables(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE tasks (
            id TEXT PRIMARY KEY NOT NULL, day INTEGER NOT NULL,
            name TEXT NOT NULL CHECK(length(trim(name)) BETWEEN 1 AND 100),
            schedule_id TEXT REFERENCES schedules(id) ON DELETE SET NULL,
            completed INTEGER NOT NULL DEFAULT 0 CHECK(completed IN (0, 1)),
            due_minute INTEGER CHECK(due_minute BETWEEN 0 AND 1439))""")
        db.execSQL("CREATE INDEX tasks_day ON tasks(day)")
        db.execSQL("""CREATE TABLE suggestion_draft (
            id INTEGER PRIMARY KEY CHECK(id = 1), content TEXT NOT NULL CHECK(length(content) <= 2000),
            request_id TEXT)""")
    }

    fun tasks(): List<TaskItem> = readableDatabase.query("tasks",
        arrayOf("id", "day", "name", "schedule_id", "completed", "due_minute"),
        null, null, null, null, "day, due_minute IS NULL, due_minute, rowid").use { c ->
        buildList { while (c.moveToNext()) add(TaskItem(c.getString(0), LocalDate.ofEpochDay(c.getLong(1)),
            c.getString(2), c.getString(3), c.getInt(4) != 0, if (c.isNull(5)) null else c.getInt(5))) }
    }

    fun saveTask(item: TaskItem, isNew: Boolean) {
        item.scheduleId?.let { check(find(it) != null) { "Linked schedule no longer exists" } }
        val values = ContentValues().apply {
            put("id", item.id); put("day", item.day.toEpochDay()); put("name", item.name.trim()); put("schedule_id", item.scheduleId)
            put("due_minute", item.dueMinute)
        }
        if (isNew) {
            values.put("completed", if (item.completed) 1 else 0)
            writableDatabase.insertOrThrow("tasks", null, values)
        } else check(writableDatabase.update("tasks", values, "id = ?", arrayOf(item.id)) == 1)
    }

    fun deleteTask(id: String) { writableDatabase.delete("tasks", "id = ?", arrayOf(id)) }
    fun completeTask(id: String, completed: Boolean) {
        check(writableDatabase.update("tasks", ContentValues().apply { put("completed", if (completed) 1 else 0) }, "id = ?", arrayOf(id)) == 1)
    }

    fun suggestionDraft(): String = suggestionState().content

    internal fun suggestionState(): SavedSuggestion =
        readableDatabase.query("suggestion_draft", arrayOf("content", "request_id"), "id = 1", null, null, null, null).use {
            if (it.moveToFirst()) SavedSuggestion(it.getString(0), it.getString(1)) else SavedSuggestion()
        }

    fun saveSuggestionDraft(content: String) {
        require(suggestionError(content) == null)
        val previous = suggestionState()
        writeSuggestion(SavedSuggestion(content, previous.requestId.takeIf { previous.content == content }))
    }

    internal fun queueSuggestion(content: String): SavedSuggestion {
        require(content.isNotBlank() && suggestionError(content) == null)
        val previous = suggestionState()
        if (previous.content == content && previous.requestId != null) return previous
        val queued = SavedSuggestion(content, UUID.randomUUID().toString())
        writeSuggestion(queued)
        return queued
    }

    internal fun acknowledgeSuggestion(requestId: String) {
        writableDatabase.delete("suggestion_draft", "id = 1 AND request_id = ?", arrayOf(requestId))
    }

    private fun writeSuggestion(draft: SavedSuggestion) {
        val values = ContentValues().apply {
            put("id", 1)
            put("content", draft.content)
            put("request_id", draft.requestId)
        }
        check(writableDatabase.insertWithOnConflict("suggestion_draft", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
    }

    private fun createPreparationTables(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE preparation_items (
            id TEXT PRIMARY KEY NOT NULL, schedule_id TEXT NOT NULL REFERENCES schedules(id) ON DELETE CASCADE,
            name TEXT NOT NULL CHECK(length(trim(name)) BETWEEN 1 AND 100))""")
        db.execSQL("CREATE INDEX preparation_schedule ON preparation_items(schedule_id)")
        db.execSQL("""CREATE TABLE preparation_checks (
            item_id TEXT NOT NULL REFERENCES preparation_items(id) ON DELETE CASCADE,
            day INTEGER NOT NULL, PRIMARY KEY (item_id, day))""")
    }

    fun preparations(): PreparationData {
        val items = readableDatabase.query("preparation_items", null, null, null, null, null, "rowid").use { c ->
            buildList { while (c.moveToNext()) add(PreparationItem(c.getString(0), c.getString(1), c.getString(2))) }
        }
        val checks = readableDatabase.query("preparation_checks", null, null, null, null, null, null).use { c ->
            buildSet { while (c.moveToNext()) add(PreparationCheck(c.getString(0), LocalDate.ofEpochDay(c.getLong(1)))) }
        }
        return PreparationData(items, checks)
    }

    fun savePreparation(item: PreparationItem, isNew: Boolean) {
        check(find(item.scheduleId) != null) { "Schedule no longer exists" }
        val values = ContentValues().apply { put("id", item.id); put("schedule_id", item.scheduleId); put("name", item.name.trim()) }
        if (isNew) writableDatabase.insertOrThrow("preparation_items", null, values)
        else check(writableDatabase.update("preparation_items", values, "id = ? AND schedule_id = ?", arrayOf(item.id, item.scheduleId)) == 1)
    }

    fun deletePreparation(id: String) { writableDatabase.delete("preparation_items", "id = ?", arrayOf(id)) }

    fun checkPreparation(id: String, day: LocalDate, checked: Boolean) {
        val scheduleId = readableDatabase.query("preparation_items", arrayOf("schedule_id"), "id = ?", arrayOf(id), null, null, null).use {
            check(it.moveToFirst()) { "Preparation no longer exists" }; it.getString(0)
        }
        check(find(scheduleId)?.occursOn(day) == true) { "Occurrence no longer exists" }
        if (checked) writableDatabase.insertWithOnConflict("preparation_checks", null, ContentValues().apply {
            put("item_id", id); put("day", day.toEpochDay())
        }, SQLiteDatabase.CONFLICT_REPLACE).also { check(it != -1L) }
        else writableDatabase.delete("preparation_checks", "item_id = ? AND day = ?", arrayOf(id, day.toEpochDay().toString()))
    }

    private fun createDepartureTables(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE route_estimates (route_key TEXT PRIMARY KEY NOT NULL, seconds INTEGER NOT NULL, fetched_at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE departure_favorites (id TEXT PRIMARY KEY NOT NULL, payload TEXT NOT NULL)")
    }

    private fun createAlarmTable(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE departure_alarms (
            schedule_id TEXT NOT NULL, day INTEGER NOT NULL, departure INTEGER NOT NULL,
            trigger_at INTEGER NOT NULL, token TEXT NOT NULL, phase TEXT NOT NULL, snoozed INTEGER NOT NULL,
            PRIMARY KEY (schedule_id, day))""")
    }

    fun alarms(): List<DepartureAlarm> = readableDatabase.query("departure_alarms", null, null, null, null, null, null).use { c ->
        buildList {
            while (c.moveToNext()) add(DepartureAlarm(c.getString(0), LocalDate.ofEpochDay(c.getLong(1)),
                Instant.ofEpochMilli(c.getLong(2)), Instant.ofEpochMilli(c.getLong(3)), c.getString(4),
                AlarmPhase.valueOf(c.getString(5)), c.getInt(6) != 0))
        }
    }

    fun putAlarm(alarm: DepartureAlarm) {
        val values = ContentValues().apply {
            put("schedule_id", alarm.scheduleId); put("day", alarm.day.toEpochDay())
            put("departure", alarm.departure.toEpochMilli()); put("trigger_at", alarm.trigger.toEpochMilli())
            put("token", alarm.token); put("phase", alarm.phase.name); put("snoozed", if (alarm.snoozed) 1 else 0)
        }
        check(writableDatabase.insertWithOnConflict("departure_alarms", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
    }

    fun removeAlarm(id: String, day: LocalDate) {
        writableDatabase.delete("departure_alarms", "schedule_id = ? AND day = ?", arrayOf(id, day.toEpochDay().toString()))
    }

    private val scheduleQuery = """SELECT schedules.*,
        (SELECT group_concat(day) FROM schedule_exclusions WHERE schedule_id = schedules.id) AS excluded_days,
        (SELECT group_concat(day || ':' || start_minute || ':' || end_minute)
         FROM schedule_occurrence_times WHERE schedule_id = schedules.id) AS occurrence_times
        FROM schedules"""

    fun loadAll(): List<Schedule> = readableDatabase.rawQuery(
        "$scheduleQuery ORDER BY date, start_minute, id", null,
    ).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.readSchedule()) }
    }

    fun find(id: String): Schedule? = readableDatabase.rawQuery(
        "$scheduleQuery WHERE id = ?", arrayOf(id),
    ).use { cursor ->
        if (cursor.moveToFirst()) cursor.readSchedule() else null
    }

    private fun Cursor.readSchedule() = Schedule(
        id = getString(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        date = LocalDate.ofEpochDay(getLong(getColumnIndexOrThrow("date"))),
        startMinute = getInt(getColumnIndexOrThrow("start_minute")),
        endMinute = getInt(getColumnIndexOrThrow("end_minute")),
        location = getString(getColumnIndexOrThrow("location")),
        repeatMask = getInt(getColumnIndexOrThrow("repeat_mask")),
        departure = getString(getColumnIndexOrThrow("departure"))?.let { JSONObject(it).readPlan() },
        alertEnabled = getInt(getColumnIndexOrThrow("alert_enabled")) != 0,
        color = ScheduleColor.fromStored(getString(getColumnIndexOrThrow("display_color"))),
        excludedDays = getString(getColumnIndexOrThrow("excluded_days"))
            ?.split(',')?.mapTo(mutableSetOf()) { LocalDate.ofEpochDay(it.toLong()) }.orEmpty(),
        occurrenceTimes = getString(getColumnIndexOrThrow("occurrence_times"))?.split(',')?.associate { entry ->
            val (day, start, end) = entry.split(':')
            LocalDate.ofEpochDay(day.toLong()) to ScheduleTime(start.toInt(), end.toInt())
        }.orEmpty(),
        repeatStart = readOptionalDate("repeat_start"),
        repeatEnd = readOptionalDate("repeat_end"),
    )

    private fun Cursor.readOptionalDate(column: String): LocalDate? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else LocalDate.ofEpochDay(getLong(it)) }

    fun save(schedule: Schedule, isNew: Boolean) {
        val values = ContentValues().apply {
            put("id", schedule.id); put("title", schedule.title); put("date", schedule.date.toEpochDay())
            put("start_minute", schedule.startMinute); put("end_minute", schedule.endMinute)
            put("location", schedule.location); put("repeat_mask", schedule.repeatMask)
            put("departure", schedule.departure?.toJson()?.toString())
            put("alert_enabled", if (schedule.alertEnabled) 1 else 0)
            put("display_color", schedule.color.name)
            put("repeat_start", schedule.repeatStart?.toEpochDay())
            put("repeat_end", schedule.repeatEnd?.toEpochDay())
        }
        if (isNew) writableDatabase.insertOrThrow("schedules", null, values)
        else check(writableDatabase.update("schedules", values, "id = ?", arrayOf(schedule.id)) == 1) { "Schedule no longer exists" }
    }

    fun delete(id: String) { writableDatabase.delete("schedules", "id = ?", arrayOf(id)) }

    internal fun setScheduleColor(id: String, color: ScheduleColor) {
        val values = ContentValues().apply { put("display_color", color.name) }
        check(writableDatabase.update("schedules", values, "id = ?", arrayOf(id)) == 1) { "Schedule no longer exists" }
    }

    fun recentEstimate(route: RouteQuery, now: Instant): TravelEstimate? {
        val db = writableDatabase
        db.delete("route_estimates", "fetched_at < ?", arrayOf(now.minus(Duration.ofMinutes(10)).toEpochMilli().toString()))
        return db.query("route_estimates", arrayOf("seconds", "fetched_at"), "route_key = ?",
            arrayOf(route.cacheKey()), null, null, null).use { cursor ->
            if (!cursor.moveToFirst()) null
            else TravelEstimate(cursor.getLong(0), Instant.ofEpochMilli(cursor.getLong(1)), true).takeIf { it.recent(now) }
        }
    }

    fun rememberEstimate(route: RouteQuery, estimate: TravelEstimate) {
        val fetchedAt = requireNotNull(estimate.fetchedAt)
        val db = writableDatabase
        db.delete("route_estimates", "fetched_at < ?", arrayOf(fetchedAt.minus(Duration.ofMinutes(10)).toEpochMilli().toString()))
        val values = ContentValues().apply {
            put("route_key", route.cacheKey())
            put("seconds", estimate.seconds)
            put("fetched_at", fetchedAt.toEpochMilli())
        }
        check(db.insertWithOnConflict("route_estimates", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
    }

    fun favorites(): List<DepartureFavorite> = readableDatabase.query("departure_favorites",
        arrayOf("payload"), null, null, null, null, "rowid DESC").use { cursor ->
        buildList { while (cursor.moveToNext()) add(JSONObject(cursor.getString(0)).readFavorite()) }
    }

    fun saveFavorite(favorite: DepartureFavorite) {
        writableDatabase.insertOrThrow("departure_favorites", null, ContentValues().apply {
            put("id", favorite.id)
            put("payload", favorite.toJson().toString())
        })
    }

    fun deleteFavorite(id: String) {
        writableDatabase.delete("departure_favorites", "id = ?", arrayOf(id))
    }

    fun <T> transaction(block: () -> T): T {
        val db = writableDatabase
        db.beginTransaction()
        try { val result = block(); db.setTransactionSuccessful(); return result }
        finally { db.endTransaction() }
    }
}
