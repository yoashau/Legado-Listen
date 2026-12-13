// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.legado.app.R

/** Holds the Android process and renderer while a user-initiated model task is active. */
class ModelWorkService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channel, "后台 AI 任务", NotificationManager.IMPORTANCE_LOW))
        }
        val resume = PendingIntent.getActivity(
            this, 0, Intent(this, InkAuraActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        try {
            startForeground(14501, NotificationCompat.Builder(this, channel)
                .setSmallIcon(R.drawable.ic_book_has)
                .setContentTitle(getString(R.string.app_name))
                .setContentText("AI 任务正在后台运行")
                .setContentIntent(resume)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setOngoing(true)
                .build())
        } catch (_: IllegalStateException) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        started = true
        if (!requested) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (wakeLock == null) {
            val power = getSystemService(POWER_SERVICE) as PowerManager
            wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:model-work")
                .apply { setReferenceCounted(false); acquire(6 * 60 * 60 * 1000L) }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf(startId)
    }

    override fun onDestroy() {
        started = false
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        super.onDestroy()
    }

    internal companion object {
        private const val channel = "inkaura_model_work"
        private var requested = false
        private var started = false

        fun keepRunning(context: Context) {
            requested = true
            try {
                ContextCompat.startForegroundService(context, Intent(context, ModelWorkService::class.java))
            } catch (_: IllegalStateException) {
                // Background starts can be denied by Android. The active WebView can still finish its request.
            }
        }

        fun stopKeeping(context: Context) {
            requested = false
            if (started) context.stopService(Intent(context, ModelWorkService::class.java))
        }
    }
}
