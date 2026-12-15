package ir.hawraa.quran.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry

/**
 * Wraps a screen with the floating [GlassHeader] and optional [subHeader] (e.g. a
 * floating tab-chip row) and tells the body the total top padding those chrome layers
 * occupy. [header], [subHeader] and [overlay] all live as siblings **outside** the
 * [backdropSource] body, so glass drawn in any of them samples the page and never itself.
 *
 * That exclusion is the whole reason [overlay] exists: a frosted pane that is a *descendant* of
 * the backdrop source would composite a copy of the source that already contains it, and the pane
 * would blur its own previous frame into a halo behind itself. Anything that must look like the
 * header or the dock — the selection action box, say — has to be drawn here instead of inside the
 * scroll body.
 *
 * The body is a backdrop source at `zIndex = 1f`; outside the shell ([LocalBackdrop] is
 * null) it simply draws its content.
 */
@Composable
fun ScreenFrame(
    modifier: Modifier = Modifier,
    header: @Composable (Modifier) -> Unit,
    subHeader: (@Composable () -> Unit)? = null,
    /** Above the body and the header, outside the body's backdrop source. */
    overlay: (@Composable BoxScope.(topInset: Dp) -> Unit)? = null,
    content: @Composable (topInset: Dp) -> Unit,
) {
    val geo = LocalHawraaGeometry.current
    val density = LocalDensity.current
    val backdrop = LocalBackdrop.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var headerHeight by remember {
        mutableStateOf(statusTop + geo.header.minHeight + geo.header.margin * 2)
    }
    var subHeaderHeight by remember { mutableStateOf(geo.spacing.none) }
    val contentTopInset = if (subHeader != null) {
        headerHeight + geo.spacing.xs + subHeaderHeight + geo.spacing.sm
    } else {
        headerHeight
    }

    Box(modifier.fillMaxSize()) {
        // The recorded backdrop is the body; the header and sub-header panes above
        // sample it. The shell's modal blur lives on an ancestor of this node, never on it.
        Box(
            Modifier
                .fillMaxSize()
                .backdropSource(backdrop, zIndex = 1f),
        ) {
            content(contentTopInset)
        }
        // The periodic support ask slides **out from beneath the header** and back **under** it
        // (plan 24). It is mounted BEFORE the header below, so the header paints **on top** — the ask
        // tucks under the capsule rather than covering it. It is a sibling outside the body's backdrop
        // source, so its frost samples the page and never itself. The reveal line is raised by the
        // header's corner radius above the capsule's bottom edge (`headerHeight − margin − radius.xl`)
        // and everything above it is clipped, so the card's flat top corners hide behind the header's
        // straight sides and only its body shows below — while the banner's own top padding keeps the
        // first text line at the capsule's bottom, never hidden. It overlays the body rather than
        // growing [contentTopInset]: a dismissible ask must not reflow the page (D3). Absent outside
        // the shell.
        Box(
            Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(top = headerHeight - geo.header.margin - geo.radius.xl)
                .clipToBounds(),
        ) {
            SupportToastHost()
        }
        header(
            Modifier
                .align(Alignment.TopCenter)
                .onGloballyPositioned { coords ->
                    if (coords.size.height > 0) {
                        headerHeight = with(density) { coords.size.height.toDp() }
                    }
                },
        )
        if (subHeader != null) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(top = headerHeight + geo.spacing.xs)
                    .onGloballyPositioned { coords ->
                        if (coords.size.height > 0) {
                            val measured = with(density) { coords.size.height.toDp() }
                            if (subHeaderHeight != measured) subHeaderHeight = measured
                        }
                    },
            ) {
                subHeader()
            }
        }
        overlay?.invoke(this, contentTopInset)
    }
}
