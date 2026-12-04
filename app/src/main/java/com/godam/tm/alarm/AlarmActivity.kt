package com.godam.tm.alarm

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.godam.tm.TmApplication
import com.godam.tm.DetailLink
import com.godam.tm.app.AppModel
import com.godam.tm.app.InlineProblem
import com.godam.tm.app.MascotPose
import com.godam.tm.app.MascotSpeech
import com.godam.tm.app.Occurrence
import com.godam.tm.app.OfflineNotice
import com.godam.tm.app.Panel
import com.godam.tm.app.minutesLabel
import com.godam.tm.data.GeocoderPlaceSearch
import com.godam.tm.domain.timeLabel
import com.godam.tm.domain.MascotKind
import com.godam.tm.scheduleDetailLink
import com.godam.tm.ui.TmTheme
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 준비 알림을 눌렀거나 잠금화면에서 전체 화면으로 뜨는 화면.
 * 다시 알림 / 출발 완료를 고르고, 아래에서 준비물을 바로 체크할 수 있다.
 */
class AlarmActivity : ComponentActivity() {
    private var target by mutableStateOf<DetailLink?>(null)
    private val model by viewModels<AppModel> {
        viewModelFactory {
            initializer {
                val app = application as TmApplication
                AppModel(app.localSchedules, app.preferences, GeocoderPlaceSearch(app), app.clock,
                    app.travel, app.network, app.departureRefresh)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreen(intent)
        enableEdgeToEdge()
        target = intent.scheduleDetailLink()
        if (target == null) { finish(); return }
        setContent {
            TmTheme {
                target?.let { shown ->
                    key(shown) {
                        AlarmScreen(model, shown.id, shown.date) {
                            if (target == shown) finish()
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val incoming = intent.scheduleDetailLink() ?: return
        setIntent(intent)
        configureLockScreen(intent)
        if (target != incoming) model.message = null
        target = incoming
    }

    private fun configureLockScreen(intent: Intent) {
        val fullScreen = intent.getBooleanExtra(EXTRA_FULL_SCREEN, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(fullScreen)
            setTurnScreenOn(fullScreen)
        } else {
            @Suppress("DEPRECATION")
            if (fullScreen) window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        if (fullScreen) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        private const val EXTRA_ID = "scheduleId"
        private const val EXTRA_DAY = "day"
        private const val EXTRA_FULL_SCREEN = "fullScreen"
        fun intent(context: Context, id: String, day: LocalDate, fullScreen: Boolean = true): Intent = Intent(context, AlarmActivity::class.java)
            .setData(Uri.Builder().scheme(context.packageName).authority("alarm-screen")
                .appendPath(id).appendPath(day.toString()).appendPath(if (fullScreen) "full" else "card").build())
            .putExtra(EXTRA_ID, id).putExtra(EXTRA_DAY, day.toString()).putExtra(EXTRA_FULL_SCREEN, fullScreen)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or if (fullScreen) Intent.FLAG_ACTIVITY_NO_USER_ACTION else 0)
    }
}

private val clock = DateTimeFormatter.ofPattern("HH:mm")
private val alarmDate = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)

private val MascotKind.alarmGreeting: String
    get() = when (this) {
        MascotKind.CIRCLE -> "준비할 시간이에요. 하나씩 같이 챙겨볼까요?"
        MascotKind.TRIANGLE -> "준비할 시간이에요. 목록을 하나씩 확인해요!"
        MascotKind.SQUARE -> "준비를 시작해요. 챙길 것부터 확인해 볼까요?"
    }

@Composable
private fun AlarmScreen(model: AppModel, id: String, day: LocalDate, close: () -> Unit) {
    val rows by model.rows.collectAsState()
    val prefs by model.prefs.collectAsState()
    val ringing by AlarmRingingService.ringing.collectAsState()
    val schedule = rows.find { it.id == id && it.occursOn(day) }
    val now by produceState(model.clock.instant()) { while (true) { delay(1_000); value = model.clock.instant() } }
    val zone = model.clock.zone

    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .wrapContentWidth().widthIn(max = 540.dp).fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(alarmDate.format(now.atZone(zone)), color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
            Text(clock.format(now.atZone(zone)), style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            if (schedule == null) {
                Text(if (model.loaded) "이 날짜에는 일정이 없어요." else "일정을 불러오는 중이에요…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(close, Modifier.fillMaxWidth()) { Text("닫기") }
                return@Column
            }
            val occurrence = Occurrence(schedule, day)
            Panel(color = colors.primaryContainer) {
                Text("onTimeMate · 준비 알람", style = MaterialTheme.typography.labelLarge,
                    color = colors.onPrimaryContainer)
                Spacer(Modifier.height(8.dp))
                val mascot = prefs.mascot
                if (mascot != null) {
                    MascotSpeech(mascot, MascotPose.CHECK, mascot.alarmGreeting, imageSize = 92.dp,
                        featured = true, textStyle = MaterialTheme.typography.titleMedium)
                } else {
                    Text("준비를 시작할 시간이에요", style = MaterialTheme.typography.titleLarge,
                        color = colors.onPrimaryContainer, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Text(schedule.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    color = colors.onPrimaryContainer)
                Spacer(Modifier.height(10.dp))
                Surface(color = colors.surfaceContainerLowest, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        occurrence.prepareAt(zone)?.let {
                            Text("준비 시작 시각", style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurfaceVariant)
                            Text(clock.format(it.atZone(zone)), style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold, color = colors.primary)
                        }
                        Text("${timeLabel(occurrence.time.startMinute)}까지 ${schedule.location.ifBlank { "도착" }}")
                        occurrence.leaveAt(zone)?.let { Text("권장 출발 시각 ${clock.format(it.atZone(zone))}") }
                        val summary = if (model.preparationError) "준비물 상태 확인 필요" else model.preparations.summary(id, day).label
                        val travel = schedule.departure?.let { "예상 이동 ${minutesLabel((it.estimate.seconds + 59) / 60)} · " }.orEmpty()
                        Text(travel + summary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            OfflineNotice("예약된 로컬 알림")
            // 저장이 끝난 뒤에 닫아야 화면과 함께 작업이 취소되지 않는다.
            Button({ model.complete(id, day, close) }, Modifier.fillMaxWidth(), enabled = !model.busy) { Text("지금 출발했어요") }
            OutlinedButton({ model.snooze(id, day, close) }, Modifier.fillMaxWidth(), enabled = !model.busy) { Text("5분 후 알림") }
            ringing?.takeIf { it.scheduleId == id && it.day == day }?.let { playing ->
                TextButton(onClick = { AlarmRingingService.silence(playing.token) }) { Text("알람 멈추기") }
            }
            model.message?.let { Text(it, color = colors.error) }
            if (model.preparationError) {
                InlineProblem("준비물 상태 확인 필요", "준비물 다시 읽기", model::retryPreparations)
            } else {
                Checklist(model, id, day, Modifier)
            }
        }
    }
}

@Composable
private fun Checklist(model: AppModel, id: String, day: LocalDate, modifier: Modifier) {
    val items = model.preparations.forSchedule(id)
    val summary = model.preparations.summary(id, day)
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("준비물", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(summary.label, style = MaterialTheme.typography.bodySmall,
                    color = if ((summary.remaining ?: 0) > 0) MaterialTheme.colorScheme.error else Color.Unspecified)
            }
            if (items.isEmpty()) Text("챙길 물건을 등록하지 않았어요.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp))
            items.forEach { item ->
                Row(Modifier.fillMaxWidth().clickable { model.togglePreparation(item, day) }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(model.preparations.isChecked(item.id, day), { model.togglePreparation(item, day) })
                    Text(item.name)
                }
            }
        }
    }
}
