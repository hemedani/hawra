package ir.hawraa.quran.data.sync

import android.content.Context
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Whether an immediate sync is currently queued or running on this device. */
interface SyncMonitor {
    val isSyncing: Flow<Boolean>
}

@Singleton
class WorkManagerSyncMonitor @Inject constructor(
    @ApplicationContext context: Context,
) : SyncMonitor {
    override val isSyncing: Flow<Boolean> = WorkManager.getInstance(context)
        .getWorkInfosForUniqueWorkFlow(SyncWorker.UNIQUE_IMMEDIATE_WORK_NAME)
        .map { infos -> infos.any { it.state.isActiveSync() } }
        .distinctUntilChanged()
}

/**
 * Only a request the worker is actually executing counts as syncing. `ENQUEUED` includes work
 * parked on the network constraint, which offline would leave true forever and turn the
 * History strip into a permanent "syncing" lie; the local rows are already on screen.
 */
internal fun WorkInfo.State.isActiveSync(): Boolean = this == WorkInfo.State.RUNNING
