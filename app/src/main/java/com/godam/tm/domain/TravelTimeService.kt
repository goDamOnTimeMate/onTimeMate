package com.godam.tm.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.time.Clock

sealed interface TravelLookup {
    data class Ready(val estimate: TravelEstimate) : TravelLookup
    data class Unavailable(val problem: RouteProblem?, val recent: TravelEstimate?) : TravelLookup
}

/** 이동 시간 조회 규칙. 직접 조회할 때와 연결이 돌아왔을 때 같은 규칙을 쓴다. (UC-01) */
class TravelTimeService(
    private val source: TravelTimeSource,
    private val cache: EstimateCache,
    private val clock: Clock,
) {
    suspend fun recent(query: RouteQuery): TravelEstimate? {
        val now = clock.instant()
        return optionalCache { cache.recent(query, now) }
            ?.takeIf { it.recent(now) }?.copy(fromCache = true)
    }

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
        return TravelLookup.Unavailable(problem, recent(query))
    }

    private suspend fun <T> optionalCache(work: suspend () -> T): T? = try {
        work()
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: Exception) {
        // 캐시가 실패해도 방금 받은 값은 쓰고, 직접 입력도 막지 않는다.
        null
    }
}
