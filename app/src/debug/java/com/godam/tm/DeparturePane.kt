package com.godam.tm

import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.godam.tm.domain.*

@Composable
internal fun DeparturePane(model: SkeletonModel, route: RouteInput, minutes: String, editMinutes: (String) -> Unit,
    apply: (TravelEstimate) -> Unit) {
    val online by remember(model) { model.app.network.changes() }.collectAsState(model.app.network.online())
    Text("출발 시각 계산", style = MaterialTheme.typography.titleLarge)
    Text(if (online) "모의 경로 서비스 연결됨" else "오프라인 · 직접 입력 가능")
    TextButton({ model.connectivity(!online) }) { Text(if (online) "오프라인 전환" else "연결 복구") }
    Button({ model.calculate(route) }, enabled = !model.busy) { Text("이동시간 조회") }
    if (model.busy) {
        LinearProgressIndicator()
        var delayed by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(3000); delayed = true }
        if (delayed) Text("경로 응답이 지연되고 있습니다. 직접 입력할 수 있습니다.")
    }
    if (!model.app.location.hasPermission()) Text("위치 권한이 없습니다. 이동시간을 직접 입력하세요.")
    when (val result = model.lookup) {
        is TravelLookup.Ready -> Button({ apply(result.estimate) }) { Text("${result.estimate.seconds / 60}분 적용") }
        is TravelLookup.Unavailable -> {
            val reason = when (result.problem) {
                RouteProblem.NO_RESULT -> "경로를 찾을 수 없습니다."
                RouteProblem.QUOTA, RouteProblem.RATE_LIMITED -> "조회 한도에 도달했습니다."
                null -> "네트워크 연결이 없습니다."
                else -> "경로 조회에 실패했습니다."
            }
            Text("$reason 다시 조회하거나 이동시간을 직접 입력하세요.")
            result.recent?.let { TextButton({ apply(it) }) { Text("최근값 적용") } }
        }
        null -> Unit
    }
    OutlinedTextField(minutes, editMinutes, label = { Text("직접 입력 (분)") }, singleLine = true)
    val value = minutes.toIntOrNull()?.takeIf { it > 0 }
    OutlinedButton({ value?.let { apply(TravelEstimate(it.toLong()*60)) } }, enabled = value != null) { Text("직접 입력 적용") }
}

