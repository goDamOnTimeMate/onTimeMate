package com.godam.tm.data

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.godam.tm.domain.DepartureAlarms
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Clock

private fun alerts(context: Context): DepartureAlarms {
    val access = DatabaseAccess(ScheduleDatabase(context.applicationContext))
    return DepartureAlarms(SqliteSchedules(access), SqliteAlarms(access),
        AndroidAlarmDelivery(context.applicationContext), Clock.systemDefaultZone(), SqlitePreparations(access))
}

class DepartureAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "${context.packageName}.DEPARTURE") return
        val id = intent.getStringExtra("scheduleId") ?: return
        val token = intent.getStringExtra("token") ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { alerts(context).deliver(id, token) }
            catch (error: Exception) { Log.e("DepartureAlarm", "Delivery failed", error) }
            finally { pending.finish() }
        }
    }
}

class RestoreAlarmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
                AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { alerts(context).restoreAfterBoot() }
            catch (error: Exception) { Log.e("DepartureAlarm", "Restore failed", error) }
            finally { pending.finish() }
        }
    }
}
