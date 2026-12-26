package com.saiyanstrong.util.rest

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import com.saiyanstrong.MainActivity
import com.saiyanstrong.R
import com.saiyanstrong.presentation.theme.MangaDay
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The notification of the rest timer, also on the lock screen. The sound and the vibration come from [RestAlert]. */
class RestNotifications @Inject constructor(@ApplicationContext private val context: Context) {

    /** The time counts down by itself. */
    fun running(endsMs: Long, next: String?): Notification = builder(CHANNEL_RUNNING, next)
        .setContentTitle("Rest")
        .setWhen(endsMs).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
        .addAction(0, "−30 s", action(RestService.ACTION_LESS))
        .addAction(0, "+30 s", action(RestService.ACTION_MORE))
        .addAction(0, "Skip", action(RestService.ACTION_SKIP))
        .build()

    /** [popUp] = at the top of the screen for a moment, over another app. */
    fun over(next: String?, popUp: Boolean): Notification = builder(if (popUp) CHANNEL_OVER else CHANNEL_RUNNING, next)
        .setContentTitle("GO! Rest is over")
        .setShowWhen(false)
        .setPriority(if (popUp) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
        .addAction(0, "+30 s", action(RestService.ACTION_MORE))
        .build()

    private fun builder(channelId: String, next: String?): NotificationCompat.Builder {
        createChannels()
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_rest)
            .setColor(MangaDay.red.toArgb())
            .setContentText(next)
            .setContentIntent(openWorkout())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            // Else Android may wait ten seconds before it shows it.
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
    }

    private fun createChannels() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val running = NotificationChannel(CHANNEL_RUNNING, "Rest timer", NotificationManager.IMPORTANCE_LOW)
        val over = NotificationChannel(CHANNEL_OVER, "Rest is over", NotificationManager.IMPORTANCE_HIGH)
        listOf(running, over).forEach {
            it.setSound(null, null)
            it.enableVibration(false)
            it.setShowBadge(false)
            it.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannels(listOf(running, over))
    }

    private fun action(name: String): PendingIntent = PendingIntent.getService(
        context, 0, Intent(context, RestService::class.java).setAction(name), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun openWorkout(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            // The open app comes back as it is.
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_OPEN_WORKOUT, true)
        return PendingIntent.getActivity(context, REQUEST_OPEN, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        const val EXTRA_OPEN_WORKOUT = "open_workout"
        private const val CHANNEL_RUNNING = "rest_timer"
        private const val CHANNEL_OVER = "rest_over"
        private const val REQUEST_OPEN = 4300
    }
}
