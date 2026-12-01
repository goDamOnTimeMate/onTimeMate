package com.godam.tm.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.godam.tm.DetailLink
import com.godam.tm.TmApplication
import com.godam.tm.data.GeocoderPlaceSearch
import com.godam.tm.scheduleDetailLink
import com.godam.tm.ui.TmTheme

/** 하단 탭 앱의 진입점. 알림에서 들어오면 해당 일정 상세를 바로 연다. */
open class AppActivity : ComponentActivity() {
    private val model by viewModels<AppModel> {
        viewModelFactory {
            initializer {
                val app = application as TmApplication
                AppModel(app.localSchedules, app.preferences, GeocoderPlaceSearch(app), app.clock,
                    app.travel, app.network, app.departureRefresh, app.suggestionSender)
            }
        }
    }
    private var link by mutableStateOf<DetailLink?>(null)

    @Composable
    protected open fun PermissionTools() = Unit

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) link = intent.scheduleDetailLink()
        setContent {
            TmTheme {
                val lightBars = MaterialTheme.colorScheme.background.luminance() > 0.5f
                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = lightBars
                    controller.isAppearanceLightNavigationBars = lightBars
                }
                AppShell(model, link, consumeLink = { link = null }, permissionTools = { PermissionTools() })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.scheduleDetailLink()?.let { link = it }
    }

    override fun onResume() {
        super.onResume()
        // 알람 화면에서 체크한 준비물, 설정 앱에서 바꾼 알림 권한을 반영한다.
        model.refresh()
    }
}
