package com.godam.tm

import com.godam.tm.domain.*
import com.godam.tm.data.SharedScheduleStore
import java.time.Clock

class AppContainer(
    rawSchedules: ScheduleStore,
    val preparations: PreparationStore,
    val tasks: TaskStore,
    val drafts: SuggestionDraftStore,
    val preferences: PreferencesStore,
    val favorites: FavoriteStore,
    val places: PlaceSearch,
    val location: LocationSource,
    val network: NetworkStatus,
    source: TravelTimeSource,
    cache: EstimateCache,
    records: AlarmStore,
    delivery: AlarmDelivery,
    val clock: Clock
) {
    private val sharedSchedules = SharedScheduleStore(rawSchedules)
    val scheduleRows = sharedSchedules.rows
    val alerts = DepartureAlarms(sharedSchedules, records, delivery, clock, preparations)
    val schedules: ScheduleStore = alerts
    val travel = TravelTimeService(source, cache, clock)
    val refresh = RefreshNextDeparture(schedules, travel, clock)
}

