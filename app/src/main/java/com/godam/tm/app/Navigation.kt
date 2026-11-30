package com.godam.tm.app

import androidx.compose.runtime.saveable.Saver
import java.time.LocalDate

internal enum class Tab(val label: String) { HOME("홈"), CALENDAR("캘린더"), TODO("할 일"), MY("마이") }

/** 탭 위에 쌓이는 화면. 프로세스가 다시 시작돼도 복원되도록 문자열로 저장한다. */
internal sealed interface Page {
    data class Detail(val id: String, val day: LocalDate, val fromNotification: Boolean = false) : Page
    data class Edit(val id: String, val day: LocalDate) : Page
    data object Settings : Page
    data object Mascot : Page
    data object Suggestion : Page
    data object Permissions : Page

    fun encode(): String = when (this) {
        is Detail -> if (fromNotification) "notification|$id|$day" else "detail|$id|$day"
        is Edit -> "edit|$id|$day"
        Settings -> "settings"
        Mascot -> "mascot"
        Suggestion -> "suggestion"
        Permissions -> "permissions"
    }

    companion object {
        fun decode(text: String): Page? {
            val parts = text.split('|')
            return when (parts[0]) {
                "detail" -> Detail(parts[1], LocalDate.parse(parts[2]))
                "notification" -> Detail(parts[1], LocalDate.parse(parts[2]), fromNotification = true)
                "edit" -> Edit(parts[1], LocalDate.parse(parts[2]))
                "settings" -> Settings
                "mascot" -> Mascot
                "suggestion" -> Suggestion
                "permissions" -> Permissions
                else -> null
            }
        }
    }
}

internal val PageStackSaver = Saver<List<Page>, String>(
    save = { pages -> pages.joinToString("\n") { it.encode() } },
    restore = { text -> text.lines().filter { it.isNotBlank() }.mapNotNull { runCatching { Page.decode(it) }.getOrNull() } },
)
