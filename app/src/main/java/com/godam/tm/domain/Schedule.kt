package com.godam.tm.domain

import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/** A recurring row is a series; occurrence dates are derived, never copied into the DB. */
data class Schedule(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val date: LocalDate,
    val startMinute: Int,
    val endMinute: Int,
    val location: String = "",
    val repeatMask: Int = 0,
    val departure: DeparturePlan? = null,
    val alertEnabled: Boolean = true,
) {
    init { require(validationError(title, date, startMinute, endMinute, location, repeatMask) == null) }

    fun occursOn(day: LocalDate): Boolean = if (repeatMask == 0) day == date else
        !day.isBefore(date) && repeatMask and (1 shl (day.dayOfWeek.value - 1)) != 0
}

data class ScheduleDraft(
    val title: String = "",
    val date: LocalDate = LocalDate.now(),
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 10 * 60,
    val location: String = "",
    val repeatMask: Int = 0,
    val departure: DeparturePlan? = null,
    val alertEnabled: Boolean = true,
) {
    fun error(): String? = validationError(title, date, startMinute, endMinute, location, repeatMask)
    fun toSchedule(id: String = UUID.randomUUID().toString()) = Schedule(id, title.trim(), date, startMinute, endMinute, location.trim(), repeatMask, departure, alertEnabled)

    companion object {
        fun from(schedule: Schedule) = ScheduleDraft(schedule.title, schedule.date, schedule.startMinute, schedule.endMinute, schedule.location, schedule.repeatMask, schedule.departure, schedule.alertEnabled)
    }
}

fun validationError(title: String, date: LocalDate, start: Int, end: Int, location: String, mask: Int): String? = when {
    title.isBlank() -> "일정 이름을 입력해 주세요."
    title.trim().length > 100 -> "일정 이름은 100자 이내로 입력해 주세요."
    date.year !in 1900..2100 -> "날짜는 1900년부터 2100년까지 선택할 수 있어요."
    start !in 0..1439 || end !in 0..1439 -> "시간을 다시 선택해 주세요."
    end <= start -> "종료 시각은 같은 날의 시작 시각보다 늦어야 해요."
    location.trim().length > 200 -> "장소는 200자 이내로 입력해 주세요."
    mask !in 0..127 -> "반복 요일을 다시 선택해 주세요."
    else -> null
}

fun timeLabel(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

/** Home includes unplanned schedules and never presents tomorrow as today's next one. */
fun nextTodaySchedule(rows: List<Schedule>, now: Instant, zone: ZoneId): Schedule? {
    val today = now.atZone(zone).toLocalDate()
    return rows.asSequence().filter { it.occursOn(today) && arrivalAt(today, it.startMinute, zone) >= now }
        .minWithOrNull(compareBy<Schedule> { it.startMinute }.thenBy { it.title }.thenBy { it.id })
}

fun repeatLabel(mask: Int): String {
    if (mask == 0) return "반복 안 함"
    val days = listOf("월", "화", "수", "목", "금", "토", "일")
    return "매주 " + days.filterIndexed { index, _ -> mask and (1 shl index) != 0 }.joinToString("·")
}
