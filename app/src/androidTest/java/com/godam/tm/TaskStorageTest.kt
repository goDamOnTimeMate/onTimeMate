package com.godam.tm

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.godam.tm.data.*
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.*

@RunWith(AndroidJUnit4::class)
class TaskStorageTest {
    private val app get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val day = LocalDate.of(2026, 11, 16)

    @Test fun completionSurvivesEditingAndScheduleDeletionKeepsTask(): Unit = runBlocking {
        val name = "m5-task-storage.db"
        app.deleteDatabase(name)
        val schedule = Schedule("class", "강의", day, 540, 600)
        val task = TaskItem("work", day, "과제", schedule.id)
        try {
            ScheduleDatabase(app, name).use { db ->
                db.save(schedule, true)
                val store = SqliteTasks(DatabaseAccess(db))
                store.save(task, true)
                store.setCompleted(task.id, true)
                store.save(task.copy(name = "과제 제출"), false)
                assertTrue(store.load().single().completed)
                db.delete(schedule.id)
                assertNull(store.load().single().scheduleId)
                assertTrue(store.load().single().completed)
                assertTrue(runCatching { store.save(task.copy(id = "bad", scheduleId = "missing"), true) }.isFailure)
            }
            ScheduleDatabase(app, name).use { db ->
                val store = SqliteTasks(DatabaseAccess(db))
                assertEquals(task.copy(name = "과제 제출", scheduleId = null, completed = true), store.load().single())
                store.delete(task.id)
                assertTrue(runCatching { store.save(task.copy(scheduleId = null), false) }.isFailure)
                assertTrue(runCatching { store.setCompleted(task.id, false) }.isFailure)
                assertTrue(store.load().isEmpty())
                assertEquals(0, db.readableDatabase.rawQuery("PRAGMA foreign_key_check", null).use { it.count })
            }
        } finally { app.deleteDatabase(name) }
    }

    @Test fun upgradeV10KeepsDateOnlyTasksAndStoresAnOptionalTime() {
        val name = "task-time-migration.db"
        app.deleteDatabase(name)
        val task = TaskItem("v10-task", day, "기존 할 일")
        try {
            ScheduleDatabase(app, name).use { it.saveTask(task, true) }
            SQLiteDatabase.openDatabase(app.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use {
                it.restoreLegacyTaskSchema()
                it.version = 10
            }
            ScheduleDatabase(app, name).use {
                assertEquals(task, it.tasks().single())
                it.saveTask(task.copy(dueMinute = 930), false)
                it.completeTask(task.id, true)
            }
            ScheduleDatabase(app, name).use {
                assertEquals(task.copy(dueMinute = 930, completed = true), it.tasks().single())
                it.saveTask(task, false)
                assertNull(it.tasks().single().dueMinute)
                assertTrue(it.tasks().single().completed)
            }
        } finally { app.deleteDatabase(name) }
    }

    @Test fun draftReopensAndFailedValidationCannotReplacePreviousText(): Unit = runBlocking {
        val name = "m5-draft-storage.db"
        app.deleteDatabase(name)
        try {
            ScheduleDatabase(app, name).use { db ->
                val store = SqliteSuggestionDraft(DatabaseAccess(db))
                assertEquals("", store.load())
                store.save("기기에 보존할 건의\n줄바꿈도 유지")
                assertTrue(runCatching { store.save("가".repeat(2001)) }.isFailure)
            }
            ScheduleDatabase(app, name).use { db ->
                val store = SqliteSuggestionDraft(DatabaseAccess(db))
                assertEquals("기기에 보존할 건의\n줄바꿈도 유지", store.load())
                store.save("")
                assertEquals("", store.load())
            }
        } finally { app.deleteDatabase(name) }
    }

    @Test fun upgradeV4PreservesAllExistingDataAndCreatesEmptyM5Tables() {
        val name = "m5-v4-migration.db"
        app.deleteDatabase(name)
        val now = Instant.parse("2026-11-16T00:00:00Z")
        val plan = DeparturePlan(RouteInput(RoutePlace("집", GeoPoint(37.5, 127.0)), RoutePlace("학교", GeoPoint(37.6, 127.1)), TravelMode.TRANSIT), 5, TravelEstimate(900, now))
        val row = Schedule("legacy", "보존할 강의", day, 540, 600, "학교", 127, plan, false)
        val preparation = PreparationItem("bag", row.id, "노트북")
        val alarm = DepartureAlarm(row.id, day, now, now, phase = AlarmPhase.DEPARTED)
        try {
            ScheduleDatabase(app, name).use { db ->
                db.save(row, true); db.putAlarm(alarm); db.savePreparation(preparation, true); db.checkPreparation(preparation.id, day, true)
                db.rememberEstimate(plan.route.resolve(now)!!, plan.estimate)
                db.saveFavorite(DepartureFavorite(id = "favorite", name = row.title, route = plan.route, preparationMinutes = 5))
            }
            SQLiteDatabase.openDatabase(app.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use {
                it.execSQL("DROP TABLE schedule_exclusions")
                it.execSQL("DROP TABLE tasks"); it.execSQL("DROP TABLE suggestion_draft")
                it.restoreLegacyScheduleSchema()
                it.version = 4
            }
            ScheduleDatabase(app, name).use { db ->
                assertEquals(11, db.readableDatabase.version)
                assertEquals(listOf(row), db.loadAll()); assertEquals(listOf(alarm), db.alarms())
                assertEquals(listOf(preparation), db.preparations().items); assertTrue(db.preparations().isChecked(preparation.id, day))
                assertEquals("favorite", db.favorites().single().id)
                assertEquals(900L, db.recentEstimate(plan.route.resolve(now)!!, now)!!.seconds)
                assertTrue(db.tasks().isEmpty()); assertEquals("", db.suggestionDraft())
                assertEquals("ok", db.readableDatabase.rawQuery("PRAGMA integrity_check", null).use { it.moveToFirst(); it.getString(0) })
            }
        } finally { app.deleteDatabase(name) }
    }
}

