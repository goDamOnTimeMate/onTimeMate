package com.godam.tm.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.ScheduleColor
import com.godam.tm.domain.timeLabel
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import com.godam.tm.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.time.format.TextStyle
import java.util.Locale

/** 달력 칸. 앞뒤 빈칸은 null. 주의 시작 요일에 맞춰 7의 배수로 채운다. */
internal fun monthCells(month: YearMonth, sundayFirst: Boolean): List<LocalDate?> {
    val first = month.atDay(1).dayOfWeek
    val lead = if (sundayFirst) first.value % 7 else first.value - 1
    val days = (1..month.lengthOfMonth()).map(month::atDay)
    val cells = List<LocalDate?>(lead) { null } + days
    return cells + List((7 - cells.size % 7) % 7) { null }
}

internal fun weekHeader(sundayFirst: Boolean): List<String> =
    if (sundayFirst) listOf("일", "월", "화", "수", "목", "금", "토") else listOf("월", "화", "수", "목", "금", "토", "일")

private const val PREVIEW = 3

@Composable
internal fun CalendarScreen(model: AppModel, nav: Navigator, day: LocalDate,
                            registerWeekly: (LocalDate) -> Unit, select: (LocalDate) -> Unit, load: CalendarLoad = model.calendarLoad,
                            guideMove: (GuideStep, GuideStep?) -> Unit = { _, _ -> }, pickerGuide: Boolean = false) {
    val rows by model.rows.collectAsState()
    val prefs by model.prefs.collectAsState()
    val today = model.today()
    var showAll by rememberSaveable(day.toString()) { mutableStateOf(false) }
    var choosingMonth by rememberSaveable { mutableStateOf(false) }
    val month = YearMonth.from(day)
    val daily = rows.on(day)

    val activeGuide = LocalGuideStep.current
    val openSettings = { guideMove(GuideStep.SETTINGS, GuideStep.THEME); nav.open(Page.Settings) }
    val returnToday = { select(today); guideMove(GuideStep.RETURN_TODAY, GuideStep.MONTH) }
    val pickMonth = { choosingMonth = true; guideMove(GuideStep.MONTH, GuideStep.MONTH_PICKER) }
    val add = { guideMove(GuideStep.ADD, null); nav.register(day) }
    fun finishMonth() {
        choosingMonth = false
        guideMove(GuideStep.MONTH_PICKER, GuideStep.WEEKDAY)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            OfflineNotice("저장된 일정만 표시 중")
            BrandHeader()
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(20.dp).background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small))
            Text("캘린더", Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (day != today || activeGuide == GuideStep.RETURN_TODAY) TodayButton(returnToday)
            IconButton(openSettings, Modifier.guideAnchor(GuideStep.SETTINGS, action = openSettings)) {
                Icon(Icons.Filled.Settings, contentDescription = "캘린더 설정")
            }
        }
        Surface(Modifier.fillMaxWidth().padding(horizontal = 8.dp), shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column(Modifier.padding(horizontal = 2.dp, vertical = 4.dp)) {
                MonthHeader(month, move = { months -> select(day.plusMonths(months)) },
                    choose = pickMonth)
                MonthGrid(rows, month, day, today, prefs.weekStartsOnSunday,
                    registerWeekly = { start ->
                        guideMove(GuideStep.WEEKDAY, GuideStep.WEEKLY_FORM)
                        registerWeekly(start)
                    },
                    select = { selected ->
                        select(selected)
                        if (selected == today) guideMove(GuideStep.TODAY, GuideStep.DAY_LIST)
                    })
            }
        }
        Spacer(Modifier.height(20.dp))
        SectionHeader(fullDayLabel(day), Modifier.padding(horizontal = 20.dp)) {
            TextButton(add, Modifier.guideAnchor(GuideStep.ADD, action = add)) {
                Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(2.dp)); Text("일정 등록")
            }
        }
        Column(Modifier.padding(horizontal = 16.dp).guideAnchor(GuideStep.DAY_LIST), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (load) {
                CalendarLoad.LOADING -> {
                    var delayed by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { kotlinx.coroutines.delay(3_000); delayed = true }
                    StateRows("일정을 불러오는 중")
                    if (delayed) Text("저장된 일정을 불러오는 중이에요.", style = MaterialTheme.typography.bodySmall)
                    return@Column
                }
                CalendarLoad.FAILED -> {
                    InlineProblem("저장된 일정을 불러오지 못했어요.", "다시 불러오기", model::load)
                    return@Column
                }
                CalendarLoad.READY -> Unit
            }
            if (daily.isEmpty()) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyNote("이 날은 일정이 없어요. + 버튼으로 바로 등록할 수 있어요.")
                    Button({ nav.register(day) }, Modifier.fillMaxWidth()) { Text("＋ 일정 등록") }
                }
            }
            (if (showAll) daily else daily.take(PREVIEW)).forEachIndexed { index, occurrence ->
                ScheduleRow(occurrence, index) { nav.open(Page.Detail(occurrence.schedule.id, day)) }
            }
            if (daily.size > PREVIEW) {
                OutlinedButton({ showAll = !showAll }, Modifier.fillMaxWidth()) {
                    Text(if (showAll) "접기" else "자세히 보기 (${daily.size - PREVIEW}개 더)")
                }
            }
        }
        if (load == CalendarLoad.READY) prefs.mascot?.let { kind ->
            Surface(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 20.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                MascotSpeech(kind, MascotPose.WAVE, kind.calendarGreeting, imageSize = 136.dp,
                    modifier = Modifier.padding(12.dp), featured = true)
            }
        }
    }
    if (choosingMonth) CalendarMonthPicker(month, dismiss = ::finishMonth, guide = pickerGuide) { chosen ->
        select(chosen.atDay(day.dayOfMonth.coerceAtMost(chosen.lengthOfMonth())))
        finishMonth()
    }
}

