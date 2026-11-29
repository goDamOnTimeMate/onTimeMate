package com.godam.tm

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.godam.tm.alarm.AlarmActivity
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TabsAlarmScreenTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<TmApplication>()

    @Test fun alarmScreenOpensTheMatchingScheduleDetail() = withSchedules { first, _ ->
        ActivityScenario.launch<AlarmActivity>(AlarmActivity.intent(app, first.id, first.date)).use {
            seen(first.title)
            ui.onNodeWithText("일정 상세 보기").performClick()
            seen("일정 상세")
            seen(first.title)
        }
    }

    @Test fun reusedAlarmActivityAppliesCompletionToTheNewSchedule() = withSchedules { first, second ->
        val openFirst = AlarmActivity.intent(app, first.id, first.date)
        val openSecond = AlarmActivity.intent(app, second.id, second.date)
        assertFalse(openFirst.filterEquals(openSecond))
        assertFalse(openFirst.filterEquals(AlarmActivity.intent(app, first.id, first.date.plusDays(1))))
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val activity = instrumentation.startActivitySync(openFirst) as AlarmActivity
        try {
            seen(first.title)
            instrumentation.runOnMainSync { activity.startActivity(openSecond) }
            seen(second.title)
            instrumentation.runOnMainSync { assertEquals(second.id, activity.intent.getStringExtra("scheduleId")) }
            ui.onNodeWithText(first.title).assertDoesNotExist()
            ui.onNodeWithText("지금 출발했어요").performClick()
            ui.waitUntil(8_000) {
                app.localSchedules.alerts.state.value.entries.any { it.scheduleId == second.id && it.phase == AlarmPhase.DEPARTED }
            }
            assertFalse(app.localSchedules.alerts.state.value.entries.any { it.scheduleId == first.id && it.phase == AlarmPhase.DEPARTED })
        } finally {
            instrumentation.runOnMainSync { if (!activity.isFinishing) activity.finish() }
        }
    }

    @Test fun deniedSnoozeShowsFailureAndLeavesTheAlarmScreenOpen() = withSchedules { first, _ ->
        ActivityScenario.launch<AlarmActivity>(AlarmActivity.intent(app, first.id, first.date)).use {
            seen(first.title)
            ui.onNodeWithText("5분 후 알림").performClick()
            seen("알림 설정을 확인한 뒤 다시 시도해 주세요.")
            ui.onNodeWithText(first.title).assertExists()
            ui.onNodeWithText("5분 뒤에 다시 알려 드릴게요.").assertDoesNotExist()
        }
    }

    private fun seen(text: String) = ui.waitUntil(8_000) {
        ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun withSchedules(block: (Schedule, Schedule) -> Unit) {
        val day = LocalDate.now(app.clock).plusDays(1)
        val plan = DeparturePlan(RouteInput(RoutePlace("집"), RoutePlace("학교"), TravelMode.TRANSIT), 10, TravelEstimate(600))
        val first = Schedule(title = "첫 번째 알림", date = day, startMinute = 540, endMinute = 600, departure = plan, alertEnabled = false)
        val second = first.copy(id = java.util.UUID.randomUUID().toString(), title = "두 번째 알림", date = day.plusDays(1))
        val store = app.localSchedules.schedules
        try {
            runBlocking { store.save(first, true); store.save(second, true) }
            block(first, second)
        } finally {
            runBlocking { store.delete(first.id); store.delete(second.id) }
        }
    }
}
