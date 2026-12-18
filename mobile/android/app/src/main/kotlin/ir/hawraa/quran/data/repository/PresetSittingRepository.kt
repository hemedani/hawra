package ir.hawraa.quran.data.repository

import ir.hawraa.quran.data.local.PresetSessionDao
import ir.hawraa.quran.data.local.PresetSessionEntity
import ir.hawraa.quran.data.local.SyncStatus
import ir.hawraa.quran.data.local.newClientId
import ir.hawraa.quran.data.preset.PresetCodec
import ir.hawraa.quran.data.sync.SyncScheduler
import ir.hawraa.quran.domain.Clock
import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetEventKind
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.preset.PresetSittingStatus
import ir.hawraa.quran.domain.preset.PresetSittingTracker
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Owns the preset sitting lifecycle and turns tracker results into Room rows.
 *
 * The state machine is pure ([PresetSittingTracker]); this class is the only place that knows
 * about the clock and the database. Two invariants matter:
 *
 *  - **at most one sitting is open**, so the state is a single field behind a [Mutex] rather
 *    than a map — a second reader of the same preset would be a different screen, not a
 *    second open row;
 *  - **an event never inserts.** [record] updates the open row's counters and timeline. That
 *    is the product rule, enforced where it cannot be bypassed.
 */
