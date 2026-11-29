package com.godam.tm.domain

// 출발 계획이 없던 기존 일정은 준비 0분, 대중교통으로 본다.
data class DepartureDefaults(val preparationMinutes: Int = 0, val mode: TravelMode = TravelMode.TRANSIT) {
    init { require(preparationMinutes >= 0) }
}

enum class NotificationTone(val label: String, val title: String) {
    FRIENDLY("기본", "지금 출발할 시간이에요!"),
    CONCISE("간결", "출발 시각입니다"),
}

enum class AlarmDisplayMode(val label: String) {
    CARD("잠금화면 카드"), FULL_SCREEN("전체 화면 알람"),
}

enum class AlarmSoundMode(val label: String) {
    FOLLOW_DEVICE("기기 소리 모드 따름"), PLAY_ALARM("무음·진동에도 알람음"),
}

data class UserPreferences(
    val departure: DepartureDefaults = DepartureDefaults(20),
    val notificationTone: NotificationTone = NotificationTone.FRIENDLY,
    val nickname: String = "담님",
    /** 새 일정의 출발지. 비어 있으면 일정마다 직접 입력한다. */
    val origin: RoutePlace = RoutePlace(),
    val alertsEnabled: Boolean = true,
    /** 알림에 반응이 없으면 5분 뒤 한 번 더 울린다. */
    val remindAgain: Boolean = true,
    val weekStartsOnSunday: Boolean = true,
    val permissionsShown: Boolean = false,
    val continuousRinging: Boolean = false,
    val alarmDisplayMode: AlarmDisplayMode = AlarmDisplayMode.FULL_SCREEN,
    val alarmSoundMode: AlarmSoundMode = AlarmSoundMode.FOLLOW_DEVICE,
)

interface PreferencesStore {
    suspend fun load(): UserPreferences
    suspend fun save(value: UserPreferences)
}
