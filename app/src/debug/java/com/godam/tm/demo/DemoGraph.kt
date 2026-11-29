package com.godam.tm.demo

import com.godam.tm.AppContainer
import com.godam.tm.domain.*
import java.time.Clock

enum class DemoScenario {
    NORMAL, EMPTY, UNPLANNED, SLOW, SLOW_STORE, READ_ERROR, OFFLINE, RECENT_CACHE, EXPIRED_CACHE,
    NO_RESULT, LOCATION_DENIED, QUOTA, SAVE_ERROR, ALARM_ERROR, PREPARATION_ERROR
}

class DemoGraph(val clock: Clock = DemoClock(), val scenario: DemoScenario = DemoScenario.NORMAL) {
    private suspend fun find(id: String) = rows.load().find { it.id == id }
    val preparations = MemoryPreparations(::find)
    val tasks = MemoryTasks { find(it) != null }
    private val initialRows = when (scenario) {
        DemoScenario.EMPTY -> emptyList()
        DemoScenario.UNPLANNED -> listOf(DemoData.schedule.copy(id = "s2", title = "계획 없는 일정", departure = null))
        else -> listOf(DemoData.schedule)
    }
    val rows: MemorySchedules = MemorySchedules(initialRows) { id ->
        preparations.removeSchedule(id)
        tasks.unlink(id)
    }
    val source = FakeTravel()
    private val cacheAge = when (scenario) {
        DemoScenario.RECENT_CACHE -> 600L
        DemoScenario.EXPIRED_CACHE -> 601L
        else -> null
    }
    val cache = MemoryCache(cacheAge?.let { age ->
        mapOf(requireNotNull(DemoData.route.resolve(clock.instant())) to TravelEstimate(1800, clock.instant().minusSeconds(age)))
    }.orEmpty())
    val delivery = RecordingDelivery()
    private val templates = if (scenario == DemoScenario.EMPTY) emptyList() else
        listOf(requireNotNull(FavoriteTemplates.from(DemoData.schedule, true)).copy(id = "f1"))
    val app = AppContainer(rows, preparations, tasks, MemoryDraft(), MemoryPreferences(), MemoryFavorites(templates),
        source, source, source, source, cache, MemoryAlarms(), delivery, clock)
    init {
        when (scenario) {
            DemoScenario.EMPTY -> { preparations.removeSchedule("s1"); tasks.clear() }
            DemoScenario.UNPLANNED -> { preparations.removeSchedule("s1"); tasks.unlink("s1") }
            DemoScenario.SLOW -> source.latencyMillis = 3500
            DemoScenario.SLOW_STORE -> {
                rows.beforeNextRead = { kotlinx.coroutines.delay(1500) }
                rows.beforeSave = { kotlinx.coroutines.delay(1500) }
            }
            DemoScenario.READ_ERROR -> rows.failNextRead = true
            DemoScenario.OFFLINE, DemoScenario.RECENT_CACHE, DemoScenario.EXPIRED_CACHE -> source.connected.value = false
            DemoScenario.NO_RESULT -> source.problem = RouteProblem.NO_RESULT
            DemoScenario.LOCATION_DENIED -> source.locationAllowed = false
            DemoScenario.QUOTA -> source.problem = RouteProblem.QUOTA
            DemoScenario.SAVE_ERROR -> rows.failNextSave = true
            DemoScenario.ALARM_ERROR -> delivery.failNextReservation = true
            DemoScenario.PREPARATION_ERROR -> preparations.failRead = true
            DemoScenario.NORMAL -> Unit
        }
    }
}

