package com.saiyanstrong.util.rest

import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.app.Notification
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn

/**
 * Runs while there is a rest and shows its notification, so [RestTimerController] keeps counting with the phone locked. It stops by
 * itself. If Android doesn't allow it, it just ends and the timer goes on in the app.
 */
@AndroidEntryPoint
class RestService : Service() {

    @Inject lateinit var restTimer: RestTimerController
    @Inject lateinit var notifications: RestNotifications

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastStartId = 0
    private var wakeLock: PowerManager.WakeLock? = null
    /** The end of the rest the wake lock was taken for. */
    private var awakeForEndMs: Long? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val isFirst = lastStartId == 0
        lastStartId = startId
        when (intent?.action) {
            ACTION_LESS -> restTimer.adjust(-30)
            ACTION_MORE -> restTimer.adjust(30)
            ACTION_SKIP -> restTimer.skip()
        }
        if (isFirst) combine(restTimer.state, restTimer.next) { state, next -> show(state, next) }.launchIn(scope)
        else show(restTimer.state.value, restTimer.next.value)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        letSleep()
        super.onDestroy()
    }

    private fun show(state: RestState, next: String?) {
        val rest = state.rest
        when {
            rest != null -> {
                stayAwakeUntil(rest.endsMs)
                goForeground(ID_RUNNING, notifications.running(rest.endsMs, next))
            }
            state.ended != null -> goForeground(ID_OVER, notifications.over(next, popUp = !isAppOnScreen()))
            else -> end()
        }
    }

    private fun goForeground(id: Int, notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0
        runCatching { ServiceCompat.startForeground(this, id, notification, type) }.onFailure { end() }
    }

    private fun end() {
        letSleep()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf(lastStartId) // not if another rest was started in the meantime
    }

    /**
     * Until the end of the rest and of "GO!" after it, where +30 s must still work. Another end (+30, −30) starts the time limit again,
     * so the phone can't fall asleep before it.
     */
    private fun stayAwakeUntil(endsMs: Long) {
        if (awakeForEndMs == endsMs) return
        awakeForEndMs = endsMs
        val lock = wakeLock ?: getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SaiyanStrong:rest").apply { setReferenceCounted(false) }.also { wakeLock = it }
        val leftMs = (endsMs - System.currentTimeMillis()).coerceAtLeast(0)
        // Not counted, so taking it again replaces the old limit.
        runCatching { lock.acquire(leftMs + RestTimerController.GO_MS + SPARE_MS) }
    }

    private fun letSleep() {
        awakeForEndMs = null
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
    }

    private fun isAppOnScreen(): Boolean {
        val process = RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(process)
        return process.importance <= RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    companion object {
        const val ACTION_LESS = "com.saiyanstrong.rest.LESS"
        const val ACTION_MORE = "com.saiyanstrong.rest.MORE"
        const val ACTION_SKIP = "com.saiyanstrong.rest.SKIP"
        private const val ID_RUNNING = 4301
        private const val ID_OVER = 4302
        private const val SPARE_MS = 5_000L
    }
}
