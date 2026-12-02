package com.godam.tm.app

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.godam.tm.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

@Composable
internal fun StartupSplash(playMotion: Boolean, systemSplashExited: Boolean, onMotionFinished: () -> Unit) {
    val angle = remember { mutableFloatStateOf(0f) }
    val resolver = LocalContext.current.contentResolver
    val systemExited = rememberUpdatedState(systemSplashExited)
    LaunchedEffect(playMotion) {
        if (!playMotion) return@LaunchedEffect
        // A launch without a system starting window may never deliver the exit callback.
        withTimeoutOrNull(1000) { snapshotFlow { systemExited.value }.first { it } }
        val start = withFrameNanos { it }
        val motionScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        if (motionScale > 0f) {
            val timing = intArrayOf(0, 230, 520, 810, 1100, 1200)
            val angles = floatArrayOf(0f, -15f, 13f, -8f, 0f, 0f)
            var segment = 0
            while (segment < timing.lastIndex) {
                val elapsed = (withFrameNanos { it } - start) / (1_000_000f * motionScale)
                while (segment < timing.lastIndex && elapsed >= timing[segment + 1]) segment++
                if (segment == timing.lastIndex) break
                val fraction = (elapsed - timing[segment]) / (timing[segment + 1] - timing[segment])
                angle.floatValue = angles[segment] + (angles[segment + 1] - angles[segment]) * fraction
            }
            angle.floatValue = 0f
        } else {
            delay(350)
        }
        onMotionFinished()
    }

    val watch = ImageBitmap.imageResource(R.drawable.splash_watch)
    val tm = ImageBitmap.imageResource(R.drawable.splash_tm)
    val wordmark = ImageBitmap.imageResource(R.drawable.splash_wordmark)
    Canvas(
        Modifier.fillMaxSize().background(colorResource(R.color.launcher_green))
            .semantics { contentDescription = "onTimeMate" },
    ) {
        val unit = minOf(size.width / 390f, size.height / 210f, 1.dp.toPx())
        val left = center.x - 195f * unit
        val top = center.y - 84f * unit
        fun place(image: ImageBitmap, x: Int, y: Int, width: Int, height: Int) {
            drawImage(
                image,
                dstOffset = IntOffset((left + x * unit).roundToInt(), (top + y * unit).roundToInt()),
                dstSize = IntSize((width * unit).roundToInt(), (height * unit).roundToInt()),
            )
        }
        rotate(angle.floatValue, Offset(left + 113.5f * unit, top + 11f * unit)) {
            place(watch, 74, 0, 79, 104)
        }
        place(tm, 153, 44, 146, 74)
        place(wordmark, 100, 141, 190, 25)
    }
}
