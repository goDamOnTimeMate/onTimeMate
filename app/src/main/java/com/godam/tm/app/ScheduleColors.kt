package com.godam.tm.app

import androidx.compose.ui.graphics.Color
import com.godam.tm.domain.ScheduleColor

internal fun ScheduleColor.accent(lightInk: Boolean, automatic: Color): Color = when (this) {
    ScheduleColor.Preset.AUTO -> automatic
    ScheduleColor.Preset.GREEN -> if (lightInk) Color(0xFF9DE2BA) else Color(0xFF087F49)
    ScheduleColor.Preset.BLUE -> if (lightInk) Color(0xFFA9CCFF) else Color(0xFF245CBA)
    ScheduleColor.Preset.PURPLE -> if (lightInk) Color(0xFFD9B7FF) else Color(0xFF7843A7)
    ScheduleColor.Preset.PINK -> if (lightInk) Color(0xFFFFB2CD) else Color(0xFFAC396C)
    ScheduleColor.Preset.AMBER -> if (lightInk) Color(0xFFFFDA84) else Color(0xFF906309)
    is ScheduleColor.Custom -> Color(0xFF000000.toInt() or rgb)
}
