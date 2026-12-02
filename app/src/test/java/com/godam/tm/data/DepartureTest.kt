package com.godam.tm.data

import com.godam.tm.domain.*

import com.godam.tm.ui.CalculationDraft
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class DepartureTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val day = LocalDate.of(2026, 11, 14)
    private val now = Instant.parse("2026-11-14T00:00:00Z")
    private val route = RouteInput(RoutePlace("37.63, 127.02"), RoutePlace("37.60, 127.03"), TravelMode.TRANSIT)

    @Test fun deductsExactSecondsAndPreparationAcrossMidnight() {
        val plan = DeparturePlan(route, 10, TravelEstimate(889, now))
        val departure = departureAt(day, 15, zone, plan).atZone(zone)
        assertEquals(day.minusDays(1), departure.toLocalDate())
        assertEquals("23:50:11", departure.toLocalTime().toString())
    }

    @Test fun rejectsInvalidPreparationAndIncompleteManualInput() {
        val draft = CalculationDraft(route, preparation = "-1", manualMinutes = "25")
        assertNull(draft.plan(now, true))
        assertNull(draft.copy(preparation = "0", manualMinutes = "0").plan(now, true))
        assertNull(draft.copy(route = route.copy(origin = RoutePlace()), preparation = "0").plan(now, true))
        val valid = requireNotNull(draft.copy(preparation = "0").plan(now, true))
        assertEquals(1500L, valid.estimate.seconds)
        assertTrue(valid.refreshOnConnect)
    }

    @Test fun cacheRejectsStaleAndFutureTimestamps() {
        assertTrue(TravelEstimate(889, now.minusSeconds(600)).recent(now))
        assertFalse(TravelEstimate(889, now.minusSeconds(601)).recent(now))
        assertFalse(TravelEstimate(889, now.plusSeconds(1)).recent(now))
        assertFalse(TravelEstimate(889, now.minusSeconds(86_400)).usable(now))
    }

    @Test fun recurringPlanRefreshSelectsNextOccurrenceAfterTodayArrival() {
        val recurring = Schedule(
            title = "전공 강의", date = day.minusWeeks(1), startMinute = 8 * 60, endMinute = 9 * 60,
            repeatMask = 1 shl (day.dayOfWeek.value - 1),
            departure = DeparturePlan(route, 10, TravelEstimate(1200)),
        )
        val ended = recurring.copy(id = "one", date = day, repeatMask = 0)
        assertEquals(recurring to day.plusWeeks(1), nextPlannedSchedule(listOf(ended, recurring), now, zone))

        val edited = recurring.copy(occurrenceTimes = mapOf(day to ScheduleTime(600, 660)))
        val later = ended.copy(id = "later", startMinute = 660, endMinute = 720)
        assertEquals(edited to day, nextPlannedSchedule(listOf(ended, edited, later), now, zone))
    }
}
