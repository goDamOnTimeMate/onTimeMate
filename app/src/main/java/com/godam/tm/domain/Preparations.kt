package com.godam.tm.domain

import java.time.LocalDate
import java.util.UUID

data class PreparationItem(val id: String = UUID.randomUUID().toString(), val scheduleId: String, val name: String) {
    init { require(preparationNameError(name) == null) }
}

fun preparationNameError(name: String): String? = checklistNameError(name, "준비물")

/** 준비물 이름은 반복 일정 전체에, 체크는 그날 하루에만 속한다. */
data class PreparationCheck(val itemId: String, val day: LocalDate)
data class PreparationData(val items: List<PreparationItem> = emptyList(), val checked: Set<PreparationCheck> = emptySet()) {
    fun forSchedule(id: String) = items.filter { it.scheduleId == id }
    fun isChecked(id: String, day: LocalDate) = PreparationCheck(id, day) in checked
    fun summary(id: String, day: LocalDate): PreparationSummary {
        val rows = forSchedule(id)
        return PreparationSummary(rows.size, rows.count { isChecked(it.id, day) })
    }
}

data class PreparationSummary(val total: Int?, val completed: Int = 0) {
    init { require(total == null || (total >= 0 && completed in 0..total)) }
    val remaining get() = total?.minus(completed)
    val percent get() = total?.takeIf { it > 0 }?.let { completed * 100 / it }
    val label get() = when {
        total == null -> "준비물 상태 확인 필요"
        total == 0 -> "등록된 준비물 없음"
        remaining == 0 -> "준비물 모두 확인했어요"
        else -> "준비물 ${remaining}개 미확인"
    }
}

/** 알림 쪽은 읽기만 하고, 수정은 화면에서 PreparationStore로 한다. */
fun interface PreparationReader { suspend fun load(): PreparationData }
interface PreparationStore : PreparationReader {
    suspend fun save(item: PreparationItem, isNew: Boolean): PreparationData
    suspend fun delete(id: String): PreparationData
    suspend fun setChecked(id: String, day: LocalDate, checked: Boolean): PreparationData
}
