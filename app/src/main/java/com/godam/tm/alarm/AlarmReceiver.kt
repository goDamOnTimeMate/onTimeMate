package com.godam.tm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.godam.tm.TmApplication
import com.godam.tm.domain.AlarmPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 예약한 알람이 울리거나 알림의 버튼을 눌렀을 때 들어온다. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val token = intent.getStringExtra(EXTRA_TOKEN) ?: return
        val day = intent.getStringExtra(EXTRA_DAY)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return
        val app = context.applicationContext as TmApplication
        val services = app.localSchedules
        val pending = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    FIRE -> services.deliver(id, token)
                    SNOOZE, COMPLETE -> services.actOnNotification(id, day, token, snooze = intent.action == SNOOZE)
                    NUDGE -> {
                        // 그사이 출발 완료나 다시 알림을 눌렀다면 토큰이나 상태가 바뀌어 있다.
                        services.alerts.restore()
                        val entry = services.alerts.state.value.entries.find { it.scheduleId == id && it.day == day }
                        if (entry?.token == token && entry.phase == AlarmPhase.DELIVERED) app.alarmDelivery.nudge(id, token)
                    }
                }
            } finally { pending.finish() }
        }
    }

    companion object {
        const val FIRE = "com.godam.tm.alarm.FIRE"
        const val SNOOZE = "com.godam.tm.alarm.SNOOZE"
        const val COMPLETE = "com.godam.tm.alarm.COMPLETE"
        const val NUDGE = "com.godam.tm.alarm.NUDGE"
        private const val EXTRA_ID = "scheduleId"
        private const val EXTRA_DAY = "day"
        private const val EXTRA_TOKEN = "token"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        fun intent(context: Context, action: String, id: String, day: LocalDate, token: String): Intent =
            Intent(context, AlarmReceiver::class.java).setAction(action)
                .putExtra(EXTRA_ID, id).putExtra(EXTRA_DAY, day.toString()).putExtra(EXTRA_TOKEN, token)
                .apply {
                    if (action == SNOOZE || action == COMPLETE) {
                        data = Uri.Builder().scheme(context.packageName).authority("alarm-action")
                            .appendPath(id).appendPath(day.toString()).appendPath(token).build()
                    }
                }
    }
}

/** 시스템 상태가 바뀌면 저장한 회차의 예약을 대조한다. */
class RestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val services = (context.applicationContext as TmApplication).localSchedules
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED -> services.restoreAfterBoot()
                    Intent.ACTION_TIMEZONE_CHANGED -> services.restoreAfterTimeZoneChange()
                    else -> services.alerts.restore()
                }
            } finally { pending.finish() }
        }
    }
}
