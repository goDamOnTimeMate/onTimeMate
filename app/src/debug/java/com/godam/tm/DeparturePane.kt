package com.godam.tm

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.godam.tm.demo.DemoData
import com.godam.tm.domain.*

@Composable
internal fun DeparturePane(model: SkeletonModel, row: Schedule?, apply: (TravelEstimate) -> Unit) {
    val online by remember(model) { model.app.network.changes() }.collectAsState(model.app.network.online())
    val route = row?.departure?.route ?: DemoData.route
    Text("출발 시각 계산", style = MaterialTheme.typography.titleLarge)
    Text(if (online) "모의 경로 서비스 연결됨" else "오프라인 · 직접 입력 가능")
    TextButton({ model.connectivity(!online) }) { Text(if (online) "오프라인 전환" else "연결 복구") }
    Button({ model.calculate(route) }, enabled = !model.busy) { Text("이동시간 조회") }
    if (model.busy) LinearProgressIndicator()
    when (val result = model.lookup) {
        is TravelLookup.Ready -> Button({ apply(result.estimate) }) { Text("${result.estimate.seconds / 60}분 적용") }
        is TravelLookup.Unavailable -> {
            Text("경로 조회 실패 · 최근값을 선택하거나 직접 입력하세요.")
            result.recent?.let { TextButton({ apply(it) }) { Text("최근값 적용") } }
        }
        null -> Unit
    }
    var minutes by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(minutes, { minutes = it }, label = { Text("직접 입력 (분)") }, singleLine = true)
    val value = minutes.toIntOrNull()?.takeIf { it > 0 }
    OutlinedButton({ value?.let { apply(TravelEstimate(it.toLong()*60)) } }, enabled = value != null) { Text("직접 입력 적용") }
}

