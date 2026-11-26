package com.godam.tm.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class FavoriteTemplatesTest {
    private val point = GeoPoint(37.63, 127.02)
    private val route = RouteInput(RoutePlace("현재 위치", point), RoutePlace("학교", point, Instant.now(), "선택한 학교"), TravelMode.WALK)
    private val schedule = Schedule(title = "강의", date = LocalDate.of(2026, 11, 15), startMinute = 540, endMinute = 600,
        departure = DeparturePlan(route, 10, TravelEstimate(1200)))

    @Test fun templateDropsProviderDataAndOldDeviceFixButKeepsUserCoordinates() {
        val favorite = requireNotNull(FavoriteTemplates.from(schedule, false))
        assertEquals(RoutePlace(), favorite.route.origin)
        assertEquals(RoutePlace("학교"), favorite.route.destination)
        assertEquals("현재 위치 → 학교", favorite.name)
        val manual = route.copy(origin = RoutePlace("37.63,127.02"))
        assertEquals(manual.origin, FavoriteTemplates.from(schedule.copy(departure = schedule.departure!!.copy(route = manual)), false)!!.route.origin)
    }

    @Test fun routeAndScheduleTemplatesDeduplicateIndependently() {
        val routeTemplate = requireNotNull(FavoriteTemplates.from(schedule, false))
        val scheduleTemplate = requireNotNull(FavoriteTemplates.from(schedule, true))
        assertTrue(FavoriteTemplates.contains(listOf(routeTemplate.copy(id = "saved")), routeTemplate))
        assertFalse(FavoriteTemplates.contains(listOf(routeTemplate.copy(id = "saved")), scheduleTemplate))
    }

    @Test fun applyingATemplatePreservesDateAndRequiresAnewEstimate() {
        val draft = ScheduleDraft.from(schedule).copy(date = schedule.date.plusWeeks(1), title = "새 일정")
        val routeTemplate = requireNotNull(FavoriteTemplates.from(schedule, false))
        val applied = FavoriteTemplates.apply(draft, routeTemplate)
        assertEquals(draft.date, applied.date)
        assertEquals("새 일정", applied.title)
        assertNull(applied.departure)
        assertEquals("학교", applied.location)
        assertEquals("강의", FavoriteTemplates.apply(draft, requireNotNull(FavoriteTemplates.from(schedule, true))).title)
    }
}
