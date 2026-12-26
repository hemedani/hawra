package ir.hawraa.quran.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens

/**
 * A soft-accent pill that opens a statistics page: the `insights` glyph and a label on the
 * `accentSoft` tile, never a filled primary action — it is a door, not the page's main verb.
 *
 * One composable serves both doors so they cannot drift: the presets page's whole-Quran
 * statistics button, and the History record's button for that one preset (DESIGN.md §10.6.1).
 * The pill hugs its content; pass `Modifier.fillMaxWidth()` to stretch it, in which case the
 * glyph and label stay centred.
 */
@Composable
internal fun StatsPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    Row(
        modifier = modifier
            .height(geometry.controls.xl)
            .clip(RoundedCornerShape(geometry.radius.pill))
            .background(glass.accentSoft)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = geometry.spacing.lg)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs, Alignment.CenterHorizontally),
    ) {
        Icon(
            name = "insights",
            contentDescription = null,
            tint = tokens.accent,
            size = geometry.icons.md,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = tokens.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
