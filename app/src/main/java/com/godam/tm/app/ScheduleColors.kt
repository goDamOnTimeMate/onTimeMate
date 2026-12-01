package com.godam.tm.app

import androidx.compose.ui.graphics.Color
import com.godam.tm.domain.ScheduleColor

internal fun ScheduleColor.accent(lightInk: Boolean, automatic: Color): Color = when (this) {
    ScheduleColor.AUTO -> automatic
    ScheduleColor.GREEN -> if (lightInk) Color(0xFF9DE2BA) else Color(0xFF087F49)
    ScheduleColor.BLUE -> if (lightInk) Color(0xFFA9CCFF) else Color(0xFF245CBA)
    ScheduleColor.PURPLE -> if (lightInk) Color(0xFFD9B7FF) else Color(0xFF7843A7)
    ScheduleColor.PINK -> if (lightInk) Color(0xFFFFB2CD) else Color(0xFFAC396C)
    ScheduleColor.AMBER -> if (lightInk) Color(0xFFFFDA84) else Color(0xFF906309)
}
