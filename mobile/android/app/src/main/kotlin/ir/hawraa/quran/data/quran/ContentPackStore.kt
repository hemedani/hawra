package ir.hawraa.quran.data.quran

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import ir.hawraa.quran.di.ContentRoot
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Installed text packs as files under `filesDir/content/`, with a DataStore ledger (plan 09 AD41).
 *
 * Install never trusts the network: bytes go to a `.part` file, their sha256 is compared with the
 * catalogue, and only then are they renamed into place and recorded. Read re-verifies against the
 * ledger, so a file tampered with after install is dropped instead of merged into the scripture.
 */
@Singleton
class ContentPackStore @Inject constructor(
    @ContentRoot private val root: File,
    private val dataStore: DataStore<Preferences>,
) {
    private val ledgerKey = stringPreferencesKey(LEDGER_KEY)

    /** The installed keys, observed so the MEDIA tab and the reader can react to install/remove. */
    fun installed(): Flow<Set<String>> =
        dataStore.data
            .map { prefs -> ledgerOf(prefs[ledgerKey]).keys }
            .distinctUntilChanged()

    suspend fun installedNow(): Set<String> = installed().first()

    /** The file a key occupies. Package-visible so tests can tamper with it. */
    fun file(key: String): File = File(root, "$key.json")

    /** The verified pack JSON, or null when it is not installed, missing, or tampered with. */
    suspend fun read(key: String): String? = withContext(Dispatchers.IO) {
        val record = ledgerOf(readLedger())[key] ?: return@withContext null
        val file = file(key)
        if (!file.exists()) {
            dropLedger(key)
            return@withContext null
        }
        val bytes = file.readBytes()
        if (!sha256(bytes).equals(record.sha256, ignoreCase = true)) {
            file.delete()
            dropLedger(key)
            return@withContext null
        }
        bytes.toString(Charsets.UTF_8)
    }

    suspend fun install(key: String, bytes: ByteArray, expectedSha256: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(KEY_PATTERN.matches(key)) { "invalid pack key: $key" }
                val actual = sha256(bytes)
                if (!actual.equals(expectedSha256, ignoreCase = true)) {
                    throw IOException("pack $key failed sha256 verification")
                }
                root.mkdirs()
                val part = File(root, "$key.json.part")
                try {
                    part.writeBytes(bytes)
                    moveIntoPlace(part, file(key))
                } catch (t: Throwable) {
                    // A disk-full write or a failed move must not leave a stale `.part` behind.
                    part.delete()
                    throw t
                }
                recordInstalled(key, actual, bytes.size.toLong())
            }
        }

    private fun moveIntoPlace(part: File, target: File) {
        try {
            Files.move(
                part.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: IOException) {
            // Some filesystems refuse ATOMIC_MOVE; a replace is still a single visible step.
            Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /**
     * Re-verifies every ledger entry once, so a file tampered with or deleted out-of-band stops
     * reporting as installed. When [catalogueKeys] is non-empty, entries the current catalogue no
     * longer offers are pruned — an orphaned pack must not stay merged into the reader forever with
     * no way to remove it. An unreadable catalogue (empty [catalogueKeys]) only self-heals, never
     * wipes the reader's library.
     */
    suspend fun verifyInstalled(catalogueKeys: Set<String>) = withContext(Dispatchers.IO) {
        for (key in installedNow()) {
            if (catalogueKeys.isNotEmpty() && key !in catalogueKeys) {
                file(key).delete()
                File(root, "$key.json.part").delete()
                dropLedger(key)
            } else {
                read(key)
            }
        }
    }

    suspend fun remove(key: String) = withContext(Dispatchers.IO) {
        file(key).delete()
        File(root, "$key.json.part").delete()
        dropLedger(key)
    }

    private suspend fun recordInstalled(key: String, sha256: String, bytes: Long) {
        dataStore.edit { prefs ->
            val ledger = ledgerOf(prefs[ledgerKey]).toMutableMap()
            ledger[key] = InstalledPackDto(sha256 = sha256, bytes = bytes)
            prefs[ledgerKey] = encode(ledger)
        }
    }

    private suspend fun dropLedger(key: String) {
        dataStore.edit { prefs ->
            val ledger = ledgerOf(prefs[ledgerKey]).toMutableMap()
            if (ledger.remove(key) != null || ledger.isEmpty()) {
                prefs[ledgerKey] = encode(ledger)
            }
        }
    }

    private suspend fun readLedger(): String? = dataStore.data.first()[ledgerKey]

    private fun ledgerOf(raw: String?): Map<String, InstalledPackDto> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            ContentPackCodec.json.decodeFromString(LEDGER_SERIALIZER, raw)
        }.getOrDefault(emptyMap())
    }

    private fun encode(ledger: Map<String, InstalledPackDto>): String =
        ContentPackCodec.json.encodeToString(LEDGER_SERIALIZER, ledger)

    private companion object {
        const val LEDGER_KEY = "content_packs_v1"
        val KEY_PATTERN = Regex("^[A-Za-z0-9._-]+$")
        val LEDGER_SERIALIZER = MapSerializer(String.serializer(), InstalledPackDto.serializer())
    }
}

@Serializable
internal data class InstalledPackDto(
    val sha256: String = "",
    val bytes: Long = 0,
)

internal fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
