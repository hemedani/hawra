package ir.hawraa.quran

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.repository.SettingsRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.preset.BuiltInPresets
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The language preference round-trips through DataStore. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SettingsRepositoryTest {

    private fun repository(): SettingsRepository {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) {
            File(context.cacheDir, "settings-${System.nanoTime()}.preferences_pb")
        }
        return SettingsRepository(dataStore)
    }

    @Test
    fun app_language_round_trips() = runBlocking {
        val repository = repository()
        assertEquals(AppLanguage.SYSTEM, repository.appLanguage.first())
        repository.setAppLanguage(AppLanguage.PERSIAN)
        assertEquals(AppLanguage.PERSIAN, repository.appLanguage.first())
        repository.setAppLanguage(AppLanguage.ENGLISH)
        assertEquals(AppLanguage.ENGLISH, repository.appLanguage.first())
    }

    /**
     * The layout-preset sentinel (plan 10 MD3): a fresh reader gets the dual, an explicit "plain"
     * choice gets the bare arrangement, and a named preset round-trips.
     */
    @Test
    fun layout_preset_defaults_to_dual_then_honours_the_choice() = runBlocking {
        val repository = repository()
        // Never chose → the dual built-in is the active layout.
        assertEquals(BuiltInPresets.DEFAULT_LAYOUT_CLIENT_ID, repository.layoutPresetId.first())
        // Chose the plain "Default layout" row → null (bare verse + first translation).
        repository.setLayoutPreset(null)
        assertNull(repository.layoutPresetId.first())
        // Chose a specific preset → that id.
        repository.setLayoutPreset(BuiltInPresets.SINGLE_CLIENT_ID)
        assertEquals(BuiltInPresets.SINGLE_CLIENT_ID, repository.layoutPresetId.first())
    }
}
