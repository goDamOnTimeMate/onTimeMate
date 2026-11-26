package com.godam.tm

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.*
import java.time.LocalDate

private enum class Page { HOME, CALENDAR, CHECKS, MY, DETAIL, EDIT, CALC, DRAFT }
private val tabs = listOf(Page.HOME to "홈", Page.CALENDAR to "캘린더", Page.CHECKS to "할 일", Page.MY to "마이")

@Composable
internal fun SkeletonShell(model: SkeletonModel, link: DetailLink?, consumed: () -> Unit, exit: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    var tab by rememberSaveable { mutableStateOf(Page.HOME) }
    var calcReturn by rememberSaveable { mutableStateOf(Page.HOME) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var dayNumber by rememberSaveable { mutableLongStateOf(model.day.toEpochDay()) }
    val date = LocalDate.ofEpochDay(dayNumber)
    val row = model.rows.find { it.id == selected }
    var title by rememberSaveable { mutableStateOf("") }
    var initialTitle by rememberSaveable { mutableStateOf("") }
    var seconds by rememberSaveable { mutableStateOf<Long?>(null) }
    var cached by rememberSaveable { mutableStateOf(false) }
    var fetched by rememberSaveable { mutableStateOf<Long?>(null) }
    var draft by rememberSaveable { mutableStateOf("") }
    var manualMinutes by rememberSaveable { mutableStateOf("") }
    var dialog by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf(Page.HOME) }
    var pendingAdd by rememberSaveable { mutableStateOf(false) }
    var lastBack by remember { mutableLongStateOf(-3000L) }
    var exitHint by remember { mutableStateOf(false) }
    var detailDay by rememberSaveable { mutableLongStateOf(model.day.toEpochDay()) }
    var interruptedPage by rememberSaveable { mutableStateOf<Page?>(null) }
    var interruptedId by rememberSaveable { mutableStateOf<String?>(null) }
    var interruptedDay by rememberSaveable { mutableLongStateOf(detailDay) }
    val stateHolder = rememberSaveableStateHolder()
    fun openDetail(id: String, day: LocalDate) {
        selected = id
        detailDay = day.toEpochDay()
        page = Page.DETAIL
    }
    fun openNotification(id: String, day: LocalDate) {
        if (interruptedPage == null) {
            interruptedPage = page
            interruptedId = selected
            interruptedDay = detailDay
        }
        model.cancelLookup()
        openDetail(id, day)
    }
    LaunchedEffect(link) { link?.let { openNotification(it.id, it.date); consumed() } }
    fun navigate(to: Page, add: Boolean = false) {
        interruptedPage = null
        model.cancelLookup()
        page = to
        if (tabs.any { it.first == to }) tab = to
        if (add) {
            selected = null
            title = ""; initialTitle = ""; seconds = null
            dialog = "quick"
        }
    }
    fun request(to: Page, add: Boolean = false) {
        val protectedPage = interruptedPage ?: page
        val dirtyEditor = (protectedPage == Page.EDIT || protectedPage == Page.CALC && calcReturn == Page.EDIT) &&
            (title != initialTitle || seconds != null)
        val dirtyCalculation = protectedPage == Page.CALC && manualMinutes.isNotEmpty()
        if (dirtyEditor && to != Page.EDIT || dirtyCalculation || protectedPage == Page.DRAFT && draft != model.draft) {
            target = to; pendingAdd = add; dialog = "discard"
        } else navigate(to, add)
    }
    fun calculation(from: Page) {
        calcReturn = from
        manualMinutes = ""
        model.cancelLookup()
        page = Page.CALC
    }
    BackHandler {
        when {
            dialog.isNotEmpty() -> dialog = ""
            interruptedPage != null -> {
                page = requireNotNull(interruptedPage)
                selected = interruptedId
                detailDay = interruptedDay
                interruptedPage = null
            }
            page == Page.CALC -> request(calcReturn)
            page != tab -> request(tab)
            tab != Page.HOME -> request(Page.HOME)
            SystemClock.elapsedRealtime() - lastBack < 2000 -> exit()
            else -> { lastBack = SystemClock.elapsedRealtime(); exitHint = true }
        }
    }
    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEachIndexed { index, (dest, label) ->
                if (index == 2) NavigationBarItem(false, { request(Page.CALENDAR, true) }, icon = { Text("＋") }, label = { Text("등록") })
                NavigationBarItem(tab == dest, { request(dest) }, icon = { Text(label) })
            }
        }
    }) { inset ->
        stateHolder.SaveableStateProvider(page.name) {
            Column(Modifier.padding(inset).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("onTimeMate · 모의 데이터", style = MaterialTheme.typography.labelMedium)
                when (page) {
                    Page.HOME -> HomePane(model, { openDetail(it, model.day) }, { selected = it; calculation(Page.HOME) })
                    Page.CALENDAR -> CalendarPane(model.rows, date, { dayNumber = it.toEpochDay() }, { openDetail(it,date) })
                    Page.CHECKS -> {
                        Text("준비물 · 할 일", style = MaterialTheme.typography.titleLarge)
                        model.rows.filter { it.occursOn(date) }.forEach { Text(it.title); ChecklistPane(model, it, date) }
                        model.tasks.filter { it.day == date }.forEach { task ->
                            TextButton({ model.toggle(task) }) { Text((if (task.completed) "완료 · " else "할 일 · ") + task.name) }
                        }
                    }
                    Page.MY -> SettingsPane(model, { dialog = "permission" }, {
                        val alarm = model.app.alerts.state.value.entries.firstOrNull { entry ->
                            entry.scheduleId == it && entry.phase == AlarmPhase.WAITING
                        }
                        if (alarm != null) openNotification(it, alarm.day)
                    }, { draft = model.draft; page = Page.DRAFT })
                    Page.DETAIL -> if (row == null || !row.occursOn(LocalDate.ofEpochDay(detailDay))) Text("해당 일정이 없습니다.") else {
                        Text(row.title, style = MaterialTheme.typography.titleLarge)
                        ChecklistPane(model, row, LocalDate.ofEpochDay(detailDay))
                        if (interruptedPage == null) {
                            Button({ initialTitle = row.title; title = row.title; seconds = null; page = Page.EDIT }) { Text("일정 수정") }
                            TextButton({ calculation(Page.DETAIL) }) { Text("출발 시각 계산") }
                            TextButton({ dialog = "delete" }) { Text("일정 삭제") }
                        }
                    }
                    Page.EDIT -> EditorPane(title, { title = it }, { dialog = "preset" }, { calculation(Page.EDIT) }) {
                        val estimate = seconds?.let { TravelEstimate(it, fetched?.let(java.time.Instant::ofEpochMilli), cached) }
                        model.save(selected, title, estimate, date) { navigate(Page.CALENDAR) }
                    }
                    Page.CALC -> DeparturePane(model, row, manualMinutes, { manualMinutes = it }) { estimate ->
                        if (calcReturn == Page.EDIT) {
                            seconds = estimate.seconds; cached = estimate.fromCache; fetched = estimate.fetchedAt?.toEpochMilli()
                        } else if (row != null) model.applyEstimate(row,estimate)
                        navigate(calcReturn)
                    }
                    Page.DRAFT -> {
                        OutlinedTextField(draft, { draft = it }, label = { Text("건의 내용") })
                        Button({ model.saveDraft(draft) }, enabled = draft.length <= 2000) { Text("초안 저장") }
                    }
                }
                if (model.notice.isNotEmpty()) Text(model.notice)
                if (exitHint && page == Page.HOME) Text("2초 안에 뒤로가기를 다시 누르면 종료합니다.")
            }
        }
    }
    if (dialog.isNotEmpty()) {
        val message = when(dialog) {
            "quick" -> "선택한 날짜에 일정 등록"
            "preset" -> model.presets.firstOrNull()?.let { "자주 쓰는 항목 · ${it.name}" } ?: "저장된 항목이 없습니다."
            "permission" -> "모의 알림 권한 변경"
            "delete" -> "이 일정 전체를 삭제할까요?"
            else -> "변경 내용을 버릴까요?"
        }
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text(message) },
            confirmButton = { TextButton({
                val action = dialog
                dialog = ""
                when(action) {
                    "quick" -> page = Page.EDIT
                    "preset" -> model.presets.firstOrNull()?.let {
                        title = it.schedule?.title ?: title
                        seconds = null; fetched = null; cached = false
                    }
                    "permission" -> model.permission(!model.demo.delivery.permission.allowed)
                    "delete" -> { selected?.let(model::remove); navigate(tab) }
                    "discard" -> navigate(target,pendingAdd)
                }
            }) { Text("확인") } },
            dismissButton = { TextButton({ dialog = "" }) { Text("취소") } })
    }
}

