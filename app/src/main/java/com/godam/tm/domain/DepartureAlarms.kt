package com.godam.tm.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

enum class AlarmPhase { WAITING, DELIVERED, DEPARTED, MISSED }

data class DepartureAlarm(
    val scheduleId: String,
    val day: LocalDate,
    val departure: Instant,
    val trigger: Instant,
    val token: String = UUID.randomUUID().toString(),
    val phase: AlarmPhase = AlarmPhase.WAITING,
    val snoozed: Boolean = false,
)

data class AlarmAccess(val notifications: Boolean, val exact: Boolean) {
    val allowed get() = notifications && exact
}

data class AlarmSnapshot(
    val access: AlarmAccess = AlarmAccess(false, false),
    val entries: List<DepartureAlarm> = emptyList(),
    val error: String? = null,
)

interface AlarmStore {
    suspend fun load(): List<DepartureAlarm>
    suspend fun put(alarm: DepartureAlarm)
    suspend fun remove(scheduleId: String, day: LocalDate)
}

/** One pending OS alarm and one visible notification per schedule, regardless of occurrence. */
interface AlarmDelivery {
    fun access(): AlarmAccess
    fun replace(alarm: DepartureAlarm)
    fun cancel(scheduleId: String)
    fun dismiss(scheduleId: String)
    fun show(schedule: Schedule, alarm: DepartureAlarm, preparation: PreparationSummary, onlyIfVisible: Boolean = false)
}

interface DepartureAlerts {
    val state: StateFlow<AlarmSnapshot>
    suspend fun restore()
    suspend fun complete(id: String, day: LocalDate)
    suspend fun snooze(id: String, day: LocalDate)
    suspend fun refreshPreparations()
}

