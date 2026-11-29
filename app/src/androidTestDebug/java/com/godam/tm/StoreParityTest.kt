package com.godam.tm

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.data.*
import com.godam.tm.demo.DemoData
import com.godam.tm.demo.DemoGraph
import com.godam.tm.demo.DemoScenario
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class StoreParityTest {
    @Test fun fakeAndSqlitePassTheSameOccurrenceAndDeleteContract() = runBlocking {
        val fake = DemoGraph(scenario = DemoScenario.EMPTY).app
        verify(fake.schedules, fake.preparations, fake.tasks)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "role-parity-test.db"
        context.deleteDatabase(name)
        try {
            ScheduleDatabase(context, name).use { db ->
                val access = DatabaseAccess(db)
                verify(SqliteSchedules(access), SqlitePreparations(access), SqliteTasks(access))
            }
        } finally { context.deleteDatabase(name) }
    }

    private suspend fun verify(rows: ScheduleStore, items: PreparationStore, tasks: TaskStore) {
        val first = DemoData.schedule
        rows.save(first, true)
        items.save(PreparationItem("p", first.id, "노트"), true)
        items.setChecked("p", first.date, true)
        assertEquals(100, items.load().summary(first.id, first.date).percent)
        assertEquals(0, items.load().summary(first.id, first.date.plusWeeks(1)).percent)
        tasks.save(TaskItem("t", first.date, "과제", first.id), true)
        val edited = first.copy(title = "편집 우선")
        rows.save(edited, false)
        assertNull(rows.refresh(first, TravelEstimate(60)))
        assertEquals(edited, rows.load().single())
        rows.delete(first.id)
        assertNull(rows.refresh(edited, TravelEstimate(60)))
        assertTrue(rows.load().isEmpty())
        assertTrue(items.load().items.isEmpty())
        assertTrue(items.load().checked.isEmpty())
        assertNull(tasks.load().single().scheduleId)
    }
}
