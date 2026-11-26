package com.godam.tm.domain

import java.time.Clock

sealed interface DepartureRefreshResult {
    data object Unchanged : DepartureRefreshResult
    data object NeedsPlaces : DepartureRefreshResult
    data class Updated(val original: Schedule, val schedule: Schedule) : DepartureRefreshResult
}

class RefreshNextDeparture(
    private val schedules: ScheduleStore,
    private val travel: TravelTimeService,
    private val clock: Clock,
) {
    fun target(rows: List<Schedule>, reconnected: Boolean): Schedule? =
        nextPlannedSchedule(rows, clock.instant(), clock.zone)?.first
            ?.takeIf { reconnected || it.departure?.refreshOnConnect == true }

    suspend fun refresh(rows: List<Schedule>, reconnected: Boolean): DepartureRefreshResult {
        val original = target(rows, reconnected) ?: return DepartureRefreshResult.Unchanged
        return refresh(original)
    }

    suspend fun refresh(original: Schedule): DepartureRefreshResult {
        val now = clock.instant()
        val plan = requireNotNull(original.departure)
        val query = plan.route.resolve(now) ?: return DepartureRefreshResult.NeedsPlaces
        val updated = schedules.refresh(original, travel.fresh(query))
            ?: return DepartureRefreshResult.Unchanged
        return DepartureRefreshResult.Updated(original, updated)
    }
}
