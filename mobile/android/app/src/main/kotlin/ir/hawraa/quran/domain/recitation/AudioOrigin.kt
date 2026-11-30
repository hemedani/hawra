package ir.hawraa.quran.domain.recitation

/**
 * Where a playing verse's bytes actually came from.
 *
 * Plan 04 (backend) / plan 06 (here) let the app fall back to a third-party archive when this project's
 * own server is unreachable. The fallback must be **invisible in behaviour and visible in wording**:
 * playback continues silently, but the reader is entitled to know that what they are hearing is being
 * served by someone else, and the attribution screen has to name the right party.
 *
 * Classification is by host, not by a flag threaded through the call stack, because the URL is the only
 * fact that survives every path a track can take — `file://` from the download directory, a
 * server-relative template resolved against `SERVER_URL`, or an absolute archive URL. Deriving the
 * origin from the string that was actually handed to the player is the one version that cannot lie
 * about what was fetched.
 */
enum class AudioOrigin(val wire: String) {
    /** A verse already in the app's own download directory. No network at all. */
    DISK("disk"),

    /** This project's backend (`/uploads/recitation/…`) — the normal, preferred origin. */
    SELF("self"),

    /** Inoor / CRCIS, قرآن نور. */
    NOOR("noor"),

    /** The KetabMobin / Nasim Rezvan archive. */
    MOBIN("mobin"),

    /** AlQuran Cloud and anything not otherwise named. Better an honest "other" than a wrong label. */
    OTHER("other"),
    ;

    /**
     * Whether the reader should be told. Disk and our own server are the expected cases; anything else
     * means a fallback is in play and the dock says so.
     */
    val isFallback: Boolean get() = this != DISK && this != SELF

    companion object {
        /**
         * Classifies a URL the player was asked to open.
         *
         * Substring matching on the host is deliberate: the templates are authored in the catalogue and
         * the asset, so a bit-rate path or a directory may change without the host changing, and a
         * parsed `URI` would throw on a relative template that has not been resolved yet.
         */
        fun of(url: String): AudioOrigin = when {
            url.startsWith(FILE_SCHEME) -> DISK
            url.contains(HOST_NOOR, ignoreCase = true) -> NOOR
            url.contains(HOST_MOBIN, ignoreCase = true) -> MOBIN
            url.contains(HOST_CDN, ignoreCase = true) -> OTHER
            // A resolved `/uploads/...` path carries our own origin, whatever that origin is: LAN IP,
            // loopback or the deployed host. Matching the path, not the host, is what keeps this true
            // when `SERVER_URL` changes between builds.
            url.contains(MIRROR_PATH_MARKER) -> SELF
            else -> OTHER
        }

        private const val FILE_SCHEME = "file://"
        private const val HOST_NOOR = "apiquran.inoor.ir"
        private const val HOST_MOBIN = "asset.nasimrezvan.com"
        private const val HOST_CDN = "cdn.islamic.network"

        /** The mirrored tree's public prefix; must equal `RECITATION_PUBLIC_PREFIX` in the backend. */
        const val MIRROR_PATH_MARKER = "/uploads/recitation/"
    }
}
