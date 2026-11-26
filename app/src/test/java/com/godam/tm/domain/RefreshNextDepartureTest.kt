package com.godam.tm.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class RefreshNextDepartureTest {
    private val now = Instant.parse("2026-11-15T08:00:00Z")
    private val route = RouteInput(RoutePlace("37.63,127.02"), RoutePlace("37.60,127.03"), TravelMode.TRANSIT)
    private val first = Schedule("first", "다음 강의", LocalDate.of(2026, 11, 15), 540, 600,
        departure = DeparturePlan(route, 10, TravelEstimate(3600), true))
    private val source = StubSource { 889 }
    private fun useCase(store: ScheduleStore) = RefreshNextDeparture(
        store, TravelTimeService(source, MemoryEstimates(), Clock.fixed(now, ZoneOffset.UTC)), Clock.fixed(now, ZoneOffset.UTC),
    )

    @Test fun recoveryOnlyRefreshesTheNearestFuturePlan() = runBlocking {
        val later = first.copy(id = "later", startMinute = 660, endMinute = 720)
        val store = MemorySchedules(listOf(later, first))
        val result = useCase(store).refresh(store.load(), true) as DepartureRefreshResult.Updated
        assertEquals(first, result.original)
        assertEquals(889L, result.schedule.departure!!.estimate.seconds)
        assertFalse(result.schedule.departure!!.refreshOnConnect)
        assertEquals(later, store.load().first { it.id == "later" })
        assertEquals(1, source.calls.size)
    }

    @Test fun aConcurrentEditOrDeleteWinsOverAnInFlightRefresh() = runBlocking {
        for (deleted in listOf(false, true)) {
            val current = if (deleted) emptyList() else listOf(first.copy(title = "사용자가 수정한 일정"))
            val store = MemorySchedules(current)
            assertEquals(DepartureRefreshResult.Unchanged, useCase(store).refresh(listOf(first), true))
            assertEquals(current, store.load())
        }
    }

    @Test fun missingPlacesAndAlreadyCurrentPlansDoNotCallProvider() = runBlocking {
        val missing = first.copy(departure = first.departure!!.copy(route = route.copy(origin = RoutePlace("기숙사"))))
        assertEquals(DepartureRefreshResult.NeedsPlaces, useCase(MemorySchedules(listOf(missing))).refresh(listOf(missing), true))
        val current = first.copy(departure = first.departure!!.copy(refreshOnConnect = false))
        assertEquals(DepartureRefreshResult.Unchanged, useCase(MemorySchedules(listOf(current))).refresh(listOf(current), false))
        assertTrue(source.calls.isEmpty())
    }
}

internal class MemorySchedules(private var rows: List<Schedule>) : ScheduleStore {
    override suspend fun load() = rows
    override suspend fun save(schedule: Schedule, isNew: Boolean): List<Schedule> {
        check(rows.any { it.id == schedule.id } != isNew)
        rows = if (isNew) rows + schedule else rows.map { if (it.id == schedule.id) schedule else it }
        return rows
    }
    override suspend fun delete(id: String): List<Schedule> { rows = rows.filterNot { it.id == id }; return rows }
    override suspend fun refresh(original: Schedule, estimate: TravelEstimate): Schedule? {
        if (rows.find { it.id == original.id } != original || original.departure == null) return null
        val updated = original.copy(departure = original.departure.copy(estimate = estimate, refreshOnConnect = false))
        save(updated, false)
        return updated
    }
}
