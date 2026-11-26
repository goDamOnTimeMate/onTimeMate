package com.godam.tm

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.godam.tm.demo.*
import com.godam.tm.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate

class SkeletonModel(val demo: DemoGraph, val app: AppContainer = demo.app) : ViewModel() {
    constructor() : this(DemoGraph())
    val day = DemoData.day
    var rows by mutableStateOf(emptyList<Schedule>()); private set
    var items by mutableStateOf(PreparationData()); private set
    var tasks by mutableStateOf(emptyList<TaskItem>()); private set
    var draft by mutableStateOf(""); private set
    var presets by mutableStateOf(emptyList<DepartureFavorite>()); private set
    var notice by mutableStateOf(""); private set
    var busy by mutableStateOf(false); private set
    var preparationError by mutableStateOf(false); private set
    var lookup by mutableStateOf<TravelLookup?>(null); private set
    private var request: Job? = null
    init { runAction { app.alerts.restore() } }

    private fun runAction(onSuccess: () -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                rows = app.schedules.load()
                tasks = app.tasks.load()
                draft = app.drafts.load()
                presets = app.favorites.load()
                try {
                    items = app.preparations.load()
                    preparationError = false
                } catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { preparationError = true }
                onSuccess()
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { notice = "데이터를 확인할 수 없습니다. 다시 시도하세요." }
        }
    }
    fun check(item: PreparationItem, date: LocalDate) = runAction {
        app.preparations.setChecked(item.id, date, !items.isChecked(item.id, date))
        app.alerts.refreshPreparations()
    }
    fun toggle(task: TaskItem) = runAction { app.tasks.setCompleted(task.id, !task.completed) }
    fun saveDraft(value: String) = runAction { app.drafts.save(value); notice = "초안을 저장했습니다." }
    fun save(id: String?, title: String, estimate: TravelEstimate?, date: LocalDate, onSaved: () -> Unit) = runAction(onSaved) {
        val previous = id?.let { key -> rows.single { it.id == key } }
        val plan = estimate?.let {
            val template = previous?.departure ?: requireNotNull(DemoData.schedule.departure)
            template.copy(estimate = it, refreshOnConnect = !app.network.online() || it.fromCache)
        } ?: previous?.departure
        val row = previous?.copy(title = title.trim(), departure = plan)
            ?: Schedule(title = title.trim(), date = date, startMinute = 570, endMinute = 660, departure = plan)
        app.schedules.save(row, previous == null)
    }
    fun simulatePreparationFailure(fail: Boolean) = runAction { demo.preparations.failRead = fail }
    fun remove(id: String) = runAction { app.schedules.delete(id) }
    fun connectivity(online: Boolean) = runAction {
        val wasOnline = demo.source.online()
        demo.source.connected.value = online
        if (online && !wasOnline) app.refresh.refresh(rows, true)
    }
    fun permission(allowed: Boolean) = runAction {
        demo.delivery.permission = AlarmAccess(allowed, allowed)
        app.alerts.restore()
    }
    fun calculate(route: RouteInput) {
        cancelLookup()
        val query = route.resolve(app.clock.instant()) ?: return
        request = viewModelScope.launch {
            busy = true
            try { lookup = app.travel.lookup(query, app.network.online()) }
            finally { busy = false }
        }
    }
    fun cancelLookup() { request?.cancel(); request = null; lookup = null; busy = false }
    fun applyEstimate(row: Schedule, estimate: TravelEstimate) = runAction {
        val plan = row.departure ?: DemoData.schedule.departure!!
        app.schedules.save(row.copy(departure = plan.copy(estimate = estimate,
            refreshOnConnect = !demo.source.online() || estimate.fromCache)), false)
    }
}


