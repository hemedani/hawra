package ir.hawraa.quran.data.sync

import ir.hawraa.quran.data.local.PresetDao
import ir.hawraa.quran.data.local.PresetEntity
import ir.hawraa.quran.data.local.PresetProgressDao
import ir.hawraa.quran.data.local.PresetSessionDao
import ir.hawraa.quran.data.local.PresetSessionEntity
import ir.hawraa.quran.data.local.SyncStatus
import ir.hawraa.quran.data.preset.PresetCodec
import ir.hawraa.quran.data.preset.PresetDto
import ir.hawraa.quran.data.preset.PresetSessionPullDto
import ir.hawraa.quran.data.preset.PresetSyncResponse
import ir.hawraa.quran.data.preset.ProgressEntryDto
import ir.hawraa.quran.data.preset.SyncProgressRequest
import ir.hawraa.quran.data.preset.SyncProgressResponse
import ir.hawraa.quran.data.remote.LesanCaller
import ir.hawraa.quran.data.remote.LesanException
import ir.hawraa.quran.data.repository.AuthRepository
import ir.hawraa.quran.domain.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Pushes presets, sittings and coverage to the backend, then pulls the reader's presets and
 * history back down.
 *
 * Same discipline as [ReadingSessionSync]: local-first, never blocks or fails the UI, every
 * error becomes `failed` rows plus a [Result.failure] the worker turns into a retry.
 *
 * The three pushed streams have different merge rules, and that is the whole point:
 *
 *  - **presets** are last-write-wins on `updatedAtMs`. The server answers with the rows it
 *    *kept*, and the client adopts them — including when the client's edit lost. That is what
 *    makes editing the same preset on two devices converge instead of flapping.
 *  - **sittings** are append-only by `clientId`; a re-sent sitting is acknowledged, not merged.
 *    A history row the reader deleted is a local tombstone pushed as `presetSession/delete`.
 *  - **coverage** is a high-water-mark merge, so a retry is always safe.
 *
 * The pull runs **after** the push so a local pending edit wins over the server's older copy
 * instead of being overwritten by it. Presets merge last-write-wins again (server newer wins,
 * unknown rows are inserted); history rows are inserted only when the device has never seen that
 * `clientId` — a local sitting owns its own timeline and is never overwritten by a pulled copy.
 */
