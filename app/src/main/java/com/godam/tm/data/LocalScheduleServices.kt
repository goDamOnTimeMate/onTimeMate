package com.godam.tm.data

import com.godam.tm.domain.*
import java.time.Clock

/** The schedule UI always writes through alarm reconciliation, including before OS delivery is linked. */
internal class LocalScheduleServices(
    database: ScheduleDatabase,
    clock: Clock,
    delivery: AlarmDelivery = UnavailableAlarmDelivery,
) {
    private val access = DatabaseAccess(database)
    private val sharedSchedules = SharedScheduleStore(SqliteSchedules(access))
    val scheduleRows = sharedSchedules.rows
    private val coordinator = DepartureAlarms(sharedSchedules, SqliteAlarms(access), delivery, clock, SqlitePreparations(access))
    val schedules: ScheduleStore = coordinator
    val favorites: FavoriteStore = SqliteFavorites(access)
    val alerts: DepartureAlerts = coordinator
}

private object UnavailableAlarmDelivery : AlarmDelivery {
    override fun access() = AlarmAccess(false, false)
    override fun cancel(scheduleId: String) = Unit
    override fun dismiss(scheduleId: String) = Unit
    override fun replace(alarm: DepartureAlarm) = Unit
    override fun show(schedule: Schedule, alarm: DepartureAlarm, preparation: PreparationSummary, onlyIfVisible: Boolean) = Unit
}
