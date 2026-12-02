package com.godam.tm.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class DepartureAlarmsTest {
    private val clock = TestClock(Instant.parse("2026-11-15T08:00:00Z"))
    private val rows = Rows()
    private val records = Records()
    private val os = Delivery()
    private var preparationRows = PreparationData()
    private var preparationFailure = false
    private val preparations = PreparationReader { check(!preparationFailure); preparationRows }
    private val service = DepartureAlarms(rows, records, os, clock, preparations)
    private val today = LocalDate.of(2026, 11, 15)
    private fun schedule(id: String = "one", start: Int = 600, repeat: Int = 0) = Schedule(id, "강의", today, start, start + 60,
        "상상관", repeat, DeparturePlan(RouteInput(RoutePlace("집"), RoutePlace("학교"), TravelMode.TRANSIT), 10, TravelEstimate(1800)))

    @Test fun preparationReadFailureDoesNotPreventDeliveryAndDoesNotClaimZero() = runBlocking {
        preparationFailure = true
        service.save(schedule(), true)
        val alarm = os.pending.getValue("one")
        clock.time = alarm.trigger
        service.deliver("one", alarm.token)
        assertEquals(1, os.shown.size)
        assertNull(os.summaries.getValue("one").total)
        assertEquals(AlarmPhase.DELIVERED, records.all.single().phase)
    }

    @Test fun checkingUpdatesOnlyVisibleNotificationWithoutChangingReservationOrReplayingIt() = runBlocking {
        val item = PreparationItem("book", "one", "책")
        preparationRows = PreparationData(listOf(item))
        service.save(schedule(repeat = 127), true)
        val alarm = os.pending.getValue("one")
        clock.time = alarm.trigger
        service.deliver("one", alarm.token)
        assertEquals(1, os.summaries.getValue("one").remaining)
        val next = os.pending.getValue("one")
        preparationRows = preparationRows.copy(checked = setOf(PreparationCheck(item.id, today)))
        service.refreshPreparations()
        assertEquals(0, os.summaries.getValue("one").remaining)
        assertEquals(next, os.pending.getValue("one"))
        assertEquals(1, os.shown.size)
        os.dismiss("one")
        preparationRows = PreparationData(listOf(item))
        service.refreshPreparations()
        assertTrue(os.visible.isEmpty())
        assertEquals(1, os.shown.size)
    }

    @Test fun resavingDoesNotDuplicateAndEditInvalidatesInFlightAlarm() = runBlocking {
        val original = schedule()
        service.save(original, true)
        val old = os.pending.getValue(original.id)
        service.save(original, false)
        assertEquals(old, os.pending.getValue(original.id))
        service.save(original.copy(startMinute = 630, endMinute = 690), false)
        assertEquals(1, os.pending.size)
        assertNotEquals(old.token, os.pending.getValue(original.id).token)
        clock.time = old.trigger
        service.deliver(original.id, old.token)
        assertTrue(os.shown.isEmpty())
    }

    @Test fun editingOneOccurrenceReplacesItsAlarmAndKeepsNeighboringOccurrences() = runBlocking {
        val row = schedule(repeat = 127)
        val plan = requireNotNull(row.departure)
        val selected = today.plusDays(1)
        val newTime = ScheduleTime(690, 750)
        service.save(row, true)
        val first = os.pending.getValue(row.id)
        clock.time = first.trigger
        service.deliver(row.id, first.token)
        val oldSelected = os.pending.getValue(row.id)
        assertEquals(selected, oldSelected.day)

        service.editOccurrenceTime(row.id, selected) {
            rows.save(row.copy(occurrenceTimes = mapOf(selected to newTime)), false)
        }
        val updated = os.pending.getValue(row.id)
        assertNotEquals(oldSelected.token, updated.token)
        assertEquals(selected, updated.day)
        assertEquals(departureAt(selected, newTime.startMinute, clock.zone, plan), updated.trigger)
        assertEquals(first.copy(phase = AlarmPhase.DELIVERED), records.all.single { it.day == today })
        assertTrue(row.id in os.visible)

        clock.time = oldSelected.trigger
        service.deliver(row.id, oldSelected.token)
        assertEquals(listOf(first), os.shown)
        clock.time = updated.trigger
        service.deliver(row.id, updated.token)
        assertEquals(listOf(first, updated), os.shown)
        val next = os.pending.getValue(row.id)
        assertEquals(selected.plusDays(1), next.day)
        assertEquals(departureAt(next.day, row.startMinute, clock.zone, plan), next.trigger)
    }

    @Test fun editingAFutureOccurrenceDoesNotRebookAnEarlierExpiredAlarm() = runBlocking {
        val row = schedule(repeat = 127)
        val tomorrow = today.plusDays(1)
        service.save(row, true)
        val previous = os.pending.getValue(row.id)
        clock.time = previous.trigger.plusSeconds(120)

        service.editOccurrenceTime(row.id, tomorrow) {
            rows.save(row.copy(occurrenceTimes = mapOf(tomorrow to ScheduleTime(660, 720))), false)
        }
        assertEquals(previous.copy(phase = AlarmPhase.MISSED), records.all.single { it.day == today })
        assertEquals(tomorrow, os.pending.getValue(row.id).day)
    }

    @Test fun deletionAndDisabledScheduleCannotDeliver() = runBlocking {
        val row = schedule()
        service.save(row, true)
        val old = os.pending.getValue(row.id)
        service.save(row.copy(alertEnabled = false), false)
        assertTrue(os.pending.isEmpty())
        clock.time = old.trigger
        service.deliver(row.id, old.token)
        assertTrue(os.shown.isEmpty())
        service.delete(row.id)
        service.deliver(row.id, old.token)
        assertTrue(records.all.isEmpty())
    }

    @Test fun pastSaveFiresOnceAndRestoringCannotReplayIt() = runBlocking {
        val row = schedule(start = 480)
        service.save(row, true)
        val alarm = os.pending.getValue(row.id)
        assertTrue(alarm.trigger > clock.instant())
        assertTrue(Duration.between(clock.instant(), alarm.trigger).seconds <= 10)
        clock.time = alarm.trigger
        service.restore() // races the receiver at its due time
        service.deliver(row.id, alarm.token)
        service.deliver(row.id, alarm.token)
        service.restore()
        service.save(row, false)
        assertEquals(1, os.shown.size)
        assertTrue(os.pending.isEmpty())
    }

    @Test fun permissionsBlockOnlySchedulingAndGrantRestoresFuture() = runBlocking {
        os.allowed = AlarmAccess(false, true)
        service.save(schedule(), true)
        assertEquals(1, rows.data.size)
        assertTrue(os.pending.isEmpty())
        os.allowed = AlarmAccess(true, false)
        service.restore()
        assertTrue(os.pending.isEmpty())
        os.allowed = AlarmAccess(true, true)
        service.restore()
        assertEquals(1, os.pending.size)
    }

    @Test fun snoozeReplacesWithFiveMinutesAndCompletionOnlyAffectsThisOccurrence() = runBlocking {
        val row = schedule(repeat = 127)
        service.save(row, true)
        val old = os.pending.getValue(row.id)
        service.snooze(row.id, today)
        val snooze = os.pending.getValue(row.id)
        assertEquals(clock.instant().plusSeconds(300), snooze.trigger)
        assertNotEquals(old.token, snooze.token)
        clock.time = snooze.trigger
        service.deliver(row.id, snooze.token)
        assertEquals(today.plusDays(1), os.pending.getValue(row.id).day)
        service.complete(row.id, today)
        service.snooze(row.id, today)
        assertEquals(today.plusDays(1), os.pending.getValue(row.id).day)
        assertEquals(AlarmPhase.DEPARTED, records.all.first { it.day == today }.phase)
        assertTrue(os.visible.isEmpty())
    }

    @Test fun deniedAndFailedSnoozesLeaveTheDeliveredOccurrenceAvailableForRetry() = runBlocking {
        val row = schedule()
        service.save(row, true)
        val first = os.pending.getValue(row.id)
        clock.time = first.trigger
        service.deliver(row.id, first.token)
        val delivered = records.all.single()

        os.allowed = AlarmAccess(false, true)
        assertFalse(service.snooze(row.id, today))
        assertNotNull(service.state.value.error)
        assertEquals(delivered, records.all.single())
        assertTrue(row.id in os.visible)

        os.allowed = AlarmAccess(true, true)
        os.fail = true
        assertFalse(service.snooze(row.id, today))
        assertEquals(delivered, records.all.single())
        assertTrue(row.id in os.visible)
        assertTrue(os.pending.isEmpty())

        os.fail = false
        assertTrue(service.actOnNotification(row.id, today, delivered.token, snooze = true))
        assertFalse(service.actOnNotification(row.id, today, delivered.token, snooze = false))
        val next = os.pending.getValue(row.id)
        assertEquals(clock.time.plusSeconds(300), next.trigger)
        assertEquals(next, records.all.single())
        assertFalse(row.id in os.visible)
    }

    @Test fun timeZoneChangeReplacesWallClockReservationAndRetainsSnoozeAndCompletion() = runBlocking {
        val future = schedule("future")
        val deferred = schedule("deferred")
        val left = schedule("left")
        service.save(future, true)
        service.save(deferred, true)
        service.save(left, true)
        val futureBefore = os.pending.getValue(future.id)
        assertTrue(service.snooze(deferred.id, today))
        val deferredBefore = os.pending.getValue(deferred.id)
        assertTrue(service.complete(left.id, today))

        clock.zoneId = ZoneOffset.ofHours(-2)
        // 화면 복구가 시간대 변경 리시버보다 먼저 실행될 수도 있다.
        service.restore()
        service.restoreAfterTimeZoneChange()

        val futureAfter = os.pending.getValue(future.id)
        assertEquals(futureBefore.trigger.plusSeconds(7_200), futureAfter.trigger)
        assertNotEquals(futureBefore.token, futureAfter.token)
        val deferredAfter = os.pending.getValue(deferred.id)
        assertEquals(deferredBefore.trigger, deferredAfter.trigger)
        assertEquals(deferredBefore.token, deferredAfter.token)
        assertEquals(deferredBefore.departure.plusSeconds(7_200), deferredAfter.departure)
        assertFalse(left.id in os.pending)
        assertEquals(AlarmPhase.DEPARTED, records.all.single { it.scheduleId == left.id }.phase)
    }

    @Test fun rebootRestoresMissingFutureButSkipsExpiredAlarms() = runBlocking {
        service.save(schedule("future"), true)
        service.save(schedule("expired", start = 480), true)
        clock.time = clock.time.plusSeconds(5)
        os.pending.clear()
        DepartureAlarms(rows, records, os, clock, preparations).restoreAfterBoot()
        assertEquals(setOf("future"), os.pending.keys)
        assertTrue(os.shown.isEmpty())
    }

    @Test fun osFailureDoesNotRollBackScheduleAndRetryRepairsIt() = runBlocking {
        os.fail = true
        service.save(schedule(), true)
        assertEquals(1, rows.data.size)
        assertNotNull(service.state.value.error)
        os.fail = false
        service.restore()
        assertEquals(1, os.pending.size)
        assertNull(service.state.value.error)
    }

    @Test fun failedDbWriteRetainsExistingReservation() = runBlocking {
        val row = schedule()
        service.save(row, true)
        val old = os.pending.getValue(row.id)
        rows.fail = true
        assertTrue(runCatching { service.save(row.copy(startMinute = 620), false) }.isFailure)
        assertEquals(old, os.pending.getValue(row.id))
    }

    @Test fun reconnectRefreshUpdatesAlarmButStaleRefreshDoesNothing() = runBlocking {
        val row = schedule()
        service.save(row, true)
        val old = os.pending.getValue(row.id)
        service.refresh(row, TravelEstimate(2400))
        val current = os.pending.getValue(row.id)
        assertEquals(old.departure.minusSeconds(600), current.departure)
        assertNull(service.refresh(row, TravelEstimate(900)))
        assertEquals(current, os.pending.getValue(row.id))
    }

    @Test fun tomorrowDepartureMayBeTodayAndDistinctIdsDoNotCollide() = runBlocking {
        service.save(schedule("Aa").copy(date = today.plusDays(1), startMinute = 15, endMinute = 60), true)
        service.save(schedule("BB"), true) // Same Java hash; OS identity must still be the full id.
        assertEquals(2, os.pending.size)
        assertEquals(today, os.pending.getValue("Aa").departure.atZone(clock.zone).toLocalDate())
    }

    private class TestClock(var time: Instant, var zoneId: ZoneId = ZoneOffset.UTC) : Clock() {
        override fun getZone(): ZoneId = zoneId
        override fun withZone(zone: ZoneId): Clock = Clock.fixed(time, zone)
        override fun instant() = time
    }
    private class Rows : ScheduleStore {
        var data = emptyList<Schedule>()
        var fail = false
        override suspend fun load() = data
        override suspend fun save(schedule: Schedule, isNew: Boolean): List<Schedule> {
            check(!fail)
            data = data.filterNot { it.id == schedule.id } + schedule
            return data
        }
        override suspend fun delete(id: String): List<Schedule> { data = data.filterNot { it.id == id }; return data }
        override suspend fun refresh(original: Schedule, estimate: TravelEstimate): Schedule? {
            if (data.find { it.id == original.id } != original) return null
            val result = original.copy(departure = original.departure!!.copy(estimate = estimate))
            save(result, false)
            return result
        }
    }
    private class Records : AlarmStore {
        val all = mutableListOf<DepartureAlarm>()
        override suspend fun load() = all.toList()
        override suspend fun put(alarm: DepartureAlarm) { remove(alarm.scheduleId, alarm.day); all.add(alarm) }
        override suspend fun remove(scheduleId: String, day: LocalDate) { all.removeAll { it.scheduleId == scheduleId && it.day == day } }
    }
    private class Delivery : AlarmDelivery {
        var allowed = AlarmAccess(true, true)
        var fail = false
        val pending = mutableMapOf<String, DepartureAlarm>()
        val visible = mutableSetOf<String>()
        val shown = mutableListOf<DepartureAlarm>()
        val summaries = mutableMapOf<String, PreparationSummary>()
        override fun access() = allowed
        override fun replace(alarm: DepartureAlarm) { check(!fail); pending[alarm.scheduleId] = alarm }
        override fun cancel(scheduleId: String) { pending.remove(scheduleId) }
        override fun dismiss(scheduleId: String) { visible.remove(scheduleId) }
        override fun show(schedule: Schedule, alarm: DepartureAlarm, preparation: PreparationSummary, onlyIfVisible: Boolean) {
            if (onlyIfVisible && schedule.id !in visible) return
            summaries[schedule.id] = preparation
            if (!onlyIfVisible) { shown.add(alarm); visible.add(schedule.id); pending.remove(schedule.id) }
        }
    }
}
