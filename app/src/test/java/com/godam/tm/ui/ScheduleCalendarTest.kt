package com.godam.tm.ui

import com.godam.tm.domain.ScheduleDraft
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ScheduleCalendarTest {
    @Test fun saveReturnsToSelectedOccurrenceOrFirstDayOfEditedSeries() {
        val monday = LocalDate.of(2026, 11, 16)
        val weekly = ScheduleDraft(title = "수요일 강의", date = monday, repeatMask = 1 shl 2).toSchedule()
        val nextWednesday = monday.plusDays(9)
        assertEquals(nextWednesday, weekly.calendarDayAfterSave(nextWednesday))
        assertEquals(monday.plusDays(2), weekly.calendarDayAfterSave(monday))
        assertEquals(monday, weekly.copy(repeatMask = 0).calendarDayAfterSave(nextWednesday))
    }
}
