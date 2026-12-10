package ir.hawraa.quran.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.MotionSetting
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.audio.AudioEffectsState
import ir.hawraa.quran.domain.audio.DEFAULT_TONE_ID
import ir.hawraa.quran.domain.audio.DEFAULT_VOLUME
import ir.hawraa.quran.domain.audio.normalizeTone
import ir.hawraa.quran.domain.audio.normalizeVolume
import ir.hawraa.quran.domain.audio.parseStoredEnhancer
import ir.hawraa.quran.domain.audio.parseToneId
import ir.hawraa.quran.domain.audio.patchEnhancer
import ir.hawraa.quran.domain.audio.serializeEnhancer
import ir.hawraa.quran.domain.preset.BuiltInPresets
import ir.hawraa.quran.domain.recitation.PlaybackSpeed
import ir.hawraa.quran.domain.settings.DiacriticInk
import ir.hawraa.quran.domain.settings.LetterInk
import ir.hawraa.quran.domain.settings.QuranFace
import ir.hawraa.quran.domain.settings.ReadingSettings
import ir.hawraa.quran.domain.settings.RecitationSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Persisted user preferences. Single owner — screens and ViewModels read/write
 * through this, never DataStore directly.
 *
 * Reading settings are stored as plain primitives (int/bool/string preset keys),
 * so a future palette change never invalidates a user's saved choice.
 */
