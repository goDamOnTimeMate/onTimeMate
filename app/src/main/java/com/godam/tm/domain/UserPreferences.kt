package com.godam.tm.domain

// 출발 계획이 없던 기존 일정은 준비 0분, 대중교통으로 본다.
data class DepartureDefaults(val preparationMinutes: Int = 0, val mode: TravelMode = TravelMode.TRANSIT) {
    init { require(preparationMinutes >= 0) }
}

enum class NotificationTone(val label: String, val title: String) {
    FRIENDLY("기본", "준비를 시작할 시간이에요!"),
    CONCISE("간결", "준비 시작 시각입니다"),
}

enum class AlarmDisplayMode(val label: String) {
    CARD("잠금화면 카드"), FULL_SCREEN("전체 화면 알람"),
}

enum class AlarmSoundMode(val label: String) {
    FOLLOW_DEVICE("기기 소리 모드 따름"), PLAY_ALARM("무음·진동에도 알람음"),
}

enum class AppThemeMode(val label: String) {
    SYSTEM("시스템 설정 따르기"),
    LIGHT("라이트"),
    DARK("다크"),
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
    val seenFeatureGuides: Set<String> = emptySet(),
    val skippedFeatureGuides: Set<String> = emptySet(),
    val continuousRinging: Boolean = false,
    val alarmDisplayMode: AlarmDisplayMode = AlarmDisplayMode.FULL_SCREEN,
    val alarmSoundMode: AlarmSoundMode = AlarmSoundMode.FOLLOW_DEVICE,
    val mascot: MascotKind? = null,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
)

enum class MascotKind(val shape: String, val title: String, val description: String) {
    CIRCLE("동그라미", "느긋한 메이트", "가끔 깜빡하지만, 함께 챙기면 괜찮아요."),
    TRIANGLE("세모", "꼼꼼한 메이트", "필요한 일을 하나씩 확인하며 준비해요."),
    SQUARE("네모", "계획적인 메이트", "미리 계획하고 빠짐없이 점검해요."),
}

interface PreferencesStore {
    suspend fun load(): UserPreferences
    suspend fun save(value: UserPreferences)
}
