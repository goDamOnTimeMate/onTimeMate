package com.godam.tm

import androidx.compose.runtime.Composable
import com.godam.tm.app.AppActivity

class MainActivity : AppActivity() {
    @Composable
    override fun PermissionTools() = RealAlarmCheck()
}