@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val fontSizeKey = intPreferencesKey("reader_font_size_sp")
    private val showTranslationKey = booleanPreferencesKey("reader_show_translation")
    private val letterInkKey = stringPreferencesKey("reader_letter_ink")
    private val diacriticInkKey = stringPreferencesKey("reader_diacritic_ink")
    private val quranFaceKey = stringPreferencesKey("reader_quran_face")
    private val appLanguageKey = stringPreferencesKey("app_language")
    private val reciterKey = stringPreferencesKey("reciter_key")
    private val playbackSpeedKey = floatPreferencesKey("playback_speed")
    private val repeatAyahKey = booleanPreferencesKey("repeat_ayah")
    private val motionKey = stringPreferencesKey("motion_preference")
    private val hapticsKey = booleanPreferencesKey("haptics_enabled")
    private val layoutPresetKey = stringPreferencesKey("reader_layout_preset")
    private val volumeKey = intPreferencesKey("playback_volume")
    private val ambientToneKey = stringPreferencesKey("ambient_tone_id")
    private val ambientLevelKey = intPreferencesKey("ambient_tone_level")
    private val enhancerKey = stringPreferencesKey("audio_enhancer")

    val themeMode: Flow<ThemeMode> = dataStore.data.map { prefs ->
        ThemeMode.fromKey(prefs[themeKey])
    }

    val appLanguage: Flow<AppLanguage> = dataStore.data.map { prefs ->
        AppLanguage.fromKey(prefs[appLanguageKey])
    }

    val motionSetting: Flow<MotionSetting> = dataStore.data.map { prefs ->
        MotionSetting.fromKey(prefs[motionKey])
    }

    val hapticsEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[hapticsKey] ?: true
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        dataStore.edit { prefs -> prefs[appLanguageKey] = language.key }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs -> prefs[themeKey] = mode.key }
    }

    suspend fun setMotionSetting(setting: MotionSetting) {
        dataStore.edit { prefs -> prefs[motionKey] = setting.key }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[hapticsKey] = enabled }
    }

    val readingSettings: Flow<ReadingSettings> = dataStore.data.map { prefs ->
        ReadingSettings(
            fontSizeSp = (prefs[fontSizeKey] ?: ReadingSettings.DEFAULT_FONT_SIZE_SP)
                .coerceIn(ReadingSettings.MIN_FONT_SIZE_SP, ReadingSettings.MAX_FONT_SIZE_SP),
            showTranslation = prefs[showTranslationKey] ?: true,
            letterInk = LetterInk.fromKey(prefs[letterInkKey]),
            diacriticInk = DiacriticInk.fromKey(prefs[diacriticInkKey]),
            quranFace = QuranFace.fromKey(prefs[quranFaceKey]),
        )
    }

    suspend fun setFontSize(sp: Int) {
        dataStore.edit { prefs ->
            prefs[fontSizeKey] = sp.coerceIn(
                ReadingSettings.MIN_FONT_SIZE_SP,
                ReadingSettings.MAX_FONT_SIZE_SP,
            )
        }
    }

    suspend fun setShowTranslation(show: Boolean) {
        dataStore.edit { prefs -> prefs[showTranslationKey] = show }
    }

    suspend fun setLetterInk(ink: LetterInk) {
        dataStore.edit { prefs -> prefs[letterInkKey] = ink.key }
    }

    suspend fun setDiacriticInk(ink: DiacriticInk) {
        dataStore.edit { prefs -> prefs[diacriticInkKey] = ink.key }
    }

    suspend fun setQuranFace(face: QuranFace) {
        dataStore.edit { prefs -> prefs[quranFaceKey] = face.key }
    }

    val recitationSettings: Flow<RecitationSettings> = dataStore.data.map { prefs ->
        RecitationSettings(
            reciterKey = prefs[reciterKey],
            speed = PlaybackSpeed.fromValue(prefs[playbackSpeedKey] ?: PlaybackSpeed.NORMAL.value),
            repeatAyah = prefs[repeatAyahKey] ?: false,
        )
    }

    /** `null` clears the choice so the catalogue default applies again. */
    suspend fun setReciter(key: String?) {
        dataStore.edit { prefs ->
            if (key == null) prefs.remove(reciterKey) else prefs[reciterKey] = key
        }
    }

    suspend fun setPlaybackSpeed(speed: PlaybackSpeed) {
        dataStore.edit { prefs -> prefs[playbackSpeedKey] = speed.value }
    }

    suspend fun setRepeatAyah(repeat: Boolean) {
        dataStore.edit { prefs -> prefs[repeatAyahKey] = repeat }
    }

    /**
     * The preset currently arranging the reader's page (plan 03 D36).
     *
     * Three states, distinguished by the stored value (plan 10 MD3):
     *  - **absent** (never chose) → [BuiltInPresets.DEFAULT_LAYOUT_CLIENT_ID], the dual layout, so a
     *    fresh reader sees both translations;
     *  - the [BuiltInPresets.PLAIN_LAYOUT] sentinel → `null`, the bare verse + first-translation
     *    arrangement the layout sheet's "Default" row selects;
     *  - any other value → that preset's id.
     *
     * A preset id whose row no longer exists (deleted under an active layout) degrades to the default
     * arrangement at read time in the reader, never to a crash.
     */
    val layoutPresetId: Flow<String?> = dataStore.data.map { prefs ->
        when (val raw = prefs[layoutPresetKey]) {
            null -> BuiltInPresets.DEFAULT_LAYOUT_CLIENT_ID
            BuiltInPresets.PLAIN_LAYOUT -> null
            else -> raw.ifBlank { null }
        }
    }

    suspend fun setLayoutPreset(clientId: String?) {
        dataStore.edit { prefs ->
            prefs[layoutPresetKey] = clientId?.takeIf { it.isNotBlank() } ?: BuiltInPresets.PLAIN_LAYOUT
        }
    }

    /**
     * The device-only audio treatments. Absent keys fall back to full recitation volume,
     * no ambient bed, the default tone and a flat (off) enhancer — a fresh install must
     * not play into silence.
     */
    val audioEffects: Flow<AudioEffectsState> = dataStore.data.map { prefs ->
        AudioEffectsState(
            enhancer = parseStoredEnhancer(prefs[enhancerKey]),
            toneId = parseToneId(prefs[ambientToneKey] ?: DEFAULT_TONE_ID),
            toneLevel = normalizeTone((prefs[ambientLevelKey] ?: 0).toString()),
            volume = normalizeVolume((prefs[volumeKey] ?: DEFAULT_VOLUME).toString()),
            loaded = true,
        )
    }

    suspend fun setVolume(percent: Int) {
        dataStore.edit { prefs -> prefs[volumeKey] = percent.coerceIn(0, 100) }
    }

    suspend fun setAmbientTone(id: String) {
        dataStore.edit { prefs -> prefs[ambientToneKey] = parseToneId(id) }
    }

    suspend fun setAmbientLevel(level: Int) {
        dataStore.edit { prefs -> prefs[ambientLevelKey] = normalizeTone(level) }
    }

    suspend fun setEnhancer(
        enabled: Boolean? = null,
        boostDb: Double? = null,
        bassDb: Double? = null,
        trebleDb: Double? = null,
    ) {
        dataStore.edit { prefs ->
            val next = patchEnhancer(
                parseStoredEnhancer(prefs[enhancerKey]),
                enabled = enabled,
                boostDb = boostDb,
                bassDb = bassDb,
                trebleDb = trebleDb,
            )
            prefs[enhancerKey] = serializeEnhancer(next)
        }
    }
}
