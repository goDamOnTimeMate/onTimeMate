package com.godam.tm.alarm

import android.app.KeyguardManager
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
import com.godam.tm.MainActivity
import com.godam.tm.app.AppModel
import com.godam.tm.app.Occurrence
import com.godam.tm.app.minutesLabel
import com.godam.tm.data.GeocoderPlaceSearch
import com.godam.tm.domain.timeLabel
import com.godam.tm.scheduleDetailLink
import com.godam.tm.ui.Coral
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
                        AlarmScreen(model, shown.id, shown.date, { openDetail(shown.id, shown.date) }) {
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

    private fun openDetail(id: String, day: LocalDate) {
        val open = {
            startActivity(Intent(this, MainActivity::class.java)
                .putExtra("scheduleId", id).putExtra("day", day.toString())
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            finish()
        }
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard.isKeyguardLocked) {
            keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = open()
            })
        } else open()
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
private fun AlarmScreen(model: AppModel, id: String, day: LocalDate, detail: () -> Unit, close: () -> Unit) {
    val rows by model.rows.collectAsState()
    val schedule = rows.find { it.id == id }
    val now by produceState(model.clock.instant()) { while (true) { delay(1_000); value = model.clock.instant() } }
    val zone = model.clock.zone

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Text(clock.format(now.atZone(zone)), fontSize = 64.sp, fontWeight = FontWeight.Bold)
            if (schedule == null) {
                Text(if (model.loaded) "삭제된 일정이에요." else "일정을 불러오는 중이에요…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Button(close, Modifier.fillMaxWidth()) { Text("닫기") }
                return@Column
            }
            val occurrence = Occurrence(schedule, day)
            val plan = schedule.departure
            Text("준비를 시작할 시간이에요", color = Coral, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(20.dp))
            Text(schedule.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text("${timeLabel(schedule.startMinute)}까지 ${schedule.location.ifBlank { "도착" }}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (plan != null) {
                val leave = occurrence.leaveAt(zone)
                Text("${leave?.atZone(zone)?.let(clock::format)} 출발 · ${plan.route.mode.label} ${minutesLabel((plan.estimate.seconds + 59) / 60)}",
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // 저장이 끝난 뒤에 닫아야 화면과 함께 작업이 취소되지 않는다.
                OutlinedButton({ model.snooze(id, day, close) }, Modifier.weight(1f).height(56.dp), enabled = !model.busy) {
                    Text("5분 후 알림")
                }
                Button({ model.complete(id, day, close) }, Modifier.weight(1f).height(56.dp), enabled = !model.busy) {
                    Text("지금 출발했어요")
                }
            }
            TextButton(detail, Modifier.fillMaxWidth()) { Text("일정 상세 보기") }
            model.message?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(24.dp))
            Checklist(model, id, day, Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
private fun Checklist(model: AppModel, id: String, day: LocalDate, modifier: Modifier) {
    val items = model.preparations.forSchedule(id)
    val summary = model.preparations.summary(id, day)
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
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
