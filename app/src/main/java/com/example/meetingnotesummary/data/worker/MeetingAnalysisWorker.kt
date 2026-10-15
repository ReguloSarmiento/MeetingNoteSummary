package com.example.meetingnotesummary.data.worker

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.meetingnotesummary.data.repository.MeetingRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Background WorkManager worker responsible for executing post-recording meeting analysis
 * when network connectivity is restored.
 */
@HiltWorker
class MeetingAnalysisWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val repository: MeetingRepository
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val meetingId = inputData.getLong(KEY_MEETING_ID, -1L)
        if (meetingId == -1L) {
            Log.e(TAG, "Invalid meeting ID supplied to MeetingAnalysisWorker")
            return Result.failure()
        }

        Log.d(TAG, "Executing background MeetingAnalysisWorker for meeting ID: $meetingId")
        val analysisResult = repository.processPendingMeeting(meetingId)

        return if (analysisResult.isSuccess) {
            Log.d(TAG, "Background MeetingAnalysisWorker succeeded for meeting ID: $meetingId")
            Result.success()
        } else {
            Log.w(TAG, "Background MeetingAnalysisWorker failed for meeting ID: $meetingId. Retrying...")
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "MeetingAnalysisWorker"
        const val KEY_MEETING_ID = "meeting_id"

        /**
         * Enqueues a WorkManager background sync request for a pending meeting ID
         * constrained to execute when network connectivity is active (`NetworkType.CONNECTED`).
         */
        fun enqueue(context: Context, meetingId: Long) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val inputData = Data.Builder()
                .putLong(KEY_MEETING_ID, meetingId)
                .build()

            val workRequest = OneTimeWorkRequestBuilder<MeetingAnalysisWorker>()
                .setConstraints(constraints)
                .setInputData(inputData)
                .build()

            WorkManager.getInstance(context).enqueue(workRequest)
            Log.d(TAG, "Enqueued WorkManager sync request for meeting ID: $meetingId")
        }
    }
}
