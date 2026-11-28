package com.godam.tm.domain

import java.time.Instant

interface ScheduleStore {
    suspend fun load(): List<Schedule>
    suspend fun save(schedule: Schedule, isNew: Boolean): List<Schedule>
    suspend fun delete(id: String): List<Schedule>

    /** 그사이 바뀌지 않은 일정만 갱신한다. 다른 곳에서 고치거나 지웠다면 null. */
    suspend fun refresh(original: Schedule, estimate: TravelEstimate): Schedule?
}

interface FavoriteStore {
    suspend fun load(): List<DepartureFavorite>
    suspend fun save(favorite: DepartureFavorite): List<DepartureFavorite>
    suspend fun delete(id: String): List<DepartureFavorite>
}

interface EstimateCache {
    /** 같은 좌표·같은 이동 수단이고 10분 이내에 받은 값만 다시 쓴다. */
    suspend fun recent(route: RouteQuery, now: Instant): TravelEstimate?
    suspend fun remember(route: RouteQuery, estimate: TravelEstimate)
}
