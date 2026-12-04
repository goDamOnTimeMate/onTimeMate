package com.godam.tm.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun DepartureSummary(plan: DeparturePlan, day: LocalDate, startMinute: Int) {
    val zone = ZoneId.systemDefault()
    val prepare = departureAt(day, startMinute, zone, plan)
    val leave = arrivalAt(day, startMinute, zone).minusSeconds(plan.estimate.seconds)
    fun display(time: Instant): String {
        val local = time.atZone(zone)
        val format = if (local.toLocalDate() == day) "HH:mm" else "yyyy-MM-dd HH:mm"
        return local.format(DateTimeFormatter.ofPattern(format))
    }
    Text("준비 시작 " + display(prepare))
    Text("권장 출발 " + display(leave))
}

@Composable
internal fun ScheduleDepartureAction(draft: ScheduleDraft, enabled: Boolean, preset: DepartureFavorite?, apply: (DeparturePlan) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    draft.departure?.let { DepartureSummary(it, draft.date, draft.startMinute) }
    TextButton({ open = true }, enabled = enabled) { Text("출발 시각 계산") }
    if (open) {
        DepartureDialog(draft, preset, dismiss = { open = false }) {
            apply(it)
            open = false
        }
    }
}

@Composable
private fun DepartureDialog(draft: ScheduleDraft, preset: DepartureFavorite?, dismiss: () -> Unit, apply: (DeparturePlan) -> Unit) {
    val original = draft.departure
    val route = original?.route ?: preset?.route ?: RouteInput(RoutePlace(), RoutePlace(draft.location), TravelMode.TRANSIT)
    var origin by rememberSaveable { mutableStateOf(route.origin.text) }
    var destination by rememberSaveable { mutableStateOf(route.destination.text) }
    val originalMinutes = original?.let { ((it.estimate.seconds + 59) / 60).toString() }.orEmpty()
    var minutes by rememberSaveable { mutableStateOf(originalMinutes) }
    val initialPreparation = original?.preparationMinutes ?: preset?.preparationMinutes ?: UserPreferences().departure.preparationMinutes
    var preparation by rememberSaveable { mutableStateOf(initialPreparation.toString()) }
    val updatedRoute = route.copy(
        origin = if (origin == route.origin.text) route.origin else RoutePlace(origin.trim()),
        destination = if (destination == route.destination.text) route.destination else RoutePlace(destination.trim()),
    )
    val keepEstimate = original != null && route == updatedRoute && minutes == originalMinutes
    val plan = if (keepEstimate) {
        preparation.toIntOrNull()?.takeIf { it >= 0 }?.let { original?.copy(preparationMinutes = it) }
    } else {
        CalculationDraft(updatedRoute, preparation, manualMinutes = minutes, refreshOnConnect = true)
            .plan(Instant.now(), offline = false)
    }
    AlertDialog(onDismissRequest = dismiss, title = { Text("출발 시각 계산") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(origin, { origin = it }, label = { Text("출발지") }, singleLine = true)
            OutlinedTextField(destination, { destination = it }, label = { Text("목적지") }, singleLine = true)
            val numeric = KeyboardOptions(keyboardType = KeyboardType.Number)
            OutlinedTextField(minutes, { minutes = it }, label = { Text("이동 시간 (분)") }, singleLine = true, keyboardOptions = numeric)
            OutlinedTextField(preparation, { preparation = it }, label = { Text("준비 시간 (분)") }, singleLine = true, keyboardOptions = numeric)
            plan?.let { DepartureSummary(it, draft.date, draft.startMinute) }
        }
    }, confirmButton = { TextButton({ plan?.let(apply) }, enabled = plan != null) { Text("적용") } },
        dismissButton = { TextButton(dismiss) { Text("취소") } })
}
