package ir.hawraa.quran.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewQuilt
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon as M3Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.hawraa.quran.ui.theme.LocalHawraaTokens

/**
 * The single icon family (DESIGN.md §7). Screens ask for a semantic name; only this
 * file imports an icon set. Auto-mirrored directional glyphs stay correct under any
 * layout direction. The catalog is pinned by IconCatalogTest.
 */
/**
 * The quick-move mark: **a compass**, in the app's line family.
 *
 * The sheet is the atlas of the mushaf — the reader points at a place and goes there — so its
 * header mark is the one universal glyph for "find a place and head to it": a thin compass ring
 * with a two-tone needle resting inside it. One half of the needle is filled, which gives the
 * small size a clear direction at 13 dp without turning into a generic sparkle.
 *
 * Drawn rather than borrowed, because the stock `explore`/`my_location` glyphs are filled discs
 * that read as heavy in the outline header bubbles, and the old three-band ruler looked like
 * sliders (settings) rather than navigation.
 */
private val QuickMoveMark: ImageVector = ImageVector.Builder(
    name = "quickMove",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    val ink = SolidColor(Color.Black)
    // The compass ring: one continuous true circle inside the 4.2–19.8 live area.
    path(
        stroke = ink,
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(12f, 4.2f)
        arcTo(7.8f, 7.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 12f, y1 = 19.8f)
        arcTo(7.8f, 7.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 12f, y1 = 4.2f)
        close()
    }
    // The needle, pointing north-east: the filled half leads, the outlined half trails.
    path(fill = ink) {
        moveTo(16.2f, 7.8f)
        lineTo(13.3f, 13.3f)
        lineTo(7.8f, 16.2f)
        close()
    }
    path(
        stroke = ink,
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(16.2f, 7.8f)
        lineTo(13.3f, 13.3f)
        lineTo(7.8f, 16.2f)
        lineTo(10.7f, 10.7f)
        close()
    }
}.build()

/**
 * The mini-player's "play until" mark: the run held inside the passage it stops at.
 *
 * A soft, open-footed arch is the division the reader chose (page, surah, rub', hizb, juz);
 * the play sits within it. An arch rather than a wall because "until" is a *place the sound
 * reaches*, not a stop sign — and a curved boundary stays legible at 16 dp where a straight
 * bar reads as `skip_next`. Drawn here, like `quickMove`, because no stock glyph carries it.
 */
private val PlayUntilMark: ImageVector = ImageVector.Builder(
    name = "playUntil",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    val ink = SolidColor(Color.Black)
    // The boundary: a mihrab arch, open at the foot so it reads as a passage, not a cage.
    path(
        stroke = ink,
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(5.8f, 19.8f)
        verticalLineTo(10.8f)
        quadTo(5.8f, 4.8f, 12f, 4.8f)
        quadTo(18.2f, 4.8f, 18.2f, 10.8f)
        verticalLineTo(19.8f)
    }
    // The run, resting inside the boundary.
    path(fill = ink) {
        moveTo(9f, 8.6f)
        quadTo(9f, 8f, 9.6f, 8.3f)
        lineTo(15.4f, 11.5f)
        quadTo(16f, 11.9f, 16f, 12.6f)
        quadTo(16f, 13.3f, 15.4f, 13.7f)
        lineTo(9.6f, 16.9f)
        quadTo(9f, 17.2f, 9f, 16.6f)
        close()
    }
}.build()

/**
 * The mini-player's preset mark: a saved page, carrying the run it will play.
 *
 * A bookmark ribbon says "saved" without the sharp playlist rules of `playlist_play`, and the
 * play inside makes it a saved *recitation*, not a reading place. It is the same rounded
 * geometry as the arch beside it, so the two read as one family.
 */
private val PresetMark: ImageVector = ImageVector.Builder(
    name = "preset",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    val ink = SolidColor(Color.Black)
    path(
        stroke = ink,
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(6.6f, 4.6f)
        horizontalLineTo(17.4f)
        quadTo(18f, 4.6f, 18f, 5.2f)
        verticalLineTo(20.2f)
        lineTo(12f, 15.8f)
        lineTo(6f, 20.2f)
        verticalLineTo(5.2f)
        quadTo(6f, 4.6f, 6.6f, 4.6f)
        close()
    }
    path(fill = ink) {
        moveTo(9.4f, 8.4f)
        quadTo(9.4f, 7.8f, 10f, 8.1f)
        lineTo(14.4f, 10.8f)
        quadTo(15f, 11.2f, 15f, 11.9f)
        quadTo(15f, 12.6f, 14.4f, 13f)
        lineTo(10f, 15.7f)
        quadTo(9.4f, 16f, 9.4f, 15.4f)
        close()
    }
}.build()

