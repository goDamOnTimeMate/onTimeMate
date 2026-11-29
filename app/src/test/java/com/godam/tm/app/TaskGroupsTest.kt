package com.godam.tm.app

import com.godam.tm.domain.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TaskGroupsTest {
    private val today = LocalDate.of(2026, 11, 29)

    @Test fun tasksAreSplitByDueDateAndCompletion() {
        val groups = listOf(
            TaskItem("a", today.minusDays(2), "지난 과제"),
            TaskItem("b", today, "오늘 할 일"),
            TaskItem("c", today.plusDays(3), "다음 주 발표"),
            TaskItem("d", today.minusDays(1), "끝낸 일", completed = true),
        ).grouped(today)
        assertEquals(listOf("a"), groups.overdue.map { it.id })
        assertEquals(listOf("b"), groups.today.map { it.id })
        assertEquals(listOf("c"), groups.later.map { it.id })
        assertEquals(listOf("d"), groups.done.map { it.id })
    }

    @Test fun completedTasksNeverCountAsOverdue() {
        val groups = listOf(TaskItem("x", today.minusDays(5), "예전 일", completed = true)).grouped(today)
        assertEquals(0, groups.overdue.size)
    }
}
