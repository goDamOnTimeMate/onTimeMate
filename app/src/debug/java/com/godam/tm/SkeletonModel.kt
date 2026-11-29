package com.godam.tm

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.godam.tm.demo.*
import com.godam.tm.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class SkeletonModel(val demo: DemoGraph, val app: AppContainer = demo.app) : ViewModel() {
    constructor() : this(DemoGraph())
    val day: LocalDate get() = LocalDate.now(app.clock)
    var rows by mutableStateOf(emptyList<Schedule>()); private set
    var items by mutableStateOf(PreparationData()); private set
    var tasks by mutableStateOf(emptyList<TaskItem>()); private set
    var draft by mutableStateOf(""); private set
    var presets by mutableStateOf(emptyList<DepartureFavorite>()); private set
    var preferences by mutableStateOf(UserPreferences()); private set
    var notice by mutableStateOf(""); private set
    var busy by mutableStateOf(false); private set
    var updating by mutableStateOf(false); private set
    var loading by mutableStateOf(true); private set
    var loadError by mutableStateOf(false); private set
    var preparationError by mutableStateOf(false); private set
    var lookup by mutableStateOf<TravelLookup?>(null); private set
    private var request: Job? = null
    init { reload() }

    private suspend fun readSnapshot() {
        rows = app.schedules.load()
        tasks = app.tasks.load()
        draft = app.drafts.load()
        presets = app.favorites.load()
        try {
            items = app.preparations.load()
            preparationError = false
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { preparationError = true }
    }

    fun reload() {
        if (updating) return
        loading = true
        loadError = false
        updating = true
        viewModelScope.launch {
            try {
                preferences = withContext(Dispatchers.IO) { app.preferences.load() }
                readSnapshot()
                app.alerts.restore()
            }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { loadError = true }
            finally { loading = false; updating = false }
        }
    }

    private fun runAction(onSuccess: () -> Unit = {}, block: suspend () -> Unit) {
        if (updating) return
        updating = true
        notice = ""
        viewModelScope.launch {
            try {
                block()
                onSuccess()
                readSnapshot()
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { notice = "데이터를 확인할 수 없습니다. 다시 시도하세요." }
            finally { updating = false }
        }
    }
    fun check(item: PreparationItem, date: LocalDate) = runAction {
        app.preparations.setChecked(item.id, date, !items.isChecked(item.id, date))
        app.alerts.refreshPreparations()
    }
    fun toggle(task: TaskItem) = runAction { app.tasks.setCompleted(task.id, !task.completed) }
    fun saveDraft(value: String) = runAction { app.drafts.save(value); notice = "초안을 저장했습니다." }

    fun saveDepartureDefaults(minutes: Int, mode: TravelMode) = runAction {
        val updated = preferences.copy(departure = preferences.departure.copy(preparationMinutes = minutes, mode = mode))
        withContext(Dispatchers.IO) { app.preferences.save(updated) }
        preferences = updated
        notice = "기본 출발 설정을 저장했습니다."
    }

    internal fun departureTemplate(row: Schedule?, preset: DepartureFavorite? = null): DeparturePlan {
        val demoPlan = requireNotNull(DemoData.schedule.departure)
        if (preset != null) return demoPlan.copy(route = preset.route, preparationMinutes = preset.preparationMinutes)
        if (row != null) return row.departure ?: demoPlan
        val defaults = preferences.departure
        return demoPlan.copy(route = demoPlan.route.copy(mode = defaults.mode), preparationMinutes = defaults.preparationMinutes)
    }
    fun save(id: String?, title: String, estimate: TravelEstimate?, date: LocalDate, preset: DepartureFavorite?,
             onSaved: () -> Unit) = runAction(onSaved) {
        val previous = id?.let { key -> rows.single { it.id == key } }
        val original = previous?.let(ScheduleDraft::from) ?: ScheduleDraft(date = date, startMinute = 570, endMinute = 660)
        val draft = preset?.let { FavoriteTemplates.apply(original, it) } ?: original
        val template = departureTemplate(previous, preset)
        val plan = estimate?.let { template.copy(estimate = it, refreshOnConnect = !app.network.online() || it.fromCache) }
            ?: draft.departure
        val edited = draft.copy(title = title, departure = plan)
        rows = app.schedules.save(if (id == null) edited.toSchedule() else edited.toSchedule(id), previous == null)
    }
    fun simulatePreparationFailure(fail: Boolean) = runAction { demo.preparations.failRead = fail }
    fun restoreAlerts() = runAction { app.alerts.restore() }
    fun complete(id: String, date: LocalDate) = runAction { app.alerts.complete(id, date) }
    fun snooze(id: String, date: LocalDate) = runAction { app.alerts.snooze(id, date) }
    fun remove(id: String, onRemoved: () -> Unit) = runAction(onRemoved) { rows = app.schedules.delete(id) }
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
    fun applyEstimate(row: Schedule, estimate: TravelEstimate, onSaved: () -> Unit) = runAction(onSaved) {
        val plan = row.departure ?: DemoData.schedule.departure!!
        app.schedules.save(row.copy(departure = plan.copy(estimate = estimate,
            refreshOnConnect = !demo.source.online() || estimate.fromCache)), false)
    }
}


