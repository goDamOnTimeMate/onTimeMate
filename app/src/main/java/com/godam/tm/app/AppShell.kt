package com.godam.tm.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.godam.tm.DetailLink
import java.time.LocalDate

/** 화면끼리 이동할 때 쓰는 함수 묶음. */
internal class Navigator(
    val open: (Page) -> Unit,
    val back: () -> Unit,
    val close: (Page) -> Unit,
    val select: (Tab) -> Unit,
    /** 캘린더 탭으로 가서 해당 날짜에 등록 시트를 띄운다. */
    val register: (LocalDate) -> Unit,
)

@Composable
internal fun AppShell(
    model: AppModel,
    link: DetailLink?,
    consumeLink: () -> Unit,
    permissionTools: @Composable () -> Unit,
    lookup: DepartureLookupUi = DepartureLookupUi.Saved,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var stack by rememberSaveable(stateSaver = PageStackSaver) { mutableStateOf(emptyList<Page>()) }
    var calendarDay by rememberSaveable { mutableLongStateOf(model.today().toEpochDay()) }
    var registerDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var registerWeekly by rememberSaveable { mutableStateOf(false) }
    val prefs by model.prefs.collectAsState()
    val holder = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }

    var dirtyForms by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    fun markDirty(key: String, dirty: Boolean) {
        if (dirty != (key in dirtyForms))
            dirtyForms = ArrayList(if (dirty) dirtyForms + key else dirtyForms - key)
    }
    var pendingDestination by rememberSaveable { mutableStateOf<String?>(null) }
    var editingMate by rememberSaveable { mutableStateOf(false) }

    if (editingMate || (prefs.mascot == null && link == null && stack.none { it is Page.Detail && it.fromNotification })) {
        val close = { editingMate = false; model.clearMascotError() }
        BackHandler(enabled = editingMate || model.mascotSaving) {
            if (!model.mascotSaving) close()
        }
        MateSelectionScreen(
            initialMate = prefs.mascot,
            saving = model.mascotSaving,
            saveError = model.mascotSaveError,
            onCancel = close.takeIf { editingMate },
            onConfirm = { model.saveMascot(it, close) },
        )
        return
    }

    val nav = remember {
        fun close(page: Page) {
            val index = stack.lastIndexOf(page)
            if (index < 0) return
            stack = stack.toMutableList().apply { removeAt(index) }
            if (page !in stack) {
                holder.removeState(page.encode())
                markDirty(page.encode(), false)
            }
        }

        fun clearStack() {
            stack.forEach { holder.removeState(it.encode()) }
            stack = emptyList()
            holder.removeState("registration")
            registerDay = null
            dirtyForms = arrayListOf()
        }

        Navigator(
            open = { page -> if (stack.lastOrNull() != page) stack = stack + page },
            back = { stack.lastOrNull()?.let(::close) },
            close = ::close,
            select = { clearStack(); tab = it },
            register = { day ->
                clearStack()
                tab = Tab.CALENDAR
                calendarDay = day.toEpochDay()
                registerWeekly = false
                registerDay = day.toEpochDay()
            },
        )
    }

    val notificationOpen = stack.any { it is Page.Detail && it.fromNotification }
    LaunchedEffect(link) {
        if (link != null) {
            pendingDestination = null
            val next = Page.Detail(link.id, link.date, fromNotification = true)
            val current = stack.lastOrNull()
            if (current != next) {
                if (current is Page.Detail && current.fromNotification) nav.close(current)
                nav.open(next)
            }
            consumeLink()
        }
    }
    // 처음 설치했을 때 한 번만 권한 안내를 보여 준다.
    LaunchedEffect(prefs.permissionsShown, link, notificationOpen) {
        if (!prefs.permissionsShown && link == null && !notificationOpen && Page.Permissions !in stack)
            nav.open(Page.Permissions)
    }
    LaunchedEffect(model.message) {
        model.message?.let { snackbar.showSnackbar(it); model.message = null }
    }
    val page = stack.lastOrNull()
    fun go(destination: String) {
        when (destination) {
            "back" -> nav.back()
            "register" -> nav.register(LocalDate.ofEpochDay(calendarDay))
            else -> nav.select(Tab.valueOf(destination))
        }
    }
    fun request(destination: String) {
        if (page == Page.Suggestion && model.suggestionBusy) return
        if (model.busy && (page != null || registerDay != null)) return
        val losesDraft = if (destination == "back") page?.encode() in dirtyForms else dirtyForms.isNotEmpty()
        if (losesDraft) pendingDestination = destination else go(destination)
    }
    val activity = androidx.activity.compose.LocalActivity.current
    var exitPressedAt by remember(tab, page, registerDay) { mutableLongStateOf(-2000L) }
    BackHandler {
        when {
            // 알림 상세만 닫을 때는 뒤에 열려 있는 편집이나 등록을 그대로 둔다.
            page is Page.Detail && page.fromNotification -> nav.back()
            page != null -> request("back")
            tab != Tab.HOME -> nav.select(Tab.HOME)
            else -> {
                val now = android.os.SystemClock.elapsedRealtime()
                if (now - exitPressedAt < 2000) activity?.finish()
                else {
                    exitPressedAt = now
                    activity?.let { android.widget.Toast.makeText(it, "한 번 더 누르면 앱이 종료돼요.", android.widget.Toast.LENGTH_SHORT).show() }
                }
            }
        }
    }
    pendingDestination?.let { destination ->
        AlertDialog(onDismissRequest = { pendingDestination = null }, title = { Text("작성한 내용을 버리고 이동할까요?") },
            confirmButton = { TextButton({
                pendingDestination = null
                go(destination)
            }, enabled = !model.busy) { Text("버리기") } },
            dismissButton = { TextButton({ pendingDestination = null }) { Text("계속 작성") } })
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (page != Page.Permissions || prefs.permissionsShown)
                BottomTabs(tab, { request(it.name) }) { request("register") }
        },
    ) { inset ->
        Box(Modifier.padding(inset).fillMaxSize()) {
            holder.SaveableStateProvider(page?.encode() ?: tab.name) {
                when (page) {
                    null -> when (tab) {
                        Tab.HOME -> HomeScreen(model, nav, lookup)
                        Tab.CALENDAR -> CalendarScreen(model, nav, LocalDate.ofEpochDay(calendarDay),
                            registerWeekly = {
                                registerWeekly = true
                                registerDay = it.toEpochDay()
                            },
                            select = { calendarDay = it.toEpochDay() },
                        )
                        Tab.TODO -> TodoScreen(model, LocalDate.ofEpochDay(calendarDay)) { calendarDay = it.toEpochDay() }
                        Tab.MY -> MyScreen(model, nav, changeMate = { editingMate = true })
                    }
                    is Page.Detail -> DetailScreen(model, nav, page)
                    is Page.Edit -> EditScreen(model, page.id, onDirty = { markDirty(page.encode(), it) }, close = { nav.close(page) }) { saved ->
                        val parent = stack.getOrNull(stack.lastIndexOf(page) - 1)
                        nav.close(page)
                        if (parent is Page.Detail && parent.id == page.id && parent.day == page.day && !saved.occursOn(page.day))
                            nav.close(parent)
                    }
                    Page.Settings -> SettingsScreen(model, nav)
                    Page.Suggestion -> SuggestionScreen(model, { markDirty(page.encode(), it) }) { request("back") }
                    Page.Permissions -> PermissionScreen(model, nav, permissionTools)
                }
            }
        }
    }
    if (!notificationOpen) registerDay?.let { day ->
        holder.SaveableStateProvider("registration") {
            RegisterSheet(model, LocalDate.ofEpochDay(day), weekly = registerWeekly, onDirty = { markDirty("registration", it) }, close = {
                markDirty("registration", false)
                registerDay = null
                holder.removeState("registration")
            })
        }
    }
}

@Composable
private fun BottomTabs(current: Tab, select: (Tab) -> Unit, add: () -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest, tonalElevation = 0.dp) {
        TabItem(Tab.HOME, Icons.Filled.Home, current, select)
        TabItem(Tab.CALENDAR, Icons.Filled.DateRange, current, select)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            FilledIconButton(onClick = add, modifier = Modifier.size(52.dp).semantics { contentDescription = "일정 추가" },
                shape = CircleShape) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(28.dp))
            }
        }
        TabItem(Tab.TODO, Icons.Filled.CheckCircle, current, select)
        TabItem(Tab.MY, Icons.Filled.Person, current, select)
    }
}

@Composable
private fun RowScope.TabItem(tab: Tab, icon: ImageVector, current: Tab, select: (Tab) -> Unit) {
    NavigationBarItem(
        selected = tab == current,
        onClick = { select(tab) },
        icon = { Icon(icon, contentDescription = null) },
        label = { Text(tab.label) },
        colors = NavigationBarItemDefaults.colors(
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}
