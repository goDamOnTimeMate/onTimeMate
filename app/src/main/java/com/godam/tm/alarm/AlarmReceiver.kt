package com.godam.tm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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
                    SNOOZE -> services.alerts.snooze(id, day)
                    COMPLETE -> services.alerts.complete(id, day)
                    NUDGE -> {
                        // 그사이 출발 완료나 다시 알림을 눌렀다면 토큰이나 상태가 바뀌어 있다.
                        services.alerts.restore()
                        val entry = services.alerts.state.value.entries.find { it.scheduleId == id && it.day == day }
                        if (entry?.token == token && entry.phase == AlarmPhase.DELIVERED) app.alarmDelivery.nudge(id)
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
    }
}

/** 재부팅이나 시간대 변경 뒤에는 AlarmManager 예약이 사라지므로 저장된 기록으로 다시 건다. */
class RestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val services = (context.applicationContext as TmApplication).localSchedules
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                if (intent.action == Intent.ACTION_BOOT_COMPLETED) services.restoreAfterBoot() else services.alerts.restore()
            } finally { pending.finish() }
        }
    }
}
