package com.godam.tm

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import com.godam.tm.data.*
import com.godam.tm.domain.DepartureAlarms
import com.godam.tm.ui.TmTheme
import java.time.Clock

class MainActivity : ComponentActivity() {
    private var openedId by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openedId = intent.getStringExtra("scheduleId")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openedId = intent.getStringExtra("scheduleId")
        val access = DatabaseAccess(ScheduleDatabase(this))
        val alerts = DepartureAlarms(SqliteSchedules(access), SqliteAlarms(access),
            AndroidAlarmDelivery(this), Clock.systemDefaultZone(), SqlitePreparations(access))
        setContent { TmTheme { LiveAlarmScreen(alerts, openedId) { openedId = null } } }
    }
}
