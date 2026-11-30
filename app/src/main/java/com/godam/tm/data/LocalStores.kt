package com.godam.tm.data

import com.godam.tm.domain.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate

/** 모든 저장소가 하나의 DB 잠금과 IO 스레드를 같이 쓴다. */
class DatabaseAccess(
    private val database: ScheduleDatabase,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()
    suspend fun <T> read(block: ScheduleDatabase.() -> T): T = withContext(dispatcher) {
        mutex.withLock { database.block() }
    }
    suspend fun <T> write(block: ScheduleDatabase.() -> T): T = read { transaction { block() } }
}

class SqliteSchedules(private val access: DatabaseAccess) : ScheduleStore {
    override suspend fun load(): List<Schedule> = access.read { loadAll() }
    override suspend fun save(schedule: Schedule, isNew: Boolean): List<Schedule> = access.write {
        save(schedule, isNew)
        loadAll()
    }
    override suspend fun delete(id: String): List<Schedule> = access.write { delete(id); loadAll() }

    override suspend fun refresh(original: Schedule, estimate: TravelEstimate): Schedule? = access.write {
        val plan = original.departure
        if (plan == null || find(original.id) != original) null
        else {
            save(original.copy(departure = plan.copy(estimate = estimate, refreshOnConnect = false)), false)
            find(original.id)
        }
    }
}

class SqliteFavorites(private val access: DatabaseAccess) : FavoriteStore {
    override suspend fun load(): List<DepartureFavorite> = access.read { favorites() }
    override suspend fun save(favorite: DepartureFavorite): List<DepartureFavorite> = access.write {
        saveFavorite(favorite)
        favorites()
    }
    override suspend fun delete(id: String): List<DepartureFavorite> = access.write { deleteFavorite(id); favorites() }
}

class SqliteEstimateCache(private val access: DatabaseAccess) : EstimateCache {
    override suspend fun recent(route: RouteQuery, now: Instant): TravelEstimate? = access.write { recentEstimate(route, now) }
    override suspend fun remember(route: RouteQuery, estimate: TravelEstimate) = access.write { rememberEstimate(route, estimate) }
}

class SqliteAlarms(private val access: DatabaseAccess) : AlarmStore {
    override suspend fun load() = access.read { alarms() }
    override suspend fun put(alarm: DepartureAlarm) = access.write { putAlarm(alarm) }
    override suspend fun remove(scheduleId: String, day: LocalDate) = access.write { removeAlarm(scheduleId, day) }
}

class SqlitePreparations(private val access: DatabaseAccess) : PreparationStore {
    override suspend fun load() = access.read { preparations() }
    override suspend fun save(item: PreparationItem, isNew: Boolean) = access.write { savePreparation(item, isNew); preparations() }
    override suspend fun delete(id: String) = access.write { deletePreparation(id); preparations() }
    override suspend fun setChecked(id: String, day: LocalDate, checked: Boolean) = access.write { checkPreparation(id, day, checked); preparations() }
}

class SqliteTasks(private val access: DatabaseAccess) : TaskStore {
    override suspend fun load() = access.read { tasks() }
    override suspend fun save(item: TaskItem, isNew: Boolean) = access.write { saveTask(item, isNew); tasks() }
    override suspend fun delete(id: String) = access.write { deleteTask(id); tasks() }
    override suspend fun setCompleted(id: String, completed: Boolean) = access.write { completeTask(id, completed); tasks() }
}

class SqliteSuggestionDraft(private val access: DatabaseAccess) : SuggestionDraftStore {
    override suspend fun load() = state().content
    override suspend fun save(content: String) = saveState(content).content

    internal suspend fun state() = access.read { suggestionState() }
    internal suspend fun saveState(content: String) = access.write { saveSuggestionDraft(content); suggestionState() }
    internal suspend fun queue(content: String) = access.write { queueSuggestion(content) }
    internal suspend fun acknowledge(requestId: String) = access.write { acknowledgeSuggestion(requestId); suggestionState() }
}
