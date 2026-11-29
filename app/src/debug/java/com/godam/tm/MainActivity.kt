package com.godam.tm

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.godam.tm.demo.DemoGraph
import com.godam.tm.demo.DemoScenario
import com.godam.tm.demo.MemoryPreferences
import com.godam.tm.data.LocalPreferences
import androidx.compose.runtime.*
import com.godam.tm.ui.TmTheme
import java.time.LocalDate

internal data class DetailLink(val id: String, val date: LocalDate)
class MainActivity : ComponentActivity() {
    private val model by viewModels<SkeletonModel> {
        viewModelFactory {
            initializer {
                val scenario = DemoScenario.entries.find { it.name == intent.getStringExtra("scenario") }
                    ?: DemoScenario.NORMAL
                val preferences = if (intent.hasExtra("scenario")) MemoryPreferences()
                    else LocalPreferences(applicationContext)
                SkeletonModel(DemoGraph(scenario = scenario, preferences = preferences))
            }
        }
    }
    private var link by mutableStateOf<DetailLink?>(null)
    private fun readLink(intent: Intent): DetailLink? {
        val id = intent.getStringExtra("scheduleId") ?: return null
        val date = intent.getStringExtra("day") ?: return null
        return runCatching { DetailLink(id, LocalDate.parse(date)) }.getOrNull()
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        link = readLink(intent)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) link = readLink(intent)
        setContent { TmTheme { SkeletonShell(model, link, { link = null }, ::finish) } }
    }
}

