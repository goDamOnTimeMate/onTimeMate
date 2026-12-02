package com.godam.tm.domain

import java.time.LocalDate
import java.util.UUID

data class TaskItem(
    val id: String = UUID.randomUUID().toString(), val day: LocalDate, val name: String,
    val scheduleId: String? = null, val completed: Boolean = false,
    val dueMinute: Int? = null,
) {
    init {
        require(checklistNameError(name, "할 일") == null)
        require(dueMinute == null || dueMinute in 0..1439)
    }
}

interface TaskStore {
    suspend fun load(): List<TaskItem>
    /** 완료 여부는 유지한다. 이미 지운 할 일은 다시 만들지 않고 실패한다. */
    suspend fun save(item: TaskItem, isNew: Boolean): List<TaskItem>
    suspend fun delete(id: String): List<TaskItem>
    suspend fun setCompleted(id: String, completed: Boolean): List<TaskItem>
}
