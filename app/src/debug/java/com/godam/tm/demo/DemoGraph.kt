package com.godam.tm.demo

import com.godam.tm.AppContainer
import com.godam.tm.domain.*
import java.time.Clock

enum class DemoScenario { NORMAL, EMPTY, SLOW, OFFLINE, QUOTA, SAVE_ERROR, ALARM_ERROR, PREPARATION_ERROR }

class DemoGraph(val clock: Clock = DemoData.clock, val scenario: DemoScenario = DemoScenario.NORMAL) {
    private suspend fun find(id: String) = rows.load().find { it.id == id }
    val preparations = MemoryPreparations(::find)
    val tasks = MemoryTasks { find(it) != null }
    val rows: MemorySchedules = MemorySchedules(if (scenario == DemoScenario.EMPTY) emptyList() else listOf(DemoData.schedule)) { id ->
        preparations.removeSchedule(id)
        tasks.unlink(id)
    }
    val source = FakeTravel()
    val cache = MemoryCache()
    val delivery = RecordingDelivery()
    private val templates = if (scenario == DemoScenario.EMPTY) emptyList() else
        listOf(requireNotNull(FavoriteTemplates.from(DemoData.schedule, true)).copy(id = "f1"))
    val app = AppContainer(rows, preparations, tasks, MemoryDraft(), MemoryPreferences(), MemoryFavorites(templates),
        source, source, source, source, cache, MemoryAlarms(), delivery, clock)
    init {
        when (scenario) {
            DemoScenario.EMPTY -> { preparations.removeSchedule("s1"); tasks.clear() }
            DemoScenario.SLOW -> source.latencyMillis = 3500
            DemoScenario.OFFLINE -> source.connected.value = false
            DemoScenario.QUOTA -> source.problem = RouteProblem.QUOTA
            DemoScenario.SAVE_ERROR -> rows.failNextSave = true
            DemoScenario.ALARM_ERROR -> delivery.failNextReservation = true
            DemoScenario.PREPARATION_ERROR -> preparations.failRead = true
            DemoScenario.NORMAL -> Unit
        }
    }
}

