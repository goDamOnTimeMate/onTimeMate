package com.godam.tm

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class DeviceZoneClockTest {
    @Test fun readsTheCurrentDeviceZoneWithoutChangingTheInstant() {
        val instant = Instant.parse("2026-11-29T08:00:00Z")
        var deviceZone: ZoneId = ZoneId.of("Asia/Seoul")
        val clock = DeviceZoneClock(Clock.fixed(instant, ZoneOffset.UTC)) { deviceZone }
        assertEquals(deviceZone, clock.zone)
        deviceZone = ZoneId.of("America/Los_Angeles")
        assertEquals(deviceZone, clock.zone)
        assertEquals(instant, clock.instant())
        assertEquals(ZoneOffset.UTC, clock.withZone(ZoneOffset.UTC).zone)
    }
}
