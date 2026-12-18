package ir.hawraa.quran.data.preset

import ir.hawraa.quran.domain.audio.PlaybackConditions
import ir.hawraa.quran.domain.preset.AyahProgress
import ir.hawraa.quran.domain.preset.Preset
import ir.hawraa.quran.domain.preset.PresetEvent
import ir.hawraa.quran.domain.preset.PresetEventKind
import ir.hawraa.quran.domain.preset.PresetMode
import ir.hawraa.quran.domain.preset.PresetSitting
import ir.hawraa.quran.domain.preset.PresetSittingStatus
import ir.hawraa.quran.domain.preset.PresetStep
import ir.hawraa.quran.domain.preset.PresetStepKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Wire shapes for the preset domain, mirrored field-for-field from
 * `back/src/presets/presetInput.ts` and friends.
 *
 * These DTOs do double duty: they are the Lesan payload **and** the JSON stored in Room's
 * `stepsJson` / `eventsJson` columns. One shape for both is deliberate — a step that
 * round-trips through the server unchanged but through local storage lossily would be a
 * difference nobody could debug, and it would appear as "my preset changed on restart".
 */
@Serializable
data class PresetStepDto(
    val kind: String,
    val textKey: String? = null,
    val repeat: Int = 1,
    val speed: Float? = null,
    val gapMs: Int = 0,
    val languageCode: String? = null,
    /** Preset v2 (plan 03 D37): the voice for an ayah step, when the step pins one. */
    val reciterKey: String? = null,
    /** Preset v2: the media edition narrating a translation/tafsir step, when pinned. */
    val audioEditionKey: String? = null,
    /** Preset v2: a silence step sized to the verse's own tartil length. */
    val pauseFromVerse: Boolean = false,
)

@Serializable
data class PresetEventDto(
    val kind: String,
    val at: Long,
    val surah: Int,
    val ayah: Int,
    val stepIndex: Int = 0,
)

@Serializable
data class PresetDto(
    val clientId: String,
    val name: String,
    val description: String? = null,
    /** `automatic` | `manual` (D111). Absent from an older server = automatic. */
    val mode: String = "automatic",
    val steps: List<PresetStepDto> = emptyList(),
    val reciterKey: String? = null,
    val autoAdvance: Boolean = true,
    val ayahGapMs: Int = 0,
    val isDefault: Boolean = false,
    val isArchived: Boolean = false,
    /** Server-side version; ignored when sending, adopted when receiving. */
    val revision: Int? = null,
    val updatedAtMs: Long = 0L,
    /** Server id, only ever present in a response (`preset/gets` returns `_id`). */
    val _id: String? = null,
    /** `syncPresets` echoes the server id under this name instead of `_id`. */
    val serverId: String? = null,
)

/** One preset row inside a `syncPresets` request. */
@Serializable
data class PresetSyncRequest(val presets: List<PresetDto>)

@Serializable
data class PresetSyncResponse(
    val synced: Int = 0,
    val received: Int = 0,
    /** The rows the server actually kept — the client adopts these verbatim. */
    val presets: List<PresetDto> = emptyList(),
)

@Serializable
data class PresetSittingDto(
    val clientId: String,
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
    val lastEventAt: Long = 0L,
    val status: String = "finalized",
    val reciterKey: String? = null,
    val reciterName: String? = null,
    val speed: Float? = null,
    /** `automatic` | `manual` (D111). */
    val mode: String = "automatic",
    /** The sound the row was heard in (D115) — snapshot, never a preference. */
    val ambientTone: String = "none",
    val ambientLevel: Int = 0,
    val volume: Int = 100,
    val enhancerEnabled: Boolean = false,
    val enhancerBoostDb: Double = 0.0,
    val enhancerBassDb: Double = 0.0,
    val enhancerTrebleDb: Double = 0.0,
    val completed: Boolean = false,
    val markedManually: Boolean = false,
    val events: List<PresetEventDto> = emptyList(),
)

/** The relation object a pulled history row carries (`get.preset: { clientId: 1 }`). */
@Serializable
data class PresetRefDto(
    val clientId: String? = null,
)

/**
 * One history row as `presetSession/getMyPresetHistory` returns it.
 *
 * Kept separate from [PresetSittingDto] on purpose: every field here is defaulted, so one row
 * with a shape this build does not recognise cannot fail the decode of a whole page and strand
 * the reader's history. `presetClientId` arrives nested under `preset`, not at the top level,
 * because on the server it is a relation rather than a pure field.
 */
