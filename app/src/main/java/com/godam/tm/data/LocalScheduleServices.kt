package com.godam.tm.data

import com.godam.tm.domain.*
import java.time.Clock

/** The schedule UI always writes through alarm reconciliation, including before OS delivery is linked. */
internal fun localScheduleServices(
    database: ScheduleDatabase,
    clock: Clock,
    delivery: AlarmDelivery = UnavailableAlarmDelivery,
): DepartureAlarms {
    val access = DatabaseAccess(database)
    return DepartureAlarms(SqliteSchedules(access), SqliteAlarms(access), delivery, clock, SqlitePreparations(access))
}

private object UnavailableAlarmDelivery : AlarmDelivery {
    override fun access() = AlarmAccess(false, false)
    override fun cancel(scheduleId: String) = Unit
    override fun dismiss(scheduleId: String) = Unit
    override fun replace(alarm: DepartureAlarm) = Unit
    override fun show(schedule: Schedule, alarm: DepartureAlarm, preparation: PreparationSummary, onlyIfVisible: Boolean) = Unit
}
