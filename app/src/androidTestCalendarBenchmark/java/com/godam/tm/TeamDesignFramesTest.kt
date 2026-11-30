package com.godam.tm

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.godam.tm.alarm.AlarmActivity
import com.godam.tm.app.AppModel
import com.godam.tm.app.AppShell
import com.godam.tm.data.GeocoderPlaceSearch
import com.godam.tm.data.LocalScheduleServices
import com.godam.tm.data.ScheduleDatabase
import com.godam.tm.domain.*
import com.godam.tm.ui.TmTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.*
import java.util.UUID

/** 팀 시안과 대조할 실제 Compose 화면. 장애 주입은 매 실행마다 만든 임시 DB에만 적용한다. */
class TeamDesignFramesTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<TmApplication>()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val day = LocalDate.of(2026, 11, 19)
    private val clock = Clock.fixed(Instant.parse("2026-11-18T23:05:00Z"), ZoneId.of("Asia/Seoul"))
    private val lecture = Schedule(title = "전공 강의", date = day, startMinute = 540, endMinute = 630,
        location = "한성대학교 상상관 310호", departure = DeparturePlan(
            RouteInput(RoutePlace("집"), RoutePlace("학교"), TravelMode.TRANSIT), 10, TravelEstimate(1800)))

    private fun seen(text: String) = ui.waitUntil(10_000) {
        ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun capture(name: String) {
        ui.waitForIdle()
        val mode = app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val folder = if (mode == Configuration.UI_MODE_NIGHT_YES) "dark" else "light"
        val dir = File(app.getExternalFilesDir(null), "design-frames/$folder").apply { mkdirs() }
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try { File(dir, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) } }
        finally { bitmap.recycle() }
    }

    @Test fun compareDesignStates() {
        check(app.packageName == "com.godam.tm.calendarBenchmark")
        val prefs = app.preferences.now()
        val name = "design-" + UUID.randomUUID() + ".db"
        val db = ScheduleDatabase(app, name)
        val services = LocalScheduleServices(db, clock)
        try {
            runBlocking { app.preferences.save(prefs.copy(permissionsShown = true)) }
            ActivityScenario.launch(MainActivity::class.java).use { activity ->
                lateinit var model: AppModel
                activity.onActivity { screen ->
                    model = AppModel(services, app.preferences, GeocoderPlaceSearch(app), clock)
                    screen.setContent { TmTheme { AppShell(model, null) {} } }
                }
                seen("다음 일정이 없어요")
                capture("home-empty")
                runBlocking {
                    services.saveWithPreparations(lecture, true, listOf("학생증", "노트북"))
                    services.schedules.save(Schedule(title = "팀 프로젝트 회의", date = day, startMinute = 840,
                        endMinute = 900, location = "온라인"), true)
                    services.schedules.save(Schedule(title = "아르바이트", date = day, startMinute = 1110,
                        endMinute = 1320, location = "한성대입구"), true)
                }
                activity.onActivity { model.refresh() }
                seen("2개 중 0개 · 준비도 0%")
                capture("home")
                ui.onNodeWithText("준비물 체크").performClick()
                seen("노트북")
                ui.onNodeWithText("노트북").performClick()
                seen("2개 중 1개 · 준비도 50%")
                capture("home-checklist")
                androidx.test.espresso.Espresso.pressBack()
                db.writableDatabase.execSQL("ALTER TABLE preparation_items RENAME TO frame_items")
                activity.onActivity { model.refresh() }
                seen("준비물을 불러오지 못했어요.")
                ui.onNodeWithText("08:20").assertExists()
                capture("home-items-error")
                db.writableDatabase.execSQL("ALTER TABLE frame_items RENAME TO preparation_items")
                ui.onNodeWithText("다시 불러오기").performClick()
                seen("2개 중 1개 · 준비도 50%")
                ui.onNodeWithText("캘린더").performClick()
                seen("아르바이트")
                capture("calendar")
                ui.onNodeWithContentDescription("11월 20일, 일정 0개").performClick()
                seen("이 날은 일정이 없어요. + 버튼으로 바로 등록할 수 있어요.")
                capture("calendar-empty")
                db.writableDatabase.execSQL("ALTER TABLE schedules RENAME TO frame_schedules")
                activity.onActivity { model.load() }
                seen("저장된 일정을 불러오지 못했어요.")
                capture("calendar-error")
                db.writableDatabase.execSQL("ALTER TABLE frame_schedules RENAME TO schedules")
                ui.onNodeWithText("다시 불러오기").performClick()
                seen("이 날은 일정이 없어요. + 버튼으로 바로 등록할 수 있어요.")
                ui.onNodeWithContentDescription("일정 추가").performClick()
                val title = hasSetTextAction() and hasText("일정 이름")
                ui.onNode(title).performTextReplacement("검증용 강의")
                db.writableDatabase.execSQL("CREATE TRIGGER frame_fail BEFORE INSERT ON schedules BEGIN SELECT RAISE(ABORT, 'test'); END")
                ui.onNodeWithText("등록하기").performScrollTo().performClick()
                seen("다시 저장")
                ui.onNode(title).performScrollTo().assertTextContains("검증용 강의")
                capture("register-error")
                db.writableDatabase.execSQL("DROP TRIGGER frame_fail")
                ui.onNodeWithText("다시 저장").performScrollTo().performClick()
                seen("검증용 강의")
            }
            val alarm = lecture.copy(date = LocalDate.now(app.clock).plusDays(1), alertEnabled = true)
            try {
                runBlocking { app.localSchedules.saveWithPreparations(alarm, true, listOf("학생증", "노트북")) }
                ActivityScenario.launch<AlarmActivity>(AlarmActivity.intent(app, alarm.id, alarm.date)).use {
                    seen(alarm.title)
                    capture("alarm")
                    ui.onNodeWithText("출발 확인").performClick()
                    seen("출발 확인")
                    seen("알림 설정 열기")
                    capture("departure")
                }
            } finally { runBlocking { app.localSchedules.schedules.delete(alarm.id) } }
        } finally {
            db.close()
            app.deleteDatabase(name)
            runBlocking { app.preferences.save(prefs) }
        }
    }
}
