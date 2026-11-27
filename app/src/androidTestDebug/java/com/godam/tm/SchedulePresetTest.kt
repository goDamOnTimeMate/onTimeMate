package com.godam.tm

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.demo.DemoData
import com.godam.tm.domain.FavoriteTemplates
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

class SchedulePresetTest {
    @get:Rule val ui = createEmptyComposeRule()

    @Test fun cancelPreservesDraftAndConfirmRestoresRouteWithoutStaleEstimate() {
        val app = ApplicationProvider.getApplicationContext<TmApplication>()
        val store = app.localSchedules.favorites
        val preset = requireNotNull(FavoriteTemplates.from(DemoData.schedule, true))
            .copy(id = UUID.randomUUID().toString(), name = "평일 통학")
        fun see(text: String) = ui.waitUntil(8000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        fun tap(text: String) = ui.onNodeWithText(text).performScrollTo().performClick()
        runBlocking { store.save(preset) }
        try {
            ActivityScenario.launch<LocalScheduleActivity>(Intent(app, LocalScheduleActivity::class.java)).use { activity ->
                see("일정 등록"); ui.onNodeWithText("＋").performClick(); tap("전체 편집")
                ui.onNodeWithText("일정 이름").performTextInput("작성 중")
                tap("자주 쓰는 항목"); see(preset.name)
                ui.onNodeWithText(preset.name).performClick()
                ui.onNodeWithText("닫기").performClick()
                ui.onNodeWithText("작성 중").assertExists()
                tap("자주 쓰는 항목"); see(preset.name)
                ui.onNodeWithText("확인").assertIsNotEnabled()
                ui.onNodeWithText(preset.name).performClick()
                ui.onNodeWithText("확인").performClick()
                activity.recreate()
                see(DemoData.schedule.title)
                ui.onNodeWithText("날짜  ${LocalDate.now(app.clock)}").assertExists()
                tap("출발 시각 계산")
                ui.onNode(hasText("목적지") and hasText(preset.route.destination.text)).assertExists()
                ui.onNodeWithText(preset.preparationMinutes.toString()).assertExists()
                ui.onNodeWithText("적용").assertIsNotEnabled()
            }
        } finally { runBlocking { store.delete(preset.id) } }
    }
}
