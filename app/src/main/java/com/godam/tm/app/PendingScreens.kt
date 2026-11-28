package com.godam.tm.app

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import java.time.LocalDate

// 아래 화면은 하나씩 구현하면서 이 파일에서 지운다.
@Composable internal fun HomeScreen(model: AppModel, nav: Navigator) = Text("홈")
@Composable internal fun CalendarScreen(model: AppModel, nav: Navigator, day: LocalDate, select: (LocalDate) -> Unit) = Text("캘린더")
@Composable internal fun TodoScreen(model: AppModel) = Text("할 일")
@Composable internal fun MyScreen(model: AppModel, nav: Navigator) = Text("마이")
@Composable internal fun DetailScreen(model: AppModel, nav: Navigator, id: String, day: LocalDate) = Text("상세")
@Composable internal fun EditScreen(model: AppModel, nav: Navigator, id: String, day: LocalDate) = Text("수정")
@Composable internal fun SettingsScreen(model: AppModel, nav: Navigator) = Text("설정")
@Composable internal fun SuggestionScreen(model: AppModel, nav: Navigator) = Text("건의")
@Composable internal fun PermissionScreen(model: AppModel, nav: Navigator) {
    androidx.compose.runtime.LaunchedEffect(Unit) { model.updatePrefs { it.copy(permissionsShown = true) }; nav.back() }
}
@Composable internal fun RegisterSheet(model: AppModel, day: LocalDate, close: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { close() }
}
