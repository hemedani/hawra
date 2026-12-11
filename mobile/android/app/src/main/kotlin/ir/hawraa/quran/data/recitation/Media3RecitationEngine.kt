package ir.hawraa.quran.data.recitation

import android.content.Context
import android.os.SystemClock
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
import ir.hawraa.quran.core.AudioTrace
import ir.hawraa.quran.data.audio.PlaybackEffects
import ir.hawraa.quran.di.ApplicationScope
import ir.hawraa.quran.domain.download.LocalAudioRepair
import ir.hawraa.quran.domain.download.LocalAudioSource
import ir.hawraa.quran.domain.recitation.AudioOrigin
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import ir.hawraa.quran.domain.recitation.RecitationTrack
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Media3/ExoPlayer playback of verse-by-verse recitation.
 *
 * **Disk first, stream only when there is no file.** This supersedes D12's "stream, don't download":
 * once the app actually keeps what it plays (plans 07/08), a queue that trusts the URL it was built
 * with is wrong within seconds. Every track therefore carries the voice it belongs to
 * ([RecitationTrack.reciterKey]/[RecitationTrack.style]), and the engine asks [LocalAudioSource] for
 * a `file://` URL *each time it is about to open a track* — when a queue is armed, when the run
 * moves on, and when the reader jumps. A queue is built once from a snapshot of what was on disk at
 * that moment, but a download lands seconds later; a URL frozen at build time would make the reader
 * stream a file they already have, which is exactly the "why is it downloading this again" they feel.
 *
 * Streaming is still the last resort, not a first choice: an ayah with no local copy is fetched
 * through a [CacheDataSource] backed by a size-capped [SimpleCache], so even that costs one fetch.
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
    private val audio: LocalAudioSource,
    private val repair: LocalAudioRepair,
    @ApplicationScope private val scope: CoroutineScope,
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

    /**
     * Hosts that have just failed, and when to believe in them again.
     *
     * Without this, "the backend is down" costs one failed connection **per verse**: every track
     * starts at the mirror, waits for it to refuse, and only then falls back — so a reader who is
     * deliberately running without a server pays the timeout 286 times in one surah, and hears
     * silence for the first several seconds of each verse. A dead origin is a fact about the
     * session, not about the verse, so it is remembered once and skipped until it has had time to
     * come back.
     */
    private val deadHosts = mutableMapOf<String, Long>()

    /**
     * Files that failed to decode in this session, so nothing re-adopts them while the deletion
     * that follows the failure is still in flight.
     */
    private val discarded = mutableSetOf<String>()

    /**
     * The URL to hand the player for [track], decided **now** rather than when the queue was built.
     *
     * Order, and each step exists for a reason:
     *
     *  1. **The file on disk.** The reader's promise is "downloaded once, then played from storage",
     *     so a local copy always wins — over the URL the queue was built with and over a fallback
     *     that happened to work earlier.
     *  2. **The origin that last worked** ([servedUrls]). Plan 06 rewrites a failing entry onto an
     *     archive; forgetting that on the next re-arm would send playback back to the dead origin.
     *  3. **The track's own URL**, which is the streaming source the queue resolved when it was made.
     *  4. **The first alternate on a host that is not known to be down** — which is what a queue
     *     built while the backend was reachable needs once it is not.
     *
     * A track with a blank [RecitationTrack.reciterKey] is already final (a preset handed an
     * absolute path, a downloads-screen row) and is never re-resolved.
     */
    private fun urlFor(track: RecitationTrack): String {
        localUrlFor(track)?.let { return it }
        servedUrls[track.key]?.let { if (isAlive(it)) return it }
        if (isAlive(track.url)) return track.url
        return track.alternates.firstOrNull(::isAlive) ?: track.url
    }

    /** `file://…` when this verse (or its juz) is on disk, else `null`. */
    private fun localUrlFor(track: RecitationTrack): String? {
        if (track.reciterKey.isBlank()) return null
        val index = audio.current()
        val path = if (track.juz != null) {
            index.findJuz(track.reciterKey, track.style, track.juz)
        } else {
            index.find(track.reciterKey, track.style, track.surah, track.ayah)
        }
        if (path != null && path in discarded) return null
        return path?.let { FILE_SCHEME + it }
    }

    /** The host of [url], or `null` for a local file or something unparseable. */
    private fun hostOf(url: String): String? {
        if (url.startsWith(FILE_SCHEME)) return null
        return runCatching { URI(url).host }.getOrNull()?.lowercase()?.ifBlank { null }
    }

    /** Whether [url]'s host is worth trying, i.e. it has not failed within [DEAD_ORIGIN_TTL_MS]. */
    internal fun isAlive(url: String): Boolean {
        val host = hostOf(url) ?: return true
        val until = deadHosts[host] ?: return true
        return SystemClock.elapsedRealtime() >= until
    }

    /** Remembers that [url]'s host is not answering, so the next verse does not wait for it again. */
    internal fun markOriginDown(url: String) {
        val host = hostOf(url) ?: return
        if (!isAlive(url)) return
        deadHosts[host] = SystemClock.elapsedRealtime() + DEAD_ORIGIN_TTL_MS
        AudioTrace.problem("origin down: $host (skipped for ${DEAD_ORIGIN_TTL_MS / 1000}s)")
    }

    /**
     * The URI the player currently holds for [index].
     *
     * The queue's decision, made visible: the dock reports only *what kind* of origin is sounding,
     * which is enough for the reader and not enough to tell "the archive" from "the wrong archive".
     */
    internal fun resolvedUrl(index: Int): String? {
        val exo = player ?: return null
        if (index !in 0 until exo.mediaItemCount) return null
        return exo.getMediaItemAt(index).localConfiguration?.uri?.toString()
    }

    private fun isCurrentLocal(): Boolean {
        val index = player?.currentMediaItemIndex ?: -1
        return resolvedUrl(index)?.startsWith(FILE_SCHEME) == true
    }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            // A transient focus duck leaves playWhenReady true (Media3 resumes on focus gain);
            // a real pause or a permanent loss clears it. That is the whole distinction the
            // history ledger needs, and it is the platform's own verdict rather than a guess.
            val ducked = !isPlaying && player?.playWhenReady == true && _state.value.isPlaying
            _state.update { it.copy(isPlaying = isPlaying, ducked = ducked) }
            effects.setAmbientActive(isPlaying)
            syncEffects()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val index = player?.currentMediaItemIndex ?: -1
            if (index < 0) return
            // Report where the verse now sounding is *actually* being served from. It used to be set
            // only when a queue was armed, so a run that fell back on verse 3 still told the reader
            // "our server" for verse 9 — the one thing the dock's honesty rule exists to prevent.
            // A null item is a playlist reset, which says nothing about the origin: keep the last one.
            val uri = mediaItem?.localConfiguration?.uri?.toString()
            val origin = uri?.let(AudioOrigin::of)
            _state.update {
                it.copy(
                    index = index,
                    ended = false,
                    failed = false,
                    buffering = if (uri?.startsWith(FILE_SCHEME) == true) false else it.buffering,
                    origin = origin ?: it.origin,
                )
            }
            // A download can land while the run is playing. Take it for the verses still ahead, so
            // the queue settles onto disk without touching the one that is already sounding.
            adoptLocalFiles(from = index)
            syncEffects()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    val buffering = !isCurrentLocal()
                    _state.update { it.copy(buffering = buffering) }
                    // Loading is still the same run: the bed must not hear an open phase as a pause.
                    effects.setAmbientActive(true)
                }
                Player.STATE_READY -> _state.update { it.copy(buffering = false, failed = false) }
                Player.STATE_ENDED -> {
                    _state.update {
                        it.copy(ended = true, isPlaying = false, buffering = false)
                    }
                    effects.setAmbientActive(false)
                }

                else -> Unit
            }
            syncEffects()
        }

        override fun onPlayerError(error: PlaybackException) {
            val index = player?.currentMediaItemIndex ?: -1
            val track = armedTracks.getOrNull(index)
            val current = if (index >= 0) {
                player?.getMediaItemAt(index)?.localConfiguration?.uri?.toString()
            } else {
                null
            }
            AudioTrace.problem(
                "load failed ${track?.key ?: "?"} from ${current ?: "?"}: ${error.errorCodeName}",
            )

            // A file on disk that will not decode is not a network problem — it is a bad file, and
            // it will fail identically on every later attempt, across restarts, because the index
            // keeps preferring it over the network. Throw it away and take the stream for this verse.
            if (track != null && current != null && current.startsWith(FILE_SCHEME) && isBadFileError(error)) {
                if (recoverFromBadFile(track, index, current)) return
            }
            // Plan 06: a load failure is not the end of the verse, it is the end of *this origin* for
            // this verse. Trying the archive that still has it is what keeps the reader listening when
            // the backend is down, and it costs nothing when the backend is fine — the first URL
            // succeeds and no alternate is ever touched.
            if (failOverCurrentItem(error)) return
            // Exhausted (or never had a chain): surfaced as state, not thrown. A dropped connection
            // must not crash the reader, and pressing play again is a legitimate retry.
            _state.update { it.copy(failed = true, buffering = false, isPlaying = false) }
            effects.setAmbientActive(false)
            syncEffects()
        }
    }

    /**
     * Whether [error] means "these bytes are unusable" rather than "this host is unavailable".
     *
     * Both kinds are recoverable here, but differently: a bad *file* has to be deleted before the
     * verse can be streamed, while a bad *origin* is simply skipped. Decoder and audio-track errors
     * are deliberately excluded — they say something about the device, not about the file, and
     * deleting a perfectly good verse because a headset glitched is not a repair.
     */
    private fun isBadFileError(error: PlaybackException): Boolean =
        error.errorCodeName.startsWith("ERROR_CODE_IO") ||
            error.errorCodeName.startsWith("ERROR_CODE_PARSING")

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

    /**
     * The player the foreground media session wraps, created on first play.
     *
     * The engine keeps owning the instance — the queue, fail-over decisions and effects all live
     * here — while the service borrows it to build the session. It is never released from the
     * reader screen: [release] is called only by the service's `onDestroy`.
     */
    fun activePlayer(): ExoPlayer = ensurePlayer()

    private fun ensurePlayer(): ExoPlayer = player ?: ExoPlayer.Builder(context)
        .setWakeMode(C.WAKE_MODE_LOCAL)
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

    /**
     * Drops every per-queue fail-over decision: a new queue is a new set of chances.
     *
     * Deliberately not everything the engine remembers. [deadHosts] outlives a queue because a
     * server that is down is down for the session, not for this surah — clearing it here would put
     * the reader back to one refused connection per verse. [discarded] outlives it for the opposite
     * reason: a file that was deleted must not be adopted again by the next queue.
     */
    private fun resetFallbacks() {
        servedUrls.clear()
        fallbackCursors.clear()
    }

    /**
     * Rewrites items at and after [from] onto their local files where one has appeared since the
     * queue was armed.
     *
     * [includeFrom] is what keeps a jump safe: seeking to a verse may replace *that* verse, because
     * it has not started yet. Playing must not — replacing a sounding media item restarts it, and a
     * verse that restarts mid-word is worse than one that finishes from the network. Everything
     * ahead is always fair game; that is where the saving is, because a queue is one press of play
     * long.
     */
    private fun adoptLocalFiles(from: Int, includeFrom: Boolean = false) {
        val exo = player ?: return
        val first = if (includeFrom) 0 else 1
        for (offset in first..LOOKAHEAD) {
            val index = from + offset
            if (index >= exo.mediaItemCount) break
            val track = armedTracks.getOrNull(index) ?: break
            val local = localUrlFor(track) ?: continue
            val current = exo.getMediaItemAt(index).localConfiguration?.uri?.toString()
            if (current == local) continue
            exo.replaceMediaItem(
                index,
                MediaItem.Builder().setUri(local).setMediaId(track.key).build(),
            )
        }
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
        val urls = tracks.map(::urlFor)
        val startUri = urls[target]
        val exo = ensurePlayer()
        exo.setMediaItems(
            tracks.mapIndexed { index, track ->
                MediaItem.Builder()
                    .setUri(urls[index])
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
                ducked = false,
                // Network tracks are opening; local `file://` tracks are already on the device and
                // open within frames without showing a loading spinner (D74).
                buffering = playWhenReady && !startUri.startsWith(FILE_SCHEME),
                origin = AudioOrigin.of(startUri),
            )
        }
        effects.setAmbientActive(playWhenReady)
        syncEffects()
    }

    override fun play() {
        val exo = player
        if (exo != null && exo.mediaItemCount > 0) {
            // Resuming is also a chance to notice that a download landed while the run was paused.
            adoptLocalFiles(from = exo.currentMediaItemIndex)
            retryIfFailed(exo)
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

    /**
     * Pressing play after a load failure is a **retry**, and ExoPlayer will not do one by itself.
     *
     * A player that failed a load sits in `STATE_IDLE`: `play()` on it is a documented no-op, so the
     * tap produced no sound, no spinner and no error — the reader pressed it again, and again. The
     * same applies to a queue that ended in silence. Two things are needed: `prepare()` to rebuild
     * the source, and forgetting the session's origin verdicts, because the reader pressing play is
     * exactly the moment they may have just turned the connection back on.
     *
     * Deliberately only on a *failed* player: a healthy pause must not re-decide which archive is
     * serving it, or every resume would go back to the mirror that has already been given up on.
     */
    private fun retryIfFailed(exo: ExoPlayer) {
        val failed = _state.value.failed || exo.playbackState == Player.STATE_IDLE
        if (!failed) return
        deadHosts.clear()
        fallbackCursors.clear()
        servedUrls.clear()
        exo.prepare()
        _state.update { it.copy(failed = false, buffering = !isCurrentLocal()) }
        AudioTrace.event("retry: the reader pressed play on a failed run")
    }

    override fun pause() {
        val exo = player ?: return
        // A juz file resumes where it stopped, so the position is worth keeping across the pause
        // that a dropped Bluetooth connection or a backgrounded screen leaves behind.
        rememberPosition(exo)
        effects.setAmbientActive(false)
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
        // Jumping forward is the other moment the queue can be stale: the verse being jumped to may
        // have been downloaded since the queue was armed, and it has not started yet.
        adoptLocalFiles(from = index, includeFrom = true)
        // Report what the jump actually landed on, for the same reason `arm` does: the dock names a
        // backup source only when one served the audio, and a downloaded verse must not be called one.
        val landed = exo.getMediaItemAt(index).localConfiguration?.uri?.toString()
        _state.update {
            it.copy(
                index = index,
                ended = false,
                failed = false,
                buffering = if (landed?.startsWith(FILE_SCHEME) == true) false else it.buffering,
                origin = landed?.let(AudioOrigin::of) ?: it.origin,
            )
        }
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
     * Deletes a file that will not decode and plays this verse from the network instead.
     *
     * The verse is left sounding from the stream *now*, and the deletion runs beside it: waiting for
     * a database write before making a sound would put the repair on the critical path for a file
     * that is already useless. [discarded] closes the gap in the meantime, so a re-arm that lands
     * between the failure and the deletion cannot pick the bad file again.
     *
     * Returns `false` when there is nowhere else to go — then the caller publishes the failure,
     * which is honest: the verse really cannot be played.
     */
    private fun recoverFromBadFile(track: RecitationTrack, index: Int, fileUri: String): Boolean {
        val exo = player ?: return false

        // The file is broken whether or not there is somewhere else to go, so it goes either way:
        // leaving it would keep it winning over the network on the next attempt.
        val path = fileUri.removePrefix(FILE_SCHEME)
        discarded += path
        scope.launch { repair.discard(path) }

        val next = listOf(track.url)
            .plus(track.alternates)
            .firstOrNull { it != fileUri && isAlive(it) }
            ?: return false

        servedUrls[track.key] = next
        exo.replaceMediaItem(index, MediaItem.Builder().setUri(next).setMediaId(track.key).build())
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
        AudioTrace.event("repaired ${track.key}: dropped the file, streaming instead")
        return true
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
     * - **Skips origins already known to be down**, and marks the one that just failed. This is what
     *   turns "the backend is offline" from a per-verse timeout into a single decision.
     */
    private fun failOverCurrentItem(error: PlaybackException): Boolean {
        val exo = player ?: return false
        if (!error.errorCodeName.startsWith("ERROR_CODE_IO")) return false
        val index = exo.currentMediaItemIndex
        if (index < 0) return false
        val track = armedTracks.getOrNull(index) ?: return false
        exo.getMediaItemAt(index).localConfiguration?.uri?.toString()?.let(::markOriginDown)

        val tried = fallbackCursors[track.key] ?: 0
        val next = track.alternates.drop(tried).firstOrNull(::isAlive) ?: return false

        fallbackCursors[track.key] = track.alternates.indexOf(next) + 1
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
        AudioTrace.event("failover ${track.key} -> ${hostOf(next) ?: next}")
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

        /** How far ahead a queue re-checks the disk. Three verses is a page's worth of slack. */
        const val LOOKAHEAD = 3

        /**
         * How long a host that just failed is skipped before it is tried again.
         *
         * Long enough to cover a surah's worth of verses without re-testing a server the reader
         * knows is off, short enough that starting the backend mid-session does not require
         * restarting the app.
         */
        const val DEAD_ORIGIN_TTL_MS = 5 * 60 * 1000L

        const val FILE_SCHEME = "file://"
    }
}
