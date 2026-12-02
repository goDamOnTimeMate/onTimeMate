package com.godam.tm.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.godam.tm.data.LocalScheduleServices
import com.godam.tm.data.SharedPreferenceStore
import com.godam.tm.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

internal enum class CalendarLoad { LOADING, READY, FAILED }

/** 하단 탭 화면들이 함께 쓰는 상태. 일정 목록은 저장소의 StateFlow를 그대로 구독한다. */
internal class AppModel(
    private val services: LocalScheduleServices,
    private val settings: SharedPreferenceStore,
    val places: PlaceSearch,
    val clock: Clock,
    private val travel: TravelTimeService,
    private val network: NetworkStatus,
    private val departureRefresh: RefreshNextDeparture,
    private val suggestionSender: SuggestionSender? = null,
) : ViewModel() {
    val rows: StateFlow<List<Schedule>> = services.scheduleRows
    val prefs: StateFlow<UserPreferences> = settings.state
    val alerts get() = services.alerts.state

    var preparations by mutableStateOf(PreparationData()); private set
    var preparationError by mutableStateOf(false); private set
    var tasks by mutableStateOf(emptyList<TaskItem>()); private set
    var suggestionDraft by mutableStateOf(SavedSuggestion()); private set
    var suggestionLoaded by mutableStateOf(false); private set
    var suggestionBusy by mutableStateOf(false); private set
    var suggestionMessage by mutableStateOf<String?>(null); private set
    val hasSuggestionServer get() = suggestionSender != null
    var calendarLoad by mutableStateOf(CalendarLoad.LOADING); private set
    var loaded by mutableStateOf(false); private set
    var startupReady by mutableStateOf(false); private set
    var busy by mutableStateOf(false); private set
    var mascotSaving by mutableStateOf(false); private set
    var mascotSaveError by mutableStateOf(false); private set

    fun saveMascot(kind: MascotKind, done: () -> Unit) {
        if (mascotSaving) return
        mascotSaving = true
        mascotSaveError = false
        viewModelScope.launch {
            try {
                queue.withLock { settings.save(settings.now().copy(mascot = kind)) }
                done()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                mascotSaveError = true
            } finally {
                mascotSaving = false
            }
        }
    }

    fun clearMascotError() { mascotSaveError = false }
    private var failedScheduleId by mutableStateOf<String?>(null)
    /** 화면 아래 스낵바로 한 번 보여 주고 지운다. */
    var message by mutableStateOf<String?>(null)

    // init보다 먼저 선언해야 한다. 아래 load()가 바로 이 큐를 쓴다.
    private val queue = Mutex()
    private var running = 0

    init {
        load()
        viewModelScope.launch {
            var wasOnline = network.online()
            network.changes().collect { online ->
                if (online && !wasOnline && loaded) {
                    try { departureRefresh.refresh(rows.value, reconnected = true) }
                    catch (cancel: CancellationException) { throw cancel }
                    catch (_: Exception) { /* The saved estimate and alarm remain available. */ }
                }
                wasOnline = online
            }
        }
    }

    var lookingUp by mutableStateOf(false); private set

    fun lookupTravel(form: ScheduleForm, force: Boolean = false, done: (TravelLookup) -> Unit) {
        if (lookingUp) return
        val query = RouteInput(form.origin, form.place, form.mode).resolve(clock.instant())
        if (query == null) {
            message = "출발지와 도착지를 검색해 좌표를 선택해 주세요."
            return
        }
        lookingUp = true
        viewModelScope.launch {
            try {
                val cached = if (force) null else travel.recent(query)
                done(if (cached == null) travel.lookup(query, network.online())
                    else TravelLookup.Unavailable(null, cached))
            }
            finally { lookingUp = false }
        }
    }

    /** 불러오기 전이거나 실패했다면 null이다. */
    var presets by mutableStateOf<List<DepartureFavorite>?>(null); private set
    var presetBusy by mutableStateOf(false); private set
    var presetError by mutableStateOf<String?>(null); private set

    fun loadPresets() = changePresets("자주 쓰는 항목을 불러오지 못했어요.") {
        presets = services.favorites.load()
    }

    /** 같은 항목이 두 번 쌓이지 않도록 저장된 목록을 다시 읽고 비교한다. */
    fun savePreset(preset: DepartureFavorite, done: () -> Unit) = changePresets("자주 쓰는 항목을 저장하지 못했어요.") {
        if (FavoriteTemplates.contains(services.favorites.load(), preset)) {
            presetError = "이미 저장된 항목이에요."
        } else {
            presets = services.favorites.save(preset.copy(id = UUID.randomUUID().toString()))
            done()
        }
    }

    fun deletePreset(id: String) = changePresets("자주 쓰는 항목을 삭제하지 못했어요.") {
        presets = services.favorites.delete(id)
    }

    fun clearPresetError() { presetError = null }

    private fun changePresets(failure: String, action: suspend () -> Unit) {
        if (presetBusy) return
        presetBusy = true
        presetError = null
        viewModelScope.launch {
            try { action() }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { presetError = failure }
            finally { presetBusy = false }
        }
    }

    fun today(): LocalDate = LocalDate.now(clock)

    fun load() = launch("일정을 불러오지 못했어요. 다시 시도해 주세요.") {
        calendarLoad = CalendarLoad.LOADING
        try {
            try {
                services.schedules.load()
                calendarLoad = CalendarLoad.READY
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                calendarLoad = CalendarLoad.FAILED
                throw failure
            }
            loadPreparations()
            tasks = services.tasks.load()
            services.alerts.restore()
            loaded = true
        } finally {
            startupReady = true
        }
    }

    fun scheduleSaveError(id: String): String? = saveError.takeIf { failedScheduleId == id }

    fun clearScheduleSaveError(id: String) {
        if (failedScheduleId == id) failedScheduleId = null
    }

    fun setScheduleColor(id: String, color: ScheduleColor) = launch("일정 색상을 저장하지 못했어요.") {
        services.setScheduleColor(id, color)
    }

    fun saveSchedule(schedule: Schedule, isNew: Boolean, items: List<String>, done: (Schedule) -> Unit = {}) =
        launch(saveError, onFailure = { failedScheduleId = schedule.id }) {
            clearScheduleSaveError(schedule.id)
            preparations = services.saveWithPreparations(schedule, isNew, items)
            services.alerts.refreshPreparations()
            message = if (isNew) "일정을 등록했어요." else "일정을 수정했어요."
            done(rows.value.first { it.id == schedule.id })
        }

    fun deleteSchedule(id: String, done: () -> Unit = {}) = launch("일정을 삭제하지 못했어요.") {
        services.schedules.delete(id)
        loadPreparations()
        tasks = services.tasks.load()
        message = "일정을 삭제했어요."
        done()
    }

    fun excludeOccurrence(id: String, day: LocalDate, done: () -> Unit) = launch("이 날짜를 제외하지 못했어요.") {
        services.excludeOccurrence(id, day)
        message = "이 날짜의 일정만 제외했어요."
        done()
    }

    fun saveOccurrenceTime(id: String, day: LocalDate, time: ScheduleTime, onResult: (String?) -> Unit) =
        launch("이 회차의 시간을 저장하지 못했어요. 다시 시도해 주세요.", onFailure = onResult) {
            services.setOccurrenceTime(id, day, time)
            message = "이 회차의 시간을 수정했어요."
            onResult(null)
        }

    fun togglePreparation(item: PreparationItem, day: LocalDate) = launch("준비물 상태를 바꾸지 못했어요.") {
        preparations = services.preparations.setChecked(item.id, day, !preparations.isChecked(item.id, day))
        services.alerts.refreshPreparations()
    }

    fun addTask(name: String, day: LocalDate, scheduleId: String?, dueMinute: Int?, done: (TaskItem) -> Unit) = launch("할 일을 추가하지 못했어요.") {
        val task = TaskItem(day = day, name = name.trim(), scheduleId = scheduleId, dueMinute = dueMinute)
        tasks = services.tasks.save(task, true)
        done(task)
    }

    fun editTask(id: String, name: String, day: LocalDate, scheduleId: String?, dueMinute: Int?, done: () -> Unit) = launch("할 일을 수정하지 못했어요.") {
        val current = tasks.first { it.id == id }
        tasks = services.tasks.save(current.copy(name = name.trim(), day = day, scheduleId = scheduleId, dueMinute = dueMinute), false)
        done()
    }

    fun toggleTask(task: TaskItem) = launch("할 일 상태를 바꾸지 못했어요.") {
        tasks = services.tasks.setCompleted(task.id, !task.completed)
    }

    fun deleteTask(task: TaskItem) = launch("할 일을 삭제하지 못했어요.") {
        tasks = services.tasks.delete(task.id)
    }

    fun loadSuggestion() = changeSuggestion("건의 내용을 불러오지 못했어요.") {
        suggestionDraft = services.drafts.state()
        suggestionLoaded = true
    }

    fun saveDraft(content: String, done: () -> Unit = {}) = changeSuggestion("건의 내용을 저장하지 못했어요.") {
        suggestionDraft = services.drafts.saveState(content)
        suggestionMessage = "임시 저장했어요."
        done()
    }

    fun submitSuggestion(content: String, online: Boolean) = changeSuggestion("건의 제출 상태를 저장하지 못했어요.") {
        val queued = services.drafts.queue(content.trim())
        suggestionDraft = queued
        val sender = suggestionSender
        if (!online || sender == null) return@changeSuggestion
        val id = checkNotNull(queued.requestId)
        try {
            sender.submit(id, queued.content)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            suggestionMessage = "접수 결과를 확인할 수 없어요."
            return@changeSuggestion
        }
        suggestionDraft = services.drafts.acknowledge(id)
        suggestionMessage = "건의사항을 접수했어요."
    }

    private fun changeSuggestion(failure: String, action: suspend () -> Unit) {
        if (suggestionBusy) return
        suggestionBusy = true
        suggestionMessage = null
        viewModelScope.launch {
            try {
                action()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                suggestionMessage = failure
            } finally {
                suggestionBusy = false
            }
        }
    }

    fun markFeatureGuideSeen(id: String, skipped: Boolean = false) = launch("사용법 완료 상태를 저장하지 못했어요.") {
        val current = settings.now()
        if (id !in current.seenFeatureGuides) {
            settings.save(current.copy(
                seenFeatureGuides = current.seenFeatureGuides + id,
                skippedFeatureGuides = if (skipped) current.skippedFeatureGuides + id else current.skippedFeatureGuides,
            ))
        }
    }

    fun updatePrefs(change: (UserPreferences) -> UserPreferences) = launch("설정을 저장하지 못했어요.") {
        settings.save(change(settings.now()))
        // 알림을 끄고 켜면 예약도 다시 맞춘다.
        services.alerts.restore()
    }

    fun snooze(id: String, day: LocalDate, done: () -> Unit = {}) = launch("알림을 다시 예약하지 못했어요.") {
        if (services.alerts.snooze(id, day)) {
            message = "5분 뒤에 다시 알려 드릴게요."
            done()
        } else {
            message = services.alerts.state.value.error ?: "알림을 다시 예약하지 못했어요."
        }
    }

    fun complete(id: String, day: LocalDate, done: () -> Unit = {}) = launch("출발 기록을 남기지 못했어요.") {
        if (services.alerts.complete(id, day)) {
            message = "잘 다녀오세요!"
            done()
        } else {
            message = services.alerts.state.value.error ?: "출발 기록을 남기지 못했어요."
        }
    }

    fun refreshAlerts() = launch("알림 상태를 확인하지 못했어요.") { services.alerts.restore() }

    /**
     * 화면으로 돌아올 때 호출한다. 잠금화면 알람처럼 다른 화면에서 체크한 준비물이나
     * 설정 앱에서 바꾼 권한을 반영한다. 일정 목록은 이미 공용 StateFlow라 따로 읽지 않는다.
     */
    fun refresh() = launch("최신 상태를 불러오지 못했어요.") {
        if (!loaded) return@launch
        loadPreparations()
        tasks = services.tasks.load()
        services.alerts.restore()
    }

    /**
     * 저장 작업은 한 번에 하나씩 순서대로 처리한다. 앞 작업이 끝나기 전에 들어온 요청도 버리지 않는다.
     * (예전에는 busy일 때 무시해서, 할 일을 빠르게 두 개 넣으면 두 번째가 사라졌다.)
     * 같은 요청이 두 번 들어가면 안 되는 저장 버튼은 화면에서 busy 동안 막는다.
     */
    private fun launch(failure: String, onFailure: (String) -> Unit = { message = it }, block: suspend () -> Unit) {
        running++
        busy = true
        viewModelScope.launch {
            try { queue.withLock { block() } }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { onFailure(failure) }
            finally { running--; busy = running > 0 }
        }
    }

    fun retryPreparations() = launch("준비물을 불러오지 못했어요.") { loadPreparations() }

    private suspend fun loadPreparations() {
        try {
            preparations = services.preparations.load()
            preparationError = false
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            preparationError = true
        }
    }

    private companion object {
        const val saveError = "일정을 저장하지 못했어요. 입력을 유지했으니 다시 저장해 주세요."
    }
}
