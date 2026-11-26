package com.godam.tm.demo

import com.godam.tm.domain.*

/** Accessed by the UI dispatcher; tests create a fresh graph per case. */
class MemorySchedules(
    initial: List<Schedule> = listOf(DemoData.schedule),
    private val onDelete: (String) -> Unit = {}
) : ScheduleStore {
    private val rows = initial.associateByTo(linkedMapOf()) { it.id }
    var failNextSave = false
    var failNextRead = false
    var nextReadDelayMillis = 0L
    var saveDelayMillis = 0L
    override suspend fun load(): List<Schedule> {
        val delay = nextReadDelayMillis
        nextReadDelayMillis = 0
        kotlinx.coroutines.delay(delay)
        if (failNextRead) {
            failNextRead = false
            error("Simulated schedule read failure")
        }
        return rows.values.sortedWith(compareBy({ it.date }, { it.startMinute }, { it.id }))
    }
    override suspend fun save(schedule: Schedule, isNew: Boolean): List<Schedule> {
        kotlinx.coroutines.delay(saveDelayMillis)
        if (failNextSave) {
            failNextSave = false
            error("Simulated storage failure")
        }
        check(isNew == (schedule.id !in rows))
        rows[schedule.id] = schedule
        return load()
    }
    override suspend fun delete(id: String): List<Schedule> {
        rows.remove(id)
        onDelete(id)
        return load()
    }
    override suspend fun refresh(original: Schedule, estimate: TravelEstimate): Schedule? {
        val plan = original.departure ?: return null
        if (rows[original.id] != original) return null
        return original.copy(departure = plan.copy(estimate = estimate, refreshOnConnect = false))
            .also { rows[it.id] = it }
    }
}

