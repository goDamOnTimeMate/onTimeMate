package com.godam.tm.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.godam.tm.domain.AlarmDisplayMode

/** 기기에서 지금 허용된 상태. 설정 앱에 다녀올 때마다 다시 읽는다. */
private data class Grants(val notify: Boolean, val exact: Boolean, val fullScreen: Boolean) {
    fun sufficientFor(mode: AlarmDisplayMode) = notify && exact && (mode != AlarmDisplayMode.FULL_SCREEN || fullScreen)
}

private fun Context.grants(): Grants {
    val nm = getSystemService(NotificationManager::class.java)
    val am = getSystemService(AlarmManager::class.java)
    return Grants(
        notify = nm.areNotificationsEnabled(),
        exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms(),
        fullScreen = Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent(),
    )
}

/** 처음 실행할 때와 마이 → 실행 권한에서 보여 주는 권한 안내. */
@Composable
internal fun PermissionScreen(model: AppModel, nav: Navigator, tools: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs by model.prefs.collectAsState()
    var grants by remember { mutableStateOf(context.grants()) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) { grants = context.grants(); model.refreshAlerts() }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val askNotification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        grants = context.grants()
        model.refreshAlerts()
    }
    fun openSettings(action: String) {
        val intent = Intent(action, Uri.parse("package:${context.packageName}"))
        runCatching { context.startActivity(intent) }.onFailure {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
        }
    }
    fun finish() {
        model.updatePrefs { it.copy(permissionsShown = true) }
        nav.back()
    }

    Column(Modifier.fillMaxSize()) {
        PageBar("실행 권한", ::finish)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("늦지 않게 알려 드리려면\n아래 권한이 필요해요", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("위치나 연락처는 사용하지 않아요. 언제든 마이 → 실행 권한에서 바꿀 수 있어요.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            GrantCard(Icons.Filled.Notifications, "알림", "준비 시작과 출발 시각을 알림으로 보내요.", grants.notify) {
                if (Build.VERSION.SDK_INT >= 33) askNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
                else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }
            GrantCard(Icons.Filled.Refresh, "정확한 시각 알람", "절전 중에도 정해진 분에 정확히 울리게 해요.", grants.exact) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) openSettings(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            }
            GrantCard(Icons.Filled.Lock, "잠금화면 알람", "잠금 상태에서도 준비물 화면을 크게 띄워요.", grants.fullScreen) {
                if (Build.VERSION.SDK_INT >= 34) openSettings(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
            }
            tools()
        }
        Button(::finish, Modifier.fillMaxWidth().padding(20.dp).height(52.dp)) {
            Text(if (grants.sufficientFor(prefs.alarmDisplayMode)) "시작하기" else "나중에 할게요")
        }
    }
}

@Composable
private fun GrantCard(icon: ImageVector, title: String, detail: String, granted: Boolean, request: () -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            if (granted) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "$title 허용됨", tint = MaterialTheme.colorScheme.tertiary)
            } else {
                FilledTonalButton(request) { Text("허용") }
            }
        }
    }
}