@Composable
private fun MonthHeader(month: YearMonth, move: (Long) -> Unit, choose: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ move(-1) }, enabled = month > YearMonth.of(1900, 1)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "이전 달")
        }
        TextButton(choose, Modifier.weight(1f).heightIn(min = 48.dp).guideAnchor(GuideStep.MONTH, action = choose).semantics { contentDescription = "연도·월 선택" }) {
            Text("${month.year}년 ${month.monthValue}월", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        IconButton({ move(1) }, enabled = month < YearMonth.of(2100, 12)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "다음 달")
        }
    }
}

@Composable
private fun TodayButton(onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp).guideAnchor(GuideStep.RETURN_TODAY, action = onClick).semantics { contentDescription = "오늘 날짜로 돌아가기" },
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("오늘로", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun MonthGrid(rows: List<Schedule>, month: YearMonth, selected: LocalDate, today: LocalDate, sundayFirst: Boolean,
                      registerWeekly: (LocalDate) -> Unit, select: (LocalDate) -> Unit) {
    val header = weekHeader(sundayFirst)
    val cells = remember(month, sundayFirst) { monthCells(month, sundayFirst) }
    val dailyRows = remember(rows, cells) { cells.filterNotNull().associateWith { rows.on(it) } }
    val recurringWeekdays = remember(dailyRows) {
        dailyRows.filterValues { dayRows -> dayRows.any { it.schedule.repeatMask != 0 } }.keys
            .mapTo(mutableSetOf()) { it.dayOfWeek }
    }
    Row {
        header.forEachIndexed { index, label ->
            val weekday = DayOfWeek.of(if (sundayFirst) (index + 6) % 7 + 1 else index + 1)
            val next = selected.with(TemporalAdjusters.nextOrSame(weekday))
            val start = if (YearMonth.from(next) == month) next
                else month.atDay(1).with(TemporalAdjusters.nextOrSame(weekday))
            val description = "${weekday.getDisplayName(TextStyle.FULL, Locale.KOREAN)} 반복 일정 등록"
            val openWeekly = { registerWeekly(start) }
            val recurring = weekday in recurringWeekdays
            Box(Modifier.weight(1f).heightIn(min = 48.dp)
                .guideAnchor(GuideStep.WEEKDAY, description, openWeekly.takeIf { start.year <= 2100 })
                .clickable(enabled = start.year <= 2100, role = Role.Button, onClick = openWeekly)
                .semantics {
                    contentDescription = description
                    if (recurring) stateDescription = "이 달에 반복 일정 있음"
                }, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = weekdayColor(label))
                    Box(Modifier.size(width = 12.dp, height = 2.dp)
                        .background(if (recurring) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape))
                }
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    val minCellHeight = with(LocalDensity.current) { 34.sp.toDp() + 16.dp }
    cells.chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            week.forEach { date ->
                Box(Modifier.weight(1f).heightIn(min = minCellHeight).aspectRatio(1.1f), contentAlignment = Alignment.Center) {
                    if (date != null) {
                        val daily = dailyRows.getValue(date).map { it.schedule.color }
                        DayCell(date, daily, date == selected, date == today) { select(date) }
                    }
                }
            }
        }
    }
}

