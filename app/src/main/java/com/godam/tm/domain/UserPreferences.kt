package com.godam.tm.domain

/** Zero/transit preserves the behavior of existing schedules without a departure plan. */
data class DepartureDefaults(
    val preparationMinutes: Int = 0,
    val mode: TravelMode = TravelMode.TRANSIT,
    val origin: RoutePlace = RoutePlace(),
) {
    init { require(preparationMinutes in 0..1_440) }
}

enum class NotificationTone(val label: String, val title: String) {
    FRIENDLY("기본", "지금 출발할 시간이에요!"),
    CONCISE("간결", "출발 시각입니다"),
}

enum class CalendarWeekStart { SUNDAY, MONDAY }

data class UserPreferences(
    val departure: DepartureDefaults = DepartureDefaults(20),
    val notificationTone: NotificationTone = NotificationTone.FRIENDLY,
    val departureAlertsEnabled: Boolean = true,
    val reminderEnabled: Boolean = true,
    val calendarWeekStart: CalendarWeekStart = CalendarWeekStart.SUNDAY,
)

interface PreferencesStore {
    suspend fun load(): UserPreferences
    suspend fun save(value: UserPreferences)
}
