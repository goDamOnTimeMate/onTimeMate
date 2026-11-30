package com.godam.tm.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.godam.tm.R
import com.godam.tm.domain.MascotKind

internal enum class MascotPose(val description: String) {
    IDLE("기본"), WAVE("인사"), CHECK("준비 확인"), HAPPY("준비 완료"),
}

internal fun mascotDrawable(kind: MascotKind, pose: MascotPose): Int = when (kind) {
    MascotKind.CIRCLE -> when (pose) {
        MascotPose.IDLE -> R.drawable.circle_idle
        MascotPose.WAVE -> R.drawable.circle_wave
        MascotPose.CHECK -> R.drawable.circle_drop_key
        MascotPose.HAPPY -> R.drawable.circle_happy
    }
    MascotKind.TRIANGLE -> when (pose) {
        MascotPose.IDLE -> R.drawable.triangle_idle
        MascotPose.WAVE -> R.drawable.triangle_wave
        MascotPose.CHECK -> R.drawable.triangle_checklist
        MascotPose.HAPPY -> R.drawable.triangle_happy
    }
    MascotKind.SQUARE -> when (pose) {
        MascotPose.IDLE -> R.drawable.square_idle
        MascotPose.WAVE -> R.drawable.square_wave
        MascotPose.CHECK -> R.drawable.square_books
        MascotPose.HAPPY -> R.drawable.square_happy
    }
}

@Composable
internal fun MascotImage(kind: MascotKind, pose: MascotPose, modifier: Modifier = Modifier, decorative: Boolean = false) {
    Image(painterResource(mascotDrawable(kind, pose)),
        if (decorative) null else "${kind.shape} · ${pose.description}",
        modifier = modifier, contentScale = ContentScale.Fit)
}

@Composable
internal fun MascotPicker(model: AppModel, firstSetup: Boolean, close: () -> Unit = {}) {
    val prefs by model.prefs.collectAsState()
    var selection by rememberSaveable { mutableStateOf(if (firstSetup) null else prefs.mascot) }
    val saving = model.mascotSaving
    BackHandler(enabled = saving || !firstSetup) { if (!saving) close() }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("나와 닮은 메이트를 골라 주세요", style = MaterialTheme.typography.headlineSmall)
            Text("평소 준비하는 모습과 가까운 친구를 선택해 주세요. 나중에 마이에서 바꿀 수 있어요.")
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MascotKind.entries.forEach { kind ->
                    val selected = selection == kind
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(selected, enabled = !saving, role = Role.RadioButton) {
                                    selection = kind
                                    model.clearMascotError()
                                }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val pastel = when (kind) {
                                MascotKind.CIRCLE -> Color(0xFFFFE8DE)
                                MascotKind.TRIANGLE -> Color(0xFFFFF0CC)
                                MascotKind.SQUARE -> Color(0xFFEAF0D8)
                            }
                            Surface(color = pastel, shape = MaterialTheme.shapes.small) {
                                MascotImage(kind, MascotPose.IDLE, Modifier.size(64.dp), decorative = true)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${kind.shape} · ${kind.title}", style = MaterialTheme.typography.titleMedium)
                                Text(kind.description, style = MaterialTheme.typography.bodyMedium)
                                if (selected) Text("✓ 선택됨", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            if (model.mascotSaveError) {
                Text("선택을 저장하지 못했어요. 다시 시도해 주세요.", color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = { selection?.let { model.saveMascot(it, firstSetup, close) } },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = selection != null && !saving,
            ) {
                Text(when {
                    saving -> "저장 중…"
                    firstSetup -> "이 메이트와 시작하기"
                    else -> "적용하기"
                })
            }
            if (!firstSetup) TextButton(close, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !saving) { Text("취소") }
        }
    }
}
