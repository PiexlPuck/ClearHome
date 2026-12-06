package com.seniorenlauncher.worker

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.seniorenlauncher.util.UpdateManager

class UpdateCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val updateManager = UpdateManager(applicationContext)
        val release = updateManager.checkForUpdates() ?: return Result.success()

        val powerManager = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val keyguardManager = applicationContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isPhoneNotInUse = (powerManager?.isInteractive == false) || (keyguardManager?.isKeyguardLocked == true)

        val canInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            applicationContext.packageManager.canRequestPackageInstalls()

        if (isPhoneNotInUse && canInstall) {
            updateManager.downloadAndInstall(release, manual = false)
        } else {
            updateManager.notifyUpdateAvailable(release.tagName)
        }

        return Result.success()
    }
}
