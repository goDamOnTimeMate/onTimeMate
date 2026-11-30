package com.godam.tm

import android.app.Application
import com.godam.tm.alarm.SystemAlarmDelivery
import com.godam.tm.data.HttpsSuggestionSender
import com.godam.tm.data.LocalScheduleServices
import com.godam.tm.data.AndroidNetworkStatus
import com.godam.tm.data.RelayTravelTimeSource
import com.godam.tm.domain.RefreshNextDeparture
import com.godam.tm.domain.TravelTimeService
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
    internal val network by lazy { AndroidNetworkStatus(this) }
    internal val travel by lazy {
        TravelTimeService(RelayTravelTimeSource(BuildConfig.TM_RELAY_URL), localSchedules.estimates, clock)
    }
    internal val departureRefresh by lazy { RefreshNextDeparture(localSchedules.schedules, travel, clock) }
}
