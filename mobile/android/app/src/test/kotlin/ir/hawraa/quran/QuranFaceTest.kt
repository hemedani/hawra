package ir.hawraa.quran

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.domain.settings.QuranFace
import ir.hawraa.quran.ui.quran.inkLayers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The face picker is persisted by key, so a missing resource or a renamed key silently breaks a
 * reader's saved setting. This pins both the six keys and their three generated ink layers.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class QuranFaceTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun all_six_faces_have_their_three_generated_font_layers() {
        assertEquals(
            setOf("scheherazade", "noto", "lateef", "harmattan", "vazeh", "vazeh2"),
            QuranFace.entries.map { it.key }.toSet(),
        )
        for (face in QuranFace.entries) {
            for (layer in listOf("letters", "marks", "waqf")) {
                val id = context.resources.getIdentifier(
                    "quran_${face.key}_$layer",
                    "font",
                    context.packageName,
                )
                assertTrue("$face/$layer has no bundled font", id != 0)
            }
            val ink = face.inkLayers
            assertNotEquals(ink.letters, ink.marks)
            assertNotEquals(ink.marks, ink.waqf)
        }
    }

    @Test
    fun persisted_keys_round_trip() {
        for (face in QuranFace.entries) {
            assertEquals(face, QuranFace.fromKey(face.key))
        }
        assertEquals(QuranFace.DEFAULT, QuranFace.fromKey(null))
        assertEquals(QuranFace.DEFAULT, QuranFace.fromKey("a face someone renamed"))
    }
}
