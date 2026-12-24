package ir.hawraa.quran

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.repository.SettingsRepository
import ir.hawraa.quran.domain.AppLanguage
import ir.hawraa.quran.domain.ThemeMode
import ir.hawraa.quran.domain.audio.DEFAULT_TONE_LEVEL
import ir.hawraa.quran.domain.preset.BuiltInPresets
import ir.hawraa.quran.domain.settings.QuranFace
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The language preference round-trips through DataStore. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SettingsRepositoryTest {

    private fun dataStore(): DataStore<Preferences> {
        val context = ApplicationProvider.getApplicationContext<Application>()
        return PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        ) {
            File(context.cacheDir, "settings-${System.nanoTime()}.preferences_pb")
        }
    }

    private fun context(): Application = ApplicationProvider.getApplicationContext()

    private fun repository(): SettingsRepository = SettingsRepository(dataStore(), context())

    @Test
    fun app_language_round_trips() = runBlocking {
        val repository = repository()
        assertEquals(AppLanguage.PERSIAN, repository.appLanguage.first())
        repository.setAppLanguage(AppLanguage.ENGLISH)
        assertEquals(AppLanguage.ENGLISH, repository.appLanguage.first())
        repository.setAppLanguage(AppLanguage.SYSTEM)
        assertEquals(AppLanguage.SYSTEM, repository.appLanguage.first())
    }

    /**
     * The layout preset defaults to the dual built-in, a retired plain-layout sentinel resolves to
     * it too, and a named preset round-trips.
     */
    @Test
    fun layout_preset_defaults_to_dual_then_honours_the_choice() = runBlocking {
        val repository = repository()
        // Never chose → the dual built-in is the active layout.
        assertEquals(BuiltInPresets.DEFAULT_LAYOUT_CLIENT_ID, repository.layoutPresetId.first())
        // A legacy "Default layout" sentinel from an older build → the dual built-in.
        repository.setLayoutPreset(BuiltInPresets.MANUAL_CLIENT_ID)
        assertEquals(BuiltInPresets.MANUAL_CLIENT_ID, repository.layoutPresetId.first())
    }

    @Test
    fun a_legacy_plain_layout_choice_resolves_to_the_default() = runBlocking {
        val store = dataStore()
        store.edit { prefs ->
            prefs[stringPreferencesKey("reader_layout_preset")] = "default"
        }
        val repository = SettingsRepository(store, context())
        assertEquals(BuiltInPresets.DEFAULT_LAYOUT_CLIENT_ID, repository.layoutPresetId.first())
    }

    /**
     * Round 16: what a **fresh install** opens on. These are the owner's defaults and each is a
     * product decision, so they are pinned together — a change to any of them should fail here and
     * be argued for, not slip in.
     */
    @Test
    fun a_fresh_install_opens_on_the_owner_defaults() = runBlocking {
        val repository = repository()
        // 1. Dark reading surface.
        assertEquals(ThemeMode.DARK, repository.themeMode.first())
        // 2. The jungle bed, at a level that is actually audible.
        val audio = repository.audioEffects.first()
        assertEquals("forest", audio.toneId)
        assertTrue("a default bed at zero is silence", audio.toneLevel > 0)
        assertEquals(DEFAULT_TONE_LEVEL, audio.toneLevel)
        // 3. Ansarian + Maleki on the page, i.e. the dual layout.
        assertEquals(BuiltInPresets.DUAL_CLIENT_ID, repository.layoutPresetId.first())
        // 4. No pinned reciter: the catalogue's `defaultReciter` (Shakernejad) answers instead, so
        //    updating the voice list cannot strand a stale key in DataStore.
        assertNull(repository.recitationSettings.first().reciterKey)
        // 5. The mushaf face is واضح, and it is the first entry so the gallery offers it first.
        assertEquals(QuranFace.VAZEH, repository.readingSettings.first().quranFace)
        assertEquals(QuranFace.VAZEH, QuranFace.entries.first())
        // 6. Diacritics are crimson (burgundy) by default.
        assertEquals(
            ir.hawraa.quran.domain.settings.DiacriticInk.BURGUNDY,
            repository.readingSettings.first().diacriticInk,
        )
    }

    /**
     * Round 18: the owner reinstalled the app and still heard the **old** bed. `allowBackup` is on,
     * so Android restored `hawraa_settings` — including `ambient_tone_id` — and the new default
     * never applied. The migration carries it forward for a device that never chose one.
     */
    @Test
    fun a_restored_file_with_the_old_default_moves_to_the_new_bed() = runBlocking {
        val store = dataStore()
        // What an older build left behind: the generated room tone, level 0, no choice flag.
        store.edit { prefs ->
            prefs[stringPreferencesKey("ambient_tone_id")] = "room"
            prefs[intPreferencesKey("ambient_tone_level")] = 0
        }
        val repository = SettingsRepository(store, context())
        repository.applyAmbientDefaultsMigration()
        val audio = repository.audioEffects.first()
        assertEquals("forest", audio.toneId)
        assertEquals(DEFAULT_TONE_LEVEL, audio.toneLevel)
    }

    /** A bed the reader picked — even the previous default — is theirs and is never overwritten. */
    @Test
    fun the_migration_never_overrides_a_choice() = runBlocking {
        val store = dataStore()
        val repository = SettingsRepository(store, context())
        repository.setAmbientTone("ocean")
        repository.setAmbientLevel(60)
        repository.applyAmbientDefaultsMigration()
        val audio = repository.audioEffects.first()
        assertEquals("ocean", audio.toneId)
        assertEquals(60, audio.toneLevel)
    }

    /**
     * The first-launch tour is shown exactly once: absent means "not seen yet" (so a fresh install
     * opens on the tutorial), and dismissing it writes a flag that never flips back.
     */
    @Test
    fun onboarding_seen_defaults_to_false_and_round_trips() = runBlocking {
        val repository = repository()
        assertTrue("a fresh install has not seen the tour", !repository.onboardingSeen.first())
        repository.setOnboardingSeen()
        assertTrue(repository.onboardingSeen.first())
    }

    /**
     * Round 26: the owner removed and reinstalled the app and the tour never appeared again —
     * `allowBackup` restored `onboarding_seen = true`. A reinstall (firstInstall == lastUpdate)
     * must clear the restored flag; an ordinary update (lastUpdate > firstInstall) must keep it.
     */
    @Test
    fun a_reinstall_clears_the_restored_onboarding_flag_but_an_update_keeps_it() = runBlocking {
        val store = dataStore()
        val repository = SettingsRepository(store, context())
        val marker = File(context().cacheDir, "onboarding-marker-${System.nanoTime()}")

        // What Auto Backup restores on a reinstall: the flag is already true.
        store.edit { prefs -> prefs[booleanPreferencesKey("onboarding_seen")] = true }

        // An app update: the marker is absent on the new build's first run, but the install
        // timestamps differ — the reader has already seen the tour, so it stays dismissed.
        repository.applyOnboardingInstallReset(
            firstInstallTime = 1_000L,
            lastUpdateTime = 2_000L,
            marker = marker,
        )
        assertEquals(true, store.data.first()[booleanPreferencesKey("onboarding_seen")])
        assertEquals("1000", marker.readText().trim())

        // A reinstall: the marker was wiped with the app and the timestamps are equal.
        marker.delete()
        repository.applyOnboardingInstallReset(
            firstInstallTime = 3_000L,
            lastUpdateTime = 3_000L,
            marker = marker,
        )
        assertNull(store.data.first()[booleanPreferencesKey("onboarding_seen")])
        assertEquals("3000", marker.readText().trim())

        // A later launch of the same install is a single marker read and never touches the flag.
        repository.setOnboardingSeen()
        repository.applyOnboardingInstallReset(
            firstInstallTime = 3_000L,
            lastUpdateTime = 3_000L,
            marker = marker,
        )
        assertEquals(true, store.data.first()[booleanPreferencesKey("onboarding_seen")])
    }

    /** One migration per generation: a later choice survives a second call. */
    @Test
    fun the_migration_runs_once() = runBlocking {
        val repository = repository()
        repository.applyAmbientDefaultsMigration()
        repository.setAmbientTone("rain")
        repository.applyAmbientDefaultsMigration()
        assertEquals("rain", repository.audioEffects.first().toneId)
    }

    @Test
    fun guest_mode_defaults_to_false_and_round_trips() = runBlocking {
        val repository = repository()
        assertFalse(repository.guestMode.first())
        repository.setGuestMode(true)
        assertTrue(repository.guestMode.first())
        repository.setGuestMode(false)
        assertFalse(repository.guestMode.first())
    }
}
