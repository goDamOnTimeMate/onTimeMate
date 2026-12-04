package com.godam.tm.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.content.ContextCompat
import com.godam.tm.R
import com.godam.tm.TmApplication
import com.godam.tm.domain.DepartureAlarm
import com.godam.tm.domain.AlarmSoundMode
import com.godam.tm.domain.Schedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

internal enum class AlarmOutput { NONE, VIBRATE, SOUND }

internal fun alarmOutput(mode: AlarmSoundMode, ringerMode: Int): AlarmOutput = when {
    mode == AlarmSoundMode.PLAY_ALARM -> AlarmOutput.SOUND
    ringerMode == AudioManager.RINGER_MODE_SILENT -> AlarmOutput.NONE
    ringerMode == AudioManager.RINGER_MODE_VIBRATE -> AlarmOutput.VIBRATE
    else -> AlarmOutput.SOUND
}

/** PR #5의 연속 울림. 앱의 알림 회차와 같은 토큰으로 재생을 종료한다. */
internal class AlarmRingingService : Service() {
    data class RingingAlarm(val scheduleId: String, val day: LocalDate, val token: String, val title: String)

    private val scope = CoroutineScope(Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var vibrating = false
    private var playing: RingingAlarm? = null
    private var latestStartId = 0
    private val timeout = Runnable { playing?.let { silence(it.token) } }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "연속 알람 재생", NotificationManager.IMPORTANCE_LOW),
        )
        scope.launch {
            ringing.collect { requested ->
                if (requested == null && latestStartId != 0) {
                    releasePlayer()
                    stopSelfResult(latestStartId)
                }
            }
        }
        scope.launch {
            (application as TmApplication).preferences.state.collect { preferences ->
                if (!preferences.alertsEnabled || !preferences.continuousRinging) requested.value = null
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        if (intent?.action == ACTION_SILENCE) {
            intent.getStringExtra(EXTRA_TOKEN)?.let(::silence)
            if (ringing.value == null) stopSelfResult(startId)
            return START_NOT_STICKY
        }

        val alarm = ringing.value
        // 알람을 바로 완료했더라도 이미 요청한 foreground 시작을 먼저 마친다.
        try {
            val notification = ongoingNotification(alarm)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not enter alarm playback foreground mode", error)
            alarm?.let { silence(it.token) }
            releasePlayer()
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        if (alarm == null) stopSelfResult(startId)
        else if (alarm.token != playing?.token) startPlayer(alarm)
        return START_NOT_STICKY
    }

    private fun startPlayer(alarm: RingingAlarm) {
        releasePlayer()
        playing = alarm
        when (alarmOutput((application as TmApplication).preferences.now().alarmSoundMode,
            getSystemService(AudioManager::class.java).ringerMode)) {
            AlarmOutput.NONE -> { silence(alarm.token); return }
            AlarmOutput.VIBRATE -> { startVibration(alarm); return }
            AlarmOutput.SOUND -> Unit
        }
        try {
            val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            val media = MediaPlayer()
            player = media
            media.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            media.setDataSource(this, sound)
            media.isLooping = true
            media.setOnPreparedListener { ready ->
                if (player === ready && ringing.value?.token == alarm.token) {
                    runCatching { ready.start() }.onFailure {
                        Log.w(TAG, "Could not play the alarm sound", it)
                        silence(alarm.token)
                    }
                }
            }
            media.setOnErrorListener { _, what, extra ->
                Log.w(TAG, "Alarm player error: $what/$extra")
                silence(alarm.token)
                true
            }
            media.prepareAsync()
            handler.postDelayed(timeout, MAX_RING_MILLIS)
        } catch (error: Exception) {
            Log.w(TAG, "Alarm sound unavailable", error)
            silence(alarm.token)
            releasePlayer()
        }
    }

    private fun startVibration(alarm: RingingAlarm) {
        try {
            val vibrator = getSystemService(Vibrator::class.java)
            if (!vibrator.hasVibrator()) { silence(alarm.token); return }
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 650, 350), 0)
            if (Build.VERSION.SDK_INT >= 33) {
                vibrator.vibrate(effect, VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_ALARM).build())
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            }
            vibrating = true
            handler.postDelayed(timeout, MAX_RING_MILLIS)
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not vibrate for alarm", error)
            silence(alarm.token)
        }
    }

    private fun releasePlayer() {
        handler.removeCallbacks(timeout)
        player?.release()
        player = null
        if (vibrating) getSystemService(Vibrator::class.java).cancel()
        vibrating = false
        playing = null
    }

    private fun ongoingNotification(alarm: RingingAlarm?): Notification {
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("준비 알람 울리는 중")
            .setVisibility(Notification.VISIBILITY_SECRET)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (alarm != null) {
            val open = PendingIntent.getActivity(this, alarm.scheduleId.hashCode() + 1,
                AlarmActivity.intent(this, alarm.scheduleId, alarm.day, fullScreen = false), PENDING_FLAGS)
            val stop = Intent(this, AlarmRingingService::class.java).setAction(ACTION_SILENCE)
                .setData(Uri.Builder().scheme(packageName).authority("silence-alarm").appendPath(alarm.token).build())
                .putExtra(EXTRA_TOKEN, alarm.token)
            val stopAction = PendingIntent.getService(this, 0, stop, PENDING_FLAGS)
            builder.setContentText(alarm.title).setContentIntent(open)
                .addAction(Notification.Action.Builder(null, "알람 멈추기", stopAction).build())
        }
        return builder.build()
    }

    override fun onDestroy() {
        scope.cancel()
        playing?.let { silence(it.token) }
        releasePlayer()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AlarmRingingService"
        private const val CHANNEL = "departure_ringing"
        private const val NOTIFICATION_ID = 2
        private const val MAX_RING_MILLIS = 10 * 60_000L
        private const val ACTION_SILENCE = "com.godam.tm.alarm.SILENCE"
        private const val EXTRA_TOKEN = "token"
        private const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        private val requested = MutableStateFlow<RingingAlarm?>(null)
        val ringing = requested.asStateFlow()

        fun ring(context: Context, schedule: Schedule, alarm: DepartureAlarm) {
            val preferences = (context.applicationContext as TmApplication).preferences.now()
            if (alarmOutput(preferences.alarmSoundMode,
                context.getSystemService(AudioManager::class.java).ringerMode) == AlarmOutput.NONE) return
            val next = RingingAlarm(schedule.id, alarm.day, alarm.token, schedule.title)
            val previous = requested.getAndUpdate { next }
            try {
                ContextCompat.startForegroundService(context, Intent(context, AlarmRingingService::class.java))
            } catch (error: RuntimeException) {
                requested.compareAndSet(next, previous)
                Log.w(TAG, "Could not start alarm playback", error)
            }
        }

        fun stopSchedule(scheduleId: String) = requested.update { it?.takeUnless { alarm -> alarm.scheduleId == scheduleId } }

        fun silence(token: String) = requested.update { it?.takeUnless { alarm -> alarm.token == token } }
    }
}
