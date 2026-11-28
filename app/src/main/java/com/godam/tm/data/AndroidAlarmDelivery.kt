package com.godam.tm.data

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.godam.tm.MainActivity
import com.godam.tm.domain.*
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Keeps one OS alarm and one notification per schedule. The database token guards stale broadcasts. */
class AndroidAlarmDelivery(private val context: Context) : AlarmDelivery {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    init {
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, "출발 알림", NotificationManager.IMPORTANCE_HIGH).apply {
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(true)
        })
    }

    override fun access() = AlarmAccess(
        notifications.areNotificationsEnabled() && notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE,
        Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms(),
    )

    private fun alarmIntent(id: String) = Intent(context, DepartureAlarmReceiver::class.java)
        .setAction("${context.packageName}.DEPARTURE")
        .setData(Uri.parse("${context.packageName}://alarm/${Uri.encode(id)}"))

    private fun openIntent(id: String, day: LocalDate) = PendingIntent.getActivity(context, 0,
        Intent(context, MainActivity::class.java)
            .setAction("${context.packageName}.OPEN_DEPARTURE")
            .setData(Uri.parse("${context.packageName}://detail/${Uri.encode(id)}/$day"))
            .putExtra("scheduleId", id).putExtra("day", day.toString())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun ringingIntent(schedule: Schedule, alarm: DepartureAlarm) = PendingIntent.getActivity(context, 0,
        Intent(context, AlarmRingingActivity::class.java)
            .setData(Uri.parse("${context.packageName}://ring/${Uri.encode(schedule.id)}/${alarm.day}"))
            .putExtra("scheduleId", schedule.id).putExtra("day", alarm.day.toString())
            .putExtra("title", schedule.title)
            .putExtra("departure", alarm.departure.toEpochMilli())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    override fun replace(alarm: DepartureAlarm) {
        check(access().allowed)
        cancel(alarm.scheduleId)
        val pending = PendingIntent.getBroadcast(context, 0,
            alarmIntent(alarm.scheduleId).putExtra("scheduleId", alarm.scheduleId).putExtra("token", alarm.token),
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(
            maxOf(alarm.trigger.toEpochMilli(), System.currentTimeMillis() + 500),
            openIntent(alarm.scheduleId, alarm.day)), pending)
    }

    override fun cancel(scheduleId: String) {
        PendingIntent.getBroadcast(context, 0, alarmIntent(scheduleId),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let {
            alarms.cancel(it)
            it.cancel()
        }
    }

    override fun dismiss(scheduleId: String) {
        notifications.cancel(scheduleId, NOTIFICATION_ID)
        AlarmRingingService.stop(context, scheduleId)
    }

    override fun show(schedule: Schedule, alarm: DepartureAlarm, preparation: PreparationSummary, onlyIfVisible: Boolean) {
        check(access().allowed)
        val visible = notifications.activeNotifications.any {
            it.tag == schedule.id && it.notification.extras.getString("departureToken") == alarm.token
        }
        if (onlyIfVisible && !visible) return
        val departure = DateTimeFormatter.ofPattern("M월 d일 HH:mm")
            .withZone(ZoneId.systemDefault()).format(alarm.departure)
        val place = schedule.location.ifBlank { schedule.departure?.route?.destination?.text.orEmpty() }
        val travelMinutes = schedule.departure?.estimate?.seconds?.let { (it + 59) / 60 }
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("지금 출발할 시간이에요!")
            .setContentText("${schedule.title} · ${preparation.label}")
            .setStyle(Notification.BigTextStyle().bigText(
                "${schedule.title}${if (place.isBlank()) "" else " · $place"}\n" +
                    "권장 출발 $departure${travelMinutes?.let { " · 예상 이동 ${it}분" } ?: ""}\n${preparation.label}"))
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(ringingIntent(schedule, alarm))
            .setFullScreenIntent(ringingIntent(schedule, alarm), true)
            .setAutoCancel(true).setOnlyAlertOnce(visible)
            .addExtras(android.os.Bundle().apply { putString("departureToken", alarm.token) })
            .build()
        notifications.notify(schedule.id, NOTIFICATION_ID, notification)
        if (!onlyIfVisible) ContextCompat.startForegroundService(context,
            Intent(context, AlarmRingingService::class.java)
                .putExtra(AlarmRingingService.EXTRA_ID, schedule.id)
                .putExtra(AlarmRingingService.EXTRA_DAY, alarm.day.toString())
                .putExtra(AlarmRingingService.EXTRA_TITLE, schedule.title)
                .putExtra(AlarmRingingService.EXTRA_DEPARTURE, alarm.departure.toEpochMilli()))
    }

    companion object {
        const val CHANNEL = "departure_alarm_v2"
        private const val NOTIFICATION_ID = 1
    }
}
