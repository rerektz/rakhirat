package com.rakhirat

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Auto-update ala Mihon untuk APK sideload: tanya GitHub Releases secara berkala, dan bila ada versi
 * lebih baru, unduh APK-nya lewat DownloadManager — notifikasi progress + tap-untuk-install digambar sistem.
 * shortcut: hanya cek saat app dibuka; tidak ada polling background.
 */
object Updater {
    private const val API = "https://api.github.com/repos/rerektz/rakhirat/releases/latest"
    private const val INTERVAL = 6 * 3600 * 1000L // 6 jam: rilis baru ketahuan di hari yang sama, tetap hemat kuota API
    // shortcut: throttle berbasis cap waktu sukses terakhir, bukan WorkManager/polling background.

    /** "1.5.1" > "1.5.0"; "v1.5.1" == "1.5.1". Non-numerik diabaikan. */
    fun newer(candidate: String, current: String): Boolean {
        fun parts(s: String) = s.trim().removePrefix("v").split(".")
            .map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val a = parts(candidate); val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Cek sekali sehari di thread terpisah; [onNew] dipanggil di thread jaringan dengan (versi, urlApk). force=true untuk tombol "Cek sekarang" di Pengaturan. */
    fun maybeCheck(ctx: Context, force: Boolean = false, onNew: (version: String, apk: Uri) -> Unit) {
        val prefs = ctx.getSharedPreferences("rakhirat", 0)
        // "Cek sekarang" manual tetap jalan walau cek otomatis dimatikan.
        if (!force && !prefs.getBoolean("autoUpdate", true)) return
        if (!force && System.currentTimeMillis() - prefs.getLong("updateCheckAt", 0L) < INTERVAL) return
        Thread {
            var conn: HttpURLConnection? = null
            try {
                val current = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: return@Thread
                conn = (URL(API).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4000; readTimeout = 4000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Akhirat-android")
                }
                if (conn.responseCode != 200) return@Thread
                val rel = JSONObject(conn.inputStream.bufferedReader().readText())
                // Cap waktu hanya setelah cek benar-benar berhasil: gagal/offline dicoba lagi pada buka berikutnya.
                prefs.edit().putLong("updateCheckAt", System.currentTimeMillis()).apply()
                val tag = rel.optString("tag_name").removePrefix("v")
                if (tag.isBlank() || !newer(tag, current)) return@Thread
                if (prefs.getString("updateSkipped", "") == tag) return@Thread
                val assets = rel.optJSONArray("assets") ?: return@Thread
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    if (a.optString("name").endsWith(".apk")) {
                        onNew(tag, Uri.parse(a.optString("browser_download_url")))
                        return@Thread
                    }
                }
            } catch (_: Exception) { /* offline/rate-limit: coba lagi besok */ }
            finally { conn?.disconnect() }
        }.start()
    }

    fun skip(ctx: Context, version: String) =
        ctx.getSharedPreferences("rakhirat", 0).edit().putString("updateSkipped", version).apply()

    /** Unduh APK ke folder Downloads; notif progress bawaan sistem, tap selesai = buka installer. */
    fun download(ctx: Context, apk: Uri, version: String) {
        val req = DownloadManager.Request(apk).apply {
            setTitle(ctx.getString(R.string.update_dl_title, version))
            setMimeType("application/vnd.android.package-archive")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, "Akhirat-$version.apk")
        }
        ctx.getSystemService(DownloadManager::class.java).enqueue(req)
    }
}
