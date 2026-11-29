package com.godam.tm

import com.godam.tm.demo.*
import com.godam.tm.demo.MemorySchedules
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RoleCTest {
    @Test fun onePendingPerSeriesAndDeniedAccessPreservesRow() = runBlocking {
        val os = RecordingDelivery()
        val service = DepartureAlarms(MemorySchedules(),MemoryAlarms(),os,DemoData.clock,
            PreparationReader { PreparationData() })
        service.restore()
        val original = os.pending.getValue("s1")
        val row = service.load().single().copy(startMinute = 580)
        service.save(row,false)
        assertEquals(1,os.pending.size)
        assertNotEquals(original.token,os.pending.getValue("s1").token)
        service.deliver("s1",original.token)
        assertTrue(os.visible.isEmpty())
        os.permission = AlarmAccess(false,false)
        service.restore()
        assertEquals(row,service.load().single())
        service.delete("s1")
        assertTrue(os.pending.isEmpty())
    }
}

