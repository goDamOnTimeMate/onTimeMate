package com.godam.tm

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.godam.tm.ui.*
import java.time.LocalDate

open class LocalScheduleActivity : ComponentActivity() {
    private val model by viewModels<LocalScheduleModel> {
        viewModelFactory {
            initializer {
                val app = application as TmApplication
                val services = app.localSchedules
                LocalScheduleModel(services.schedules, services.scheduleRows, services.alerts, createSavedStateHandle(), LocalDate.now(app.clock))
            }
        }
    }

    private fun openLink(intent: Intent, warm: Boolean) {
        val (id, day) = intent.scheduleDetailLink() ?: return
        if (day.year !in 1900..2100) return
        if (warm) model.showLinkedOccurrence(id, day) else model.open(id, day)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) openLink(intent, warm = false)
        val favorites = (application as TmApplication).localSchedules.favorites
        setContent { TmTheme { LocalScheduleScreen(model, favorites::load) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openLink(intent, warm = true)
    }
}
