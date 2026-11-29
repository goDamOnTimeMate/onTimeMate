package com.godam.tm

import java.time.Clock
import java.time.ZoneId

/** 앱이 살아 있는 동안 OS의 표시 시간대가 바뀔 수 있다. */
internal class DeviceZoneClock(
    private val source: Clock = Clock.systemUTC(),
    private val deviceZone: () -> ZoneId = ZoneId::systemDefault,
) : Clock() {
    override fun getZone(): ZoneId = deviceZone()
    override fun instant() = source.instant()
    override fun withZone(zone: ZoneId): Clock = source.withZone(zone)
}
