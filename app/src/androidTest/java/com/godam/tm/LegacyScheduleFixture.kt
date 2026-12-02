package com.godam.tm

import android.database.sqlite.SQLiteDatabase

internal fun SQLiteDatabase.restoreLegacyTaskSchema() {
    execSQL("""CREATE TABLE legacy_tasks (
        id TEXT PRIMARY KEY NOT NULL, day INTEGER NOT NULL, name TEXT NOT NULL,
        schedule_id TEXT REFERENCES schedules(id) ON DELETE SET NULL,
        completed INTEGER NOT NULL DEFAULT 0 CHECK(completed IN (0, 1))
    )""")
    execSQL("INSERT INTO legacy_tasks SELECT id, day, name, schedule_id, completed FROM tasks")
    execSQL("DROP TABLE tasks")
    execSQL("ALTER TABLE legacy_tasks RENAME TO tasks")
    execSQL("CREATE INDEX tasks_day ON tasks(day)")
}

/** These fixtures start from the current schema before simulating older versions. */
internal fun SQLiteDatabase.restoreLegacyScheduleSchema() {
    execSQL("DROP TABLE schedule_occurrence_times")
    execSQL("""CREATE TABLE legacy_schedules (
        id TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL, date INTEGER NOT NULL,
        start_minute INTEGER NOT NULL, end_minute INTEGER NOT NULL, location TEXT NOT NULL DEFAULT '',
        repeat_mask INTEGER NOT NULL DEFAULT 0, departure TEXT, alert_enabled INTEGER NOT NULL DEFAULT 1
    )""")
    execSQL("""INSERT INTO legacy_schedules SELECT id, title, date, start_minute, end_minute,
        location, repeat_mask, departure, alert_enabled FROM schedules""")
    execSQL("DROP TABLE schedules")
    execSQL("ALTER TABLE legacy_schedules RENAME TO schedules")
    execSQL("CREATE INDEX schedules_date ON schedules(date, start_minute)")
}