@Singleton
class PresetSittingRepository @Inject constructor(
    private val dao: PresetSessionDao,
    private val clock: Clock,
    private val syncScheduler: SyncScheduler,
) {
    private val mutex = Mutex()
    private var sitting: PresetSitting? = null

    /** The open sitting, if any — what the reader's transport controls act on. */
    val current: PresetSitting? get() = sitting

    /**
     * Closes a sitting left open by a killed process. Runs once at launch, before the reader
     * can open a new one, so an orphan is never attributed to the next listening burst.
     */
    suspend fun recoverOrphans() = mutex.withLock {
        val now = clock.nowMillis()
        dao.openSittings().forEach { orphan ->
            val domain = orphan.toDomain()
            // A killed process after a full recipe is a finished recitation, not an abandoned
            // attempt: "any teardown after a completed cycle" (D135) includes process death.
            val completedCycle = !domain.mode.isManual && domain.ayahsCompleted > 0
            val recovered = PresetSittingTracker.recover(domain)
            dao.finalize(
                clientId = recovered.clientId,
                endedAt = recovered.endedAt ?: orphan.lastEventAt,
                activeSec = recovered.activeSec,
                status = if (completedCycle) PresetSittingStatus.FINALIZED.wire else PresetSittingStatus.ABANDONED.wire,
                completed = completedCycle,
                now = now,
            )
        }
        sitting = null
    }

    /**
     * Opens a sitting for [preset] at [surah]:[ayah]. Called by the **first play**, not by the
     * reader screen appearing: opening the mushaf and scrolling is a reading session, not a
     * preset sitting.
     */
    suspend fun start(
        preset: Preset,
        surah: Int,
        ayah: Int,
        page: Int?,
        reciterKey: String?,
        speed: Float,
        reciterName: String? = null,
        conditions: PlaybackConditions = PlaybackConditions(),
    ): PresetSitting = mutex.withLock {
        val now = clock.nowMillis()
        val fresh = PresetSittingTracker.start(
            clientId = newClientId(now),
            preset = preset,
            at = now,
            surah = surah,
            ayah = ayah,
            page = page,
            reciterKey = reciterKey,
            reciterName = reciterName,
            speed = speed,
            conditions = conditions,
        )
        sitting = fresh
        dao.upsert(fresh.toEntity(now))
        fresh
    }

    /**
     * The reader's mark on a manual session (D113/D120): "I recited up to this verse".
     *
     * The open row is **closed** at the marked point and the session ends there — the bar leaves
     * with it, because a declared end is a conclusion rather than a checkpoint. Nothing is
     * reopened: continuing after a mark is a new session, started from the selection box.
     *
     * [surah]:[ayah] is the **last verse read**, which the caller resolves as the verse before the
     * one the rule crosses. Returns the closed row, or null when no manual sitting is open *or*
     * when the mark describes nothing (see [PresetSittingTracker.mark]) — a stray tap must never
     * invent history.
     */
    suspend fun markReadUpTo(surah: Int, ayah: Int, page: Int? = null): PresetSitting? =
        mutex.withLock {
            val open = sitting?.takeIf { it.isOpen && it.mode.isManual } ?: return@withLock null
            val now = clock.nowMillis()
            val marked = PresetSittingTracker.mark(open, now, surah, ayah, page)
                ?: return@withLock null
            sitting = null

            dao.finalizeMarked(
                clientId = marked.clientId,
                endedAt = marked.endedAt ?: now,
                activeSec = marked.activeSec,
                toSurah = marked.toSurah,
                toAyah = marked.toAyah,
                toPage = marked.toPage,
                now = now,
            )
            syncScheduler.requestImmediate()
            marked
        }

    /**
     * Records one transport event on the open row. Does nothing when no sitting is open — a
     * stray player callback before the first play must not create history.
     */
    suspend fun record(
        kind: PresetEventKind,
        surah: Int,
        ayah: Int,
        stepIndex: Int = 0,
        page: Int? = null,
    ) = mutex.withLock {
        val open = sitting?.takeIf { it.isOpen } ?: return@withLock

        val now = clock.nowMillis()
        val next = PresetSittingTracker.event(open, kind, now, surah, ayah, stepIndex)
            .let { if (page != null) PresetSittingTracker.withPage(it, page) else it }
        sitting = next

        dao.updateProgress(
            clientId = next.clientId,
            play = if (kind == PresetEventKind.PLAY) 1 else 0,
            pause = if (kind == PresetEventKind.PAUSE) 1 else 0,
            seek = if (kind == PresetEventKind.SEEK) 1 else 0,
            steps = if (kind == PresetEventKind.STEP) 1 else 0,
            ayahs = if (kind == PresetEventKind.AYAH) 1 else 0,
            activeSec = next.activeSec,
            lastEventAt = next.lastEventAt,
            toSurah = next.toSurah,
            toAyah = next.toAyah,
            page = page ?: next.toPage,
            eventsJson = PresetCodec.encodeEvents(next.events),
            now = now,
        )
    }

    /**
     * Closes the sitting named [clientId]. [completed] is the caller's judgement, never guessed
     * here.
     *
     * **Every teardown names its own row** (D122). `finish` used to act on "whatever is open", and
     * that was a real defect: the reader can open a *different* pattern between the moment a
     * teardown was decided and the moment this suspending call runs, and a stale caller would then
     * close — and, by the delete rule below, erase — the row that replaced it. That is how a
     * manual session's bar could vanish and its history go missing. The name is therefore not
     * optional: a mismatch is a no-op, and there is no way left to close a row you cannot name.
     * Replacing a pattern is done by closing the old row by name *before* [start] opens the new
     * one, in the same suspend sequence.
     *
     * **Only a completed cycle is history** (D121): a sitting closed unfinished is *deleted*, not
     * archived. The row exists from the first play so events have somewhere to land, but a run the
     * reader abandoned half way is not a shorter recitation — it is no recitation, and filing it
     * would put a row in history for every attempt. A manual session ends either with a mark (which
     * closes it completed, in [markReadUpTo]) or here, with nothing to show.
     */
    suspend fun finish(completed: Boolean, clientId: String) = mutex.withLock {
        val open = sitting?.takeIf { it.isOpen && it.clientId == clientId } ?: return@withLock
        sitting = null

        val now = clock.nowMillis()
        if (!completed) {
            dao.delete(open.clientId)
            return@withLock
        }
        val closed = PresetSittingTracker.finalize(open, now, completed = true)
        dao.finalize(
            clientId = closed.clientId,
            endedAt = closed.endedAt ?: now,
            activeSec = closed.activeSec,
            status = closed.status.wire,
            completed = closed.completed,
            now = now,
        )
        // A sitting is history now; ask for a push immediately. The periodic worker is the
        // safety net if this one fails.
        syncScheduler.requestImmediate()
    }

    /**
     * Removes one history row the reader asked to forget.
     *
     * The row becomes a local **tombstone** rather than vanishing: a pull from the server would
     * otherwise bring it straight back on the next sync. The sync engine sends
     * `presetSession/delete` for the tombstone and only then drops the row for good.
     */
    suspend fun delete(clientId: String) = mutex.withLock {
        if (sitting?.clientId == clientId) sitting = null
        dao.markDeleted(clientId, clock.nowMillis())
        syncScheduler.requestImmediate()
    }

    /** Newest sittings first, for the History screen. */
    fun observeHistory(): Flow<List<PresetSitting>> =
        dao.observeHistory().map { rows -> rows.map { it.toDomain() } }

    fun observeCount(): Flow<Int> = dao.observeCount()

    suspend fun recent(limit: Int): List<PresetSitting> = dao.recent(limit).map { it.toDomain() }

    // ---- row mapping ----------------------------------------------------------

    private fun PresetSitting.toEntity(now: Long): PresetSessionEntity = PresetSessionEntity(
        clientId = clientId,
        presetClientId = presetClientId,
        presetName = presetName,
        startedAt = startedAt,
        endedAt = endedAt,
        activeSec = activeSec,
        fromSurah = fromSurah,
        fromAyah = fromAyah,
        toSurah = toSurah,
        toAyah = toAyah,
        fromPage = fromPage,
        toPage = toPage,
        ayahsCompleted = ayahsCompleted,
        stepsCompleted = stepsCompleted,
        playCount = playCount,
        pauseCount = pauseCount,
        seekCount = seekCount,
        lastEventAt = lastEventAt,
        status = status.wire,
        reciterKey = reciterKey,
        reciterName = reciterName,
        speed = speed,
        mode = mode.wire,
        ambientTone = conditions.ambientTone,
        ambientLevel = conditions.ambientLevel,
        volume = conditions.volume,
        enhancerEnabled = conditions.enhancerEnabled,
        enhancerBoostDb = conditions.enhancerBoostDb,
        enhancerBassDb = conditions.enhancerBassDb,
        enhancerTrebleDb = conditions.enhancerTrebleDb,
        completed = completed,
        markedManually = markedManually,
        eventsJson = PresetCodec.encodeEvents(events),
        syncStatus = SyncStatus.PENDING.key,
        createdAt = now,
        updatedAt = now,
    )

    /**
     * `running` is false on read: it describes a live sitting, and a row loaded from disk is
     * by definition not playing. `recover`/`finish` only use it to decide whether the final
     * interval bills, which for a persisted row is always "no".
     */
    private fun PresetSessionEntity.toDomain(): PresetSitting = PresetSitting(
        clientId = clientId,
        presetClientId = presetClientId,
        presetName = presetName,
        startedAt = startedAt,
        endedAt = endedAt,
        activeSec = activeSec,
        fromSurah = fromSurah,
        fromAyah = fromAyah,
        toSurah = toSurah,
        toAyah = toAyah,
        fromPage = fromPage,
        toPage = toPage,
        ayahsCompleted = ayahsCompleted,
        stepsCompleted = stepsCompleted,
        playCount = playCount,
        pauseCount = pauseCount,
        seekCount = seekCount,
        lastEventAt = lastEventAt,
        status = PresetSittingStatus.fromWire(status),
        reciterKey = reciterKey,
        reciterName = reciterName,
        speed = speed,
        running = false,
        mode = PresetMode.fromWire(mode),
        conditions = PlaybackConditions.sanitized(
            ambientTone = ambientTone,
            ambientLevel = ambientLevel,
            volume = volume,
            enhancerEnabled = enhancerEnabled,
            enhancerBoostDb = enhancerBoostDb,
            enhancerBassDb = enhancerBassDb,
            enhancerTrebleDb = enhancerTrebleDb,
        ),
        completed = completed,
        markedManually = markedManually,
        events = PresetCodec.eventsOf(eventsJson),
    )
}
