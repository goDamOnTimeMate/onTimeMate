package com.godam.tm.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.godam.tm.domain.PlaceMatch
import com.godam.tm.domain.PlaceSearch
import com.godam.tm.domain.RoutePlace
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 장소 검색 화면. 등록 시트 위에서도 열 수 있게 전체 화면 대화상자로 띄운다. */
@Composable
internal fun PlaceSearchDialog(title: String, initial: String, search: PlaceSearch, dismiss: () -> Unit, pick: (RoutePlace) -> Unit) {
    var query by rememberSaveable { mutableStateOf(initial) }
    var results by remember { mutableStateOf<List<PlaceMatch>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }

    fun run() {
        if (query.isBlank() || loading) return
        loading = true
        failed = false
        scope.launch {
            try { results = search.places(query) }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { failed = true; results = emptyList() }
            finally { loading = false }
        }
    }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        // 대화상자 창이 붙기 전에 요청하면 포커스가 들어가지 않아 키 입력이 뒤 화면으로 간다.
        delay(150)
        focus.requestFocus()
        keyboard?.show()
    }

    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                PageBar(title, dismiss)
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
                    placeholder = { Text("건물, 역, 주소로 검색") }, singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    trailingIcon = { TextButton(::run, enabled = query.isNotBlank() && !loading) { Text("검색") } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { run() }))
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (query.isNotBlank()) item {
                        PlaceRow(Icons.Filled.Create, "'${query.trim()}' 그대로 쓰기", "좌표 없이 이름만 저장해요") {
                            pick(RoutePlace(query.trim()))
                        }
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    }
                    when {
                        failed -> item { EmptyNote("이 기기에서는 장소 검색을 쓸 수 없어요. 이름만 입력해도 괜찮아요.") }
                        results?.isEmpty() == true -> item { EmptyNote("검색 결과가 없어요. 다른 이름으로 찾아보세요.") }
                    }
                    items(results.orEmpty()) { match ->
                        PlaceRow(Icons.Filled.Place, match.name, match.address) {
                            pick(RoutePlace(match.name, match.point))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceRow(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String, detail: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(name, fontWeight = FontWeight.Medium)
            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
