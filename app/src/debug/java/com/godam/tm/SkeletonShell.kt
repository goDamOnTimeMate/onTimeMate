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
import com.godam.tm.ui.DraftSaver
import com.godam.tm.ui.ScheduleCalendar
import com.godam.tm.ui.ScheduleDetail
import com.godam.tm.ui.ScheduleEditor
import com.godam.tm.ui.ScheduleQuickEntry
import com.godam.tm.ui.calendarDayAfterSave
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate

private enum class Page { HOME, CALENDAR, CHECKS, MY, DETAIL, EDIT, CALC, DRAFT }
private val tabs = listOf(Page.HOME to "홈", Page.CALENDAR to "캘린더", Page.CHECKS to "할 일", Page.MY to "마이")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SkeletonShell(model: SkeletonModel, link: DetailLink?, consumed: () -> Unit, exit: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    var tab by rememberSaveable { mutableStateOf(Page.HOME) }
    var calcReturn by rememberSaveable { mutableStateOf(Page.HOME) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var dayNumber by rememberSaveable { mutableLongStateOf(model.day.toEpochDay()) }
    val date = LocalDate.ofEpochDay(dayNumber)
    val row = model.rows.find { it.id == selected }
    val online by remember(model) { model.app.network.changes() }.collectAsState(model.app.network.online())
    fun newDraft() = ScheduleDraft(date = date, startMinute = 570, endMinute = 660)
    var form by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(newDraft()) }
    var initialForm by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(newDraft()) }
    val context = LocalContext.current
    var presetId by rememberSaveable { mutableStateOf<String?>(null) }
    var candidateId by rememberSaveable { mutableStateOf<String?>(null) }
    val preset = model.presets.find { it.id == presetId }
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
    var interruptedDialog by rememberSaveable { mutableStateOf("") }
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
            interruptedDialog = dialog
        }
        dialog = ""
        openDetail(id, day)
    }
    LaunchedEffect(link) { link?.let { openNotification(it.id, it.date); consumed() } }
    fun navigate(to: Page, add: Boolean = false) {
        interruptedPage = null
        interruptedDialog = ""
        model.cancelLookup()
        page = to
        if (tabs.any { it.first == to }) tab = to
        if (add) {
            selected = null
            form = newDraft(); initialForm = form; seconds = null; presetId = null
            dialog = "quick"
        }
    }
    fun request(to: Page, add: Boolean = false) {
        if (model.updating || model.loadError) return
        val protectedPage = interruptedPage ?: page
        val dirtyEditor = (protectedPage == Page.EDIT || protectedPage == Page.CALC && calcReturn == Page.EDIT) &&
            (form != initialForm || seconds != null || presetId != null)
        val dirtyCalculation = protectedPage == Page.CALC && manualMinutes.isNotEmpty()
        val dirtyQuickEntry = interruptedDialog == "quick" && form.title.isNotEmpty()
        if (dirtyEditor && to != Page.EDIT || dirtyCalculation || dirtyQuickEntry || protectedPage == Page.DRAFT && draft != model.draft) {
            target = to; pendingAdd = add; dialog = "discard"
        } else navigate(to, add)
    }
    fun calculation(from: Page) {
        calcReturn = from
        manualMinutes = ""
        model.cancelLookup()
        page = Page.CALC
    }
    fun dismissDialog() {
        if (dialog == "permission") model.restoreAlerts()
        dialog = ""
    }
    BackHandler {
        when {
            model.updating -> Unit
            dialog.isNotEmpty() -> dismissDialog()
            interruptedPage != null -> {
                page = requireNotNull(interruptedPage)
                selected = interruptedId
                detailDay = interruptedDay
                dialog = interruptedDialog
                interruptedDialog = ""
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
                val enabled = !model.updating && !model.loadError
                if (index == 2) NavigationBarItem(false, { request(Page.CALENDAR, true) }, icon = { Text("＋") }, label = { Text("등록") }, enabled = enabled)
                NavigationBarItem(tab == dest, { request(dest) }, icon = { Text(label) }, enabled = enabled)
            }
        }
    }) { inset ->
        stateHolder.SaveableStateProvider(if (interruptedPage != null) "notification" else page.name) {
            Column(Modifier.padding(inset).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("onTimeMate · 모의 데이터", style = MaterialTheme.typography.labelMedium)
                if (!online) Text("오프라인 · 저장한 일정을 사용합니다.")
                if (model.loading) {
                    LinearProgressIndicator()
                    Text("일정과 알림을 불러오는 중")
                } else if (model.loadError) {
                    Text("일정 목록을 불러오지 못했습니다.")
                    Button(model::reload) { Text("다시 불러오기") }
                } else when (page) {
                    Page.HOME -> HomePane(model, { openDetail(it, model.day) }, { selected = it; calculation(Page.HOME) },
                        { request(Page.CALENDAR, true) })
                    Page.CALENDAR -> {
                        TextButton({ context.startActivity(android.content.Intent(context, LocalScheduleActivity::class.java)) }) {
                            Text("기기에 저장한 일정 열기")
                        }
                        ScheduleCalendar(model.rows, date, { dayNumber = it.toEpochDay() }, { openDetail(it,date) })
                    }
                    Page.CHECKS -> ChecklistsScreen(model, date)
                    Page.MY -> SettingsPane(model, { dialog = "permission" }, ::openNotification,
                        { draft = model.draft; page = Page.DRAFT })
                    Page.DETAIL -> ScheduleDetail(row, LocalDate.ofEpochDay(detailDay)) { schedule, occurrence ->
                        ChecklistPane(model, schedule, occurrence)
                        OccurrenceAlerts(model, schedule, occurrence)
                        if (interruptedPage == null) {
                            Button({ form = ScheduleDraft.from(schedule); initialForm = form; seconds = null; presetId = null; page = Page.EDIT }) { Text("일정 수정") }
                            TextButton({ calculation(Page.DETAIL) }) { Text("출발 시각 계산") }
                            TextButton({ dialog = "delete" }) { Text("일정 삭제") }
                        }
                    }
                    Page.EDIT -> {
                        Text("일정 편집", style = MaterialTheme.typography.titleLarge)
                        ScheduleEditor(form, model.updating, { form = it }, onSave = {
                            val estimate = seconds?.let { TravelEstimate(it, fetched?.let(java.time.Instant::ofEpochMilli), cached) }
                            model.save(selected, form, estimate, preset) { saved ->
                                dayNumber = saved.calendarDayAfterSave(date).toEpochDay()
                                navigate(Page.CALENDAR)
                            }
                        }) {
                            TextButton({ candidateId = presetId ?: model.presets.firstOrNull()?.id; dialog = "preset" }, enabled = !model.updating) { Text("자주 쓰는 항목") }
                            TextButton({ calculation(Page.EDIT) }, enabled = !model.updating) { Text("출발 시각 계산") }
                        }
                    }
                    Page.CALC -> DeparturePane(model, preset?.route?.takeIf { calcReturn == Page.EDIT }
                        ?: row?.departure?.route ?: com.godam.tm.demo.DemoData.route, manualMinutes, { manualMinutes = it }) { estimate ->
                        if (calcReturn == Page.EDIT) {
                            seconds = estimate.seconds; cached = estimate.fromCache; fetched = estimate.fetchedAt?.toEpochMilli()
                            navigate(calcReturn)
                        } else if (row != null) model.applyEstimate(row,estimate) { navigate(calcReturn) }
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
    if (dialog == "quick") {
        ScheduleQuickEntry(form, { form = it }, expand = {
            dialog = ""
            page = Page.EDIT
        }, close = {
            form = initialForm
            dialog = ""
        })
    } else if (dialog == "preset") {
        ModalBottomSheet(onDismissRequest = { dialog = "" }) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("자주 쓰는 항목")
                if (model.presets.isEmpty()) Text("저장된 항목이 없습니다.")
                model.presets.forEach {
                    FilterChip(it.id == candidateId, { candidateId = it.id }, { Text(it.name) })
                }
                Button({
                    model.presets.find { it.id == candidateId }?.let {
                        presetId = it.id; form = FavoriteTemplates.apply(form, it)
                        seconds = null; fetched = null; cached = false
                    }
                    dialog = ""
                }, enabled = candidateId != null) { Text("확인") }
                TextButton({ dialog = "" }) { Text("취소") }
            }
        }
    } else if (dialog.isNotEmpty()) {
        val message = when(dialog) {
            "permission" -> "모의 알림 권한 변경"
            "delete" -> "이 일정 전체를 삭제할까요?"
            else -> "변경 내용을 버릴까요?"
        }
        AlertDialog(onDismissRequest = ::dismissDialog, title = { Text(message) },
            confirmButton = { TextButton({
                val action = dialog
                dialog = ""
                when(action) {
                    "permission" -> model.permission(!model.app.alerts.state.value.access.allowed)
                    "delete" -> selected?.let { model.remove(it) { navigate(tab) } }
                    "discard" -> navigate(target,pendingAdd)
                }
            }) { Text("확인") } },
            dismissButton = { TextButton(::dismissDialog) { Text("취소") } })
    }
}

