package com.godam.tm.app

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.godam.tm.BuildConfig
import com.godam.tm.domain.AlarmDisplayMode
import com.godam.tm.domain.AlarmSoundMode
import com.godam.tm.domain.AppThemeMode
import com.godam.tm.domain.TravelMode

private val prepareChoices = listOf(0, 10, 15, 20, 30, 45, 60)

/** 마이 → 설정. 새 일정의 기본값과 알림, 화면 표시를 바꾼다. */
@Composable
internal fun SettingsScreen(model: AppModel, nav: Navigator, guideBack: () -> Unit = nav.back) {
    val prefs by model.prefs.collectAsState()
    val alerts by model.alerts.collectAsState()
    val context = LocalContext.current
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        PageBar("설정", guideBack, backModifier = Modifier.guideAnchor(GuideStep.SETTINGS_BACK, action = guideBack))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Group("이동·출발 기본값") {
                MenuRow(Icons.Filled.Refresh, "기본 준비시간", "${prefs.departure.preparationMinutes}분") { choosing = "prepare" }
                MenuRow(Icons.Filled.Star, "기본 이동수단", prefs.departure.mode.label) { choosing = "mode" }
                MenuRow(Icons.Filled.Home, "기본 출발지", prefs.origin.text.ifBlank { "현재 위치" }) { choosing = "origin" }
            }
            Group("알림") {
                MenuRow(Icons.Filled.Lock, "알람 표시 방식", prefs.alarmDisplayMode.label) { choosing = "alarmDisplay" }
                MenuRow(Icons.Filled.Notifications, "출발 알림", trailing = {
                    Switch(prefs.alertsEnabled, { on -> model.updatePrefs { it.copy(alertsEnabled = on) } })
                }) { model.updatePrefs { it.copy(alertsEnabled = !it.alertsEnabled) } }
                MenuRow(Icons.Filled.Notifications, "연속 울림", "알람음 또는 진동을 최대 10분간 반복해요.", trailing = {
                    Switch(prefs.continuousRinging, { on -> model.updatePrefs { it.copy(continuousRinging = on) } })
                }) { model.updatePrefs { it.copy(continuousRinging = !it.continuousRinging) } }
                MenuRow(Icons.Filled.Notifications, "무음·진동 시 연속 울림", prefs.alarmSoundMode.label) { choosing = "alarmSound" }
                Text("연속 울림을 켰을 때 적용돼요. 방해 금지와 알람 음량은 휴대폰 설정을 따라요.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 36.dp))
                MenuRow(Icons.Filled.Refresh, "응답이 없을 때 다시 알림", trailing = {
                    Column(horizontalAlignment = Alignment.End) {
                        Switch(prefs.remindAgain, { on -> model.updatePrefs { it.copy(remindAgain = on) } }, enabled = prefs.alertsEnabled)
                    }
                }) { model.updatePrefs { it.copy(remindAgain = !it.remindAgain) } }
                Text("알림을 누르지 않으면 5분 뒤에 한 번 더 울려요.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 36.dp, bottom = 4.dp))
                MenuRow(Icons.Filled.Lock, "알림 권한", if (alerts.access.allowed) "허용됨" else "꺼짐") { nav.open(Page.Permissions) }
                MenuRow(Icons.Filled.Lock, "잠금화면 표시", "시스템 설정") {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }
            }
            Group("화면 설정") {
                Box(Modifier.guideAnchor(GuideStep.THEME)) {
                    MenuRow(Icons.Filled.Info, "앱 테마", prefs.themeMode.label) { choosing = "theme" }
                }
                Box(Modifier.guideAnchor(GuideStep.WEEK_START)) {
                    MenuRow(Icons.Filled.DateRange, "캘린더 주 시작", if (prefs.weekStartsOnSunday) "일요일" else "월요일") { choosing = "week" }
                }
                Box(Modifier.guideAnchor(GuideStep.FONT)) {
                    MenuRow(Icons.Filled.Info, "글자 크기", "시스템 설정 따름") {
                        context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                    }
                }
            }
            Text("onTimeMate ${BuildConfig.VERSION_NAME}", Modifier.fillMaxWidth().padding(vertical = 12.dp), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
        }
    }

    when (choosing) {
        "theme" -> ChoiceDialog("앱 테마", AppThemeMode.entries.map { it.label }, prefs.themeMode.ordinal,
            dismiss = { choosing = null }) { index ->
            model.updatePrefs { it.copy(themeMode = AppThemeMode.entries[index]) }
        }
        "prepare" -> ChoiceDialog("기본 준비시간", prepareChoices.map { "${it}분" }, prepareChoices.indexOf(prefs.departure.preparationMinutes),
            dismiss = { choosing = null }) { index ->
            model.updatePrefs { it.copy(departure = it.departure.copy(preparationMinutes = prepareChoices[index])) }
        }
        "mode" -> ChoiceDialog("기본 이동수단", TravelMode.entries.map { it.label }, prefs.departure.mode.ordinal,
            dismiss = { choosing = null }) { index ->
            model.updatePrefs { it.copy(departure = it.departure.copy(mode = TravelMode.entries[index])) }
        }
        "alarmDisplay" -> ChoiceDialog("알람 표시 방식", AlarmDisplayMode.entries.map { it.label }, prefs.alarmDisplayMode.ordinal,
            dismiss = { choosing = null }) { index ->
            model.updatePrefs { it.copy(alarmDisplayMode = AlarmDisplayMode.entries[index]) }
        }
        "alarmSound" -> ChoiceDialog("무음·진동 시 연속 울림", AlarmSoundMode.entries.map { it.label }, prefs.alarmSoundMode.ordinal,
            dismiss = { choosing = null }) { index ->
            model.updatePrefs { it.copy(alarmSoundMode = AlarmSoundMode.entries[index]) }
        }
        "week" -> ChoiceDialog("캘린더 주 시작", listOf("일요일", "월요일"), if (prefs.weekStartsOnSunday) 0 else 1,
            dismiss = { choosing = null }) { index -> model.updatePrefs { it.copy(weekStartsOnSunday = index == 0) } }
        "origin" -> PlaceSearchDialog("기본 출발지", prefs.origin.text, model.places, dismiss = { choosing = null }) { place ->
            choosing = null
            model.updatePrefs { it.copy(origin = place) }
        }
    }
}

@Composable
internal fun HelpScreen(nav: Navigator, replayGuide: (GuideReplay) -> Unit) {
    var choosingGuide by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        PageBar("도움말", nav.back)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
            Group("도움말") {
                MenuRow(Icons.Filled.Info, "사용법 다시 보기") { choosingGuide = true }
                MenuRow(Icons.Filled.Email, "건의사항") { nav.open(Page.Suggestion) }
                MenuRow(Icons.Filled.ThumbUp, "처음 안내 다시 보기") { nav.open(Page.Permissions) }
            }
        }
    }

    if (choosingGuide) ChoiceDialog("사용법 다시 보기", GuideReplay.entries.map { it.label }, -1,
        dismiss = { choosingGuide = false }) { replayGuide(GuideReplay.entries[it]) }
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        Panel(content = content)
    }
}

@Composable
private fun ChoiceDialog(title: String, options: List<String>, selected: Int, dismiss: () -> Unit, choose: (Int) -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = {
        Column {
            options.forEachIndexed { index, label ->
                Row(Modifier.fillMaxWidth().clickable { choose(index); dismiss() }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(index == selected, { choose(index); dismiss() })
                    Text(label)
                }
            }
        }
    }, confirmButton = { TextButton(dismiss) { Text("닫기") } })
}
