package com.inktone.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.inktone.app.data.TtsPlayer

/** 听书的前台服务：让朗读在退出阅读页、切后台时继续。 */
class TtsService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                TtsPlayer.pause()
                updateNotification()
            }
            ACTION_RESUME -> {
                TtsPlayer.resume()
                updateNotification()
            }
            ACTION_STOP -> {
                TtsPlayer.stop()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> startForegroundCompat()
        }
        return START_STICKY
    }

    private fun startForegroundCompat() {
        ensureChannel(this)
        startForeground(NOTIFICATION_ID, buildNotification(this))
    }

    private fun updateNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(this))
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!TtsPlayer.isPlaying) TtsPlayer.stop()
    }

    companion object {
        private const val CHANNEL = "inktone_tts"
        private const val NOTIFICATION_ID = 4211
        const val ACTION_PAUSE = "com.inktone.app.tts.PAUSE"
        const val ACTION_RESUME = "com.inktone.app.tts.RESUME"
        const val ACTION_STOP = "com.inktone.app.tts.STOP"

        fun start(context: Context) {
            val intent = Intent(context, TtsService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, TtsService::class.java).setAction(ACTION_STOP))
            }
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, "听书", NotificationManager.IMPORTANCE_LOW).apply {
                        description = "墨音朗读时的播放控制"
                        setShowBadge(false)
                    }
                )
            }
        }

        private fun buildNotification(context: Context): Notification {
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            fun action(actionName: String, code: Int): PendingIntent = PendingIntent.getService(
                context, code,
                Intent(context, TtsService::class.java).setAction(actionName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = TtsPlayer.title.ifBlank { "听书" }
            val body = if (TtsPlayer.total > 0) "第 ${TtsPlayer.index + 1} / ${TtsPlayer.total} 段" else "准备中…"

            return NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(open)
                .setOngoing(TtsPlayer.isPlaying)
                .setOnlyAlertOnce(true)
                .addAction(
                    0,
                    if (TtsPlayer.isPlaying) "暂停" else "继续",
                    action(if (TtsPlayer.isPlaying) ACTION_PAUSE else ACTION_RESUME, 1)
                )
                .addAction(0, "停止", action(ACTION_STOP, 2))
                .build()
        }
    }
}
