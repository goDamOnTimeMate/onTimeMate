package com.godam.tm

import com.godam.tm.demo.*
import com.godam.tm.demo.MemorySchedules
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RoleBTest {
    @Test fun liveOfflineBoundaryAndRecovery() = runBlocking {
        val clock = DemoData.clock
        val source = FakeTravel()
        val cache = MemoryCache()
        val service = TravelTimeService(source,cache,clock)
        val route = DemoData.route.resolve(clock.instant())!!
        val estimate = (service.lookup(route,true) as TravelLookup.Ready).estimate
        val plan = DemoData.schedule.departure!!.copy(estimate = estimate)
        assertEquals("08:40",departureAt(DemoData.day,570,clock.zone,plan).atZone(clock.zone).toLocalTime().toString())
        source.connected.value = false
        for (age in listOf(600L,601L)) {
            cache.remember(route,estimate.copy(fetchedAt = clock.instant().minusSeconds(age)))
            val result = service.lookup(route,false) as TravelLookup.Unavailable
            assertEquals(age == 600L, result.recent != null)
        }
        source.connected.value = true
        val schedules = MemorySchedules()
        source.durationSeconds = 2400
        val refreshed = RefreshNextDeparture(schedules,service,clock).refresh(schedules.load(),true)
        assertEquals(2400L,(refreshed as DepartureRefreshResult.Updated).schedule.departure!!.estimate.seconds)
    }
}

