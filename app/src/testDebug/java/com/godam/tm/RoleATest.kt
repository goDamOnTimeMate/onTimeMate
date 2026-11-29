package com.godam.tm

import com.godam.tm.demo.*
import com.godam.tm.demo.MemorySchedules
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RoleATest {
    @Test fun crudAndCompareBeforeRefresh() = runBlocking {
        val store = MemorySchedules(emptyList())
        val first = DemoData.schedule
        val edited = first.copy(title = "팀 과제")
        assertEquals(first, store.save(first,true).single())
        assertEquals(edited, store.save(edited,false).single())
        assertNull(store.refresh(first,TravelEstimate(900)))
        assertTrue(store.delete(first.id).isEmpty())
        assertNull(store.refresh(edited,TravelEstimate(900)))
        assertTrue(runCatching { store.save(edited,false) }.isFailure)
    }
}

