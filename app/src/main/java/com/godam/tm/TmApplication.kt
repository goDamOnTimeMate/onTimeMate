package com.godam.tm

import android.app.Application
import com.godam.tm.alarm.SystemAlarmDelivery
import com.godam.tm.data.LocalScheduleServices
import com.godam.tm.data.ScheduleDatabase
import com.godam.tm.data.SharedPreferenceStore
import java.time.Clock

class TmApplication : Application() {
    val clock: Clock = Clock.systemDefaultZone()
    val preferences by lazy { SharedPreferenceStore(this) }
    internal val alarmDelivery by lazy { SystemAlarmDelivery(this, preferences) }
    internal val localSchedules by lazy {
        val name = if (BuildConfig.DEBUG) "local-schedules.db" else BuildConfig.DATABASE_NAME
        LocalScheduleServices(ScheduleDatabase(this, name), clock, alarmDelivery)
    }
}
