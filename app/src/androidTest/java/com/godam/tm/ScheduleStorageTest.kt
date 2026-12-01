package com.godam.tm

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.ScheduleColor
import com.godam.tm.data.ScheduleDatabase
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ScheduleStorageTest {
    @Test fun scheduleColorChangesOnlyTheSelectedScheduleAndSurvivesReopen() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "schedule-color-verification.db"
        context.deleteDatabase(name)
        val original = Schedule(id = "selected", title = "알바", date = LocalDate.of(2026, 12, 2),
            startMinute = 540, endMinute = 600, repeatMask = 4)
        val other = original.copy(id = "other", title = "약속", color = ScheduleColor.PURPLE)
        try {
            ScheduleDatabase(context, name).use { db ->
                db.save(original, true)
                db.save(other, true)
                db.setScheduleColor(original.id, ScheduleColor.BLUE)
            }
            ScheduleDatabase(context, name).use { db ->
                assertEquals(original.copy(color = ScheduleColor.BLUE), db.find(original.id))
                assertEquals(other, db.find(other.id))
                db.setScheduleColor(original.id, ScheduleColor.AUTO)
                assertEquals(original, db.find(original.id))
            }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun offlineCrudAndReopenTwentyTimes() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "storage-verification.db"
        context.deleteDatabase(name)
        try {
            repeat(20) { index ->
                val original = Schedule(id = "storage-$index", title = "검증 일정 $index", date = LocalDate.of(2026, 11, 14), startMinute = 540, endMinute = 600, repeatMask = 64)
                ScheduleDatabase(context, name).use { db ->
                    db.save(original, true)
                    assertEquals(original, db.loadAll().single())
                    db.save(original.copy(title = "수정한 일정", location = "O'Hara 연구실"), false)
                }
                ScheduleDatabase(context, name).use { db ->
                    val restored = db.loadAll().single()
                    assertEquals("수정한 일정", restored.title)
                    assertEquals("O'Hara 연구실", restored.location)
                    assertEquals(64, restored.repeatMask)
                    db.delete(restored.id)
                    assertTrue(db.loadAll().isEmpty())
                }
            }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun failedUpdateDoesNotReplaceAnotherRecord() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "failed-update-verification.db"
        context.deleteDatabase(name)
        try {
            ScheduleDatabase(context, name).use { db ->
                val existing = Schedule(id = "existing", title = "보존", date = LocalDate.now(), startMinute = 1, endMinute = 2)
                db.save(existing, true)
                try { db.save(existing.copy(id = "missing", title = "다른 일정"), false); fail("Missing update must fail") } catch (_: IllegalStateException) { }
                assertEquals(listOf(existing), db.loadAll())
            }
        } finally { context.deleteDatabase(name) }
    }
}

