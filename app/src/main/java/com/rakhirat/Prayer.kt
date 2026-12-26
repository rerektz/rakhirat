package com.rakhirat

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Jadwal disimpan bersama tanggalnya ("date") — tanpa itu cache kemarin dipakai untuk hari ini dan alarm meleset tiap hari. */
object Prayer {
    val names = listOf("Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha")
    val alarmNames = names - "Sunrise" // terbit bukan waktu azan
    val labelId = mapOf("Fajr" to "Subuh", "Sunrise" to "Terbit", "Dhuhr" to "Dzuhur",
        "Asr" to "Ashar", "Maghrib" to "Maghrib", "Isha" to "Isya")
    fun label(name: String) = labelId[name] ?: name

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("rakhirat", 0)

    /** Tanggal jadwal dari API ("25-12-2026" atau "24 Dec 2024") -> "2026-12-25"; null bila format tak dikenal. */
    fun apiDate(readable: String): String? {
        val s = readable.trim()
        val out = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        for (fmt in listOf("dd-MM-yyyy" to Locale.US, "dd MMM yyyy" to Locale.ENGLISH)) {
            val parsed = try { SimpleDateFormat(fmt.first, fmt.second).parse(s) } catch (_: Exception) { null }
            if (parsed != null) return out.format(parsed)
        }
        return null
    }

    fun save(ctx: Context, times: Map<String, String>, date: String = today()) {
        // commit(), bukan apply(): jadwal harus sudah tertulis sebelum HP mati/reboot.
        prefs(ctx).edit()
            .putString("times", times.entries.joinToString(";") { "${it.key}=${normalize(it.value)}" })
            .putString("date", date).commit()
    }
    fun saveLoc(ctx: Context, lat: Double, lon: Double) =
        prefs(ctx).edit().putString("lat", lat.toString()).putString("lon", lon.toString()).apply()
    fun loc(ctx: Context): Pair<Double, Double> {
        val p = prefs(ctx)
        return (p.getString("lat", null)?.toDoubleOrNull() ?: -6.2088) to (p.getString("lon", null)?.toDoubleOrNull() ?: 106.8456)
    }
    fun isStale(ctx: Context) = prefs(ctx).getString("date", null) != today()

    fun load(ctx: Context): LinkedHashMap<String, String> {
        val out = LinkedHashMap<String, String>()
        prefs(ctx).getString("times", "")?.split(";")
            ?.forEach { val p = it.split("="); if (p.size == 2) out[p[0]] = normalize(p[1]) }
        return out
    }

    /** "5:12" -> "05:12"; di luar rentang jam/menit atau rusak -> string apa adanya (at() menolaknya). */
    fun normalize(t: String): String {
        val p = t.trim().substringBefore(" ").split(":").mapNotNull { it.toIntOrNull() }
        return if (p.size == 2 && p[0] in 0..23 && p[1] in 0..59) "%02d:%02d".format(p[0], p[1]) else t.trim()
    }

