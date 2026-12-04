package com.godam.tm

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class ScheduleDepartureTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Test fun cancelLeavesDraftAloneAndAppliedPlanSurvivesReopen() {
        val title = "Departure-${UUID.randomUUID().toString().take(8)}"
        fun launch() = ActivityScenario.launch<LocalScheduleActivity>(Intent(context, LocalScheduleActivity::class.java))
        fun see(text: String) = ui.waitUntil(10000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        fun tap(text: String) = ui.onNodeWithText(text).performScrollTo().performClick()
        fun type(label: String, value: String) = ui.onNodeWithText(label).performScrollTo().performTextReplacement(value)
        launch().use {
            see("일정 등록"); ui.onNodeWithText("＋").performClick(); tap("전체 편집")
            type("일정 이름", title)
            tap("출발 시각 계산")
            type("출발지", "집")
            ui.onNode(hasText("취소") and hasAnyAncestor(isDialog())).performClick()
            tap("출발 시각 계산")
            ui.onNodeWithText("집").assertDoesNotExist()
            type("출발지", "집"); type("목적지", "학교")
            type("이동 시간 (분)", "30"); type("준비 시간 (분)", "15")
            ui.onNodeWithText("적용").performClick()
            see("준비 시작 08:15")
            see("권장 출발 08:30")
            it.recreate()
            see("준비 시작 08:15")
            see("권장 출발 08:30")
            tap("일정 저장"); see("09:00  $title")
        }
        launch().use {
            see("09:00  $title"); tap("09:00  $title")
            see("준비 시작 08:15")
            see("권장 출발 08:30")
            tap("일정 삭제"); ui.onNodeWithText("삭제").performClick()
        }
    }
}
