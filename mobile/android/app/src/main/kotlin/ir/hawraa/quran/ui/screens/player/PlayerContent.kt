package ir.hawraa.quran.ui.screens.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.sp
import ir.hawraa.quran.R
import ir.hawraa.quran.domain.audio.isEnhancerActive
import ir.hawraa.quran.domain.quran.PlayUntilScope
import ir.hawraa.quran.domain.quran.toPersianDigits
import ir.hawraa.quran.ui.appLocale
import ir.hawraa.quran.ui.components.BubbleButton
import ir.hawraa.quran.ui.components.GlassChip
import ir.hawraa.quran.ui.components.GlassElevation
import ir.hawraa.quran.ui.components.GlassSurface
import ir.hawraa.quran.ui.components.ICON_GLYPHS
import ir.hawraa.quran.ui.components.Icon
import ir.hawraa.quran.ui.components.player.LevelSliderRow
import ir.hawraa.quran.ui.components.player.PlaybackStatusLine
import ir.hawraa.quran.ui.components.player.PlayerChipRow
import ir.hawraa.quran.ui.components.player.Scrubber
import ir.hawraa.quran.ui.components.player.TransportControls
import ir.hawraa.quran.ui.quran.AyahOrnament
import ir.hawraa.quran.ui.quran.QuranText
import ir.hawraa.quran.ui.quran.quranLineHeight
import ir.hawraa.quran.ui.recitation.NowPlayingStore
import ir.hawraa.quran.ui.recitation.PlayerUi
import ir.hawraa.quran.ui.recitation.PlayerVerse
import ir.hawraa.quran.ui.recitation.labelRes
import ir.hawraa.quran.ui.theme.Estedad
import ir.hawraa.quran.ui.theme.OceanSwellEasing
import ir.hawraa.quran.ui.theme.LocalGlassColors
import ir.hawraa.quran.ui.theme.LocalHawraaGeometry
import ir.hawraa.quran.ui.theme.LocalQuranColors
import ir.hawraa.quran.ui.theme.useMotionEnabled
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay

