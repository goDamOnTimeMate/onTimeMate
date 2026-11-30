package com.godam.tm.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.timeLabel
import com.godam.tm.ui.Coral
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
                            registerWeekly: (LocalDate) -> Unit, select: (LocalDate) -> Unit) {
    val rows by model.rows.collectAsState()
    val prefs by model.prefs.collectAsState()
    val today = model.today()
    var showAll by rememberSaveable(day.toString()) { mutableStateOf(false) }
    val daily = rows.on(day)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        TabTitle("캘린더") {
            if (day != today) TextButton({ select(today) }) { Text("오늘") }
        }
        when (model.calendarLoad) {
            CalendarLoad.LOADING -> {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                return@Column
            }
            CalendarLoad.FAILED -> {
                Panel(Modifier.padding(horizontal = 16.dp)) {
                    Text("저장된 일정을 불러오지 못했어요.")
                    TextButton(model::load, enabled = !model.busy) { Text("다시 불러오기") }
                }
                return@Column
            }
            CalendarLoad.READY -> Unit
        }
        Panel(Modifier.padding(horizontal = 16.dp)) {
            MonthHeader(YearMonth.from(day), move = { months -> select(day.plusMonths(months)) })
            Spacer(Modifier.height(8.dp))
            MonthGrid(rows, YearMonth.from(day), day, today, prefs.weekStartsOnSunday, registerWeekly, select)
        }
        Spacer(Modifier.height(20.dp))
        SectionHeader("${fullDayLabel(day)} · ${daily.size}개", Modifier.padding(horizontal = 20.dp)) {
            TextButton({ nav.register(day) }) {
                Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(2.dp)); Text("추가")
            }
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (daily.isEmpty()) EmptyNote("이 날은 일정이 없어요. + 버튼으로 바로 등록할 수 있어요.")
            (if (showAll) daily else daily.take(PREVIEW)).forEach { occurrence ->
                ScheduleRow(occurrence.schedule) { nav.open(Page.Detail(occurrence.schedule.id, day)) }
            }
            if (daily.size > PREVIEW) {
                OutlinedButton({ showAll = !showAll }, Modifier.fillMaxWidth()) {
                    Text(if (showAll) "접기" else "자세히 보기 (${daily.size - PREVIEW}개 더)")
                }
            }
        }
    }
}

@Composable
private fun MonthHeader(month: YearMonth, move: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ move(-1) }, enabled = month > YearMonth.of(1900, 1)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "이전 달")
        }
        Text("${month.year}년 ${month.monthValue}월", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        IconButton({ move(1) }, enabled = month < YearMonth.of(2100, 12)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "다음 달")
        }
    }
}

@Composable
private fun MonthGrid(rows: List<Schedule>, month: YearMonth, selected: LocalDate, today: LocalDate, sundayFirst: Boolean,
                      registerWeekly: (LocalDate) -> Unit, select: (LocalDate) -> Unit) {
    val header = weekHeader(sundayFirst)
    Row {
        header.forEachIndexed { index, label ->
            val weekday = DayOfWeek.of(if (sundayFirst) (index + 6) % 7 + 1 else index + 1)
            val start = selected.with(TemporalAdjusters.nextOrSame(weekday))
            val description = "${weekday.getDisplayName(TextStyle.FULL, Locale.KOREAN)} 반복 일정 등록"
            Box(Modifier.weight(1f).heightIn(min = 48.dp)
                .clickable(enabled = start.year <= 2100, role = Role.Button) { registerWeekly(start) }
                .semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = weekdayColor(label))
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    monthCells(month, sundayFirst).chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            week.forEach { date ->
                Box(Modifier.weight(1f).aspectRatio(1.1f).padding(2.dp), contentAlignment = Alignment.Center) {
                    if (date != null) DayCell(date, rows.count { it.occursOn(date) }, date == selected, date == today) { select(date) }
                }
            }
        }
    }
}

@Composable
private fun weekdayColor(label: String): Color = when (label) {
    "일" -> Coral
    "토" -> Color(0xFF4A7BD0)
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * 선택한 날은 주황으로 채운 네모, 오늘은 주황 테두리 네모로 표시한다.
 * 일정이 있으면 날짜 아래에 점을 최대 세 개 찍는다.
 */
@Composable
private fun DayCell(date: LocalDate, count: Int, selected: Boolean, today: Boolean, select: () -> Unit) {
    val shape = MaterialTheme.shapes.small
    val textColor = when {
        selected -> Color.White
        today -> Coral
        date.dayOfWeek == DayOfWeek.SUNDAY -> Coral.copy(alpha = 0.85f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        Modifier.fillMaxSize().clip(shape)
            .then(if (selected) Modifier.background(Coral) else Modifier)
            .then(if (today && !selected) Modifier.border(BorderStroke(1.5.dp, Coral), shape).background(Coral.copy(alpha = 0.08f)) else Modifier)
            .clickable(onClick = select)
            .semantics {
                this.selected = selected
                contentDescription = "${date.monthValue}월 ${date.dayOfMonth}일" + (if (today) ", 오늘" else "") + ", 일정 ${count}개"
            },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text(date.dayOfMonth.toString(), color = textColor, fontWeight = if (today || selected) FontWeight.Bold else FontWeight.Normal)
        Row(Modifier.height(8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(count.coerceAtMost(3)) {
                Box(Modifier.size(4.dp).background(if (selected) Color.White else Coral, CircleShape))
            }
        }
    }
}

@Composable
internal fun ScheduleRow(schedule: Schedule, open: () -> Unit) {
    Surface(Modifier.fillMaxWidth().clickable(onClick = open), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 1.dp) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(36.dp).background(Coral, MaterialTheme.shapes.small))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(schedule.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val parts = listOfNotNull(
                    "${timeLabel(schedule.startMinute)} 도착",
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
