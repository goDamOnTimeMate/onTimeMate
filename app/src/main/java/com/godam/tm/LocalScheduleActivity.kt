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
                LocalScheduleModel(services.schedules, services.scheduleRows, services.alerts, createSavedStateHandle(),
                    LocalDate.now(app.clock), services::setOccurrenceTime)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) intent.scheduleDetailLink()?.let { model.openNotification(it, coldStart = true) }
        val favorites = (application as TmApplication).localSchedules.favorites
        setContent { TmTheme { LocalScheduleScreen(model, favorites::load) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.scheduleDetailLink()?.let { model.openNotification(it, coldStart = false) }
    }
}
