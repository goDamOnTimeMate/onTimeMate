package com.godam.tm.data

import com.godam.tm.domain.Schedule
import com.godam.tm.domain.ScheduleStore
import com.godam.tm.domain.TravelEstimate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 저장한 순서대로 목록을 내보낸다. 읽기와 저장, 출발 갱신이 겹쳐도 순서가 뒤집히지 않는다. */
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

    suspend fun <T> saveAndPublish(write: suspend () -> Pair<List<Schedule>, T>): T = mutex.withLock {
        val (rows, result) = write()
        snapshot.value = rows
        result
    }

    override suspend fun refresh(original: Schedule, estimate: TravelEstimate): Schedule? = mutex.withLock {
        // 화면이 목록을 처음 읽기 전에 백그라운드 갱신이 먼저 올 수 있다.
        val current = snapshot.value
        val rows = if (current.any { it.id == original.id }) current else store.load()
        val updated = store.refresh(original, estimate)
        snapshot.value = if (updated == null) rows else rows.map { if (it.id == updated.id) updated else it }
        updated
    }
}
