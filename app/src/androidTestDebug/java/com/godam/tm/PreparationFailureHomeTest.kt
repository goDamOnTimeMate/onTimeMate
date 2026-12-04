package com.godam.tm

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.app.AppModel
import com.godam.tm.app.HomeScreen
import com.godam.tm.app.Navigator
import com.godam.tm.data.DatabaseAccess
import com.godam.tm.data.LocalScheduleServices
import com.godam.tm.data.ScheduleDatabase
import com.godam.tm.data.SharedPreferenceStore
import com.godam.tm.data.SqlitePreparations
import com.godam.tm.domain.*
import com.godam.tm.ui.TmTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean

class PreparationFailureHomeTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun departureRemainsVisibleWhenPreparationsFailAndRetryRecovers() {
        val context = ApplicationProvider.getApplicationContext<TmApplication>()
        val name = "preparation-failure-home.db"
        context.deleteDatabase(name)
        val database = ScheduleDatabase(context, name)
        val clock = Clock.fixed(Instant.parse("2026-11-30T00:00:00Z"), ZoneId.of("Asia/Seoul"))
        val realPreparations = SqlitePreparations(DatabaseAccess(database))
        val failRead = AtomicBoolean(true)
        val failingPreparations = object : PreparationStore by realPreparations {
            override suspend fun load(): PreparationData {
                if (failRead.get()) throw IOException("test preparation read failure")
                return realPreparations.load()
            }
        }
        val services = LocalScheduleServices(database, clock, preparationStore = failingPreparations)
        val day = LocalDate.of(2026, 11, 30)
        val plan = DeparturePlan(
            RouteInput(RoutePlace("출발지"), RoutePlace("도착지"), TravelMode.WALK),
            20, TravelEstimate(1800),
        )
        runBlocking { services.schedules.save(Schedule("failure-test", "조회 실패 테스트", day, 570, 660,
            departure = plan, alertEnabled = false), true) }
        val model = AppModel(services, SharedPreferenceStore(context, "preparation-failure-home"),
            object : PlaceSearch { override suspend fun places(query: String) = emptyList<PlaceMatch>() }, clock,
            context.travel, context.network, context.departureRefresh)
        ui.runOnUiThread {
            ui.activity.setContent {
                TmTheme {
                    HomeScreen(model, Navigator({}, {}, {}, {}, {}))
                }
            }
        }
        ui.waitUntil(5000) { model.loaded && model.preparationError && model.rows.value.isNotEmpty() }
        ui.onNodeWithText("준비 시작 시각").assertExists()
        ui.onNodeWithText("08:40").assertExists()
        ui.onNodeWithText("권장 출발 시각 09:00", substring = true).assertExists()
        ui.onNodeWithText("준비물 상태 확인 필요", substring = true).assertExists()
        ui.onNodeWithText("준비물 체크", useUnmergedTree = true).performClick()
        failRead.set(false)
        ui.onNodeWithText("준비물 다시 읽기", useUnmergedTree = true).performClick()
        ui.waitUntil(5000) { !model.preparationError }
        ui.onNodeWithText("준비 시작 시각").assertExists()
        ui.onNodeWithText("08:40").assertExists()
        ui.onNodeWithText("권장 출발 시각 09:00", substring = true).assertExists()
        ui.onNodeWithText("준비물 체크").assertExists()
        database.close()
        context.deleteDatabase(name)
    }
}
