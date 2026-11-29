package com.godam.tm.domain

import java.time.Instant

interface ScheduleStore {
    suspend fun load(): List<Schedule>
    suspend fun save(schedule: Schedule, isNew: Boolean): List<Schedule>
    suspend fun delete(id: String): List<Schedule>

    /** Atomically refresh only an unchanged row; return null after concurrent edit/deletion. */
    suspend fun refresh(original: Schedule, estimate: TravelEstimate): Schedule?
}

interface FavoriteStore {
    suspend fun load(): List<DepartureFavorite>
    suspend fun save(favorite: DepartureFavorite): List<DepartureFavorite>
    suspend fun delete(id: String): List<DepartureFavorite>
}

interface EstimateCache {
    /** Only the same coordinates and travel mode, at most 10 minutes old, may be offered. */
    suspend fun recent(route: RouteQuery, now: Instant): TravelEstimate?
    suspend fun remember(route: RouteQuery, estimate: TravelEstimate)
}
