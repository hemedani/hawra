package ir.hawraa.quran.ui.screens.user

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.auth.Account
import ir.hawraa.quran.domain.auth.AuthState
import ir.hawraa.quran.domain.quran.toArabicDigits
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.screens.auth.AuthFormPane
import ir.hawraa.quran.ui.screens.auth.AuthFormState
import ir.hawraa.quran.ui.screens.auth.AuthMode
import ir.hawraa.quran.ui.screens.auth.AuthViewModel
import ir.hawraa.quran.ui.screens.history.durationLabel
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.OceanCascade
import ir.hawraa.quran.ui.theme.oceanEntrance

/**
 * The user page: the account the reader is signed in with, the numbers the device has gathered,
 * and the session action (sign out, or the shared sign-in/register form when signed out).
 *
 * Opened from the person bubble in Home's header. Like every pushed page it has a back bubble and
 * an ordinary [GlassHeader]; its cards are ordinary [GlassSurface]s because the page body is a
 * backdrop source (the same reason Settings and History never use FrostedSurface in their body).
 */
@Composable
fun UserScreen(
    onBack: () -> Unit,
    viewModel: UserViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val authForm by authViewModel.form.collectAsStateWithLifecycle()
    UserContent(
        state = state,
        onBack = onBack,
        onSignOut = viewModel::signOut,
        authForm = authForm,
        onAuthMode = authViewModel::setMode,
        onAuthEmail = authViewModel::setEmail,
        onAuthPassword = authViewModel::setPassword,
        onAuthConfirmPassword = authViewModel::setConfirmPassword,
        onAuthDisplayName = authViewModel::setDisplayName,
        onAuthSubmit = authViewModel::submit,
    )
}

