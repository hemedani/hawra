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

    /**
     * Downloads one pack, verifies it, installs it, and invalidates the merged content.
     *
     * Two origins, mirroring the audio chain (plan 10): the backend's own mirror first (the pack
     * bytes, verified against the catalogue sha256); if the server is unreachable and the pack names
     * a single-file upstream, rebuild it from the raw source text, verified against the source
     * sha256. A pack with no upstream (the paginated tafsir) stays backend-only.
     */
    suspend fun download(entry: ContentPackEntry): Result<Unit> =
        runCatching { installFromMirror(entry) }
            .recoverCatching { mirrorError ->
                if (!entry.hasFallback) throw mirrorError
                installFromUpstream(entry)
            }
            .onSuccess { content.invalidatePacks() }

    private suspend fun installFromMirror(entry: ContentPackEntry) {
        val bytes = fetch(entry)
        store.install(entry.key, bytes, entry.sha256).getOrThrow()
    }

    private suspend fun installFromUpstream(entry: ContentPackEntry) {
        val raw = withContext(Dispatchers.IO) {
            val response = http.get(entry.upstreamUrl)
            check(response.status.isSuccess()) { "content upstream failed: ${response.status}" }
            response.bodyAsBytes()
        }
        // The trust anchor is the recorded source checksum, not the pack sha (the pack is rebuilt
        // locally here, so its bytes differ from the mirror's serialisation).
        val rawSha = sha256(raw)
        if (!rawSha.equals(entry.sourceSha256, ignoreCase = true)) {
            error("content upstream failed source sha256 for ${entry.key}")
        }
        val verses = ContentPackCodec.tanzilVerses(raw.toString(Charsets.UTF_8))
        check(verses.isNotEmpty()) { "content upstream produced no verses for ${entry.key}" }
        val pack = ContentPackCodec.encodePack(entry, verses).toByteArray(Charsets.UTF_8)
        store.install(entry.key, pack, sha256(pack)).getOrThrow()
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
