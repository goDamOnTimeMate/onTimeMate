package com.godam.tm.app

import android.os.Bundle
import androidx.compose.runtime.saveable.Saver
import com.godam.tm.data.readPlace
import com.godam.tm.data.toJson
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.TravelMode
import org.json.JSONObject
import java.time.LocalDate

/** 숫자를 아직 입력 중인 경우에도 폼의 원래 문자열을 복원한다. */
internal fun scheduleFormSaver(original: Schedule? = null) = Saver<ScheduleForm, Bundle>(
    save = { form ->
        Bundle().apply {
            putString("title", form.title)
            putLong("date", form.date.toEpochDay())
            putInt("arrival", form.arrivalMinute)
            putBoolean("weekly", form.weekly)
            putInt("days", form.days)
            putString("repeatStart", form.repeatStart?.toString())
            putString("repeatEnd", form.repeatEnd?.toString())
            putString("place", form.place.toJson().toString())
            putString("origin", form.origin.toJson().toString())
            putString("mode", form.mode.name)
            putString("travel", form.travelMinutes)
            form.lookedUpEstimate?.let {
                putLong("lookupSeconds", it.seconds)
                it.fetchedAt?.let { time -> putLong("lookupAt", time.toEpochMilli()) }
                putBoolean("lookupCache", it.fromCache)
            }
            putString("lookupKey", form.lookedUpRoute?.resolve(java.time.Instant.now())?.cacheKey())
            putString("prep", form.prepMinutes)
            putStringArrayList("items", ArrayList(form.items))
            putString("itemInput", form.itemInput)
            putBoolean("alert", form.alertEnabled)
            form.presetDuration?.let { putInt("presetDuration", it) }
        }
    },
    restore = { state ->
        ScheduleForm(
            title = state.getString("title").orEmpty(),
            date = LocalDate.ofEpochDay(state.getLong("date")),
            arrivalMinute = state.getInt("arrival"),
            weekly = state.getBoolean("weekly"),
            days = state.getInt("days"),
            repeatStart = state.getString("repeatStart")?.let(LocalDate::parse),
            repeatEnd = state.getString("repeatEnd")?.let(LocalDate::parse),
            place = JSONObject(state.getString("place").orEmpty()).readPlace(),
            origin = JSONObject(state.getString("origin").orEmpty()).readPlace(),
            mode = TravelMode.valueOf(checkNotNull(state.getString("mode"))),
            travelMinutes = state.getString("travel").orEmpty(),
            prepMinutes = state.getString("prep").orEmpty(),
            items = state.getStringArrayList("items").orEmpty(),
            itemInput = state.getString("itemInput").orEmpty(),
            alertEnabled = state.getBoolean("alert"),
            original = original,
            presetDuration = state.getInt("presetDuration").takeIf { it > 0 },
            lookedUpEstimate = state.getLong("lookupSeconds").takeIf { it > 0 }?.let { seconds ->
                com.godam.tm.domain.TravelEstimate(seconds,
                    state.getLong("lookupAt").takeIf { it > 0 }?.let(java.time.Instant::ofEpochMilli),
                    state.getBoolean("lookupCache"))
            },
            lookedUpRoute = com.godam.tm.domain.RouteInput(
                JSONObject(state.getString("origin").orEmpty()).readPlace(),
                JSONObject(state.getString("place").orEmpty()).readPlace(),
                TravelMode.valueOf(checkNotNull(state.getString("mode"))))
                .takeIf { it.resolve(java.time.Instant.now())?.cacheKey() == state.getString("lookupKey") },
        )
    },
)
