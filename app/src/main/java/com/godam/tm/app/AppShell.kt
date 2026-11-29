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
internal fun AppShell(model: AppModel, link: DetailLink?, consumeLink: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var stack by rememberSaveable(stateSaver = PageStackSaver) { mutableStateOf(emptyList<Page>()) }
    var calendarDay by rememberSaveable { mutableLongStateOf(model.today().toEpochDay()) }
    var registerDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var registerWeekly by rememberSaveable { mutableStateOf(false) }
    val prefs by model.prefs.collectAsState()
    val holder = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }

    val nav = remember {
        fun close(page: Page) {
            val index = stack.lastIndexOf(page)
            if (index < 0) return
            stack = stack.toMutableList().apply { removeAt(index) }
            if (page !in stack) holder.removeState(page.encode())
        }

        fun clearStack() {
            stack.forEach { holder.removeState(it.encode()) }
            stack = emptyList()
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
    BackHandler(stack.isNotEmpty() || tab != Tab.HOME) {
        if (stack.isNotEmpty()) nav.back() else tab = Tab.HOME
    }

    val page = stack.lastOrNull()
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { if (page == null) BottomTabs(tab, nav.select) { nav.register(LocalDate.ofEpochDay(calendarDay)) } },
    ) { inset ->
        Box(Modifier.padding(inset).fillMaxSize()) {
            holder.SaveableStateProvider(page?.encode() ?: tab.name) {
                when (page) {
                    null -> when (tab) {
                        Tab.HOME -> HomeScreen(model, nav)
                        Tab.CALENDAR -> CalendarScreen(model, nav, LocalDate.ofEpochDay(calendarDay),
                            registerWeekly = {
                                registerWeekly = true
                                registerDay = it.toEpochDay()
                            },
                            select = { calendarDay = it.toEpochDay() },
                        )
                        Tab.TODO -> TodoScreen(model)
                        Tab.MY -> MyScreen(model, nav)
                    }
                    is Page.Detail -> DetailScreen(model, nav, page)
                    is Page.Edit -> EditScreen(model, page.id, close = { nav.close(page) }) { saved ->
                        val parent = stack.getOrNull(stack.lastIndexOf(page) - 1)
                        nav.close(page)
                        if (parent is Page.Detail && parent.id == page.id && parent.day == page.day && !saved.occursOn(page.day))
                            nav.close(parent)
                    }
                    Page.Settings -> SettingsScreen(model, nav)
                    Page.Suggestion -> SuggestionScreen(model, nav)
                    Page.Permissions -> PermissionScreen(model, nav)
                }
            }
        }
    }
    if (!notificationOpen) registerDay?.let { day ->
        holder.SaveableStateProvider("registration") {
            RegisterSheet(model, LocalDate.ofEpochDay(day), weekly = registerWeekly, close = {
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
        colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer),
    )
}
