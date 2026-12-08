package ir.hawraa.quran.data.download

import ir.hawraa.quran.data.local.DoneVerseRow
import ir.hawraa.quran.data.local.DownloadBatch
import ir.hawraa.quran.data.local.DownloadDao
import ir.hawraa.quran.data.local.DownloadEntity
import ir.hawraa.quran.data.local.DownloadState
import ir.hawraa.quran.data.local.EditionHolding
import ir.hawraa.quran.data.media.MediaCatalogueClient
import ir.hawraa.quran.data.media.MediaCatalogueRepository
import ir.hawraa.quran.data.quran.RecitationRepository
import ir.hawraa.quran.core.AudioTrace
import ir.hawraa.quran.di.ApplicationScope
import ir.hawraa.quran.di.AudioRoot
import ir.hawraa.quran.di.ServerUrl
import ir.hawraa.quran.domain.Clock
import ir.hawraa.quran.domain.download.DownloadManifest
import ir.hawraa.quran.domain.download.AyahOrigin
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.download.EditionGranularity
import ir.hawraa.quran.domain.download.EditionInfo
import ir.hawraa.quran.domain.download.LocalAudioEntry
import ir.hawraa.quran.domain.download.LocalAudioIndex
import ir.hawraa.quran.domain.download.LocalAudioRepair
import ir.hawraa.quran.domain.download.LocalAudioSource
import ir.hawraa.quran.domain.download.LocalJuzFile
import ir.hawraa.quran.domain.media.MediaEdition
import ir.hawraa.quran.domain.recitation.AyahNumbering
import ir.hawraa.quran.domain.recitation.AyahUrl
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** What a request actually did, so the UI can say "already have 284 of 286". */
data class DownloadRequest(
    val manifest: DownloadManifest,
    val total: Int,
    val alreadyDone: Int,
    val queued: Int,
) {
    val nothingToDo: Boolean get() = queued == 0
}

/** How one pass over the queue went. */
data class DownloadRun(
    val completed: Int,
    val failed: Int,
    /** Files still queued when the pass stopped — non-zero means "run me again". */
    val remaining: Int,
) {
    val hasWorkLeft: Boolean get() = remaining > 0
    val allSucceeded: Boolean get() = failed == 0
}

/**
 * Owns the `downloads` table and the audio files on disk. Nothing else touches either.
 *
 * The shape of the feature follows from one fact: the Quran is 6236 files. That rules out
 * "download in one call and report progress" and forces a **persisted queue** — one row per
 * file, written before any bytes move. Every property below is a consequence:
 *
 *  - **Interruption costs one file.** The queue is in SQLite, so a killed worker, a reboot or
 *    a flight-mode switch resumes from the next `queued` row. Rows are `downloading` while in
 *    flight and are re-picked if a run dies, because the state is a hint, not a lock.
 *  - **Re-requesting is a no-op.** Rows are keyed `(editionKey, fileKey)` and inserted with
 *    `IGNORE`, so asking for surah 2 twice downloads it once.
 *  - **Failure is per file.** A dead URL marks one row `failed` and the run continues; the
 *    batch as a whole is never abandoned because of one ayah.
 *  - **The index is a snapshot, not a query.** Playback asks "is this ayah on disk?" on the
 *    main thread while building a queue, so [index] is rebuilt from `done` rows after each run
 *    and at launch instead of being read from the database per ayah.
 */
