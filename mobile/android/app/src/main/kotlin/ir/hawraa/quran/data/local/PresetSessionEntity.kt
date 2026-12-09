package ir.hawraa.quran.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One sitting with a preset — the unit the History screen shows.
 *
 * This row is opened by the first play and closed when the reader leaves. Play/pause/seek
 * presses **update this row**; they never insert a new one. That is the product rule
 * ("must not create a new history entry every time the user presses play or pause"), and
 * it is why the counters below sit beside a capped [eventsJson] timeline rather than being
 * replaced by it: the counters stay exact after the timeline is trimmed.
 *
 * Append-only once [endedAt] is set.
 */
@Entity(tableName = "preset_sessions")
data class PresetSessionEntity(
    @PrimaryKey val clientId: String,
    val serverId: String? = null,
    /** Null when the preset was deleted while the sitting was open; [presetName] survives. */
    val presetClientId: String? = null,
    val presetName: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val activeSec: Int = 0,
    val fromSurah: Int,
    val fromAyah: Int,
    val toSurah: Int,
    val toAyah: Int,
    val fromPage: Int? = null,
    val toPage: Int? = null,
    val ayahsCompleted: Int = 0,
    val stepsCompleted: Int = 0,
    val playCount: Int = 0,
    val pauseCount: Int = 0,
    val seekCount: Int = 0,
    val lastEventAt: Long,
    /** `active` | `finalized` | `abandoned` — see `PresetSittingStatus`. */
    val status: String = "active",
    val reciterKey: String? = null,
    /** The reciter's display name at the time; survives a catalogue rename or removal. */
    val reciterName: String? = null,
    val speed: Float = 1f,
    /** `automatic` | `manual` — which kind of pattern produced this row (D111). */
    @ColumnInfo(defaultValue = "automatic") val mode: String = "automatic",
    /**
     * The sound this sitting was heard in (D115). Seven columns rather than one JSON blob
     * because the history screen filters and describes them individually, and because the
     * server stores them as real fields for the same reason.
     */
    @ColumnInfo(defaultValue = "none") val ambientTone: String = "none",
    @ColumnInfo(defaultValue = "0") val ambientLevel: Int = 0,
    @ColumnInfo(defaultValue = "100") val volume: Int = 100,
    @ColumnInfo(defaultValue = "0") val enhancerEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "0") val enhancerBoostDb: Double = 0.0,
    @ColumnInfo(defaultValue = "0") val enhancerBassDb: Double = 0.0,
    @ColumnInfo(defaultValue = "0") val enhancerTrebleDb: Double = 0.0,
    /** The run reached its own end, or the reader sealed a manual point. */
    @ColumnInfo(defaultValue = "0") val completed: Boolean = false,
    /** A manual row closed by the reader's seal, not by the player. */
    @ColumnInfo(defaultValue = "0") val markedManually: Boolean = false,
    /** Capped at 200 events; see `PresetSittingTracker.MAX_EVENTS`. */
    val eventsJson: String? = null,
    @ColumnInfo(defaultValue = "pending") val syncStatus: String = SyncStatus.PENDING.key,
    val createdAt: Long,
    val updatedAt: Long,
)
