package com.godam.tm.alarm

import android.app.KeyguardManager
import androidx.compose.ui.platform.LocalContext
import com.godam.tm.MainActivity
import com.godam.tm.app.MateIllustration
import com.godam.tm.app.OfflineNotice
import com.godam.tm.app.Panel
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.godam.tm.TmApplication
import com.godam.tm.DetailLink
import com.godam.tm.app.AppModel
import com.godam.tm.app.Occurrence
import com.godam.tm.app.minutesLabel
import com.godam.tm.data.GeocoderPlaceSearch
import com.godam.tm.domain.timeLabel
import com.godam.tm.scheduleDetailLink
import com.godam.tm.ui.TmTheme
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 출발 알림을 눌렀거나 잠금화면에서 전체 화면으로 뜨는 화면.
 * 다시 알림 / 출발 완료를 고르고, 아래에서 준비물을 바로 체크할 수 있다.
 */
class AlarmActivity : ComponentActivity() {
    private var target by mutableStateOf<DetailLink?>(null)
    private val model by viewModels<AppModel> {
        viewModelFactory {
            initializer {
                val app = application as TmApplication
                AppModel(app.localSchedules, app.preferences, GeocoderPlaceSearch(app), app.clock)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        enableEdgeToEdge()
        target = intent.scheduleDetailLink()
        if (target == null) { finish(); return }
        setContent {
            TmTheme {
                target?.let { shown ->
                    key(shown) {
                        AlarmScreen(model, shown.id, shown.date, openDetail = { unlockDetail(shown) }) {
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
        if (target != incoming) model.message = null
        target = incoming
    }

    private fun unlockDetail(link: DetailLink) {
        val keyguard = getSystemService(KeyguardManager::class.java)
        fun open() {
            if (isFinishing || isDestroyed || target != link) return
            startActivity(Intent(this, MainActivity::class.java)
                .putExtra("scheduleId", link.id).putExtra("day", link.date.toString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP))
            finish()
        }
        if (!keyguard.isKeyguardLocked) open()
        else keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() = open()
        })
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        private const val EXTRA_ID = "scheduleId"
        private const val EXTRA_DAY = "day"
        fun intent(context: Context, id: String, day: LocalDate): Intent = Intent(context, AlarmActivity::class.java)
            .setData(Uri.Builder().scheme(context.packageName).authority("alarm-screen")
                .appendPath(id).appendPath(day.toString()).build())
            .putExtra(EXTRA_ID, id).putExtra(EXTRA_DAY, day.toString())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}

private val clock = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun AlarmScreen(model: AppModel, id: String, day: LocalDate, openDetail: () -> Unit, close: () -> Unit) {
    val rows by model.rows.collectAsState()
    val schedule = rows.find { it.id == id && it.occursOn(day) }
    val now by produceState(model.clock.instant()) { while (true) { delay(1_000); value = model.clock.instant() } }
    val zone = model.clock.zone

    val keyguard = LocalContext.current.getSystemService(KeyguardManager::class.java)
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.primaryContainer) {
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(clock.format(now.atZone(zone)), fontSize = 60.sp, fontWeight = FontWeight.Light)
            Text(now.atZone(zone).format(DateTimeFormatter.ofPattern("M월 d일 (E)", java.util.Locale.KOREAN)))
            if (schedule == null) {
                Text(if (model.loaded) "이 날짜에는 일정이 없어요." else "일정을 불러오는 중이에요…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(close, Modifier.fillMaxWidth()) { Text("닫기") }
                return@Column
            }
            Panel {
                Text("onTimeMate", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("지금 출발할 시간이에요!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(schedule.title, fontWeight = FontWeight.SemiBold)
                        Occurrence(schedule, day).prepareAt(zone)?.let { Text("권장 출발 시각 ${clock.format(it.atZone(zone))}") }
                    }
                    MateIllustration()
                }
                Surface(color = colors.primaryContainer, shape = MaterialTheme.shapes.small) {
                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                        Text(schedule.location.ifBlank { "도착 ${timeLabel(schedule.startMinute)}" })
                        val summary = if (model.preparationError) "준비물 확인 필요" else model.preparations.summary(id, day).label
                        val travel = schedule.departure?.let { "예상 이동 ${minutesLabel((it.estimate.seconds + 59) / 60)} · " }.orEmpty()
                        Text(travel + summary, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Button(openDetail, Modifier.fillMaxWidth()) { Text(if (keyguard.isKeyguardLocked) "잠금 해제 후 확인" else "출발 확인") }
            }
            OfflineNotice("예약된 로컬 알림")
            if (!keyguard.isKeyguardLocked) {
                Button({ model.complete(id, day, close) }, Modifier.fillMaxWidth(), enabled = !model.busy) { Text("지금 출발했어요") }
                OutlinedButton({ model.snooze(id, day, close) }, Modifier.fillMaxWidth(), enabled = !model.busy) { Text("5분 후 알림") }
                if (!model.preparationError) Checklist(model, id, day, Modifier)
            }
            model.message?.let { Text(it, color = colors.error) }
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
