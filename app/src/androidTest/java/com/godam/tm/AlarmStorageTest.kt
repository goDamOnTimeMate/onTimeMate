package com.godam.tm


import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.godam.tm.data.*
import com.godam.tm.domain.*

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.*

@RunWith(AndroidJUnit4::class)
class AlarmStorageTest {
    private val app get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun upgradeV2PreservesSchedulePlanFavoritesAndCache() {
        val name = "m3-v2-migration.db"
        app.deleteDatabase(name)
        val now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS)
        val day = LocalDate.now().plusDays(1)
        val plan = DeparturePlan(RouteInput(RoutePlace("37.63,127.02"), RoutePlace("37.60,127.03"), TravelMode.TRANSIT), 10, TravelEstimate(889, now))
        val favorite = DepartureFavorite("keep-favorite", "보존 경로", plan.route, 10)
        try {
            SQLiteDatabase.openOrCreateDatabase(app.getDatabasePath(name), null).use { db ->
                db.execSQL("CREATE TABLE schedules (id TEXT PRIMARY KEY, title TEXT, date INTEGER, start_minute INTEGER, end_minute INTEGER, location TEXT, repeat_mask INTEGER, departure TEXT)")
                db.execSQL("CREATE TABLE departure_favorites (id TEXT PRIMARY KEY, payload TEXT)")
                db.execSQL("CREATE TABLE route_estimates (route_key TEXT PRIMARY KEY, seconds INTEGER, fetched_at INTEGER)")
                db.execSQL("INSERT INTO schedules VALUES (?,?,?,?,?,?,?,?)", arrayOf<Any>("v2", "기존 강의", day.toEpochDay(), 540, 600, "상상관", 0, plan.toJson().toString()))
                db.execSQL("INSERT INTO departure_favorites VALUES (?,?)", arrayOf(favorite.id, favorite.toJson().toString()))
                db.execSQL("INSERT INTO route_estimates VALUES (?,?,?)", arrayOf<Any>(plan.route.resolve(now)!!.cacheKey(), 889, now.toEpochMilli()))
                db.version = 2
            }
            val record = DepartureAlarm("v2", day, now.plusSeconds(60), now.plusSeconds(60), phase = AlarmPhase.DEPARTED)
            ScheduleDatabase(app, name).use { db ->
                assertEquals(10, db.readableDatabase.version)
                val row = db.loadAll().single()
                assertEquals("기존 강의", row.title)
                assertEquals(plan, row.departure)
                assertTrue(row.alertEnabled)
                assertEquals(listOf(favorite), db.favorites())
                assertEquals(889L, db.recentEstimate(plan.route.resolve(now)!!, now)!!.seconds)
                db.putAlarm(record)
                db.save(row.copy(alertEnabled = false), false)
            }
            ScheduleDatabase(app, name).use { db ->
                assertEquals(record.copy(departure = Instant.ofEpochMilli(record.departure.toEpochMilli()), trigger = Instant.ofEpochMilli(record.trigger.toEpochMilli())), db.alarms().single())
                assertFalse(db.loadAll().single().alertEnabled)
                assertEquals("ok", db.readableDatabase.rawQuery("PRAGMA integrity_check", null).use { it.moveToFirst(); it.getString(0) })
            }
        } finally { app.deleteDatabase(name) }
    }

}
