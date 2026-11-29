package com.godam.tm

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class SkeletonScenarioTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun intent() = Intent(context, MainActivity::class.java)
    private fun start(scenario: String) = ActivityScenario.launch<MainActivity>(intent().putExtra("scenario", scenario))
    private fun tap(text: String) = ui.onNodeWithText(text).performClick()
    private fun seen(text: String) {
        ui.waitUntil(8000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun savedDataAndAlarmFollowOfflineManualThenReconnect() {
        start("RECENT_CACHE").use {
            tap("이동·출발 설정"); tap("이동시간 조회")
            seen("최근값 적용")
            ui.onNodeWithText("직접 입력 (분)").performTextInput("40")
            tap("직접 입력 적용"); seen("권장 출발 08:30")
            tap("이동·출발 설정"); tap("연결 복구"); tap("홈")
            seen("권장 출발 08:40")
            assertFalse(context.getDatabasePath(BuildConfig.DATABASE_NAME).exists())
        }
    }
    @Test fun homeCalendarAndDetailObserveTheSameStoreWithoutReloadingTheShell() {
        start("NORMAL").use { activity ->
            seen("권장 출발 08:40")
            val original = com.godam.tm.demo.DemoData.schedule
            val edited = original.copy(title = "공유된 강의")
            activity.onActivity { current ->
                val model = ViewModelProvider(current)[SkeletonModel::class.java]
                runBlocking { model.app.schedules.save(edited, false) }
            }
            seen(edited.title)
            tap("캘린더"); ui.onNodeWithText("09:30  ${edited.title}").performScrollTo().performClick()
            seen(edited.title)
            activity.onActivity { current ->
                val model = ViewModelProvider(current)[SkeletonModel::class.java]
                model.demo.source.durationSeconds = 600
                runBlocking { model.app.refresh.refresh(model.app.scheduleRows.value, true) }
            }
            tap("홈"); seen("권장 출발 09:00")
            tap("일정 상세"); seen(edited.title)
            activity.onActivity { current ->
                val model = ViewModelProvider(current)[SkeletonModel::class.java]
                val beforeDelete = model.app.scheduleRows.value.single()
                runBlocking {
                    model.app.schedules.delete(edited.id)
                    model.app.refresh.refresh(beforeDelete)
                }
            }
            seen("해당 일정이 없습니다.")
            tap("홈"); seen("오늘 남은 일정이 없습니다.")
            tap("캘린더"); ui.onNodeWithText("09:30  ${edited.title}").assertDoesNotExist()
        }
    }
    @Test fun listErrorCanRetryAndEmptyHomeCanCreate() {
        start("READ_ERROR").use {
            tap("다시 불러오기"); seen("출발까지 40분")
        }
        start("EMPTY").use {
            tap("일정 추가"); tap("전체 편집"); seen("일정 편집")
        }
    }
    @Test fun failedSaveKeepsInputAndRetryAddsExactlyOneRow() {
        start("SAVE_ERROR").use {
            tap("등록"); tap("전체 편집")
            ui.onNodeWithText("일정 이름").performTextInput("retry-item")
            tap("일정 저장"); seen("retry-item")
            seen("데이터를 확인할 수 없습니다. 다시 시도하세요.")
            tap("일정 저장"); seen("09:30  retry-item")
            ui.onAllNodesWithText("09:30  retry-item").assertCountEquals(1)
        }
    }
    @Test fun everyTabUsesTheSelectedCalendarDayForQuickEntry() {
        start("EMPTY").use {
            seen("일정 추가"); tap("캘린더")
            val day = com.godam.tm.demo.DemoData.day.plusDays(1)
            ui.onNodeWithContentDescription("${day}, 일정 0건").performScrollTo().performClick()
            for (tab in listOf("홈", "캘린더", "할 일", "마이")) {
                tap(tab); tap("등록")
                seen("선택한 날짜에 일정 등록 · $day")
                tap("취소")
            }
            tap("마이"); tap("등록")
            ui.onNodeWithText("일정 이름").performTextInput("팀 회의")
            tap("전체 편집")
            seen("날짜  $day")
            ui.onNodeWithText("일정 저장").performScrollTo().performClick()
            seen("09:30  팀 회의")
            ui.onAllNodesWithText("09:30  팀 회의").assertCountEquals(1)
        }
    }
    @Test fun discardClosesFormAndWarmNotificationReturnsToDraft() {
        start("NORMAL").use { activity ->
            tap("등록"); tap("전체 편집")
            ui.onNodeWithText("일정 이름").performTextInput("in-progress")
            activity.onActivity { current ->
                current.startActivity(intent().putExtra("scheduleId","s1").putExtra("day","2026-11-27"))
            }
            seen("5분 재알림")
            activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            seen("in-progress")
            tap("홈"); tap("확인"); seen("출발까지 40분")
            tap("등록"); tap("전체 편집")
            ui.onNodeWithText("in-progress").assertDoesNotExist()
        }
    }
    @Test fun coldNotificationReturnsToHomeAndInvalidOccurrenceIsSafe() {
        ActivityScenario.launch<MainActivity>(intent().putExtra("scheduleId","s1").putExtra("day","2026-11-28")).use { activity ->
            seen("해당 일정이 없습니다.")
            activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            seen("출발까지 40분")
        }
    }
    @Test fun repeatedNotificationOverQuickEntryReturnsToItsSheetOnce() {
        start("NORMAL").use { activity ->
            seen("출발까지 40분"); tap("등록")
            ui.onNodeWithText("일정 이름").performTextInput("작성 중인 시트")
            fun deliver(day: String) = activity.onActivity {
                it.startActivity(intent().putExtra("scheduleId", "s1").putExtra("day", day))
            }
            deliver("2026-11-27")
            seen("5분 재알림"); seen("준비도 50%")
            ui.onNodeWithText("전체 편집").assertDoesNotExist()
            deliver("2026-11-27"); deliver("2026-11-28")
            seen("해당 일정이 없습니다.")
            activity.recreate()
            activity.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            seen("작성 중인 시트"); tap("전체 편집"); seen("작성 중인 시트")
        }
    }
    @Test fun slowSaveLocksNavigationAndCommitsOnce() {
        val read = CompletableDeferred<Unit>()
        val save = CompletableDeferred<Unit>()
        start("NORMAL").use { activity ->
            seen("출발까지 40분")
            activity.onActivity {
                val model = ViewModelProvider(it)[SkeletonModel::class.java]
                model.demo.rows.beforeNextRead = { read.await() }
                model.demo.rows.beforeSave = { save.await() }
                model.reload()
            }
            seen("일정과 알림을 불러오는 중")
            read.complete(Unit)
            seen("출발까지 40분")
            tap("등록"); tap("전체 편집")
            ui.onNodeWithText("일정 이름").performTextInput("once")
            tap("일정 저장")
            ui.onNodeWithText("저장 중").assertIsNotEnabled()
            ui.onNodeWithText("홈").assertIsNotEnabled()
            save.complete(Unit)
            seen("09:30  once")
            ui.onAllNodesWithText("09:30  once").assertCountEquals(1)
        }
    }
    @Test fun alarmFailureIsVisibleAndRetryRestoresTheOccurrence() {
        start("ALARM_ERROR").use {
            tap("마이"); tap("알림 다시 확인")
            tap("모의 알림 열기 · 2026-11-27")
            seen("5분 재알림")
        }
    }
}
