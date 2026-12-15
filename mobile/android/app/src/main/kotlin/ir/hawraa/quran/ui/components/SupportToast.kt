package ir.hawraa.quran.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.core.HapticIntent
import ir.hawraa.quran.core.rememberHaptics
import ir.hawraa.quran.ui.SupportToastStore
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.HawraaDuration
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.useMotionEnabled

/** Where the ask sends the reader. Kept as a constant so a translation can never move the target (D4). */
internal const val SUPPORT_URL = "http://lamahat.ir/support"

/**
 * Opens the support page in the browser. Guarded: an emulator with no handler must not crash the app
 * over a best-effort link, so a missing activity is swallowed silently. Shared by the ask banner and
 * the persistent Settings donation card.
 */
internal fun Context.openSupportUrl() {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No browser: the tap is a no-op rather than a stack trace.
    }
}

/**
 * The ask's sentence with the support URL rendered as a **distinct, clickable link** (plan 24).
 *
 * The URL is not plain text: it is set in the accent colour, underlined and semi-bolded, and made a real
 * tap target through a [LinkAnnotation.Clickable] — so it reads as *the thing to press*, not as part of
 * the sentence. The link colour follows the "one accent = the current thing" rule; the underline is the
 * universal cue that it is clickable. The prompt itself is the localised [R.string.support_message] (no
 * URL baked into it), and the link is appended after it in every locale.
 *
 * Shared by the ask banner and the Settings donation card so the two never drift.
 */
@Composable
fun SupportMessageText(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = LocalHawraaTokens.current.text,
    linkColor: Color = LocalHawraaTokens.current.accent,
) {
    val prompt = stringResource(R.string.support_message)
    val currentOpen by rememberUpdatedState(onOpen)
    val annotated = remember(prompt, linkColor, style) {
        buildAnnotatedString {
            append(prompt)
            append(" ")
            withLink(
                LinkAnnotation.Clickable(
                    tag = "support-url",
                    styles = TextLinkStyles(
                        // The link is set apart from the sentence three ways: the accent colour, an
                        // underline, and a heavier weight — the universal "this is pressable" cue.
                        style = SpanStyle(
                            color = linkColor,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.Underline,
                        ),
                    ),
                    linkInteractionListener = { currentOpen() },
                ),
            ) {
                append(SUPPORT_URL)
            }
        }
    }
    Text(
        text = annotated,
        style = style.copy(fontFamily = Estedad),
        color = color,
        modifier = modifier,
    )
}

/**
 * The periodic support ask (plan 24), shown directly under the header by [ScreenFrame].
 *
 * It is chrome, so it borrows the header's whole recipe — a [FrostedSurface] at the header's horizontal
 * margin and radius family — so it reads as a panel hanging off the header the way the mini-player hangs
 * off the dock. Anatomy — `[accent disc] [message + link] [close bubble]` — mirrors the notice banner,
 * but this one does not drain on a timer: it stays until the reader dismisses it, then returns on the
 * three-day cadence owned by [SupportToastStore].
 *
 * The message is one localised line ending in a **distinct clickable link** (accent + underline), so the
 * reader sees exactly what to press and where it goes. The trailing close bubble hides it (D5).
 */
@Composable
fun SupportToastBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geo = LocalHawraaGeometry.current
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val closeLabel = stringResource(R.string.support_toast_close)

    FrostedSurface(
        modifier = modifier.fillMaxWidth(),
        // Square top, rounded bottom: the top edge is flat so it reads as tucked under the header it
        // slides out from, while the bottom keeps the header's corner radius family.
        shape = RoundedCornerShape(
            topStart = 0.dp,
            topEnd = 0.dp,
            bottomStart = geo.radius.xl,
            bottomEnd = geo.radius.xl,
        ),
        softElevation = GlassElevation.Float.dp,
    ) {
        // The frost samples the page; the scrim keeps the text legible on the cream of the mushaf in
        // light mode — the same reason the notice banner and the header carry it (§11, 4.5:1).
        Box(Modifier.matchParentSize().background(tokens.scrim))
        Row(
            modifier = Modifier.padding(
                start = geo.header.contentPadding,
                end = geo.spacing.sm,
                // The top inset is the header's corner radius (the strip that tucks under the capsule,
                // hiding the flat corners — see ScreenFrame) **plus** a little air, so the text has room
                // to breathe below the header rather than sitting flush on its bottom edge. The card's
                // outer top stays at the tuck line; only the content is nudged down.
                top = geo.radius.xl + geo.spacing.md,
                bottom = geo.spacing.md,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geo.spacing.md),
        ) {
            // The ask's identity in the one emphasis the system allows: a filled accent disc with the
            // heart knocked out — the dock's selected-disc recipe, reused.
            Box(
                modifier = Modifier
                    .size(geo.controls.sm)
                    .clip(CircleShape)
                    .background(tokens.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    name = "favorite",
                    contentDescription = null,
                    tint = tokens.onAccent,
                    size = geo.icons.md,
                )
            }
            SupportMessageText(
                onOpen = {
                    haptics.trigger(HapticIntent.Select)
                    context.openSupportUrl()
                },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(geo.spacing.xs))
            BubbleButton(
                icon = ICON_GLYPHS.getValue("close"),
                contentDescription = closeLabel,
                onClick = {
                    haptics.trigger(HapticIntent.Tap)
                    onDismiss()
                },
                size = geo.controls.sm,
            )
        }
    }
}

/**
 * Where the shell hands the periodic support ask down to every [ScreenFrame]. `null` outside the signed-in
 * shell (auth screen, tests, previews) — the host then draws nothing. Provided once, so the cadence lives
 * in one [SupportToastStore] and the animation runs once per process rather than once per screen (D2).
 */
val LocalSupportToast = staticCompositionLocalOf<SupportToastStore?> { null }

/**
 * Hosts the support ask inside a [ScreenFrame]: it observes the shell's one [SupportToastStore] and
 * animates in and out around it. Mounted by the frame (not each screen) so it lands directly below the
 * measured header and appears on every page without opting in.
 *
 * The enter is a pure slide out from behind the header's clip line (see [ScreenFrame]); the exit retracts
 * it back up under the header. Reduced motion takes the final value with an instant fade.
 */
@Composable
fun SupportToastHost(modifier: Modifier = Modifier) {
    val store = LocalSupportToast.current ?: return
    val geo = LocalHawraaGeometry.current
    val motion = useMotionEnabled()
    val visible by store.visible.collectAsStateWithLifecycle()

    AnimatedVisibility(
        visible = visible,
        enter = if (motion) {
            slideInVertically(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 260f),
                initialOffsetY = { -it },
            ) + fadeIn(tween(HawraaDuration.QUICK))
        } else {
            fadeIn(tween(HawraaDuration.INSTANT))
        },
        exit = if (motion) {
            slideOutVertically(
                animationSpec = spring(dampingRatio = 1f, stiffness = 320f),
                targetOffsetY = { -it },
            ) + fadeOut(tween(HawraaDuration.EXIT))
        } else {
            fadeOut(tween(HawraaDuration.INSTANT))
        },
        modifier = modifier,
    ) {
        SupportToastBanner(
            onDismiss = store::dismiss,
            modifier = Modifier.padding(
                start = geo.header.margin,
                end = geo.header.margin,
            ),
        )
    }
}
