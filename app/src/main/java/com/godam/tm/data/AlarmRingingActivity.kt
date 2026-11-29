package com.godam.tm.data

import android.os.Bundle
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.godam.tm.domain.DepartureAlarms
import com.godam.tm.ui.TmTheme
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Full-screen alarm controls shown over the lock screen when Android permits it. */
class AlarmRingingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        val id = intent.getStringExtra("scheduleId") ?: run { finish(); return }
        val day = runCatching { LocalDate.parse(intent.getStringExtra("day")) }.getOrNull()
        val title = intent.getStringExtra("title") ?: "출발 알람"
        val departure = Instant.ofEpochMilli(intent.getLongExtra("departure", System.currentTimeMillis()))
        val access = DatabaseAccess(ScheduleDatabase(this))
        val alerts = DepartureAlarms(SqliteSchedules(access), SqliteAlarms(access),
            AndroidAlarmDelivery(this), Clock.systemDefaultZone(), SqlitePreparations(access))
        var canSnooze by mutableStateOf(false)
        lifecycleScope.launch { canSnooze = day != null && alerts.load().any { it.id == id } }
        fun act(snooze: Boolean) {
            lifecycleScope.launch {
                try {
                    if (day != null && alerts.load().any { it.id == id }) {
                        if (snooze) alerts.snooze(id, day) else alerts.complete(id, day)
                    }
                } finally {
                    AlarmRingingService.stop(this@AlarmRingingActivity, id)
                    finish()
                }
            }
        }
        setContent {
            TmTheme {
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                    Text(DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(departure),
                        style = MaterialTheme.typography.displayLarge)
                    Spacer(Modifier.height(12.dp))
                    Text("출발할 시간이에요!", style = MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.height(16.dp))
                    Text(title, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(32.dp))
                    Button({ act(false) }, modifier = Modifier.fillMaxWidth()) { Text("지금 출발할게요") }
                    Spacer(Modifier.height(12.dp))
                    if (canSnooze) OutlinedButton({ act(true) }, modifier = Modifier.fillMaxWidth()) { Text("5분 재알림") }
                    TextButton({ AlarmRingingService.stop(this@AlarmRingingActivity, id); finish() }) { Text("알람 끄기") }
                }
            }
        }
    }
}
