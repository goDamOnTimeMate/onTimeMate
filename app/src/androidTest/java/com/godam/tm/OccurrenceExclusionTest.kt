package com.godam.tm

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.data.LocalScheduleServices
import com.godam.tm.data.ScheduleDatabase
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

class OccurrenceExclusionTest {
    private val day = LocalDate.of(2026, 11, 30)
    private val series = Schedule(
        title = "Weekly class", date = day.minusWeeks(1), startMinute = 540, endMinute = 600,
        repeatMask = 1, departure = DeparturePlan(
            RouteInput(RoutePlace("Home"), RoutePlace("Campus"), TravelMode.WALK), 20, TravelEstimate(900),
        ),
    )

    @Test fun migrateV5AndKeepExclusionsAfterReopening() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "exclusion-migration-${UUID.randomUUID()}.db"
        try {
            ScheduleDatabase(context, name).use { it.save(series, true) }
            SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use {
                it.execSQL("DROP TABLE schedule_exclusions")
                it.execSQL("DROP TABLE suggestion_draft")
                it.execSQL("CREATE TABLE suggestion_draft (id INTEGER PRIMARY KEY CHECK(id = 1), content TEXT NOT NULL CHECK(length(content) <= 2000))")
                it.restoreLegacyScheduleSchema()
                it.restoreLegacyTaskSchema()
                it.version = 5
            }
            ScheduleDatabase(context, name).use {
                assertEquals(11, it.readableDatabase.version)
                assertEquals(series, it.find(series.id))
                it.excludeOccurrence(series.id, day)
                it.excludeOccurrence(series.id, day.plusWeeks(1))
                it.save(series.copy(title = "Updated"), false)
            }
            ScheduleDatabase(context, name).use {
                val restored = it.loadAll().single()
                assertEquals("Updated", restored.title)
                assertTrue(restored.occursOn(day.minusWeeks(1)))
                assertFalse(restored.occursOn(day))
                assertFalse(restored.occursOn(day.plusWeeks(1)))
                assertTrue(restored.occursOn(day.plusWeeks(2)))
                assertEquals(day.plusWeeks(2), nextOccurrence(restored, day))
                it.delete(series.id)
                it.save(series, true)
                assertTrue(it.find(series.id)!!.occursOn(day))
                it.save(series.copy(repeatStart = day, repeatEnd = day.plusWeeks(1)), false)
                it.setScheduleColor(series.id, ScheduleColor.Custom(0x20A493))
            }
            ScheduleDatabase(context, name).use {
                val limited = it.find(series.id)!!
                assertEquals(ScheduleColor.Custom(0x20A493), limited.color)
                assertEquals(day, limited.repeatStart)
                assertEquals(day.plusWeeks(1), limited.repeatEnd)
                assertFalse(limited.occursOn(day.minusWeeks(1)))
                assertTrue(limited.occursOn(day.plusWeeks(1)))
                assertNull(nextOccurrence(limited, day.plusWeeks(2)))
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test fun excludedAlarmIsReplacedAndItsStaleBroadcastsAreIgnored() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "exclusion-alarm-${UUID.randomUUID()}.db"
        val zone = ZoneOffset.UTC
        val trigger = departureAt(day, series.startMinute, zone, requireNotNull(series.departure))
        for (deliverFirst in listOf(false, true)) {
            val clock = Clock.fixed(if (deliverFirst) trigger else trigger.minusSeconds(60), zone)
            val delivery = TestDelivery()
            try {
                ScheduleDatabase(context, name).use { db ->
                    val services = LocalScheduleServices(db, clock, delivery)
                    services.schedules.save(series, true)
                    val original = requireNotNull(delivery.pending)
                    assertEquals(day, original.day)
                    if (deliverFirst) {
                        services.deliver(series.id, original.token)
                        assertEquals(original, delivery.visible)
                    }
                    services.excludeOccurrence(series.id, day)
                    assertEquals(day.plusWeeks(1), delivery.pending?.day)
                    assertNull(delivery.visible)
                    assertFalse(services.scheduleRows.value.single().occursOn(day))
                    assertTrue(db.alarms().none { it.day == day })
                    val reopened = LocalScheduleServices(db, Clock.fixed(trigger, zone), delivery)
                    reopened.deliver(series.id, original.token)
                    reopened.nudge(series.id, day, original.token) { fail("Excluded reminder delivered") }
                    assertNull(delivery.visible)
                }
            } finally {
                context.deleteDatabase(name)
            }
        }
    }

    private class TestDelivery : AlarmDelivery {
        var pending: DepartureAlarm? = null
        var visible: DepartureAlarm? = null
        override fun access() = AlarmAccess(true, true)
        override fun cancel(scheduleId: String) { pending = null }
        override fun dismiss(scheduleId: String) { visible = null }
        override fun replace(alarm: DepartureAlarm) { pending = alarm }
        override fun show(schedule: Schedule, alarm: DepartureAlarm, preparation: PreparationSummary, onlyIfVisible: Boolean) {
            visible = alarm
        }
    }
}
