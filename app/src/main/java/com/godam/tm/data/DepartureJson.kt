package com.godam.tm.data

import com.godam.tm.domain.*

import org.json.JSONObject
import java.time.Instant

internal fun GeoPoint.toJson() = JSONObject().put("lat", latitude).put("lon", longitude)
internal fun JSONObject.readPoint() = GeoPoint(getDouble("lat"), getDouble("lon"))

internal fun RoutePlace.toJson() = JSONObject().apply {
    put("text", text)
    point?.let { put("point", it.toJson()) }
    resolvedAt?.let { put("resolved", it.toEpochMilli()) }
    resolvedName?.let { put("name", it) }
}

internal fun JSONObject.readPlace() = RoutePlace(
    text = getString("text"),
    point = optJSONObject("point")?.readPoint(),
    resolvedAt = if (has("resolved")) Instant.ofEpochMilli(getLong("resolved")) else null,
    resolvedName = if (has("name")) getString("name") else null,
)

internal fun RouteInput.toJson() = JSONObject().put("origin", origin.toJson())
    .put("destination", destination.toJson()).put("mode", mode.name)

internal fun JSONObject.readRoute() = RouteInput(
    getJSONObject("origin").readPlace(), getJSONObject("destination").readPlace(),
    TravelMode.valueOf(getString("mode")),
)

internal fun TravelEstimate.toJson() = JSONObject().apply {
    put("seconds", seconds)
    fetchedAt?.let { put("fetched", it.toEpochMilli()) }
    put("cached", fromCache)
}

internal fun JSONObject.readEstimate() = TravelEstimate(
    getLong("seconds"),
    if (has("fetched")) Instant.ofEpochMilli(getLong("fetched")) else null,
    optBoolean("cached"),
)

internal fun DeparturePlan.toJson() = JSONObject().put("route", route.toJson())
    .put("preparation", preparationMinutes).put("estimate", estimate.toJson()).put("refresh", refreshOnConnect)

internal fun JSONObject.readPlan() = DeparturePlan(
    getJSONObject("route").readRoute(), getInt("preparation"), getJSONObject("estimate").readEstimate(),
    optBoolean("refresh"),
)

internal fun DepartureFavorite.toJson() = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("route", route.toJson())
    put("preparation", preparationMinutes)
    schedule?.let {
        put("schedule", JSONObject().put("title", it.title).put("start", it.startMinute)
            .put("end", it.endMinute).put("repeat", it.repeatMask))
    }
}

internal fun JSONObject.readFavorite() = DepartureFavorite(
    getString("id"), getString("name"), getJSONObject("route").readRoute(), getInt("preparation"),
    optJSONObject("schedule")?.let { FavoriteSchedule(it.getString("title"), it.getInt("start"), it.getInt("end"), it.getInt("repeat")) },
)
