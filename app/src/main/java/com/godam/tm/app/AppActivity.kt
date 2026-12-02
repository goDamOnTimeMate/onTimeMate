package com.godam.tm.app

import android.content.Intent
import android.os.Build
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.godam.tm.DetailLink
import com.godam.tm.R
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
    private var systemSplashExited by mutableStateOf(Build.VERSION.SDK_INT < 31)

    @Composable
    protected open fun PermissionTools() = Unit

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_OnTimeMate)
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 31) {
            splashScreen.setOnExitAnimationListener {
                it.remove()
                systemSplashExited = true
            }
        }
        enableEdgeToEdge()
        if (savedInstanceState == null) link = intent.scheduleDetailLink()
        val showStartup = savedInstanceState == null && link == null
        val appModel = model
        setContent {
            TmTheme {
                var motionFinished by remember { mutableStateOf(!showStartup) }
                val showingSplash = showStartup && (!motionFinished || !appModel.startupReady)
                val lightBars = !showingSplash && MaterialTheme.colorScheme.background.luminance() > 0.5f
                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = lightBars
                    controller.isAppearanceLightNavigationBars = lightBars
                }
                if (showingSplash) {
                    StartupSplash(
                        playMotion = !motionFinished,
                        systemSplashExited = systemSplashExited,
                        onMotionFinished = { motionFinished = true },
                    )
                } else {
                    AppShell(appModel, link, consumeLink = { link = null }, permissionTools = { PermissionTools() })
                }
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
