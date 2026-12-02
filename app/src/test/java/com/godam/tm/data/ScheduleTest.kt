package com.godam.tm.data

import com.godam.tm.domain.*

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ScheduleTest {
    private val monday = LocalDate.of(2026, 11, 16)
    private fun schedule(mask: Int = 0) = Schedule(title = "강의", date = monday, startMinute = 540, endMinute = 600, repeatMask = mask)

    @Test fun scheduleColorsReadLegacyPresetsAndRoundTripCustomValues() {
        val custom = ScheduleColor.custom("#20a493")!!
        assertEquals("#20A493", custom.name)
        assertEquals(custom, ScheduleColor.fromStored(custom.name))
        assertEquals(ScheduleColor.GREEN, ScheduleColor.fromStored("GREEN"))
        assertNull(ScheduleColor.custom("#FFAA"))
    }

    @Test fun singleScheduleOnlyOccursOnItsDate() {
        assertTrue(schedule().occursOn(monday))
        assertFalse(schedule().occursOn(monday.plusWeeks(1)))
    }
    @Test fun weeklySeriesStartsInTheSelectedMonth() {
        val weekly = schedule(1 or (1 shl 2))
        assertFalse(weekly.occursOn(monday.minusWeeks(3)))
        assertTrue(weekly.occursOn(monday.minusWeeks(1)))
        assertTrue(weekly.occursOn(monday))
        assertFalse(weekly.occursOn(monday.plusDays(1)))
        assertTrue(weekly.occursOn(monday.plusDays(2)))
        assertTrue(weekly.occursOn(monday.plusWeeks(4)))
    }

    @Test fun decemberThursdaySeriesIncludesAllThursdaysOfItsFirstMonth() {
        val endOfMonth = LocalDate.of(2026, 12, 31)
        val weekly = schedule(1 shl 3).copy(date = endOfMonth, excludedDays = setOf(endOfMonth.minusWeeks(2)))
        assertEquals(listOf(3, 10, 24, 31),
            (1..31).filter { weekly.occursOn(endOfMonth.withDayOfMonth(it)) })
        assertEquals(endOfMonth.withDayOfMonth(3), nextOccurrence(weekly, LocalDate.of(2026, 11, 26)))
        assertFalse(weekly.occursOn(LocalDate.of(2026, 11, 26)))
    }
    @Test fun weeklySeriesCrossesYearAndLeapDay() {
        val recurring = Schedule(title = "반복", date = LocalDate.of(2027, 12, 30), startMinute = 0, endMinute = 30, repeatMask = 127)
        assertTrue(recurring.occursOn(LocalDate.of(2028, 2, 29)))
    }
    @Test fun explicitPeriodLimitsOccurrencesAndIncludesItsEndDate() {
        val start = LocalDate.of(2026, 12, 10)
        val end = start.plusWeeks(2)
        val weekly = schedule(1 shl 3).copy(date = end, repeatStart = start, repeatEnd = end,
            excludedDays = setOf(start.plusWeeks(1)))
        assertFalse(weekly.occursOn(start.minusWeeks(1)))
        assertEquals(start, nextOccurrence(weekly, start.minusWeeks(1)))
        assertEquals(end, nextOccurrence(weekly, start.plusDays(1)))
        assertNull(nextOccurrence(weekly, end.plusDays(1)))
        assertNotNull(ScheduleDraft.from(weekly).copy(repeatEnd = start.minusDays(1)).error())
        assertNotNull(ScheduleDraft.from(weekly).copy(repeatStart = start.plusDays(1), repeatEnd = start.plusDays(2)).error())
    }
    @Test fun blankOrTooLongNamesAndInvalidTimesCannotBeSaved() {
        val draft = ScheduleDraft(title = "강의", date = monday)
        listOf(draft.copy(title = "  "), draft.copy(title = "a".repeat(101)), draft.copy(endMinute = draft.startMinute), draft.copy(startMinute = -1), draft.copy(endMinute = 1440), draft.copy(location = "a".repeat(201)), draft.copy(repeatMask = 128)).forEach { assertNotNull(it.error()) }
        assertNull(draft.copy(startMinute = 0, endMinute = 1439).error())
    }
    @Test fun savingTrimsTextAndPreservesIdentity() {
        val saved = ScheduleDraft(title = " 강의 ", date = monday, location = " 301호 ").toSchedule("stable-id")
        assertEquals("강의", saved.title)
        assertEquals("301호", saved.location)
        assertEquals("stable-id", saved.id)
    }
    @Test fun clearingRepeatTurnsSeriesIntoOneSchedule() {
        val once = schedule(127).copy(repeatMask = 0)
        assertTrue(once.occursOn(monday))
        assertFalse(once.occursOn(monday.plusDays(1)))
    }

    @Test fun occurrenceTimeOverridesOnlyTheSelectedDate() {
        val series = schedule(1)
        val selected = monday.plusWeeks(1)
        val newTime = ScheduleTime(780, 850)
        val edited = series.copy(occurrenceTimes = mapOf(selected to newTime))

        assertEquals(series.timeOn(monday), edited.timeOn(monday))
        assertEquals(newTime, edited.timeOn(selected))
        assertEquals(series.timeOn(selected.plusWeeks(1)), edited.timeOn(selected.plusWeeks(1)))

        val changedDefaults = edited.copy(startMinute = 600, endMinute = 660)
        assertEquals(newTime, changedDefaults.timeOn(selected))
        assertEquals(ScheduleTime(600, 660), changedDefaults.timeOn(monday))
        assertEquals(series.timeOn(monday), edited.copy(date = selected, repeatMask = 0).timeOn(selected))
        assertFalse(edited.copy(excludedDays = setOf(selected)).occursOn(selected))
    }

    @Test fun occurrenceTimeRejectsInvalidSameDayRanges() {
        assertThrows(IllegalArgumentException::class.java) { ScheduleTime(-1, 60) }
        assertThrows(IllegalArgumentException::class.java) { ScheduleTime(600, 600) }
        assertThrows(IllegalArgumentException::class.java) { ScheduleTime(600, 599) }
        assertThrows(IllegalArgumentException::class.java) { ScheduleTime(1438, 1440) }
    }
}
