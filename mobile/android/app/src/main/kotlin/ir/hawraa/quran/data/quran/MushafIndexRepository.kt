package ir.hawraa.quran.data.quran

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.hawraa.quran.domain.quran.DivisionSpan
import ir.hawraa.quran.domain.quran.MushafIndex
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Decodes `assets/quran/mushaf-index.json` into the pure [MushafIndex].
 *
 * Separated from the repository so the JVM test can decode the committed asset without Android.
 * A malformed asset yields [MushafIndex.EMPTY]: a downloads picker that cannot name pages shows
 * nothing and disables the action, which is safer than guessing a span.
 */
object MushafIndexCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun decode(raw: String): MushafIndex {
        val dto = runCatching { json.decodeFromString<MushafIndexDto>(raw) }.getOrNull()
            ?: return MushafIndex.EMPTY
        return MushafIndex(
            pageCount = dto.pageCount,
            pages = dto.pages.map { it.toSpan() },
            hizbCount = dto.hizbCount,
            hizbs = dto.hizbs.map { it.toSpan() },
            quarterCount = dto.quarterCount,
            quarters = dto.quarters.map { it.toSpan() },
        )
    }

    @Serializable
    private data class MushafIndexDto(
        val pageCount: Int = 0,
        val hizbCount: Int = 0,
        val quarterCount: Int = 0,
        val pages: List<DivisionSpanDto> = emptyList(),
        val hizbs: List<DivisionSpanDto> = emptyList(),
        val quarters: List<DivisionSpanDto> = emptyList(),
    )

    @Serializable
    private data class DivisionSpanDto(
        val index: Int = 0,
        val fromSurah: Int = 0,
        val fromAyah: Int = 0,
        val toSurah: Int = 0,
        val toAyah: Int = 0,
        val ayahCount: Int = 0,
    ) {
        fun toSpan(): DivisionSpan = DivisionSpan(
            index = index,
            fromSurah = fromSurah,
            fromAyah = fromAyah,
            toSurah = toSurah,
            toAyah = toAyah,
            ayahCount = ayahCount,
        )
    }
}

/**
 * Single owner of the bundled mushaf partition. Offline by construction: the asset ships inside the
 * APK and is parsed once per process, then cached. Nothing here touches the network.
 */
@Singleton
class MushafIndexRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val mutex = Mutex()

    @Volatile
    private var cached: MushafIndex? = null

    suspend fun index(): MushafIndex =
        cached ?: mutex.withLock { cached ?: load().also { cached = it } }

    private suspend fun load(): MushafIndex = withContext(Dispatchers.IO) {
        runCatching {
            context.assets.open(ASSET_PATH).bufferedReader().use { it.readText() }
        }.map(MushafIndexCodec::decode).getOrDefault(MushafIndex.EMPTY)
    }

    private companion object {
        const val ASSET_PATH = "quran/mushaf-index.json"
    }
}
