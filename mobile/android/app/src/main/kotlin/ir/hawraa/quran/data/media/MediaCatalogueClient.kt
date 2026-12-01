package ir.hawraa.quran.data.media

import ir.hawraa.quran.data.download.DownloadCodec
import ir.hawraa.quran.data.download.ManifestDto
import ir.hawraa.quran.data.remote.LesanClient
import ir.hawraa.quran.data.repository.AuthRepository
import ir.hawraa.quran.di.ServerUrl
import ir.hawraa.quran.domain.download.DownloadManifest
import ir.hawraa.quran.domain.download.DownloadScope
import ir.hawraa.quran.domain.media.MediaContentType
import ir.hawraa.quran.domain.media.MediaEdition
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The read side of the media catalogue: `mediaEdition/gets`.
 *
 * Fetched, not bundled, for the same reason the recitation catalogue is: which guya source is
 * verified changes without a release. The app keeps no URL logic of its own — it asks, then plays
 * what it is told. Stateless: whatever is remembered (which files are on disk) belongs to the
 * download layer, not here.
 */
@Singleton
class MediaCatalogueClient @Inject constructor(
    private val client: LesanClient,
    private val auth: AuthRepository,
    @ServerUrl private val serverUrl: String,
) {
    suspend fun editions(contentType: MediaContentType? = null): Result<List<MediaEdition>> {
        val token = auth.token()
            ?: return Result.failure(IllegalStateException("not signed in"))

        val set = buildJsonObject {
            if (contentType != null) put("contentType", contentType.wire)
        }
        // Lesan answers a missing projection with pure fields only. The download picker needs the
        // granularity, the templates and the bitrate, so ask for them explicitly.
        val get = buildJsonObject {
            put("key", 1)
            put("contentType", 1)
            put("labelFa", 1)
            put("labelEn", 1)
            put("granularity", 1)
            put("urlTemplate", 1)
            put("mirrorTemplate", 1)
            put("fallbackTemplates", 1)
            put("fileExtension", 1)
            put("language", 1)
            put("textKey", 1)
            put("narrator", 1)
            put("availability", 1)
            put("isDefault", 1)
            put("bitrateKbps", 1)
        }
        val response = client.callAct(
            model = "mediaEdition",
            act = "gets",
            set = set,
            get = get,
            token = token,
        )
        return response.mapCatching { body ->
            MediaCodec.json
                .decodeFromJsonElement(ListSerializer(MediaEditionDto.serializer()), body)
                .mapNotNull(MediaCodec::editionOf)
                .filter { it.key.isNotBlank() }
        }
    }

    /**
     * The exact files a spoken edition needs over [scope] — the media sibling of
     * `recitationEditions/getDownloadManifest`.
     *
     * The server refuses an unverified edition, so this cannot queue a half-populated source. The
     * manifest carries the media key as the "reciter" key in the download table (plan 08 AD32).
     */
    suspend fun manifest(media: MediaEdition, scope: DownloadScope): Result<DownloadManifest> {
        val token = auth.token()
            ?: return Result.failure(IllegalStateException("not signed in"))

        val set = buildJsonObject {
            put("editionKey", media.key)
            put("scope", scope.wire)
            when (scope) {
                is DownloadScope.Ayah -> {
                    put("surah", scope.surah)
                    put("ayah", scope.ayah)
                }

                is DownloadScope.Surah -> put("surah", scope.surah)
                is DownloadScope.Juz -> put("juz", scope.number)
                is DownloadScope.Range -> {
                    put("fromSurah", scope.fromSurah)
                    put("fromAyah", scope.fromAyah)
                    put("toSurah", scope.toSurah)
                    put("toAyah", scope.toAyah)
                }
            }
        }

        val response = client.callAct(
            model = "mediaEdition",
            act = "getDownloadManifest",
            set = set,
            token = token,
        )
        return response.mapCatching { body ->
            val dto = DownloadCodec.json.decodeFromJsonElement(ManifestDto.serializer(), body)
            DownloadCodec.manifestOf(dto, scope, media.key, serverUrl)
        }
    }
}
