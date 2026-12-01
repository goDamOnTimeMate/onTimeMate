package com.godam.tm.app

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal const val CALENDAR_GUIDE_ID = "calendar-tour-v2"
internal const val REGISTER_GUIDE_ID = "register-tour-v2"
internal const val HOME_ADD_GUIDE_ID = "home-add-tour"
internal const val TODO_GUIDE_ID = "todo-tour"
internal const val TODO_CHECK_GUIDE_ID = "todo-check-tour"

internal enum class GuideReplay(val label: String) {
    HOME("홈"), CALENDAR("캘린더"), REGISTER("일정 등록"), TODO("할 일"),
}

internal enum class GuideStep(val title: String, val detail: String, val action: String? = null) {
    HOME_ADD("새 일정을 등록해볼까요?", "홈에서도 수업이나 약속을 바로 추가할 수 있어요.", "일정 추가 버튼을 눌러보세요."),
    TODO_DATE("날짜별로 할 일을 확인해요", "날짜를 선택하면 그날의 할 일을 볼 수 있어요.", "날짜 선택을 눌러보세요."),
    TODO_ADD("해야 할 일을 적어보세요", "과제나 챙겨야 할 일을 간단하게 기록할 수 있어요.", "할 일 추가를 눌러보세요."),
    TODO_INPUT("무엇을 해야 하나요?", "할 일을 입력한 뒤 추가해주세요."),
    TODO_CHECK("끝낸 일은 체크해요", "완료한 항목을 체크하면 남은 일을 쉽게 확인할 수 있어요.", "체크박스를 눌러보세요."),
    SETTINGS("나에게 편한 캘린더로", "앱 테마, 한 주의 시작 요일, 글자 크기를 바꿀 수 있어요.", "설정 버튼을 눌러보세요."),
    THEME("앱 테마", "보기 편한 앱 테마를 선택할 수 있어요."),
    WEEK_START("캘린더 주 시작", "한 주를 어떤 요일부터 표시할지 정할 수 있어요."),
    FONT("글자 크기", "읽기 편한 크기로 글자를 조절할 수 있어요."),
    SETTINGS_BACK("캘린더로 돌아가요", "설정값은 그대로 둬도 괜찮아요.", "뒤로 버튼을 눌러보세요."),
    RETURN_TODAY("오늘로 바로 돌아오기", "다른 달을 보고 있어도 오늘이 있는 달과 날짜로 돌아올 수 있어요.", "오늘로 버튼을 눌러보세요."),
    MONTH("원하는 달로 한 번에", "연도와 월을 누르면 원하는 날짜로 빠르게 이동할 수 있어요.", "위의 연도와 월을 눌러보세요."),
    MONTH_PICKER("", ""),
    WEEKDAY("매주 반복되는 일정은 여기서", "요일을 누르면 해당 요일의 반복 일정을 바로 등록할 수 있어요. 매주 월요일 수업도 간편하게!", "반복할 요일을 하나 눌러보세요."),
    WEEKLY_FORM("선택한 요일이 반복 일정에 반영됐어요", "선택된 요일을 확인해 보세요. 등록하기를 누르기 전에는 저장되지 않아요."),
    WEEKLY_BACK("캘린더에서 계속 둘러봐요", "일정을 저장하지 않아도 안내를 계속할 수 있어요.", "등록 화면의 뒤로 버튼을 눌러보세요."),
    TODAY("날짜를 눌러 일정을 확인해요", "오늘 날짜를 눌러 오늘의 일정을 확인해보세요.", "달력 안의 오늘 날짜를 눌러보세요."),
    DAY_LIST("이 날짜의 일정이에요", "달력에서 선택한 날짜의 일정이 여기에 표시돼요."),
    ADD("새 일정을 추가해볼까요?", "선택한 날짜에 새로운 일정을 등록할 수 있어요.", "일정 등록 버튼을 눌러보세요."),
    NAME("어떤 일정인가요?", "수업이나 약속처럼 기억하기 쉬운 이름을 입력해요."),
    DATE_TIME("날짜와 시간을 확인해주세요", "일정 날짜와 도착해야 할 시각을 설정해요."),
    REPEAT("매주 같은 일정이 있나요?", "반복할 요일을 선택하면 매번 등록하지 않아도 돼요."),
    PREPARATION("준비와 이동 시간을 알려주세요", "준비 시간과 이동 시간을 입력하면 준비 시작 시각을 계산해요. 출발 알림 여부는 아래에서 설정할 수 있어요."),
    SAVE("준비되면 저장해주세요", "저장하면 캘린더에서 일정을 확인할 수 있어요.");

    val calendarProgress: String
        get() = when (this) {
            SETTINGS, THEME, WEEK_START, FONT, SETTINGS_BACK -> "캘린더 사용법  1 / 6"
            RETURN_TODAY -> "캘린더 사용법  2 / 6"
            MONTH, MONTH_PICKER -> "캘린더 사용법  3 / 6"
            WEEKDAY, WEEKLY_FORM, WEEKLY_BACK -> "캘린더 사용법  4 / 6"
            TODAY, DAY_LIST -> "캘린더 사용법  5 / 6"
            else -> "캘린더 사용법  6 / 6"
        }
}

internal class GuideAnchors {
    internal data class Anchor(val step: GuideStep, val bounds: Rect, val action: (() -> Unit)?, val label: String?)
    val entries = mutableStateMapOf<Any, Anchor>()
}

