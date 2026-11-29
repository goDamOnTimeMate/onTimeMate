package com.godam.tm

import com.godam.tm.domain.*

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.godam.tm.data.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class DepartureStorageTest {
    @Test fun upgradesExistingSchedulesAndReopensPlanFavoriteAndScopedCache() {
        val app = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "m2-migration-test.db"
        app.deleteDatabase(name)
        val file = app.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val date = LocalDate.of(2026, 11, 14)
        val original = Schedule("v1-row", "기존 일정", date, 540, 600, "기존 장소", 32)
        try {
            SQLiteDatabase.openOrCreateDatabase(file, null).use {
                it.execSQL("""CREATE TABLE schedules (
                    id TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL, date INTEGER NOT NULL,
                    start_minute INTEGER NOT NULL, end_minute INTEGER NOT NULL, location TEXT NOT NULL,
                    repeat_mask INTEGER NOT NULL)""")
                it.execSQL("CREATE INDEX schedules_date ON schedules(date, start_minute)")
                it.execSQL("INSERT INTO schedules VALUES (?,?,?,?,?,?,?)",
                    arrayOf<Any>(original.id, original.title, date.toEpochDay(), 540, 600, original.location, 32))
                it.version = 1
            }
            val time = Instant.parse("2026-11-14T00:00:00Z")
            val route = RouteInput(RoutePlace("37.63, 127.02"), RoutePlace("37.60, 127.03"), TravelMode.TRANSIT)
            val query = requireNotNull(route.resolve(time))
            val estimate = TravelEstimate(889, time)
            val updated = original.copy(departure = DeparturePlan(route, 15, estimate))
            val favorite = DepartureFavorite("favorite", "강의 경로", route, 15, FavoriteSchedule(original.title, 540, 600, 32))
            ScheduleDatabase(app, name).use {
                assertEquals(listOf(original), it.loadAll())
                it.save(updated, false)
                it.saveFavorite(favorite)
                it.rememberEstimate(query, estimate)
            }
            ScheduleDatabase(app, name).use {
                assertEquals(listOf(updated), it.loadAll())
                assertEquals(listOf(favorite), it.favorites())
                assertNull(it.recentEstimate(query.copy(mode = TravelMode.WALK), time))
                assertNull(it.recentEstimate(query.copy(destination = query.origin), time))
                assertEquals(estimate.copy(fromCache = true), it.recentEstimate(query, time.plusSeconds(600)))
                assertNull(it.recentEstimate(query, time.plusSeconds(601)))
                val repository = SqliteSchedules(DatabaseAccess(it))
                runBlocking {
                    val refreshed = requireNotNull(repository.refresh(updated, TravelEstimate(820, time.plusNanos(123))))
                    assertEquals(820L, refreshed.departure?.estimate?.seconds)
                    val again = requireNotNull(repository.refresh(refreshed, TravelEstimate(810, time.plusSeconds(1))))
                    assertEquals(810L, again.departure?.estimate?.seconds)
                    assertNull(repository.refresh(updated, estimate))
                    repository.delete(again.id)
                    assertNull(repository.refresh(again, estimate))
                    assertTrue(repository.load().isEmpty())
                }
            }
        } finally {
            app.deleteDatabase(name)
        }
    }
}

