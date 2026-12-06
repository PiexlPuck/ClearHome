package com.seniorenlauncher.receiver

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.util.Log
import com.seniorenlauncher.util.UpdateManager
import java.io.File

class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return

        val expectedDownloadId = UpdateManager.getPendingDownloadId(context)
        val downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (expectedDownloadId == -1L || downloadId != expectedDownloadId) {
            return
        }

        val expectedSha256 = UpdateManager.getExpectedSha256(context)
        val versionTag = UpdateManager.getPendingVersion(context) ?: ""
        val isManual = UpdateManager.isPendingManual(context)
        UpdateManager.clearPendingDownload(context)

        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val query = DownloadManager.Query().setFilterById(downloadId)
        downloadManager.query(query)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                if (statusIdx != -1 && cursor.getInt(statusIdx) == DownloadManager.STATUS_SUCCESSFUL) {
                    val updateFile = File(
                        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                        UpdateManager.UPDATE_APK_FILENAME
                    )
                    if (updateFile.exists()) {
                        val updateManager = UpdateManager(context)
                        if (updateManager.verifyUpdateFile(updateFile, expectedSha256)) {
                            updateManager.notifyUpdateReadyToInstall(updateFile, versionTag)
                            if (isManual) {
                                updateManager.installApk(updateFile, expectedSha256)
                            }
                        }
                    } else {
                        Log.w("UpdateReceiver", "Expected update APK file not found")
                    }
                }
            }
        }
    }
}
