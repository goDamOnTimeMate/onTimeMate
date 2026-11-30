package com.godam.tm.alarm

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import com.godam.tm.MainActivity
import com.godam.tm.R
import com.godam.tm.data.SharedPreferenceStore
import com.godam.tm.domain.*
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * DepartureAlarms가 정한 예약을 실제 AlarmManager와 알림으로 옮긴다.
 * 일정 ID별 출발 예약과 보이는 알림을 각각 교체한다.
 */
class SystemAlarmDelivery(context: Context, private val settings: SharedPreferenceStore) : AlarmDelivery {
    private val app = context.applicationContext
    private val alarms = app.getSystemService(AlarmManager::class.java)
    private val notifications = app.getSystemService(NotificationManager::class.java)

    init { createChannel() }

    override fun access(): AlarmAccess {
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        val channelEnabled = notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
        return AlarmAccess(notifications.areNotificationsEnabled() && channelEnabled && settings.now().alertsEnabled, exact)
    }

    override fun replace(alarm: DepartureAlarm) {
        check(access().allowed)
        val fire = AlarmReceiver.intent(app, AlarmReceiver.FIRE, alarm.scheduleId, alarm.day, alarm.token)
        val show = PendingIntent.getActivity(app, alarm.scheduleId.hashCode(), AlarmActivity.intent(app, alarm.scheduleId, alarm.day),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(alarm.trigger.toEpochMilli(), show), broadcast(fire, alarm.scheduleId))
    }

    override fun cancel(scheduleId: String) = cancelBroadcast(scheduleId, AlarmReceiver.FIRE)

    override fun dismiss(scheduleId: String) {
        AlarmRingingService.stopSchedule(scheduleId)
        cancelBroadcast(scheduleId, AlarmReceiver.NUDGE)
        notifications.cancel(scheduleId, NOTIFICATION_ID)
    }

    private fun cancelBroadcast(scheduleId: String, action: String) {
        val intent = Intent(app, AlarmReceiver::class.java).setAction(action)
        PendingIntent.getBroadcast(app, requestCode(scheduleId, action), intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            ?.let { alarms.cancel(it); it.cancel() }
    }

    override fun dismissOccurrence(alarm: DepartureAlarm) {
        if (activeNotification(alarm.scheduleId, alarm.token) != null) dismiss(alarm.scheduleId)
    }

    override fun show(schedule: Schedule, alarm: DepartureAlarm, preparation: PreparationSummary, onlyIfVisible: Boolean) {
        if (onlyIfVisible && activeNotification(schedule.id, alarm.token) == null) return
        val preferences = settings.now()
        val zone = ZoneId.systemDefault()
        val arrive = DateTimeFormatter.ofPattern("HH:mm").format(arrivalAt(alarm.day, schedule.startMinute, zone).atZone(zone))
        val open = PendingIntent.getActivity(app, schedule.id.hashCode(), AlarmActivity.intent(app, schedule.id, alarm.day),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val detail = PendingIntent.getActivity(app, schedule.id.hashCode() + 1, Intent(app, MainActivity::class.java)
            .setData(Uri.Builder().scheme(app.packageName).authority("alarm-detail")
                .appendPath(schedule.id).appendPath(alarm.day.toString()).build())
            .putExtra("scheduleId", schedule.id).putExtra("day", alarm.day.toString())
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val snooze = broadcast(AlarmReceiver.intent(app, AlarmReceiver.SNOOZE, schedule.id, alarm.day, alarm.token), schedule.id, AlarmReceiver.SNOOZE)
        val done = broadcast(AlarmReceiver.intent(app, AlarmReceiver.COMPLETE, schedule.id, alarm.day, alarm.token), schedule.id, AlarmReceiver.COMPLETE)
        val body = buildString {
            append("${schedule.title} · $arrive 도착")
            if (schedule.location.isNotBlank()) append(" (${schedule.location})")
            append("\n").append(preparation.label)
        }
        val notification = Notification.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(preferences.notificationTone.title)
            .setContentText(body.lineSequence().first())
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(detail)
            .setFullScreenIntent(open, true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(onlyIfVisible)
            .addExtras(Bundle().apply { putString(ALARM_TOKEN, alarm.token) })
            .addAction(Notification.Action.Builder(null, "5분 후 알림", snooze).build())
            .addAction(Notification.Action.Builder(null, "지금 출발했어요", done).build())
            .build()
        notifications.notify(schedule.id, NOTIFICATION_ID, notification)
        if (!onlyIfVisible) {
            if (preferences.remindAgain) remindLater(schedule.id, alarm)
            if (preferences.continuousRinging) AlarmRingingService.ring(app, schedule, alarm)
        }
    }

    /** 알림을 눌러 보지 않았다면 5분 뒤 같은 알림을 소리와 함께 다시 띄운다. */
    fun nudge(scheduleId: String, token: String) {
        if (!settings.now().remindAgain || !access().allowed) return
        val active = activeNotification(scheduleId, token) ?: return
        val again = Notification.Builder.recoverBuilder(app, active).setOnlyAlertOnce(false).build()
        notifications.notify(scheduleId, NOTIFICATION_ID, again)
    }

    private fun activeNotification(scheduleId: String, token: String): Notification? =
        notifications.activeNotifications.find {
            it.tag == scheduleId && it.id == NOTIFICATION_ID && it.notification.extras.getString(ALARM_TOKEN) == token
        }?.notification

    private fun remindLater(scheduleId: String, alarm: DepartureAlarm) {
        val intent = AlarmReceiver.intent(app, AlarmReceiver.NUDGE, scheduleId, alarm.day, alarm.token)
        val at = System.currentTimeMillis() + 5 * 60_000L
        try { alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, broadcast(intent, scheduleId, AlarmReceiver.NUDGE)) }
        catch (_: SecurityException) { alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, broadcast(intent, scheduleId, AlarmReceiver.NUDGE)) }
    }

    private fun broadcast(intent: Intent, scheduleId: String, action: String = intent.action.orEmpty()) =
        PendingIntent.getBroadcast(app, requestCode(scheduleId, action), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun requestCode(scheduleId: String, action: String) = 31 * scheduleId.hashCode() + action.hashCode()

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL, "출발 알림", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "준비를 시작하고 출발할 시각을 알려 줘요."
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
        }
        notifications.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL = "departure"
        const val NOTIFICATION_ID = 1
        private const val ALARM_TOKEN = "departureAlarmToken"
    }
}
