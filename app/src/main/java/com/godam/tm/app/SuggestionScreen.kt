package com.godam.tm.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.godam.tm.BuildConfig
import com.godam.tm.domain.suggestionError

/**
 * 건의사항. 받는 서버가 아직 없어서 기기에 임시 저장하고, 보내기는 메일 앱으로 넘긴다.
 * 받는 주소는 사용자가 메일 앱에서 직접 고른다.
 */
@Composable
internal fun SuggestionScreen(model: AppModel, onDirty: (Boolean) -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    var text by rememberSaveable(model.draft) { mutableStateOf(model.draft) }
    val error = suggestionError(text)
    SideEffect { onDirty(text != model.draft) }

    Column(Modifier.fillMaxSize().imePadding()) {
        PageBar("건의사항", back)
        Column(Modifier.weight(1f).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("쓰면서 불편했던 점이나 있었으면 하는 기능을 적어 주세요. 팀이 다음 버전에 참고할게요.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().weight(1f), isError = error != null,
                placeholder = { Text("예) 반복 일정에서 하루만 쉬는 날을 지정하고 싶어요.") },
                supportingText = { Text(error ?: "${text.length} / 2,000") })
        }
        Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ model.saveDraft(text) { model.message = "임시 저장했어요." } }, Modifier.weight(1f),
                enabled = error == null && text != model.draft && !model.busy) { Text("임시 저장") }
            Button({
                model.saveDraft(text)
                val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                    .putExtra(Intent.EXTRA_SUBJECT, "[onTimeMate ${BuildConfig.VERSION_NAME}] 건의사항")
                    .putExtra(Intent.EXTRA_TEXT, text)
                try { context.startActivity(mail) }
                catch (_: ActivityNotFoundException) { model.message = "메일 앱이 없어서 보낼 수 없어요. 내용은 저장해 두었어요." }
            }, Modifier.weight(1f), enabled = error == null && text.isNotBlank()) { Text("메일로 보내기") }
        }
    }
}
