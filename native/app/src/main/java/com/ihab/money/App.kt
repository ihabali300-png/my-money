package com.ihab.money

import android.app.Application
import android.content.Context
import androidx.work.*
import com.ihab.money.data.Repo
import com.ihab.money.notify.Notifier
import java.util.concurrent.TimeUnit

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
        Notifier.channel(this)
        val req = PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("sync", ExistingPeriodicWorkPolicy.KEEP, req)
    }
}

/** Background mirror to the Google Sheet (when there is internet). */
class SyncWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result { Repo.init(applicationContext); Repo.flush(); Repo.autoRate(); return Result.success() }
}
