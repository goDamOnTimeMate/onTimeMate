package com.godam.tm.data

import android.content.Context
import com.godam.tm.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/** 설정은 양이 적어서 SharedPreferences 하나에 둔다. 화면은 [state]를 구독한다. */
class SharedPreferenceStore(context: Context, name: String = "settings") : PreferencesStore {
    private val prefs = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)
    private val current = MutableStateFlow(read())
    private val writes = Mutex()
    val state: StateFlow<UserPreferences> = current

    /** 알림 리시버처럼 코루틴 밖에서 바로 읽어야 하는 곳에서 쓴다. */
    fun now(): UserPreferences = current.value

    override suspend fun load(): UserPreferences = current.value

    override suspend fun save(value: UserPreferences): Unit = writes.withLock {
        withContext(Dispatchers.IO) {
            prefs.edit()
                .putInt("prepare", value.departure.preparationMinutes)
                .putString("mode", value.departure.mode.name)
                .putString("tone", value.notificationTone.name)
                .putString("nickname", value.nickname)
                .putString("origin", value.origin.takeIf { it.text.isNotBlank() }?.toJson()?.toString())
                .putBoolean("alerts", value.alertsEnabled)
                .putBoolean("remind", value.remindAgain)
                .putBoolean("continuousRinging", value.continuousRinging)
                .putBoolean("sunday", value.weekStartsOnSunday)
                .putBoolean("permissionsShown", value.permissionsShown)
                .commit()
        }
        current.value = value.copy(mascot = current.value.mascot)
    }

    /** 유효한 선택값 하나가 초기 설정 완료 상태도 나타낸다. */
    internal suspend fun saveMascot(kind: MascotKind?): Unit = writes.withLock {
        withContext(Dispatchers.IO) {
            check(prefs.edit().putString("mascot", kind?.name).commit()) { "Mascot settings write failed" }
        }
        current.value = current.value.copy(mascot = kind)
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
            weekStartsOnSunday = prefs.getBoolean("sunday", base.weekStartsOnSunday),
            permissionsShown = prefs.getBoolean("permissionsShown", base.permissionsShown),
            mascot = MascotKind.entries.find { it.name == prefs.getString("mascot", null) },
        )
    }
}
