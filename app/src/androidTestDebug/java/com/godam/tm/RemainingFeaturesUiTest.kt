package com.godam.tm

import android.view.View
import android.widget.DatePicker
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.withId
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.TaskItem
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

class RemainingFeaturesUiTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<TmApplication>()

    @Test fun monthPickerKeepsTheSelectedDayUntilConfirmAndHandlesLeapYear() = withMainActivity { activity ->
        val today = LocalDate.now(app.clock)
        ui.onNodeWithText("캘린더").performClick()
        openMonthPicker()
        chooseYear("2101")
        ui.onNodeWithText("적용").assertIsNotEnabled()
        ui.onNodeWithText("취소").performClick()
        ui.onNodeWithText("${today.year}년 ${today.monthValue}월").assertExists()

        openMonthPicker()
        chooseYear("2028")
        ui.onNodeWithText("1월").performScrollTo().performClick()
        ui.onNodeWithText("적용").performClick()
        ui.onNodeWithContentDescription("1월 31일, 일정", substring = true).performScrollTo().performClick()

        openMonthPicker()
        ui.onNodeWithText("2월").performScrollTo().performClick()
        ui.onNodeWithText("적용").performClick()
        ui.onNodeWithContentDescription("2월 29일, 일정", substring = true).assertIsSelected()
        activity.recreate()
        ui.onNodeWithContentDescription("2월 29일, 일정", substring = true).assertIsSelected()
    }

    @Test fun editsTaskWithoutLosingTheCompletedStateOrLinkedSchedule() {
        val day = LocalDate.now(app.clock)
        val token = UUID.randomUUID().toString().take(8)
        val schedule = Schedule(title = "연결 일정 $token", date = day, startMinute = 540, endMinute = 600, alertEnabled = false)
        val task = TaskItem(day = day, name = "기한 수정 $token", scheduleId = schedule.id, completed = true)
        val services = app.localSchedules
        try {
            runBlocking {
                services.schedules.save(schedule, true)
                services.tasks.save(task, true)
            }
            withMainActivity {
                ui.onNode(hasText("할 일") and hasClickAction()).performClick()
                ui.onNodeWithText("완료").performClick()
                ui.waitUntil(8_000) { ui.onAllNodesWithContentDescription("${task.name} 수정").fetchSemanticsNodes().isNotEmpty() }
                ui.onNodeWithContentDescription("${task.name} 수정").performClick()
                val newName = "수정한 할 일 $token"
                ui.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement(newName)
                ui.onNode(hasText("기한", substring = true) and hasAnyAncestor(isDialog())).performClick()
                val due = day.plusDays(2)
                onView(isAssignableFrom(DatePicker::class.java)).perform(object : ViewAction {
                    override fun getConstraints(): Matcher<View> = isAssignableFrom(DatePicker::class.java)
                    override fun getDescription() = "choose the updated due date"
                    override fun perform(uiController: UiController, view: View) {
                        (view as DatePicker).updateDate(due.year, due.monthValue - 1, due.dayOfMonth)
                    }
                })
                onView(withId(android.R.id.button1)).perform(click())
                ui.onNodeWithText("저장").performClick()
                ui.waitUntil(8_000) { ui.onAllNodesWithContentDescription("$newName 수정").fetchSemanticsNodes().isNotEmpty() }
                assertEquals(task.copy(name = newName, day = due), runBlocking { services.tasks.load().first { it.id == task.id } })
            }
        } finally {
            runBlocking {
                services.tasks.delete(task.id)
                services.schedules.delete(schedule.id)
            }
        }
    }

    @Test fun addsTaskWithAnOptionalScheduleAndCanUnlinkIt() {
        val day = LocalDate.now(app.clock)
        val token = UUID.randomUUID().toString().take(8)
        val schedule = Schedule(title = "연결 대상 $token", date = day, startMinute = 540, endMinute = 600, alertEnabled = false)
        val name = "일정 연결 할 일 $token"
        val services = app.localSchedules
        try {
            runBlocking { services.schedules.save(schedule, true) }
            withMainActivity {
                ui.onNode(hasText("할 일") and hasClickAction()).performClick()
                ui.waitUntil(8_000) { ui.onAllNodesWithText("일정 연결 (선택)").fetchSemanticsNodes().isNotEmpty() }
                ui.onNode(hasSetTextAction() and hasText("할 일 이름")).performTextReplacement(name)
                ui.onNodeWithText("일정 연결 (선택)").performScrollTo().performClick()
                ui.onNodeWithText("09:00 · ${schedule.title}").performClick()
                ui.onNodeWithText("추가").performScrollTo().performClick()
                val edit = ui.onNodeWithContentDescription("$name 수정")
                ui.waitUntil(8_000) { ui.onAllNodesWithContentDescription("$name 수정").fetchSemanticsNodes().isNotEmpty() }
                val created = runBlocking { services.tasks.load().single { it.name == name } }
                assertEquals(schedule.id, created.scheduleId)

                edit.performScrollTo().performClick()
                ui.onNodeWithText("연결 일정 · ${schedule.title}").performClick()
                ui.onNodeWithText("연결하지 않음").performClick()
                ui.onNodeWithText("저장").performClick()
                ui.waitUntil(8_000) { ui.onAllNodesWithText("할 일 수정").fetchSemanticsNodes().isEmpty() }
                assertEquals(created.copy(scheduleId = null), runBlocking { services.tasks.load().single { it.id == created.id } })
            }
        } finally {
            runBlocking {
                services.tasks.load().filter { it.name == name }.forEach { services.tasks.delete(it.id) }
                services.schedules.delete(schedule.id)
            }
        }
    }

    private fun openMonthPicker() = ui.onNodeWithContentDescription("연도·월 선택").performScrollTo().performClick()

    private fun chooseYear(value: String) {
        ui.onNode(hasSetTextAction() and hasText("연도")).performTextReplacement(value)
    }

    private fun withMainActivity(block: (ActivityScenario<MainActivity>) -> Unit) {
        val previous = app.preferences.now()
        try {
            runBlocking { app.preferences.save(previous.copy(permissionsShown = true)) }
            ActivityScenario.launch(MainActivity::class.java).use(block)
        } finally {
            runBlocking { app.preferences.save(previous) }
        }
    }
}
