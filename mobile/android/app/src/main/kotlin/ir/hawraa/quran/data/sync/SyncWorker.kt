package ir.hawraa.quran.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.hawraa.quran.data.repository.AuthRepository
import ir.hawraa.quran.domain.auth.AuthState
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Background sync to the Lesan backend: reading sessions, presets, preset sittings and
 * coverage.
 *
 * Everything is already safe in Room before this runs, so the worker is pure catch-up: a
 * failure only means "try again later", never data loss.
 */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val sync: ReadingSessionSync,
    private val presetSync: PresetSync,
    private val auth: AuthRepository,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        // A guest has no account to upload to; rows wait locally until the reader signs in.
        if (auth.state.value !is AuthState.SignedIn) return Result.success()
        // Both streams always run: a preset failure must not block session upload, and vice
        // versa. The result is "retry" only when something actually failed.
        val sessions = sync.syncPending()
        val presets = presetSync.syncPending()
        return if (sessions.isSuccess && presets.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK_NAME = "hawraa-sync-periodic"
        const val UNIQUE_IMMEDIATE_WORK_NAME = "hawraa-sync-now"
        const val PERIOD_HOURS = 6L
    }
}

/**
 * Owns the WorkManager schedule. Kept out of the worker so callers (app start, after a
 * session finalizes) ask for "sync please" without knowing about constraints.
 */
/** Whether a sync may push rows; supplied by the account state, not guessed by callers. */
fun interface SignedInGate {
    fun isSignedIn(): Boolean
}

@Singleton
class SyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val signedIn: SignedInGate,
) {
    constructor(context: Context) : this(context, SignedInGate { true })

    private val networkOnly = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Coalesced periodic catch-up; KEEP so the existing window is not reset. */
    fun schedulePeriodic() {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(
            SyncWorker.PERIOD_HOURS,
            TimeUnit.HOURS,
        )
            .setConstraints(networkOnly)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            SyncWorker.UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    /**
     * Asks for an immediate push, e.g. right after a session is finalized. A request that is
     * already running covers this call; a queued one that is parked in retry backoff is replaced,
     * so a reader action never waits out an old failure's backoff.
     */
    suspend fun requestImmediate() {
        if (!signedIn.isSignedIn()) return
        val workManager = WorkManager.getInstance(context)
        val running = workManager
            .getWorkInfosForUniqueWorkFlow(SyncWorker.UNIQUE_IMMEDIATE_WORK_NAME)
            .first()
            .any { it.state == WorkInfo.State.RUNNING }
        if (running) return

        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(networkOnly)
            .build()

        workManager.enqueueUniqueWork(
            SyncWorker.UNIQUE_IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}
