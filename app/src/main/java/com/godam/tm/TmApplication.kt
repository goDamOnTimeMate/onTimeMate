package com.godam.tm

import android.app.Application
import com.godam.tm.alarm.SystemAlarmDelivery
import com.godam.tm.data.HttpsSuggestionSender
import com.godam.tm.data.LocalScheduleServices
import com.godam.tm.data.ScheduleDatabase
import com.godam.tm.data.SharedPreferenceStore
import java.net.URI
import java.time.Clock

class TmApplication : Application() {
    val clock: Clock = DeviceZoneClock()
    val preferences by lazy { SharedPreferenceStore(this) }
    internal val suggestionSender by lazy {
        BuildConfig.SUGGESTION_URL.takeIf { it.isNotBlank() }?.let { HttpsSuggestionSender(URI(it).toURL()) }
    }
    internal val alarmDelivery by lazy { SystemAlarmDelivery(this, preferences) }
    internal val localSchedules by lazy {
        val name = if (BuildConfig.DEBUG) "local-schedules.db" else BuildConfig.DATABASE_NAME
        LocalScheduleServices(ScheduleDatabase(this, name), clock, alarmDelivery)
    }
}
