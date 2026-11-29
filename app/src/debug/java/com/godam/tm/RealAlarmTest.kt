package com.godam.tm

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.godam.tm.data.AndroidAlarmDelivery
import com.godam.tm.demo.DemoData
import com.godam.tm.domain.DepartureAlarm
import com.godam.tm.domain.PreparationSummary
import java.time.Instant
import java.time.LocalDate

internal const val REAL_ALARM_TEST_ID = "real-alarm-test"

/** Debug-only hardware check; it does not change demo schedules or their fake alarm state. */
@Composable
internal fun RealAlarmTestButton() {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }
    fun reserve() {
        val alarms = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= 31 && !alarms.canScheduleExactAlarms()) {
            message = "정확한 알람 권한을 허용한 뒤 다시 눌러주세요."
            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
            })
            return
        }
        val intent = Intent(context, RealAlarmTestReceiver::class.java).setAction("${context.packageName}.REAL_ALARM_TEST")
        val pending = PendingIntent.getBroadcast(context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val trigger = System.currentTimeMillis() + 15_000
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(trigger, open), pending)
        message = "15초 뒤 실제 Android 알림이 울립니다."
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) reserve() else message = "알림 권한을 허용해야 소리를 확인할 수 있습니다."
    }
    Button(onClick = {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else reserve()
    }) { Text("실제 알림 테스트 · 15초") }
    if (message.isNotEmpty()) Text(message)
}

class RealAlarmTestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "${context.packageName}.REAL_ALARM_TEST") return
        val now = Instant.now()
        val schedule = DemoData.schedule.copy(id = REAL_ALARM_TEST_ID, title = "출발 알림 테스트", date = LocalDate.now())
        AndroidAlarmDelivery(context).show(schedule,
            DepartureAlarm(schedule.id, schedule.date, now, now), PreparationSummary(0))
    }
}
