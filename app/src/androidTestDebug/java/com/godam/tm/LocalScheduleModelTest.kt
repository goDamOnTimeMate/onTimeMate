package com.godam.tm

import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import com.godam.tm.demo.DemoData
import com.godam.tm.demo.DemoGraph
import com.godam.tm.demo.DemoScenario
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.ScheduleDraft
import com.godam.tm.domain.ScheduleStore
import com.godam.tm.ui.LocalScheduleModel
import org.junit.Assert.*
import org.junit.Test

class LocalScheduleModelTest {
    @Test fun restoredDraftRetriesThroughTheInjectedStoreWithTheSameIdAndPlan() {
        val graph = DemoGraph(scenario = DemoScenario.EMPTY)
        val attempts = mutableListOf<String>()
        val store = object : ScheduleStore by graph.app.schedules {
            override suspend fun save(schedule: Schedule, isNew: Boolean): List<Schedule> {
                attempts.add(schedule.id)
                return graph.app.schedules.save(schedule, isNew)
            }
        }
        val main = InstrumentationRegistry.getInstrumentation()
        val day = DemoData.day
        val draft = ScheduleDraft.from(DemoData.schedule)
        val state = SavedStateHandle()
        lateinit var model: LocalScheduleModel
        main.runOnMainSync {
            model = LocalScheduleModel(store, graph.app.scheduleRows, graph.app.alerts, state, day) { _, _, _ ->
                error("Unexpected occurrence time edit")
            }
            graph.rows.failNextSave = true
            model.beginEdit()
            model.editor.update(draft)
            model.save()
        }
        main.waitForIdleSync()
        assertNotNull(model.error)
        assertTrue(model.rows.value.isEmpty())
        assertEquals(draft, model.editor.draft)

        // Recreate the model from the written keys, without retaining the first editor.
        val restored = SavedStateHandle(state.keys().associateWith { state.get<Any?>(it) })
        main.runOnMainSync {
            model = LocalScheduleModel(store, graph.app.scheduleRows, graph.app.alerts, restored, day) { _, _, _ ->
                error("Unexpected occurrence time edit")
            }
            assertEquals(draft, model.editor.draft)
            model.save()
        }
        main.waitForIdleSync()
        assertEquals(2, attempts.size)
        assertEquals(attempts.first(), attempts.last())
        assertEquals(draft.toSchedule(attempts.first()), model.rows.value.single())
        assertNotNull(graph.delivery.pending[attempts.first()])
        assertNull(model.editor.draft)
    }
}
