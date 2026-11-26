package com.godam.tm.domain

import java.time.LocalDate
import java.util.UUID

data class TaskItem(
    val id: String = UUID.randomUUID().toString(), val day: LocalDate, val name: String,
    val scheduleId: String? = null, val completed: Boolean = false,
) {
    init { require(checklistNameError(name, "할 일") == null) }
}

interface TaskStore {
    suspend fun load(): List<TaskItem>
    /** Updates metadata without changing completion; stale updates must fail, never reinsert. */
    suspend fun save(item: TaskItem, isNew: Boolean): List<TaskItem>
    suspend fun delete(id: String): List<TaskItem>
    suspend fun setCompleted(id: String, completed: Boolean): List<TaskItem>
}
