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

    const val EXTRA_OPEN_THEME = "com.kelsuita.tally.OPEN_THEME"

    internal const val ChannelId = "font_download"
    internal const val ProgressId = 4101
    internal const val ActionCancel = "com.kelsuita.tally.CANCEL_FONT_DOWNLOAD"
    internal const val DoneNoticeMs = 4000L

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _dialogHidden = MutableStateFlow(false)
    val dialogHidden: StateFlow<Boolean> = _dialogHidden.asStateFlow()

    fun start(context: Context) {
        if (_state.value is State.Running) return
        _dialogHidden.value = false
        _state.value = State.Running(progress = 0f)
        context.startForegroundService(Intent(context, FontDownloadService::class.java))
    }

    fun hideDialog() {
        _dialogHidden.value = true
    }

    fun showDialog() {
        _dialogHidden.value = false
    }

    fun cancel(context: Context) {
        context.stopService(Intent(context, FontDownloadService::class.java))
        _state.value = State.Cancelled
        _dialogHidden.value = false
    }

    fun reset() {
        if (_state.value is State.Running) return
        _state.value = State.Idle
        _dialogHidden.value = false
    }

    internal fun publish(progress: Float) {
        _state.value = State.Running(progress)
    }

    internal fun finish(success: Boolean) {
        _state.value = if (success) State.Done else State.Failed
    }
}

/**
 * 在后台下载梦源宋体可变字体，通知栏实时显示进度与取消操作。
 */
class FontDownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var downloading = false
    private var generation = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == FontDownloads.ActionCancel) {
            val current = TallyAppearanceStore.load(this)
            if (current.fontChoice == AppFonts.DOWNLOADED_SERIF && !AppFonts.serifDownloaded(this)) {
                TallyAppearanceStore.save(this, current.copy(fontChoice = AppFonts.FOLLOW_SYSTEM))
            }
            FontDownloads.cancel(this)
            return START_NOT_STICKY
        }
        if (downloading) return START_NOT_STICKY
        downloading = true
        val run = ++generation
        createChannel()
        startForeground(FontDownloads.ProgressId, progressNotification(0f))
        scope.launch {
            var success = false
            try {
                AppFonts.downloadSerif(applicationContext) { value ->
                    FontDownloads.publish(value)
                    notify(FontDownloads.ProgressId, progressNotification(value))
                }
                success = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                success = false
            }
            downloading = false
            if (coroutineContext.isActive && run == generation) {
                FontDownloads.finish(success)
                if (success) {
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
