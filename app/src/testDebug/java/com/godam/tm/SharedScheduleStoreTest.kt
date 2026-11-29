package com.godam.tm

import com.godam.tm.data.SharedScheduleStore
import com.godam.tm.demo.DemoData
import com.godam.tm.demo.MemorySchedules
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.ScheduleStore
import com.godam.tm.domain.TravelEstimate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SharedScheduleStoreTest {
    @Test fun refreshBeforeFirstReadPreservesOtherRowsAndStaleResultsCannotUndoEditsOrDeletion() = runBlocking {
        val original = DemoData.schedule
        val other = original.copy(id = "another")
        val backend = MemorySchedules(listOf(original, other))
        val store = SharedScheduleStore(backend)
        val estimate = TravelEstimate(900)
        val updated = requireNotNull(store.refresh(original, estimate))
        assertEquals(setOf(other, updated), store.rows.value.toSet())

        val edited = updated.copy(title = "변경")
        store.save(edited, false)
        assertNull(store.refresh(updated, estimate))
        backend.failNextSave = true
        assertTrue(runCatching { store.save(original, false) }.isFailure)
        assertEquals(setOf(other, edited), store.rows.value.toSet())
        store.delete(edited.id)
        assertNull(store.refresh(edited, estimate))
        assertEquals(listOf(other), store.rows.value)
    }

    @Test fun readThatStartedBeforeSaveCannotPublishItsOldListAfterSave() = runBlocking {
        val original = DemoData.schedule
        val edited = original.copy(title = "새 이름")
        val backend = MemorySchedules(listOf(original))
        val releaseRead = CompletableDeferred<Unit>()
        val store = SharedScheduleStore(object : ScheduleStore by backend {
            override suspend fun load(): List<Schedule> {
                val previous = backend.load()
                releaseRead.await()
                return previous
            }
        })
        val read = async(start = CoroutineStart.UNDISPATCHED) { store.load() }
        val save = async(start = CoroutineStart.UNDISPATCHED) { store.save(edited, false) }
        releaseRead.complete(Unit)
        assertEquals(listOf(original), read.await())
        assertEquals(listOf(edited), save.await())
        assertEquals(listOf(edited), store.rows.value)
    }
}
