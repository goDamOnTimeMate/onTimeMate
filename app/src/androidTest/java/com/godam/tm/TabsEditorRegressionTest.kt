package com.godam.tm

import android.content.Intent
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import com.godam.tm.app.AppModel
import com.godam.tm.app.CalendarScreen
import com.godam.tm.app.Navigator
import com.godam.tm.data.GeocoderPlaceSearch
import com.godam.tm.data.LocalScheduleServices
import com.godam.tm.data.ScheduleDatabase
import java.util.UUID
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.MascotKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TabsEditorRegressionTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<TmApplication>()
    private val nameField = hasSetTextAction() and hasText("일정 이름")

    @Test fun mascotSetupCanBeChangedOrCancelledAndSurvivesRelaunch() = withSchedules { _, _ ->
        runBlocking { app.preferences.saveMascot(null) }
        ActivityScenario.launch(MainActivity::class.java).use {
            seen("나와 닮은 메이트를 골라 주세요")
            ui.onNodeWithText("이 메이트와 시작하기").performScrollTo().assertIsNotEnabled()
            ui.onNodeWithText("동그라미 · 느긋한 메이트").performScrollTo().performClick()
            ui.onNodeWithText("이 메이트와 시작하기").performScrollTo().performClick()
            seen("느긋한 메이트와 함께 시작해요!")
            ui.onNodeWithText("마이").performClick()
            seen("느긋한 메이트")
            ui.onNodeWithText("캐릭터 변경").performScrollTo().performClick()
            ui.onNodeWithText("네모 · 계획적인 메이트").performScrollTo().performClick()
            ui.onNodeWithText("취소").performScrollTo().performClick()
            seen("느긋한 메이트")
            assertEquals(MascotKind.CIRCLE, app.preferences.now().mascot)
            ui.onNodeWithText("캐릭터 변경").performScrollTo().performClick()
            ui.onNodeWithText("세모 · 꼼꼼한 메이트").performScrollTo().performClick()
            ui.onNodeWithText("적용하기").performScrollTo().performClick()
            seen("꼼꼼한 메이트")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            seen("오늘 일정")
            ui.onNodeWithText("나와 닮은 메이트를 골라 주세요").assertDoesNotExist()
            ui.onNode(hasText("할 일") and hasClickAction()).performClick()
            ui.onNodeWithContentDescription("세모 · 준비 확인").assertExists()
        }
    }

    @Test fun editingSurvivesNotificationAndActivityRecreation() = withSchedules { editing, alert ->
        ActivityScenario.launch<MainActivity>(open(editing)).use { activity ->
            seen(editing.title)
            ui.onNodeWithContentDescription("수정").performClick()
            replaceTitle("저장할 제목")
            activity.onActivity { it.startActivity(open(alert)) }
            seen(alert.title)
            activity.recreate()
            seen(alert.title)
            activity.onActivity {
                val model = ViewModelProvider(it)[AppModel::class.java]
                model.refresh()
                assertTrue(model.busy)
                it.onBackPressedDispatcher.onBackPressed()
            }
            seen("저장할 제목")
            ui.onNodeWithText("저장").performClick()
            seen("출발 확인")
            seen("저장할 제목")
            val saved = runBlocking { app.localSchedules.schedules.load().single { it.id == editing.id } }
            assertEquals(editing.copy(title = "저장할 제목"), saved)
        }
    }

    @Test fun registrationReturnsAfterNotificationWithoutCoveringTheDetail() = withSchedules { _, alert ->
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            if (app.preferences.now().mascot == null) {
                seen("나와 닮은 메이트를 골라 주세요")
                ui.onNodeWithText("이 메이트와 시작하기").assertIsNotEnabled()
                ui.onNodeWithText("동그라미 · 느긋한 메이트").performClick()
                ui.onNodeWithText("이 메이트와 시작하기").performScrollTo().performClick()
                seen("느긋한 메이트와 함께 시작해요!")
            }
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
            seen("출발 확인")
            ui.onNodeWithContentDescription("수정").performClick()
            ui.waitUntil(8_000) { ui.onAllNodes(nameField).fetchSemanticsNodes().isNotEmpty() }
            ui.onNode(nameField).assertTextContains(editing.title)
            ui.onNodeWithText("폐기할 제목").assertDoesNotExist()
        }
    }

    @Test fun tabAndAddProtectAnEditedSchedule() = withSchedules { editing, _ ->
        ActivityScenario.launch<MainActivity>(open(editing)).use {
            seen(editing.title)
            ui.onNodeWithContentDescription("수정").performClick()
            replaceTitle("탭 전환 전 초안")
            ui.onNodeWithText("마이").performClick()
            seen("계속 작성")
            ui.onNodeWithText("계속 작성").performClick()
            seen("탭 전환 전 초안")
            ui.onNodeWithContentDescription("일정 추가").performClick()
            seen("버리기")
            ui.onNodeWithText("버리기").performClick()
            seen("등록하기")
            ui.onNodeWithText("탭 전환 전 초안").assertDoesNotExist()
            assertEquals(editing, runBlocking { app.localSchedules.schedules.load().single { it.id == editing.id } })
        }
    }

    @Test fun calendarRetriesFailedReadWithoutShowingAnEmptyDay() {
        val name = "calendar-retry-${UUID.randomUUID()}.db"
        val day = LocalDate.now(app.clock)
        val empty = "이 날은 일정이 없어요. + 버튼으로 바로 등록할 수 있어요."
        try {
            ScheduleDatabase(app, name).use { database ->
                database.writableDatabase.execSQL("ALTER TABLE schedule_exclusions RENAME TO temporarily_missing")
                ActivityScenario.launch(MainActivity::class.java).use { activity ->
                    activity.onActivity {
                        val model = AppModel(LocalScheduleServices(database, app.clock), app.preferences,
                            GeocoderPlaceSearch(app), app.clock)
                        val nav = Navigator(open = {}, back = {}, close = {}, select = {}, register = {})
                        it.setContent { CalendarScreen(model, nav, day, registerWeekly = {}, select = {}) }
                    }
                    seen("저장된 일정을 불러오지 못했어요.")
                    ui.onNodeWithText(empty).assertDoesNotExist()
                    database.writableDatabase.execSQL("ALTER TABLE temporarily_missing RENAME TO schedule_exclusions")
                    ui.onNodeWithText("다시 불러오기").performClick()
                    seen(empty)
                }
            }
        } finally {
            app.deleteDatabase(name)
        }
    }

    @Test fun weekdayRegistrationAndExclusionUseTheSameOccurrence() = withSchedules { _, _ ->
        val day = LocalDate.now(app.clock).with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.MONDAY))
        val title = "반복 검증-${UUID.randomUUID()}"
        val store = app.localSchedules.schedules
        try {
            ActivityScenario.launch(MainActivity::class.java).use { activity ->
                ui.onNodeWithText("캘린더").performClick()
                ui.onNodeWithContentDescription("월요일 반복 일정 등록").performClick()
                seen("반복 일정 등록")
                replaceTitle(title)
                ui.onNodeWithText("등록하기").performSemanticsAction(SemanticsActions.OnClick)
                ui.waitUntil(8000) { app.localSchedules.scheduleRows.value.any { it.title == title } }
                val schedule = app.localSchedules.scheduleRows.value.single { it.title == title }
                assertEquals(day, schedule.date)
                assertEquals(1, schedule.repeatMask)
                activity.onActivity { it.startActivity(open(schedule)) }
                seen("출발 확인")
                ui.onNodeWithContentDescription("삭제").performClick()
                ui.onNodeWithText("이 날짜만 제외").performClick()
                ui.waitUntil(8000) { app.localSchedules.scheduleRows.value.single { it.id == schedule.id }.excludedDays.contains(day) }
                val restored = runBlocking { store.load().single { it.id == schedule.id } }
                assertEquals(false, restored.occursOn(day))
                assertEquals(true, restored.occursOn(day.plusWeeks(1)))
            }
        } finally {
            runBlocking { store.load().filter { it.title == title }.forEach { store.delete(it.id) } }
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
                app.preferences.saveMascot(prefs.mascot)
                app.preferences.save(prefs)
            }
        }
    }
}
