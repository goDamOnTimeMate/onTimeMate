package com.godam.tm

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.data.ScheduleDatabase
import org.junit.Assert.*
import org.junit.Test

class SkeletonIsolationTest {
    @Test fun debugPackageAsksOnlyForAlarmPermissions() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("com.godam.tm.dev",app.packageName)
        val permissions = app.packageManager.getPackageInfo(app.packageName,PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty().toSet()
        // 네트워크와 위치는 여전히 쓰지 않는다. 출발 알림에 필요한 권한만 요청한다.
        for (name in listOf("INTERNET","ACCESS_FINE_LOCATION","ACCESS_COARSE_LOCATION"))
            assertFalse(name, "android.permission.$name" in permissions)
        for (name in listOf("POST_NOTIFICATIONS","RECEIVE_BOOT_COMPLETED","USE_FULL_SCREEN_INTENT"))
            assertTrue(name, "android.permission.$name" in permissions)
    }
    @Test fun freshSchemaHasAllNineApplicationTables() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "skeleton-schema-test.db"
        try {
            ScheduleDatabase(app,dbName).use { helper ->
                val db = helper.readableDatabase
                assertEquals(6,db.version)
                val names = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'",null).use {
                    buildSet { while(it.moveToNext()) add(it.getString(0)) }
                } - "android_metadata" - "sqlite_sequence"
                assertEquals(setOf("schedules","route_estimates","departure_favorites","departure_alarms",
                    "preparation_items","preparation_checks","tasks","suggestion_draft","schedule_exclusions"),names)
            }
        } finally { app.deleteDatabase(dbName) }
    }
}

