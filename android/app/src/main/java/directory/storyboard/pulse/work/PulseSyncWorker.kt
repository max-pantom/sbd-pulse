package directory.storyboard.pulse.work

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import directory.storyboard.pulse.data.PulseRepository
import directory.storyboard.pulse.data.PulseResult
import directory.storyboard.pulse.widget.PulseWidget
import java.util.concurrent.TimeUnit

class PulseSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val repo = PulseRepository(applicationContext)
        val outcome = repo.fetchLive()
        PulseWidget().updateAll(applicationContext)
        return when (outcome) {
            is PulseResult.Success,
            is PulseResult.NotConfigured,
            is PulseResult.Unauthorized -> Result.success()
            is PulseResult.NetworkError -> Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "pulse_periodic_sync"
        private const val IMMEDIATE_WORK_NAME = "pulse_immediate_sync"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<PulseSyncWorker>(30, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun triggerNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<PulseSyncWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
