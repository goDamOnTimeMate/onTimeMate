package com.godam.tm.ui

import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import com.godam.tm.data.readPlan
import com.godam.tm.data.readFavorite
import com.godam.tm.data.toJson
import com.godam.tm.domain.Schedule
import com.godam.tm.domain.DepartureFavorite
import com.godam.tm.domain.FavoriteTemplates
import com.godam.tm.domain.ScheduleDraft
import com.godam.tm.domain.ScheduleColor
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

/** 새 일정은 수정·재시도·복원을 거쳐도 같은 ID로 저장한다. 그래야 두 번 저장되지 않는다. */
internal class ScheduleEditorState(private val state: SavedStateHandle) {
    var draft by mutableStateOf(state.get<Bundle>("draft")?.scheduleDraft())
        private set
    var preset by mutableStateOf(state.get<String>("editorPreset")?.let { JSONObject(it).readFavorite() })
        private set

    fun applyPreset(value: DepartureFavorite) {
        val current = draft ?: return
        update(FavoriteTemplates.apply(current, value))
        preset = value
        state["editorPreset"] = value.toJson().toString()
    }

    fun begin(existing: Schedule?, day: LocalDate) {
        state["writeId"] = existing?.id ?: UUID.randomUUID().toString()
        update(existing?.let(ScheduleDraft::from) ?: ScheduleDraft(date = day))
    }

    fun update(value: ScheduleDraft) {
        draft = value
        state["draft"] = value.toBundle()
    }

    fun scheduleToSave(): Schedule? {
        val value = draft ?: return null
        val id = state.get<String>("writeId") ?: return null
        if (value.error() != null) return null
        return value.toSchedule(id)
    }

    fun close() {
        draft = null
        preset = null
        state.remove<String>("editorPreset")
        state.remove<Bundle>("draft")
        state.remove<String>("writeId")
    }
}

internal val DraftSaver = Saver<ScheduleDraft, Bundle>({ it.toBundle() }, { it.scheduleDraft() })

private fun ScheduleDraft.toBundle() = Bundle().apply {
    putString("title", title)
    putLong("date", date.toEpochDay())
    putInt("start", startMinute)
    putInt("end", endMinute)
    putString("location", location)
    putInt("repeat", repeatMask)
    putString("repeatStart", repeatStart?.toString())
    putString("repeatEnd", repeatEnd?.toString())
    putString("plan", departure?.toJson()?.toString())
    putBoolean("alerts", alertEnabled)
    putString("color", color.name)
}

private fun Bundle.scheduleDraft() = ScheduleDraft(
    title = getString("title").orEmpty(),
    date = LocalDate.ofEpochDay(getLong("date")),
    startMinute = getInt("start"),
    endMinute = getInt("end"),
    location = getString("location").orEmpty(),
    repeatMask = getInt("repeat"),
    repeatStart = getString("repeatStart")?.let(LocalDate::parse),
    repeatEnd = getString("repeatEnd")?.let(LocalDate::parse),
    departure = getString("plan")?.let { JSONObject(it).readPlan() },
    alertEnabled = getBoolean("alerts"),
    color = ScheduleColor.fromStored(getString("color")),
)
