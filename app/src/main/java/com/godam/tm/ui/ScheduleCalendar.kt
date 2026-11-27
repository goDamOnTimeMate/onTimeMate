package com.godam.tm.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.*
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun ScheduleCalendar(rows: List<Schedule>, date: LocalDate, changeDay: (LocalDate) -> Unit,
                              open: (String) -> Unit) {
    val month = YearMonth.from(date)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton({ changeDay(date.minusMonths(1)) }, enabled = month > YearMonth.of(1900, 1)) { Text("이전 달") }
        Text("${month.year}년 ${month.monthValue}월", style = MaterialTheme.typography.titleLarge)
        TextButton({ changeDay(date.plusMonths(1)) }, enabled = month < YearMonth.of(2100, 12)) { Text("다음 달") }
    }
    Row {
        for (day in listOf("월", "화", "수", "목", "금", "토", "일")) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(day, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    val offset = month.atDay(1).dayOfWeek.value - 1
    repeat((offset + month.lengthOfMonth() + 6) / 7) { week ->
        Row {
            repeat(7) { column ->
                val number = week * 7 + column - offset + 1
                if (number !in 1..month.lengthOfMonth()) Spacer(Modifier.weight(1f))
                else {
                    val day = month.atDay(number)
                    val count = rows.count { it.occursOn(day) }
                    val selected = day == date
                    Surface(Modifier.weight(1f).selectable(selected) { changeDay(day) }
                        .semantics { contentDescription = "${day}, 일정 ${count}건" },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
                        Column(Modifier.heightIn(min = 48.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center) {
                            Text(number.toString())
                            if (count > 0) Text("${count}건", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
    HorizontalDivider()
    Text("${date.monthValue}월 ${date.dayOfMonth}일 일정", style = MaterialTheme.typography.titleMedium)
    val daily = rows.filter { it.occursOn(date) }.sortedWith(compareBy({ it.startMinute }, { it.title }, { it.id }))
    if (daily.isEmpty()) Text("선택한 날짜에 일정이 없습니다.")
    daily.forEach { row -> OutlinedButton({ open(row.id) }, Modifier.fillMaxWidth()) {
        Text("${timeLabel(row.startMinute)}  ${row.title}")
    } }
}

@Composable
internal fun ScheduleFacts(row: Schedule, occurrence: LocalDate) {
    Text(row.title, style = MaterialTheme.typography.headlineSmall)
    Text("${occurrence}   ${timeLabel(row.startMinute)} – ${timeLabel(row.endMinute)}")
    Text(repeatLabel(row.repeatMask))
    if (row.location.isNotBlank()) Text(row.location)
}
