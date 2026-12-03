package com.chiezy.filemanager.util

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

data class ApkMetadata(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val sizeBytes: Long,
    val icon: Drawable?
)

object InAppApkInstaller {

    private const val ACTION_INSTALL_COMMIT = "com.chiezy.filemanager.ACTION_APK_INSTALL_COMMIT"

    fun inspectApk(context: Context, apkFile: File): ApkMetadata? {
        return try {
            val pm = context.packageManager
            val flags = PackageManager.GET_PERMISSIONS
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            } ?: return null

            val appInfo = pkgInfo.applicationInfo?.apply {
                sourceDir = apkFile.absolutePath
                publicSourceDir = apkFile.absolutePath
            }
            val label = appInfo?.let { runCatching { it.loadLabel(pm).toString() }.getOrNull() }
                ?: apkFile.nameWithoutExtension
            val icon = appInfo?.let { runCatching { it.loadIcon(pm) }.getOrNull() }
            val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }

            ApkMetadata(
                appName = label,
                packageName = pkgInfo.packageName ?: "",
                versionName = pkgInfo.versionName ?: "1.0",
                versionCode = vCode,
                sizeBytes = apkFile.length(),
                icon = icon
            )
        } catch (_: Exception) {
            null
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Streams the APK directly through Android's PackageInstaller Session API so Filate handles
     * the APK staging internally without handing off the download/file to an external browser or downloader.
     */
    suspend fun installApkViaSession(
        context: Context,
        apkFile: File,
        onProgress: (Float) -> Unit,
        onStatus: (String) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!canRequestPackageInstalls(context)) {
                withContext(Dispatchers.Main) { openInstallUnknownAppsSettings(context) }
                return@withContext Result.failure(IllegalStateException("Allow 'Install unknown apps' permission first"))
            }

            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setSize(apkFile.length())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }
            val sessionId = installer.createSession(params)
            val session = installer.openSession(sessionId)

            val total = apkFile.length().coerceAtLeast(1L)
            var copied = 0L
            session.openWrite("base.apk", 0, apkFile.length()).use { out ->
                FileInputStream(apkFile).use { input ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        copied += read
                        val frac = (copied.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        withContext(Dispatchers.Main) {
                            onProgress(frac)
                        }
                    }
                    session.fsync(out)
                }
            }

            val appCtx = context.applicationContext
            val filter = IntentFilter(ACTION_INSTALL_COMMIT)
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context?, intent: Intent?) {
                    val status = intent?.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                    when (status) {
                        PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                            val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                            } else {
                                @Suppress("DEPRECATION")
                                intent.getParcelableExtra(Intent.EXTRA_INTENT)
                            }
                            if (confirmIntent != null && isTrustedInstallerIntent(appCtx, confirmIntent)) {
                                val safeIntent = Intent(confirmIntent).apply {
                                    flags = flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION).inv()
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { appCtx.startActivity(safeIntent) }
                            }
                            onStatus("Confirm installation prompt")
                        }
                        PackageInstaller.STATUS_SUCCESS -> {
                            Toast.makeText(appCtx, "App installed successfully", Toast.LENGTH_SHORT).show()
                            onStatus("Installed successfully")
                            runCatching { appCtx.unregisterReceiver(this) }
                        }
                        else -> {
                            val msg = intent?.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Installation cancelled"
                            Toast.makeText(appCtx, msg, Toast.LENGTH_SHORT).show()
                            onStatus(msg)
                            runCatching { appCtx.unregisterReceiver(this) }
                        }
                    }
                }
            }
            androidx.core.content.ContextCompat.registerReceiver(
                appCtx,
                receiver,
                filter,
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            )

            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            val pendingIntent = PendingIntent.getBroadcast(
                appCtx,
                sessionId,
                Intent(ACTION_INSTALL_COMMIT).setPackage(appCtx.packageName),
                pendingFlags
            )
            session.commit(pendingIntent.intentSender)
            session.close()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isTrustedInstallerIntent(context: Context, intent: Intent): Boolean {
        val resolved = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?: return false
        val appInfo = resolved.activityInfo?.applicationInfo ?: return false
        val isSystemApp = (appInfo.flags and (android.content.pm.ApplicationInfo.FLAG_SYSTEM or
            android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
        return isSystemApp && resolved.activityInfo.packageName != context.packageName
    }
}
