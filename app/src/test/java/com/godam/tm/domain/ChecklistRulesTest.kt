package com.godam.tm.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecklistRulesTest {
    @Test fun completionFilterWorksForTasksAndOccurrencePreparations() {
        val day = java.time.LocalDate.of(2026, 11, 30)
        val nextWeek = day.plusWeeks(1)
        val data = PreparationData(
            items = listOf(PreparationItem("item", "schedule", "충전기")),
            checked = setOf(PreparationCheck("item", day)),
        )
        assertTrue(matchesCompletionFilter(data.isChecked("item", day), 2))
        assertFalse(matchesCompletionFilter(data.isChecked("item", nextWeek), 2))
        assertTrue(matchesCompletionFilter(data.isChecked("item", nextWeek), 1))
        assertTrue(matchesCompletionFilter(false, 0))
        assertTrue(matchesCompletionFilter(true, 0))
    }
}
