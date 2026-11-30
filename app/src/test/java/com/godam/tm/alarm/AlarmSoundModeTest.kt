package com.godam.tm.alarm

import android.media.AudioManager
import com.godam.tm.domain.AlarmSoundMode
import org.junit.Assert.assertEquals
import org.junit.Test

class AlarmSoundModeTest {
    @Test fun followsNormalVibrateAndSilentModes() {
        assertEquals(AlarmOutput.SOUND, alarmOutput(AlarmSoundMode.FOLLOW_DEVICE, AudioManager.RINGER_MODE_NORMAL))
        assertEquals(AlarmOutput.VIBRATE, alarmOutput(AlarmSoundMode.FOLLOW_DEVICE, AudioManager.RINGER_MODE_VIBRATE))
        assertEquals(AlarmOutput.NONE, alarmOutput(AlarmSoundMode.FOLLOW_DEVICE, AudioManager.RINGER_MODE_SILENT))
    }

    @Test fun alarmSoundOptionUsesAlarmAudioInEveryRingerMode() {
        for (mode in listOf(AudioManager.RINGER_MODE_NORMAL, AudioManager.RINGER_MODE_VIBRATE, AudioManager.RINGER_MODE_SILENT))
            assertEquals(AlarmOutput.SOUND, alarmOutput(AlarmSoundMode.PLAY_ALARM, mode))
    }
}
