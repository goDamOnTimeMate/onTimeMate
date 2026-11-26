package com.godam.tm.demo

import com.godam.tm.domain.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant

class FakeTravel : TravelTimeSource, PlaceSearch, LocationSource, NetworkStatus {
    val connected = MutableStateFlow(true)
    var problem: RouteProblem? = null
    var latencyMillis = 0L
    var locationAllowed = true
    var durationSeconds = 1800L
    override fun online() = connected.value
    override fun changes() = connected
    override fun hasPermission() = locationAllowed
    override suspend fun currentLocation() = if (locationAllowed) GeoPoint(37.57,127.00) else null
    private suspend fun awaitResponse() {
        delay(latencyMillis)
        if (!online()) throw RouteFailure(RouteProblem.UNAVAILABLE)
        problem?.let { throw RouteFailure(it) }
    }
    override suspend fun seconds(route: RouteQuery): Long {
        awaitResponse()
        return durationSeconds
    }
    override suspend fun places(query: String): List<PlaceMatch> {
        awaitResponse()
        return if (query.isBlank()) emptyList() else listOf(PlaceMatch(query, "테스트 주소", GeoPoint(37.58,127.01)))
    }
}
class MemoryCache(initial: Map<RouteQuery, TravelEstimate> = emptyMap()) : EstimateCache {
    private val entries = initial.toMutableMap()
    override suspend fun recent(route: RouteQuery, now: Instant) =
        entries[route]?.takeIf { it.recent(now) }?.copy(fromCache = true)
    override suspend fun remember(route: RouteQuery, estimate: TravelEstimate) { entries[route] = estimate }
}
class MemoryFavorites(initial: List<DepartureFavorite> = emptyList()) : FavoriteStore {
    private val rows = initial.associateByTo(linkedMapOf()) { it.id }
    override suspend fun load() = rows.values.reversed()
    override suspend fun save(favorite: DepartureFavorite): List<DepartureFavorite> {
        check(favorite.id !in rows)
        rows[favorite.id] = favorite
        return load()
    }
    override suspend fun delete(id: String): List<DepartureFavorite> { rows.remove(id); return load() }
}