/**
 * The full-screen player's content (`docs/DESIGN.md` §10.12).
 *
 * The header names only the surah (or juz); the reading surface below it carries the
 * sounding verse and its translation. Everything that changes the sound — volume, the
 * ambient bed, the tone curve, the recitation pattern and where the run stops — lives
 * below the transport, so the eye reaches the verse first and the controls after.
 *
 * The two colour families stay separated: the verse sits on the opaque reading surface
 * ([LocalQuranColors]), never on glass. The chrome around it is glass.
 *
 * The player is **stateless** about playback: every fact comes from [ui], every command goes
 * through [store]. Position is pulled by a leaf ticker, so a tick recomposes only the
 * scrubber and never the title, the chips or the sheet around it.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun PlayerContent(
    ui: PlayerUi,
    store: NowPlayingStore,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** Retained for the dock↔player morph; the player no longer draws a hero tile. */
    heroTileAlpha: Float = 1f,
    /** Retained for the dock↔player morph; the player no longer draws a hero tile. */
    onHeroTilePositioned: ((LayoutCoordinates) -> Unit)? = null,
    /** Downward delta the body could not scroll, in px. */
    onPullDown: (Float) -> Unit = {},
    /** The pull gesture ended with release velocity in px/s (`0f` on a slow lift). */
    onPullEnd: (Float) -> Unit = {},
    /** True while the sheet has been pulled partway down from its resting height. */
    isPulled: () -> Boolean = { false },
) {
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    val persian = LocalConfiguration.current.appLocale().language == "fa"
    var showEnhancer by remember { mutableStateOf(false) }
    var showTone by remember { mutableStateOf(false) }
    var zen by remember { mutableStateOf(false) }
    val motion = useMotionEnabled()

    val identity = if (persian) ui.identityNumber.toPersianDigits() else ui.identityNumber.toString()
    val reciter = if (persian) ui.reciterNameFa else ui.reciterNameEn
    val title = if (ui.juzNumber != null) {
        stringResource(R.string.dock_juz_title, identity)
    } else {
        if (persian) ui.titleFa else ui.titleEn
    }
    // Plan 06: name the archive only when the audio is NOT coming from this project's own server or the
    // device. A fallback is worth saying out loud — it credits a third party for what the reader hears.
    val originNote = ui.origin?.takeIf { it.isFallback }
        ?.let { stringResource(it.labelRes(), reciter) }

    // The pull has to end even when the finger leaves without a fling. Watching the pointer
    // stream in the initial pass — before any child can consume it — gives a slow lift a home
    // without stealing the scroll, the scrubber or a button press.
    val pullDown by rememberUpdatedState(onPullDown)
    val pullEnd by rememberUpdatedState(onPullEnd)
    val pulled by rememberUpdatedState(isPulled)
    val headerDragState = rememberDraggableState { dy ->
        if (dy > 0f || pulled()) pullDown(dy)
    }
    val bodyScroll = rememberScrollState()
    val pullConnection = remember(bodyScroll) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f && pulled()) {
                    pullDown(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y > 0f && bodyScroll.value <= 0) {
                    pullDown(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pulled()) {
                    pullEnd(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (pulled()) pullEnd(available.y)
                return Velocity.Zero
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(glass.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.isNotEmpty() && event.changes.none { it.pressed }) {
                            if (pulled()) pullEnd(0f)
                        }
                    }
                }
            }
            .testTag("player"),
    ) {
        val chromeEnter = if (motion) fadeIn(tween(220)) else EnterTransition.None
        val chromeExit = if (motion) {
            fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 14 }
        } else {
            ExitTransition.None
        }
        val headerExit = if (motion) {
            fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 12 }
        } else {
            ExitTransition.None
        }
        val zenEnter = if (motion) {
            fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 12 }
        } else {
            EnterTransition.None
        }
        val zenExit = if (motion) fadeOut(tween(140)) else ExitTransition.None

        AnimatedVisibility(
            visible = !zen,
            enter = chromeEnter,
            exit = headerExit,
        ) {
            PlayerHeader(
                title = title,
                onClose = onClose,
                dragState = headerDragState,
                onDragStopped = { velocity -> if (pulled()) pullEnd(velocity) },
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (zen) {
                        Modifier
                    } else {
                        Modifier.nestedScroll(pullConnection).verticalScroll(bodyScroll)
                    },
                )
                .padding(horizontal = geometry.spacing.xl)
                .padding(bottom = if (zen) geometry.spacing.md else geometry.spacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(
                if (zen) geometry.spacing.md else geometry.spacing.lg,
            ),
        ) {
            AnimatedVisibility(visible = zen, enter = zenEnter, exit = zenExit) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("close"),
                        contentDescription = stringResource(R.string.player_zen_exit),
                        onClick = { zen = false },
                        size = geometry.controls.lg,
                        iconSize = geometry.icons.md,
                        modifier = Modifier.testTag("player-zen-close"),
                    )
                }
            }

            // The verse and its translation come first: this is a reading surface, not a
            // control panel. In zen mode this one card takes the space the chrome gives back.
            ui.featuredVerse?.let { verse ->
                FeaturedVerseCard(
                    verse = verse,
                    fontSizeSp = ui.fontSizeSp,
                    persian = persian,
                    zen = zen,
                    onEnterZen = { zen = true },
                    modifier = if (zen) Modifier.weight(1f, fill = true) else Modifier,
                )
            }

            ScrubberSection(
                store = store,
                isPlaying = ui.isPlaying,
                waiting = ui.busy,
                waveSeed = identity,
            )

            AnimatedVisibility(visible = !zen, enter = chromeEnter, exit = chromeExit) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(geometry.spacing.lg),
                ) {
                    PlaybackStatusLine(
                        waiting = ui.busy,
                        error = if (ui.failed) stringResource(R.string.recitation_failed) else null,
                    )

                    if (originNote != null) {
                        Text(
                            text = originNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    TransportControls(
                        isPlaying = ui.isPlaying,
                        waiting = ui.busy,
                        onToggle = store::toggle,
                        onNext = store::next,
                        onPrevious = store::previous,
                    )

                    // The sound controls: volume, then the ambient bed under the recitation.
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
                    ) {
                        LevelSliderRow(
                            label = stringResource(R.string.player_volume),
                            value = ui.volume,
                            onChange = store::setVolume,
                            icon = "volume",
                        )
                        // The row names the bed actually sounding — "Forest", not the category —
                        // and its whole header opens the picker.
                        LevelSliderRow(
                            label = toneName(ui.ambientToneId),
                            value = ui.ambientLevel,
                            onChange = store::setAmbientLevel,
                            icon = "music",
                            valueLabel = if (ui.ambientLevel == 0) {
                                stringResource(R.string.audio_off)
                            } else {
                                "${ui.ambientLevel}%"
                            },
                            onLabelClick = { showTone = true },
                            modifier = Modifier.testTag("player-ambient-row"),
                        )
                    }

                    PlayerOptions(
                        ui = ui,
                        store = store,
                        persian = persian,
                        onEnhance = { showEnhancer = true },
                    )
                }
            }
        }
    }

    if (showEnhancer) {
        AudioEnhancerSheet(
            settings = ui.enhancer,
            available = ui.enhancerAvailable,
            unavailableReason = ui.enhancerReason,
            onUpdate = { enabled, boost, bass, treble ->
                store.setEnhancer(enabled, boost, bass, treble)
            },
            onDismiss = { showEnhancer = false },
        )
    }

    if (showTone) {
        AmbientToneSheet(
            toneId = ui.ambientToneId,
            level = ui.ambientLevel,
            onSelect = store::setAmbientTone,
            onLevel = store::setAmbientLevel,
            onDismiss = { showTone = false },
        )
    }
}

