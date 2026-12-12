package ir.hawraa.quran.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.data.quran.RecitationRepository
import ir.hawraa.quran.data.repository.SettingsRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.MotionSetting
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.settings.DiacriticInk
import ir.hawraa.quran.domain.settings.LetterInk
import ir.hawraa.quran.domain.settings.QuranFace
import ir.hawraa.quran.domain.recitation.Reciter
import ir.hawraa.quran.domain.settings.ReadingSettings
import ir.hawraa.quran.domain.settings.RecitationSettings
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    contentRepository: QuranContentRepository,
    recitationRepository: RecitationRepository,
) : ViewModel() {
    val themeMode: StateFlow<ThemeMode> = settingsRepository.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ThemeMode.DEFAULT,
    )

    val appLanguage: StateFlow<AppLanguage> = settingsRepository.appLanguage.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppLanguage.DEFAULT,
    )

    val motionSetting: StateFlow<MotionSetting> = settingsRepository.motionSetting.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MotionSetting.DEFAULT,
    )

    val hapticsEnabled: StateFlow<Boolean> = settingsRepository.hapticsEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = true,
    )

    val liveBackgroundEnabled: StateFlow<Boolean> = settingsRepository.liveBackgroundEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = true,
    )

    val readingSettings: StateFlow<ReadingSettings> = settingsRepository.readingSettings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ReadingSettings(),
    )

    /**
     * Sample line for the live preview. Taken from the bundled asset (never typed into code) so
     * the preview always shows the real text — and 2:2 on purpose: it carries both a dagger alef
     * (ٱلۡكِتَٰبُ) and two ۛ signs, so the letter ink, the mark ink and the waqf inks are all
     * visible while the reader is choosing them.
     */
    private val _previewText = MutableStateFlow("")
    val previewText: StateFlow<String> = _previewText.asStateFlow()

    /** Bundled translations, in the order the mushaf registers them. */
    private val _translations = MutableStateFlow<List<ir.hawraa.quran.domain.quran.ContentLayer>>(emptyList())
    val translations: StateFlow<List<ir.hawraa.quran.domain.quran.ContentLayer>> =
        _translations.asStateFlow()

    val recitation: StateFlow<RecitationSettings> = settingsRepository.recitationSettings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = RecitationSettings(),
    )

    /** Empty until the bundled catalogue loads; the section hides itself meanwhile. */
    private val _reciters = MutableStateFlow<List<Reciter>>(emptyList())
    val reciters: StateFlow<List<Reciter>> = _reciters.asStateFlow()

    init {
        viewModelScope.launch {
            val content = contentRepository.content()
            _translations.value = content.layers.filter {
                it.kind == ir.hawraa.quran.domain.quran.LayerKind.TRANSLATION
            }
            _previewText.value = content.pages
                .asSequence()
                .flatMap { it.verses.asSequence() }
                .firstOrNull { it.key == PREVIEW_VERSE }
                ?.textUthmani
                ?: content.basmalaUthmani
        }
        viewModelScope.launch {
            _reciters.value = recitationRepository.catalog().reciters
        }
    }

    fun setReciter(key: String?) {
        viewModelScope.launch { settingsRepository.setReciter(key) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setAppLanguage(language) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setMotionSetting(setting: MotionSetting) {
        viewModelScope.launch { settingsRepository.setMotionSetting(setting) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticsEnabled(enabled) }
    }

    fun setLiveBackgroundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLiveBackgroundEnabled(enabled) }
    }

    fun setFontSize(sp: Int) {
        viewModelScope.launch { settingsRepository.setFontSize(sp) }
    }

    fun setDefaultTranslation(key: String?) {
        viewModelScope.launch { settingsRepository.setDefaultTranslation(key) }
    }

    fun setShowTranslation(show: Boolean) {
        viewModelScope.launch { settingsRepository.setShowTranslation(show) }
    }

    fun setLetterInk(ink: LetterInk) {
        viewModelScope.launch { settingsRepository.setLetterInk(ink) }
    }

    fun setDiacriticInk(ink: DiacriticInk) {
        viewModelScope.launch { settingsRepository.setDiacriticInk(ink) }
    }

    fun setQuranFace(face: QuranFace) {
        viewModelScope.launch { settingsRepository.setQuranFace(face) }
    }

    private companion object {
        /** Al-Baqarah 2 — short, and rich in every layer the preview must show. */
        const val PREVIEW_VERSE = "2:2"
    }
}
