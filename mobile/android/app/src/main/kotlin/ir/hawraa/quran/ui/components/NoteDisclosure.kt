package ir.hawraa.quran.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.useMotionEnabled

/**
 * A collapsible explanatory note (`docs/DESIGN.md` §10.6, round 26).
 *
 * The preset editor explains itself in two places without turning into a wall of prose: an
 * "about" note at the top (what a preset is) and a "history" note at the bottom (when a sitting
 * is filed). Both start collapsed so the form stays a form; tapping the header opens the text
 * with a short vertical reveal that respects reduced motion. The closed state is a quiet glass
 * chip — the same fill and hairline as a field surface, never a second accent.
 */
@Composable
fun NoteDisclosure(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
) {
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    val motion = useMotionEnabled()
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val shape = RoundedCornerShape(geometry.radius.md)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glass.glassFill)
            .border(geometry.glass.borderWidth, glass.glassBorder, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { expanded = !expanded }
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            Icon(
                name = "info",
                contentDescription = null,
                tint = glass.accent,
                size = geometry.icons.sm,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = glass.text,
                modifier = Modifier.weight(1f),
            )
            Icon(
                name = if (expanded) "chevronUp" else "chevronDown",
                contentDescription = null,
                tint = glass.textSecondary,
                size = geometry.icons.sm,
            )
        }
        if (motion) {
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                NoteBody(text)
            }
        } else if (expanded) {
            NoteBody(text)
        }
    }
}

@Composable
private fun NoteBody(text: String) {
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = glass.textSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = geometry.spacing.lg,
                end = geometry.spacing.lg,
                bottom = geometry.spacing.lg,
            ),
    )
}
