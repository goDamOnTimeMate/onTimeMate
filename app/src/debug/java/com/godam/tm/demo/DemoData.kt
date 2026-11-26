package com.godam.tm.demo

import com.godam.tm.domain.*
import java.time.*
import java.util.concurrent.atomic.AtomicReference

/** A fresh, controllable clock per graph. Changing zones preserves the same instant. */
class DemoClock private constructor(
    private val time: AtomicReference<Instant>, private val zoneId: ZoneId
) : Clock() {
    constructor() : this(AtomicReference(DemoData.clock.instant()), DemoData.zone)
    override fun instant(): Instant = time.get()
    override fun getZone(): ZoneId = zoneId
    override fun withZone(zone: ZoneId): Clock = DemoClock(time, zone)
    fun advance(duration: Duration) {
        require(!duration.isNegative)
        time.updateAndGet { it.plus(duration) }
    }
}

object DemoData {
    val zone: ZoneId = ZoneId.of("Asia/Seoul")
    val clock: Clock = Clock.fixed(Instant.parse("2026-11-26T23:00:00Z"), zone)
    val day: LocalDate = LocalDate.now(clock)
    val route = RouteInput(RoutePlace("37.57,127.00"), RoutePlace("37.58,127.01"), TravelMode.TRANSIT)
    val schedule = Schedule("s1", "모바일 강의", day, 570, 660, "강의동", 16,
        DeparturePlan(route, 20, TravelEstimate(1800, clock.instant())))
}

