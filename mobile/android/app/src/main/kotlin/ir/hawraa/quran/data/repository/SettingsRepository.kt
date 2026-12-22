package ir.hawraa.quran.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.MotionSetting
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.audio.AudioEffectsState
import ir.hawraa.quran.domain.audio.DEFAULT_TONE_ID
import ir.hawraa.quran.domain.audio.DEFAULT_TONE_LEVEL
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
import kotlinx.coroutines.flow.first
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
    private val defaultTranslationKey = stringPreferencesKey("reader_default_translation")
    private val appLanguageKey = stringPreferencesKey("app_language")
    private val reciterKey = stringPreferencesKey("reciter_key")
    private val playbackSpeedKey = floatPreferencesKey("playback_speed")
    private val repeatAyahKey = booleanPreferencesKey("repeat_ayah")
    private val motionKey = stringPreferencesKey("motion_preference")
    private val hapticsKey = booleanPreferencesKey("haptics_enabled")
    private val liveBackgroundKey = booleanPreferencesKey("live_background_enabled")
    private val guestModeKey = booleanPreferencesKey("guest_mode")

    /**
     * Whether the first-launch tutorial has been dismissed (finished or skipped). Absent means
     * "never shown", which is what makes the tutorial appear once on a fresh install — and never
     * again, however the app is later reopened.
     */
    private val onboardingSeenKey = booleanPreferencesKey("onboarding_seen")
    private val layoutPresetKey = stringPreferencesKey("reader_layout_preset")
    private val volumeKey = intPreferencesKey("playback_volume")
    private val ambientToneKey = stringPreferencesKey("ambient_tone_id")
    private val ambientLevelKey = intPreferencesKey("ambient_tone_level")
    private val enhancerKey = stringPreferencesKey("audio_enhancer")

    /**
     * When the periodic support ask last appeared (epoch millis). The single stamp behind the
     * three-day cadence — see [supportToastLastShown]. Absent means "never shown".
     */
    private val supportToastLastShownKey = longPreferencesKey("support_toast_last_shown")

    /**
     * Whether the reader has ever moved the ambient controls themselves. Set by both setters, and
     * read only by [applyAmbientDefaultsMigration]: it is the difference between "this device still
     * shows the default we shipped" and "this device shows what the reader chose".
     */
    private val ambientChosenKey = booleanPreferencesKey("ambient_tone_chosen")

    /** Which generation of the install default this device has already been offered. */
    private val ambientDefaultsVersionKey = intPreferencesKey("ambient_defaults_version")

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

    /**
     * The live deep-sea scene behind Home (plan 23). On by default: the landing page is where the
     * app sets its tone, and the owner asked for the scene there. Anything that is not an explicit
     * `false` keeps it on, so a reader who has never opened Settings still sees it.
     */
    val liveBackgroundEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[liveBackgroundKey] ?: true
    }

    /** False until the reader finishes or skips the first-launch tutorial. */
    val onboardingSeen: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[onboardingSeenKey] ?: false
    }

    /** Marks the tutorial as seen. Idempotent: dismissing twice writes the same value. */
    suspend fun setOnboardingSeen() {
        dataStore.edit { prefs -> prefs[onboardingSeenKey] = true }
    }

    /** Whether the reader chose "enter without an account"; the gate opens for a guest. */
    val guestMode: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[guestModeKey] ?: false
    }

    suspend fun setGuestMode(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[guestModeKey] = enabled }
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

    suspend fun setLiveBackgroundEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[liveBackgroundKey] = enabled }
    }

    val readingSettings: Flow<ReadingSettings> = dataStore.data.map { prefs ->
        ReadingSettings(
            fontSizeSp = (prefs[fontSizeKey] ?: ReadingSettings.DEFAULT_FONT_SIZE_SP)
                .coerceIn(ReadingSettings.MIN_FONT_SIZE_SP, ReadingSettings.MAX_FONT_SIZE_SP),
            // Retired: the preset's arrangement decides which layers print. Kept true so a
            // stored `false` from an older build can no longer hide the default translation.
            showTranslation = true,
            letterInk = LetterInk.fromKey(prefs[letterInkKey]),
            diacriticInk = DiacriticInk.fromKey(prefs[diacriticInkKey]),
            quranFace = QuranFace.fromKey(prefs[quranFaceKey]),
            defaultTranslationKey = prefs[defaultTranslationKey]?.takeIf { it.isNotBlank() },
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

    /** `null` clears the choice so the first bundled translation applies again. */
    suspend fun setDefaultTranslation(key: String?) {
        dataStore.edit { prefs ->
            if (key == null) prefs.remove(defaultTranslationKey)
            else prefs[defaultTranslationKey] = key
        }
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
     *  - **absent** (never chose) → [BuiltInPresets.DEFAULT_LAYOUT_CLIENT_ID], the automatic layout, so a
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
     * the default ambient bed at its own install level, and a flat (off) enhancer — a fresh install
     * must not play into silence, and must not open with no bed either (round 16).
     */
    val audioEffects: Flow<AudioEffectsState> = dataStore.data.map { prefs ->
        AudioEffectsState(
            enhancer = parseStoredEnhancer(prefs[enhancerKey]),
            toneId = parseToneId(prefs[ambientToneKey] ?: DEFAULT_TONE_ID),
            toneLevel = normalizeTone((prefs[ambientLevelKey] ?: DEFAULT_TONE_LEVEL).toString()),
            volume = normalizeVolume((prefs[volumeKey] ?: DEFAULT_VOLUME).toString()),
            loaded = true,
        )
    }

    suspend fun setVolume(percent: Int) {
        dataStore.edit { prefs -> prefs[volumeKey] = percent.coerceIn(0, 100) }
    }

    suspend fun setAmbientTone(id: String) {
        dataStore.edit { prefs ->
            prefs[ambientToneKey] = parseToneId(id)
            prefs[ambientChosenKey] = true
        }
    }

    suspend fun setAmbientLevel(level: Int) {
        dataStore.edit { prefs ->
            prefs[ambientLevelKey] = normalizeTone(level)
            prefs[ambientChosenKey] = true
        }
    }

    /**
     * Carries a **changed install default** to a device that never chose otherwise (round 18).
     *
     * Why this exists: `android:allowBackup` is on, so uninstalling and reinstalling **restores**
     * `files/datastore/hawraa_settings.preferences_pb` from the device's Auto Backup. A new
     * [DEFAULT_TONE_ID] therefore never reaches a phone that had already run an older build — it
     * comes back with the old bed and looks like the change was never made. Android's backup rules
     * are file-level, so a single preference key cannot be excluded; the default is carried forward
     * here instead.
     *
     * The rules are deliberately narrow:
     *  - it runs **once** per [AMBIENT_DEFAULTS_VERSION], not on every launch;
     *  - it only writes when [ambientChosenKey] is unset — a reader who picked a bed, or moved the
     *    slider, keeps what they picked, even if that was the previous default;
     *  - it moves the **level** with the bed, because a restored level of `0` would make the new
     *    default silent and the migration would look broken.
     */
    suspend fun applyAmbientDefaultsMigration() {
        val prefs = dataStore.data.first()
        if ((prefs[ambientDefaultsVersionKey] ?: 0) >= AMBIENT_DEFAULTS_VERSION) return
        dataStore.edit { edit ->
            if (edit[ambientChosenKey] != true) {
                edit[ambientToneKey] = DEFAULT_TONE_ID
                edit[ambientLevelKey] = DEFAULT_TONE_LEVEL
            }
            edit[ambientDefaultsVersionKey] = AMBIENT_DEFAULTS_VERSION
        }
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

    /**
     * The epoch-millis stamp of the last time the periodic support ask was shown, or `null` when it has
     * never been shown. Read once at launch by the shell's support store to decide whether three days
     * have passed; written the moment the ask appears (never on dismiss), so the rhythm is measured from
     * appearance. Kept here because this repository is the single owner of persisted preferences.
     */
    suspend fun supportToastLastShown(): Long? = dataStore.data.first()[supportToastLastShownKey]

    suspend fun setSupportToastLastShown(millis: Long) {
        dataStore.edit { prefs -> prefs[supportToastLastShownKey] = millis }
    }

    private companion object {
        /**
         * Bumped whenever [DEFAULT_TONE_ID] or [DEFAULT_TONE_LEVEL] changes, so the new value reaches
         * a device that never chose one — see [applyAmbientDefaultsMigration].
         */
        const val AMBIENT_DEFAULTS_VERSION = 2
    }
}
