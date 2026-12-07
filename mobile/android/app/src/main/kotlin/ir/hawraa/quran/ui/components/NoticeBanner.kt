package ir.hawraa.quran.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import ir.hawraa.quran.R
import ir.hawraa.quran.core.AudioNotice
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.HawraaDuration
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.useMotionEnabled
import kotlinx.coroutines.flow.Flow

/**
 * A floating notice, shown at the **top** of the screen and gone in a few seconds.
 *
 * This replaces the platform `Toast` for one reason above the rest: a `Toast` is drawn by the system
 * window, so it cannot use **Estedad** — the app's own face — and it always appears at the bottom,
 * over the dock, which is where the reader is already looking. A notice about the audio is chrome,
 * so it is built from the same glass recipe as the rest of the chrome: a translucent fill, a bright
 * hairline, a leading accent disc, and a drain that says how long it will stay.
 *
 * Two lines rather than one because the halves answer different questions: what happened (title) and
 * what it means for the reader (body). A single sentence about a failed download reads like an
 * error; this reads like a status.
 */
@Composable
fun AudioNoticeBanner(
    notice: AudioNotice,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    // `track` is a chrome-family token: the empty half of a measure, not a text or accent colour.
    val glass = LocalGlassColors.current
    val geo = LocalHawraaGeometry.current
    val motion = useMotionEnabled()

    val title = when (notice) {
        AudioNotice.AUDIO_NOT_SAVED -> stringResource(R.string.audio_not_saved_title)
    }
    val body = when (notice) {
        AudioNotice.AUDIO_NOT_SAVED -> stringResource(R.string.audio_not_saved_body)
    }

    // How much of the stay is left, drawn as the hairline at the foot of the card: a notice that
    // vanishes without warning feels like a glitch, one that visibly runs out feels deliberate.
    val remaining = remember(notice) { Animatable(1f) }
    LaunchedEffect(notice) {
        remaining.snapTo(1f)
        remaining.animateTo(
            targetValue = 0f,
            animationSpec = tween(HawraaDuration.NOTICE, easing = LinearEasing),
        )
        onDismiss()
    }

    // Frosted, not plain glass: the notice floats over the **mushaf paper**, and the scrim is the
    // only thing that keeps white text legible on cream. It is the same surface the header beside
    // it uses, for the same reason — see `GlassHeader`.
    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onDismiss),
        shape = RoundedCornerShape(geo.radius.lg),
        softElevation = GlassElevation.Float.dp,
    ) {
        // The frost samples the **page** — `ScreenFrame` keeps the header and overlays outside the
        // body's backdrop source — and the page is cream in light mode. Without this the card would
        // be white text on a pale sage pane, and §11 asks for 4.5:1: a notice that cannot be read
        // inside its four seconds is not a notice. `scrim` is the token for darkening what sits
        // behind chrome, so it goes *under* the text, never over it.
        Box(Modifier.matchParentSize().background(tokens.scrim))
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = geo.spacing.lg, vertical = geo.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The identity of the message in the one accent the system allows: "this is about
                // the audio". A danger tint would say the app is broken, which it is not — the verse
                // plays, it just will not be kept. Filled accent with the glyph knocked out of it,
                // because chrome sits on a dark field in **both** themes: `accent` is the only
                // token with contrast against the card, and `accentTeal` would sink into it in
                // light mode. This is the dock's selected-disc recipe, not a new one.
                Box(
                    modifier = Modifier
                        .size(geo.controls.sm)
                        .clip(CircleShape)
                        .background(tokens.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        name = "download",
                        contentDescription = null,
                        tint = tokens.onAccent,
                        size = geo.icons.md,
                    )
                }
                Spacer(Modifier.width(geo.spacing.md))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(geo.spacing.xs),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = Estedad),
                        color = tokens.text,
                    )
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = Estedad),
                        color = tokens.textSecondary,
                    )
                }
            }
            // The drain, a hairline at the foot of the card. Inset from the card's own edges and
            // fully rounded, so it reads as a measure of the remaining stay rather than a progress
            // bar bleeding off a corner. Hidden under reduced motion: a bar that never moves reads
            // as an indicator that is stuck.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = geo.spacing.lg,
                        end = geo.spacing.lg,
                        bottom = geo.spacing.sm,
                    )
                    .height(geo.bars.seekerTrack)
                    .clip(CircleShape)
                    .background(glass.track),
            ) {
                if (motion) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(remaining.value)
                            .height(geo.bars.seekerTrack)
                            .clip(CircleShape)
                            .background(tokens.accent.copy(alpha = 0.7f)),
                    )
                }
            }
        }
    }
}

/**
 * Hosts the notice channel: one banner at a time, at the top of the screen.
 *
 * State rather than a direct subscription so the banner can animate **out** after its own timer
 * expires — the content has to outlive the decision to hide it, which is why [lastShown] is kept.
 * [generation] restarts the drain for a repeat of the same kind, because the reader's gesture was
 * new even if the message is not.
 */
@Composable
fun AudioNoticeHost(
    notices: Flow<AudioNotice>,
    modifier: Modifier = Modifier,
) {
    val geo = LocalHawraaGeometry.current
    val motion = useMotionEnabled()

    var current by remember { mutableStateOf<AudioNotice?>(null) }
    var lastShown by remember { mutableStateOf<AudioNotice?>(null) }
    var generation by remember { mutableIntStateOf(0) }

    LaunchedEffect(notices) {
        notices.collect { notice ->
            lastShown = notice
            generation++
            current = notice
        }
    }

    AnimatedVisibility(
        visible = current != null,
        enter = if (motion) {
            slideInVertically(initialOffsetY = { -it / 3 }) + fadeIn(tween(HawraaDuration.QUICK))
        } else {
            fadeIn(tween(HawraaDuration.INSTANT))
        },
        exit = if (motion) {
            slideOutVertically(targetOffsetY = { -it / 3 }) + fadeOut(tween(HawraaDuration.EXIT))
        } else {
            fadeOut(tween(HawraaDuration.INSTANT))
        },
        modifier = modifier.padding(horizontal = geo.spacing.lg),
    ) {
        lastShown?.let { notice ->
            key(generation) {
                AudioNoticeBanner(
                    notice = notice,
                    onDismiss = { current = null },
                    modifier = Modifier.padding(top = geo.spacing.sm),
                )
            }
        }
    }
}
