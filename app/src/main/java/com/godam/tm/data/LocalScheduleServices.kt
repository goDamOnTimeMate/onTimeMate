package com.godam.tm.data

import com.godam.tm.domain.*
import java.time.Clock

/** 일정 쓰기는 항상 알림 조정(DepartureAlarms)을 거친다. 기기 알림이 없을 때도 마찬가지다. */
internal class LocalScheduleServices(
    database: ScheduleDatabase,
    clock: Clock,
    delivery: AlarmDelivery = UnavailableAlarmDelivery,
) {
    private val access = DatabaseAccess(database)
    private val sharedSchedules = SharedScheduleStore(SqliteSchedules(access))
    val scheduleRows = sharedSchedules.rows
    val preparations: PreparationStore = SqlitePreparations(access)
    val tasks: TaskStore = SqliteTasks(access)
    val drafts: SuggestionDraftStore = SqliteSuggestionDraft(access)
    private val coordinator = DepartureAlarms(sharedSchedules, SqliteAlarms(access), delivery, clock, preparations)
    val schedules: ScheduleStore = coordinator
    val favorites: FavoriteStore = SqliteFavorites(access)
    val alerts: DepartureAlerts = coordinator

    /** 알림 리시버가 예약 토큰으로 알림을 띄울 때 쓴다. */
    suspend fun deliver(id: String, token: String) = coordinator.deliver(id, token)
    suspend fun restoreAfterBoot() = coordinator.restoreAfterBoot()
}

private object UnavailableAlarmDelivery : AlarmDelivery {
    override fun access() = AlarmAccess(false, false)
    override fun cancel(scheduleId: String) = Unit
    override fun dismiss(scheduleId: String) = Unit
    override fun replace(alarm: DepartureAlarm) = Unit
    override fun show(schedule: Schedule, alarm: DepartureAlarm, preparation: PreparationSummary, onlyIfVisible: Boolean) = Unit
}
