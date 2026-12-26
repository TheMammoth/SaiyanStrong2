package com.saiyanstrong.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.saiyanstrong.MainActivity
import com.saiyanstrong.R
import com.saiyanstrong.domain.model.RecapKind
import com.saiyanstrong.presentation.theme.MangaDay
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** "Your weekly recap is ready" — tapping opens that recap. Silently does nothing without permission. */
class RecapNotifier @Inject constructor(@ApplicationContext private val context: Context) {

    fun notifyReady(kind: RecapKind, startMs: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Recaps", NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_KIND, kind.name)
            putExtra(EXTRA_START, startMs)
        }
        val pending = PendingIntent.getActivity(
            context, kind.ordinal, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (kind == RecapKind.WEEK) "Your weekly recap is ready" else "Your monthly recap is ready"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_rest)
            .setColor(MangaDay.red.toArgb())
            .setContentTitle(title)
            .setContentText("Sessions, PRs, bar speed and your Power Level progress.")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_BASE + kind.ordinal, notification) }
    }

    companion object {
        const val CHANNEL_ID = "recaps"
        const val EXTRA_KIND = "recap_kind"
        const val EXTRA_START = "recap_start"
        private const val NOTIFICATION_BASE = 4200
    }
}
