package com.godam.tm.demo

import com.godam.tm.domain.*
import java.time.LocalDate

class MemoryPreparations(private val findSchedule: suspend (String) -> Schedule?) : PreparationStore {
    private var data = PreparationData(listOf(PreparationItem("p1","s1","노트"), PreparationItem("p2","s1","충전기")),
        setOf(PreparationCheck("p1",DemoData.day)))
    var failRead = false
    override suspend fun load(): PreparationData { check(!failRead); return data }
    override suspend fun save(item: PreparationItem, isNew: Boolean): PreparationData {
        check(findSchedule(item.scheduleId) != null)
        val old = data.items.find { it.id == item.id }
        check(isNew == (old == null) && (old == null || old.scheduleId == item.scheduleId))
        data = data.copy(items = data.items.filterNot { it.id == item.id } + item.copy(name = item.name.trim()))
        return data
    }
    fun removeSchedule(id: String) {
        val ids = data.forSchedule(id).map { it.id }.toSet()
        data = PreparationData(data.items.filterNot { it.id in ids }, data.checked.filterNot { it.itemId in ids }.toSet())
    }
    override suspend fun delete(id: String): PreparationData {
        data = PreparationData(data.items.filterNot { it.id == id }, data.checked.filterNot { it.itemId == id }.toSet())
        return data
    }
    override suspend fun setChecked(id: String, day: LocalDate, checked: Boolean): PreparationData {
        val item = data.items.single { it.id == id }
        check(findSchedule(item.scheduleId)?.occursOn(day) == true)
        val key = PreparationCheck(id, day)
        data = data.copy(checked = if (checked) data.checked + key else data.checked - key)
        return data
    }
}
class MemoryTasks(private val exists: suspend (String) -> Boolean) : TaskStore {
    private var rows = listOf(TaskItem("t1", DemoData.day, "강의 자료 확인", "s1"), TaskItem("t2", DemoData.day, "독서"))
    override suspend fun load() = rows.sortedBy { it.day }
    fun clear() { rows = emptyList() }
    override suspend fun save(item: TaskItem, isNew: Boolean): List<TaskItem> {
        item.scheduleId?.let { check(exists(it)) }
        val old = rows.find { it.id == item.id }
        check(isNew == (old == null))
        rows = rows.filterNot { it.id == item.id } + item.copy(name = item.name.trim(), completed = old?.completed ?: item.completed)
        return load()
    }
    fun unlink(id: String) { rows = rows.map { if (it.scheduleId == id) it.copy(scheduleId = null) else it } }
    override suspend fun delete(id: String): List<TaskItem> { rows = rows.filterNot { it.id == id }; return load() }
    override suspend fun setCompleted(id: String, completed: Boolean): List<TaskItem> {
        check(rows.any { it.id == id })
        rows = rows.map { if (it.id == id) it.copy(completed = completed) else it }
        return load()
    }
}
class MemoryDraft : SuggestionDraftStore {
    private var content = ""
    override suspend fun load() = content
    override suspend fun save(content: String): String {
        require(suggestionError(content) == null)
        this.content = content
        return content
    }
}
