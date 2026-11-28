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
import androidx.compose.runtime.*
import com.godam.tm.ui.TmTheme

/** 팀 역할별 모의 데이터 화면. 개발용 빌드에서 마이 탭으로 들어간다. */
class DemoActivity : ComponentActivity() {
    private val model by viewModels<SkeletonModel> {
        viewModelFactory {
            initializer {
                val scenario = DemoScenario.entries.find { it.name == intent.getStringExtra("scenario") }
                    ?: DemoScenario.NORMAL
                SkeletonModel(DemoGraph(scenario = scenario))
            }
        }
    }
    private var link by mutableStateOf<DetailLink?>(null)
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        link = intent.scheduleDetailLink()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) link = intent.scheduleDetailLink()
        setContent { TmTheme { SkeletonShell(model, link, { link = null }, ::finish) } }
    }
}

