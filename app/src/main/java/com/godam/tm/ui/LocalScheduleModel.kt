package com.godam.tm.ui

import android.os.Bundle
import androidx.compose.runtime.*
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.godam.tm.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

internal class LocalScheduleModel(private val schedules: DepartureAlarms, private val state: SavedStateHandle,
                                  today: LocalDate) : ViewModel() {
    var day by mutableStateOf(LocalDate.ofEpochDay(state["day"] ?: today.toEpochDay())); private set
    var selected by mutableStateOf(state.get<String>("selected")); private set
    var draft by mutableStateOf(state.get<Bundle>("draft")?.scheduleDraft()); private set
    var rows by mutableStateOf(emptyList<Schedule>()); private set
    var loaded by mutableStateOf(false); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var linkedId by mutableStateOf(state.get<String>("linkedId")); private set
    var linkedDay by mutableStateOf(LocalDate.ofEpochDay(state["linkedDay"] ?: day.toEpochDay())); private set
    val alerts get() = schedules.state
    val row get() = rows.find { it.id == selected }

    init { load() }

    private fun run(message: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        viewModelScope.launch {
            try { action() }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { error = message }
            finally { busy = false }
        }
    }

    fun load() = run("일정 목록을 불러오지 못했습니다.") {
        rows = schedules.load()
        schedules.restore()
        loaded = true
    }

    fun selectDay(value: LocalDate) {
        day = value
        state["day"] = value.toEpochDay()
    }

    fun open(id: String?, date: LocalDate = day) {
        selectDay(date)
        selected = id
        state["selected"] = id
        error = null
    }

    fun showLinkedOccurrence(id: String?, date: LocalDate = day) {
        linkedDay = date
        linkedId = id
        state["linkedDay"] = date.toEpochDay()
        state["linkedId"] = id
    }

    fun edit(value: ScheduleDraft?) {
        draft = value
        state["draft"] = value?.toBundle()
    }

    fun beginEdit() {
        val value = row?.let(ScheduleDraft::from) ?: ScheduleDraft(date = day)
        state["writeId"] = selected ?: UUID.randomUUID().toString()
        edit(value)
    }

    fun save() {
        val value = draft ?: return
        if (value.error() != null) return
        val id = state.get<String>("writeId") ?: return
        val schedule = value.toSchedule(id)
        run("일정을 저장하지 못했습니다. 입력을 확인하고 다시 시도하세요.") {
            // A process can stop after SQLite commits but before the editor closes.
            val committed = selected == null && rows.any { it == schedule }
            if (!committed) rows = schedules.save(schedule, isNew = selected == null)
            edit(null)
            val returnDay = if (schedule.occursOn(day)) day else nextOccurrence(schedule, schedule.date) ?: schedule.date
            open(null, returnDay)
        }
    }

    fun delete() {
        val id = selected ?: return
        run("일정을 삭제하지 못했습니다. 다시 시도하세요.") {
            rows = schedules.delete(id)
            open(null)
        }
    }
}
