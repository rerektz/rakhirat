package com.rakhirat

import android.app.Notification
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AzanReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Prayer.ensureChannel(ctx)
        val name = intent.getStringExtra("name") ?: "Fajr"
        val label = Prayer.label(name)
        val open = PendingIntent.getActivity(ctx, 99,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val times = Prayer.load(ctx)
        val next = Prayer.nextPrayer(times, System.currentTimeMillis() + 60_000)
        val nextText = next?.let {
            ctx.getString(R.string.notif_next, Prayer.label(it.first), Prayer.normalize(times[it.first] ?: ""))
        } ?: ""
        // Layout custom: logo + judul + isi saja. Baris nama app bawaan sistem tidak ikut (heads-up & isi penuh diganti total).
        // Komposisi: judul = nama + jam sholat; isi hanya di versi besar; baris berikutnya selalu terlihat.
        val prayerTime = times[name]?.let { Prayer.normalize(it) } ?: ""
        val title = if (prayerTime.isNotEmpty()) ctx.getString(R.string.notif_title_time, label, prayerTime) else label
        fun rv(big: Boolean) = android.widget.RemoteViews(ctx.packageName, R.layout.notif_azan).apply {
            setTextViewText(R.id.tv_title, title)
            setTextViewText(R.id.tv_text, ctx.getString(R.string.notif_body))
            setViewVisibility(R.id.tv_text, if (big) android.view.View.VISIBLE else android.view.View.GONE)
            setTextViewText(R.id.tv_next, nextText)
            setViewVisibility(R.id.tv_next, if (nextText.isNotEmpty()) android.view.View.VISIBLE else android.view.View.GONE)
        }
        val n = Notification.Builder(ctx, "azan")
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(android.graphics.Color.parseColor("#047857"))
            .setContentTitle(ctx.getString(R.string.notif_fallback_title, label)) // fallback bila custom view tak dipakai sistem
            .setContentText(ctx.getString(R.string.notif_fallback_text, label, nextText))
            .setCustomContentView(rv(false))
            .setCustomBigContentView(rv(true))
            .setCustomHeadsUpContentView(rv(false))
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setShowWhen(true).setWhen(System.currentTimeMillis())
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open).setAutoCancel(true).build()
        ctx.getSystemService(android.app.NotificationManager::class.java).notify(label.hashCode(), n)
        // Jadwal hari ini tak berubah: fetch hanya bila tanggal tersimpan sudah basi (hemat baterai + GPS tak dikirim tiap alarm).
        // Catatan: alarm pertama besok tetap memakai jam hari ini sampai fetch pertama besok mengoreksi sisanya.
        if (Prayer.isStale(ctx)) {
            val (lat, lon) = Prayer.loc(ctx)
            val pending = goAsync()
            Prayer.fetchFresh(ctx, lat, lon) { pending.finish() }
        } else Prayer.scheduleAll(ctx)
    }
}

class AyatReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Prayer.ensureChannel(ctx)
        val a = Ayat.hariIni()
        val open = PendingIntent.getActivity(ctx, 98,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun rv(big: Boolean) = android.widget.RemoteViews(ctx.packageName, R.layout.notif_azan).apply {
            setTextViewText(R.id.tv_title, a.sumber)
            setTextViewText(R.id.tv_text, a.arti)
            setViewVisibility(R.id.tv_text, if (big) android.view.View.VISIBLE else android.view.View.GONE)
            setTextViewText(R.id.tv_next, "\u201C${a.arab}\u201D")
        }
        val n = Notification.Builder(ctx, "ayat")
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(android.graphics.Color.parseColor("#047857"))
            .setContentTitle(a.sumber)
            .setContentText(a.arti)
            .setCustomContentView(rv(false))
            .setCustomBigContentView(rv(true))
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setShowWhen(true).setWhen(System.currentTimeMillis())
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open).setAutoCancel(true).build()
        ctx.getSystemService(android.app.NotificationManager::class.java).notify(777, n)
        // Jadwalkan pengingat hari berikutnya (jam baru diacak) — tak dobel karena forceTomorrow.
        Prayer.scheduleAyat(ctx, true)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        // Jadwal cache bisa berhari-hari tua: ambil segar dulu (fetchFresh selalu scheduleAll, cache jadi fallback bila offline).
        val (lat, lon) = Prayer.loc(ctx)
        val pending = goAsync()
        Prayer.fetchFresh(ctx, lat, lon) { pending.finish() }
    }
}
