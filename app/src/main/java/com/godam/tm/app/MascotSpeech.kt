package com.godam.tm.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.godam.tm.domain.MascotKind

@Composable
internal fun MascotSpeech(
    kind: MascotKind,
    pose: MascotPose,
    message: String,
    imageSize: Dp,
    modifier: Modifier = Modifier,
    featured: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val bubbleColor = if (dark) Color(0xFF343736) else Color(0xFFF0F1F0)
    val textColor = if (dark) Color(0xFFDCE0DD) else Color(0xFF424A45)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val mascotSize = minOf(imageSize, maxWidth * .38f)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MascotImage(kind, pose, Modifier.size(mascotSize), decorative = true)
            Canvas(Modifier.size(8.dp, 14.dp)) {
                val tail = Path().apply {
                    moveTo(size.width, 0f)
                    lineTo(0f, size.height / 2f)
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(tail, bubbleColor)
            }
            Surface(
                modifier = Modifier.weight(1f),
                color = bubbleColor,
                contentColor = textColor,
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(message, Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    style = textStyle,
                    fontWeight = if (featured) FontWeight.Medium else null)
            }
        }
    }
}

internal fun MascotKind.preparationMessage(remaining: Int): String = when (this) {
    MascotKind.CIRCLE -> if (remaining == 0) "다 챙겼어요. 이제 한숨 돌려도 돼요!"
        else "아직 안 챙긴 게 ${remaining}개 있어요. 지금 하나만 같이 확인해 볼까요?"
    MascotKind.TRIANGLE -> if (remaining == 0) "목록에 있는 준비물을 모두 확인했어요!"
        else "준비물 ${remaining}개가 남았어요. 목록에서 하나씩 확인해요."
    MascotKind.SQUARE -> if (remaining == 0) "준비는 끝났어요. 이제 일정 시각을 확인해요."
        else "남은 ${remaining}개부터 챙겨두면 다음 일정이 한결 수월해요."
}

internal val MascotKind.calendarGreeting: String
    get() = when (this) {
        MascotKind.CIRCLE -> "안녕! 오늘 일정도 천천히 같이 살펴봐요."
        MascotKind.TRIANGLE -> "안녕! 챙길 일정이 있는지 날짜별로 확인해 봐요."
        MascotKind.SQUARE -> "안녕! 다음 일정을 지금 미리 살펴볼까요?"
    }
