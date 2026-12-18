package ir.hawraa.quran.data.local

/**
 * Sync state machine for a locally recorded row.
 * pending → syncing → synced | failed. Failed rows stay queued for retry.
 */
enum class SyncStatus(val key: String) {
    PENDING("pending"),
    SYNCING("syncing"),
    SYNCED("synced"),
    FAILED("failed"),

    /**
     * A local tombstone for a history row the reader deleted: the row is hidden everywhere the
     * reader looks and only the sync engine sees it, until `presetSession/delete` acknowledges
     * it and the row is removed for good.
     */
    DELETED("deleted"),
    ;

    companion object {
        fun fromKey(key: String): SyncStatus = entries.firstOrNull { it.key == key } ?: PENDING
    }
}