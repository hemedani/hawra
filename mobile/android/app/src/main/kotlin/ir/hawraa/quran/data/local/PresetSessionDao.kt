package ir.hawraa.quran.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PresetSessionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: PresetSessionEntity)

    /**
     * Inserts a row pulled from the server only when the device has never seen that `clientId`.
     * Returns the row id, or -1 when the row already exists — a local row is never overwritten by
     * a pulled copy, because the local copy is the one that was pushed and owns the timeline.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(session: PresetSessionEntity): Long

    @Query("SELECT * FROM preset_sessions WHERE clientId = :clientId")
    suspend fun byClientId(clientId: String): PresetSessionEntity?

    /** The sitting currently open, if any. At most one: the reader has one preset run. */
    @Query("SELECT * FROM preset_sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun openSitting(): PresetSessionEntity?

    @Query("SELECT * FROM preset_sessions WHERE endedAt IS NULL")
    suspend fun openSittings(): List<PresetSessionEntity>

    /**
     * History for the History screen, newest first.
     *
     * `completed = 1` is the whole "one item per finished recitation" rule (D121): a row is only
     * written when an automatic cycle played to its end or the reader marked a manual point, so
     * the filter is a belt-and-braces guard against rows written by older builds and against a
     * recovered (abandoned) sitting, which is evidence for a crash report, not a recitation.
     */
    @Query(
        """
        SELECT * FROM preset_sessions
        WHERE endedAt IS NOT NULL AND completed = 1 AND syncStatus != 'deleted'
        ORDER BY startedAt DESC
        """,
    )
    fun observeHistory(): Flow<List<PresetSessionEntity>>

    @Query(
        """
        SELECT * FROM preset_sessions
        WHERE endedAt IS NOT NULL AND syncStatus != 'deleted'
        ORDER BY startedAt DESC LIMIT :limit
        """,
    )
    suspend fun recent(limit: Int): List<PresetSessionEntity>

    /**
     * Counters are incremented **in place**. This one statement is the whole "no new history
     * entry per press" rule, expressed where it can actually be enforced.
     */
    @Query(
        """
        UPDATE preset_sessions
        SET playCount = playCount + :play, pauseCount = pauseCount + :pause, seekCount = seekCount + :seek,
            stepsCompleted = stepsCompleted + :steps, ayahsCompleted = ayahsCompleted + :ayahs,
            activeSec = :activeSec, lastEventAt = :lastEventAt,
            toSurah = :toSurah, toAyah = :toAyah,
            fromPage = COALESCE(fromPage, :page), toPage = MAX(COALESCE(toPage, :page), :page),
            eventsJson = :eventsJson, syncStatus = 'pending', updatedAt = :now
        WHERE clientId = :clientId AND endedAt IS NULL
        """,
    )
    suspend fun updateProgress(
        clientId: String,
        play: Int,
        pause: Int,
        seek: Int,
        steps: Int,
        ayahs: Int,
        activeSec: Int,
        lastEventAt: Long,
        toSurah: Int,
        toAyah: Int,
        page: Int?,
        eventsJson: String,
        now: Long,
    )

    /** Append-only after this point; guarded by `endedAt IS NULL` like every in-flight update. */
    @Query(
        """
        UPDATE preset_sessions
        SET endedAt = :endedAt, activeSec = :activeSec, status = :status, completed = :completed,
            lastEventAt = MAX(lastEventAt, :endedAt), syncStatus = 'pending', updatedAt = :now
        WHERE clientId = :clientId AND endedAt IS NULL
        """,
    )
    suspend fun finalize(
        clientId: String,
        endedAt: Long,
        activeSec: Int,
        status: String,
        completed: Boolean,
        now: Long,
    )

    /**
     * The reader's seal (D113): close the row **at the marked verse** and mark it as a deliberate
     * completion. Separate from [finalize] because the range moves here — a normal close keeps the
     * range the events produced.
     */
    @Query(
        """
        UPDATE preset_sessions
        SET endedAt = :endedAt, activeSec = :activeSec, status = 'finalized',
            completed = 1, markedManually = 1,
            toSurah = :toSurah, toAyah = :toAyah, toPage = COALESCE(:toPage, toPage),
            lastEventAt = MAX(lastEventAt, :endedAt), syncStatus = 'pending', updatedAt = :now
        WHERE clientId = :clientId AND endedAt IS NULL
        """,
    )
    suspend fun finalizeMarked(
        clientId: String,
        endedAt: Long,
        activeSec: Int,
        toSurah: Int,
        toAyah: Int,
        toPage: Int?,
        now: Long,
    )

    /**
     * Drops a manual tail that never became anything (D119). Only ever called for a row that is
     * still open and has no progress, so nothing the reader did is lost.
     */
    @Query("DELETE FROM preset_sessions WHERE clientId = :clientId AND endedAt IS NULL")
    suspend fun deleteOpen(clientId: String)

    /** A history row the reader removed. Local delete first; the server copy is tombstoned by the plan. */
    @Query("DELETE FROM preset_sessions WHERE clientId = :clientId")
    suspend fun delete(clientId: String)

    /** Sign-out drops the account's sitting history; the server copy returns on sign-in. */
    @Query("DELETE FROM preset_sessions")
    suspend fun clearAll()

    /**
     * Turns a history row into a local tombstone: invisible to every reader-facing query, kept
     * only so the sync engine can send `presetSession/delete` and then drop the row for good.
     */
    @Query("UPDATE preset_sessions SET syncStatus = 'deleted', updatedAt = :now WHERE clientId = :clientId")
    suspend fun markDeleted(clientId: String, now: Long)

    /** Tombstones still waiting for `presetSession/delete`, oldest first. */
    @Query("SELECT * FROM preset_sessions WHERE syncStatus = 'deleted' ORDER BY updatedAt ASC LIMIT :limit")
    suspend fun pendingDeletes(limit: Int): List<PresetSessionEntity>

    /** Finalized sittings still awaiting upload, oldest first. */
    @Query(
        """
        SELECT * FROM preset_sessions
        WHERE endedAt IS NOT NULL AND syncStatus IN ('pending', 'failed')
        ORDER BY startedAt ASC
        LIMIT :limit
        """,
    )
    suspend fun pendingForSync(limit: Int): List<PresetSessionEntity>

    /**
     * A sync cut off by a killed process or a replaced work request leaves its batch in `syncing`,
     * which [pendingForSync] never selects. Hand those rows back to the queue before the next run.
     */
    @Query("UPDATE preset_sessions SET syncStatus = 'pending', updatedAt = :now WHERE syncStatus = 'syncing'")
    suspend fun requeueSyncing(now: Long)

    @Query("UPDATE preset_sessions SET syncStatus = :status, updatedAt = :now WHERE clientId IN (:clientIds)")
    suspend fun setSyncStatus(clientIds: List<String>, status: String, now: Long)

    @Query("UPDATE preset_sessions SET serverId = :serverId, syncStatus = 'synced', updatedAt = :now WHERE clientId = :clientId")
    suspend fun markSynced(clientId: String, serverId: String?, now: Long)

    @Query("SELECT COUNT(*) FROM preset_sessions WHERE endedAt IS NOT NULL AND syncStatus != 'deleted'")
    fun observeCount(): Flow<Int>
}
