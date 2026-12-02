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
import java.time.ZoneId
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

/** 일정당 출발 예약 하나와 보이는 알림 하나를 관리한다. */
interface AlarmDelivery {
    fun access(): AlarmAccess
    fun replace(alarm: DepartureAlarm)
    fun cancel(scheduleId: String) // 출발 예약
    fun dismiss(scheduleId: String) // 보이는 알림과 그 알림에 붙은 무응답 재알림
    fun dismissOccurrence(alarm: DepartureAlarm) = dismiss(alarm.scheduleId)
    fun show(schedule: Schedule, alarm: DepartureAlarm, preparation: PreparationSummary, onlyIfVisible: Boolean = false)
}

interface DepartureAlerts {
    val state: StateFlow<AlarmSnapshot>
    suspend fun restore()
    suspend fun complete(id: String, day: LocalDate): Boolean
    suspend fun snooze(id: String, day: LocalDate): Boolean
    suspend fun refreshPreparations()
}

/** 일정 저장, 알림 전달, 버튼 동작을 한 줄로 세운다. OS 예약이 실패해도 DB에 저장한 일정은 남는다. */
class DepartureAlarms(
    private val schedules: ScheduleStore,
    private val records: AlarmStore,
    private val delivery: AlarmDelivery,
    private val clock: Clock,
    private val preparations: PreparationReader,
) : ScheduleStore, DepartureAlerts {
    private val mutex = Mutex()
    private val snapshot = MutableStateFlow(AlarmSnapshot())
    private var lastZone = clock.zone
    override val state: StateFlow<AlarmSnapshot> = snapshot

    override suspend fun load() = schedules.load()

    override suspend fun save(schedule: Schedule, isNew: Boolean): List<Schedule> = mutate(schedule.id) {
        schedules.save(schedule, isNew)
    }

    internal suspend fun saveWithPreparations(id: String, persist: suspend () -> PreparationData): PreparationData =
        mutate(id, action = persist)

    internal suspend fun excludeOccurrence(persist: suspend () -> Unit) = mutate(null, action = persist)

    internal suspend fun editOccurrenceTime(id: String, day: LocalDate, persist: suspend () -> Unit) = mutate(id, day, persist)

    internal suspend fun nudge(id: String, day: LocalDate, token: String, show: () -> Unit) = mutex.withLock {
        safely(Unit) {
            val schedule = schedules.load().find { it.id == id } ?: return@safely
            val entry = records.load().find { it.scheduleId == id && it.day == day && it.token == token }
                ?: return@safely
            if (entry.phase == AlarmPhase.DELIVERED && schedule.alertEnabled && valid(schedule, entry)) show()
        }
    }

    override suspend fun delete(id: String): List<Schedule> = mutate(null) {
        schedules.delete(id)
    }

    override suspend fun refresh(original: Schedule, estimate: TravelEstimate): Schedule? = mutate(original.id) {
        schedules.refresh(original, estimate)
    }

    private suspend fun <T> mutate(changedId: String?, changedDay: LocalDate? = null, action: suspend () -> T): T = mutex.withLock {
        // DB 저장 뒤에 취소돼도 예전 OS 알람이 남지 않게 끝까지 정리한다.
        withContext(NonCancellable) {
            val result = action()
            safely(Unit) { reconcile(changedId, changedDay) }
            result
        }
    }

    override suspend fun restore() = mutex.withLock { safely(Unit) { reconcile(); refreshVisiblePreparations() } }
    suspend fun restoreAfterBoot() = mutex.withLock { safely(Unit) { reconcile(discardPast = true) } }
    suspend fun restoreAfterTimeZoneChange() = mutex.withLock {
        safely(Unit) { reconcile(timeZoneChanged = true); refreshVisiblePreparations() }
    }
    override suspend fun refreshPreparations() = mutex.withLock { safely(Unit) { refreshVisiblePreparations() } }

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

    internal suspend fun actOnNotification(id: String, day: LocalDate, token: String, snooze: Boolean) =
        act(id, day, snooze, expectedToken = token)

    private suspend fun act(id: String, day: LocalDate, snooze: Boolean, expectedToken: String? = null) = mutex.withLock {
        safely(false) {
            if (snapshot.value.error != null) snapshot.value = snapshot.value.copy(error = null)
            val schedule = schedules.load().find { it.id == id } ?: return@safely false
            val plan = schedule.departure ?: return@safely false
            if (!schedule.occursOn(day)) return@safely false
            val entries = records.load()
            val existing = entries.find { it.scheduleId == id && it.day == day }
            if (expectedToken != null &&
                (existing == null || existing.token != expectedToken || existing.phase != AlarmPhase.DELIVERED))
                return@safely false
            if (existing?.phase == AlarmPhase.DEPARTED) return@safely !snooze
            val access = delivery.access()
            if (snooze && (!schedule.alertEnabled || !access.allowed)) {
                snapshot.value = snapshot.value.copy(access = access, error = "알림 설정을 확인한 뒤 다시 시도해 주세요.")
                return@safely false
            }
            val now = clock.instant()
            val departure = departureAt(day, schedule.timeOn(day).startMinute, clock.zone, plan)
            withContext(NonCancellable) {
                if (snooze) {
                    val alarm = DepartureAlarm(id, day, departure, now.plusSeconds(300), snoozed = true)
                    records.put(alarm)
                    try {
                        delivery.replace(alarm)
                    } catch (error: Exception) {
                        // 예약 실패 후에도 현재 알림과 회차 상태를 유지한다.
                        if (existing == null) records.remove(id, day) else records.put(existing)
                        throw error
                    }
                    delivery.dismiss(id)
                    snapshot.value = AlarmSnapshot(access, entries.filterNot { it == existing } + alarm)
                } else {
                    records.put(DepartureAlarm(id, day, departure, now, phase = AlarmPhase.DEPARTED))
                    delivery.cancel(id)
                    delivery.dismiss(id)
                    safely(Unit) { reconcile() }
                }
            }
            true
        }
    }

    /** 토큰이 다르면 이미 바뀌었거나 취소된 알람이다. 이미 출발한 브로드캐스트도 여기서 걸러진다. */
    suspend fun deliver(id: String, token: String) = mutex.withLock {
        safely(Unit) {
            val schedule = schedules.load().find { it.id == id } ?: return@safely
            val alarm = records.load().find { it.scheduleId == id && it.token == token } ?: return@safely
            if (alarm.phase != AlarmPhase.WAITING || !schedule.alertEnabled || !valid(schedule, alarm) || !delivery.access().allowed) return@safely
            if (alarm.trigger > clock.instant().plusSeconds(1)) return@safely
            delivery.show(schedule, alarm, preparationData()?.summary(id, alarm.day) ?: PreparationSummary(null))
            records.put(alarm.copy(phase = AlarmPhase.DELIVERED))
            reconcile()
        }
    }

    private fun scheduledDeparture(schedule: Schedule, day: LocalDate, zone: ZoneId): Instant? =
        schedule.departure?.takeIf { schedule.occursOn(day) }
            ?.let { departureAt(day, schedule.timeOn(day).startMinute, zone, it) }

    private fun valid(schedule: Schedule, alarm: DepartureAlarm): Boolean =
        scheduledDeparture(schedule, alarm.day, clock.zone) == alarm.departure

    private suspend fun reconcile(
        changedId: String? = null,
        changedDay: LocalDate? = null,
        discardPast: Boolean = false,
        timeZoneChanged: Boolean = false,
    ) {
        fun changed(id: String, day: LocalDate) = changedId == id && (changedDay == null || changedDay == day)

        val rows = schedules.load()
        val now = clock.instant()
        val zone = clock.zone
        val today = now.atZone(zone).toLocalDate()
        val access = delivery.access()
        val entries = records.load().toMutableList()
        for (entry in entries.toList()) {
            val schedule = rows.find { it.id == entry.scheduleId }
            val departure = schedule?.let { scheduledDeparture(it, entry.day, zone) }
            val preserve = entry.phase == AlarmPhase.DELIVERED || entry.phase == AlarmPhase.DEPARTED ||
                (entry.phase == AlarmPhase.WAITING && entry.snoozed)
            val wasInPreviousZone = zone != lastZone && schedule != null &&
                scheduledDeparture(schedule, entry.day, lastZone) == entry.departure
            if (preserve && departure != null && departure != entry.departure &&
                (timeZoneChanged || wasInPreviousZone)) {
                val updated = entry.copy(departure = departure)
                records.put(updated)
                entries[entries.indexOf(entry)] = updated
            } else if (schedule == null || departure != entry.departure) {
                val editedDate = changedDay == entry.day && changedId == entry.scheduleId
                if (!editedDate || entry.phase == AlarmPhase.WAITING) delivery.cancel(entry.scheduleId)
                if (editedDate || entry.day in schedule?.excludedDays.orEmpty()) {
                    if (entry.phase == AlarmPhase.DELIVERED) delivery.dismissOccurrence(entry)
                } else {
                    delivery.dismiss(entry.scheduleId)
                }
                records.remove(entry.scheduleId, entry.day)
                entries.remove(entry)
            } else if (schedule.repeatMask != 0 && entry.day < today.minusDays(7) && entry.trigger < now) {
                records.remove(entry.scheduleId, entry.day)
                entries.remove(entry)
            } else if (entry.phase == AlarmPhase.WAITING && !changed(entry.scheduleId, entry.day) &&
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
                val departure = departureAt(occurrence, schedule.timeOn(occurrence).startMinute, zone, schedule.departure)
                val trigger = old?.trigger ?: maxOf(departure, now.plusSeconds(1))
                // 리시버가 막 시작된 알람을 앱 화면 쪽 정리가 먼저 처리해 버리지 않게 한다.
                val expired = if (old != null) old.trigger <= (if (discardPast) now else now.minusSeconds(60)) else departure <= now
                when {
                    old != null && old.phase != AlarmPhase.WAITING -> Unit
                    expired && !changed(schedule.id, occurrence) -> {
                        val missed = (old ?: DepartureAlarm(schedule.id, occurrence, departure, trigger)).copy(phase = AlarmPhase.MISSED)
                        records.put(missed)
                    }
                    else -> target = old ?: DepartureAlarm(schedule.id, occurrence, departure, trigger).also { records.put(it) }
                }
                day = if (schedule.repeatMask == 0) null else nextOccurrence(schedule, occurrence.plusDays(1))
            }
            if (target != null && access.allowed) delivery.replace(target) else delivery.cancel(schedule.id)
            if (!access.allowed) delivery.dismiss(schedule.id)
        }
        lastZone = zone
        snapshot.value = AlarmSnapshot(access, records.load())
    }

    private suspend fun <T> safely(fallback: T, block: suspend () -> T): T {
        return try { block() }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) {
            snapshot.value = snapshot.value.copy(
                access = runCatching { delivery.access() }.getOrDefault(snapshot.value.access),
                error = "일정은 유지되지만 알림을 갱신하지 못했어요. 다시 시도해 주세요.",
            )
            fallback
        }
    }
}
