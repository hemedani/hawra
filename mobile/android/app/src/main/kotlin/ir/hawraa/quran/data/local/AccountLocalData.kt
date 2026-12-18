package ir.hawraa.quran.data.local

import androidx.room.withTransaction
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Clears the rows that belong to one account when its session ends.
 *
 * Presets, their sittings and their coverage come from the server on the next sign-in, so a
 * signed-out device must not leak the previous account's library to the next reader. The
 * reading ledger (`reading_sessions`) is not account-scoped history and stays. One transaction
 * so a crash halfway cannot leave sittings pointing at presets that are gone.
 */
@Singleton
class AccountLocalData @Inject constructor(
    private val db: HawraaDatabase,
) {
    suspend fun clearPresetsAndHistory() {
        db.withTransaction {
            db.presetDao().clearAll()
            db.presetSessionDao().clearAll()
            db.presetProgressDao().clearAll()
        }
    }
}
