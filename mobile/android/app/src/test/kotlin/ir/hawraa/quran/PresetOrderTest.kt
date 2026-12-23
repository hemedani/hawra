package ir.hawraa.quran

import ir.hawraa.quran.domain.preset.BuiltInPresets
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetOrder
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The display order every preset list shares: the reader's own presets first, then the shipped
 * built-ins (خودکار, دستی). Inside each group the default leads, then the newest edit.
 */
class PresetOrderTest {

    private fun preset(
        clientId: String,
        isDefault: Boolean = false,
        updatedAtMs: Long = 0L,
        mode: PresetMode = PresetMode.AUTOMATIC,
    ) = Preset(
        clientId = clientId,
        name = clientId,
        mode = mode,
        isDefault = isDefault,
        updatedAtMs = updatedAtMs,
    )

    @Test
    fun the_readers_own_presets_come_before_the_shipped_built_ins() {
        val ordered = PresetOrder.userFirst(
            listOf(
                // A built-in edited most recently still sorts after every user preset.
                BuiltInPresets.automatic.copy(updatedAtMs = 9_000L),
                preset("mine-old", updatedAtMs = 1_000L),
                BuiltInPresets.manual.copy(updatedAtMs = 8_000L),
                preset("mine-new", updatedAtMs = 2_000L),
            ),
        )
        assertEquals(
            listOf(
                "mine-new",
                "mine-old",
                BuiltInPresets.DUAL_CLIENT_ID,
                BuiltInPresets.MANUAL_CLIENT_ID,
            ),
            ordered.map { it.clientId },
        )
    }

    @Test
    fun a_user_default_leads_the_user_group() {
        val ordered = PresetOrder.userFirst(
            listOf(
                preset("mine-new", updatedAtMs = 5_000L),
                preset("mine-default", isDefault = true, updatedAtMs = 1_000L),
                BuiltInPresets.automatic,
            ),
        )
        assertEquals(
            listOf("mine-default", "mine-new", BuiltInPresets.DUAL_CLIENT_ID),
            ordered.map { it.clientId },
        )
    }

    @Test
    fun built_ins_keep_the_default_then_manual_order() {
        val ordered = PresetOrder.userFirst(listOf(BuiltInPresets.manual, BuiltInPresets.automatic))
        assertEquals(
            listOf(BuiltInPresets.DUAL_CLIENT_ID, BuiltInPresets.MANUAL_CLIENT_ID),
            ordered.map { it.clientId },
        )
    }
}