/**
 * The header: close on the start edge and the surah (or juz) name centred.
 *
 * The player names one thing at the top. The reciter, preset and origin already appear
 * where they matter — beside the transport and the reading surface — so repeating them
 * here would push the name off-centre for no information.
 */
@Composable
private fun PlayerHeader(
    title: String,
    onClose: () -> Unit,
    dragState: DraggableState,
    onDragStopped: suspend CoroutineScope.(Float) -> Unit,
) {
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .draggable(
                orientation = Orientation.Vertical,
                state = dragState,
                onDragStopped = onDragStopped,
            )
            .padding(horizontal = geometry.spacing.lg, vertical = geometry.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            BubbleButton(
                icon = ICON_GLYPHS.getValue("close"),
                contentDescription = stringResource(R.string.player_close),
                onClick = onClose,
                size = geometry.controls.lg,
                iconSize = geometry.icons.md,
                modifier = Modifier.testTag("player-close"),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = glass.text,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(2f),
        )
        // An empty counterweight keeps the name truly centred against the close bubble.
        Box(Modifier.weight(1f))
    }
}

/**
 * The featured verse on the opaque reading surface. Glass frames it; the verse itself never sits
 * on glass (DESIGN §16). The translation is separated by the mushaf's own hairline.
 *
 * The card is the one thing zen mode keeps. Its frame animates its own size — both when a new
 * verse arrives and when the chrome gives the screen back — and the text inside one surface
 * gives way to the next instead of cutting.
 */