/** Serializes schedule writes, alarm delivery and actions. DB commits survive OS scheduling failure. */
class DepartureAlarms(
    private val schedules: ScheduleStore,
    private val records: AlarmStore,
    private val delivery: AlarmDelivery,
    private val clock: Clock,
    private val preparations: PreparationReader,
) : ScheduleStore, DepartureAlerts {
    private val mutex = Mutex()
    private val snapshot = MutableStateFlow(AlarmSnapshot())
    override val state: StateFlow<AlarmSnapshot> = snapshot

    override suspend fun load() = schedules.load()

    override suspend fun save(schedule: Schedule, isNew: Boolean): List<Schedule> = mutate(schedule.id) {
        schedules.save(schedule, isNew)
    }

    override suspend fun delete(id: String): List<Schedule> = mutate(null) {
        schedules.delete(id)
    }

    override suspend fun refresh(original: Schedule, estimate: TravelEstimate): Schedule? = mutate(original.id) {
        schedules.refresh(original, estimate)
    }

    private suspend fun <T> mutate(changedId: String?, action: suspend () -> T): T = mutex.withLock {
        // Cancellation after a DB commit must not strand an old OS alarm.
        withContext(NonCancellable) {
            val result = action()
            safely { reconcile(changedId) }
            result
        }
    }

    override suspend fun restore() = mutex.withLock { safely { reconcile(); refreshVisiblePreparations() } }
    suspend fun restoreAfterBoot() = mutex.withLock { safely { reconcile(discardPast = true) } }
    override suspend fun refreshPreparations() = mutex.withLock { safely { refreshVisiblePreparations() } }

    private suspend fun preparationData(): PreparationData? = try { preparations.load() }
    catch (cancel: CancellationException) { throw cancel }
    catch (_: Exception) { null }

    private suspend fun refreshVisiblePreparations() {
        if (!delivery.access().allowed) return
        val data = preparationData()
        val rows = schedules.load().associateBy { it.id }
        records.load().filter { it.phase == AlarmPhase.DELIVERED }.forEach { alarm ->
            rows[alarm.scheduleId]?.takeIf { it.alertEnabled && valid(it, alarm) }?.let {
                delivery.show(it, alarm, data?.summary(it.id, alarm.day) ?: PreparationSummary(null), onlyIfVisible = true)
            }
        }
    }

    override suspend fun complete(id: String, day: LocalDate) = act(id, day, false)
    override suspend fun snooze(id: String, day: LocalDate) = act(id, day, true)

    private suspend fun act(id: String, day: LocalDate, snooze: Boolean) = mutex.withLock {
        safely {
            val schedule = schedules.load().find { it.id == id } ?: return@safely
            val plan = schedule.departure ?: return@safely
            if (!schedule.occursOn(day)) return@safely
            val existing = records.load().find { it.scheduleId == id && it.day == day }
            if (existing?.phase == AlarmPhase.DEPARTED) return@safely
            if (snooze && (!schedule.alertEnabled || !delivery.access().allowed)) {
                snapshot.value = snapshot.value.copy(access = delivery.access(), error = "알림 설정을 확인한 뒤 다시 시도해 주세요.")
                return@safely
            }
            records.put(DepartureAlarm(id, day, departureAt(day, schedule.startMinute, clock.zone, plan),
                clock.instant().plusSeconds(300), phase = if (snooze) AlarmPhase.WAITING else AlarmPhase.DEPARTED, snoozed = snooze))
            delivery.cancel(id)
            delivery.dismiss(id)
            reconcile()
        }
    }

    /** Receiver tokens invalidate replaced/cancelled alarms, including broadcasts already in flight. */
    suspend fun deliver(id: String, token: String) = mutex.withLock {
        safely {
            val schedule = schedules.load().find { it.id == id } ?: return@safely
            val alarm = records.load().find { it.scheduleId == id && it.token == token } ?: return@safely
            if (alarm.phase != AlarmPhase.WAITING || !schedule.alertEnabled || !valid(schedule, alarm) || !delivery.access().allowed) return@safely
            if (alarm.trigger > clock.instant().plusSeconds(1)) return@safely
            delivery.show(schedule, alarm, preparationData()?.summary(id, alarm.day) ?: PreparationSummary(null))
            records.put(alarm.copy(phase = AlarmPhase.DELIVERED))
            reconcile()
        }
    }

    private fun valid(schedule: Schedule, alarm: DepartureAlarm): Boolean =
        schedule.occursOn(alarm.day) && schedule.departure?.let {
            departureAt(alarm.day, schedule.startMinute, clock.zone, it) == alarm.departure
        } == true

    private suspend fun reconcile(changedId: String? = null, discardPast: Boolean = false) {
        val rows = schedules.load()
        val now = clock.instant()
        val today = LocalDate.now(clock)
        val access = delivery.access()
        val entries = records.load().toMutableList()
        for (entry in entries.toList()) {
            val schedule = rows.find { it.id == entry.scheduleId }
            if (schedule == null || !valid(schedule, entry)) {
                delivery.cancel(entry.scheduleId)
                delivery.dismiss(entry.scheduleId)
                records.remove(entry.scheduleId, entry.day)
                entries.remove(entry)
            } else if (schedule.repeatMask != 0 && entry.day < today.minusDays(7) && entry.trigger < now) {
                records.remove(entry.scheduleId, entry.day)
                entries.remove(entry)
            } else if (entry.phase == AlarmPhase.WAITING && changedId != entry.scheduleId &&
                entry.trigger <= (if (discardPast) now else now.minusSeconds(60))) {
                val missed = entry.copy(phase = AlarmPhase.MISSED)
                records.put(missed)
                entries[entries.indexOf(entry)] = missed
            }
        }
        for (schedule in rows) {
            if (!schedule.alertEnabled || schedule.departure == null) {
                delivery.cancel(schedule.id)
                delivery.dismiss(schedule.id)
                continue
            }
            val saved = entries.filter { it.scheduleId == schedule.id }
            var target = saved.filter { it.phase == AlarmPhase.WAITING && it.snoozed && it.trigger > now }.minByOrNull { it.trigger }
            var day = nextOccurrence(schedule, if (changedId == schedule.id && schedule.repeatMask == 0) schedule.date else today)
            var attempts = 0
            while (target == null && day != null && attempts++ <= saved.size + 1) {
                val occurrence = day
                val old = saved.find { it.day == occurrence }
                val departure = departureAt(occurrence, schedule.startMinute, clock.zone, schedule.departure)
                val trigger = old?.trigger ?: maxOf(departure, now.plusSeconds(1))
                // Foreground reconciliation must not consume an alarm whose receiver is just starting.
                val expired = if (old != null) old.trigger <= (if (discardPast) now else now.minusSeconds(60)) else departure <= now
                when {
                    old != null && old.phase != AlarmPhase.WAITING -> Unit
                    expired && changedId != schedule.id -> {
                        val missed = (old ?: DepartureAlarm(schedule.id, occurrence, departure, trigger)).copy(phase = AlarmPhase.MISSED)
                        records.put(missed)
                    }
                    else -> target = old ?: DepartureAlarm(schedule.id, occurrence, departure, trigger).also { records.put(it) }
                }
                day = if (schedule.repeatMask == 0) null else nextOccurrence(schedule, occurrence.plusDays(1))
            }
            if (target != null && access.allowed) delivery.replace(target) else delivery.cancel(schedule.id)
        }
        snapshot.value = AlarmSnapshot(access, records.load())
    }

    private suspend fun safely(block: suspend () -> Unit) {
        try { block() }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) {
            snapshot.value = snapshot.value.copy(
                access = runCatching { delivery.access() }.getOrDefault(snapshot.value.access),
                error = "일정은 유지되지만 알림을 갱신하지 못했어요. 다시 시도해 주세요.",
            )
        }
    }
}