@Serializable
data class PresetSessionPullDto(
    @kotlinx.serialization.SerialName("_id") val serverId: String? = null,
    val clientId: String? = null,
    val presetName: String = "",
    val startedAt: Long = 0L,
    val endedAt: Long? = null,
    val activeSec: Int = 0,
    val fromSurah: Int = 1,
    val fromAyah: Int = 1,
    val toSurah: Int = 1,
    val toAyah: Int = 1,
    val fromPage: Int? = null,
    val toPage: Int? = null,
    val ayahsCompleted: Int = 0,
    val stepsCompleted: Int = 0,
    val playCount: Int = 0,
    val pauseCount: Int = 0,
    val seekCount: Int = 0,
    val lastEventAt: Long = 0L,
    val status: String = "finalized",
    val reciterKey: String? = null,
    val reciterName: String? = null,
    val speed: Float? = null,
    val mode: String = "automatic",
    val ambientTone: String = "none",
    val ambientLevel: Int = 0,
    val volume: Int = 100,
    val enhancerEnabled: Boolean = false,
    val enhancerBoostDb: Double = 0.0,
    val enhancerBassDb: Double = 0.0,
    val enhancerTrebleDb: Double = 0.0,
    /**
     * Nullable on purpose: rows written before plan 05 shipped have no `completed` key at
     * all. An explicit `false` is a newer row that ended unfinished; an absent key is a
     * legacy row whose `status` is the only statement of how it ended.
     */
    val completed: Boolean? = null,
    val markedManually: Boolean = false,
    val events: List<PresetEventDto> = emptyList(),
    val preset: PresetRefDto? = null,
) {
    /** A legacy `finalized` row predates the flag and was history; explicit `false` is not. */
    val isHistory: Boolean
        get() = completed ?: (status == PresetSittingStatus.FINALIZED.wire)
}

@Serializable
data class ProgressEntryDto(
    val surah: Int,
    val ayah: Int,
    val globalAyah: Int,
    val page: Int? = null,
    val plays: Int = 0,
    val listenedSec: Int = 0,
    val firstAt: Long,
    val lastAt: Long,
    val lastKind: String? = null,
)

@Serializable
data class SyncProgressRequest(
    val presetClientId: String,
    val entries: List<ProgressEntryDto>,
)

@Serializable
data class SyncProgressResponse(
    val presetClientId: String? = null,
    val received: Int = 0,
    val inserted: Int = 0,
    val merged: Int = 0,
)

/** A preset id the server acknowledged. */
@Serializable
data class PresetSyncMapping(val clientId: String, val serverId: String? = null)

/**
 * Conversion in both directions, tolerant on the way in.
 *
 * `fromWire` is where a preset from a newer server or an older build stops being able to
 * hurt anything: unknown step kinds are dropped rather than guessed at, and the result is
 * run through [Preset.sanitized] so the player never receives a step it cannot play.
 */
object PresetCodec {

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun toDto(preset: Preset): PresetDto = PresetDto(
        clientId = preset.clientId,
        name = preset.name,
        description = preset.description,
        mode = preset.mode.wire,
        steps = preset.steps.map(::toDto),
        reciterKey = preset.reciterKey,
        autoAdvance = preset.autoAdvance,
        ayahGapMs = preset.ayahGapMs,
        isDefault = preset.isDefault,
        isArchived = preset.isArchived,
        updatedAtMs = preset.updatedAtMs,
    )

    fun toDto(step: PresetStep): PresetStepDto = PresetStepDto(
        kind = step.kind.wire,
        textKey = step.textKey,
        repeat = step.repeat,
        speed = step.speed,
        gapMs = step.gapMs,
        languageCode = step.languageCode,
        reciterKey = step.reciterKey,
        audioEditionKey = step.audioEditionKey,
        pauseFromVerse = step.pauseFromVerse,
    )

    /**
     * A step the enum does not recognise yields `null` and is dropped by the caller. The
     * alternative — mapping an unknown kind to `ayah` — would play the verse where the user
     * expected a translation, which is worse than playing less.
     */
    fun stepOf(dto: PresetStepDto): PresetStep? {
        val kind = PresetStepKind.fromWire(dto.kind) ?: return null
        return PresetStep(
            kind = kind,
            textKey = dto.textKey,
            repeat = dto.repeat,
            speed = dto.speed,
            gapMs = dto.gapMs,
            languageCode = dto.languageCode,
            reciterKey = dto.reciterKey,
            audioEditionKey = dto.audioEditionKey,
            pauseFromVerse = dto.pauseFromVerse,
        )
    }

    fun presetOf(dto: PresetDto): Preset = Preset.sanitized(
        clientId = dto.clientId,
        name = dto.name,
        description = dto.description,
        mode = PresetMode.fromWire(dto.mode),
        steps = dto.steps.mapNotNull(::stepOf),
        reciterKey = dto.reciterKey,
        autoAdvance = dto.autoAdvance,
        ayahGapMs = dto.ayahGapMs,
        isDefault = dto.isDefault,
        isArchived = dto.isArchived,
        revision = dto.revision ?: 1,
        updatedAtMs = dto.updatedAtMs,
    )

