package com.godam.tm.ui

import com.godam.tm.domain.*
import java.time.Instant
import java.time.LocalDate

enum class PlaceField { ORIGIN, DESTINATION }

data class CalculationIssue(val message: String, val field: PlaceField? = null)

data class CalculationDraft(
    val route: RouteInput,
    val preparation: String = "0",
    val estimate: TravelEstimate? = null,
    val manualMinutes: String? = null,
    val refreshOnConnect: Boolean = false,
) {
    fun inputIssue(): CalculationIssue? = when {
        route.origin.text.isBlank() -> CalculationIssue("출발지를 입력해 주세요.", PlaceField.ORIGIN)
        route.destination.text.isBlank() -> CalculationIssue("목적지를 입력해 주세요.", PlaceField.DESTINATION)
        preparation.trim().toIntOrNull()?.let { it >= 0 } != true -> CalculationIssue("준비시간은 0분 이상의 정수로 입력해 주세요.")
        else -> null
    }

    fun plan(now: Instant, offline: Boolean): DeparturePlan? {
        if (inputIssue() != null) return null
        val duration = if (manualMinutes != null) {
            manualMinutes.trim().toIntOrNull()?.takeIf { it > 0 }?.let { TravelEstimate(it.toLong() * 60) }
        } else estimate?.takeIf { it.usable(now) }
        return duration?.let {
            DeparturePlan(route, preparation.trim().toInt(), it, offline || refreshOnConnect || it.fromCache)
        }
    }
}

data class CalculationSession(
    val draft: CalculationDraft,
    val original: CalculationDraft,
    val date: LocalDate,
    val arrivalMinute: Int,
    val scheduleId: String? = null,
)

data class SearchResults(val field: PlaceField, val matches: List<PlaceMatch>)
