package com.godam.tm.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.time.Clock

sealed interface TravelLookup {
    data class Ready(val estimate: TravelEstimate) : TravelLookup
    data class Unavailable(val problem: RouteProblem?, val recent: TravelEstimate?) : TravelLookup
}

/** UC-01: one policy for explicit lookup and recovery, independent of the provider and UI. */
class TravelTimeService(
    private val source: TravelTimeSource,
    private val cache: EstimateCache,
    private val clock: Clock,
) {
    suspend fun fresh(query: RouteQuery): TravelEstimate {
        val estimate = TravelEstimate(source.seconds(query), clock.instant())
        currentCoroutineContext().ensureActive()
        optionalCache { cache.remember(query, estimate) }
        return estimate
    }

    suspend fun lookup(query: RouteQuery, online: Boolean): TravelLookup {
        val problem = if (online) {
            try {
                return TravelLookup.Ready(fresh(query))
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                (failure as? RouteFailure)?.problem ?: RouteProblem.UNAVAILABLE
            }
        } else null
        val now = clock.instant()
        val recent = optionalCache { cache.recent(query, now) }
            ?.takeIf { it.recent(now) }?.copy(fromCache = true)
        return TravelLookup.Unavailable(problem, recent)
    }

    private suspend fun <T> optionalCache(work: suspend () -> T): T? = try {
        work()
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: Exception) {
        // Cache failure must not discard a valid live result or block manual entry.
        null
    }
}
