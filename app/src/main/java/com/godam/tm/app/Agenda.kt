package com.godam.tm.app

import com.godam.tm.domain.*
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.*

/** 반복 일정은 날짜마다 한 번씩 펼쳐서 다룬다. */
internal data class Occurrence(val schedule: Schedule, val day: LocalDate) {
    val time = schedule.timeOn(day)
    fun arrival(zone: ZoneId): Instant = arrivalAt(day, time.startMinute, zone)
    /** 준비를 시작해야 하는 시각. 준비 알림도 이때 울린다. */
    fun prepareAt(zone: ZoneId): Instant? = schedule.departure?.let { departureAt(day, time.startMinute, zone, it) }
    /** 집을 나서야 하는 시각 (도착 - 이동 시간). */
    fun leaveAt(zone: ZoneId): Instant? = schedule.departure?.let { arrival(zone).minusSeconds(it.estimate.seconds) }
}

internal fun countdown(
    now: Instant, prepare: Instant, leave: Instant, arrival: Instant, departed: Boolean,
): Pair<String, String> = when {
    departed -> "출발 완료 · 도착까지" to remainingLabel(now, arrival)
    now < prepare -> "준비 시작까지" to remainingLabel(now, prepare)
    now < leave -> "권장 출발까지" to remainingLabel(now, leave)
    else -> "출발 안내" to "지금 출발"
}

internal fun List<Schedule>.on(day: LocalDate): List<Occurrence> =
    filter { it.occursOn(day) }.map { Occurrence(it, day) }
        .sortedWith(compareBy({ it.time.startMinute }, { it.schedule.title }, { it.schedule.id }))

/** 지금 이후 가장 먼저 도착해야 하는 일정. */
internal fun List<Schedule>.upcoming(now: Instant, zone: ZoneId): Occurrence? {
    val today = now.atZone(zone).toLocalDate()
    return asSequence().mapNotNull { schedule ->
        val day = nextOccurrence(schedule, today) ?: return@mapNotNull null
        val occurrence = Occurrence(schedule, day)
        if (occurrence.arrival(zone) > now) occurrence
        else nextOccurrence(schedule, day.plusDays(1))?.let { Occurrence(schedule, it) }
    }.minWithOrNull(compareBy({ it.arrival(zone) }, { it.schedule.title }, { it.schedule.id }))
}

/** 날짜순으로 다가올 회차를 펼치되, 각 시리즈에서 필요한 개수만 읽는다. */
internal fun List<Schedule>.upcomingFrom(day: LocalDate, limit: Int): List<Occurrence> =
    asSequence().flatMap { schedule ->
        generateSequence(nextOccurrence(schedule, day)) { nextOccurrence(schedule, it.plusDays(1)) }
            .take(limit).map { Occurrence(schedule, it) }
    }.sortedWith(compareBy({ it.day }, { it.time.startMinute }, { it.schedule.title }, { it.schedule.id }))
        .take(limit).toList()

private val week = listOf("월", "화", "수", "목", "금", "토", "일")
internal fun weekdayLabel(day: LocalDate) = week[day.dayOfWeek.value - 1]

/** "오늘", "내일", "12월 3일 (수)"처럼 보여 준다. */
internal fun dayLabel(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "오늘"
    today.plusDays(1) -> "내일"
    today.minusDays(1) -> "어제"
    else -> "${day.monthValue}월 ${day.dayOfMonth}일 (${weekdayLabel(day)})"
}

internal fun fullDayLabel(day: LocalDate) =
    "${day.monthValue}월 ${day.dayOfMonth}일 ${day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.KOREAN)}"

/** 남은 시간을 "1시간 5분", "12분" 식으로 줄여 쓴다. */
internal fun remainingLabel(from: Instant, to: Instant): String {
    val minutes = ceil(Duration.between(from, to).seconds / 60.0).toLong()
    return when {
        minutes <= 0 -> "지금"
        minutes < 60 -> "${minutes}분"
        minutes < 24 * 60 -> "${minutes / 60}시간" + if (minutes % 60 > 0) " ${minutes % 60}분" else ""
        else -> "${minutes / (24 * 60)}일"
    }
}

internal fun minutesLabel(minutes: Long): String =
    if (minutes >= 60) "${minutes / 60}시간" + if (minutes % 60 > 0) " ${minutes % 60}분" else "" else "${minutes}분"

/**
 * 경로 API 없이 직선거리로 이동 시간을 어림한다. 실제 경로보다 조금 길게 잡도록 우회 계수를 곱하고
 * 5분 단위로 올린다. 사용자가 언제든 직접 고칠 수 있는 기본값일 뿐이다.
 */
internal fun guessTravelMinutes(from: GeoPoint, to: GeoPoint, mode: TravelMode): Int {
    val km = distanceKm(from, to) * 1.3
    val minutes = when (mode) {
        TravelMode.WALK -> km / 4.5 * 60
        TravelMode.TRANSIT -> km / 20 * 60 + 10
        TravelMode.CAR -> km / 30 * 60 + 5
    }
    return max(5, (ceil(minutes / 5) * 5).toInt())
}

internal fun distanceKm(a: GeoPoint, b: GeoPoint): Double {
    val r = 6371.0
    val dLat = Math.toRadians(b.latitude - a.latitude)
    val dLon = Math.toRadians(b.longitude - a.longitude)
    val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(dLon / 2).pow(2)
    return 2 * r * asin(sqrt(h))
}
