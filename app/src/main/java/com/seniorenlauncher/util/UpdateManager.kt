package com.seniorenlauncher.util

import android.Manifest
import android.app.DownloadManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.seniorenlauncher.BuildConfig
import com.seniorenlauncher.LauncherApp
import com.seniorenlauncher.MainActivity
import com.seniorenlauncher.R
import com.seniorenlauncher.data.api.GitHubRelease
import com.seniorenlauncher.data.api.GitHubService
import com.seniorenlauncher.worker.UpdateCheckWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.security.MessageDigest
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class UpdateManager(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "update_security_prefs"
        private const val KEY_PENDING_DOWNLOAD_ID = "pending_download_id"
        private const val KEY_EXPECTED_SHA256 = "expected_sha256"
        private const val KEY_PENDING_VERSION = "pending_version"
        private const val KEY_PENDING_MANUAL = "pending_manual"
        private const val KEY_LAST_NOTIFIED_VERSION = "last_notified_version"
        private const val NOTIF_UPDATE_AVAILABLE_ID = 9001
        private const val NOTIF_UPDATE_READY_ID = 9002
        private const val NOON_UPDATE_WORK_NAME = "clearhome_noon_update_check"
        const val UPDATE_APK_FILENAME = "clearhome-update.apk"

        private val ALLOWED_HOSTS = setOf(
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "codeload.github.com"
        )

        fun getPendingDownloadId(context: Context): Long =
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_PENDING_DOWNLOAD_ID, -1L)

        fun getExpectedSha256(context: Context): String? =
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_EXPECTED_SHA256, null)

        fun getPendingVersion(context: Context): String? =
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_PENDING_VERSION, null)

        fun isPendingManual(context: Context): Boolean =
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_PENDING_MANUAL, true)

        fun clearPendingDownload(context: Context) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_PENDING_DOWNLOAD_ID)
                .remove(KEY_EXPECTED_SHA256)
                .remove(KEY_PENDING_VERSION)
                .remove(KEY_PENDING_MANUAL)
                .apply()
        }

        fun scheduleNoonUpdateCheck(context: Context) {
            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (!after(now)) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            val initialDelayMs = (target.timeInMillis - now.timeInMillis).coerceAtLeast(TimeUnit.MINUTES.toMillis(1))

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val workRequest = PeriodicWorkRequestBuilder<UpdateCheckWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                NOON_UPDATE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
        }

        internal fun isNewerVersion(remoteRaw: String, localRaw: String): Boolean {
            val remoteClean = remoteRaw.trim().removePrefix("v").removePrefix("V").trim()
            val localClean = localRaw.trim().removePrefix("v").removePrefix("V").trim()
            if (remoteClean.isEmpty() || remoteClean.equals(localClean, ignoreCase = true)) return false

            val remoteBase = remoteClean.substringBefore("-")
            val localBase = localClean.substringBefore("-")
            val remoteParts = remoteBase.split(".").map { it.toIntOrNull() ?: 0 }
            val localParts = localBase.split(".").map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(remoteParts.size, localParts.size)

            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val l = localParts.getOrElse(i) { 0 }
                if (r != l) return r > l
            }

            // Same numeric base (e.g. 0.8.8 vs 0.8.8-beta): stable release is newer than pre-release
            val remoteIsPre = remoteClean.contains("-")
            val localIsPre = localClean.contains("-")
            return !remoteIsPre && localIsPre
        }
    }

    private val githubService: GitHubService by lazy {
        val clientBuilder = OkHttpClient.Builder()
        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            clientBuilder.addInterceptor(logging)
        }

        Retrofit.Builder()
            .baseUrl("https://api.github.com/")
            .client(clientBuilder.build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GitHubService::class.java)
    }

    suspend fun checkForUpdates(): GitHubRelease? = withContext(Dispatchers.IO) {
        try {
            val latestRelease = githubService.getLatestRelease()
            val currentVersion = BuildConfig.VERSION_NAME

            if (isNewerVersion(latestRelease.tagName, currentVersion)) {
                Log.d("UpdateManager", "Newer version available: ${latestRelease.tagName}")
                return@withContext latestRelease
            }
        } catch (e: Exception) {
            Log.e("UpdateManager", "Check for updates failed", e)
        }
        null
    }

    fun downloadAndInstall(release: GitHubRelease, manual: Boolean = true) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            Log.w("UpdateManager", "Missing install packages permission")
            if (manual) {
                val intent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } else {
                notifyUpdateAvailable(release.tagName)
            }
            return
        }

        val apkAsset = release.assets.find { it.name.endsWith(".apk", ignoreCase = true) } ?: return
        val parsedUri = Uri.parse(apkAsset.downloadUrl)
        val scheme = parsedUri.scheme?.lowercase(Locale.ROOT)
        val host = parsedUri.host?.lowercase(Locale.ROOT) ?: ""

        val isTrustedHost = host in ALLOWED_HOSTS || host.endsWith(".githubusercontent.com")
        if (scheme != "https" || !isTrustedHost) {
            Log.e("UpdateManager", "Blocked untrusted update URL")
            return
        }

        // Remove any previous APK so DownloadManager writes to the exact expected filename
        val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        if (targetDir != null) {
            File(targetDir, UPDATE_APK_FILENAME).delete()
        }

        val expectedSha256 = apkAsset.digest
            ?.takeIf { it.startsWith("sha256:", ignoreCase = true) }
            ?.substringAfter(":")
            ?.trim()
            ?.lowercase(Locale.ROOT)

        val request = DownloadManager.Request(parsedUri)
            .setTitle(i18n(R.string.senioren_launcher_veiligheidsupdate))
            .setDescription(i18n(R.string.nieuwe_beveiligde_versie, release.tagName))
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, UPDATE_APK_FILENAME)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)

        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val downloadId = downloadManager.enqueue(request)

        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_PENDING_DOWNLOAD_ID, downloadId)
            .putString(KEY_EXPECTED_SHA256, expectedSha256)
            .putString(KEY_PENDING_VERSION, release.tagName)
            .putBoolean(KEY_PENDING_MANUAL, manual)
            .apply()
    }

    fun verifyUpdateFile(file: File, expectedSha256: String? = getExpectedSha256(context)): Boolean {
        val allowedDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return false
        val canonicalAllowed = allowedDir.canonicalPath
        val canonicalTarget = file.canonicalPath
        if (!file.exists() || !canonicalTarget.startsWith(canonicalAllowed)) {
            Log.e("UpdateManager", "Rejected APK outside app update directory")
            return false
        }

        if (!expectedSha256.isNullOrBlank()) {
            val actualSha256 = computeSha256(file)
            if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                Log.e("UpdateManager", "Update APK SHA-256 mismatch; aborting install")
                file.delete()
                return false
            }
        }

        if (!verifyApkPackageAndSignature(file)) {
            Log.e("UpdateManager", "Update APK package/version/signature verification failed; aborting install")
            file.delete()
            return false
        }
        return true
    }

    fun createInstallIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun installApk(file: File, expectedSha256: String? = getExpectedSha256(context)) {
        if (!verifyUpdateFile(file, expectedSha256)) return
        runCatching {
            context.startActivity(createInstallIntent(file))
        }.onFailure { e ->
            Log.e("UpdateManager", "Failed to launch installer activity directly", e)
        }
    }

    private fun canPostNotifications(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    fun notifyUpdateAvailable(versionTag: String) {
        if (!canPostNotifications()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_NOTIFIED_VERSION, null) == versionTag) return
        prefs.edit().putString(KEY_LAST_NOTIFIED_VERSION, versionTag).apply()

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIF_UPDATE_AVAILABLE_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, LauncherApp.CH_GENERAL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(i18n(R.string.update_beschikbaar_titel))
            .setContentText(i18n(R.string.update_beschikbaar_tekst, versionTag))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pi)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_UPDATE_AVAILABLE_ID, notif)
    }

    fun notifyUpdateReadyToInstall(file: File, versionTag: String) {
        if (!canPostNotifications()) return
        val installPi = PendingIntent.getActivity(
            context,
            NOTIF_UPDATE_READY_ID,
            createInstallIntent(file),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, LauncherApp.CH_GENERAL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(i18n(R.string.update_klaar_titel, versionTag))
            .setContentText(i18n(R.string.update_klaar_tekst))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(installPi)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_UPDATE_READY_ID, notif)
    }

    private fun verifyApkPackageAndSignature(apkFile: File): Boolean {
        return try {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags) ?: return false
            if (archiveInfo.packageName != context.packageName) return false

            val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
            if (archiveVersionCode < BuildConfig.VERSION_CODE.toLong()) return false

            val isInstalledDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            if (!isInstalledDebuggable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val installedInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val installedCerts = installedInfo.signingInfo?.apkContentsSigners
                    ?.map { it.toByteArray().contentHashCode() }
                    ?.toSet()
                    .orEmpty()
                val archiveCerts = archiveInfo.signingInfo?.apkContentsSigners
                    ?.map { it.toByteArray().contentHashCode() }
                    ?.toSet()
                    .orEmpty()
                if (installedCerts.isNotEmpty() && archiveCerts.isNotEmpty() && installedCerts != archiveCerts) {
                    return false
                }
            }
            true
        } catch (e: Exception) {
            Log.e("UpdateManager", "APK verification failed", e)
            false
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(8192)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
