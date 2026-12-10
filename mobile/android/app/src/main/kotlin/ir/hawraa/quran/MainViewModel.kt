package ir.hawraa.quran

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.hawraa.quran.data.repository.SettingsRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.MotionSetting
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.settings.QuranFace
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class MainViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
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

    /**
     * The mushaf face, hoisted to the shell so every screen that draws scripture (reader, home,
     * player, settings preview) draws the same one. It lives in the reading settings, so the
     * settings screen only has to save it.
     */
    val quranFace: StateFlow<QuranFace> = settingsRepository.readingSettings
        .map { it.quranFace }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = QuranFace.DEFAULT,
        )
}