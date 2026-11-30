package ir.hawraa.quran.ui.recitation

import androidx.annotation.StringRes
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.recitation.AudioOrigin

/**
 * The dock's wording for an origin, as a format string wrapping the existing subtitle.
 *
 * Lives in `ui/` rather than on [AudioOrigin] itself because the domain layer is Android-free by rule
 * (see `AGENTS.md`, "pure logic in `domain/`") and a string resource id is an Android type.
 *
 * Only fallback origins are ever rendered: naming the app's own server or a file already on the device
 * would be noise on every verse, while naming a third-party archive that actually delivered audio is
 * the attribution the reader is entitled to (plan 06).
 */
@StringRes
fun AudioOrigin.labelRes(): Int = when (this) {
    AudioOrigin.NOOR -> R.string.dock_origin_backup_noor
    AudioOrigin.MOBIN -> R.string.dock_origin_backup_mobin
    AudioOrigin.DISK, AudioOrigin.SELF, AudioOrigin.OTHER -> R.string.dock_origin_backup_other
}