@Singleton
class DownloadManager @Inject constructor(
    private val dao: DownloadDao,
    private val catalogueClient: DownloadCatalogueClient,
    private val mediaClient: MediaCatalogueClient,
    private val catalogue: RecitationCatalogueRepository,
    private val bundled: RecitationRepository,
    private val mediaCatalogue: MediaCatalogueRepository,
    private val fetcher: FileFetcher,
    @AudioRoot private val audioRoot: File,
    @ServerUrl private val serverUrl: String,
    private val clock: Clock,
    private val scheduler: DownloadScheduler,
    @ApplicationScope private val scope: CoroutineScope,
) : LocalAudioSource, LocalAudioRepair {

    private val _index = MutableStateFlow(LocalAudioIndex.EMPTY)

    /** What playback consults. Updated after every run and at launch. */
    val index: StateFlow<LocalAudioIndex> = _index.asStateFlow()

    /**
     * Serialises passes. The worker and [pump] are two independent callers of [runPending], and two
     * passes at once would claim the same `queued` row and write the same file from two threads.
     */
    private val passMutex = Mutex()

    override fun current(): LocalAudioIndex = _index.value

    fun observeBatches(): Flow<List<DownloadBatch>> = dao.observeBatches()

    fun observeTotalBytes(): Flow<Long> = dao.observeTotalBytes()

    fun observePending(): Flow<Int> = dao.observePendingCount()

    /** Per-edition holdings, for the voice list's "what do I already have from this reciter" line. */
    fun observeHoldings(): Flow<List<EditionHolding>> = dao.observeEditionHoldings()

    /** The verses of one edition on disk, as a live coverage source for the range grid. */
    fun observeDoneVerses(editionKey: String): Flow<List<DoneVerseRow>> = dao.observeDoneVerses(editionKey)

    /**
     * Bytes the device has left where the audio actually lands.
     *
     * `File.getUsableSpace()` answers 0 for a path that does not exist yet, which is exactly the
     * state of a fresh install's audio directory — so the walk climbs to the nearest real ancestor
     * rather than reporting an alarming "۰ باقی‌مانده". Zero therefore means genuinely unknown.
     */
    fun freeBytes(): Long {
        var directory: File? = audioRoot
        while (directory != null) {
            val usable = directory.usableSpace
            if (usable > 0L) return usable
            directory = directory.parentFile
        }
        return 0L
    }

    /**
     * Asks the server what this edition/scope needs and queues it.
     *
     * The manifest is fetched **before** anything is written: an edition that is not verified,
     * a scope with no ayahs, or a malformed range must fail as one clear error rather than as
     * a queue of rows that will each fail on their own.
     */
    suspend fun request(edition: EditionInfo, scope: DownloadScope): Result<DownloadRequest> {
        if (!edition.isDownloadable) {
            return Result.failure(IllegalStateException("edition ${edition.key} is not verified"))
        }
        // The server's manifest wins whenever it answers: it is the only source of the measured
        // `bytes`, and it is what the (editionKey, fileKey) primary key was designed around.
        // LocalManifestFactory runs **only** when that call fails — a dead backend, a dropped
        // connection, a timeout — which is the case where the app would otherwise refuse to queue
        // audio the reader explicitly asked to keep. See plan 06 and the header of that file for why
        // duplicating the layout is acceptable, and what this loses by doing it.
        val manifest = manifestFor(
            scope = scope,
            remote = { catalogueClient.manifest(edition.key, edition.reciterKey, scope) },
            local = { LocalManifestFactory.build(edition, scope, serverUrl) },
        ).getOrElse { return Result.failure(it) }
        if (manifest.isEmpty) {
            return Result.failure(IllegalStateException("manifest for ${scope.scopeKey} is empty"))
        }

        return Result.success(enqueue(manifest, scope))
    }

    /**
     * Queues a spoken translation/tafsir download (plan 08 AD32).
     *
     * The manifest comes from `mediaEdition/getDownloadManifest`, with the same offline fallback as
     * recitation; the media edition is its own "reciter" in the table, so `reciterKey = media.key`.
     * The rest of the engine — dedupe, retry, per-file failure — is unchanged, which is the whole
     * point of reusing it.
     */
    suspend fun requestMedia(media: MediaEdition, scope: DownloadScope): Result<DownloadRequest> {
        if (!media.isVerified) {
            return Result.failure(IllegalStateException("media ${media.key} is not verified"))
        }
        val manifest = manifestFor(
            scope = scope,
            remote = { mediaClient.manifest(media, scope) },
            local = { LocalManifestFactory.buildForMedia(media, scope, serverUrl) },
        ).getOrElse { return Result.failure(it) }
        if (manifest.isEmpty) {
            return Result.failure(IllegalStateException("manifest for ${scope.scopeKey} is empty"))
        }

        return Result.success(enqueue(manifest, scope))
    }

    /**
     * The manifest, from the server if it answers **in time**, else built locally.
     *
     * "In time" is the whole point. The HTTP client has no request timeout configured, so a backend
     * that is off — or a LAN address with no route — costs a full connect timeout on *every* request,
     * and this call sits in front of the download the reader just triggered. Offline, that meant the
     * queue row appeared ten seconds after the tap, the fetch that follows failed long after anyone
     * was still looking, and the "could not save" message arrived when the verse was already over.
     *
     * Bounding it makes the offline decision immediate: the local manifest is a faithful description
     * of the same files (it is what plan 06 ships precisely for this case), so the only thing a slow
     * server loses is the measured byte count — and the fetch still validates what it gets.
     */
    private suspend fun manifestFor(
        scope: DownloadScope,
        remote: suspend () -> Result<DownloadManifest>,
        local: () -> DownloadManifest?,
    ): Result<DownloadManifest> {
        val answered = withTimeoutOrNull(MANIFEST_BUDGET_MS) { remote() }
        if (answered != null && answered.isSuccess) return answered
        local()?.let { return Result.success(it) }
        // Nothing local to fall back on: report what the server said, or that it never said anything.
        return answered ?: Result.failure(IOException("no manifest for ${scope.scopeKey} in time"))
    }

    /** Writes the manifest's rows, re-queues any prior failures and asks the worker to run. */
    private suspend fun enqueue(manifest: DownloadManifest, scope: DownloadScope): DownloadRequest {
        val now = clock.nowMillis()
        dao.insertIfAbsent(downloadRowsFor(manifest, scope, now))
        // A file that failed last time is retryable by definition: asking for the scope again
        // is the retry gesture, so it must not need a separate button.
        dao.requeueFailed(manifest.editionKey, scope.scopeKey, now)

        val stored = dao.forBatch(scope.scopeKey, manifest.editionKey)
        val done = stored.count { it.state == DownloadState.DONE.key }
        val queued = stored.count { it.state != DownloadState.DONE.key }

        scheduler.requestDownload()
        // …and start it *now*. WorkManager is the durable half — it survives process death and
        // honours the network constraint — but it is also scheduled, batched and backed off by the
        // system, and a verse somebody is waiting to hear cannot wait for that. `pump` runs one pass
        // in this process immediately, so "press play" means "start fetching", not "ask the system
        // to consider fetching". Whichever runs first wins; the pass mutex makes the other a no-op.
        pump()
        return DownloadRequest(
            manifest = manifest,
            total = stored.size,
            alreadyDone = done,
            queued = queued,
        )
    }

    /**
     * Runs one download pass in this process, right now, without waiting for WorkManager.
     *
     * This is the answer to "once an error happens, nothing downloads any more". WorkManager holds
     * one unique chain with an exponential backoff and a `CONNECTED` constraint: after a run that
     * failed while offline, the next request can sit behind minutes of backoff, and a request made
     * while offline is only *enqueued*. Neither is wrong for a bulk download of 6236 files; both are
     * wrong for the single verse the reader just pressed play on.
     *
     * Single-flight through [passMutex]: a pass already in progress will pick up whatever was just
     * queued at its next chunk (verse-sized rows are claimed first), so a second pass would only
     * contend with it.
     */
    fun pump() {
        if (passMutex.isLocked) return
        scope.launch {
            runCatching { runPending(maxFiles = PUMP_FILES) }
                .onFailure { AudioTrace.problem("pump pass failed: ${it.message}") }
        }
    }

    /** Whether anything in [scope] failed last time — i.e. whether asking again is a retry. */
    suspend fun hasFailed(editionKey: String, scopeKey: String): Boolean =
        dao.failedCount(editionKey, scopeKey) > 0

    /** Puts a batch's failed files back in the queue and asks for another run. */
    suspend fun retry(batch: DownloadBatch) {
        dao.requeueFailed(batch.editionKey, batch.scopeKey, clock.nowMillis())
        scheduler.requestDownload()
    }

    /**
     * Restarts a queue that a process death or a dead connection left half-done.
     *
     * WorkManager's own retry covers a worker that returned `retry`; this covers the case where
     * the process was killed and the work was never enqueued again. Cheap enough to run at every
     * launch: one count query, and nothing is scheduled when the queue is empty.
     */
    suspend fun resumeIfPending() {
        if (dao.pendingCount() > 0) scheduler.requestDownload()
    }

    /** Deletes a batch: its files first, then its rows, so a crash cannot orphan bytes. */
    suspend fun delete(batch: DownloadBatch) {
        dao.forBatch(batch.scopeKey, batch.editionKey).forEach { row ->
            val file = File(audioRoot, row.relativePath)
            file.delete()
            File(file.path + PART_SUFFIX).delete()
        }
        dao.deleteBatch(batch.scopeKey, batch.editionKey)
        refreshIndex()
    }

    /**
     * Works through the queue, one file at a time, until it is empty or [maxFiles] have been
     * fetched in this pass.
     *
     * The cap exists because a whole-Quran request is 6236 files: a worker that tried to do
     * them all in one execution would be killed by the system halfway with no progress
     * reported. Stopping at a boundary and letting the caller ask again is the difference
     * between a queue that resumes and one that restarts.
     */
    suspend fun runPending(
        maxFiles: Int = MAX_FILES_PER_PASS,
        onProgress: suspend (fetched: Int, total: Int) -> Unit = { _, _ -> },
    ): DownloadRun = passMutex.withLock {
        val total = dao.pendingCount()
        var completed = 0
        var failed = 0

        while (completed + failed < maxFiles) {
            val chunk = dao.nextQueued(CHUNK)
            if (chunk.isEmpty()) break
            val before = completed
            var chunkFailures = 0
            for (row in chunk) {
                if (completed + failed >= maxFiles) break
                val outcome = fetchOne(row)
                if (outcome) {
                    completed++
                } else {
                    failed++
                    chunkFailures++
                }
                onProgress(completed + failed, total)
            }
            // Publish what has landed after every chunk, not only at the end of the pass. The index
            // is what playback reads to decide "disk or network", and a pass can run for minutes;
            // refreshing once at the end meant the verse the reader was waiting for stayed invisible
            // to the player for the whole time it took to fetch 240 other files.
            refreshIndex()
            // A chunk in which *nothing* arrived is not bad luck, it is a verdict on the network.
            // Without this the pass burns through every remaining row — three origins, each with its
            // own connect and read timeout — so "the connection dropped" turns into minutes of a
            // worker that looks alive and fetches nothing, and every later request queues behind it.
            if (completed == before && chunkFailures >= GIVE_UP_AFTER) {
                AudioTrace.problem("pass stopped after $chunkFailures failures with nothing fetched")
                break
            }
        }

        // Only rebuild when this pass actually moved something. The index is a full scan of the
        // `done` rows, and a pass over an empty queue (the common case: a pump fired by a play for
        // a verse that is already on disk) has nothing to publish.
        if (completed + failed > 0) refreshIndex()
        DownloadRun(completed, failed, dao.pendingCount())
    }

    /** Returns true when the file is now on disk. */
    private suspend fun fetchOne(row: DownloadEntity): Boolean {
        val now = clock.nowMillis()
        dao.setState(row.editionKey, row.fileKey, DownloadState.DOWNLOADING.key, null, now)
        return try {
            val target = File(audioRoot, row.relativePath)
            val bytes = fetchFromAnywhere(row, target)

            // The server measured this file, so "it arrived" is not the same as "it is
            // complete". A chunked response declares no length, which makes a connection
            // dropped mid-file look exactly like a finished download; the only way to tell is
            // to compare against the size that was promised. Deleting on mismatch matters as
            // much as the check — leaving a truncated file on disk would let the next attempt
            // resume from the wrong offset and keep the wrong length forever.
            val problem = sizeMismatch(row.expectedBytes, bytes)
            if (problem != null) {
                target.delete()
                throw IOException(problem)
            }

            dao.markDone(row.editionKey, row.fileKey, bytes, clock.nowMillis())
            true
        } catch (cancelled: CancellationException) {
            // The worker was stopped: hand the row back rather than leaving it `downloading`.
            dao.setState(row.editionKey, row.fileKey, DownloadState.QUEUED.key, null, clock.nowMillis())
            throw cancelled
        } catch (error: Throwable) {
            val message = error.message ?: error::class.java.simpleName
            dao.setState(
                row.editionKey,
                row.fileKey,
                DownloadState.FAILED.key,
                message.take(MAX_ERROR_CHARS),
                clock.nowMillis(),
            )
            false
        }
    }

    /**
     * Fetches one file, trying every origin the edition is known from before giving up.
     *
     * The row stores the URL the manifest chose, which is normally this project's own mirror. When that
     * mirror is unreachable — server down, not yet bootstrapped, or simply missing this one ayah because
     * the source lists a few files as pending publication — the verse is still available from the
     * archive the recording came from, and from its cross-archive partner. Falling through is what makes
     * an unbootstrapped server an inconvenience rather than a wall.
     *
     * The last error is the one reported, so a row that fails everywhere says why the **final** origin
     * failed rather than the first: after a fallback chain, that is the only one the reader could still
     * act on.
     */
    private suspend fun fetchFromAnywhere(row: DownloadEntity, target: File): Long {
        val candidates = originChain(row)
        var last: Throwable? = null
        for (url in candidates) {
            try {
                return fetcher.fetch(url, target)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                // A half-written file would resume from the wrong offset on the *next* origin, whose
                // bytes are a different file. Both halves go: leaving `.part` behind is worse than
                // leaving the target, because the next candidate would ask for `Range: bytes=N-`
                // from a different host and get its own bytes from offset N — a file that is the
                // length it promised and unplayable, which the index would then prefer over the
                // network forever.
                target.delete()
                File(target.path + PART_SUFFIX).delete()
                last = error
            }
        }
        throw last ?: IOException("no origin available for ${row.fileKey}")
    }

    /**
     * The URLs worth trying for one row: what the manifest said, then the upstream archives.
     *
     * Built from the cached catalogue rather than stored on the row, which is why `downloads` needed no
     * new column: the templates belong to the edition, and the edition is already resolvable from
     * [DownloadEntity.editionKey]. An edition the cache has never seen yields a one-URL chain, which is
     * exactly the pre-plan-06 behaviour — no invented fallback, no silent failure.
     */
    private suspend fun originChain(row: DownloadEntity): List<String> {
        val mirror = row.relativePath
            .takeIf { it.isNotBlank() }
            ?.let { AyahOrigin.mirrorUrl(it, serverUrl) }
        val primary = row.url
        val surah = row.surah
        val ayah = row.ayah
        if (surah == null || ayah == null) {
            return listOfNotNull(mirror, primary).filter { it.isNotBlank() }.distinct()
        }
        val global = AyahNumbering.globalAyah(surah, ayah)
            ?: return listOfNotNull(mirror, primary).filter { it.isNotBlank() }.distinct()
        val upstream = AyahUrl.fillAll(upstreamTemplates(row.editionKey), surah, ayah, global)
        return (listOfNotNull(mirror, primary) + upstream).filter { it.isNotBlank() }.distinct()
    }

    /**
     * Upstream templates for an edition, from whichever catalogue knows it.
     *
     * Recitation and spoken media share one download engine but live in two catalogues, and the
     * bundled catalogue covers a cold start where the server catalogue has never been filled. The
     * mirror is tried separately (derived from `relativePath`), so this only answers "where else
     * can these bytes come from?" — which is what keeps a file the mirror does not hold from
     * failing forever.
     */
    private suspend fun upstreamTemplates(editionKey: String): List<String> {
        catalogue.edition(editionKey)?.originTemplates()
            ?.takeIf { it.isNotEmpty() }
            ?.let { return it }
        bundled.catalog().reciters.firstOrNull { it.editionKey == editionKey }?.let {
            val templates = (listOf(it.urlTemplate) + it.fallbackTemplates)
                .filter { template -> template.isNotBlank() }
            if (templates.isNotEmpty()) return templates
        }
        mediaCatalogue.editionByKey(editionKey)?.let {
            return (listOf(it.urlTemplate) + it.fallbackTemplates)
                .filter { template -> template.isNotBlank() }
                .map(::absolute)
        }
        return emptyList()
    }

    /** A server-relative template (`/uploads/…`) resolves against the origin the app already knows. */
    private fun absolute(template: String): String =
        if (template.startsWith("/")) serverUrl.trimEnd('/') + template else template

    /**
     * Rebuilds the playback index from `done` rows.
     *
     * The file's *kind* comes from the row itself, not from the scope: a per-ayah edition asked
     * for a whole surah has `scope = "surah"` but 286 per-ayah files, and `ayah != null` is
     * what makes them addressable.
     *
     * A row is a whole-juz file only when it has a juz and **no verse coordinates**. A per-ayah
     * file is verse-addressable even if it also carries a juz number — the offline manifest used
     * to stamp one on every ayah file, and those rows still sit in readers' databases. Classifying
     * them as juz files made every verse downloaded while the server was unreachable invisible to
     * playback, which is why it streamed (and showed a spinner) on every later tap. Ordering the
     * verse test first repairs those rows on the next index rebuild without a migration.
     *
     * The edition's style comes from the cached catalogue; when the cache has never been
     * filled (first launch, offline) the entry carries a blank style, which matches anything
     * rather than silently disabling playback.
     */
    suspend fun refreshIndex() {
        val styles = catalogue.cached()
            .asSequence()
            .flatMap { it.editions.asSequence() }
            .associate { it.key to it.style }

        val entries = mutableListOf<LocalAudioEntry>()
        val juzFiles = mutableListOf<LocalJuzFile>()

        for (row in dao.completed()) {
            val style = styles[row.editionKey].orEmpty()
            val path = File(audioRoot, row.relativePath).absolutePath
            val surah = row.surah
            val ayah = row.ayah
            val juz = row.juz
            when {
                surah != null && ayah != null -> entries += LocalAudioEntry(
                    reciterKey = row.reciterKey,
                    style = style,
                    kind = EditionGranularity.AYAH,
                    surah = surah,
                    ayah = ayah,
                    path = path,
                )

                juz != null -> juzFiles += LocalJuzFile(
                    reciterKey = row.reciterKey,
                    style = style,
                    juz = juz,
                    path = path,
                )

                surah != null -> entries += LocalAudioEntry(
                    reciterKey = row.reciterKey,
                    style = style,
                    kind = EditionGranularity.SURAH,
                    surah = surah,
                    ayah = null,
                    path = path,
                )
            }
        }
        _index.value = LocalAudioIndex(entries, juzFiles)
    }

    /** Absolute path on disk for a downloaded file, used by the downloads screen to play it. */
    fun pathOf(row: DownloadEntity): File = File(audioRoot, row.relativePath)

    /**
     * Deletes a file the player could not decode, and the row that made it authoritative.
     *
     * This is the one repair the audio layer needs, and it exists because "downloaded" and
     * "playable" are not the same claim. A source that answers a throttled request with a `200`
     * and an HTML error page — the Inoor archive does exactly that under load, at 1245 bytes — hands
     * back a body whose length matches what was promised, so nothing downstream can tell it from
     * audio. The file is marked done, the index prefers it over the network, the decoder refuses it,
     * and that verse is silent for as long as the row exists.
     *
     * Removing both halves is what makes the next attempt honest: with no row and no file the index
     * answers "not here", so playback streams the verse and a later request can fetch it again.
     */
    override suspend fun discard(path: String) {
        val root = audioRoot.absolutePath + File.separator
        val relative = if (path.startsWith(root)) path.removePrefix(root) else path
        val row = dao.byRelativePath(relative)
        File(path).delete()
        File(path + PART_SUFFIX).delete()
        if (row != null) dao.deleteRow(row.editionKey, row.fileKey)
        refreshIndex()
        AudioTrace.problem("discarded unplayable file $relative (row=${row?.fileKey ?: "none"})")
    }

    suspend fun filesOf(batch: DownloadBatch): List<DownloadEntity> =
        dao.forBatch(batch.scopeKey, batch.editionKey)

    private companion object {
        /** Rows claimed per query. Big enough to be cheap, small enough to resume finely. */
        const val CHUNK = 16
        const val MAX_FILES_PER_PASS = 240

        /**
         * How many files one [pump] pass attempts.
         *
         * Small on purpose: this pass exists to satisfy the verse somebody just pressed play on,
         * not to drain the queue. A pump that tried to do 240 files would hold the pass mutex for
         * minutes, which is the very thing it is meant to avoid.
         */
        const val PUMP_FILES = 8

        /** Failures with nothing fetched, in one chunk, before the pass concludes the network is gone. */
        const val GIVE_UP_AFTER = 2

        /**
         * How long the server gets to answer a manifest request before the local one is used.
         *
         * Shorter than the playback budget on purpose: the row must be written — and, when the
         * source is dead, fail — while the reader is still waiting for that verse, otherwise the
         * "could not save it" message is about audio they have already finished hearing.
         */
        const val MANIFEST_BUDGET_MS = 1_200L

        const val MAX_ERROR_CHARS = 200
        const val PART_SUFFIX = ".part"
    }
}