@Composable
private fun FeaturedVerseCard(
    verse: PlayerVerse,
    fontSizeSp: Int,
    persian: Boolean,
    zen: Boolean = false,
    onEnterZen: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val quran = LocalQuranColors.current
    val geometry = LocalHawraaGeometry.current
    val motion = useMotionEnabled()
    val contentKey = Triple(verse.surah, verse.ayah, verse.translation)
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (motion) {
                    Modifier.animateContentSize(
                        animationSpec = tween(durationMillis = 360, easing = OceanSwellEasing),
                    )
                } else {
                    Modifier
                },
            ),
        shape = RoundedCornerShape(geometry.radius.xl),
        strong = true,
        elevation = GlassElevation.Panel,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (zen) Modifier.fillMaxSize() else Modifier)
                .background(quran.page)
                .padding(geometry.spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (zen) Arrangement.Center else Arrangement.Top,
        ) {
            AnimatedVisibility(
                visible = !zen,
                enter = if (motion) fadeIn(tween(200)) else EnterTransition.None,
                exit = if (motion) fadeOut(tween(140)) else ExitTransition.None,
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    BubbleButton(
                        icon = ICON_GLYPHS.getValue("zen"),
                        contentDescription = stringResource(R.string.player_zen_enter),
                        onClick = onEnterZen,
                        size = geometry.controls.sm,
                        iconSize = geometry.icons.xs,
                        modifier = Modifier.testTag("player-zen-enter"),
                    )
                }
            }
            AnimatedContent(
                targetState = contentKey,
                transitionSpec = {
                    if (!motion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val enter = fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 16 }
                        val exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 16 }
                        ContentTransform(enter, exit, sizeTransform = SizeTransform(clip = false))
                    }
                },
                label = "featuredVerse",
            ) { key ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AyahOrnament(number = key.second, highlight = quran.accent)
                    Spacer(Modifier.height(geometry.spacing.md))
                    QuranText(
                        text = verse.arabic,
                        letterColor = quran.letter,
                        diacriticColor = quran.diacritic,
                        fontSize = fontSizeSp.sp,
                        lineHeight = quranLineHeight(fontSizeSp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!verse.translation.isNullOrBlank()) {
                        Spacer(Modifier.height(geometry.spacing.lg))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(geometry.glass.hairline)
                                .background(quran.hairline),
                        )
                        Spacer(Modifier.height(geometry.spacing.md))
                        val name = if (persian) verse.translationNameFa else verse.translationNameEn
                        if (!name.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(geometry.spacing.xs),
                            ) {
                                Icon(
                                    name = "translationName",
                                    contentDescription = stringResource(R.string.player_translation_name),
                                    tint = quran.translation,
                                    size = geometry.icons.sm,
                                )
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = Estedad),
                                    color = quran.translation,
                                )
                            }
                            Spacer(Modifier.height(geometry.spacing.xs))
                        }
                        Text(
                            text = verse.translation,
                            style = MaterialTheme.typography.bodyLarge,
                            color = quran.translation,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The scrubber and its position ticker.
 *
 * This is its own composable so the once-a-second position read recomposes only this leaf, never
 * the title or the controls. The initial read happens during composition, exactly as the
 * reader's old player did, so the first frame already shows the real position.
 */
@Composable
private fun ScrubberSection(
    store: NowPlayingStore,
    isPlaying: Boolean,
    waiting: Boolean,
    waveSeed: String,
) {
    var position by remember(store) { mutableStateOf(store.positionProvider()) }
    LaunchedEffect(store) {
        while (true) {
            delay(POSITION_TICK_MS)
            position = store.positionProvider()
        }
    }
    Scrubber(
        positionSec = position.first / 1_000,
        durationSec = position.second / 1_000,
        isPlaying = isPlaying,
        waiting = waiting,
        waveSeed = waveSeed,
        // [Scrubber] already reports milliseconds (see `scrubberSeekMs`), and the store
        // takes milliseconds — no conversion belongs at this seam.
        onSeek = { positionMs -> store.seek(positionMs.toLong()) },
    )
}

/** The chips that can act: speed, download, the tone curve, patterns and stop-at. */
@Composable
private fun PlayerOptions(
    ui: PlayerUi,
    store: NowPlayingStore,
    persian: Boolean,
    onEnhance: () -> Unit,
) {
    val glass = LocalGlassColors.current
    val geometry = LocalHawraaGeometry.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(geometry.spacing.sm),
    ) {
        PlayerChipRow {
            GlassChip(
                label = ui.speed.label(persian),
                selected = ui.speed.value != 1f,
                description = stringResource(R.string.recitation_speed),
                onClick = store::cycleSpeed,
                modifier = Modifier.testTag("player-speed"),
            )
        }
        // Two short rows, not one long one: the action pills stay legible at large text sizes.
        PlayerChipRow {
            GlassChip(
                label = stringResource(R.string.player_enhancer_short),
                selected = isEnhancerActive(ui.enhancer),
                onClick = onEnhance,
                icon = "enhancer",
                modifier = Modifier.testTag("player-enhance"),
            )
            if (ui.downloadablePage != null) {
                GlassChip(
                    label = stringResource(R.string.player_download_page),
                    selected = false,
                    onClick = store::download,
                    modifier = Modifier.testTag("player-download"),
                )
            }
        }

        // "Plain" is only meaningful when there is a preset to leave; an empty preset list would
        // leave one chip that does nothing, which the player must never show.
        if (ui.presets.isNotEmpty()) {
            SectionLabel(stringResource(R.string.preset_section))
            PlayerChipRow {
                GlassChip(
                    label = stringResource(R.string.preset_plain),
                    selected = ui.presetNameFa == null,
                    onClick = store::exitPreset,
                    modifier = Modifier.testTag("player-preset-plain"),
                )
                ui.presets.forEach { preset ->
                    GlassChip(
                        label = preset.nameFa,
                        selected = ui.presetNameFa == preset.nameFa,
                        onClick = { store.playPreset(preset.clientId) },
                        modifier = Modifier.testTag("player-preset-${preset.clientId}"),
                    )
                }
            }
        }

        // A whole-juz file cannot be trimmed to a verse boundary, so the control is absent
        // rather than disabled: an offered action that cannot act is worse than none.
        if (ui.juzNumber == null) {
            SectionLabel(stringResource(R.string.dock_play_until))
            PlayerChipRow {
                PlayUntilScope.entries.forEach { scope ->
                    GlassChip(
                        label = playUntilLabel(scope),
                        selected = false,
                        onClick = { store.playUntil(scope) },
                        modifier = Modifier.testTag("player-until-${scope.name.lowercase()}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = LocalGlassColors.current.textTertiary,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun playUntilLabel(scope: PlayUntilScope): String = when (scope) {
    PlayUntilScope.PAGE -> stringResource(R.string.dock_play_until_page)
    PlayUntilScope.SURAH -> stringResource(R.string.dock_play_until_surah)
    PlayUntilScope.RUB -> stringResource(R.string.dock_play_until_rub)
    PlayUntilScope.HIZB -> stringResource(R.string.dock_play_until_hizb)
    PlayUntilScope.JUZ -> stringResource(R.string.dock_play_until_juz)
}

private const val POSITION_TICK_MS = 500L
