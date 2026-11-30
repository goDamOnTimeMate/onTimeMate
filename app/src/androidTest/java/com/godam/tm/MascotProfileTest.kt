package com.godam.tm

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.godam.tm.app.MascotPose
import com.godam.tm.app.mascotDrawable
import com.godam.tm.data.SharedPreferenceStore
import com.godam.tm.domain.MascotKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class MascotProfileTest {
    @Test fun selectionSurvivesStoreRecreationAndUnrelatedSettingsWrites() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "mascot-${UUID.randomUUID()}"
        val otherName = "$name-other"
        try {
            val first = SharedPreferenceStore(context, name)
            val original = first.load()
            assertNull(original.mascot)
            first.saveMascot(MascotKind.CIRCLE)
            first.save(original.copy(nickname = "메이트"))
            val reopened = SharedPreferenceStore(context, name)
            assertEquals(MascotKind.CIRCLE, reopened.load().mascot)
            assertEquals("메이트", reopened.load().nickname)
            reopened.saveMascot(MascotKind.SQUARE)
            assertEquals(MascotKind.SQUARE, SharedPreferenceStore(context, name).load().mascot)
            assertNull(SharedPreferenceStore(context, otherName).load().mascot)
        } finally {
            context.deleteSharedPreferences(name)
            context.deleteSharedPreferences(otherName)
        }
    }

    @Test fun allTwelvePosesUseDistinctTransparentAssets() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ids = MascotKind.entries.flatMap { kind -> MascotPose.entries.map { mascotDrawable(kind, it) } }
        assertEquals(12, ids.toSet().size)
        ids.forEach { id ->
            val options = BitmapFactory.Options().apply { inScaled = false }
            val bitmap = BitmapFactory.decodeResource(context.resources, id, options)
            try {
                assertEquals(420, bitmap.width)
                assertEquals(420, bitmap.height)
                assertTrue(bitmap.hasAlpha())
            } finally {
                bitmap.recycle()
            }
        }
    }
}
