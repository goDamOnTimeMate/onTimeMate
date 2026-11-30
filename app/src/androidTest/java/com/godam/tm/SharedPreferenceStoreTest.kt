package com.godam.tm

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.godam.tm.data.SharedPreferenceStore
import com.godam.tm.domain.TravelMode
import com.godam.tm.domain.AlarmSoundMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SharedPreferenceStoreTest {
    @Test fun departureDefaultsSurviveStoreRecreation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "test-settings-${UUID.randomUUID()}"
        try {
            val store = SharedPreferenceStore(context, name)
            val initial = store.load()
            store.save(initial.copy(departure = initial.departure.copy(
                preparationMinutes = 35,
                mode = TravelMode.WALK,
            ), alarmSoundMode = AlarmSoundMode.PLAY_ALARM))

            val restored = SharedPreferenceStore(context, name).load()
            assertEquals(35, restored.departure.preparationMinutes)
            assertEquals(TravelMode.WALK, restored.departure.mode)
            assertEquals(AlarmSoundMode.PLAY_ALARM, restored.alarmSoundMode)
        } finally {
            context.deleteSharedPreferences(name)
        }
    }
}
