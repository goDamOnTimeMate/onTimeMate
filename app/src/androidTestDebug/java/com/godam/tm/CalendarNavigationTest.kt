package com.godam.tm

import android.view.View
import android.widget.DatePicker
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.withId
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class CalendarNavigationTest {
    @get:Rule val ui = createAndroidComposeRule<LocalScheduleActivity>()

    @Test fun directDateSelectionCommitsOnlyOnConfirmAndSurvivesEditorReturn() {
        val today = LocalDate.now()
        val month = ui.onNodeWithText("${today.year}년 ${today.monthValue}월")
        ui.waitUntil(8000) { ui.onAllNodesWithText("일정 등록").fetchSemanticsNodes().isNotEmpty() }
        fun pickLeapDay() {
            month.performClick()
            onView(isAssignableFrom(DatePicker::class.java)).perform(object : ViewAction {
                override fun getConstraints() = isAssignableFrom(DatePicker::class.java)
                override fun getDescription() = "2028년 2월 29일 선택"
                override fun perform(controller: UiController, view: View) {
                    (view as DatePicker).updateDate(2028, 1, 29)
                }
            })
        }
        pickLeapDay()
        onView(withId(android.R.id.button2)).perform(click())
        month.assertExists()
        pickLeapDay()
        onView(withId(android.R.id.button1)).perform(click())
        ui.onNodeWithText("2월 29일 일정").assertExists()
        ui.onNodeWithText("일정 등록").performClick()
        ui.onNodeWithText("선택한 날짜에 일정 등록 · 2028-02-29").assertExists()
        ui.onNodeWithText("전체 편집").performClick()
        ui.onNodeWithText("날짜  2028-02-29").assertExists()
        ui.onNodeWithText("취소").performScrollTo().performClick()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("2월 29일 일정").assertExists()
    }

    @Test fun quickEntryCanKeepOrDiscardTypedTitleAndClosesImmediatelyWhenEmpty() {
        ui.waitUntil(8000) { ui.onAllNodesWithText("＋").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("＋").performClick()
        ui.onNodeWithText("취소").performClick()
        ui.onNodeWithText("변경 내용을 버릴까요?").assertDoesNotExist()
        ui.onNodeWithText("＋").performClick()
        ui.onNodeWithText("일정 이름").performTextInput("미저장 초안")
        ui.onNodeWithText("취소").performScrollTo().performClick()
        ui.onNodeWithText("계속 작성").performClick()
        ui.onNodeWithText("미저장 초안").assertExists()
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        androidx.test.espresso.Espresso.pressBack()
        ui.onNodeWithText("버리기").performClick()
        ui.onNodeWithText("＋").performClick()
        ui.onNodeWithText("미저장 초안").assertDoesNotExist()
    }
}