internal val LocalGuideAnchors = compositionLocalOf<GuideAnchors?> { null }
internal val LocalGuideStep = compositionLocalOf<GuideStep?> { null }

internal fun Modifier.guideAnchor(step: GuideStep, label: String? = null, action: (() -> Unit)? = null): Modifier = composed {
    val anchors = LocalGuideAnchors.current
    val active = LocalGuideStep.current == step
    if (anchors == null || !active) return@composed this
    val key = remember { Any() }
    val request = remember { BringIntoViewRequester() }
    val latestAction by rememberUpdatedState(action)
    val tap = remember { { latestAction?.invoke(); Unit } }
    DisposableEffect(anchors, step) { onDispose { anchors.entries.remove(key) } }
    LaunchedEffect(step) {
        withFrameNanos { }
        request.bringIntoView()
    }
    bringIntoViewRequester(request).onGloballyPositioned {
        anchors.entries[key] = GuideAnchors.Anchor(step, it.boundsInRoot(), if (action != null) tap else null, label)
    }
}

@Composable
internal fun SpotlightGuide(
    step: GuideStep,
    anchors: GuideAnchors,
    progress: String,
    skip: () -> Unit,
    next: () -> Unit,
    detail: String = step.detail,
) {
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val current = anchors.entries.values.filter { it.step == step && it.bounds.width > 0 && it.bounds.height > 0 }
    val union = current.map { it.bounds }.reduceOrNull { a, b ->
        Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))
    }
    val target = union?.translate(-origin)
    val actions = current.filter { it.action != null }
    var activated by remember(step) { mutableStateOf(false) }
    fun activate(action: (() -> Unit)?) {
        if (activated || action == null) return
        if (step != GuideStep.TODO_DATE) activated = true
        action()
    }
    val onTarget by rememberUpdatedState<(Offset) -> Unit> { point ->
        activate(actions.firstOrNull { it.bounds.contains(point + origin) }?.action)
    }
    val outline = MaterialTheme.colorScheme.primary
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }
        .semantics { paneTitle = "앱 사용법" }) {
        val height = maxHeight
        val width = maxWidth
        Canvas(Modifier.matchParentSize().pointerInput(step) {
            detectTapGestures(onTap = { onTarget(it) })
        }) {
            val inset = if (step == GuideStep.WEEKDAY) 0f else 6.dp.toPx()
            val hole = target?.let {
                val r = Rect(it.left - inset, it.top - inset, it.right + inset, it.bottom + inset)
                RoundRect(r, CornerRadius(if (step == GuideStep.SETTINGS || step == GuideStep.SETTINGS_BACK ||
                    step == GuideStep.WEEKLY_BACK) r.height / 2 else 14.dp.toPx()))
            }
            drawPath(Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                hole?.let { addRoundRect(it) }
            }, Color.Black.copy(alpha = .40f))
            if (hole != null) drawPath(Path().apply { addRoundRect(hole) }, outline, style = Stroke(1.5.dp.toPx()))
        }
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (target != null) {
                val top = with(density) { target.top.toDp() }
                val bottom = with(density) { target.bottom.toDp() }
                val above = top > height - bottom
                val offset = if (above) (height - top).coerceIn(0.dp, height * .55f)
                    else bottom.coerceIn(0.dp, height * .55f)
                val room = (height - offset - 90.dp).coerceAtLeast(84.dp)
                Crossfade(step, Modifier.align(if (above) Alignment.BottomCenter else Alignment.TopCenter)
                    .padding(top = if (above) 0.dp else offset, bottom = if (above) offset else 0.dp)
                    .widthIn(max = minOf(width - 32.dp, 340.dp)).heightIn(max = room),
                    animationSpec = tween(240), label = "guide copy") { shown ->
                    if (shown == step) {
                        Surface(
                            modifier = Modifier.pointerInput(Unit) { detectTapGestures {} },
                            color = Color(0xF5212824), contentColor = Color.White,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(progress, style = MaterialTheme.typography.labelMedium, color = Color(0xFFA6D8B9))
                                Text(step.title, Modifier.semantics { heading() },
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(detail, style = MaterialTheme.typography.bodyMedium)
                                if (step.action != null) {
                                    val first = actions.firstOrNull()?.action
                                    Text(step.action, Modifier.padding(top = 8.dp).semantics {
                                        if (step == GuideStep.WEEKDAY) {
                                            customActions = actions.sortedBy { it.bounds.left }.mapNotNull { entry ->
                                                val label = entry.label ?: return@mapNotNull null
                                                CustomAccessibilityAction(label) { activate(entry.action); true }
                                            }
                                        } else if (first != null) {
                                            onClick { activate(first); true }
                                        }
                                    }, style = MaterialTheme.typography.labelLarge, color = Color(0xFFA6D8B9))
                                } else {
                                    TextButton({ activate(next) }, Modifier.align(Alignment.End).heightIn(min = 48.dp),
                                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFA6D8B9))) {
                                        Text(if (step == GuideStep.SAVE || step == GuideStep.TODO_INPUT) "안내 끝내기" else "다음")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Surface(
                modifier = Modifier.align(if (target != null && with(density) {
                    target.top.toDp() < 96.dp && target.center.x.toDp() > width / 2
                })
                    Alignment.TopStart else Alignment.TopEnd),
                shape = MaterialTheme.shapes.small,
                color = Color(0xE6212824), contentColor = Color.White,
            ) {
                TextButton(skip, Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) { Text("건너뛰기") }
            }
        }
    }
}
