package com.godam.tm

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.godam.tm.data.AndroidAlarmDelivery
import com.godam.tm.domain.*
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Small live path so a saved schedule can reserve and deliver its own OS alarm. */
@Composable
internal fun LiveAlarmScreen(alerts: DepartureAlarms, openedId: String?, closeDetail: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by alerts.state.collectAsState()
    var rows by remember { mutableStateOf(emptyList<Schedule>()) }
    var message by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    val initial = remember { LocalDateTime.now().plusHours(2) }
    var date by remember { mutableStateOf(initial.toLocalDate().toString()) }
    var time by remember { mutableStateOf(initial.format(DateTimeFormatter.ofPattern("HH:mm"))) }
    var travel by remember { mutableStateOf("30") }
    var preparation by remember { mutableStateOf("20") }

    fun refresh() = scope.launch {
        runCatching { alerts.restore(); rows = alerts.load() }
            .onFailure { message = "저장된 일정을 불러오지 못했습니다." }
    }
    fun save() {
        try {
            val day = LocalDate.parse(date)
            val start = LocalTime.parse(time).toSecondOfDay() / 60
            val travelMinutes = travel.toInt()
            val preparationMinutes = preparation.toInt()
            require(start < 1439 && travelMinutes in 1..1440 && preparationMinutes in 0..1440)
            val plan = DeparturePlan(RouteInput(RoutePlace("직접 입력"),
                RoutePlace(location.ifBlank { "목적지" }), TravelMode.TRANSIT),
                preparationMinutes, TravelEstimate(travelMinutes * 60L))
            val row = Schedule(title = title.trim(), date = day, startMinute = start,
                endMinute = minOf(start + 30, 1439), location = location.trim(), departure = plan)
            require(departureAt(day, start, Clock.systemDefaultZone().zone, plan).isAfter(Clock.systemUTC().instant().plusSeconds(5)))
            scope.launch {
                runCatching { rows = alerts.save(row, true); title = "" }
                    .onSuccess { message = alerts.state.value.error ?: "출발 시각에 알림을 예약했습니다." }
                    .onFailure { message = "일정을 저장하지 못했습니다. 입력을 확인해 주세요." }
            }
        } catch (_: Exception) { message = "미래 날짜·시각과 이동·준비 시간을 확인해 주세요." }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) save() else message = "알림 권한을 허용한 뒤 다시 저장해 주세요."
    }
    LaunchedEffect(Unit) { refresh() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("onTimeMate · 출발 알림", style = MaterialTheme.typography.headlineSmall)
        val selected = rows.find { it.id == openedId }
        if (openedId != null && selected != null) {
            TextButton(closeDetail) { Text("← 일정으로") }
            Text(selected.title, style = MaterialTheme.typography.titleLarge)
            Text("${selected.date} ${timeLabel(selected.startMinute)} · ${selected.location}")
            val alarm = state.entries.find { it.scheduleId == selected.id && it.day == selected.date }
            Text(alarm?.phase?.name ?: "알림 상태 확인 중")
            Button({ scope.launch { alerts.complete(selected.id, selected.date); refresh() } }) { Text("지금 출발할게요") }
            OutlinedButton({ scope.launch { alerts.snooze(selected.id, selected.date); refresh() } }) { Text("5분 재알림") }
        } else {
            Text("일정 등록", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(title, { title = it }, label = { Text("일정 이름") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(location, { location = it }, label = { Text("장소") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(date, { date = it }, label = { Text("날짜 (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(time, { time = it }, label = { Text("시작 시각 (HH:mm)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(travel, { travel = it }, label = { Text("이동 시간 (분)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(preparation, { preparation = it }, label = { Text("준비 시간 (분)") }, modifier = Modifier.fillMaxWidth())
            Button({
                when {
                    Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                        Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    !AndroidAlarmDelivery(context).access().exact -> {
                        message = "정확한 알람 권한을 허용한 뒤 다시 저장해 주세요."
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = android.net.Uri.parse("package:${context.packageName}")
                        })
                    }
                    Build.VERSION.SDK_INT >= 34 && !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent() -> {
                        message = "전체 화면 알람 권한을 허용한 뒤 다시 저장해 주세요."
                        context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                            data = android.net.Uri.parse("package:${context.packageName}")
                        })
                    }
                    !AndroidAlarmDelivery(context).access().notifications -> {
                        message = "출발 알림 채널을 허용한 뒤 다시 저장해 주세요."
                        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        })
                    }
                    else -> save()
                }
            }, enabled = title.isNotBlank()) { Text("일정 저장·알림 예약") }
            Text("권장 출발 시각 = 시작 시각 − 이동 시간 − 준비 시간")
            Text("저장된 일정", style = MaterialTheme.typography.titleMedium)
            rows.forEach { row ->
                val departure = row.departure?.let { departureAt(row.date, row.startMinute, Clock.systemDefaultZone().zone, it) }
                Text("${row.title} · ${departure?.atZone(Clock.systemDefaultZone().zone)?.format(DateTimeFormatter.ofPattern("M/d HH:mm")) ?: "-"} 출발")
                TextButton({ scope.launch { rows = alerts.delete(row.id); message = "일정과 알림을 삭제했습니다." } }) { Text("${row.title} 삭제") }
            }
        }
        state.error?.let { Text(it) }
        if (message.isNotEmpty()) Text(message)
    }
}
