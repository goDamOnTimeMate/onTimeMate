package com.godam.tm.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.util.UUID

/** + 버튼이나 캘린더의 "추가"로 여는 등록 시트. 캘린더를 보면서 바로 등록한다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RegisterSheet(
    model: AppModel,
    day: LocalDate,
    weekly: Boolean,
    weeklyPreview: Boolean = false,
    replayGuide: Boolean = false,
    skipCalendarGuide: () -> Unit = {},
    onDirty: (Boolean) -> Unit,
    close: () -> Unit,
) {
    val prefs by model.prefs.collectAsState()
    val initial = remember(day, weekly) {
        ScheduleForm.blank(day, prefs).let {
            if (weekly) it.copy(weekly = true, days = 1 shl (day.dayOfWeek.value - 1)) else it
        }
    }
    val id = rememberSaveable(day, weekly) { UUID.randomUUID().toString() }
    var form by rememberSaveable(day, weekly, stateSaver = scheduleFormSaver()) { mutableStateOf(initial) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var guideDismissed by rememberSaveable { mutableStateOf(false) }
    val previewSession = rememberSaveable { weeklyPreview }
    val registerSteps = listOf(GuideStep.NAME, GuideStep.DATE_TIME, GuideStep.REPEAT, GuideStep.PREPARATION, GuideStep.SAVE)
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    var weeklyBack by rememberSaveable { mutableStateOf(false) }
    val guideStep = when {
        weeklyPreview -> if (weeklyBack) GuideStep.WEEKLY_BACK else GuideStep.WEEKLY_FORM
        !previewSession && !guideDismissed && (replayGuide || REGISTER_GUIDE_ID !in prefs.seenFeatureGuides) ->
            registerSteps[stepIndex]
        else -> null
    }
    val guideAnchors = remember { GuideAnchors() }
    fun acknowledgeGuide(skipped: Boolean = false) {
        guideDismissed = true
        model.markFeatureGuideSeen(REGISTER_GUIDE_ID, skipped)
    }
    val dirty by rememberUpdatedState(form != initial)
    SideEffect { onDirty(dirty) }
    val saveError = model.scheduleSaveError(id)
    fun discard() { model.clearScheduleSaveError(id); close() }
    // 첫 안내와 요일별 반복 등록은 펼치고, 일반 등록은 캘린더가 보이도록 절반만 연다.
    val openExpanded = rememberSaveable(day, weekly) { guideStep != null }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = openExpanded || weekly || LocalDensity.current.fontScale >= 1.5f, confirmValueChange = { target ->
        if (target != SheetValue.Hidden) true
        else if (model.busy) false
        else if (dirty) { confirmDiscard = true; false }
        else true
    })

    val scroll = rememberScrollState()
    LaunchedEffect(saveError) {
        if (saveError != null) {
            sheet.expand()
            scroll.scrollTo(0)
        }
    }
    ModalBottomSheet(onDismissRequest = {
        if (!model.busy) {
            if (dirty) confirmDiscard = true else discard()
        }
    }, sheetState = sheet) {
        CompositionLocalProvider(LocalGuideAnchors provides guideAnchors, LocalGuideStep provides guideStep) {
            Box {
                Column(Modifier.fillMaxWidth().then(if (guideStep != null) Modifier.semantics { hideFromAccessibility() } else Modifier)
                    .verticalScroll(scroll, enabled = guideStep == null).imePadding().navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val back = { if (dirty) confirmDiscard = true else discard() }
                        IconButton(back, Modifier.guideAnchor(GuideStep.WEEKLY_BACK, action = back), enabled = !model.busy) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "일정 등록 닫기")
                        }
                        Text(if (weekly) "반복 일정 등록" else "일정 등록",
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    saveError?.let {
                        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.errorContainer) {
                            Text(it, Modifier.fillMaxWidth().padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                    ScheduleFormFields(form, model.places, model, enabled = !model.busy, edit = {
                        form = it
                        model.clearScheduleSaveError(id)
                    }, showItems = true)
                    Button({ model.saveSchedule(form.toSchedule(id), isNew = true, items = form.items) {
                        close()
                    } },
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).guideAnchor(GuideStep.SAVE),
                        enabled = !model.busy && form.error() == null) {
                        Text(if (model.busy) "저장하는 중…" else if (saveError != null) "다시 저장" else "등록하기")
                    }
                }
                if (guideStep != null) Box(Modifier.matchParentSize()) {
                    SpotlightGuide(
                        guideStep, guideAnchors,
                        progress = if (weeklyPreview) guideStep.calendarProgress else "일정 등록 사용법  ${stepIndex + 1} / ${registerSteps.size}",
                        skip = { if (weeklyPreview) skipCalendarGuide() else acknowledgeGuide(skipped = true) },
                        next = {
                            if (weeklyPreview) weeklyBack = true
                            else if (guideStep == GuideStep.SAVE) acknowledgeGuide()
                            else if (registerSteps[stepIndex] == guideStep) stepIndex++
                        },
                        detail = if (guideStep == GuideStep.REPEAT && weekly)
                            "캘린더에서 선택한 요일이 미리 반영돼 있어요."
                        else guideStep.detail,
                    )
                }
            }
        }
    }
    if (confirmDiscard) {
        AlertDialog(onDismissRequest = { confirmDiscard = false }, title = { Text("작성 중인 일정을 버릴까요?") },
            confirmButton = { TextButton({ confirmDiscard = false; discard() }) { Text("버리기") } },
            dismissButton = { TextButton({ confirmDiscard = false }) { Text("계속 쓰기") } })
    }
}
