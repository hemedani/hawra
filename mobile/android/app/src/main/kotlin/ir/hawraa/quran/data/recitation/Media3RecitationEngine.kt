package ir.hawraa.quran.data.recitation

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.hawraa.quran.data.audio.PlaybackEffects
import ir.hawraa.quran.domain.recitation.AudioOrigin
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import ir.hawraa.quran.domain.recitation.RecitationTrack
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Media3/ExoPlayer playback of verse-by-verse recitation.
 *
 * **Stream, don't download** (decision D12): every ayah is fetched on demand through a
 * [CacheDataSource] backed by a size-capped [SimpleCache], so an ayah played once is
 * replayed from disk and a whole page listened to twice costs one page of data. A
 * separate "download this page" flow is not needed for the five-page reader and would
 * have to solve storage management for 6236 files.
 *
 * **One queue = one page.** The queue is a list of one-item media sources, so the
 * current item index *is* the current ayah: follow-along highlighting is driven by
 * `onMediaItemTransition`, never by a position poll. That is also why [PlaybackState]
 * has no position field.
 *
 * All methods must be called from the main thread — ExoPlayer is single-threaded by
 * contract, and the only caller is the reader's ViewModel.
 */
@Singleton
@UnstableApi
class Media3RecitationEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cache: SimpleCache,
    private val effects: PlaybackEffects,
) : RecitationEngine {

    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var player: ExoPlayer? = null

    /**
     * The queue the player was last given, where in it it stood, and how far into that item it got.
     *
     * The engine is a `@Singleton`; the player is not. [release] frees the player when the screen
     * that owns playback goes away, while the dock's row and the caller's queue outlive that moment.
     * A bare [play] on a released engine would then build an **empty** player: no sound, no error,
     * no state change — a transport button that looks dead until the process is killed. Remembering
     * what was armed is what lets the next tap put the queue back.
     *
     * [clear] drops it (an intentional stop must not come back); [release] deliberately keeps it.
     */
    private var armedTracks: List<RecitationTrack> = emptyList()
    private var armedIndex: Int = 0
    private var armedPositionMs: Long = 0L

    /**
     * The URL each track is *currently* being played from, keyed by [RecitationTrack.key].
     *
     * Plan 06's fail-over rewrites a queue entry's URI in place when a load fails, and that decision
     * has to survive everything the engine does afterwards: a screen rotation re-arms from
     * [armedTracks], a Bluetooth drop re-arms from [arm], a `release()` keeps the queue precisely so
     * the next play continues. If the re-arm rebuilt the item from the original `track.url`, the app
     * would retry the dead origin forever and never settle on the archive that works.
     *
     * Cleared with the queue, never per verse: a verse that succeeded from a fallback stays on it.
     */
    private val servedUrls = mutableMapOf<String, String>()

    /** How many alternates each track has already burned through, so a chain terminates. */
    private val fallbackCursors = mutableMapOf<String, Int>()

    /** Resolves the URI to hand the player: the URL that worked, else the track's own. */
    private fun urlFor(track: RecitationTrack): String = servedUrls[track.key] ?: track.url

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            syncEffects()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val index = player?.currentMediaItemIndex ?: -1
            if (index < 0) return
            _state.update { it.copy(index = index, ended = false, failed = false) }
            syncEffects()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> _state.update { it.copy(buffering = true) }
                Player.STATE_READY -> _state.update { it.copy(buffering = false, failed = false) }
                Player.STATE_ENDED -> _state.update {
                    it.copy(ended = true, isPlaying = false, buffering = false)
                }

                else -> Unit
            }
            syncEffects()
        }

        override fun onPlayerError(error: PlaybackException) {
            // Plan 06: a load failure is not the end of the verse, it is the end of *this origin* for
            // this verse. Trying the archive that still has it is what keeps the reader listening when
            // the backend is down, and it costs nothing when the backend is fine — the first URL
            // succeeds and no alternate is ever touched.
            if (failOverCurrentItem(error)) return
            // Exhausted (or never had a chain): surfaced as state, not thrown. A dropped connection
            // must not crash the reader, and pressing play again is a legitimate retry.
            _state.update { it.copy(failed = true, buffering = false, isPlaying = false) }
            syncEffects()
        }
    }

    /**
     * Reads through the disk cache first, then the network. `FLAG_IGNORE_CACHE_ON_ERROR`
     * matters on a device with a corrupted cache: playback degrades to streaming instead
     * of failing outright.
     */
    private val cacheDataSourceFactory: CacheDataSource.Factory by lazy {
        CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(
                DefaultHttpDataSource.Factory()
                    .setUserAgent(USER_AGENT)
                    .setConnectTimeoutMs(CONNECT_TIMEOUT_MS)
                    .setReadTimeoutMs(READ_TIMEOUT_MS)
                    .setAllowCrossProtocolRedirects(true),
            )
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /**
     * The media source factory: cache-then-network for streamed audio, direct disk reads for
     * downloaded verses.
     *
     * A downloaded ayah arrives as a `file://` URI (the local audio index prefers it over the
     * network). [SchemeRoutingDataSourceFactory] sends those to `FileDataSource`; without it the
     * HTTP loader would receive a file path and every kept verse would die with
     * `ERROR_CODE_IO_UNSPECIFIED`.
     */
    private val mediaSourceFactory: DefaultMediaSourceFactory by lazy {
        DefaultMediaSourceFactory(SchemeRoutingDataSourceFactory(cacheDataSourceFactory))
    }

    private fun ensurePlayer(): ExoPlayer = player ?: ExoPlayer.Builder(context)
        .setMediaSourceFactory(mediaSourceFactory)
        // Speech, not music: this is what makes the system duck instead of mixing when
        // a notification arrives, and it is what the recitation should sound like.
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build(),
            /* handleAudioFocus = */ true,
        )
        // Pause when headphones are unplugged rather than blasting the speaker.
        .setHandleAudioBecomingNoisy(true)
        .build()
        .also { created ->
            created.addListener(listener)
            player = created
            applyRepeat(created)
            created.setPlaybackSpeed(_state.value.speed.value)
            effects.bind(created, created.audioSessionId)
        }

    /** Drops every fail-over decision: a new queue is a new set of chances. */
    private fun resetFallbacks() {
        servedUrls.clear()
        fallbackCursors.clear()
    }

    override fun setQueue(tracks: List<RecitationTrack>, startIndex: Int, playWhenReady: Boolean) {
        if (tracks.isEmpty()) {
            clear()
            return
        }
        // A new queue is a new voice, and [RecitationTrack.key] is only `surah:ayah` — so without this
        // a fallback discovered while listening to Husary would be replayed as the primary URL for the
        // same verse under Minshawi. [arm] must NOT clear it: that is also the self-heal path after a
        // Bluetooth drop, and forgetting a working archive there would send playback back to the one
        // that just failed.
        resetFallbacks()
        arm(tracks, startIndex, 0L, playWhenReady)
    }

    /**
     * Loads [tracks] onto the player and remembers them as the armed queue.
     *
     * The single place the media is handed over, so a first play and a self-healed replay cannot
     * drift apart. [startPositionMs] matters only for a whole-juz file, where the item index alone
     * does not say where the listener was.
     */
    private fun arm(
        tracks: List<RecitationTrack>,
        startIndex: Int,
        startPositionMs: Long,
        playWhenReady: Boolean,
    ) {
        val target = startIndex.coerceIn(0, tracks.lastIndex)
        val exo = ensurePlayer()
        exo.setMediaItems(
            tracks.map { track ->
                MediaItem.Builder()
                    .setUri(urlFor(track))
                    .setMediaId(track.key)
                    .build()
            },
            target,
            startPositionMs,
        )
        exo.playWhenReady = playWhenReady
        // Prepare explicitly. `setMediaItems` + `playWhenReady = true` is documented to
        // auto-prepare, and on Media3 1.11.1 it reports STATE_BUFFERING synchronously — but
        // the internal thread then sits idle and the source is never loaded: nothing plays
        // and nothing errors. A real `prepare()` is the one call that demonstrably works;
        // calling it after the items are set is harmless when auto-prepare does fire.
        exo.prepare()
        armedTracks = tracks
        armedIndex = target
        armedPositionMs = startPositionMs
        // The audio session is only allocated once the player is prepared; bind again now so the
        // enhancer can attach to the real session rather than the unset id of a fresh player.
        effects.bind(exo, exo.audioSessionId)
        _state.update {
            it.copy(
                queueSize = tracks.size,
                index = target,
                ended = false,
                failed = false,
                isPlaying = playWhenReady,
                origin = AudioOrigin.of(urlFor(tracks[target])),
            )
        }
        syncEffects()
    }

    override fun play() {
        val exo = player
        if (exo != null && exo.mediaItemCount > 0) {
            exo.play()
            return
        }
        // No player, or a player with nothing loaded: the singleton outlived the screen that owned
        // it. Re-arm the queue it was last given, at the verse and position it stood on, instead of
        // starting an empty player that plays nothing and never reports an error.
        val tracks = armedTracks
        if (tracks.isEmpty()) {
            ensurePlayer().play()
            return
        }
        val index = _state.value.index.takeIf { it in tracks.indices } ?: armedIndex
        arm(tracks, index, armedPositionMs, playWhenReady = true)
    }

    override fun pause() {
        val exo = player ?: return
        // A juz file resumes where it stopped, so the position is worth keeping across the pause
        // that a dropped Bluetooth connection or a backgrounded screen leaves behind.
        rememberPosition(exo)
        exo.pause()
    }

    override fun seekToIndex(index: Int, play: Boolean) {
        val tracks = armedTracks
        if (index !in tracks.indices) return
        val exo = player
        if (exo == null) {
            // Same recovery as play(): the queue is known, only the player is gone.
            arm(tracks, index, 0L, play)
            return
        }
        exo.seekToDefaultPosition(index)
        exo.playWhenReady = play
        armedIndex = index
        armedPositionMs = 0L
        _state.update { it.copy(index = index, ended = false, failed = false) }
    }

    override fun seekToPosition(positionMs: Long) {
        val safe = positionMs.coerceAtLeast(0L)
        // Recorded even when there is no player: a scrub on a released engine sets where the next
        // play lands rather than vanishing into a no-op.
        armedPositionMs = safe
        player?.seekTo(safe)
    }

    override fun setSpeed(speed: PlaybackSpeed) {
        player?.setPlaybackSpeed(speed.value)
        _state.update { it.copy(speed = speed) }
    }

    override fun setRepeatAyah(repeat: Boolean) {
        _state.update { it.copy(repeatAyah = repeat) }
        player?.let(::applyRepeat)
    }

    override fun clear() {
        val exo = player
        exo?.let {
            it.stop()
            it.clearMediaItems()
        }
        // An intentional stop stays stopped: nothing is left behind for a later tap to resurrect.
        armedTracks = emptyList()
        armedIndex = 0
        armedPositionMs = 0L
        resetFallbacks()
        _state.update {
            PlaybackState(speed = it.speed, repeatAyah = it.repeatAyah)
        }
        effects.releaseTransport()
    }

    override fun release() {
        player?.let { exo ->
            rememberPosition(exo)
            exo.removeListener(listener)
            exo.release()
        }
        player = null
        effects.unbind()
        // The armed queue survives on purpose — this frees the player, not the reader's place in
        // the recitation. Speed and repeat survive for the same reason: a re-arm must not silently
        // drop a listener back to 1×.
        _state.update { PlaybackState(speed = it.speed, repeatAyah = it.repeatAyah) }
    }

    /**
     * Swaps the failing item onto the next origin in its chain and resumes.
     *
     * Returns `true` when something was tried, so the caller leaves the failure unpublished.
     *
     * Deliberately narrow:
     * - **Only IO errors fall over.** A `ERROR_CODE_BEHIND_LIVE_WINDOW` or a decoder fault is not a
     *   missing file, and re-fetching the same bytes from another host would fail identically while
     *   burning the queue's one chance.
     * - **Restarts the verse at zero.** A fallback file is a different recording with a different
     *   length; seeking into it by the old offset would start mid-word or past the end.
     * - **Remembers the winner.** [servedUrls] is what a later re-arm reads, so the queue settles on
     *   the archive that worked instead of discovering it again on every page turn.
     */
    private fun failOverCurrentItem(error: PlaybackException): Boolean {
        val exo = player ?: return false
        if (!error.errorCodeName.startsWith("ERROR_CODE_IO")) return false
        val index = exo.currentMediaItemIndex
        val track = armedTracks.getOrNull(index) ?: return false
        val tried = fallbackCursors[track.key] ?: 0
        val next = track.alternates.getOrNull(tried) ?: return false

        fallbackCursors[track.key] = tried + 1
        servedUrls[track.key] = next
        exo.replaceMediaItem(
            index,
            MediaItem.Builder().setUri(next).setMediaId(track.key).build(),
        )
        // A fresh source has its own timeline; the old position belongs to a file that never loaded.
        exo.seekTo(index, 0L)
        armedPositionMs = 0L
        exo.prepare()
        _state.update {
            it.copy(
                origin = AudioOrigin.of(next),
                failed = false,
                buffering = true,
                isPlaying = exo.playWhenReady,
            )
        }
        return true
    }

    /** Keeps the enhancer and the ambient bed following the transport, including buffering. */
    private fun syncEffects() {
        effects.syncPlayback(_state.value.sounding)
    }

    /** Keeps the current item position for a later [arm], which is what a resume restores from. */
    private fun rememberPosition(exo: ExoPlayer) {
        if (exo.mediaItemCount == 0) return
        val position = exo.currentPosition
        if (position > 0) armedPositionMs = position
    }

    private fun applyRepeat(exo: ExoPlayer) {
        exo.repeatMode = if (_state.value.repeatAyah) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
    }

    // Reads the player directly, so they must run on the main thread — which is exactly where the
    // player's progress ticker lives (a leaf composable). `0` when there is no player.
    override fun currentPositionMs(): Long = player?.currentPosition ?: 0L

    override fun currentDurationMs(): Long {
        val duration = player?.duration ?: 0L
        // ExoPlayer reports C.TIME_UNSET (a huge negative) until the media is prepared.
        return if (duration > 0) duration else 0L
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 20_000
        const val USER_AGENT = "Hawraa/1.0 (Android)"
    }
}
