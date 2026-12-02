package com.godam.tm.domain

import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

sealed interface ScheduleColor {
    val name: String
    val label: String

    enum class Preset(override val label: String) : ScheduleColor {
        AUTO("자동"), GREEN("초록"), BLUE("파랑"), PURPLE("보라"), PINK("분홍"), AMBER("노랑")
    }

    data class Custom(val rgb: Int) : ScheduleColor {
        init { require(rgb in 0..0xFFFFFF) }
        override val name: String get() = "#" + rgb.toString(16).padStart(6, '0').uppercase()
        override val label: String get() = name
    }

    companion object {
        val AUTO = Preset.AUTO
        val GREEN = Preset.GREEN
        val BLUE = Preset.BLUE
        val PURPLE = Preset.PURPLE
        val PINK = Preset.PINK
        val AMBER = Preset.AMBER
        val entries = Preset.entries

        fun custom(value: String): Custom? {
            val digits = value.trim().removePrefix("#")
            if (digits.length != 6 || digits.any { it !in "0123456789ABCDEFabcdef" }) return null
            return Custom(digits.toInt(16))
        }

        fun fromStored(value: String?): ScheduleColor =
            entries.firstOrNull { it.name == value } ?: value?.let(::custom) ?: AUTO
    }
}

data class ScheduleTime(val startMinute: Int, val endMinute: Int) {
    init { require(scheduleTimeError(startMinute, endMinute) == null) }
}

/** 반복 일정은 한 줄로 저장하고, 날짜별 회차와 해당 날짜의 시간을 계산해서 쓴다. */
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
    val excludedDays: Set<LocalDate> = emptySet(),
    val color: ScheduleColor = ScheduleColor.AUTO,
    val occurrenceTimes: Map<LocalDate, ScheduleTime> = emptyMap(),
    val repeatStart: LocalDate? = null,
    val repeatEnd: LocalDate? = null,
) {
    init {
        require(validationError(title, date, startMinute, endMinute, location, repeatMask) == null)
        require(repeatPeriodError(firstEligibleDay, repeatEnd, repeatMask) == null)
    }

    private val defaultTime = ScheduleTime(startMinute, endMinute)

    val firstEligibleDay: LocalDate get() = if (repeatMask == 0) date else repeatStart ?: date.withDayOfMonth(1)

    fun occursOn(day: LocalDate): Boolean = if (repeatMask == 0) day == date else
        !day.isBefore(firstEligibleDay) && (repeatEnd == null || day <= repeatEnd) &&
            day !in excludedDays && repeatMask and (1 shl (day.dayOfWeek.value - 1)) != 0

    fun timeOn(day: LocalDate): ScheduleTime =
        occurrenceTimes[day]?.takeIf { repeatMask != 0 && occursOn(day) } ?: defaultTime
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
    val color: ScheduleColor = ScheduleColor.AUTO,
    val repeatStart: LocalDate? = null,
    val repeatEnd: LocalDate? = null,
) {
    fun error(): String? = validationError(title, date, startMinute, endMinute, location, repeatMask)
        ?: repeatPeriodError(repeatStart ?: date.withDayOfMonth(1), repeatEnd, repeatMask)
    fun toSchedule(id: String = UUID.randomUUID().toString()) =
        Schedule(id, title.trim(), date, startMinute, endMinute, location.trim(), repeatMask, departure, alertEnabled, color = color,
            repeatStart = repeatStart.takeIf { repeatMask != 0 }, repeatEnd = repeatEnd.takeIf { repeatMask != 0 })

    companion object {
        fun from(schedule: Schedule) = ScheduleDraft(schedule.title, schedule.date, schedule.startMinute, schedule.endMinute,
            schedule.location, schedule.repeatMask, schedule.departure, schedule.alertEnabled, schedule.color,
            schedule.repeatStart, schedule.repeatEnd)
    }
}

internal fun repeatPeriodError(start: LocalDate, end: LocalDate?, mask: Int): String? = when {
    mask == 0 -> null
    start.year !in 1900..2100 || (end != null && end.year !in 1900..2100) ->
        "반복 기간은 1900년부터 2100년까지 선택할 수 있어요."
    end != null && end < start -> "종료일은 시작일과 같거나 늦어야 해요."
    end != null && (0L..6L).map(start::plusDays).none {
        it <= end && mask and (1 shl (it.dayOfWeek.value - 1)) != 0
    } -> "반복 기간 안에 선택한 요일이 없어요."
    else -> null
}

internal fun scheduleTimeError(start: Int, end: Int): String? = when {
    start !in 0..1439 || end !in 0..1439 -> "시간을 다시 선택해 주세요."
    end <= start -> "종료 시각은 같은 날의 시작 시각보다 늦어야 해요."
    else -> null
}

fun validationError(title: String, date: LocalDate, start: Int, end: Int, location: String, mask: Int): String? = when {
    title.isBlank() -> "일정 이름을 입력해 주세요."
    title.trim().length > 100 -> "일정 이름은 100자 이내로 입력해 주세요."
    date.year !in 1900..2100 -> "날짜는 1900년부터 2100년까지 선택할 수 있어요."
    else -> scheduleTimeError(start, end) ?: when {
        location.trim().length > 200 -> "장소는 200자 이내로 입력해 주세요."
        mask !in 0..127 -> "반복 요일을 다시 선택해 주세요."
        else -> null
    }
}

fun timeLabel(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

/** 출발 계획이 없는 일정도 포함한다. 내일 일정을 오늘의 다음 일정으로 보여 주지 않는다. */
fun nextTodaySchedule(rows: List<Schedule>, now: Instant, zone: ZoneId): Schedule? {
    val today = now.atZone(zone).toLocalDate()
    return rows.asSequence().filter { it.occursOn(today) && arrivalAt(today, it.timeOn(today).startMinute, zone) >= now }
        .minWithOrNull(compareBy<Schedule> { it.timeOn(today).startMinute }.thenBy { it.title }.thenBy { it.id })
}

fun repeatLabel(mask: Int): String {
    if (mask == 0) return "반복 안 함"
    val days = listOf("월", "화", "수", "목", "금", "토", "일")
    return "매주 " + days.filterIndexed { index, _ -> mask and (1 shl index) != 0 }.joinToString("·")
}
