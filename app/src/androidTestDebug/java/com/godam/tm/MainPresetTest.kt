package com.godam.tm

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

/** 기본 화면의 수정·등록에서 자주 쓰는 항목을 저장하고 적용한다. */
class MainPresetTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<TmApplication>()
    private val nameField = hasSetTextAction() and hasText("일정 이름")

    @Test fun savesFromEditAppliesToRegistrationAndDeletes() {
        val token = UUID.randomUUID().toString().take(8)
        val day = LocalDate.now(app.clock).plusDays(1)
        val source = Schedule(title = "전공 $token", date = day, startMinute = 540, endMinute = 630, location = "강의동 $token",
            departure = DeparturePlan(RouteInput(RoutePlace("집"), RoutePlace("강의동 $token"), TravelMode.WALK), 35, TravelEstimate(1200)),
            alertEnabled = false)
        val services = app.localSchedules
        val previous = app.preferences.now()
        try {
            runBlocking {
                app.preferences.save(previous.introDone())
                services.schedules.save(source, true)
            }
            val open = Intent(app, MainActivity::class.java).putExtra("scheduleId", source.id).putExtra("day", day.toString())
            ActivityScenario.launch<MainActivity>(open).use { activity ->
                seen(source.title)
                ui.onNodeWithContentDescription("수정").performClick()
                tap("현재 입력 저장")
                tap("이름·시간·반복까지")
                ui.onNodeWithText("항목 저장").performClick()
                gone("항목 저장")
                val preset = runBlocking { services.favorites.load().single { it.name == source.title } }
                assertEquals(FavoriteSchedule(source.title, 540, 630, 0), preset.schedule)
                // 같은 항목은 다시 저장되지 않는다.
                tap("현재 입력 저장")
                tap("이름·시간·반복까지")
                ui.onNodeWithText("항목 저장").performClick()
                seen("이미 저장된 항목이에요.")
                ui.onNodeWithText("취소").performClick()
                gone("항목 저장")

                ui.onNodeWithContentDescription("일정 추가").performClick()
                seen("등록하기")
                tap("자주 쓰는 항목")
                tap(source.title, inDialog = true)
                gone("닫기")
                activity.recreate()
                seen("강의동 $token")
                ui.onNode(nameField).assertTextContains(source.title)
                ui.onNode(hasSetTextAction() and hasText("준비 시간(분)")).assertTextContains("35")
                ui.onNodeWithText("등록하기").performScrollTo().performClick()
                ui.waitUntil(8_000) { services.scheduleRows.value.count { it.title == source.title } == 2 }
                val created = services.scheduleRows.value.single { it.title == source.title && it.id != source.id }
                assertEquals(540 to 630, created.startMinute to created.endMinute)
                assertNull(created.departure)
                assertEquals(source, services.scheduleRows.value.single { it.id == source.id })

                gone("등록하기")
                ui.onNodeWithContentDescription("일정 추가").performClick()
                tap("자주 쓰는 항목")
                val delete = "${source.title} 삭제"
                ui.waitUntil(8_000) { ui.onAllNodesWithContentDescription(delete).fetchSemanticsNodes().isNotEmpty() }
                ui.onNodeWithContentDescription(delete).performScrollTo().performClick()
                ui.onNodeWithText("삭제").performClick()
                ui.waitUntil(8_000) { runBlocking { services.favorites.load().none { it.id == preset.id } } }
                assertTrue(services.scheduleRows.value.any { it.id == source.id })
            }
        } finally {
            runBlocking {
                services.favorites.load().filter { it.name == source.title }.forEach { services.favorites.delete(it.id) }
                services.schedules.load().filter { it.title == source.title }.forEach { services.schedules.delete(it.id) }
                app.preferences.save(previous)
            }
        }
    }

    private fun tap(text: String, inDialog: Boolean = false) {
        val target = (hasText(text) and hasClickAction()).let { if (inDialog) it and hasAnyAncestor(isDialog()) else it }
        ui.waitUntil(8_000) { ui.onAllNodes(target and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(target).performScrollTo().performClick()
    }

    private fun seen(text: String) = ui.waitUntil(8_000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun gone(text: String) = ui.waitUntil(8_000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }
}
