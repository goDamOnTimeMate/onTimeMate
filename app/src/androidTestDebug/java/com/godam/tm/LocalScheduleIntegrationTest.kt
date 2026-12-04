package com.godam.tm

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.data.ScheduleDatabase
import com.godam.tm.data.LocalScheduleServices
import com.godam.tm.demo.DemoData
import com.godam.tm.demo.RecordingDelivery
import com.godam.tm.domain.TravelEstimate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

class LocalScheduleIntegrationTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Test fun calendarAndOpenDetailObserveChangesFromAnotherStoreCaller() {
        val app = context as TmApplication
        val store = app.localSchedules.schedules
        val id = UUID.randomUUID().toString()
        val day = LocalDate.now(app.clock)
        val row = DemoData.schedule.copy(id = id, title = "공유-$id", date = day, repeatMask = 0)
        fun seen(text: String) = ui.waitUntil(8000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        ActivityScenario.launch<LocalScheduleActivity>(Intent(context, LocalScheduleActivity::class.java)).use {
            seen("일정 등록")
            try {
                runBlocking { store.save(row, true) }
                val entry = "09:30  ${row.title}"
                seen(entry); ui.onNodeWithText(entry).performScrollTo().performClick()
                seen("준비 시작 08:40")
                seen("권장 출발 09:00")
                runBlocking { assertNotNull(store.refresh(row, TravelEstimate(600))) }
                seen("준비 시작 09:00")
                seen("권장 출발 09:20")
                val edited = app.localSchedules.scheduleRows.value.single { it.id == id }.copy(title = "변경-$id")
                runBlocking { store.save(edited, false) }
                seen(edited.title)
                runBlocking {
                    store.delete(id)
                    assertNull(store.refresh(edited, TravelEstimate(300)))
                }
                seen("해당 일정이 없습니다.")
                ui.onNodeWithText("캘린더로").performClick()
                seen("일정 등록")
                ui.onNodeWithText("09:30  ${edited.title}").assertDoesNotExist()
            } finally {
                if (app.localSchedules.scheduleRows.value.any { it.id == id }) runBlocking { store.delete(id) }
            }
        }
    }

    @Test fun savedSeriesAndReservationSurviveReopenThenDeleteTogether() = runBlocking {
        val name = "a-test-${UUID.randomUUID()}.db"
        val row = DemoData.schedule
        val edited = row.copy(title = "새 강의", startMinute = row.startMinute + 10)
        val delivery = RecordingDelivery()
        try {
            ScheduleDatabase(context, name).use { db ->
                val store = LocalScheduleServices(db, DemoData.clock, delivery).schedules
                store.save(row, true)
                val originalToken = delivery.pending.getValue(row.id).token
                store.save(edited, false)
                assertNotEquals(originalToken, delivery.pending.getValue(row.id).token)
            }
            ScheduleDatabase(context, name).use { db ->
                val services = LocalScheduleServices(db, DemoData.clock, delivery)
                val store = services.schedules
                services.alerts.restore()
                assertEquals(edited, store.load().single())
                assertEquals(delivery.pending.getValue(row.id), services.alerts.state.value.entries.single())
                assertNull(store.refresh(row, TravelEstimate(900)))
                store.delete(row.id)
                assertTrue(delivery.pending.isEmpty())
                assertTrue(db.alarms().isEmpty())
                assertNull(store.refresh(edited, TravelEstimate(900)))
            }
            ScheduleDatabase(context, name).use { assertTrue(it.loadAll().isEmpty()) }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun calendarReopensSeriesAndRetainsEditsAcrossRotation() {
        val title = "A-${UUID.randomUUID().toString().take(8)}"
        fun launch() = ActivityScenario.launch<LocalScheduleActivity>(Intent(context, LocalScheduleActivity::class.java))
        fun seen(text: String) = ui.waitUntil(8000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        fun tap(text: String) = ui.onNodeWithText(text).performScrollTo().performClick()
        fun savedCount() = runBlocking {
            (context as TmApplication).localSchedules.schedules.load().count { it.title == title }
        }
        val today = LocalDate.now()
        val weekday = listOf("월", "화", "수", "목", "금", "토", "일")[today.dayOfWeek.value - 1]
        launch().use { activity ->
            seen("일정 등록"); ui.onNodeWithText("＋").performClick()
            ui.onNodeWithText("일정 이름").performTextInput(title)
            activity.recreate()
            seen(title); tap("전체 편집")
            ui.onNodeWithText(title).assertExists()
            assertEquals(0, savedCount())
            tap(weekday)
            ui.onNodeWithText("장소 (선택)").performScrollTo().performTextInput("강의동")
            activity.recreate()
            seen("강의동"); tap("일정 저장"); seen("09:00  $title")
            assertEquals(1, savedCount())
        }
        launch().use {
            seen("09:00  $title"); tap("09:00  $title"); seen("강의동")
            tap("일정 수정")
            ui.onNodeWithText("일정 이름").performTextReplacement("$title-edit")
            androidx.test.espresso.Espresso.closeSoftKeyboard()
            tap("일정 저장"); seen("09:00  $title-edit")
            tap("09:00  $title-edit"); tap("일정 삭제")
            seen("반복 일정 전체를 삭제할까요?")
            ui.onNodeWithText("삭제").performClick()
            seen("일정 등록")
            ui.onNodeWithText("09:00  $title-edit").assertDoesNotExist()
        }
    }
}
