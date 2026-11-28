package com.godam.tm

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.data.ScheduleDatabase
import org.junit.Assert.*
import org.junit.Test

class SkeletonIsolationTest {
    @Test fun debugPackageNeedsNoNetworkOrLocationPermissions() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("com.godam.tm.dev",app.packageName)
        val permissions = app.packageManager.getPackageInfo(app.packageName,PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty().toSet()
        for (name in listOf("INTERNET","ACCESS_FINE_LOCATION","ACCESS_COARSE_LOCATION","RECEIVE_BOOT_COMPLETED"))
            assertFalse(name, "android.permission.$name" in permissions)
        assertTrue("android.permission.POST_NOTIFICATIONS" in permissions)
        assertTrue("android.permission.SCHEDULE_EXACT_ALARM" in permissions)
    }
    @Test fun freshSchemaHasAllEightApplicationTables() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "skeleton-schema-test.db"
        try {
            ScheduleDatabase(app,dbName).use { helper ->
                val db = helper.readableDatabase
                assertEquals(5,db.version)
                val names = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'",null).use {
                    buildSet { while(it.moveToNext()) add(it.getString(0)) }
                } - "android_metadata" - "sqlite_sequence"
                assertEquals(setOf("schedules","route_estimates","departure_favorites","departure_alarms",
                    "preparation_items","preparation_checks","tasks","suggestion_draft"),names)
            }
        } finally { app.deleteDatabase(dbName) }
    }
}

