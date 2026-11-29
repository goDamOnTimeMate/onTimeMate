package com.godam.tm

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class SkeletonSmokeTest {
    @get:Rule val ui = createAndroidComposeRule<DemoActivity>()
    private fun tap(label: String) = ui.onNodeWithText(label).performClick()
    @Test fun notificationActionsUseTheSelectedOccurrence() {
        tap("마이")
        tap("모의 알림 열기 · 2026-11-27")
        tap("5분 재알림")
        ui.onNodeWithText("재알림 예약 · 08:05").assertExists()
        tap("출발 완료")
        ui.onNodeWithText("이 회차 출발 완료").assertExists()
    }
    @Test fun checklistFilterSurvivesATabRoundTrip() {
        tap("할 일")
        tap("할 일 목록")
        tap("할 일 · 독서")
        tap("완료만")
        ui.onNodeWithText("완료 · 독서").assertExists()
        ui.onNodeWithText("할 일 · 강의 자료 확인").assertDoesNotExist()
        tap("홈"); tap("할 일")
        ui.onNodeWithText("완료 · 독서").assertExists()
        ui.onNodeWithText("할 일 · 강의 자료 확인").assertDoesNotExist()
    }
    @Test fun cancellingPresetAndCalculationRetainsTheScheduleForm() {
        tap("등록"); tap("전체 편집")
        ui.onNodeWithText("일정 이름").performTextInput("팀 회의")
        tap("자주 쓰는 항목"); tap("취소")
        ui.onNodeWithText("팀 회의").assertExists()
        tap("출발 시각 계산")
        ui.onNodeWithText("직접 입력 (분)").performTextInput("45")
        tap("마이"); tap("취소")
        ui.onNodeWithText("45").assertExists()
        tap("직접 입력 적용")
        ui.onNodeWithText("팀 회의").assertExists()
    }
    @Test fun regionFailureKeepsDepartureAndCanRecover() {
        tap("마이")
        tap("준비물 조회 실패 재현")
        tap("홈")
        ui.onNodeWithText("권장 출발 08:40").assertExists()
        tap("준비물 다시 읽기")
        ui.onNodeWithText("준비도 50%").assertExists()
    }
    @Test fun sharedOccurrenceAcrossTabsAndMockNotification() {
        ui.onNodeWithText("권장 출발 08:40").assertExists()
        tap("미확인 · 충전기")
        ui.onNodeWithText("준비도 100%").assertExists()
        tap("마이")
        tap("권한 설정")
        tap("확인")
        ui.onNodeWithText("모의 알림 거절").assertExists()
        tap("권한 설정")
        tap("확인")
        tap("모의 알림 열기 · 2026-11-27")
        ui.onNodeWithText("준비도 100%").assertExists()
        tap("할 일")
        tap("할 일 · 독서")
        ui.onNodeWithText("완료 · 독서").assertExists()
    }
    @Test fun presetCalculationAndDraftProtection() {
        tap("등록"); tap("전체 편집")
        tap("자주 쓰는 항목"); tap("확인")
        tap("출발 시각 계산"); tap("이동시간 조회"); tap("30분 적용")
        tap("홈"); tap("취소")
        ui.onNodeWithText("일정 편집").assertExists()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("일정 편집").assertExists()
        tap("일정 저장")
        ui.onAllNodesWithText("09:30  모바일 강의").assertCountEquals(2)
    }
}

