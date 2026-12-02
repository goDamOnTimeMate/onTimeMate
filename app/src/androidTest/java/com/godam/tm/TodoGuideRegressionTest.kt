package com.godam.tm

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click as clickView
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withText
import com.godam.tm.app.HOME_ADD_GUIDE_ID
import com.godam.tm.app.TODO_CHECK_GUIDE_ID
import com.godam.tm.app.TODO_GUIDE_ID
import com.godam.tm.domain.MascotKind
import com.godam.tm.domain.TaskItem
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class TodoGuideRegressionTest {
    @get:Rule val ui = createEmptyComposeRule()

    @Test fun tappingTheGuidedInputFocusesItAndSavingGuidesTheNewTask() {
        val app = ApplicationProvider.getApplicationContext<TmApplication>()
        val prefs = app.preferences.now()
        val store = app.localSchedules.tasks
        val today = LocalDate.now(app.clock)
        val existing = TaskItem(day = today, name = "기존 할 일")
        val name = "입력 안내 ${UUID.randomUUID().toString().take(8)}"
        val guideIds = setOf(TODO_GUIDE_ID, TODO_CHECK_GUIDE_ID)
        try {
            runBlocking {
                store.save(existing, true)
                app.preferences.save(prefs.copy(
                    permissionsShown = true,
                    mascot = prefs.mascot ?: MascotKind.CIRCLE,
                    seenFeatureGuides = (prefs.seenFeatureGuides - guideIds) + HOME_ADD_GUIDE_ID,
                    skippedFeatureGuides = prefs.skippedFeatureGuides - guideIds,
                ))
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNode(hasText("할 일") and hasClickAction()).performClick()
                awaitText("날짜 선택을 눌러보세요.")
                ui.onNodeWithText("날짜 선택", useUnmergedTree = true).performTouchInput { click() }
                onView(withText(android.R.string.ok)).inRoot(isDialog()).perform(clickView())
                awaitText("할 일 추가를 눌러보세요.")
                ui.onNodeWithText("할 일 추가", useUnmergedTree = true).performTouchInput { click() }
                awaitText("무엇을 해야 하나요?")

                val field = ui.onNode(hasSetTextAction() and hasText("할 일 이름"))
                field.performTouchInput { click() }.assertIsFocused().performTextInput(name)
                ui.onNodeWithText("추가").performTouchInput { click() }

                awaitText("체크박스를 눌러보세요.")
                ui.onNode(isToggleable() and hasParent(hasAnyDescendant(hasText(name))), useUnmergedTree = true)
                    .performTouchInput { click() }
                ui.waitUntil(8_000) { runBlocking { store.load().any { it.name == name && it.completed } } }
                assertFalse(runBlocking { store.load().single { it.id == existing.id }.completed })
            }
        } finally {
            runBlocking {
                store.load().filter { it.id == existing.id || it.name == name }.forEach { store.delete(it.id) }
                app.preferences.save(prefs)
            }
        }
    }

    private fun awaitText(text: String) = ui.waitUntil(8_000) {
        ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }
}
