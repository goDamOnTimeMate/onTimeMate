package com.godam.tm.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

enum class TravelMode(val label: String) {
    TRANSIT("대중교통"), WALK("도보"), CAR("자동차"),
}

data class GeoPoint(val latitude: Double, val longitude: Double) {
    init { require(latitude in -90.0..90.0 && longitude in -180.0..180.0) }

    companion object {
        fun parse(text: String): GeoPoint? {
            val parts = text.split(',')
            if (parts.size != 2) return null
            val lat = parts[0].trim().toDoubleOrNull() ?: return null
            val lon = parts[1].trim().toDoubleOrNull() ?: return null
            return if (lat in -90.0..90.0 && lon in -180.0..180.0) GeoPoint(lat, lon) else null
        }
    }
}

/** 지도 검색 결과에는 받은 시각이 붙는다. 직접 입력한 좌표나 기기 위치에는 없다. */
data class RoutePlace(
    val text: String = "",
    val point: GeoPoint? = null,
    val resolvedAt: Instant? = null,
    val resolvedName: String? = null,
) {
    fun coordinates(now: Instant): GeoPoint? = if (mapResultUsable(now)) point ?: GeoPoint.parse(text) else GeoPoint.parse(text)
    fun label(now: Instant): String = resolvedName?.takeIf { mapResultUsable(now) } ?: text
    private fun mapResultUsable(now: Instant) = resolvedAt?.let { providerValueUsable(it, now) } ?: true
}

data class RouteInput(val origin: RoutePlace, val destination: RoutePlace, val mode: TravelMode) {
    fun resolve(now: Instant): RouteQuery? {
        val start = origin.coordinates(now) ?: return null
        val end = destination.coordinates(now) ?: return null
        return RouteQuery(start, end, mode)
    }
}

data class RouteQuery(val origin: GeoPoint, val destination: GeoPoint, val mode: TravelMode) {
    fun cacheKey(): String = "${mode.name}:${origin.latitude},${origin.longitude}:${destination.latitude},${destination.longitude}"
}

data class TravelEstimate(val seconds: Long, val fetchedAt: Instant? = null, val fromCache: Boolean = false) {
    init {
        require(seconds > 0 && seconds <= Int.MAX_VALUE.toLong() * 60)
        require(!fromCache || fetchedAt != null)
    }

    fun recent(now: Instant): Boolean = fetchedAt?.let { isFresh(it, now, Duration.ofMinutes(10)) } == true
    fun usable(now: Instant): Boolean = fetchedAt?.let { providerValueUsable(it, now) } ?: true
}

data class DeparturePlan(
    val route: RouteInput,
    val preparationMinutes: Int,
    val estimate: TravelEstimate,
    val refreshOnConnect: Boolean = false,
) {
    init {
        require(route.origin.text.isNotBlank() && route.destination.text.isNotBlank())
        require(preparationMinutes >= 0)
    }
}

data class FavoriteSchedule(val title: String, val startMinute: Int, val endMinute: Int, val repeatMask: Int)

data class DepartureFavorite(
    val id: String,
    val name: String,
    val route: RouteInput,
    val preparationMinutes: Int,
    val schedule: FavoriteSchedule? = null,
)

private fun isFresh(from: Instant, to: Instant, limit: Duration): Boolean {
    val age = Duration.between(from, to)
    return !age.isNegative && age <= limit
}

private fun providerValueUsable(from: Instant, now: Instant): Boolean =
    !now.isBefore(from) && Duration.between(from, now) < Duration.ofHours(24)

fun arrivalAt(day: LocalDate, minute: Int, zone: ZoneId): Instant =
    day.atTime(LocalTime.of(minute / 60, minute % 60)).atZone(zone).toInstant()

fun departureAt(day: LocalDate, minute: Int, zone: ZoneId, plan: DeparturePlan): Instant =
    arrivalAt(day, minute, zone).minusSeconds(plan.estimate.seconds + plan.preparationMinutes.toLong() * 60)

fun nextOccurrence(schedule: Schedule, from: LocalDate): LocalDate? {
    if (schedule.repeatMask == 0) return schedule.date.takeUnless { it.isBefore(from) }
    val start = maxOf(schedule.firstEligibleDay, from)
    val searchDays = 7L * (schedule.excludedDays.size + 1L)
    return (0L until searchDays).asSequence().map(start::plusDays)
        .takeWhile { schedule.repeatEnd == null || it <= schedule.repeatEnd }.firstOrNull(schedule::occursOn)
}

fun nextPlannedSchedule(schedules: List<Schedule>, now: Instant, zone: ZoneId): Pair<Schedule, LocalDate>? {
    val today = now.atZone(zone).toLocalDate()
    return schedules.asSequence().filter { it.departure != null }.mapNotNull { schedule ->
        val first = nextOccurrence(schedule, today) ?: return@mapNotNull null
        val day = if (arrivalAt(first, schedule.timeOn(first).startMinute, zone) > now) first
        else nextOccurrence(schedule, first.plusDays(1)) ?: return@mapNotNull null
        schedule to day
    }.minByOrNull { (schedule, day) -> arrivalAt(day, schedule.timeOn(day).startMinute, zone) }
}
