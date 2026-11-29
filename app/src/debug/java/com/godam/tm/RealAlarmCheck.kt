package com.godam.tm

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.godam.tm.domain.AlarmPhase
import com.godam.tm.domain.DeparturePlan
import com.godam.tm.domain.RouteInput
import com.godam.tm.domain.RoutePlace
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.TravelEstimate
import com.godam.tm.domain.TravelMode
import com.godam.tm.domain.arrivalAt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal const val TEST_ALARM_SCHEDULE_ID = "onTimeMate.debug.real-alarm-test"

/** PR #5의 15초 점검을 앱의 실제 일정 저장과 잠금화면 알람 경로에서 실행한다. */
@Composable
internal fun RealAlarmCheck() {
    val app = LocalContext.current.applicationContext as TmApplication
    val services = app.localSchedules
    val rows by services.scheduleRows.collectAsState()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun runCheck(operation: suspend () -> String) {
        busy = true
        scope.launch {
            try {
                message = operation()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                message = "테스트 일정을 처리하지 못했어요."
            } finally {
                busy = false
            }
        }
    }

    OutlinedButton(onClick = {
        runCheck {
            if (!app.alarmDelivery.access().allowed) return@runCheck "출발 알림과 정확한 알람 권한을 확인해 주세요."
            val isNew = services.schedules.load().none { it.id == TEST_ALARM_SCHEDULE_ID }
            val trigger = app.clock.instant().plusSeconds(15).truncatedTo(ChronoUnit.SECONDS)
            val schedule = testAlarmSchedule(trigger, app.clock.zone)
            services.schedules.save(schedule, isNew)
            val state = services.alerts.state.value
            val reserved = state.entries.any {
                it.scheduleId == schedule.id && it.trigger == trigger && it.phase == AlarmPhase.WAITING
            }
            if (reserved && state.error == null) "약 15초 뒤에 출발 알람이 울려요. 화면을 잠가 확인할 수 있어요."
            else state.error ?: "테스트 알람을 예약하지 못했어요."
        }
    }, enabled = !busy) { Text("실제 알람 점검 · 15초") }

    if (rows.any { it.id == TEST_ALARM_SCHEDULE_ID }) {
        TextButton(onClick = {
            runCheck {
                services.schedules.delete(TEST_ALARM_SCHEDULE_ID)
                services.alerts.state.value.error ?: "테스트 일정을 지웠어요."
            }
        }, enabled = !busy) { Text("테스트 일정 지우기") }
    }
    message?.let { Text(it) }
}

internal fun testAlarmSchedule(trigger: Instant, zone: ZoneId): Schedule {
    val arrival = trigger.plusSeconds(120).atZone(zone)
    val date = arrival.toLocalDate()
    val minute = arrival.hour * 60 + arrival.minute
    // 자정 경계와 서머타임이 끝나 같은 시각이 반복되는 날도 출발 시각을 맞춘다.
    val (day, start) = if (minute < 1439 && arrivalAt(date, minute, zone) > trigger) date to minute
        else date.plusDays(1) to 0
    val seconds = Duration.between(trigger, arrivalAt(day, start, zone)).seconds
    val route = RouteInput(RoutePlace("테스트 출발지"), RoutePlace("테스트 도착지"), TravelMode.WALK)
    return Schedule(TEST_ALARM_SCHEDULE_ID, "출발 알람 점검", day, start, start + 1,
        location = route.destination.text, departure = DeparturePlan(route, 0, TravelEstimate(seconds)))
}
