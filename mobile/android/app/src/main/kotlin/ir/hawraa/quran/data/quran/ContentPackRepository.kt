package ir.hawraa.quran.data.quran

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.hawraa.quran.di.ServerUrl
import ir.hawraa.quran.domain.quran.ContentPackEntry
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.isSuccess

/**
 * The acquisition side of optional written content (plan 09 AD40/AD43).
 *
 * The catalogue ships in the APK as references only; a pack's bytes are fetched from the backend's
 * static `/uploads/content/` path, exactly like recitation audio, and installed by
 * [ContentPackStore] only when its sha256 matches. No Lesan model or act is involved, so the
 * backend's database still stores no sacred text or translation content (D2).
 */
@Singleton
class ContentPackRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    @ServerUrl private val serverUrl: String,
    private val http: HttpClient,
    private val store: ContentPackStore,
    private val content: QuranContentRepository,
) {
    @Volatile
    private var cached: List<ContentPackEntry>? = null

    suspend fun catalogue(): List<ContentPackEntry> =
        cached ?: withContext(Dispatchers.IO) {
            val loaded = runCatching {
                val raw = context.assets.open(CATALOGUE_ASSET).bufferedReader().use { it.readText() }
                ContentPackCodec.catalogue(raw)
            }.getOrDefault(emptyList())
            cached = loaded
            loaded
        }

    fun installed(): Flow<Set<String>> = store.installed()

    suspend fun installedNow(): Set<String> = store.installedNow()

    /** Re-verifies installed packs once (see [ContentPackStore.verifyInstalled]). */
    suspend fun verifyInstalled(catalogueKeys: Set<String>) = store.verifyInstalled(catalogueKeys)

    /** Downloads one pack, verifies it, installs it, and invalidates the merged content. */
    suspend fun download(entry: ContentPackEntry): Result<Unit> {
        val bytes = runCatching { fetch(entry) }
            .getOrElse { return Result.failure(it) }
        val result = store.install(entry.key, bytes, entry.sha256)
        if (result.isSuccess) content.invalidatePacks()
        return result
    }

    suspend fun remove(key: String) {
        store.remove(key)
        content.invalidatePacks()
    }

    private suspend fun fetch(entry: ContentPackEntry): ByteArray = withContext(Dispatchers.IO) {
        val response = http.get(urlFor(entry))
        check(response.status.isSuccess()) { "content pack download failed: ${response.status}" }
        val bytes = response.bodyAsBytes()
        // The catalogue carries the exact size; refuse a short/long body before it is even hashed so
        // a misbehaving origin cannot make us buffer an unbounded payload or install a wrong file.
        if (entry.bytes > 0 && bytes.size.toLong() != entry.bytes) {
            error("content pack size mismatch: expected ${entry.bytes}, got ${bytes.size}")
        }
        bytes
    }

    private fun urlFor(entry: ContentPackEntry): String {
        val origin = serverUrl.trimEnd('/')
        val path = entry.path.let { if (it.startsWith("/")) it else "/$it" }
        return origin + path
    }

    private companion object {
        const val CATALOGUE_ASSET = "quran/content-catalogue.json"
    }
}
