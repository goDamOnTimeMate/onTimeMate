package com.godam.tm.demo

import com.godam.tm.domain.*
import java.time.LocalDate

class MemoryAlarms : AlarmStore {
    private val rows = mutableMapOf<Pair<String, LocalDate>, DepartureAlarm>()
    override suspend fun load() = rows.values.toList()
    override suspend fun put(alarm: DepartureAlarm) { rows[alarm.scheduleId to alarm.day] = alarm }
    override suspend fun remove(scheduleId: String, day: LocalDate) { rows.remove(scheduleId to day) }
}
class RecordingDelivery : AlarmDelivery {
    data class Call(val operation: String, val scheduleId: String, val token: String? = null)
    val calls = mutableListOf<Call>()
    var permission = AlarmAccess(true, true)
    var failNextReservation = false
    val pending = mutableMapOf<String, DepartureAlarm>()
    val visible = mutableMapOf<String, PreparationSummary>()
    override fun access() = permission
    override fun replace(alarm: DepartureAlarm) {
        calls += Call("replace", alarm.scheduleId, alarm.token)
        if (failNextReservation) {
            failNextReservation = false
            error("Simulated OS reservation failure")
        }
        pending[alarm.scheduleId] = alarm
    }
    override fun cancel(scheduleId: String) { calls += Call("cancel", scheduleId); pending.remove(scheduleId) }
    override fun dismiss(scheduleId: String) { calls += Call("dismiss", scheduleId); visible.remove(scheduleId) }
    override fun show(schedule: Schedule, alarm: DepartureAlarm, preparation: PreparationSummary, onlyIfVisible: Boolean) {
        calls += Call("show", schedule.id, alarm.token)
        if (!onlyIfVisible || schedule.id in visible) visible[schedule.id] = preparation
        if (!onlyIfVisible) pending.remove(schedule.id)
    }
}
class MemoryPreferences : PreferencesStore {
    private var value = UserPreferences()
    override suspend fun load() = value
    override suspend fun save(value: UserPreferences) { this.value = value }
}

