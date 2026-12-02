package com.godam.tm.ui

import androidx.compose.runtime.*
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.godam.tm.DetailLink
import com.godam.tm.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

internal class LocalScheduleModel(
    private val schedules: ScheduleStore,
    val rows: StateFlow<List<Schedule>>,
    private val departureAlerts: DepartureAlerts,
    private val state: SavedStateHandle,
    today: LocalDate,
    private val persistOccurrenceTime: suspend (String, LocalDate, ScheduleTime) -> Unit,
) : ViewModel() {
    // 인텐트 extra도 SavedStateHandle에 들어온다. 예전 빌드는 "day"에 날짜 숫자를 저장했다.
    private val restoredDay = state.get<Long>("calendarEpochDay") ?: (state.get<Any>("day") as? Long)
    var day by mutableStateOf(LocalDate.ofEpochDay(restoredDay ?: today.toEpochDay())); private set
    var selected by mutableStateOf(state.get<String>("selected")); private set
    val editor = ScheduleEditorState(state)
    var loaded by mutableStateOf(false); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var linkedId by mutableStateOf(state.get<String>("linkedId")); private set
    var linkedDay by mutableStateOf(LocalDate.ofEpochDay(state["linkedDay"] ?: day.toEpochDay())); private set
    var atHome by mutableStateOf(state["atHome"] ?: false); private set
    val alerts get() = departureAlerts.state

    init { load() }

    private fun run(message: String, onFailure: (String) -> Unit = { error = it }, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        viewModelScope.launch {
            try { action() }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { onFailure(message) }
            finally { busy = false }
        }
    }

    fun load() = run("일정 목록을 불러오지 못했습니다.") {
        schedules.load()
        departureAlerts.restore()
        loaded = true
    }

    fun selectDay(value: LocalDate) {
        day = value
        state["calendarEpochDay"] = value.toEpochDay()
    }

    fun open(id: String?, date: LocalDate = day) {
        selectDay(date)
        selected = id
        state["selected"] = id
        error = null
    }

    fun openNotification(link: DetailLink, coldStart: Boolean) {
        if (coldStart) {
            atHome = true
            state["atHome"] = true
        }
        linkedDay = link.date
        linkedId = link.id
        state["linkedDay"] = link.date.toEpochDay()
        state["linkedId"] = link.id
    }

    fun closeNotification() {
        linkedId = null
        state.remove<String>("linkedId")
        state.remove<Long>("linkedDay")
    }

    fun openCalendarFromHome() {
        atHome = false
        state.remove<Boolean>("atHome")
    }

    fun beginEdit() {
        val id = selected
        val existing = if (id == null) null else rows.value.find { it.id == id } ?: return
        editor.begin(existing, day)
    }

    fun save() {
        val schedule = editor.scheduleToSave() ?: return
        run("일정을 저장하지 못했습니다. 입력을 확인하고 다시 시도하세요.") {
            // SQLite에 저장한 직후, 편집기를 닫기 전에 프로세스가 죽을 수 있다.
            val committed = selected == null && rows.value.any { it == schedule }
            if (!committed) schedules.save(schedule, isNew = selected == null)
            editor.close()
            open(null, schedule.calendarDayAfterSave(day))
        }
    }

    fun saveOccurrenceTime(id: String, day: LocalDate, time: ScheduleTime, onResult: (String?) -> Unit) =
        run("이 회차의 시간을 저장하지 못했어요. 다시 시도해 주세요.", onFailure = onResult) {
            persistOccurrenceTime(id, day, time)
            onResult(null)
        }

    fun delete() {
        val id = selected ?: return
        run("일정을 삭제하지 못했습니다. 다시 시도하세요.") {
            schedules.delete(id)
            open(null)
        }
    }
}
