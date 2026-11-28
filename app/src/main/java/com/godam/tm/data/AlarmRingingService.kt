package com.godam.tm.data

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log

/** Plays the alarm stream while the app is backgrounded; the OS notification remains actionable. */
class AlarmRingingService : Service() {
    private var player: MediaPlayer? = null
    private var activeId: String? = null
    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getStringExtra(EXTRA_ID) ?: return START_NOT_STICKY
        if (intent.action == ACTION_STOP) {
            if (id == activeId) stopSelf()
            return START_NOT_STICKY
        }
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "출발 알람"
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, AlarmRingingActivity::class.java).putExtra("scheduleId", id)
                .putExtra("day", intent.getStringExtra(EXTRA_DAY))
                .putExtra("title", title)
                .putExtra("departure", intent.getLongExtra(EXTRA_DEPARTURE, System.currentTimeMillis()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, id.hashCode(),
            Intent(this, AlarmRingingService::class.java).setAction(ACTION_STOP).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notice = Notification.Builder(this, AndroidAlarmDelivery.CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("출발 알람 울리는 중")
            .setContentText(title)
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "알람 끄기", stop)
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(FOREGROUND_ID, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(FOREGROUND_ID, notice)
        activeId = id
        ringingId = id
        player?.release()
        player = try {
            MediaPlayer().apply {
                val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                setDataSource(this@AlarmRingingService, sound)
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                isLooping = true
                prepare()
                start()
            }
        } catch (error: Exception) {
            Log.e("DepartureAlarm", "Alarm sound unavailable", error)
            null
        }
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, 10 * 60_000L)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        player?.release()
        player = null
        activeId = null
        ringingId = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.godam.tm.STOP_RINGING"
        const val EXTRA_ID = "scheduleId"
        const val EXTRA_DAY = "day"
        const val EXTRA_TITLE = "title"
        const val EXTRA_DEPARTURE = "departure"
        private const val FOREGROUND_ID = 2
        @Volatile private var ringingId: String? = null

        fun stop(context: android.content.Context, id: String) {
            if (ringingId == id) context.stopService(Intent(context, AlarmRingingService::class.java))
        }
    }
}
