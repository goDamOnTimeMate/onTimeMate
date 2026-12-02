package com.godam.tm

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.app.AppModel
import com.godam.tm.app.SuggestionScreen
import com.godam.tm.data.LocalScheduleServices
import com.godam.tm.data.ScheduleDatabase
import com.godam.tm.domain.PlaceMatch
import com.godam.tm.domain.PlaceSearch
import com.godam.tm.domain.SavedSuggestion
import com.godam.tm.domain.SuggestionSender
import com.godam.tm.ui.TmTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.util.UUID

class SuggestionSubmissionTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<TmApplication>()

    @Test fun offlineAndLostAcknowledgementKeepTheSameStoredRequestUntilSuccess() {
        val name = "suggestion-${UUID.randomUUID()}.db"
        val attempts = mutableListOf<Pair<String, String>>()
        val sender = SuggestionSender { id, content ->
            attempts.add(id to content)
            if (attempts.size == 1) throw IOException("lost acknowledgement")
        }
        try {
            ScheduleDatabase(app, name).use { database ->
                val services = LocalScheduleServices(database, app.clock)
                ActivityScenario.launch(MainActivity::class.java).use { activity ->
                    lateinit var model: AppModel
                    activity.onActivity {
                        val places = object : PlaceSearch {
                            override suspend fun places(query: String) = emptyList<PlaceMatch>()
                        }
                        model = AppModel(services, app.preferences, places, app.clock,
                            app.travel, app.network, app.departureRefresh, sender)
                        it.setContent { TmTheme { SuggestionScreen(model, {}, {}) } }
                    }
                    ui.waitUntil(8_000) { model.suggestionLoaded }
                    val content = "준비물 목록을 더 쉽게 확인하고 싶어요."
                    ui.runOnIdle { model.submitSuggestion(content, online = false) }
                    ui.waitUntil(8_000) { !model.suggestionBusy && model.suggestionDraft.requestId != null }
                    ui.onNodeWithText("제출 보류", substring = true).assertExists()
                    val saved = runBlocking { services.drafts.state() }
                    val id = checkNotNull(saved.requestId)
                    assertEquals(content, saved.content)
                    assertTrue(attempts.isEmpty())

                    ui.runOnIdle { model.submitSuggestion(content, online = true) }
                    ui.waitUntil(8_000) { !model.suggestionBusy && model.suggestionMessage != null }
                    ui.onNodeWithText("접수 결과를 확인할 수 없어요.").assertExists()
                    assertEquals(saved, runBlocking { services.drafts.state() })

                    ui.runOnIdle { model.submitSuggestion(content, online = true) }
                    ui.waitUntil(8_000) { !model.suggestionBusy && model.suggestionDraft.requestId == null }
                    ui.onNodeWithText("건의사항을 접수했어요.").assertExists()
                    assertEquals(listOf(id to content, id to content), attempts)
                    assertEquals(SavedSuggestion(), runBlocking { services.drafts.state() })
                }
            }
        } finally {
            app.deleteDatabase(name)
        }
    }

    @Test fun migrationRetainsTheV6DraftAndAcknowledgesOnlyTheMatchingRequest() {
        val name = "suggestion-migration-${UUID.randomUUID()}.db"
        val content = "기존에 저장한 건의 초안"
        try {
            app.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { old ->
                old.execSQL("CREATE TABLE suggestion_draft (id INTEGER PRIMARY KEY CHECK(id = 1), content TEXT NOT NULL CHECK(length(content) <= 2000))")
                old.execSQL("INSERT INTO suggestion_draft (id, content) VALUES (1, ?)", arrayOf(content))
                old.execSQL("""CREATE TABLE schedules (
                    id TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL, date INTEGER NOT NULL,
                    start_minute INTEGER NOT NULL, end_minute INTEGER NOT NULL, location TEXT NOT NULL DEFAULT '',
                    repeat_mask INTEGER NOT NULL DEFAULT 0, departure TEXT, alert_enabled INTEGER NOT NULL DEFAULT 1
                )""")
                old.version = 6
                old.execSQL("CREATE TABLE tasks (id TEXT PRIMARY KEY, day INTEGER, name TEXT, schedule_id TEXT, completed INTEGER)")
            }
            val queued = ScheduleDatabase(app, name).use { database ->
                assertEquals(11, database.readableDatabase.version)
                assertEquals(SavedSuggestion(content), database.suggestionState())
                database.queueSuggestion(content)
            }
            ScheduleDatabase(app, name).use { database ->
                assertEquals(queued, database.queueSuggestion(content))
                database.saveSuggestionDraft("새로 쓴 초안")
                database.acknowledgeSuggestion(checkNotNull(queued.requestId))
                assertEquals(SavedSuggestion("새로 쓴 초안"), database.suggestionState())
            }
        } finally {
            app.deleteDatabase(name)
        }
    }
}
