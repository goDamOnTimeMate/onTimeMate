package com.godam.tm.data

import com.godam.tm.domain.Schedule
import com.godam.tm.domain.ScheduleStore
import com.godam.tm.domain.TravelEstimate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Publish in storage order, including when a read overlaps a save or a departure refresh. */
internal class SharedScheduleStore(private val store: ScheduleStore) : ScheduleStore {
    private val mutex = Mutex()
    private val snapshot = MutableStateFlow(emptyList<Schedule>())
    val rows = snapshot.asStateFlow()

    override suspend fun load() = mutex.withLock { store.load().also { snapshot.value = it } }

    override suspend fun save(schedule: Schedule, isNew: Boolean) = mutex.withLock {
        store.save(schedule, isNew).also { snapshot.value = it }
    }

    override suspend fun delete(id: String) = mutex.withLock {
        store.delete(id).also { snapshot.value = it }
    }

    override suspend fun refresh(original: Schedule, estimate: TravelEstimate): Schedule? = mutex.withLock {
        // A background refresh may arrive before the first screen has loaded the list.
        val current = snapshot.value
        val rows = if (current.any { it.id == original.id }) current else store.load()
        val updated = store.refresh(original, estimate)
        snapshot.value = if (updated == null) rows else rows.map { if (it.id == updated.id) updated else it }
        updated
    }
}
