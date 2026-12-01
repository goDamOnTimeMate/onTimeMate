package com.godam.tm.app

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.godam.tm.BuildConfig
import com.godam.tm.domain.AlarmPhase

@Composable
internal fun MyScreen(model: AppModel, nav: Navigator, changeMate: () -> Unit = {}) {
    val prefs by model.prefs.collectAsState()
    val rows by model.rows.collectAsState()
    val alerts by model.alerts.collectAsState()
    val context = LocalContext.current
    val today = model.today()
    var renaming by rememberSaveable { mutableStateOf(false) }

    val week = (0L..6L).sumOf { rows.on(today.plusDays(it)).size }
    val openTasks = model.tasks.count { !it.completed }
    val departed = alerts.entries.count { it.phase == AlarmPhase.DEPARTED }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TabTitle("마이")
        Panel(Modifier.padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                    val mascot = prefs.mascot
                    if (mascot != null) MascotImage(mascot, MascotPose.WAVE, Modifier.size(52.dp))
                    else Text(prefs.nickname.take(1).ifBlank { "?" }, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(prefs.nickname, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("나의 대학생활 메이트", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton({ renaming = true }) { Text("이름 변경") }
            }
            HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row {
                Stat("7일 안 일정", "${week}개", Modifier.weight(1f))
                Stat("남은 할 일", "${openTasks}개", Modifier.weight(1f))
                Stat("제때 출발", "${departed}번", Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
        Panel(Modifier.padding(horizontal = 16.dp)) {
            MenuRow(null, "나의 메이트", prefs.mascot?.let { "${it.shape} · ${it.title}" },
                accent = false, onClick = changeMate)
        }
        Spacer(Modifier.height(16.dp))
        Panel(Modifier.padding(horizontal = 16.dp)) {
            MenuRow(Icons.Filled.Settings, "설정", "준비시간 · 알림 · 캘린더", accent = false) { nav.open(Page.Settings) }
            MenuRow(Icons.Filled.Lock, "실행 권한", if (alerts.access.allowed) "알림 허용됨" else "알림 꺼짐",
                accent = !alerts.access.allowed) { nav.open(Page.Permissions) }
            MenuRow(Icons.Filled.Email, "건의사항", accent = false) { nav.open(Page.Suggestion) }
            if (BuildConfig.DEBUG) {
                MenuRow(Icons.Filled.Build, "개발용 모의 화면", "Debug", accent = false) {
                    context.startActivity(Intent().setClassName(context, "com.godam.tm.DemoActivity"))
                }
            }
        }
        Text("onTimeMate ${BuildConfig.VERSION_NAME}", Modifier.fillMaxWidth().padding(top = 24.dp), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
    }

    if (renaming) NameDialog(prefs.nickname, dismiss = { renaming = false }) { name ->
        renaming = false
        model.updatePrefs { it.copy(nickname = name) }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun MenuRow(icon: ImageVector?, title: String, detail: String? = null, trailing: (@Composable () -> Unit)? = null,
                     accent: Boolean = true, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
        }
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.Medium, maxLines = 1)
        if (trailing != null) trailing() else {
            // 설정값은 테마 강조색으로 표시하고, 마이 메뉴의 설명은 회색으로 둔다.
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun NameDialog(current: String, dismiss: () -> Unit, save: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    val valid = name.isNotBlank() && name.trim().length <= 12
    AlertDialog(onDismissRequest = dismiss, title = { Text("어떻게 불러 드릴까요?") },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, supportingText = { Text("${name.trim().length}/12") }) },
        confirmButton = { TextButton({ save(name.trim()) }, enabled = valid) { Text("저장") } },
        dismissButton = { TextButton(dismiss) { Text("취소") } })
}
