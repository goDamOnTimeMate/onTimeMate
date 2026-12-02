package com.godam.tm.app

import com.godam.tm.domain.*
import java.time.LocalDate
import java.util.UUID

/**
 * 등록 시트와 수정 화면이 같이 쓰는 입력 상태.
 * 새 일정은 한 시간 길이로 입력하고, 기존 일정은 저장된 길이를 사용한다.
 */
internal data class ScheduleForm(
    val title: String = "",
    val date: LocalDate,
    val arrivalMinute: Int = 9 * 60,
    val weekly: Boolean = false,
    val days: Int = 0,
    val place: RoutePlace = RoutePlace(),
    val origin: RoutePlace = RoutePlace(),
    val mode: TravelMode = TravelMode.TRANSIT,
    val travelMinutes: String = "",
    val prepMinutes: String = "20",
    val items: List<String> = emptyList(),
    val itemInput: String = "",
    val alertEnabled: Boolean = true,
    val original: Schedule? = null,
    val lookedUpEstimate: TravelEstimate? = null,
    val lookedUpRoute: RouteInput? = null,
    val repeatStart: LocalDate? = null,
    val repeatEnd: LocalDate? = null,
    /** 자주 쓰는 항목에서 가져온 일정 길이. 없으면 기존 일정의 길이나 한 시간을 쓴다. */
    val presetDuration: Int? = null,
) {
    /** 매주 반복이면서 요일을 하나도 안 골랐다면 일정 날짜의 요일로 본다. */
    val repeatMask: Int get() = if (!weekly) 0 else days.takeIf { it != 0 } ?: (1 shl (date.dayOfWeek.value - 1))
    val repeatStartDate: LocalDate get() = repeatStart ?: date.withDayOfMonth(1)
    fun periodError(): String? = repeatPeriodError(repeatStartDate, repeatEnd, repeatMask)

    fun error(): String? {
        val travel = travelMinutes.trim()
        return when {
            title.isBlank() -> "일정 이름을 입력해 주세요."
            title.trim().length > 100 -> "일정 이름은 100자 이내로 입력해 주세요."
            place.text.trim().length > 200 -> "장소는 200자 이내로 입력해 주세요."
            travel.isNotEmpty() && (travel.toIntOrNull() ?: 0) !in 1..600 -> "이동 시간은 1분에서 600분 사이로 입력해 주세요."
            (prepMinutes.trim().toIntOrNull() ?: -1) !in 0..240 -> "준비 시간은 0분에서 240분 사이로 입력해 주세요."
            else -> periodError()
        }
    }

    fun toSchedule(id: String = original?.id ?: UUID.randomUUID().toString()): Schedule {
        val arrival = arrivalMinute.coerceIn(0, 1438)
        val duration = presetDuration ?: original?.let { it.endMinute - it.startMinute } ?: 60
        return Schedule(
            id = id,
            title = title.trim(),
            date = date,
            startMinute = arrival,
            endMinute = minOf(arrival + duration, 1439),
            location = place.text.trim(),
            repeatMask = repeatMask,
            departure = plan(),
            alertEnabled = alertEnabled,
            color = original?.color ?: ScheduleColor.AUTO,
            repeatStart = repeatStart.takeIf { weekly },
            repeatEnd = repeatEnd.takeIf { weekly },
        )
    }

    /** 이동 시간은 매번 달라지므로 담지 않는다. 도착 장소가 있어야 저장할 수 있다. */
    fun toFavorite(withSchedule: Boolean): DepartureFavorite? {
        if (place.text.isBlank() || error() != null) return null
        // FavoriteTemplates는 출발 계획이 있는 일정만 받는다. 이동 시간은 결과에 남지 않으므로 임의 값을 넣는다.
        val favorite = FavoriteTemplates.from(copy(travelMinutes = "1").toSchedule(), withSchedule) ?: return null
        val origin = favorite.route.origin
        return if (origin.text == CURRENT_LOCATION) favorite.copy(route = favorite.route.copy(origin = RoutePlace())) else favorite
    }

    /** 날짜·준비물·알림 여부는 그대로 두고, 이전 경로의 이동 시간은 비운다. */
    fun applying(favorite: DepartureFavorite): ScheduleForm {
        val route = favorite.route
        val routed = copy(
            place = route.destination,
            origin = if (route.origin.text == CURRENT_LOCATION && route.origin.point == null) RoutePlace() else route.origin,
            mode = route.mode,
            prepMinutes = favorite.preparationMinutes.toString(),
            travelMinutes = "",
            lookedUpEstimate = null,
            lookedUpRoute = null,
        )
        val template = favorite.schedule ?: return routed
        return routed.copy(
            title = template.title,
            arrivalMinute = template.startMinute,
            weekly = template.repeatMask != 0,
            days = template.repeatMask,
            presetDuration = template.endMinute - template.startMinute,
        )
    }

    private fun plan(): DeparturePlan? {
        val minutes = travelMinutes.trim().toIntOrNull()?.takeIf { it > 0 } ?: return null
        val route = RouteInput(
            origin = origin.takeIf { it.text.isNotBlank() } ?: RoutePlace(CURRENT_LOCATION),
            destination = place.takeIf { it.text.isNotBlank() } ?: RoutePlace(title.trim()),
            mode = mode,
        )
        val prepare = prepMinutes.trim().toInt()
        val old = original?.departure
        // 이동 시간과 경로를 그대로 두었다면 이전에 받은 값(조회 시각 포함)을 유지한다.
        val estimate = when {
            lookedUpRoute == route && lookedUpEstimate != null && (lookedUpEstimate.seconds + 59) / 60 == minutes.toLong() -> lookedUpEstimate
            old != null && old.route == route && (old.estimate.seconds + 59) / 60 == minutes.toLong() -> old.estimate
            else -> TravelEstimate(minutes * 60L)
        }
        return DeparturePlan(route, prepare, estimate,
            (estimate.fromCache || old?.refreshOnConnect == true && estimate == old.estimate))
    }

    companion object {
        const val CURRENT_LOCATION = "현재 위치"

        fun blank(date: LocalDate, prefs: UserPreferences) = ScheduleForm(
            date = date,
            origin = prefs.origin,
            mode = prefs.departure.mode,
            prepMinutes = prefs.departure.preparationMinutes.toString(),
        )

        fun from(schedule: Schedule, items: List<String>, prefs: UserPreferences): ScheduleForm {
            val plan = schedule.departure
            return ScheduleForm(
                title = schedule.title,
                date = schedule.date,
                arrivalMinute = schedule.startMinute,
                weekly = schedule.repeatMask != 0,
                days = schedule.repeatMask,
                place = plan?.route?.destination?.takeIf { it.text == schedule.location } ?: RoutePlace(schedule.location),
                // 출발지를 비워 저장한 일정은 "현재 위치"가 들어 있다. 입력 칸에는 다시 빈칸으로 보여 준다.
                origin = plan?.route?.origin?.let { if (it.text == CURRENT_LOCATION && it.point == null) RoutePlace() else it } ?: prefs.origin,
                mode = plan?.route?.mode ?: prefs.departure.mode,
                travelMinutes = plan?.let { ((it.estimate.seconds + 59) / 60).toString() }.orEmpty(),
                prepMinutes = (plan?.preparationMinutes ?: prefs.departure.preparationMinutes).toString(),
                items = items,
                alertEnabled = schedule.alertEnabled,
                original = schedule,
                repeatStart = schedule.repeatStart,
                repeatEnd = schedule.repeatEnd,
            )
        }
    }
}