    /** Epoch millis "HH:mm" hari ini (+dayOffset); -1 bila format rusak atau di luar rentang. */
    fun at(time: String, dayOffset: Int = 0): Long {
        val p = normalize(time).split(":").mapNotNull { it.toIntOrNull() }
        if (p.size != 2 || p[0] !in 0..23 || p[1] !in 0..59) return -1
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, p[0]); set(Calendar.MINUTE, p[1])
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0); add(Calendar.DAY_OF_YEAR, dayOffset)
        }.timeInMillis
    }

    private val fetchInFlight = java.util.concurrent.atomic.AtomicBoolean(false)
    private val waiters = java.util.concurrent.CopyOnWriteArrayList<(Boolean) -> Unit>()

    /** Ambil jadwal segar dari Aladhan (method 20 = Kemenag RI), simpan + jadwalkan. Callback di thread pemanggil network.
     *  Single-flight di level Prayer: fetch dari AzanReceiver dan MainActivity tidak boleh balapan menimpa prefs yang sama;
     *  pemanggil yang datang saat fetch berjalan ikut menunggu hasil yang sama, bukan langsung diberi false. */
    fun fetchFresh(ctx: Context, lat: Double, lon: Double, saveLocation: Boolean = true, done: (Boolean) -> Unit) {
        // Tambah waiter + klaim slot fetch harus atomik: kalau tidak, callback bisa dipanggil dua kali
        // (thread A selesai, thread B mulai fetch baru, lalu B ikut di-drain A) atau tak pernah dipanggil.
        val start = synchronized(waiters) {
            waiters.add(done)
            fetchInFlight.compareAndSet(false, true)
        }
        if (!start) return
        Thread {
            var ok = false
            var conn: HttpURLConnection? = null
            try {
                val ts = System.currentTimeMillis() / 1000
                conn = (URL("https://api.aladhan.com/v1/timings/$ts?latitude=$lat&longitude=$lon&method=20")
                    .openConnection() as HttpURLConnection).apply {
                    // Broadcast receiver cuma dapat ~10 detik; batas pendek supaya goAsync().finish() selalu sempat.
                    connectTimeout = 4000; readTimeout = 4000
                }
                if (conn.responseCode == 200) {
                    val data = JSONObject(conn.inputStream.bufferedReader().readText()).getJSONObject("data")
                    val timings = data.getJSONObject("timings")
                    val times = names.mapNotNull { n -> timings.optString(n).takeIf { it.isNotBlank() }?.let { n to it } }.toMap()
                    // Validasi isi, bukan cuma jumlah: "abc"/"25:99" dari server tak boleh tersimpan sebagai jadwal.
                    // Tanggal disimpan dari API, bukan jam HP: jadwal berlaku untuk hari di lokasi itu.
                    val date = data.optJSONObject("date")?.optJSONObject("gregorian")?.optString("date")?.let { apiDate(it) } ?: today()
                    if (times.size == names.size && times.values.all { at(it) >= 0 }) {
                        save(ctx, times, date)
                        // Koordinat fallback Jakarta tidak boleh disimpan sebagai lokasi asli: sekali tercemar,
                        // semua cold start berikutnya mengira user memang di Jakarta dan GPS tak pernah dicoba serius.
                        if (saveLocation) saveLoc(ctx, lat, lon)
                        ok = true
                    }
                }
            } catch (_: Exception) { /* offline: pakai cache lama */ } finally { conn?.disconnect() }
            try { scheduleAll(ctx) } catch (_: Exception) { /* alarm exact bisa ditolak OS; jadwal lama tetap ada */ }
            // Lepas slot + salin waiter di bawah lock yang sama: tak ada callback yang dobel atau tertinggal.
            val callbacks = synchronized(waiters) {
                fetchInFlight.set(false)
                waiters.toList().also { waiters.clear() }
            }
            callbacks.forEach { it(ok) } // selalu panggil: AzanReceiver.waiting goAsync().finish() menunggu ini
        }.start()
    }

    fun scheduleAll(ctx: Context) {
        ensureChannel(ctx)
        val times = load(ctx)
        if (times.isEmpty()) {
            // Belum ada jadwal (install pertama offline): pengingat ayat tetap harus terjadwal.
            if (prefs(ctx).getLong("ayatAt", 0L) <= System.currentTimeMillis()) scheduleAyat(ctx, false)
            return
        }
        val am = ctx.getSystemService(AlarmManager::class.java)
        alarmNames.forEachIndexed { i, name ->
            val t = times[name] ?: return@forEachIndexed
            var at = nextAt(t, System.currentTimeMillis()); if (at < 0) return@forEachIndexed
            val intent = Intent(ctx, AzanReceiver::class.java).putExtra("name", name)
            val pi = PendingIntent.getBroadcast(ctx, i, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            try {
                if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } catch (_: SecurityException) { // izin exact dicabut di antara cek dan pasang alarm
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        }
        // Pengingat ayat harian: satu alarm/hari, jam wajar (08:00–20:00) supaya tenang & tak mengganggu waktu istirahat.
        if (prefs(ctx).getLong("ayatAt", 0L) <= System.currentTimeMillis()) scheduleAyat(ctx, false)
    }

    /** Pasang alarm ayat harian pada jam acak; forceTomorrow=true dipakai setelah notif terkirim agar tak dobel di hari yang sama. */
    fun scheduleAyat(ctx: Context, forceTomorrow: Boolean) {
        if (!prefs(ctx).getBoolean("ayatNotif", true)) return // dimatikan user di Pengaturan
        val am = ctx.getSystemService(AlarmManager::class.java)
        val now = System.currentTimeMillis()
        val mins = 480 + kotlin.random.Random.nextInt(0, 12 * 60)
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, mins / 60); set(Calendar.MINUTE, mins % 60)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (forceTomorrow || timeInMillis <= now) add(Calendar.DAY_OF_YEAR, 1)
        }
        prefs(ctx).edit().putLong("ayatAt", c.timeInMillis).apply()
        val api = PendingIntent.getBroadcast(ctx, 20, Intent(ctx, AyatReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, api)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, api)
        } catch (_: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, api) }
    }

    /** Batalkan alarm ayat yang sudah terpasang (toggle ayat harian dimatikan di Pengaturan). */
    fun cancelAyat(ctx: Context) {
        val pi = PendingIntent.getBroadcast(ctx, 20, Intent(ctx, AyatReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        ctx.getSystemService(AlarmManager::class.java).cancel(pi)
        pi.cancel()
    }

    fun ensureChannel(ctx: Context) {
        val ch = NotificationChannel("azan", ctx.getString(R.string.notif_channel_azan), NotificationManager.IMPORTANCE_HIGH).apply {
            description = ctx.getString(R.string.notif_channel_azan_desc)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC // isi terlihat di lockscreen, bukan cuma "1 notifikasi"
            enableVibration(true); vibrationPattern = longArrayOf(0, 120, 140, 120)
        }
        val ayat = NotificationChannel("ayat", ctx.getString(R.string.notif_channel_ayat), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = ctx.getString(R.string.notif_channel_ayat_desc)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(ch, ayat))
    }

    fun qiblaBearing(lat: Double, lon: Double): Double {
        val kaabaLat = Math.toRadians(21.4225); val kaabaLon = Math.toRadians(39.8262)
        val latR = Math.toRadians(lat); val dLon = kaabaLon - Math.toRadians(lon)
        val y = Math.sin(dLon) * Math.cos(kaabaLat)
        val x = Math.cos(latR) * Math.sin(kaabaLat) - Math.sin(latR) * Math.cos(kaabaLat) * Math.cos(dLon)
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360
    }

    /** Epoch alarm berikutnya untuk "HH:mm": hari ini bila belum lewat, selain itu besok. -1 bila tak valid. */
    fun nextAt(time: String, nowMs: Long): Long {
        val t = at(time); if (t < 0) return -1
        return if (t > nowMs) t else at(time, 1)
    }

    /** Sholat berikutnya dari jadwal: (nama, epochMs, besok?) — besok=true bila semua waktu hari ini sudah lewat. */
    fun nextPrayer(times: Map<String, String>, nowMs: Long): Triple<String, Long, Boolean>? {
        val valid = names.mapNotNull { n -> times[n]?.let { n to at(it) } }.filter { it.second >= 0 }
        valid.firstOrNull { it.second > nowMs }?.let { return Triple(it.first, it.second, false) }
        val first = valid.firstOrNull() ?: return null
        val tomorrow = at(times[first.first] ?: return null, 1); if (tomorrow < 0) return null
        return Triple(first.first, tomorrow, true)
    }

    /** Selisih sudut terkecil -180..180 (target - azimuth). */
    fun angleDelta(targetDeg: Double, azimuthDeg: Double): Double = ((targetDeg - azimuthDeg + 540) % 360) - 180

    /** Geser target sebesar kelipatan 360 sampai dekat dengan rotasi sekarang, supaya panah tak berputar penuh. */
    fun unwrap(target: Double, currentRotation: Double): Double {
        var t = target
        while (t - currentRotation > 180) t -= 360
        while (t - currentRotation < -180) t += 360
        return t
    }
}
