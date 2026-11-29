package com.godam.tm

import com.godam.tm.demo.*
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RoleDTest {
    @Test fun occurrenceTaskAndDraftCanBeTestedWithoutDevice() = runBlocking {
        val prep = MemoryPreparations { DemoData.schedule.takeIf { row -> row.id == it } }
        assertEquals(50,prep.load().summary("s1",DemoData.day).percent)
        prep.setChecked("p2",DemoData.day,true)
        assertEquals(100,prep.load().summary("s1",DemoData.day).percent)
        assertEquals(0,prep.load().summary("s1",DemoData.day.plusWeeks(1)).percent)
        val tasks = MemoryTasks { true }
        tasks.setCompleted("t1",true)
        tasks.unlink("s1")
        assertTrue(tasks.load().first { it.id == "t1" }.completed)
        assertNull(tasks.load().first { it.id == "t1" }.scheduleId)
        val drafts = MemoryDraft()
        drafts.save("연습")
        assertTrue(runCatching { drafts.save("x".repeat(2001)) }.isFailure)
        assertEquals("연습",drafts.load())
    }
}

