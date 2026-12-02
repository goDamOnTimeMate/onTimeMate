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
class PreparationStorageTest {
    private val app get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val day = LocalDate.of(2026, 11, 15)

    @Test fun checksSurviveReopenStayPerDateAndCascadeWithTheirSchedule(): Unit = runBlocking {
        val name = "m4-preparation-storage.db"
        app.deleteDatabase(name)
        val schedule = Schedule("series", "반복 강의", day, 540, 600, repeatMask = 127, repeatStart = day)
        val item = PreparationItem("laptop", schedule.id, "노트북")
        try {
            ScheduleDatabase(app, name).use { db ->
                db.save(schedule, true)
                val store = SqlitePreparations(DatabaseAccess(db))
                store.save(item, true)
                store.setChecked(item.id, day, true)
                store.setChecked(item.id, day, true)
                assertEquals(1, store.load().checked.size)
                store.save(item.copy(name = "노트북과 충전기"), false)
                assertTrue(store.load().isChecked(item.id, day))
                assertFalse(store.load().isChecked(item.id, day.plusDays(1)))
                assertTrue(runCatching { store.setChecked(item.id, day.minusDays(1), true) }.isFailure)
            }
            ScheduleDatabase(app, name).use { db ->
                val store = SqlitePreparations(DatabaseAccess(db))
                assertEquals("노트북과 충전기", store.load().items.single().name)
                assertTrue(store.load().isChecked(item.id, day))
                store.setChecked(item.id, day, false)
                assertTrue(store.load().checked.isEmpty())
                store.setChecked(item.id, day.plusDays(1), true)
                db.delete(schedule.id)
                assertEquals(PreparationData(), store.load())
                assertTrue(runCatching { store.save(item, false) }.isFailure)
                assertTrue(runCatching { store.setChecked(item.id, day, true) }.isFailure)
                assertEquals(0, db.readableDatabase.rawQuery("PRAGMA foreign_key_check", null).use { it.count })
            }
        } finally { app.deleteDatabase(name) }
    }

    @Test fun upgradeV3KeepsExistingAlarmAndScheduleThenSupportsPreparations() {
        val name = "m4-v3-migration.db"
        app.deleteDatabase(name)
        val row = Schedule("legacy", "기존 알림 일정", day, 540, 600, "보존 장소", alertEnabled = false)
        val time = Instant.parse("2026-11-15T00:00:00Z")
        val alarm = DepartureAlarm(row.id, day, time, time, phase = AlarmPhase.DEPARTED)
        try {
            ScheduleDatabase(app, name).use { db -> db.save(row, true); db.putAlarm(alarm) }
            // Remove the additive M4/M5 tables to reproduce the unchanged V3 schema.
            SQLiteDatabase.openDatabase(app.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use {
                it.execSQL("DROP TABLE preparation_checks")
                it.execSQL("DROP TABLE schedule_exclusions")
                it.execSQL("DROP TABLE preparation_items")
                it.execSQL("DROP TABLE tasks")
                it.execSQL("DROP TABLE suggestion_draft")
                it.restoreLegacyScheduleSchema()
                it.version = 3
            }
            ScheduleDatabase(app, name).use { db ->
                assertEquals(11, db.readableDatabase.version)
                assertEquals(listOf(row), db.loadAll())
                assertEquals(listOf(alarm), db.alarms())
                assertEquals(PreparationData(), db.preparations())
                db.savePreparation(PreparationItem("id", row.id, "학생증"), true)
                db.checkPreparation("id", day, true)
            }
            ScheduleDatabase(app, name).use { db ->
                assertEquals(100, db.preparations().summary(row.id, day).percent)
                assertEquals("ok", db.readableDatabase.rawQuery("PRAGMA integrity_check", null).use { it.moveToFirst(); it.getString(0) })
            }
        } finally { app.deleteDatabase(name) }
    }
}