/** Stateless body, so the page can be screenshot-tested without Hilt or a database. */
@Composable
internal fun UserContent(
    state: UserUiState,
    onBack: () -> Unit,
    onSignOut: () -> Unit = {},
    authForm: AuthFormState = AuthFormState(),
    onAuthMode: (AuthMode) -> Unit = {},
    onAuthEmail: (String) -> Unit = {},
    onAuthPassword: (String) -> Unit = {},
    onAuthConfirmPassword: (String) -> Unit = {},
    onAuthDisplayName: (String) -> Unit = {},
    onAuthSubmit: () -> Unit = {},
) {
    val geometry = LocalHawraaGeometry.current
    val shellInsets = LocalShellInsets.current
    val language = LocalConfiguration.current.appLocale().language
    val persian = language == "fa"

    ScreenFrame(
        header = { headerModifier ->
            GlassHeader(
                modifier = headerModifier,
                title = stringResource(R.string.user_title),
                overline = stringResource(R.string.user_overline),
                userTitle = true,
                leading = {
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("back"),
                        contentDescription = stringResource(R.string.back),
                        onClick = onBack,
                        size = geometry.controls.md,
                    )
                },
            )
        },
    ) { topInset ->
        OceanCascade {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = geometry.spacing.xl,
                        end = geometry.spacing.xl,
                        top = topInset,
                        bottom = shellInsets.bottom + geometry.spacing.xl,
                    ),
            ) {
                when (val auth = state.auth) {
                    AuthState.Restoring -> Text(
                        text = stringResource(R.string.user_restoring),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalHawraaTokens.current.textSecondary,
                        modifier = Modifier.padding(vertical = geometry.spacing.xl),
                    )

                    AuthState.SignedOut -> AuthFormPane(
                        form = authForm,
                        onMode = onAuthMode,
                        onEmail = onAuthEmail,
                        onPassword = onAuthPassword,
                        onConfirmPassword = onAuthConfirmPassword,
                        onDisplayName = onAuthDisplayName,
                        onSubmit = onAuthSubmit,
                        onGuest = null,
                        modifier = Modifier.oceanEntrance(0).testTag("user_auth_form"),
                    )

                    is AuthState.SignedIn -> {
                        ProfileCard(
                            account = auth.account,
                            language = language,
                            modifier = Modifier.oceanEntrance(0),
                        )
                        Spacer(Modifier.height(geometry.spacing.md))
                        StatsCard(
                            state = state,
                            persian = persian,
                            language = language,
                            modifier = Modifier.oceanEntrance(1),
                        )
                        Spacer(Modifier.height(geometry.spacing.md))
                        LibraryCard(
                            presetsCount = state.presetsCount,
                            language = language,
                            modifier = Modifier.oceanEntrance(2),
                        )
                        Spacer(Modifier.height(geometry.spacing.md))
                        SessionCard(
                            signingOut = state.signingOut,
                            onSignOut = onSignOut,
                            modifier = Modifier.oceanEntrance(3),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(
    account: Account,
    language: String,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(geometry.radius.card)
    GlassSurface(
        modifier = modifier.fillMaxWidth().testTag("user_profile"),
        shape = shape,
        strong = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(geometry.spacing.lg),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(geometry.tiles.lg)
                        .clip(RoundedCornerShape(geometry.radius.tile))
                        .background(glass.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        name = "person",
                        contentDescription = null,
                        tint = tokens.accent,
                        size = geometry.icons.lg,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = account.greetingName,
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = Estedad),
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = account.email,
                        style = MaterialTheme.typography.labelMedium.copy(
                            textDirection = TextDirection.Ltr,
                        ),
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(geometry.spacing.md))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(geometry.glass.hairline)
                    .background(tokens.glassBorder.copy(alpha = 0.6f)),
            )
            Spacer(Modifier.height(geometry.spacing.md))

            InfoRow(
                label = stringResource(R.string.user_display_name),
                value = account.displayName?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.user_no_name),
            )
            Spacer(Modifier.height(geometry.spacing.sm))
            InfoRow(
                label = stringResource(R.string.user_email),
                value = account.email,
                ltr = true,
            )
            Spacer(Modifier.height(geometry.spacing.sm))
            InfoRow(
                label = stringResource(R.string.user_id),
                value = account.userId,
                ltr = true,
            )
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    ltr: Boolean = false,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textTertiary,
        )
        Spacer(Modifier.height(geometry.spacing.xxs))
        Text(
            text = value,
            style = if (ltr) {
                MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = tokens.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatsCard(
    state: UserUiState,
    persian: Boolean,
    language: String,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    UserSection(
        title = stringResource(R.string.user_section_stats),
        icon = "history",
        modifier = modifier,
        tag = "user_stats",
    ) {
        // Each pair shares one height: a duration that wraps to two lines makes its row taller,
        // and the tile beside it stretches to match rather than leaving a ragged bottom edge.
        Column(verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm)) {
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                StatTile(
                    value = digits(state.totalSessions, language),
                    label = stringResource(R.string.user_stat_sessions),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                StatTile(
                    value = durationLabel(state.totalSeconds, persian),
                    label = stringResource(R.string.user_stat_time),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                StatTile(
                    value = digits(state.pagesTouched, language),
                    label = stringResource(R.string.user_stat_pages),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                StatTile(
                    value = digits(state.streakDays, language),
                    label = stringResource(R.string.user_stat_streak),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val shape = RoundedCornerShape(geometry.radius.md)
    Column(
        modifier = modifier
            .clip(shape)
            .background(tokens.glassFill)
            .border(geometry.glass.borderWidth, tokens.glassBorder, shape)
            .padding(geometry.spacing.md),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = tokens.accent,
            // A duration can be a whole sentence in Persian («۲ ساعت و ۳ دقیقه»): let it wrap
            // rather than show an ellipsis in a tile that has the height for a second line.
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(geometry.spacing.xxs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LibraryCard(
    presetsCount: Int,
    language: String,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    UserSection(
        title = stringResource(R.string.user_section_library),
        icon = "library",
        modifier = modifier,
        tag = "user_library",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .size(geometry.tiles.sm)
                    .clip(RoundedCornerShape(geometry.radius.tile))
                    .background(glass.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    name = "playlist",
                    contentDescription = null,
                    tint = tokens.accent,
                    size = geometry.icons.sm,
                )
            }
            Text(
                text = stringResource(R.string.user_presets_count),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.text,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = digits(presetsCount, language),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = tokens.accent,
            )
        }
    }
}

@Composable
private fun SessionCard(
    signingOut: Boolean,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val shape = RoundedCornerShape(geometry.radius.card)
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(enabled = !signingOut, onClick = onSignOut)
            .testTag("user_sign_out"),
        shape = shape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(geometry.spacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(geometry.tiles.sm)
                    .clip(RoundedCornerShape(geometry.radius.tile))
                    .background(tokens.danger.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                if (signingOut) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(geometry.controls.spinner),
                        strokeWidth = geometry.controls.spinnerStroke,
                        color = tokens.danger,
                    )
                } else {
                    Icon(
                        name = "logout",
                        contentDescription = null,
                        tint = tokens.danger,
                        size = geometry.icons.sm,
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.user_sign_out),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.danger,
                )
                Text(
                    text = stringResource(R.string.user_sign_out_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                )
            }
        }
    }
}

/** A glass card with a small accent-soft glyph tile and a title, matching Settings' sections. */
@Composable
private fun UserSection(
    title: String,
    icon: String,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    GlassSurface(
        modifier = modifier.fillMaxWidth().testTag(tag),
        shape = RoundedCornerShape(geometry.radius.card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(geometry.spacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(geometry.tiles.sm)
                        .clip(RoundedCornerShape(geometry.radius.tile))
                        .background(glass.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        name = icon,
                        contentDescription = null,
                        tint = tokens.accent,
                        size = geometry.icons.sm,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.text,
                )
            }
            Spacer(Modifier.height(geometry.spacing.md))
            content()
        }
    }
}

private fun digits(value: Int, language: String): String = when (language) {
    "fa" -> value.toPersianDigits()
    "ar" -> value.toArabicDigits()
    else -> value.toString()
}
