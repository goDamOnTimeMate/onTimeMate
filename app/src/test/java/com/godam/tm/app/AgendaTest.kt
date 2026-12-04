package com.godam.tm.app

import com.godam.tm.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AgendaTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val friday = LocalDate.of(2026, 11, 27)
    private fun at(day: LocalDate, hour: Int, minute: Int = 0): Instant = day.atTime(hour, minute).atZone(zone).toInstant()

    @Test fun upcomingSkipsSchedulesThatAlreadyStarted() {
        val morning = Schedule("a", "1교시", friday, 9 * 60, 10 * 60)
        val afternoon = Schedule("b", "팀플", friday, 14 * 60, 15 * 60)
        val next = listOf(morning, afternoon).upcoming(at(friday, 10), zone)
        assertEquals("b", next?.schedule?.id)
    }

    @Test fun upcomingFindsTheNextWeeklyOccurrence() {
        // 월요일마다 반복. 금요일 오후 기준으로 다음 월요일 회차가 나와야 한다.
        val lecture = Schedule("m", "모바일 강의", friday.minusDays(4), 9 * 60, 10 * 60, repeatMask = 1)
        val next = listOf(lecture).upcoming(at(friday, 18), zone)
        assertEquals(LocalDate.of(2026, 11, 30), next?.day)
    }

    @Test fun upcomingCanShowAScheduleMonthsAway() {
        val appointment = Schedule("future", "발표", friday.plusMonths(3), 540, 600)
        assertEquals(appointment.date, listOf(appointment).upcoming(at(friday, 18), zone)?.day)
    }

    @Test fun upcomingPreviewMixesWeeklyOccurrencesAndOtherSchedulesInDateOrder() {
        val weekly = Schedule("weekly", "강의", friday, 540, 600, repeatMask = 16, repeatEnd = friday.plusWeeks(2))
        val single = Schedule("single", "발표", friday.plusDays(2), 540, 600)
        val preview = listOf(weekly, single).upcomingFrom(friday.plusDays(1), limit = 3)
        assertEquals(listOf(single.date, friday.plusWeeks(1), friday.plusWeeks(2)), preview.map { it.day })
    }

    @Test fun editedOccurrenceUsesItsOwnTimeInTheAgendaAndDepartureTimeline() {
        val selected = friday.plusWeeks(1)
        val plan = DeparturePlan(RouteInput(RoutePlace("집"), RoutePlace("학교"), TravelMode.WALK), 10, TravelEstimate(1200))
        val weekly = Schedule("weekly", "강의", friday, 540, 600, repeatMask = 16, departure = plan,
            occurrenceTimes = mapOf(selected to ScheduleTime(780, 840)))
        val other = Schedule("other", "팀플", selected, 660, 720)
        val rows = listOf(weekly, other)

        val daily = rows.on(selected)
        assertEquals(listOf(other.id, weekly.id), daily.map { it.schedule.id })
        val edited = daily.last()
        assertEquals(at(selected, 13), edited.arrival(zone))
        assertEquals(at(selected, 12, 40), edited.leaveAt(zone))
        assertEquals(at(selected, 12, 30), edited.prepareAt(zone))
        assertEquals(other.id, rows.upcoming(at(selected, 10), zone)?.schedule?.id)
        assertEquals(edited, rows.upcoming(at(selected, 12), zone))
        assertEquals(weekly, nextTodaySchedule(rows, at(selected, 12), zone))
        assertEquals(at(friday, 9), rows.on(friday).single().arrival(zone))
        assertEquals(at(selected.plusWeeks(1), 9), rows.on(selected.plusWeeks(1)).single().arrival(zone))
    }

    @Test fun countdownSwitchesAtPreparationDepartureAndCompletion() {
        val prepare = at(friday, 13, 10)
        val leave = at(friday, 13, 30)
        val arrival = at(friday, 14)
        fun display(now: Instant, departed: Boolean = false) = countdown(now, prepare, leave, arrival, departed)

        assertEquals("준비 시작까지" to "10분", display(at(friday, 13)))
        assertEquals("권장 출발까지" to "20분", display(prepare))
        assertEquals("출발 안내" to "지금 출발", display(leave))
        assertEquals("출발 완료 · 도착까지" to "35분", display(at(friday, 13, 25), departed = true))
    }

    @Test fun zeroPreparationGoesDirectlyToDeparture() {
        val leave = at(friday, 13, 30)
        assertEquals("출발 안내" to "지금 출발", countdown(leave, leave, leave, at(friday, 14), false))
    }

    @Test fun dayLabelsUseRelativeWordsNearToday() {
        assertEquals("오늘", dayLabel(friday, friday))
        assertEquals("내일", dayLabel(friday.plusDays(1), friday))
        assertEquals("12월 2일 (수)", dayLabel(LocalDate.of(2026, 12, 2), friday))
    }

    @Test fun remainingLabelRoundsUpToMinutes() {
        val now = at(friday, 8)
        assertEquals("1분", remainingLabel(now, now.plusSeconds(10)))
        assertEquals("1시간 5분", remainingLabel(now, now.plusSeconds(65 * 60)))
        assertEquals("지금", remainingLabel(now, now.minusSeconds(30)))
    }

    @Test fun travelGuessGrowsWithDistanceAndDependsOnMode() {
        val campus = GeoPoint(37.5665, 126.9780)
        val station = GeoPoint(37.5547, 126.9707)
        val walk = guessTravelMinutes(campus, station, TravelMode.WALK)
        val car = guessTravelMinutes(campus, station, TravelMode.CAR)
        assertTrue(walk > car)
        assertEquals(0, walk % 5)
        assertEquals(5, guessTravelMinutes(campus, campus, TravelMode.WALK))
    }
}