@Composable
private fun weekdayColor(label: String): Color = when (label) {
    "일" -> MaterialTheme.colorScheme.error
    "토" -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * 오늘은 TODAY 표식으로, 선택한 날은 테두리로 구분한다.
 * 일정이 있으면 날짜 아래에 점을 최대 세 개 찍는다.
 */
@Composable
private fun DayCell(date: LocalDate, markers: List<ScheduleColor>, selected: Boolean, today: Boolean, select: () -> Unit) {
    val shape = MaterialTheme.shapes.small
    val colors = MaterialTheme.colorScheme
    val selectionColor = colorResource(R.color.calendar_selection)
    val todayColor = colorResource(R.color.calendar_today)
    val cellColor = when {
        today -> todayColor
        selected -> colors.primaryContainer
        else -> colors.surfaceContainerLowest
    }
    val lightInk = cellColor.luminance() < .3f
    val textColor = when {
        today -> colorResource(R.color.on_calendar_today)
        selected -> colors.onPrimaryContainer
        date.dayOfWeek == DayOfWeek.SUNDAY -> colors.error
        date.dayOfWeek == DayOfWeek.SATURDAY -> colors.tertiary
        else -> colors.onSurface
    }
    Column(
        Modifier.fillMaxSize().clip(shape)
            .background(when {
                today -> todayColor
                selected -> colors.primaryContainer
                else -> Color.Transparent
            })
            .then(if (selected) Modifier.drawBehind {
                val line = 2.dp.toPx()
                drawRoundRect(selectionColor, Offset(line / 2, line / 2), Size(size.width - line, size.height - line),
                    CornerRadius(7.dp.toPx()), style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2 * line, line))))
            } else Modifier)
            .then(if (today) Modifier.guideAnchor(GuideStep.TODAY, action = select) else Modifier)
            .clickable(onClick = select)
            .semantics {
                this.selected = selected
                contentDescription = "${date.monthValue}월 ${date.dayOfMonth}일" + (if (today) ", 오늘" else "") + ", 일정 ${markers.size}개"
            },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text(date.dayOfMonth.toString(), color = textColor, fontWeight = if (today || selected) FontWeight.Bold else FontWeight.Normal)
        if (today) Text(if (LocalDensity.current.fontScale > 1.5f) "오늘" else "TODAY", style = MaterialTheme.typography.labelSmall, color = textColor, maxLines = 1)
        Row(Modifier.height(8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            markers.take(3).forEach { marker ->
                Box(Modifier.size(width = 7.dp, height = 4.dp)
                    .background(marker.accent(lightInk, if (today) textColor else colors.primary), CircleShape))
            }
        }
    }
}

@Composable
private fun ScheduleRow(occurrence: Occurrence, index: Int, open: () -> Unit) {
    val schedule = occurrence.schedule
    val time = occurrence.time
    Surface(Modifier.fillMaxWidth().clickable(onClick = open), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 1.dp) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            val automatic = when (index % 3) {
                0 -> MaterialTheme.colorScheme.tertiary
                1 -> MaterialTheme.colorScheme.primary
                else -> colorResource(R.color.on_offline_surface)
            }
            val accent = schedule.color.accent(MaterialTheme.colorScheme.surfaceContainerLowest.luminance() < .3f, automatic)
            Box(Modifier.width(4.dp).height(36.dp).background(accent, MaterialTheme.shapes.small))
            Spacer(Modifier.width(12.dp))
            Text("${timeLabel(time.startMinute)}–${timeLabel(time.endMinute)}",
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(schedule.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val parts = listOfNotNull(
                    schedule.location.takeIf { it.isNotBlank() },
                    "매주".takeIf { schedule.repeatMask != 0 },
                )
                Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}
