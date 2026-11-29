package com.godam.tm

import android.app.PendingIntent
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.alarm.AlarmReceiver
import com.godam.tm.alarm.SystemAlarmDelivery
import com.godam.tm.data.LocalScheduleServices
import com.godam.tm.data.ScheduleDatabase
import com.godam.tm.data.SharedPreferenceStore
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

class AutoReminderTest {
    @Test fun oneOffAlarmKeepsItsAutomaticReminderUntilTheNotificationIsDismissed() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val id = UUID.randomUUID().toString()
        val name = "alarm-reminder-$id"
        val settings = SharedPreferenceStore(context, name)
        val delivery = SystemAlarmDelivery(context, settings)
        assumeTrue("The Android test device must allow exact alarms and notifications", delivery.access().allowed)
        val clock = TestClock(Instant.now())
        val day = LocalDate.now(clock).plusDays(1)
        val plan = DeparturePlan(RouteInput(RoutePlace("집"), RoutePlace("학교"), TravelMode.TRANSIT), 10, TravelEstimate(600))
        val row = Schedule(id = id, title = "단발 알림", date = day, startMinute = 540, endMinute = 600, departure = plan)
        try {
            settings.save(settings.now().copy(remindAgain = true))
            ScheduleDatabase(context, "$name.db").use { database ->
                val services = LocalScheduleServices(database, clock, delivery)
                services.schedules.save(row, true)
                val first = database.alarms().single()
                clock.now = first.trigger
                services.deliver(id, first.token)
                assertEquals(AlarmPhase.DELIVERED, database.alarms().single().phase)
                val notice = context.getSystemService(NotificationManager::class.java)
                    .activeNotifications.single { it.tag == id }.notification
                assertNull(notice.fullScreenIntent)
                assertNotNull(notice.contentIntent)
                assertEquals("지금 출발할 시간이에요!", notice.extras.getString(Notification.EXTRA_TITLE))
                assertTrue(notice.extras.getString(Notification.EXTRA_TEXT).orEmpty().contains("권장 출발 시각"))
                assertTrue(notice.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString().contains("권장 출발 시각"))
                assertNotNull(pendingReminder(context, first))
                assertTrue(services.alerts.complete(id, day))
                assertNull(pendingReminder(context, first))
            }
        } finally {
            delivery.cancel(id)
            delivery.dismiss(id)
            context.deleteDatabase("$name.db")
            context.deleteSharedPreferences(name)
        }
    }

    private fun pendingReminder(context: Context, alarm: DepartureAlarm): PendingIntent? {
        val action = AlarmReceiver.NUDGE
        val intent = AlarmReceiver.intent(context, action, alarm.scheduleId, alarm.day, alarm.token)
        val code = 31 * alarm.scheduleId.hashCode() + action.hashCode()
        return PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
    }

    private class TestClock(var now: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun instant() = now
        override fun withZone(zone: ZoneId): Clock = Clock.fixed(now, zone)
    }
}
