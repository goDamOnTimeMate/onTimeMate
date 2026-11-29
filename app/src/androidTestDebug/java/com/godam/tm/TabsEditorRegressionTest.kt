package com.godam.tm

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.domain.Schedule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TabsEditorRegressionTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<TmApplication>()
    private val nameField = hasSetTextAction() and hasText("일정 이름")

    @Test fun editingSurvivesNotificationAndActivityRecreation() = withSchedules { editing, alert ->
        ActivityScenario.launch<MainActivity>(open(editing)).use { activity ->
            seen(editing.title)
            ui.onNodeWithContentDescription("수정").performClick()
            replaceTitle("저장할 제목")
            activity.onActivity { it.startActivity(open(alert)) }
            seen(alert.title)
            activity.recreate()
            seen(alert.title)
            activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            seen("저장할 제목")
            ui.onNodeWithText("저장").performClick()
            seen("일정 상세")
            seen("저장할 제목")
            val saved = runBlocking { app.localSchedules.schedules.load().single { it.id == editing.id } }
            assertEquals(editing.copy(title = "저장할 제목"), saved)
        }
    }

    @Test fun registrationReturnsAfterNotificationWithoutCoveringTheDetail() = withSchedules { _, alert ->
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            ui.onNodeWithContentDescription("일정 추가").performClick()
            replaceTitle("등록 중인 입력")
            activity.onActivity { it.startActivity(open(alert)) }
            seen(alert.title)
            ui.onNode(nameField).assertDoesNotExist()
            activity.recreate()
            seen(alert.title)
            activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            seen("등록 중인 입력")
        }
    }

    @Test fun cancellingDiscardKeepsTheDraftAndConfirmingDiscardClearsIt() = withSchedules { editing, _ ->
        ActivityScenario.launch<MainActivity>(open(editing)).use {
            seen(editing.title)
            ui.onNodeWithContentDescription("수정").performClick()
            replaceTitle("폐기할 제목")
            seen("폐기할 제목")
            ui.onNodeWithContentDescription("뒤로").performClick()
            seen("계속 수정")
            ui.onNodeWithText("계속 수정").performClick()
            seen("폐기할 제목")
            ui.onNodeWithContentDescription("뒤로").performClick()
            seen("버리기")
            ui.onNodeWithText("버리기").performClick()
            seen("일정 상세")
            ui.onNodeWithContentDescription("수정").performClick()
            ui.waitUntil(8_000) { ui.onAllNodes(nameField).fetchSemanticsNodes().isNotEmpty() }
            ui.onNode(nameField).assertTextContains(editing.title)
            ui.onNodeWithText("폐기할 제목").assertDoesNotExist()
        }
    }

    private fun replaceTitle(text: String) {
        ui.waitUntil(8_000) { ui.onAllNodes(nameField and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(nameField).performTextReplacement(text)
    }

    private fun open(schedule: Schedule) = Intent(app, MainActivity::class.java)
        .putExtra("scheduleId", schedule.id).putExtra("day", schedule.date.toString())
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)

    private fun seen(text: String) = ui.waitUntil(8_000) {
        ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun withSchedules(block: (Schedule, Schedule) -> Unit) {
        val prefs = app.preferences.now()
        val day = LocalDate.now(app.clock).plusDays(1)
        val editing = Schedule(title = "편집할 일정", date = day, startMinute = 540, endMinute = 630)
        val alert = Schedule(title = "알림으로 연 일정", date = day, startMinute = 660, endMinute = 720)
        val store = app.localSchedules.schedules
        try {
            runBlocking {
                app.preferences.save(prefs.copy(permissionsShown = true))
                store.save(editing, true)
                store.save(alert, true)
            }
            block(editing, alert)
        } finally {
            runBlocking {
                store.delete(editing.id)
                store.delete(alert.id)
                app.preferences.save(prefs)
            }
        }
    }
}
