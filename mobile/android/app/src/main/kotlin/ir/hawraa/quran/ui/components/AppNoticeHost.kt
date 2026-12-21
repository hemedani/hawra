package ir.hawraa.quran.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import ir.hawraa.quran.R
import ir.hawraa.quran.core.AppNotice
import ir.hawraa.quran.core.AppNoticeKind
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.HawraaDuration
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.useMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * The account/connection toast, at the top of the shell — the same place and the same glass recipe
 * as [AudioNoticeHost], so the reader learns one place to look. Unlike the system `Toast` it can use
 * Estedad, survives a configuration change (it is shell state, not a window), and can carry a real
 * action: «ورود دوباره» is a button, not a sentence the reader has to act on elsewhere.
 */
@Composable
fun AppNoticeHost(
    notices: Flow<AppNotice>,
    modifier: Modifier = Modifier,
) {
    val geo = LocalHawraaGeometry.current
    val motion = useMotionEnabled()

    var current by remember { mutableStateOf<AppNotice?>(null) }
    var lastShown by remember { mutableStateOf<AppNotice?>(null) }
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
                AppNoticeCard(
                    notice = notice,
                    onDismiss = { current = null },
                    modifier = Modifier.padding(top = geo.spacing.sm),
                )
            }
        }
    }
}

@Composable
private fun AppNoticeCard(
    notice: AppNotice,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalHawraaTokens.current
    val geo = LocalHawraaGeometry.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        delay(HawraaDuration.NOTICE.toLong())
        onDismiss()
    }

    val title = when (notice.kind) {
        AppNoticeKind.SESSION_EXPIRED -> stringResource(R.string.app_notice_session_expired_title)
        AppNoticeKind.SERVER_UNAVAILABLE -> stringResource(R.string.app_notice_server_unavailable_title)
    }
    val body = when (notice.kind) {
        AppNoticeKind.SESSION_EXPIRED -> stringResource(R.string.app_notice_session_expired_body)
        AppNoticeKind.SERVER_UNAVAILABLE -> stringResource(R.string.app_notice_server_unavailable_body)
    }

    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onDismiss),
        shape = RoundedCornerShape(geo.radius.lg),
        softElevation = GlassElevation.Float.dp,
    ) {
        Box(Modifier.matchParentSize().background(tokens.scrim))
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = geo.spacing.lg, vertical = geo.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(geo.controls.sm)
                        .clip(CircleShape)
                        .background(tokens.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        name = "warning",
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
            val action = notice.action
            if (action != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = geo.spacing.md,
                            end = geo.spacing.md,
                            bottom = geo.spacing.sm,
                        ),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                action()
                                onDismiss()
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.app_notice_sign_in_again),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = Estedad),
                            color = tokens.accent,
                        )
                    }
                }
            }
        }
    }
}
