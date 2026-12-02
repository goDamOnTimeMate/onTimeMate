package com.godam.tm.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.PlaceSearch
import com.godam.tm.domain.TravelMode
import com.godam.tm.domain.TravelLookup
import com.godam.tm.domain.RouteInput
import com.godam.tm.domain.preparationNameError
import com.godam.tm.domain.timeLabel
import com.godam.tm.ui.ScheduleDateButton
import com.godam.tm.ui.ScheduleTimeButton

/** 등록 시트와 수정 화면에 공통으로 들어가는 입력 칸. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ScheduleFormFields(form: ScheduleForm, places: PlaceSearch, model: AppModel, enabled: Boolean, edit: (ScheduleForm) -> Unit,
                                showItems: Boolean = false) {
    var searching by rememberSaveable { mutableStateOf<String?>(null) }

    PresetActions(form, model, enabled, edit)

    OutlinedTextField(form.title, { edit(form.copy(title = it)) }, Modifier.fillMaxWidth().guideAnchor(GuideStep.NAME), enabled = enabled,
        label = { Text("일정 이름") }, placeholder = { Text("예) 모바일 프로그래밍") }, singleLine = true)

    FlowRow(Modifier.guideAnchor(GuideStep.DATE_TIME), horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        ScheduleDateButton(form.date, "${form.date.monthValue}월 ${form.date.dayOfMonth}일 (${weekdayLabel(form.date)})", enabled) {
            edit(form.copy(date = it))
        }
        ScheduleTimeButton(form.arrivalMinute, "${timeLabel(form.arrivalMinute)}까지 도착", enabled) {
            edit(form.copy(arrivalMinute = it))
        }
    }

    Label("반복")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().guideAnchor(GuideStep.REPEAT)) {
        listOf(false to "한 번만", true to "매주 반복").forEachIndexed { index, (weekly, text) ->
            SegmentedButton(form.weekly == weekly, { edit(form.copy(weekly = weekly)) },
                SegmentedButtonDefaults.itemShape(index, 2), enabled = enabled) { Text(text) }
        }
    }
    if (form.weekly) {
        FlowRow(Modifier.guideAnchor(GuideStep.WEEKLY_FORM), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("월", "화", "수", "목", "금", "토", "일").forEachIndexed { index, day ->
                val bit = 1 shl index
                FilterChip(form.repeatMask and bit != 0, { edit(form.copy(days = form.repeatMask xor bit)) },
                    { Text(day) }, enabled = enabled)
            }
        }
        Label("반복 기간")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            ScheduleDateButton(form.repeatStartDate, "시작일 ${form.repeatStartDate}", enabled) {
                edit(form.copy(repeatStart = it))
            }
            ScheduleDateButton(form.repeatEnd ?: maxOf(form.date, form.repeatStartDate),
                form.repeatEnd?.let { "종료일 ${it}" } ?: "종료일 설정", enabled) {
                edit(form.copy(repeatEnd = it))
            }
            if (form.repeatEnd != null) TextButton({ edit(form.copy(repeatEnd = null)) }, enabled = enabled) {
                Text("종료일 없음")
            }
        }
        val periodError = form.periodError()
        Text(periodError ?: if (form.repeatEnd == null) "종료일 없이 매주 반복해요." else "종료일 당일까지 반복해요.",
            style = MaterialTheme.typography.bodySmall,
            color = if (periodError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Label("어디로 가나요?")
    PlaceField(form.place.text, "도착 장소 검색", enabled, open = { searching = "place" }) { edit(form.copy(place = form.place.copy(text = ""))) }
    PlaceField(form.origin.text, "출발지 (비우면 현재 위치)", enabled, open = { searching = "origin" }) {
        edit(form.copy(origin = form.origin.copy(text = "", point = null)))
    }

    Label("이동 수단")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TravelMode.entries.forEach { mode ->
            FilterChip(form.mode == mode, { edit(form.copy(mode = mode)) }, { Text(mode.label) }, enabled = enabled)
        }
    }
    FlowRow(Modifier.fillMaxWidth().guideAnchor(GuideStep.PREPARATION), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = if (LocalDensity.current.fontScale >= 1.5f) 1 else 2) {
        val number = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
        OutlinedTextField(form.travelMinutes, { edit(form.copy(travelMinutes = it.filter(Char::isDigit).take(3))) },
            Modifier.weight(1f), enabled = enabled, label = { Text("이동 시간(분)") }, singleLine = true, keyboardOptions = number)
        OutlinedTextField(form.prepMinutes, { edit(form.copy(prepMinutes = it.filter(Char::isDigit).take(3))) },
            Modifier.weight(1f), enabled = enabled, label = { Text("준비 시간(분)") }, singleLine = true, keyboardOptions = number)
    }
    var recentResult by remember { mutableStateOf<com.godam.tm.domain.TravelEstimate?>(null) }
    var lookupProblem by remember { mutableStateOf<String?>(null) }
    fun requestLookup(force: Boolean) {
        recentResult = null
        lookupProblem = null
        if (RouteInput(form.origin, form.place, form.mode).resolve(model.clock.instant()) == null) {
            lookupProblem = "출발지와 도착지를 검색해 좌표가 있는 결과를 선택해 주세요."
            return
        }
        model.lookupTravel(form, force) { result ->
            when (result) {
                is TravelLookup.Ready -> {
                    val minutes = (result.estimate.seconds + 59) / 60
                    edit(form.copy(travelMinutes = minutes.toString(), lookedUpEstimate = result.estimate,
                        lookedUpRoute = RouteInput(form.origin, form.place, form.mode)))
                }
                is TravelLookup.Unavailable -> {
                    recentResult = result.recent
                    lookupProblem = when (result.problem) {
                        null -> "같은 경로의 최근 조회값이 있어요."
                        com.godam.tm.domain.RouteProblem.QUOTA -> "오늘의 조회 한도를 다 썼어요."
                        com.godam.tm.domain.RouteProblem.NOT_CONFIGURED -> "TMAP 중계가 아직 설정되지 않았어요."
                        else -> "이동 시간을 조회하지 못했어요."
                    }
                }
            }
        }
    }
    OutlinedButton(onClick = { requestLookup(false) }, enabled = enabled && !model.lookingUp) {
        Text(if (model.lookingUp) "조회 중…" else "TMAP 이동 시간 조회")
    }
    lookupProblem?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    recentResult?.let { estimate ->
        Row {
            TextButton(onClick = {
                edit(form.copy(travelMinutes = ((estimate.seconds + 59) / 60).toString(), lookedUpEstimate = estimate,
                    lookedUpRoute = RouteInput(form.origin, form.place, form.mode)))
                recentResult = null
                lookupProblem = null
            }) { Text("최근값 ${((estimate.seconds + 59) / 60)}분 적용") }
            TextButton(onClick = { requestLookup(true) }, enabled = enabled && !model.lookingUp) { Text("새로 조회") }
        }
    }

    if (showItems) ItemsEditor(form, enabled, edit)

    Row(Modifier.fillMaxWidth().clickable(enabled = enabled) { edit(form.copy(alertEnabled = !form.alertEnabled)) },
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("출발 알림 받기")
            Text(if (form.travelMinutes.isBlank()) "이동 시간을 넣어야 알림이 울려요" else "준비 시작 시각에 알려 드려요",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(form.alertEnabled, { edit(form.copy(alertEnabled = it)) }, enabled = enabled)
    }

    form.error()?.takeIf { form.title.isNotBlank() }?.let { Text(it, color = MaterialTheme.colorScheme.error) }

    searching?.let { target ->
        val origin = target == "origin"
        PlaceSearchDialog(if (origin) "출발지 검색" else "장소 검색", if (origin) form.origin.text else form.place.text, places,
            dismiss = { searching = null }) { picked ->
            searching = null
            edit(if (origin) form.copy(origin = picked) else form.copy(place = picked))
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun PlaceField(value: String, hint: String, enabled: Boolean, open: () -> Unit, clear: () -> Unit) {
    Surface(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = open), shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Place, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(value.ifBlank { hint }, Modifier.weight(1f).padding(vertical = 10.dp),
                color = if (value.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            if (value.isNotBlank() && enabled) IconButton(clear) { Icon(Icons.Filled.Clear, contentDescription = "지우기") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemsEditor(form: ScheduleForm, enabled: Boolean, edit: (ScheduleForm) -> Unit) {
    val name = form.itemInput.trim()
    val canAdd = enabled && preparationNameError(name) == null && name !in form.items
    fun add() {
        if (canAdd) edit(form.copy(items = form.items + name, itemInput = ""))
    }
    Label("준비물")
    if (form.items.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            form.items.forEach { item ->
                InputChip(true, { edit(form.copy(items = form.items - item)) }, { Text(item) }, enabled = enabled,
                    trailingIcon = { Icon(Icons.Filled.Clear, contentDescription = "$item 빼기", Modifier.size(16.dp)) })
            }
        }
    }
    OutlinedTextField(form.itemInput, { edit(form.copy(itemInput = it)) }, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        placeholder = { Text("예) 노트북 충전기") },
        trailingIcon = { TextButton(::add, enabled = canAdd) { Text("추가") } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }))
}
