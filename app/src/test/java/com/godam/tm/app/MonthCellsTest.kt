package com.godam.tm.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MonthCellsTest {
    @Test fun sundayFirstNovember2026StartsOnSunday() {
        // 2026년 11월 1일은 일요일이라 앞 빈칸이 없다.
        val cells = monthCells(YearMonth.of(2026, 11), sundayFirst = true)
        assertEquals(LocalDate.of(2026, 11, 1), cells.first())
        assertEquals(35, cells.size)
    }

    @Test fun mondayFirstShiftsTheSameMonthBySixCells() {
        val cells = monthCells(YearMonth.of(2026, 11), sundayFirst = false)
        repeat(6) { assertNull(cells[it]) }
        assertEquals(LocalDate.of(2026, 11, 1), cells[6])
        assertEquals(0, cells.size % 7)
    }

    @Test fun everyDayAppearsOnce() {
        val cells = monthCells(YearMonth.of(2027, 2), sundayFirst = true).filterNotNull()
        assertEquals(28, cells.size)
        assertEquals(cells, cells.distinct())
    }
}
