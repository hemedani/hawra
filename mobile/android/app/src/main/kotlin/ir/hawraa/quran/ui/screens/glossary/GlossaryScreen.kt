package ir.hawraa.quran.ui.screens.glossary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ir.hawraa.quran.R
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.GlassHeader
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.LocalShellInsets
import ir.hawraa.quran.ui.components.ScreenFrame
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalHawraaTokens
import ir.hawraa.quran.ui.theme.OceanCascade
import ir.hawraa.quran.ui.theme.oceanEntrance

/**
 * The glossary's destination, opened from the last row on Home.
 *
 * It says **«به‌زودی»** and nothing else, which is the whole design: the Guide's unfinished topics
 * behave the same way, and the rule behind both is that a button may promise a page but a page may
 * not pretend to have content. When the glossary is written it replaces this body; the route, the
 * header and the way in stay exactly as they are.
 *
 * The card is a `GlassSurface`, not a `FrostedSurface`. Frost is for chrome and for Home's cards,
 * which sit over the live sea and sample a backdrop that holds **only** the sea; a pushed page's
 * body *is* a backdrop source (`ScreenFrame`), so a frosted pane in here would sample the layer it
 * is being recorded into — the D53 cycle, which is a native stack overflow rather than a bad look.
 * Body cards use the shell's ordinary glass, exactly like History and Settings.
 */
@Composable
fun GlossaryScreen(onBack: () -> Unit) {
    val geometry = LocalHawraaGeometry.current
    val shellInsets = LocalShellInsets.current

    ScreenFrame(
        header = { headerModifier ->
            GlassHeader(
                modifier = headerModifier,
                title = stringResource(R.string.home_glossary),
                overline = stringResource(R.string.home_glossary_hint),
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = geometry.spacing.xl,
                        end = geometry.spacing.xl,
                        top = topInset,
                        bottom = shellInsets.bottom,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                ComingSoonCard(modifier = Modifier.oceanEntrance(0))
            }
        }
    }
}

@Composable
private fun ComingSoonCard(modifier: Modifier = Modifier) {
    val geometry = LocalHawraaGeometry.current
    val tokens = LocalHawraaTokens.current
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(geometry.radius.card)

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = geometry.maxContentWidth)
            .testTag("glossary-coming-soon"),
        shape = shape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(geometry.tiles.lg)
                    .clip(RoundedCornerShape(geometry.radius.tile))
                    .background(glass.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    name = "glossary",
                    contentDescription = null,
                    tint = tokens.accent,
                    size = geometry.icons.lg,
                )
            }
            Spacer(Modifier.height(geometry.spacing.md))
            Text(
                text = stringResource(R.string.glossary_coming_soon),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = tokens.text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(geometry.spacing.sm))
            Text(
                text = stringResource(R.string.glossary_coming_soon_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
