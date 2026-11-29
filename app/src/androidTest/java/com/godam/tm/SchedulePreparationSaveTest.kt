package com.godam.tm

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.data.LocalScheduleServices
import com.godam.tm.data.ScheduleDatabase
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

class SchedulePreparationSaveTest {
    @Test fun failedPreparationWriteRollsBackAndTheSameDraftCanBeRetried() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "schedule-preparation-${UUID.randomUUID()}.db"
        val clock = Clock.fixed(Instant.parse("2026-11-29T07:00:00Z"), ZoneOffset.UTC)
        val day = LocalDate.now(clock)
        val row = Schedule(id = "draft", title = "일정", date = day, startMinute = 540, endMinute = 630,
            departure = DeparturePlan(RouteInput(RoutePlace("집"), RoutePlace("학교"), TravelMode.TRANSIT), 10, TravelEstimate(600)))
        val delivery = RecordingDelivery()
        try {
            ScheduleDatabase(context, databaseName).use { db ->
                val service = LocalScheduleServices(db, clock, delivery)
                val invalid = listOf("노트", "가".repeat(101))
                assertTrue(runCatching { service.saveWithPreparations(row, true, invalid) }.isFailure)
                assertTrue(service.scheduleRows.value.isEmpty())
                assertTrue(db.loadAll().isEmpty())
                assertTrue(db.preparations().items.isEmpty())
                assertTrue(db.alarms().isEmpty())
                assertTrue(delivery.pending.isEmpty())

                val first = service.saveWithPreparations(row, true, listOf("노트"))
                val note = first.forSchedule(row.id).single()
                service.preparations.setChecked(note.id, day, true)
                val beforeEdit = db.alarms()
                assertTrue(runCatching { service.saveWithPreparations(row.copy(title = "수정"), false, invalid.drop(1)) }.isFailure)
                assertEquals(listOf(row), db.loadAll())
                assertEquals(listOf(row), service.scheduleRows.value)
                assertEquals(beforeEdit, db.alarms())
                assertEquals(beforeEdit.single(), delivery.pending[row.id])

                val retried = service.saveWithPreparations(row, true, listOf("노트"))
                assertEquals(listOf(row), service.scheduleRows.value)
                assertEquals(note, retried.forSchedule(row.id).single())
                assertTrue(retried.isChecked(note.id, day))
                assertEquals(1, delivery.pending.size)
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
    }

    private class RecordingDelivery : AlarmDelivery {
        val pending = mutableMapOf<String, DepartureAlarm>()
        override fun access() = AlarmAccess(true, true)
        override fun replace(alarm: DepartureAlarm) { pending[alarm.scheduleId] = alarm }
        override fun cancel(scheduleId: String) { pending.remove(scheduleId) }
        override fun dismiss(scheduleId: String) = Unit
        override fun show(schedule: Schedule, alarm: DepartureAlarm, preparation: PreparationSummary, onlyIfVisible: Boolean) = Unit
    }
}
