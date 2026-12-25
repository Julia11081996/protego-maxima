package com.protegimaxma.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object Snitch {
    private const val PREFS = "snitch"
    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun ensureChannel(c: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel("snitch", "Снитч", NotificationManager.IMPORTANCE_DEFAULT)
            )
            nm.createNotificationChannel(
                NotificationChannel("ritual", "Ритуалы", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    fun isRunning(c: Context): Boolean = p(c).getString("state", "idle") == "running"
    fun isPaused(c: Context): Boolean = p(c).getString("state", "idle") == "paused"
    fun duration(c: Context): Long = p(c).getLong("duration", 15 * 60000L)

    fun remaining(c: Context): Long {
        return when (p(c).getString("state", "idle")) {
            "running" -> (p(c).getLong("end", 0) - SystemClock.elapsedRealtime()).coerceAtLeast(0)
            "paused" -> p(c).getLong("remaining", 0)
            else -> 0
        }
    }

    fun start(c: Context, minutes: Int) {
        val dur = minutes * 60000L
        p(c).edit()
            .putLong("duration", dur)
            .putLong("end", SystemClock.elapsedRealtime() + dur)
            .putString("state", "running")
            .apply()
        schedule(c, dur)
    }

    fun pause(c: Context) {
        val rem = remaining(c)
        p(c).edit().putLong("remaining", rem).putString("state", "paused").apply()
        cancelAlarm(c)
    }

    fun resume(c: Context) {
        val rem = p(c).getLong("remaining", 0)
        if (rem <= 0) { reset(c); return }
        p(c).edit().putLong("end", SystemClock.elapsedRealtime() + rem).putString("state", "running").apply()
        schedule(c, rem)
    }

    fun reset(c: Context) {
        p(c).edit().putString("state", "idle").apply()
        cancelAlarm(c)
    }

    private fun schedule(c: Context, delay: Long) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            c, 1, Intent(c, SnitchReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + delay, pi)
    }

    private fun cancelAlarm(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            c, 1, Intent(c, SnitchReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }
}

class SnitchReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Snitch.ensureChannel(context)
        Snitch.reset(context)
        Store.bumpCounter(context, "snitch_done")
        val n = androidx.core.app.NotificationCompat.Builder(context, "snitch")
            .setSmallIcon(android.R.drawable.star_big_on)
            .setContentTitle("Снитч сложил крылышки")
            .setContentText("Отведённое время закончилось. Вы сами решаете, что дальше.")
            .setAutoCancel(true)
            .build()
        try {
            androidx.core.app.NotificationManagerCompat.from(context).notify(1, n)
        } catch (e: Exception) {}
    }
}

object Rituals {
    fun scheduleDaily(c: Context) {
        if (!Store.ritualEnabled(c)) { cancel(c); return }
        val list = Store.rituals(c)
        if (list.isEmpty()) { cancel(c); return }
        var bestHour = -1
        var bestMin = -1
        for (r in list) {
            val t = r.split("|").getOrNull(1) ?: continue
            val mm = Regex("(\\d{1,2})[:.](\\d{2})").find(t.trim()) ?: continue
            val h = mm.groupValues[1].toIntOrNull() ?: continue
            val m = mm.groupValues[2].toIntOrNull() ?: continue
            if (bestHour < 0 || (h < bestHour) || (h == bestHour && m < bestMin)) {
                bestHour = h; bestMin = m
            }
        }
        if (bestHour < 0) { cancel(c); return }
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, bestHour)
        cal.set(Calendar.MINUTE, bestMin)
        cal.set(Calendar.SECOND, 0)
        if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1)
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            c, 2, Intent(c, RitualReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
    }

    fun cancel(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            c, 2, Intent(c, RitualReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }
}

class RitualReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Snitch.ensureChannel(context)
        val list = Store.rituals(context)
        val text = list.getOrNull(0)?.split("|")?.getOrNull(0) ?: "Волшебная пауза"
        val n = androidx.core.app.NotificationCompat.Builder(context, "ritual")
            .setSmallIcon(android.R.drawable.ic_menu_today)
            .setContentTitle("Волшебная пауза")
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        try {
            androidx.core.app.NotificationManagerCompat.from(context).notify(2, n)
        } catch (e: Exception) {}
        Rituals.scheduleDaily(context)
    }
}
