package com.godam.tm.data

import android.content.Context
import android.content.SharedPreferences
import com.godam.tm.domain.CalendarWeekStart
import com.godam.tm.domain.DepartureDefaults
import com.godam.tm.domain.GeoPoint
import com.godam.tm.domain.NotificationTone
import com.godam.tm.domain.PreferencesStore
import com.godam.tm.domain.RoutePlace
import com.godam.tm.domain.TravelMode
import com.godam.tm.domain.UserPreferences
import java.time.Instant

/** Device-local settings kept separately from the relational schedule database. */
class LocalPreferences(private val values: SharedPreferences) : PreferencesStore {
    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    override suspend fun load(): UserPreferences {
        val defaults = UserPreferences()
        val latitude = values.finiteDouble(LATITUDE)
        val longitude = values.finiteDouble(LONGITUDE)
        val point = if (latitude != null && longitude != null &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0
        ) GeoPoint(latitude, longitude) else null
        val resolvedAt = values.getLong(RESOLVED_AT, NO_INSTANT)
            .takeUnless { it == NO_INSTANT }
            ?.let(Instant::ofEpochMilli)
        return UserPreferences(
            departure = DepartureDefaults(
                preparationMinutes = values.getInt(PREPARATION_MINUTES, defaults.departure.preparationMinutes)
                    .takeIf { it in 0..1_440 } ?: defaults.departure.preparationMinutes,
                mode = values.enum(MODE, defaults.departure.mode),
                origin = RoutePlace(
                    text = values.getString(ORIGIN_TEXT, null).orEmpty(),
                    point = point,
                    resolvedAt = resolvedAt.takeIf { point != null },
                    resolvedName = values.getString(RESOLVED_NAME, null).takeIf { point != null },
                ),
            ),
            notificationTone = values.enum(TONE, defaults.notificationTone),
            departureAlertsEnabled = values.getBoolean(DEPARTURE_ALERTS, defaults.departureAlertsEnabled),
            reminderEnabled = values.getBoolean(REMINDER, defaults.reminderEnabled),
            calendarWeekStart = values.enum(WEEK_START, defaults.calendarWeekStart),
        )
    }

    override suspend fun save(value: UserPreferences) {
        val origin = value.departure.origin
        val editor = values.edit()
            .putInt(PREPARATION_MINUTES, value.departure.preparationMinutes)
            .putString(MODE, value.departure.mode.name)
            .putString(ORIGIN_TEXT, origin.text)
            .putString(TONE, value.notificationTone.name)
            .putBoolean(DEPARTURE_ALERTS, value.departureAlertsEnabled)
            .putBoolean(REMINDER, value.reminderEnabled)
            .putString(WEEK_START, value.calendarWeekStart.name)
        origin.point?.let {
            editor.putLong(LATITUDE, it.latitude.toBits()).putLong(LONGITUDE, it.longitude.toBits())
        } ?: editor.remove(LATITUDE).remove(LONGITUDE)
        origin.resolvedAt?.let { editor.putLong(RESOLVED_AT, it.toEpochMilli()) } ?: editor.remove(RESOLVED_AT)
        origin.resolvedName?.let { editor.putString(RESOLVED_NAME, it) } ?: editor.remove(RESOLVED_NAME)
        check(editor.commit()) { "Failed to persist user preferences" }
    }

    private inline fun <reified T : Enum<T>> SharedPreferences.enum(key: String, fallback: T): T =
        getString(key, null)?.let { name -> enumValues<T>().find { it.name == name } } ?: fallback

    private fun SharedPreferences.finiteDouble(key: String): Double? =
        if (!contains(key)) null else Double.fromBits(getLong(key, 0L)).takeIf(Double::isFinite)

    private companion object {
        const val FILE_NAME = "user_preferences"
        const val PREPARATION_MINUTES = "preparation_minutes"
        const val MODE = "travel_mode"
        const val ORIGIN_TEXT = "origin_text"
        const val LATITUDE = "origin_latitude"
        const val LONGITUDE = "origin_longitude"
        const val RESOLVED_AT = "origin_resolved_at"
        const val RESOLVED_NAME = "origin_resolved_name"
        const val TONE = "notification_tone"
        const val DEPARTURE_ALERTS = "departure_alerts_enabled"
        const val REMINDER = "reminder_enabled"
        const val WEEK_START = "calendar_week_start"
        const val NO_INSTANT = Long.MIN_VALUE
    }
}