/**
 * The translation name's mark: an open book with a nameplate beneath it.
 *
 * The plate is why this is not the stock `book` glyph — it says the line below is a
 * *name*, not another verse. Drawn in the same 24 dp / 1.7 stroke family as the other
 * marks here, and kept to two parts so it survives the 13 dp label beside a translation.
 */
private val TranslationNameMark: ImageVector = ImageVector.Builder(
    name = "translationName",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    val ink = SolidColor(Color.Black)
    path(
        stroke = ink,
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(12f, 7.2f)
        quadTo(9.2f, 5.6f, 5.2f, 6.2f)
        lineTo(5.2f, 15.6f)
        quadTo(9.2f, 15f, 12f, 16.4f)
        quadTo(14.8f, 15f, 18.8f, 15.6f)
        lineTo(18.8f, 6.2f)
        quadTo(14.8f, 5.6f, 12f, 7.2f)
        close()
    }
    path(stroke = ink, strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round) {
        moveTo(7.6f, 19.4f)
        horizontalLineTo(16.4f)
    }
}.build()

/**
 * The zen mark: the sun sunk into still water.
 *
 * It is the entry inside the featured verse card, and it is drawn because no stock glyph says
 * "settle into this verse" — a fullscreen bracket says expand, but not why.
 *
 * D90 redrew the original. That was one `quadTo` over a rule, and a quadratic bows a **parabola**:
 * its shoulders stay straight, so the silhouette is a hill with a corner for a crown rather than a
 * body of light. Here the sun is 230° of a **true circle** whose legs land exactly on the horizon —
 * a sphere half-submerged, which is what "at rest" looks like — and one ripple sits under the water
 * with 1.35 dp of clearance, so all three parts stay open at the 13 dp it is shown at.
 */
private val ZenMark: ImageVector = ImageVector.Builder(
    name = "zen",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    val ink = SolidColor(Color.Black)
    // Circle centre (12, 11.2), radius 5.2, walked from 155° for 230°: both ends arrive at y 13.4.
    path(
        stroke = ink,
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(7.29f, 13.4f)
        arcTo(5.2f, 5.2f, 0f, true, true, 16.71f, 13.4f)
    }
    // The water: the horizon, and one ripple narrower than the sun above it.
    path(stroke = ink, strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round) {
        moveTo(5.05f, 13.4f)
        horizontalLineTo(18.95f)
        moveTo(8.4f, 17.6f)
        horizontalLineTo(15.6f)
    }
}.build()

/**
 * The manual pattern's mark (round 11, D118): a check that lands on a **seal**.
 *
 * A manual preset does not play a recipe — the reader recites and says where they got to. So its
 * mark is not a play triangle: it is the reader's own stroke, ending in the small solid khatam that
 * means "this point is marked". Paired with `preset` (a saved recipe carrying its play) it gives the
 * two modes two marks that cannot be confused at 13 dp.
 *
 * Two parts only, and the check's vertex sits at 9.6 so the filled knot at the tip has 2 dp of air
 * from the stroke that arrives at it.
 */
private val ReciteMark: ImageVector = ImageVector.Builder(
    name = "recite",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    val ink = SolidColor(Color.Black)
    path(
        stroke = ink,
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(4.4f, 13.2f)
        lineTo(9.4f, 18f)
        lineTo(17.2f, 8.2f)
    }
    // The seal: a filled khatam at the point the stroke reached.
    path(fill = ink) {
        moveTo(18.6f, 4.4f)
        lineTo(20.9f, 6.7f)
        lineTo(18.6f, 9f)
        lineTo(16.3f, 6.7f)
        close()
    }
}.build()

