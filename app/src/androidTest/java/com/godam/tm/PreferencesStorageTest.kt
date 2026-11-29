package com.godam.tm

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.godam.tm.data.LocalPreferences
import com.godam.tm.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class PreferencesStorageTest {
    private val app get() = ApplicationProvider.getApplicationContext<Context>()

    @Test fun allSettingsSurviveAStoreRecreation(): Unit = runBlocking {
        val name = "preferences-storage-test"
        val preferences = app.getSharedPreferences(name, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        try {
            val expected = UserPreferences(
                departure = DepartureDefaults(35, TravelMode.WALK, RoutePlace(
                    text = "기숙사",
                    point = GeoPoint(37.582, 127.010),
                    resolvedAt = Instant.parse("2026-11-29T01:00:00Z"),
                    resolvedName = "학생생활관",
                )),
                notificationTone = NotificationTone.CONCISE,
                departureAlertsEnabled = false,
                reminderEnabled = false,
                calendarWeekStart = CalendarWeekStart.MONDAY,
            )
            LocalPreferences(preferences).save(expected)
            assertEquals(expected, LocalPreferences(preferences).load())
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test fun missingOrInvalidValuesFallBackWithoutCrashing(): Unit = runBlocking {
        val preferences = app.getSharedPreferences("preferences-invalid-test", Context.MODE_PRIVATE)
        preferences.edit().clear()
            .putInt("preparation_minutes", -1)
            .putString("travel_mode", "TELEPORT")
            .putString("calendar_week_start", "YESTERDAY")
            .putLong("origin_latitude", Double.NaN.toBits())
            .putLong("origin_longitude", 127.0.toBits())
            .commit()
        try {
            assertEquals(UserPreferences(), LocalPreferences(preferences).load())
        } finally {
            preferences.edit().clear().commit()
        }
    }
}
