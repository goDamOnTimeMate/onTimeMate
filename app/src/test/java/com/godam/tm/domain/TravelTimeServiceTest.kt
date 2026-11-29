package com.godam.tm.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class TravelTimeServiceTest {
    private val now = Instant.parse("2026-11-15T00:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val query = RouteQuery(GeoPoint(37.63, 127.02), GeoPoint(37.60, 127.03), TravelMode.TRANSIT)

    @Test fun aValidLiveResultSurvivesCacheWriteFailure() = runBlocking {
        val cache = MemoryEstimates().apply { writeFailure = IOException("disk unavailable") }
        val source = StubSource { 889 }
        val result = TravelTimeService(source, cache, clock).lookup(query, true) as TravelLookup.Ready
        assertEquals(TravelEstimate(889, now), result.estimate)
        assertEquals(listOf(query), source.calls)
    }

    @Test fun offlineFallbackMatchesCoordinatesModeAndTenMinuteBoundary() = runBlocking {
        val source = StubSource { error("Offline lookup must not call the provider") }
        val cache = MemoryEstimates()
        cache.remember(query, TravelEstimate(840, now.minusSeconds(600)))
        val travel = TravelTimeService(source, cache, clock)
        assertEquals(TravelEstimate(840, now.minusSeconds(600), true), (travel.lookup(query, false) as TravelLookup.Unavailable).recent)
        assertNull((travel.lookup(query.copy(mode = TravelMode.WALK), false) as TravelLookup.Unavailable).recent)
        assertNull((travel.lookup(query.copy(destination = query.origin), false) as TravelLookup.Unavailable).recent)
        cache.remember(query, TravelEstimate(840, now.minusSeconds(601)))
        assertNull((travel.lookup(query, false) as TravelLookup.Unavailable).recent)
        assertTrue(source.calls.isEmpty())
    }

    @Test fun providerFailureOffersRecentValueWithoutChangingItsTimestamp() = runBlocking {
        val cache = MemoryEstimates()
        cache.remember(query, TravelEstimate(1200, now.minusSeconds(30)))
        val source = StubSource { throw RouteFailure(RouteProblem.QUOTA) }
        val result = TravelTimeService(source, cache, clock).lookup(query, true) as TravelLookup.Unavailable
        assertEquals(RouteProblem.QUOTA, result.problem)
        assertEquals(now.minusSeconds(30), result.recent!!.fetchedAt)
        assertTrue(result.recent.fromCache)
    }

    @Test fun cacheReadFailureStillAllowsManualFallback() = runBlocking {
        val cache = MemoryEstimates().apply { readFailure = IOException("disk unavailable") }
        val result = TravelTimeService(StubSource { throw IOException() }, cache, clock).lookup(query, true)
        assertEquals(TravelLookup.Unavailable(RouteProblem.UNAVAILABLE, null), result)
    }

    @Test fun providerAndCacheCancellationAreNeverConvertedToFallback() = runBlocking {
        for (cacheCancellation in listOf(false, true)) {
            val cache = MemoryEstimates().apply { if (cacheCancellation) writeFailure = CancellationException() }
            val source = StubSource { if (!cacheCancellation) throw CancellationException() else 889 }
            try {
                TravelTimeService(source, cache, clock).lookup(query, true)
                fail("Cancellation must propagate to the screen lifetime")
            } catch (_: CancellationException) { }
            assertTrue(cache.values.isEmpty())
        }
    }

    @Test fun invalidProviderDurationIsRejectedAndSuccessfulLookupIsCached() = runBlocking {
        val cache = MemoryEstimates()
        assertEquals(TravelLookup.Unavailable(RouteProblem.UNAVAILABLE, null), TravelTimeService(StubSource { 0 }, cache, clock).lookup(query, true))
        val service = TravelTimeService(StubSource { 225 }, cache, clock)
        val estimate = service.fresh(query.copy(mode = TravelMode.CAR))
        assertEquals(225L, estimate.seconds)
        assertEquals(estimate, cache.values[query.copy(mode = TravelMode.CAR)])
    }
}

internal class StubSource(private val result: suspend (RouteQuery) -> Long) : TravelTimeSource {
    val calls = mutableListOf<RouteQuery>()
    override suspend fun seconds(route: RouteQuery): Long { calls += route; return result(route) }
}

internal class MemoryEstimates : EstimateCache {
    val values = mutableMapOf<RouteQuery, TravelEstimate>()
    var readFailure: Exception? = null
    var writeFailure: Exception? = null
    override suspend fun recent(route: RouteQuery, now: Instant): TravelEstimate? {
        readFailure?.let { throw it }
        return values[route]?.takeIf { it.recent(now) }?.copy(fromCache = true)
    }
    override suspend fun remember(route: RouteQuery, estimate: TravelEstimate) {
        writeFailure?.let { throw it }
        values[route] = estimate
    }
}
