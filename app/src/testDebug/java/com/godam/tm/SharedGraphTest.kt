package com.godam.tm

import com.godam.tm.demo.DemoData
import com.godam.tm.demo.DemoGraph
import com.godam.tm.demo.DemoScenario
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SharedGraphTest {
    @Test fun cacheAndUnplannedFixturesRespectIdentityAndFreshness() = runBlocking {
        for (scenario in listOf(DemoScenario.RECENT_CACHE, DemoScenario.EXPIRED_CACHE)) {
            val graph = DemoGraph(scenario = scenario)
            val now = graph.clock.instant()
            val route = requireNotNull(DemoData.route.resolve(now))
            val result = graph.app.travel.lookup(route, false) as TravelLookup.Unavailable
            assertEquals(scenario == DemoScenario.RECENT_CACHE, result.recent != null)
            assertNull(graph.cache.recent(route.copy(mode = TravelMode.WALK),now))
            assertNull(graph.cache.recent(RouteQuery(route.destination, route.origin, route.mode),now))
        }
        val unplanned = DemoGraph(scenario = DemoScenario.UNPLANNED).app
        assertNull(unplanned.schedules.load().single().departure)
        assertEquals(0,unplanned.preparations.load().summary("s2",DemoData.day).total)
    }
    @Test fun receiverOnlyShowsCurrentTokenAtTriggerTime() = runBlocking {
        val clock = com.godam.tm.demo.DemoClock()
        val graph = DemoGraph(clock)
        graph.app.alerts.restore()
        val old = graph.delivery.pending.getValue("s1")
        graph.app.schedules.save(DemoData.schedule.copy(startMinute = 580),false)
        val latest = graph.delivery.pending.getValue("s1")
        clock.advance(java.time.Duration.between(clock.instant(), latest.trigger))
        graph.app.alerts.deliver("s1",old.token)
        graph.app.alerts.deliver("s1",latest.token)
        graph.app.alerts.deliver("s1",latest.token)
        assertEquals(listOf(latest.token),graph.delivery.calls.filter { it.operation == "show" }.map { it.token })
    }
    @Test fun failuresAreIsolatedAndRetryable() = runBlocking {
        val saving = DemoGraph(scenario = DemoScenario.SAVE_ERROR).app
        val change = DemoData.schedule.copy(title = "변경")
        assertTrue(runCatching { saving.schedules.save(change,false) }.isFailure)
        assertEquals(DemoData.schedule, saving.schedules.load().single())
        assertEquals(change, saving.schedules.save(change,false).single())
        val alarm = DemoGraph(scenario = DemoScenario.ALARM_ERROR)
        alarm.app.alerts.restore()
        assertNotNull(alarm.app.alerts.state.value.error)
        alarm.app.alerts.restore()
        assertEquals(1, alarm.delivery.pending.size)
        val empty = DemoGraph(scenario = DemoScenario.EMPTY).app
        assertTrue(empty.schedules.load().isEmpty())
        assertTrue(empty.tasks.load().isEmpty())
        assertTrue(empty.preparations.load().items.isEmpty())
    }
    @Test fun deletingDuringRefreshCleansAllDependents() = runBlocking {
        val graph = DemoGraph()
        val app = graph.app
        app.alerts.restore()
        val row = app.schedules.load().single()
        assertTrue(graph.delivery.pending.containsKey(row.id))
        app.schedules.delete(row.id)
        assertNull(app.schedules.refresh(row, TravelEstimate(600)))
        assertTrue(app.preparations.load().items.isEmpty())
        assertTrue(app.preparations.load().checked.isEmpty())
        assertTrue(app.tasks.load().all { it.scheduleId == null })
        assertTrue(graph.delivery.pending.isEmpty())
    }
    @Test fun freshGraphsAreIndependent() = runBlocking {
        val first = DemoGraph()
        val second = DemoGraph()
        first.app.preparations.setChecked("p2", DemoData.day, true)
        assertEquals(50, second.app.preparations.load().summary("s1", DemoData.day).percent)
    }
}

