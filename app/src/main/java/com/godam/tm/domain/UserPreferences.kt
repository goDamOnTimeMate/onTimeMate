package com.godam.tm.domain

/** Zero/transit preserves the behavior of existing schedules without a departure plan. */
data class DepartureDefaults(val preparationMinutes: Int = 0, val mode: TravelMode = TravelMode.TRANSIT) {
    init { require(preparationMinutes >= 0) }
}

enum class NotificationTone(val label: String, val title: String) {
    FRIENDLY("기본", "지금 출발할 시간이에요!"),
    CONCISE("간결", "출발 시각입니다"),
}

data class UserPreferences(
    val departure: DepartureDefaults = DepartureDefaults(20),
    val notificationTone: NotificationTone = NotificationTone.FRIENDLY,
)

interface PreferencesStore {
    suspend fun load(): UserPreferences
    suspend fun save(value: UserPreferences)
}
