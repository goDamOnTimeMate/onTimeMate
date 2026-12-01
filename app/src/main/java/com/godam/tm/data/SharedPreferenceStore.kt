package com.godam.tm.data

import android.content.Context
import com.godam.tm.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** 설정은 양이 적어서 SharedPreferences 하나에 둔다. 화면은 [state]를 구독한다. */
class SharedPreferenceStore(context: Context, name: String = "settings") : PreferencesStore {
    private val prefs = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)
    private val current = MutableStateFlow(read())
    val state: StateFlow<UserPreferences> = current

    /** 알림 리시버처럼 코루틴 밖에서 바로 읽어야 하는 곳에서 쓴다. */
    fun now(): UserPreferences = current.value

    override suspend fun load(): UserPreferences = current.value

    override suspend fun save(value: UserPreferences) {
        withContext(Dispatchers.IO) {
            check(prefs.edit()
                .putInt("prepare", value.departure.preparationMinutes)
                .putString("mode", value.departure.mode.name)
                .putString("tone", value.notificationTone.name)
                .putString("nickname", value.nickname)
                .putString("origin", value.origin.takeIf { it.text.isNotBlank() }?.toJson()?.toString())
                .putBoolean("alerts", value.alertsEnabled)
                .putBoolean("remind", value.remindAgain)
                .putBoolean("continuousRinging", value.continuousRinging)
                .putString("alarmDisplayMode", value.alarmDisplayMode.name)
                .putString("alarmSoundMode", value.alarmSoundMode.name)
                .putBoolean("sunday", value.weekStartsOnSunday)
                .putBoolean("permissionsShown", value.permissionsShown)
                .putStringSet("seenFeatureGuides", value.seenFeatureGuides)
                .putStringSet("skippedFeatureGuides", value.skippedFeatureGuides)
                .putString("mascot", value.mascot?.name)
                .putString("themeMode", value.themeMode.name)
                .remove("mateId")
                .commit()) { "Settings write failed" }
        }
        current.value = value
    }

    private fun read(): UserPreferences {
        val base = UserPreferences()
        return UserPreferences(
            departure = DepartureDefaults(
                prefs.getInt("prepare", base.departure.preparationMinutes).coerceAtLeast(0),
                TravelMode.entries.find { it.name == prefs.getString("mode", null) } ?: base.departure.mode,
            ),
            notificationTone = NotificationTone.entries.find { it.name == prefs.getString("tone", null) } ?: base.notificationTone,
            nickname = prefs.getString("nickname", null) ?: base.nickname,
            origin = prefs.getString("origin", null)?.let { runCatching { JSONObject(it).readPlace() }.getOrNull() } ?: base.origin,
            alertsEnabled = prefs.getBoolean("alerts", base.alertsEnabled),
            remindAgain = prefs.getBoolean("remind", base.remindAgain),
            continuousRinging = prefs.getBoolean("continuousRinging", base.continuousRinging),
            alarmDisplayMode = AlarmDisplayMode.entries.find { it.name == prefs.getString("alarmDisplayMode", null) }
                ?: base.alarmDisplayMode,
            alarmSoundMode = AlarmSoundMode.entries.find { it.name == prefs.getString("alarmSoundMode", null) }
                ?: base.alarmSoundMode,
            weekStartsOnSunday = prefs.getBoolean("sunday", base.weekStartsOnSunday),
            permissionsShown = prefs.getBoolean("permissionsShown", base.permissionsShown),
            seenFeatureGuides = prefs.getStringSet("seenFeatureGuides", null)?.toSet().orEmpty(),
            skippedFeatureGuides = prefs.getStringSet("skippedFeatureGuides", null)?.toSet().orEmpty(),
            mascot = MascotKind.entries.firstOrNull { it.name == prefs.getString("mascot", null) }
                ?: MascotKind.entries.firstOrNull { it.name.equals(prefs.getString("mateId", null), ignoreCase = true) },
            themeMode = AppThemeMode.entries.firstOrNull { it.name == prefs.getString("themeMode", null) }
                ?: base.themeMode,
        )
    }
}
