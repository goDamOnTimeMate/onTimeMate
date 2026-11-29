package com.godam.tm

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.demo.DemoData
import com.godam.tm.domain.Schedule
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

class NotificationDetailTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<TmApplication>()
    private val day = DemoData.schedule.date.plusWeeks(1)
    private fun intent() = Intent(app, LocalScheduleActivity::class.java)
    private fun link(id: String, date: LocalDate) = intent().putExtra("scheduleId", id)
        .putExtra("day", date.toString()).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
    private fun seen(text: String) = ui.waitUntil(8000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun tap(text: String) = ui.onNodeWithText(text).performClick()
    private fun withSeries(test: (Schedule) -> Unit) {
        val row = DemoData.schedule.copy(id = UUID.randomUUID().toString(), title = "알림 검증",
            repeatMask = 1 shl (day.dayOfWeek.value - 1))
        val store = app.localSchedules.schedules
        runBlocking { store.save(row, true) }
        try { test(row) } finally { runBlocking { store.delete(row.id) } }
    }

    @Test fun coldLinkShowsTheOccurrenceAndReturnsHomeAcrossRecreation() = withSeries { row ->
        ActivityScenario.launch<LocalScheduleActivity>(link(row.id, day)).use { activity ->
            seen("$day   09:30 – 11:00"); seen("권장 출발 08:40")
            activity.recreate()
            seen(row.title); tap("홈으로"); seen("홈")
            activity.recreate()
            seen("홈"); tap("캘린더 열기"); seen("일정 등록")
        }
    }

    @Test fun malformedPayloadLeavesTheCurrentDestinationAlone() {
        val invalid = intent().putExtra("scheduleId", "s1").putExtra("day", "2026-02-30")
        ActivityScenario.launch<LocalScheduleActivity>(invalid).use { activity ->
            seen("일정 등록"); tap("＋")
            ui.onNodeWithText("일정 이름").performTextInput("유지")
            activity.onActivity { it.startActivity(link(" ", day)) }
            activity.onActivity { it.startActivity(link("s1", LocalDate.of(2200, 1, 1))) }
            seen("유지"); ui.onNodeWithText("전체 편집").assertExists()
        }
    }

    @Test fun warmLinksReplaceTheOccurrenceAndBackRestoresTheQuickDraft() = withSeries { row ->
        ActivityScenario.launch<LocalScheduleActivity>(intent()).use { activity ->
            seen("일정 등록"); tap("＋")
            ui.onNodeWithText("일정 이름").performTextInput("작성 중")
            activity.onActivity { it.startActivity(link(row.id, day)) }
            seen(row.title); ui.onNodeWithText("전체 편집").assertDoesNotExist()
            activity.onActivity { it.startActivity(link(row.id, day)) }
            activity.onActivity { it.startActivity(link(row.id, day.plusDays(1))) }
            seen("해당 일정이 없습니다.")
            activity.recreate()
            seen("해당 일정이 없습니다.")
            activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            seen("작성 중"); tap("전체 편집"); seen("작성 중")
            activity.onActivity { it.startActivity(link(row.id, day)) }
            seen(row.title)
            runBlocking { app.localSchedules.schedules.delete(row.id) }
            seen("해당 일정이 없습니다."); tap("이전 화면으로")
            seen("작성 중"); ui.onNodeWithText("일정 저장").assertExists()
        }
    }
}
