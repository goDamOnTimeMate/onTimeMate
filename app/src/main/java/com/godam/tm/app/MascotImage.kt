package com.godam.tm.app

import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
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