val ICON_GLYPHS: Map<String, ImageVector> = mapOf(
    "play" to Icons.Rounded.PlayArrow,
    "pause" to Icons.Rounded.Pause,
    "playUntil" to PlayUntilMark,
    "preset" to PresetMark,
    "presetAuto" to PresetMark,
    "recite" to ReciteMark,
    "next" to Icons.Rounded.SkipNext,
    "previous" to Icons.Rounded.SkipPrevious,
    "forward30" to Icons.Rounded.Forward30,
    "replay30" to Icons.Rounded.Replay30,
    "back" to Icons.AutoMirrored.Rounded.ArrowBack,
    "chevronLeft" to Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
    "chevronRight" to Icons.AutoMirrored.Rounded.KeyboardArrowRight,
    // Disclosure toggles (round 26): the collapsible editor notes point down when closed and up
    // when open, the one pair that reads the same in every layout direction.
    "chevronDown" to Icons.Rounded.KeyboardArrowDown,
    "chevronUp" to Icons.Rounded.KeyboardArrowUp,
    "close" to Icons.Rounded.Close,
    "more" to Icons.Rounded.MoreVert,
    "search" to Icons.Rounded.Search,
    "settings" to Icons.Rounded.Settings,
    "add" to Icons.Rounded.Add,
    "edit" to Icons.Rounded.Edit,
    "delete" to Icons.Rounded.Delete,
    "trash" to Icons.Rounded.Delete,
    "check" to Icons.Rounded.Check,
    "share" to Icons.Rounded.Share,
    "refresh" to Icons.Rounded.Refresh,
    "sync" to Icons.Rounded.Sync,
    "download" to Icons.Rounded.Download,
    "home" to Icons.Rounded.Home,
    "read" to Icons.AutoMirrored.Rounded.MenuBook,
    "book" to Icons.AutoMirrored.Rounded.MenuBook,
    "translate" to Icons.Rounded.Translate,
    "translationName" to TranslationNameMark,
    "zen" to ZenMark,
    "history" to Icons.Rounded.History,
    // The Voyage page's entry bubble in the History header, and its tide plate's tile.
    "insights" to Icons.Rounded.Insights,
    "notes" to Icons.Rounded.EditNote,
    "note" to Icons.Rounded.EditNote,
    "tag" to Icons.Rounded.Tag,
    "time" to Icons.Rounded.Schedule,
    "timer" to Icons.Rounded.Timer,
    "sleep" to Icons.Rounded.Bedtime,
    "speed" to Icons.Rounded.Speed,
    "queue" to Icons.AutoMirrored.Rounded.QueueMusic,
    "playlist" to Icons.AutoMirrored.Rounded.PlaylistPlay,
    "addToPlaylist" to Icons.AutoMirrored.Rounded.PlaylistAdd,
    "sort" to Icons.AutoMirrored.Rounded.Sort,
    "enhancer" to Icons.Rounded.Tune,
    "volume" to Icons.AutoMirrored.Rounded.VolumeUp,
    "equalizer" to Icons.Rounded.GraphicEq,
    "ai" to Icons.Rounded.AutoAwesome,
    "sparkle" to Icons.Rounded.AutoAwesome,
    "transcribe" to Icons.Rounded.Subtitles,
    "summarize" to Icons.Rounded.Summarize,
    "layout" to Icons.AutoMirrored.Rounded.ViewQuilt,
    "quickMove" to QuickMoveMark,
    "audioSummary" to Icons.Rounded.RecordVoiceOver,
    "enhance" to Icons.Rounded.AutoFixHigh,
    "library" to Icons.Rounded.LibraryMusic,
    "music" to Icons.Rounded.MusicNote,
    "discover" to Icons.Rounded.Explore,
    "folder" to Icons.Rounded.Folder,
    "online" to Icons.Rounded.Cloud,
    "language" to Icons.Rounded.Language,
    "palette" to Icons.Rounded.Palette,
    "contrast" to Icons.Rounded.Contrast,
    "textSize" to Icons.Rounded.FormatSize,
    "mic" to Icons.Rounded.Mic,
    // The guide's tajweed topic and the Settings "defaults" card both ask for these two;
    // without an entry they fell back to the info glyph and looked like a mistake.
    "tune" to Icons.Rounded.Tune,
    "schedule" to Icons.Rounded.Schedule,
    "favorite" to Icons.Rounded.Favorite,
    "favoriteBorder" to Icons.Rounded.FavoriteBorder,
    "person" to Icons.Rounded.Person,
    "logout" to Icons.AutoMirrored.Rounded.Logout,
    "info" to Icons.Rounded.Info,
    // Home's guide bubble uses a question mark, and its last row opens the glossary
    // with a translation mark: two destinations that had no glyph of their own.
    "help" to Icons.AutoMirrored.Rounded.HelpOutline,
    "glossary" to Icons.Rounded.Translate,
    "warning" to Icons.Rounded.WarningAmber,
    "error" to Icons.Rounded.ErrorOutline,
)

@Composable
fun Icon(
    name: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalHawraaTokens.current.text,
    size: Dp = Dp.Unspecified,
) {
    val glyph = ICON_GLYPHS[name] ?: ICON_GLYPHS.getValue("info")
    M3Icon(
        imageVector = glyph,
        contentDescription = contentDescription,
        tint = tint,
        modifier = if (size != Dp.Unspecified) modifier.size(size) else modifier,
    )
}
