package com.godam.tm

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.godam.tm.data.ScheduleDatabase
import com.godam.tm.data.localScheduleServices
import com.godam.tm.ui.*
import java.time.Clock
import java.time.LocalDate

class TmApplication : Application() {
    val clock: Clock = Clock.systemDefaultZone()
    internal val localSchedules by lazy {
        val name = if (BuildConfig.DEBUG) "local-schedules.db" else BuildConfig.DATABASE_NAME
        localScheduleServices(ScheduleDatabase(this, name), clock)
    }
}

open class LocalScheduleActivity : ComponentActivity() {
    private val model by viewModels<LocalScheduleModel> {
        viewModelFactory {
            initializer {
                val app = application as TmApplication
                LocalScheduleModel(app.localSchedules, createSavedStateHandle(), LocalDate.now(app.clock))
            }
        }
    }

    private fun openLink(intent: Intent, warm: Boolean) {
        val id = intent.getStringExtra("scheduleId") ?: return
        val day = intent.getStringExtra("day")?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return
        if (day.year !in 1900..2100) return
        if (warm) model.showLinkedOccurrence(id, day) else model.open(id, day)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) openLink(intent, warm = false)
        setContent { TmTheme { LocalScheduleScreen(model) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openLink(intent, warm = true)
    }
}
