package com.godam.tm.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.godam.tm.domain.MascotKind
import com.godam.tm.ui.BrandGreen
import androidx.compose.runtime.saveable.rememberSaveable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val mates = MascotKind.entries

private val MascotKind.pastel: Color
    get() = when (this) {
        MascotKind.CIRCLE -> Color(0xFFFFC7B2)
        MascotKind.TRIANGLE -> Color(0xFFFFD980)
        MascotKind.SQUARE -> Color(0xFFD7E5A4)
    }

internal fun mateIndex(value: Float): Int = ((value.roundToInt() % mates.size) + mates.size) % mates.size

@Composable
internal fun MateSelectionScreen(
    initialMate: MascotKind?,
    saving: Boolean,
    saveError: Boolean,
    onCancel: (() -> Unit)?,
    onConfirm: (MascotKind) -> Unit,
) {
    val initial = initialMate?.ordinal ?: 0
    var restoredSelection by rememberSaveable(initial) { mutableIntStateOf(initial) }
    val position = remember(initial) { Animatable(restoredSelection.toFloat()) }
    var settlingTarget by remember { mutableIntStateOf(restoredSelection) }
    SideEffect { restoredSelection = mateIndex(position.value) }
    val scope = rememberCoroutineScope()
    val selected = mateIndex(position.value)
    val current = mates[selected]
    val density = LocalDensity.current

    fun settle(target: Int) {
        settlingTarget = target
        scope.launch {
            position.animateTo(target.toFloat(), tween(280, easing = FastOutSlowInEasing))
        }
    }

    fun move(step: Int) {
        if (!saving && step != 0) settle(settlingTarget + step)
    }

    val colors = MaterialTheme.colorScheme
    Surface(color = colors.background, contentColor = colors.onBackground, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("나와 닮은 성격을\n골라보세요!", fontSize = 34.sp,
                lineHeight = 42.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("나의 하루를 함께할 메이트", color = colors.onSurfaceVariant, fontSize = 17.sp)
            Spacer(Modifier.height(14.dp))

            BoxWithConstraints(
                Modifier.fillMaxWidth().height(250.dp)
                    .semantics {
                        contentDescription = "현재 선택: ${current.shape}, ${current.title}"
                        customActions = listOf(
                            CustomAccessibilityAction("이전 메이트") { move(-1); true },
                            CustomAccessibilityAction("다음 메이트") { move(1); true },
                        )
                    }
                    .pointerInput(saving) {
                        if (saving) return@pointerInput
                        var dragPosition = 0f
                        var dragDistance = 0f
                        var start = 0f
                        val velocityTracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = {
                                start = settlingTarget.toFloat()
                                dragPosition = position.value
                                dragDistance = 0f
                                scope.launch { position.stop() }
                                velocityTracker.resetTracking()
                            },
                            onDragCancel = { settle(start.roundToInt()) },
                            onDragEnd = {
                                val velocity = velocityTracker.calculateVelocity().x
                                val advances = abs(dragDistance) > .22f ||
                                    abs(velocity) > 800.dp.toPx()
                                val direction = if (abs(dragDistance) > .05f) {
                                    if (dragDistance > 0) 1 else -1
                                } else if (velocity < 0) 1 else -1
                                settle(start.roundToInt() + if (advances) direction else 0)
                            },
                        ) { change, drag ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val step = -drag / with(density) { 150.dp.toPx() }
                            dragDistance += step
                            dragPosition = (dragPosition + step)
                                .coerceIn(start - 1f, start + 1f)
                            val next = dragPosition
                            scope.launch { position.snapTo(next) }
                        }
                    },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawOval(colors.primary.copy(alpha = .16f), style = Stroke(3.dp.toPx()),
                        topLeft = Offset(size.width * .12f, size.height * .38f), size = Size(size.width * .76f, size.height * .48f))
                }
                val items = mates.mapIndexed { index, mate ->
                    var delta = index - position.value
                    while (delta > 1.5f) delta -= 3f
                    while (delta < -1.5f) delta += 3f
                    Triple(index, mate, delta)
                }.sortedBy { cos(it.third * (2f * PI.toFloat() / 3f)) }
                items.forEach { (index, mate, delta) ->
                    val angle = delta * (2f * PI.toFloat() / 3f)
                    val depth = (cos(angle) + 1f) / 2f
                    val scale = .62f + .38f * depth
                    val x = sin(angle) * maxWidth.value * .30f
                    val y = (1f - depth) * -42f + 18f
                    MascotImage(mate, MascotPose.IDLE, Modifier.align(Alignment.Center).offset(x.dp, y.dp).size(150.dp)
                        .graphicsLayer { scaleX = scale; scaleY = scale; alpha = .72f + .28f * depth }
                        .clickable(role = Role.Button) { if (index != selected && !saving) settle((position.value + delta).roundToInt()) }
                        .semantics { contentDescription = "${mate.shape}, ${mate.title}${if (index == selected) ", 선택됨" else ", 선택하기"}" }, decorative = true)
                }
                IconButton({ move(-1) }, Modifier.align(Alignment.CenterStart).size(48.dp)
                    .semantics { contentDescription = "이전 메이트" }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, tint = colors.primary, modifier = Modifier.size(36.dp))
                }
                IconButton({ move(1) }, Modifier.align(Alignment.CenterEnd).size(48.dp)
                    .semantics { contentDescription = "다음 메이트" }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.primary, modifier = Modifier.size(36.dp))
                }
            }

            Text("옆으로 넘겨 친구들을 만나보세요", color = colors.onSurfaceVariant, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            AnimatedContent(targetState = current, transitionSpec = {
                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Up, tween(180)) togetherWith
                    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Up, tween(180))
            }, label = "mate description") { mate ->
                Column(Modifier.fillMaxWidth().heightIn(min = 110.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(color = mate.pastel.copy(alpha = .38f), shape = RoundedCornerShape(30.dp)) {
                        Text("${mate.shape} · ${mate.title}", Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                            color = colors.onBackground, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(mate.description, color = colors.onSurfaceVariant, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
                }
            }
            Row(Modifier.height(28.dp), verticalAlignment = Alignment.CenterVertically) {
                mates.indices.forEach { index ->
                    Box(Modifier.padding(5.dp).size(if (index == selected) 10.dp else 8.dp)
                        .background(if (index == selected) colors.primary else colors.outlineVariant, CircleShape))
                }
            }
            Spacer(Modifier.height(8.dp))
            if (saveError) Text("선택을 저장하지 못했어요. 다시 시도해 주세요.", color = MaterialTheme.colorScheme.error)
            Button(onClick = { onConfirm(current) }, enabled = !saving, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = Color.White)) {
                Text(if (saving) "저장 중…" else if (onCancel == null) "이 메이트와 시작하기" else "적용하기", fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            if (onCancel != null) TextButton(onCancel, enabled = !saving) { Text("취소") }
            Text("나중에 마이에서 바꿀 수 있어요.", Modifier.padding(vertical = 12.dp), color = colors.onSurfaceVariant, fontSize = 14.sp)
        }
    }
}
