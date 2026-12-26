package com.rakhirat

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Icon

private fun emblemBitmap(ctx: Context): Bitmap {
    val px = (96 * ctx.resources.displayMetrics.density).toInt().coerceAtLeast(96)
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val d = ctx.getDrawable(R.drawable.logo_mark) ?: return bmp
    d.setBounds(0, 0, px, px)
    d.draw(Canvas(bmp))
    return bmp
}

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
        }
        val prayerTime = times[name]?.let { Prayer.normalize(it) } ?: ""
        val title = if (prayerTime.isNotEmpty()) ctx.getString(R.string.notif_title_time, label, prayerTime)
            else ctx.getString(R.string.notif_title_plain, label)
        val body = ctx.getString(when (name) {
            "Fajr" -> R.string.notif_body_fajr
            "Maghrib" -> R.string.notif_body_maghrib
            "Isha" -> R.string.notif_body_isha
            else -> R.string.notif_body
        })
        val n = Notification.Builder(ctx, "azan")
            .setSmallIcon(R.drawable.ic_notif)
            .setLargeIcon(emblemBitmap(ctx))
            .setColor(Color.parseColor("#0A4A38"))
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(nextText)
            .setStyle(Notification.BigTextStyle().setBigContentTitle(title).bigText(body))
            .addAction(Notification.Action.Builder(Icon.createWithResource(ctx, R.drawable.ic_jadwal),
                ctx.getString(R.string.notif_action_open), open).build())
            .setShowWhen(true).setWhen(System.currentTimeMillis())
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open).setAutoCancel(true).build()
        ctx.getSystemService(NotificationManager::class.java).notify(label.hashCode(), n)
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
            Intent(ctx, MainActivity::class.java).putExtra("openPage", 2).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = ctx.getString(R.string.notif_ayat_title, a.sumber)
        val bigText = "${a.arab}\n\n${a.arti}"
        val n = Notification.Builder(ctx, "ayat")
            .setSmallIcon(R.drawable.ic_notif)
            .setLargeIcon(emblemBitmap(ctx))
            .setColor(Color.parseColor("#0A4A38"))
            .setContentTitle(title)
            .setContentText(a.arti)
            .setSubText(ctx.getString(R.string.notif_ayat_sub))
            .setStyle(Notification.BigTextStyle().setBigContentTitle(title).bigText(bigText))
            .setShowWhen(true).setWhen(System.currentTimeMillis())
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open).setAutoCancel(true).build()
        ctx.getSystemService(NotificationManager::class.java).notify(777, n)
        Prayer.scheduleAyat(ctx, true)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val (lat, lon) = Prayer.loc(ctx)
        val pending = goAsync()
        Prayer.fetchFresh(ctx, lat, lon) { pending.finish() }
    }
}
