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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.godam.tm.BuildConfig
import com.godam.tm.domain.suggestionError

@Composable
internal fun SuggestionScreen(model: AppModel, onDirty: (Boolean) -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    val online = rememberNetworkConnected()
    LaunchedEffect(model) { if (!model.suggestionLoaded) model.loadSuggestion() }

    Column(Modifier.fillMaxSize().imePadding()) {
        PageBar("건의사항", back)
        if (!model.suggestionLoaded) {
            Column(Modifier.padding(20.dp)) {
                val failure = model.suggestionMessage
                if (failure == null || model.suggestionBusy) StateRows("건의 내용 불러오는 중")
                else InlineProblem(failure, "다시 불러오기", model::loadSuggestion)
            }
            return@Column
        }

        val saved = model.suggestionDraft
        var text by rememberSaveable(saved.content) { mutableStateOf(saved.content) }
        val changed = text != saved.content
        val error = suggestionError(text)
        val pending = saved.requestId != null
        val retry = pending && text.trim() == saved.content
        val canSend = model.hasSuggestionServer && online
        val enabled = !model.suggestionBusy
        SideEffect { onDirty(changed) }

        Column(Modifier.weight(1f).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val status = when {
                pending && !online -> "오프라인 · 제출 보류"
                !model.hasSuggestionServer -> "건의 접수 서버 주소 설정을 기다리고 있어요."
                pending -> "제출 보류 · 다시 제출할 수 있어요."
                else -> null
            }
            status?.let {
                Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            model.suggestionMessage?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth().weight(1f), enabled = enabled, isError = error != null,
                label = { Text("건의 내용") }, supportingText = { Text(error ?: "${text.length} / 2,000") },
            )
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ model.saveDraft(text) }, Modifier.weight(1f), enabled = enabled && changed && error == null) {
                    Text("임시 저장")
                }
                Button({ model.submitSuggestion(text, online) }, Modifier.weight(1f),
                    enabled = enabled && error == null && text.isNotBlank() && (canSend || !retry)) {
                    Text(when {
                        model.suggestionBusy -> "처리 중…"
                        !canSend -> "보류로 저장"
                        retry -> "다시 제출"
                        else -> "제출"
                    })
                }
            }
            if (!model.hasSuggestionServer) {
                TextButton({
                    model.saveDraft(text) {
                        val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                            .putExtra(Intent.EXTRA_SUBJECT, "[onTimeMate ${BuildConfig.VERSION_NAME}] 건의사항")
                            .putExtra(Intent.EXTRA_TEXT, text)
                        try { context.startActivity(mail) }
                        catch (_: ActivityNotFoundException) { model.message = "메일 앱이 없어요. 건의 내용을 저장해 두었어요." }
                    }
                }, enabled = enabled && error == null && text.isNotBlank()) { Text("메일로 보내기") }
            }
        }
    }
}
