package com.godam.tm.data

import com.godam.tm.domain.*
import java.time.Clock
import java.time.LocalDate

/** 일정 쓰기는 항상 알림 조정(DepartureAlarms)을 거친다. 기기 알림이 없을 때도 마찬가지다. */
internal class LocalScheduleServices(
    database: ScheduleDatabase,
    clock: Clock,
    delivery: AlarmDelivery = UnavailableAlarmDelivery,
    preparationStore: PreparationStore? = null,
) {
    private val access = DatabaseAccess(database)
    private val sharedSchedules = SharedScheduleStore(SqliteSchedules(access))
    val scheduleRows = sharedSchedules.rows
    val preparations: PreparationStore = preparationStore ?: SqlitePreparations(access)
    val tasks: TaskStore = SqliteTasks(access)
    val drafts = SqliteSuggestionDraft(access)
    private val coordinator = DepartureAlarms(sharedSchedules, SqliteAlarms(access), delivery, clock, preparations)
    val schedules: ScheduleStore = coordinator
    val favorites: FavoriteStore = SqliteFavorites(access)
    val estimates: EstimateCache = SqliteEstimateCache(access)
    val alerts: DepartureAlerts = coordinator

    suspend fun saveWithPreparations(schedule: Schedule, isNew: Boolean, items: List<String>): PreparationData =
        coordinator.saveWithPreparations(schedule.id) {
            sharedSchedules.saveAndPublish {
                access.write {
                    val names = items.map(String::trim).filter(String::isNotEmpty).distinct()
                    val existing = preparations().forSchedule(schedule.id)
                    val saved = if (isNew) find(schedule.id) else null
                    if (saved != null) {
                        // 프로세스 종료 직전에 이미 반영된 등록은 같은 작성 ID로 복구한다.
                        check(saved == schedule && existing.map { it.name }.toSet() == names.toSet())
                    } else {
                        save(schedule, isNew)
                        existing.filter { it.name !in names }.forEach { deletePreparation(it.id) }
                        names.filter { name -> existing.none { it.name == name } }.forEach { name ->
                            savePreparation(PreparationItem(scheduleId = schedule.id, name = name), isNew = true)
                        }
                    }
                    loadAll() to preparations()
                }
            }
        }

    suspend fun setScheduleColor(id: String, color: ScheduleColor) {
        sharedSchedules.saveAndPublish {
            access.write {
                setScheduleColor(id, color)
                loadAll() to Unit
            }
        }
    }

    suspend fun excludeOccurrence(id: String, day: LocalDate) = coordinator.excludeOccurrence {
        sharedSchedules.saveAndPublish {
            access.write {
                excludeOccurrence(id, day)
                loadAll() to Unit
            }
        }
    }

    suspend fun setOccurrenceTime(id: String, day: LocalDate, time: ScheduleTime) = coordinator.editOccurrenceTime(id, day) {
        sharedSchedules.saveAndPublish {
            access.write {
                setOccurrenceTime(id, day, time)
                loadAll() to Unit
            }
        }
    }

    /** 알림 리시버가 예약 토큰으로 알림을 띄울 때 쓴다. */
    suspend fun deliver(id: String, token: String) = coordinator.deliver(id, token)
    suspend fun nudge(id: String, day: LocalDate, token: String, show: () -> Unit) =
        coordinator.nudge(id, day, token, show)
    suspend fun actOnNotification(id: String, day: LocalDate, token: String, snooze: Boolean) =
        coordinator.actOnNotification(id, day, token, snooze)
    suspend fun restoreAfterBoot() = coordinator.restoreAfterBoot()
    suspend fun restoreAfterTimeZoneChange() = coordinator.restoreAfterTimeZoneChange()
}

private object UnavailableAlarmDelivery : AlarmDelivery {
    override fun access() = AlarmAccess(false, false)
    override fun cancel(scheduleId: String) = Unit
    override fun dismiss(scheduleId: String) = Unit
    override fun replace(alarm: DepartureAlarm) = Unit
    override fun show(schedule: Schedule, alarm: DepartureAlarm, preparation: PreparationSummary, onlyIfVisible: Boolean) = Unit
}
