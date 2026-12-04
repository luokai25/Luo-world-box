package com.luokai.luoworldbox

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Optional, opt-in APK updates sourced from this project's latest GitHub Release.
 * Android remains responsible for signature verification and installation consent.
 */
class AppUpdateManager(private val activity: Activity) {
    private val prefs = activity.getSharedPreferences("luo_updates", Context.MODE_PRIVATE)
    private val checking = AtomicBoolean(false)
    private val downloadManager = activity.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var receiverRegistered = false
    private val startupCheck = Runnable {
        if (!activity.isFinishing && !activity.isDestroyed) {
            checkForUpdates()
            registerNetworkMonitoring()
        }
    }

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            val expectedId = prefs.getLong(KEY_DOWNLOAD_ID, -2L)
            if (completedId != expectedId || completedId < 0L) return
            installWhenReady(completedId)
        }
    }

    fun start() {
        // Let the world finish opening before any optional update dialog can appear.
        activity.window.decorView.postDelayed(startupCheck, 12_000L)
        registerPendingDownloadReceiver()
    }

    fun onResume() {
        val pending = prefs.getString(KEY_VERIFIED_URI, null) ?: return
        if (Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) return
        launchInstaller(Uri.parse(pending))
    }

    private fun registerPendingDownloadReceiver() {
        if (prefs.getLong(KEY_DOWNLOAD_ID, -1L) > 0L) registerDownloadReceiver()
    }

    private fun registerNetworkMonitoring() {
        val cm = activity.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                checkForUpdates()
            }
        }
        try {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        } catch (_: Exception) {
            // Startup checking still works on devices that reject callback registration.
        }
    }

    fun stop() {
        activity.window.decorView.removeCallbacks(startupCheck)
        networkCallback?.let { callback ->
            try {
                (activity.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager)
                    .unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
        networkCallback = null
        if (receiverRegistered) {
            try {
                activity.unregisterReceiver(downloadReceiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }
    }

    private fun hasInternet(): Boolean {
        val cm = activity.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun checkForUpdates() {
        if (!hasInternet() || !checking.compareAndSet(false, true)) return
        Thread {
            try {
                val release = readJson("https://api.github.com/repos/luokai25/Luo-world-box/releases/latest")
                val manifestAsset = release.getJSONArray("assets").let { assets ->
                    (0 until assets.length()).map { assets.getJSONObject(it) }
                        .firstOrNull { it.optString("name") == "update-manifest.json" }
                } ?: return@Thread
                val manifest = readJson(manifestAsset.getString("browser_download_url"))
                val latestCode = manifest.optLong("versionCode", -1L)
                val installedCode = if (Build.VERSION.SDK_INT >= 28) {
                    activity.packageManager.getPackageInfo(activity.packageName, 0).longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    activity.packageManager.getPackageInfo(activity.packageName, 0).versionCode.toLong()
                }
                if (latestCode <= installedCode) return@Thread

                val latestName = manifest.optString("versionName", release.optString("tag_name"))
                val dismissed = prefs.getString(KEY_DISMISSED_VERSION, null)
                if (dismissed == latestName) return@Thread

                val apkUrl = manifest.optString("apkUrl")
                val checksum = manifest.optString("sha256").lowercase()
                if (!apkUrl.startsWith("https://") || !checksum.matches(Regex("[a-f0-9]{64}"))) return@Thread
                val notes = manifest.optString("releaseNotes", release.optString("body", "Performance improvements and fixes."))
                activity.runOnUiThread {
                    if (!activity.isFinishing && !activity.isDestroyed) showUpdateDialog(latestName, notes, apkUrl, checksum)
                }
            } catch (_: Exception) {
                // Updates are optional. Network/API failures never affect offline play.
            } finally {
                checking.set(false)
            }
        }.start()
    }

    private fun readJson(address: String): JSONObject {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Luo-World-Box-Updater")
        }
        return try {
            if (connection.responseCode !in 200..299) throw IllegalStateException("Update service unavailable")
            JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun showUpdateDialog(version: String, notes: String, apkUrl: String, checksum: String) {
        if (activity.isFinishing || activity.isDestroyed) return
        AlertDialog.Builder(activity)
            .setTitle("A new world awaits!")
            .setMessage("Luo World Box $version is available.\n\nWhat's new:\n$notes\n\nYour worlds and settings are kept when installing over the existing app.")
            .setPositiveButton("Download update") { _, _ -> downloadUpdate(version, apkUrl, checksum) }
            .setNegativeButton("No thanks") { _, _ ->
                prefs.edit().putString(KEY_DISMISSED_VERSION, version).apply()
            }
            .setOnCancelListener { }
            .show()
    }

    private fun downloadUpdate(version: String, apkUrl: String, checksum: String) {
        try {
            val fileName = "LuoWorldBox-$version.apk"
            val request = DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle("Luo World Box $version")
                .setDescription("Downloading the official game update")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalFilesDir(activity, Environment.DIRECTORY_DOWNLOADS, fileName)
            val id = downloadManager.enqueue(request)
            prefs.edit()
                .putLong(KEY_DOWNLOAD_ID, id)
                .putString(KEY_DOWNLOAD_CHECKSUM, checksum)
                .putString(KEY_DOWNLOAD_VERSION, version)
                .apply()
            registerDownloadReceiver()
            Toast.makeText(activity, "Update downloading. You can keep playing.", Toast.LENGTH_LONG).show()
        } catch (_: Exception) {
            Toast.makeText(activity, "Couldn't start the update download. Please try again later.", Toast.LENGTH_LONG).show()
        }
    }

    private fun registerDownloadReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) {
            activity.registerReceiver(downloadReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            activity.registerReceiver(downloadReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun installWhenReady(id: Long) {
        val query = DownloadManager.Query().setFilterById(id)
        val cursor = downloadManager.query(query) ?: return
        val status: Int
        val reason: Int
        try {
            if (!cursor.moveToFirst()) return
            status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
        } finally {
            cursor.close()
        }
        if (status != DownloadManager.STATUS_SUCCESSFUL) {
            prefs.edit().remove(KEY_DOWNLOAD_ID).apply()
            Toast.makeText(activity, "Update download failed (code $reason). Please try again later.", Toast.LENGTH_LONG).show()
            return
        }

        val downloadUri = downloadManager.getUriForDownloadedFile(id)
        if (downloadUri == null) {
            Toast.makeText(activity, "Android couldn't locate the downloaded update. Please retry.", Toast.LENGTH_LONG).show()
            return
        }
        val expected = prefs.getString(KEY_DOWNLOAD_CHECKSUM, null) ?: return
        val version = prefs.getString(KEY_DOWNLOAD_VERSION, "latest") ?: "latest"

        Thread {
            var verifiedFile: java.io.File? = null
            val valid = try {
                val updateDirectory = java.io.File(activity.filesDir, "updates")
                if (!updateDirectory.exists() && !updateDirectory.mkdirs()) {
                    throw IllegalStateException("Could not create update storage")
                }
                val safeVersion = version.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val outputFile = java.io.File(updateDirectory, "LuoWorldBox-$safeVersion.apk")
                val digest = MessageDigest.getInstance("SHA-256")
                activity.contentResolver.openInputStream(downloadUri)?.use { input ->
                    java.io.FileOutputStream(outputFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                        }
                        output.fd.sync()
                    }
                } ?: throw IllegalStateException("Downloaded content is unavailable")
                val checksumMatches = digest.digest().joinToString("") {
                    (it.toInt() and 0xff).toString(16).padStart(2, '0')
                }.equals(expected, ignoreCase = true)
                if (checksumMatches) verifiedFile = outputFile else outputFile.delete()
                checksumMatches
            } catch (_: Exception) {
                false
            }

            activity.runOnUiThread {
                if (!valid || verifiedFile == null || !verifiedFile!!.isFile || verifiedFile!!.length() == 0L) {
                    downloadManager.remove(id)
                    Toast.makeText(activity, "Update verification or file preparation failed. The APK was discarded.", Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                try {
                    val installUri = FileProvider.getUriForFile(
                        activity,
                        "${activity.packageName}.fileprovider",
                        verifiedFile!!
                    )
                    prefs.edit().putString(KEY_VERIFIED_URI, installUri.toString()).apply()
                    launchInstaller(installUri)
                } catch (_: Exception) {
                    Toast.makeText(activity, "The verified update is ready, but Android couldn't open its installer. Please retry.", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun launchInstaller(uri: Uri) {
        if (Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(activity)
                .setTitle("Allow game updates")
                .setMessage("Android needs your permission to install updates from Luo World Box. You can enable this for this app, then return here.")
                .setPositiveButton("Open settings") { _, _ ->
                    val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${activity.packageName}"))
                    activity.startActivity(intent)
                }
                .setNegativeButton("Not now", null)
                .show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            prefs.edit().remove(KEY_VERIFIED_URI).apply()
            activity.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(activity, "Open the downloaded Luo World Box APK from your Downloads to install it.", Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val KEY_DISMISSED_VERSION = "dismissed_version"
        private const val KEY_DOWNLOAD_ID = "download_id"
        private const val KEY_DOWNLOAD_CHECKSUM = "download_checksum"
        private const val KEY_DOWNLOAD_VERSION = "download_version"
        private const val KEY_VERIFIED_URI = "verified_uri"
    }
}
