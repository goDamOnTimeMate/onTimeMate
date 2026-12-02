package com.godam.tm.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class PreparationsTest {
    private val day = LocalDate.of(2026, 11, 15)
    private val zone = ZoneId.of("Asia/Seoul")
    private fun row(id: String, minute: Int, date: LocalDate = day) = Schedule(id, id, date, minute, minute + 30)

    @Test fun homeUsesTodayUpcomingStartEvenWhenTheEarlierScheduleHasNoPlan() {
        val earlier = row("without-plan", 540)
        val later = row("planned", 600).copy(departure = DeparturePlan(RouteInput(RoutePlace("집"), RoutePlace("학교"), TravelMode.WALK), 10, TravelEstimate(900)))
        val now = day.atTime(8, 30).atZone(zone).toInstant()
        assertEquals(earlier, nextTodaySchedule(listOf(later, earlier, row("past", 480)), now, zone))
        assertEquals(later, nextTodaySchedule(listOf(earlier, later), now.plusSeconds(31 * 60), zone))
        assertNull(nextTodaySchedule(listOf(row("tomorrow", 540, day.plusDays(1))), now, zone))
    }

    @Test fun homeHonorsLocalDayBoundaryAndRecurringStartDate() {
        val futureSeries = row("not-started", 60, day.plusMonths(1)).copy(repeatMask = 127)
        val current = row("today", 60).copy(repeatMask = 127)
        val now = day.atStartOfDay(zone).toInstant()
        assertEquals(current, nextTodaySchedule(listOf(futureSeries, current), now, zone))
        assertNull(nextTodaySchedule(listOf(current), now.plusSeconds(3601), zone))
        assertEquals(current, nextTodaySchedule(listOf(current), now.plusSeconds(86400), zone))
    }

    @Test fun readinessIsScopedToScheduleAndOccurrenceAndEmptyIsNotComplete() {
        val laptop = PreparationItem("laptop", "class", "노트북")
        val charger = PreparationItem("charger", "class", "충전기")
        val data = PreparationData(listOf(laptop, charger, PreparationItem("other", "work", "명찰")),
            setOf(PreparationCheck(laptop.id, day), PreparationCheck("other", day)))
        assertEquals(50, data.summary("class", day).percent)
        assertEquals(2, data.summary("class", day.plusDays(1)).remaining)
        assertNull(data.summary("empty", day).percent)
        assertEquals("등록된 준비물 없음", data.summary("empty", day).label)
        assertNull(PreparationSummary(null).remaining)
        assertNotEquals(PreparationSummary(0).label, PreparationSummary(null).label)
    }
}