/**
 * Compares a finished download against the size the server declared.
 *
 * Returns `null` when the file is acceptable, or a message when it is not. Pulled out as a
 * top-level function because it is the one piece of [DownloadManager.fetchOne] whose failure
 * is silent — a short file plays until it stops, with no error anywhere — and it deserves a
 * test that does not need a database, a worker and a fake catalogue to run.
 *
 * `expected == null` means "the server never said", which is the normal case for a
 * CDN-sourced file; that is not a failure, it is an absence of evidence.
 */
internal fun sizeMismatch(expected: Long?, actual: Long): String? =
    if (expected != null && actual != expected) {
        "expected $expected bytes, got $actual"
    } else {
        null
    }

/**
 * The `downloads` rows a manifest becomes, before any I/O.
 *
 * The edition and "reciter" keys come from the manifest itself, which is what lets the same row
 * builder serve recitation and spoken media: a media plan carries `reciterKey = media.key`
 * (plan 08 AD32). Pure so the row shape can be pinned without a database.
 */
internal fun downloadRowsFor(
    manifest: DownloadManifest,
    scope: DownloadScope,
    now: Long,
): List<DownloadEntity> = manifest.files.map { file ->
    DownloadEntity(
        editionKey = manifest.editionKey,
        reciterKey = manifest.reciterKey,
        fileKey = file.key,
        scope = scope.wire,
        scopeKey = scope.scopeKey,
        surah = file.surah,
        ayah = file.ayah,
        juz = file.juz,
        url = file.url,
        relativePath = file.relativePath,
        expectedBytes = file.bytes,
        requestedAt = now,
    )
}