    // ---- local storage: steps and events as JSON ------------------------------

    fun encodeSteps(steps: List<PresetStep>): String =
        json.encodeToString(steps.map(::toDto))

    fun stepsOf(stepsJson: String?): List<PresetStep> {
        if (stepsJson.isNullOrBlank()) return emptyList()
        val decoded = runCatching { json.decodeFromString<List<PresetStepDto>>(stepsJson) }.getOrNull()
        return decoded?.mapNotNull(::stepOf).orEmpty()
    }

    fun encodeEvents(events: List<PresetEvent>): String =
        json.encodeToString(events.map(::toDto))

    fun eventsOf(eventsJson: String?): List<PresetEvent> {
        if (eventsJson.isNullOrBlank()) return emptyList()
        val decoded = runCatching { json.decodeFromString<List<PresetEventDto>>(eventsJson) }.getOrNull()
        return decoded?.mapNotNull(::eventOf).orEmpty()
    }

    fun toDto(event: PresetEvent): PresetEventDto = PresetEventDto(
        kind = event.kind.wire,
        at = event.at,
        surah = event.surah,
        ayah = event.ayah,
        stepIndex = event.stepIndex,
    )

    fun eventOf(dto: PresetEventDto): PresetEvent? {
        val kind = PresetEventKind.fromWire(dto.kind) ?: return null
        return PresetEvent(kind = kind, at = dto.at, surah = dto.surah, ayah = dto.ayah, stepIndex = dto.stepIndex)
    }

    // ---- sittings -------------------------------------------------------------

    fun toDto(sitting: PresetSitting): PresetSittingDto = PresetSittingDto(
        clientId = sitting.clientId,
        presetClientId = sitting.presetClientId,
        presetName = sitting.presetName,
        startedAt = sitting.startedAt,
        endedAt = sitting.endedAt,
        activeSec = sitting.activeSec,
        fromSurah = sitting.fromSurah,
        fromAyah = sitting.fromAyah,
        toSurah = sitting.toSurah,
        toAyah = sitting.toAyah,
        fromPage = sitting.fromPage,
        toPage = sitting.toPage,
        ayahsCompleted = sitting.ayahsCompleted,
        stepsCompleted = sitting.stepsCompleted,
        playCount = sitting.playCount,
        pauseCount = sitting.pauseCount,
        seekCount = sitting.seekCount,
        lastEventAt = sitting.lastEventAt,
        status = sitting.status.wire,
        reciterKey = sitting.reciterKey,
        reciterName = sitting.reciterName,
        speed = sitting.speed,
        mode = sitting.mode.wire,
        ambientTone = sitting.conditions.ambientTone,
        ambientLevel = sitting.conditions.ambientLevel,
        volume = sitting.conditions.volume,
        enhancerEnabled = sitting.conditions.enhancerEnabled,
        enhancerBoostDb = sitting.conditions.enhancerBoostDb,
        enhancerBassDb = sitting.conditions.enhancerBassDb,
        enhancerTrebleDb = sitting.conditions.enhancerTrebleDb,
        completed = sitting.completed,
        markedManually = sitting.markedManually,
        events = sitting.events.map(::toDto),
    )

    fun sittingOf(dto: PresetSittingDto): PresetSitting = PresetSitting(
        clientId = dto.clientId,
        presetClientId = dto.presetClientId,
        presetName = dto.presetName,
        startedAt = dto.startedAt,
        endedAt = dto.endedAt,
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
        status = PresetSittingStatus.fromWire(dto.status),
        reciterKey = dto.reciterKey,
        reciterName = dto.reciterName,
        speed = dto.speed ?: 1f,
        mode = PresetMode.fromWire(dto.mode),
        conditions = PlaybackConditions.sanitized(
            ambientTone = dto.ambientTone,
            ambientLevel = dto.ambientLevel,
            volume = dto.volume,
            enhancerEnabled = dto.enhancerEnabled,
            enhancerBoostDb = dto.enhancerBoostDb,
            enhancerBassDb = dto.enhancerBassDb,
            enhancerTrebleDb = dto.enhancerTrebleDb,
        ),
        completed = dto.completed,
        markedManually = dto.markedManually,
        events = dto.events.mapNotNull(::eventOf),
    )

    // ---- coverage -------------------------------------------------------------

    fun toDto(progress: AyahProgress): ProgressEntryDto = ProgressEntryDto(
        surah = progress.surah,
        ayah = progress.ayah,
        globalAyah = progress.globalAyah,
        page = progress.page,
        plays = progress.plays,
        listenedSec = progress.listenedSec,
        firstAt = progress.firstAt,
        lastAt = progress.lastAt,
        lastKind = progress.lastKind,
    )
}
