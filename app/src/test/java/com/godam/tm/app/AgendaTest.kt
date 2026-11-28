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
