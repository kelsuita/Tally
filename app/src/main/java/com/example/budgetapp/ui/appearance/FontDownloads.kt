package com.example.budgetapp.ui.appearance

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.IBinder
import com.example.budgetapp.MainActivity
import com.example.budgetapp.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 梦源宋体 Full VF（约 60 MB）的前台下载管理器。
 * 使用前台服务保证切换应用或锁屏后仍可继续下载，通知栏展示实时进度。
 */
object FontDownloads {
    sealed interface State {
        data object Idle : State
        data class Running(val progress: Float) : State
        data object Done : State
        data object Failed : State
        data object Cancelled : State
    }

    internal const val EXTRA_OPEN_THEME = "com.kelsuita.tally.OPEN_THEME"
    internal const val EXTRA_SESSION = "com.kelsuita.tally.FONT_SESSION"

    internal const val ChannelId = "font_download"
    internal const val ProgressId = 4101
    internal const val ActionCancel = "com.kelsuita.tally.CANCEL_FONT_DOWNLOAD"
    internal const val DoneNoticeMs = 4000L

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _dialogHidden = MutableStateFlow(false)
    val dialogHidden: StateFlow<Boolean> = _dialogHidden.asStateFlow()

    private val session = java.util.concurrent.atomic.AtomicInteger(0)

    fun start(context: Context) {
        if (_state.value is State.Running) return
        val token = session.incrementAndGet()
        _dialogHidden.value = false
        _state.value = State.Running(progress = 0f)
        try {
            val intent = Intent(context, FontDownloadService::class.java).apply {
                putExtra(EXTRA_SESSION, token)
            }
            context.startForegroundService(intent)
        } catch (_: Throwable) {
            if (token == session.get()) {
                _state.value = State.Failed
                _dialogHidden.value = false
            }
        }
    }

    fun hideDialog() {
        _dialogHidden.value = true
    }

    fun showDialog() {
        _dialogHidden.value = false
    }

    fun cancel(context: Context) {
        session.incrementAndGet()
        context.stopService(Intent(context, FontDownloadService::class.java))
        AppFonts.clearSerifPartial(context)
        _state.value = State.Cancelled
        _dialogHidden.value = false
    }

    fun reset() {
        if (_state.value is State.Running) return
        session.incrementAndGet()
        _state.value = State.Idle
        _dialogHidden.value = false
    }

    internal fun isCurrent(token: Int): Boolean = token == session.get()

    internal fun publish(token: Int, progress: Float) {
        if (token != session.get()) return
        if (_state.value is State.Running) {
            _state.value = State.Running(progress.coerceIn(0f, 1f))
        }
    }

    internal fun finish(token: Int, success: Boolean) {
        if (token != session.get()) return
        if (_state.value !is State.Running) return
        _dialogHidden.value = false
        _state.value = if (success) State.Done else State.Failed
    }

    /** 服务被销毁时若仍处于下载态（例如被系统回收），收尾状态避免界面卡在 Running。 */
    internal fun serviceStopped(token: Int) {
        if (token != session.get()) return
        if (_state.value is State.Running) {
            _state.value = State.Cancelled
            _dialogHidden.value = false
        }
    }
}

/**
 * 在后台下载梦源宋体可变字体，通知栏实时显示进度与取消操作。
 */
class FontDownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var downloading = false
    private var generation = 0
    private var currentToken = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == FontDownloads.ActionCancel) {
            val current = TallyAppearanceStore.load(this)
            if (current.fontChoice == AppFonts.DOWNLOADED_SERIF && !AppFonts.serifDownloaded(this)) {
                TallyAppearanceStore.save(this, current.copy(fontChoice = AppFonts.FOLLOW_SYSTEM))
            }
            FontDownloads.cancel(this)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val token = intent?.getIntExtra(FontDownloads.EXTRA_SESSION, 0) ?: 0
        if (!FontDownloads.isCurrent(token) || downloading) {
            return START_NOT_STICKY
        }
        downloading = true
        currentToken = token
        val run = ++generation
        createChannel()
        startForeground(FontDownloads.ProgressId, progressNotification(0f))
        scope.launch {
            var success = false
            try {
                AppFonts.downloadSerif(applicationContext) { value ->
                    if (run == generation && FontDownloads.isCurrent(token)) {
                        FontDownloads.publish(token, value)
                        notify(FontDownloads.ProgressId, progressNotification(value))
                    }
                }
                success = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                success = false
            }
            downloading = false
            if (coroutineContext.isActive && run == generation) {
                FontDownloads.finish(token, success)
                if (success && FontDownloads.isCurrent(token)) {
                    notify(FontDownloads.ProgressId, doneNotification())
                    delay(FontDownloads.DoneNoticeMs)
                }
                if (run == generation) {
                    stopForeground(STOP_FOREGROUND_DETACH)
                    cancelNotification(FontDownloads.ProgressId)
                }
            }
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (downloading) {
            FontDownloads.serviceStopped(currentToken)
        }
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            FontDownloads.ChannelId,
            "字体下载",
            NotificationManager.IMPORTANCE_LOW,
        ).apply { setShowBadge(false) }
        manager.createNotificationChannel(channel)
    }

    private fun progressNotification(progress: Float): Notification {
        val percent = (progress * 100).toInt().coerceIn(0, 100)
        return Notification.Builder(this, FontDownloads.ChannelId)
            .setSmallIcon(R.drawable.ic_qs_record)
            .setContentTitle("正在下载梦源宋体")
            .setContentText("下载中 $percent%")
            .setProgress(100, percent, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openThemeIntent())
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_qs_record),
                    "取消",
                    cancelIntent(),
                ).build(),
            )
            .build()
    }

    private fun cancelIntent(): PendingIntent {
        val intent = Intent(this, FontDownloadService::class.java).apply {
            action = FontDownloads.ActionCancel
        }
        return PendingIntent.getService(
            this,
            2,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun doneNotification(): Notification =
        Notification.Builder(this, FontDownloads.ChannelId)
            .setSmallIcon(R.drawable.ic_qs_record)
            .setContentTitle("字体下载完成")
            .setContentText("梦源宋体 Full VF 已安装")
            .setAutoCancel(true)
            .setContentIntent(openThemeIntent())
            .build()

    private fun notify(id: Int, notification: Notification) {
        getSystemService(NotificationManager::class.java)?.notify(id, notification)
    }

    private fun cancelNotification(id: Int) {
        getSystemService(NotificationManager::class.java)?.cancel(id)
    }

    private fun openThemeIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(FontDownloads.EXTRA_OPEN_THEME, true)
        }
        return PendingIntent.getActivity(
            this,
            1,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