@Singleton
class PresetSync @Inject constructor(
    private val client: LesanCaller,
    private val auth: AuthRepository,
    private val presetDao: PresetDao,
    private val sessionDao: PresetSessionDao,
    private val progressDao: PresetProgressDao,
    private val clock: Clock,
) {
    private val json = PresetCodec.json

    /** Runs all three push streams and then the two pulls. Returns how many rows were handled. */
    suspend fun syncPending(): Result<Int> {
        val token = auth.token() ?: return Result.failure(IllegalStateException("not signed in"))
        requeueStranded()
        var total = 0
        var firstFailure: Throwable? = null

        suspend fun step(run: suspend () -> Result<Int>) {
            val result = run()
            result.fold(
                onSuccess = { total += it },
                onFailure = { if (firstFailure == null) firstFailure = it },
            )
        }

        step { syncPresets(token) }
        step { syncSittings(token) }
        step { syncDeletes(token) }
        step { syncCoverage(token) }
        step { pullPresets(token) }
        step { pullHistory(token) }

        return firstFailure?.let { Result.failure(it) } ?: Result.success(total)
    }

    /**
     * A worker killed by the OS, a process death or a replaced work request leaves its batch in
     * `syncing` — a state [PresetDao.pendingForSync] and friends never select, so those rows would
     * never reach the server again. Hand them back before doing anything else on every run.
     */
    private suspend fun requeueStranded() {
        val now = clock.nowMillis()
        presetDao.requeueSyncing(now)
        sessionDao.requeueSyncing(now)
        progressDao.requeueSyncing(now)
    }

    // ---- presets: last-write-wins --------------------------------------------

    private suspend fun syncPresets(token: String): Result<Int> {
        var acked = 0
        repeat(MAX_BATCHES) {
            val batch = presetDao.pendingForSync(BATCH_SIZE)
            if (batch.isEmpty()) return Result.success(acked)

            val now = clock.nowMillis()
            presetDao.setSyncStatus(batch.map { it.clientId }, SyncStatus.SYNCING.key, now)

            val request = buildJsonObject {
                put(
                    "presets",
                    json.encodeToJsonElement(
                        ListSerializer(PresetDto.serializer()),
                        batch.map(::toWire),
                    ),
                )
            }
            val response = client.callAct(
                model = "preset",
                act = "syncPresets",
                set = request,
                token = token,
            )
            if (response.isFailure) {
                presetDao.setSyncStatus(batch.map { it.clientId }, SyncStatus.FAILED.key, clock.nowMillis())
                return Result.failure(response.exceptionOrNull() ?: IllegalStateException("preset sync failed"))
            }

            val parsed = runCatching {
                json.decodeFromJsonElement(PresetSyncResponse.serializer(), response.getOrThrow())
            }.getOrElse {
                presetDao.setSyncStatus(batch.map { it.clientId }, SyncStatus.FAILED.key, clock.nowMillis())
                return Result.failure(it)
            }

            // The server's copy wins, including when it beat ours. Adopting it is the only way
            // two devices converge: keeping the local row would re-send the losing edit forever.
            // Guarded so a sign-out that lands while the request was in flight cannot be undone
            // by these writes.
            val written = auth.withAccountWrite {
                if (auth.token() == null) return@withAccountWrite false
                val kept = parsed.presets.associateBy { it.clientId }
                val stamp = clock.nowMillis()
                batch.forEach { row ->
                    val winner = kept[row.clientId]
                    if (winner == null) {
                        // Absent means "already had it" — the row is stored, just not echoed.
                        presetDao.setSyncStatus(listOf(row.clientId), SyncStatus.SYNCED.key, stamp)
                    } else {
                        presetDao.upsert(adopt(winner, row, stamp))
                    }
                }
                true
            }
            if (!written) return Result.success(acked)
            acked += batch.size
        }
        return Result.success(acked)
    }

    /**
     * Rewrites a stored row from the server's version. `serverId` and `createdAt` come from the
     * local row because the server does not know about them; everything else is the winner's.
     */
    private fun adopt(dto: PresetDto, row: PresetEntity, now: Long): PresetEntity = PresetEntity(
        clientId = dto.clientId,
        serverId = dto.serverId ?: dto._id ?: row.serverId,
        name = dto.name,
        description = dto.description,
        mode = dto.mode,
        stepsJson = PresetCodec.encodeSteps(PresetCodec.presetOf(dto).steps),
        reciterKey = dto.reciterKey,
        autoAdvance = dto.autoAdvance,
        ayahGapMs = dto.ayahGapMs,
        isDefault = dto.isDefault,
        isArchived = dto.isArchived,
        revision = dto.revision ?: row.revision,
        updatedAtMs = dto.updatedAtMs,
        syncStatus = SyncStatus.SYNCED.key,
        createdAt = row.createdAt,
        updatedAt = now,
    )

    // ---- sittings: append-only ------------------------------------------------

    private suspend fun syncSittings(token: String): Result<Int> {
        var acked = 0
        repeat(MAX_BATCHES) {
            val batch = sessionDao.pendingForSync(BATCH_SIZE)
            if (batch.isEmpty()) return Result.success(acked)

            sessionDao.setSyncStatus(batch.map { it.clientId }, SyncStatus.SYNCING.key, clock.nowMillis())

            val failure = batch.firstNotNullOfOrNull { row -> pushSitting(token, row)?.let { row to it } }
            if (failure != null) {
                sessionDao.setSyncStatus(
                    batch.map { it.clientId },
                    SyncStatus.FAILED.key,
                    clock.nowMillis(),
                )
                return Result.failure(failure.second)
            }

            sessionDao.setSyncStatus(batch.map { it.clientId }, SyncStatus.SYNCED.key, clock.nowMillis())
            acked += batch.size
        }
        return Result.success(acked)
    }

    /**
     * A sitting is written with the same three calls the live player uses — `start`, one
     * `logEvent` per recorded event, `finalize` — so the server's counters are rebuilt from the
     * same rules rather than trusted from the client. The alternative (one act that accepts a
     * finished row) would need a second set of merge rules on the server for the same data.
     */
    private suspend fun pushSitting(token: String, row: PresetSessionEntity): Throwable? {
        val sitting = PresetCodec.sittingOf(
            ir.hawraa.quran.data.preset.PresetSittingDto(
                clientId = row.clientId,
                presetClientId = row.presetClientId,
                presetName = row.presetName,
                startedAt = row.startedAt,
                endedAt = row.endedAt,
                activeSec = row.activeSec,
                fromSurah = row.fromSurah,
                fromAyah = row.fromAyah,
                toSurah = row.toSurah,
                toAyah = row.toAyah,
                fromPage = row.fromPage,
                toPage = row.toPage,
                ayahsCompleted = row.ayahsCompleted,
                stepsCompleted = row.stepsCompleted,
                playCount = row.playCount,
                pauseCount = row.pauseCount,
                seekCount = row.seekCount,
                lastEventAt = row.lastEventAt,
                status = row.status,
                reciterKey = row.reciterKey,
                reciterName = row.reciterName,
                speed = row.speed,
                mode = row.mode,
                ambientTone = row.ambientTone,
                ambientLevel = row.ambientLevel,
                volume = row.volume,
                enhancerEnabled = row.enhancerEnabled,
                enhancerBoostDb = row.enhancerBoostDb,
                enhancerBassDb = row.enhancerBassDb,
                enhancerTrebleDb = row.enhancerTrebleDb,
                completed = row.completed,
                markedManually = row.markedManually,
                events = PresetCodec.eventsOf(row.eventsJson).map(PresetCodec::toDto),
            ),
        )

        val start = buildJsonObject {
            put("clientId", sitting.clientId)
            sitting.presetClientId?.let { put("presetClientId", it) }
            put("presetName", sitting.presetName)
            put("startedAt", sitting.startedAt)
            put("surah", sitting.fromSurah)
            put("ayah", sitting.fromAyah)
            sitting.fromPage?.let { put("page", it) }
            sitting.reciterKey?.let { put("reciterKey", it) }
            sitting.reciterName?.let { put("reciterName", it) }
            put("speed", sitting.speed)
            // Plan 05: the pattern's mode and the sound it was heard in travel with the row, so
            // another device can show and resume the same session (D111/D115).
            put("mode", sitting.mode.wire)
            put("ambientTone", sitting.conditions.ambientTone)
            put("ambientLevel", sitting.conditions.ambientLevel)
            put("volume", sitting.conditions.volume)
            put("enhancerEnabled", sitting.conditions.enhancerEnabled)
            put("enhancerBoostDb", sitting.conditions.enhancerBoostDb)
            put("enhancerBassDb", sitting.conditions.enhancerBassDb)
            put("enhancerTrebleDb", sitting.conditions.enhancerTrebleDb)
        }
        client.callAct("presetSession", "start", start, token = token)
            .onFailure { return it }

        // Counters are cumulative on the server (`$max`), so replaying the timeline in order
        // reproduces the same end state whether this is the first attempt or the third.
        var steps = 0
        var ayahs = 0
        sitting.events.forEach { event ->
            when (event.kind.wire) {
                "step" -> steps++
                "ayah" -> ayahs++
            }
            val body = buildJsonObject {
                put("clientId", sitting.clientId)
                put("kind", event.kind.wire)
                put("at", event.at)
                put("surah", event.surah)
                put("ayah", event.ayah)
                put("stepIndex", event.stepIndex)
                put("ayahsCompleted", ayahs)
                put("stepsCompleted", steps)
                put("toSurah", event.surah)
                put("toAyah", event.ayah)
            }
            client.callAct("presetSession", "logEvent", body, token = token)
                .onFailure { return it }
        }

        val finalize = buildJsonObject {
            put("clientId", sitting.clientId)
            put("endedAt", sitting.endedAt ?: sitting.lastEventAt)
            put("activeSec", sitting.activeSec)
            put("ayahsCompleted", sitting.ayahsCompleted)
            put("stepsCompleted", sitting.stepsCompleted)
            put("completed", sitting.completed)
            put("markedManually", sitting.markedManually)
            if (sitting.status.wire == "abandoned") put("status", "abandoned")
        }
        client.callAct("presetSession", "finalize", finalize, token = token)
            .onFailure { return it }
        return null
    }

    // ---- deletes: tombstones -> hard delete on the server ---------------------

    /**
     * Sends `presetSession/delete` for every local tombstone and drops the row once the server
     * confirms. A "was not found" refusal counts as confirmation: the row is already gone (for
     * example it was never uploaded, or another device removed it), which is the desired state.
     */
    private suspend fun syncDeletes(token: String): Result<Int> {
        var acked = 0
        repeat(MAX_BATCHES) {
            val batch = sessionDao.pendingDeletes(BATCH_SIZE)
            if (batch.isEmpty()) return Result.success(acked)

            for (row in batch) {
                val response = client.callAct(
                    model = "presetSession",
                    act = "delete",
                    set = buildJsonObject { put("clientId", row.clientId) },
                    token = token,
                )
                val error = response.exceptionOrNull()
                if (error != null) {
                    val alreadyGone = error is LesanException &&
                        error.serverMessage?.contains("not found", ignoreCase = true) == true
                    if (!alreadyGone) return Result.failure(error)
                }
                sessionDao.delete(row.clientId)
                acked += 1
            }
        }
        return Result.success(acked)
    }

    // ---- presets pull: last-write-wins ----------------------------------------

    /**
     * Pulls every preset the account owns, archived ones included, and merges them locally.
     *
     * A row the device has never seen is inserted as synced. A known row is replaced only when
     * the server's `updatedAtMs` is strictly newer; a known row with a newer local stamp is
     * queued as pending so the next push reconciles it. Archived rows are kept as archived —
     * hidden from every reader-facing query, but present so a delete made here is not undone by
     * the next pull.
     */
    private suspend fun pullPresets(token: String): Result<Int> {
        var adopted = 0
        var page = 1
        while (page <= MAX_PULL_PAGES) {
            if (auth.token() == null) return Result.success(adopted)
            val response = client.callAct(
                model = "preset",
                act = "gets",
                set = buildJsonObject {
                    put("page", page)
                    put("limit", PAGE_SIZE)
                    put("includeArchived", true)
                },
                token = token,
            )
            if (response.isFailure) {
                return Result.failure(response.exceptionOrNull() ?: IllegalStateException("preset pull failed"))
            }
            val rows = runCatching {
                json.decodeFromJsonElement(ListSerializer(PresetDto.serializer()), response.getOrThrow())
            }.getOrElse { return Result.failure(it) }

            val written = auth.withAccountWrite {
                if (auth.token() == null) return@withAccountWrite -1
                var count = 0
                for (dto in rows) {
                    val clientId = dto.clientId.takeIf { it.isNotBlank() } ?: continue
                    val stamp = clock.nowMillis()
                    val local = presetDao.byClientId(clientId)
                    if (local == null) {
                        presetDao.upsert(adopt(dto, freshRow(dto, stamp), stamp))
                        if (dto.isDefault && !dto.isArchived) presetDao.demoteDefaultsExcept(clientId, stamp)
                        count += 1
                    } else if (dto.updatedAtMs > local.updatedAtMs) {
                        presetDao.upsert(adopt(dto, local, stamp))
                        if (dto.isDefault && !dto.isArchived) presetDao.demoteDefaultsExcept(clientId, stamp)
                        count += 1
                    } else if (local.updatedAtMs > dto.updatedAtMs && local.syncStatus == SyncStatus.SYNCED.key) {
                        presetDao.setSyncStatus(listOf(clientId), SyncStatus.PENDING.key, stamp)
                    }
                }
                count
            }
            if (written < 0) return Result.success(adopted)
            adopted += written
            if (rows.size < PAGE_SIZE) break
            page += 1
        }
        return Result.success(adopted)
    }

    /** A local shell for a preset that only exists on the server until [adopt] fills it. */
    private fun freshRow(dto: PresetDto, now: Long): PresetEntity = PresetEntity(
        clientId = dto.clientId,
        serverId = dto.serverId ?: dto._id,
        name = dto.name,
        description = dto.description,
        mode = dto.mode,
        stepsJson = PresetCodec.encodeSteps(PresetCodec.presetOf(dto).steps),
        reciterKey = dto.reciterKey,
        autoAdvance = dto.autoAdvance,
        ayahGapMs = dto.ayahGapMs,
        isDefault = dto.isDefault,
        isArchived = dto.isArchived,
        revision = dto.revision ?: 1,
        updatedAtMs = dto.updatedAtMs,
        syncStatus = SyncStatus.SYNCED.key,
        createdAt = now,
        updatedAt = now,
    )

    // ---- history pull: insert-only --------------------------------------------

    /**
     * Pulls the account's completed sittings, newest first, and inserts the ones this device has
     * never seen. Existing local rows are never overwritten: the device that recorded a sitting
     * owns its timeline, and a pushed row is already identical on the server. Abandoned rows are
     * skipped — the client's own rule is that only a completed sitting is history.
     */
    private suspend fun pullHistory(token: String): Result<Int> {
        var inserted = 0
        var page = 1
        while (page <= MAX_PULL_PAGES) {
            if (auth.token() == null) return Result.success(inserted)
            val response = client.callAct(
                model = "presetSession",
                act = "getMyPresetHistory",
                set = buildJsonObject {
                    put("page", page)
                    put("limit", PAGE_SIZE)
                },
                get = HISTORY_PROJECTION,
                token = token,
            )
            if (response.isFailure) {
                return Result.failure(response.exceptionOrNull() ?: IllegalStateException("history pull failed"))
            }
            val rows = runCatching {
                json.decodeFromJsonElement(
                    ListSerializer(PresetSessionPullDto.serializer()),
                    response.getOrThrow(),
                )
            }.getOrElse { return Result.failure(it) }

            val written = auth.withAccountWrite {
                if (auth.token() == null) return@withAccountWrite -1
                var count = 0
                for (dto in rows) {
                    val clientId = dto.clientId?.takeIf { it.isNotBlank() } ?: continue
                    val endedAt = dto.endedAt ?: continue
                    if (!dto.isHistory) continue
                    val now = clock.nowMillis()
                    val entity = PresetSessionEntity(
                        clientId = clientId,
                    serverId = dto.serverId,
                    presetClientId = dto.preset?.clientId,
                    presetName = dto.presetName,
                    startedAt = dto.startedAt,
                    endedAt = endedAt,
                    activeSec = dto.activeSec,
                    fromSurah = dto.fromSurah,
                    fromAyah = dto.fromAyah,
                    toSurah = dto.toSurah,
                    toAyah = dto.toAyah,
                    fromPage = dto.fromPage,
                    toPage = dto.toPage,
                    ayahsCompleted = dto.ayahsCompleted,
                    stepsCompleted = dto.stepsCompleted,
                    playCount = dto.playCount,
                    pauseCount = dto.pauseCount,
                    seekCount = dto.seekCount,
                    lastEventAt = dto.lastEventAt,
                    status = dto.status,
                    reciterKey = dto.reciterKey,
                    reciterName = dto.reciterName,
                    speed = dto.speed ?: 1f,
                    mode = dto.mode,
                    ambientTone = dto.ambientTone,
                    ambientLevel = dto.ambientLevel,
                    volume = dto.volume,
                    enhancerEnabled = dto.enhancerEnabled,
                    enhancerBoostDb = dto.enhancerBoostDb,
                    enhancerBassDb = dto.enhancerBassDb,
                    enhancerTrebleDb = dto.enhancerTrebleDb,
                    completed = dto.isHistory,
                    markedManually = dto.markedManually,
                    eventsJson = PresetCodec.encodeEvents(dto.events.mapNotNull(PresetCodec::eventOf)),
                    syncStatus = SyncStatus.SYNCED.key,
                    createdAt = now,
                    updatedAt = now,
                )
                    if (sessionDao.insertIfAbsent(entity) != -1L) count += 1
                }
                count
            }
            if (written < 0) return Result.success(inserted)
            inserted += written
            if (rows.size < PAGE_SIZE) break
            page += 1
        }
        return Result.success(inserted)
    }

    // ---- coverage: high-water marks -------------------------------------------

    private suspend fun syncCoverage(token: String): Result<Int> {
        var acked = 0
        repeat(MAX_BATCHES) {
            val batch = progressDao.pendingForSync(BATCH_SIZE * 4)
            if (batch.isEmpty()) return Result.success(acked)

            // The act takes one preset at a time, so the batch is grouped by preset. Sending
            // two presets in one call is not possible and would be a silent data loss.
            batch.groupBy { it.presetClientId }.forEach { (presetClientId, rows) ->
                val body = buildJsonObject {
                    put("presetClientId", presetClientId)
                    putJsonArray("entries") {
                        rows.forEach { row ->
                            addJsonObject {
                                put("surah", row.surah)
                                put("ayah", row.ayah)
                                put("globalAyah", row.globalAyah)
                                row.page?.let { put("page", it) }
                                put("plays", row.plays)
                                put("listenedSec", row.listenedSec)
                                put("firstAt", row.firstAt)
                                put("lastAt", row.lastAt)
                                row.lastKind?.let { put("lastKind", it) }
                            }
                        }
                    }
                }
                val response = client.callAct(
                    model = "presetAyahProgress",
                    act = "syncProgress",
                    set = body,
                    token = token,
                )
                if (response.isFailure) {
                    progressDao.setSyncStatus(
                        presetClientId,
                        rows.map { it.globalAyah },
                        SyncStatus.FAILED.key,
                        clock.nowMillis(),
                    )
                    return Result.failure(
                        response.exceptionOrNull() ?: IllegalStateException("progress sync failed"),
                    )
                }
                val parsed = runCatching {
                    json.decodeFromJsonElement(SyncProgressResponse.serializer(), response.getOrThrow())
                }.getOrNull()
                if (parsed == null) {
                    progressDao.setSyncStatus(
                        presetClientId,
                        rows.map { it.globalAyah },
                        SyncStatus.FAILED.key,
                        clock.nowMillis(),
                    )
                    return Result.failure(IllegalStateException("unreadable progress response"))
                }
                progressDao.setSyncStatus(
                    presetClientId,
                    rows.map { it.globalAyah },
                    SyncStatus.SYNCED.key,
                    clock.nowMillis(),
                )
                acked += rows.size
            }
        }
        return Result.success(acked)
    }

    private fun toWire(row: PresetEntity): PresetDto = PresetDto(
        clientId = row.clientId,
        name = row.name,
        description = row.description,
        mode = row.mode,
        steps = PresetCodec.stepsOf(row.stepsJson).map(PresetCodec::toDto),
        reciterKey = row.reciterKey,
        autoAdvance = row.autoAdvance,
        ayahGapMs = row.ayahGapMs,
        isDefault = row.isDefault,
        isArchived = row.isArchived,
        updatedAtMs = row.updatedAtMs,
    )

    private companion object {
        const val BATCH_SIZE = 50
        const val MAX_BATCHES = 20
        const val PAGE_SIZE = 50
        const val MAX_PULL_PAGES = 40

        /**
         * The history pull's Mongo projection. `preset` is requested as a nested object because
         * `presetClientId` is a relation on the server, not a pure field; every other field is
         * listed explicitly because a non-empty `get` replaces the server's default pure
         * projection instead of extending it.
         */
        val HISTORY_PROJECTION: JsonObject = buildJsonObject {
            put("_id", 1)
            put("clientId", 1)
            put("presetName", 1)
            put("startedAt", 1)
            put("endedAt", 1)
            put("activeSec", 1)
            put("fromSurah", 1)
            put("fromAyah", 1)
            put("toSurah", 1)
            put("toAyah", 1)
            put("fromPage", 1)
            put("toPage", 1)
            put("ayahsCompleted", 1)
            put("stepsCompleted", 1)
            put("playCount", 1)
            put("pauseCount", 1)
            put("seekCount", 1)
            put("lastEventAt", 1)
            put("status", 1)
            put("reciterKey", 1)
            put("reciterName", 1)
            put("speed", 1)
            put("mode", 1)
            put("ambientTone", 1)
            put("ambientLevel", 1)
            put("volume", 1)
            put("enhancerEnabled", 1)
            put("enhancerBoostDb", 1)
            put("enhancerBassDb", 1)
            put("enhancerTrebleDb", 1)
            put("completed", 1)
            put("markedManually", 1)
            put("events", 1)
            put("preset", buildJsonObject { put("clientId", 1) })
        }
    }
}
