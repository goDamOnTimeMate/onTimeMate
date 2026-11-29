package com.godam.tm.domain

import kotlinx.coroutines.flow.Flow
import java.io.IOException

data class PlaceMatch(val name: String, val address: String, val point: GeoPoint)

interface PlaceSearch {
    suspend fun places(query: String): List<PlaceMatch>
}

interface TravelTimeSource {
    /** A positive duration in seconds. Failures and coroutine cancellation must propagate. */
    suspend fun seconds(route: RouteQuery): Long
}

interface NetworkStatus {
    fun online(): Boolean
    fun changes(): Flow<Boolean>
}

interface LocationSource {
    fun hasPermission(): Boolean
    suspend fun currentLocation(): GeoPoint?
}

enum class RouteProblem { MAP_ACCESS, TRANSIT_ACCESS, NO_RESULT, QUOTA, RATE_LIMITED, NOT_CONFIGURED, UNAVAILABLE }
class RouteFailure(val problem: RouteProblem) : IOException(problem.name)
