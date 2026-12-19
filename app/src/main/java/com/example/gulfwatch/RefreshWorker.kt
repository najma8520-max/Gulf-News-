package com.example.gulfwatch

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class RefreshWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result =
        try { Feed.refresh(applicationContext); Result.success() } catch (e: Exception) { Result.retry() }
}
