package com.carrycheck.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.carrycheck.app.CarryCheckApp
import com.carrycheck.app.MainActivity
import com.carrycheck.app.R
import com.carrycheck.app.data.db.OutingEntity
import com.carrycheck.app.data.db.OutingItemEntity
import com.carrycheck.app.data.model.OutingStage
import com.carrycheck.app.domain.OutingProgressCalculator
import com.carrycheck.app.widget.CarryCheckWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

object NotificationHelper {
    const val CHANNEL_ONGOING = "carrycheck_ongoing"
    const val CHANNEL_REMINDER = "carrycheck_reminder"
    const val CHANNEL_HOME_WIFI = "carrycheck_home_wifi"

    private const val ONGOING_NOTIFICATION_ID = 4101
    private const val HOME_WIFI_NOTIFICATION_ID = 4102

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ONGOING, "外出状态常驻栏", NotificationManager.IMPORTANCE_LOW).apply {
                description = "外出期间在通知栏轻量展示已带出与待带回数量"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDER, "出发与返程提醒", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "行前核对与返程清点定时提醒"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_HOME_WIFI, "到家自动清点提醒", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "连上家用 Wi-Fi 后提醒打开返程核对表"
            }
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    fun syncOngoingNotification(
        context: Context,
        enabled: Boolean,
        outing: OutingEntity?,
        items: List<OutingItemEntity>
    ) {
        val nm = NotificationManagerCompat.from(context)
        if (!enabled || outing == null || !hasNotificationPermission(context)) {
            nm.cancel(ONGOING_NOTIFICATION_ID)
            return
        }
        val stage = runCatching { OutingStage.valueOf(outing.stage) }.getOrDefault(OutingStage.PACKING)
        if (stage != OutingStage.OUTING && stage != OutingStage.RETURNING) {
            nm.cancel(ONGOING_NOTIFICATION_ID)
            return
        }
        ensureChannels(context)
        val progress = OutingProgressCalculator.calculate(items)
        val openIntent = PendingIntent.getActivity(
            context,
            100,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("outing_id", outing.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("${outing.title} · ${stage.label}")
            .setContentText("已带出 ${progress.packedOutCount} 件 · 待带回 ${progress.pendingReturnCount} 件" +
                if (progress.unresolvedIssueCount > 0) " · 异常 ${progress.unresolvedIssueCount} 件" else "")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)

        if (stage == OutingStage.OUTING) {
            val switchIntent = PendingIntent.getBroadcast(
                context,
                101,
                Intent(context, OutingNotificationReceiver::class.java).apply {
                    action = OutingNotificationReceiver.ACTION_STAGE_RETURN
                    putExtra("outing_id", outing.id)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "开始返程清点", switchIntent)
        }
        val dismissIntent = PendingIntent.getBroadcast(
            context,
            102,
            Intent(context, OutingNotificationReceiver::class.java).apply {
                action = OutingNotificationReceiver.ACTION_DISMISS_ONGOING
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, "暂收起", dismissIntent)

        runCatching { nm.notify(ONGOING_NOTIFICATION_ID, builder.build()) }
    }

    fun cancelOngoing(context: Context) {
        NotificationManagerCompat.from(context).cancel(ONGOING_NOTIFICATION_ID)
    }

    fun showReminderNotification(
        context: Context,
        outingId: Long,
        title: String,
        body: String,
        isHomeWifi: Boolean = false
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val openIntent = PendingIntent.getActivity(
            context,
            outingId.toInt() + (if (isHomeWifi) 5000 else 2000),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("outing_id", outingId)
                putExtra("open_return_stage", isHomeWifi)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val channel = if (isHomeWifi) CHANNEL_HOME_WIFI else CHANNEL_REMINDER
        val notifId = if (isHomeWifi) HOME_WIFI_NOTIFICATION_ID else (4200 + (outingId % 500).toInt())
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openIntent)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notifId, notification) }
    }

    fun scheduleOutingReminder(
        context: Context,
        outingId: Long,
        outingTitle: String,
        isReturnReminder: Boolean,
        triggerAtMillis: Long?
    ) {
        val uniqueName = "carrycheck_rem_${outingId}_${if (isReturnReminder) "ret" else "dep"}"
        val wm = WorkManager.getInstance(context)
        if (triggerAtMillis == null) {
            wm.cancelUniqueWork(uniqueName)
            return
        }
        val delay = triggerAtMillis - System.currentTimeMillis()
        if (delay <= 5_000L) {
            wm.cancelUniqueWork(uniqueName)
            return
        }
        val input = Data.Builder()
            .putLong(ReminderWorker.KEY_OUTING_ID, outingId)
            .putString(ReminderWorker.KEY_TITLE, outingTitle)
            .putBoolean(ReminderWorker.KEY_IS_RETURN, isReturnReminder)
            .build()
        val req = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .build()
        wm.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, req)
    }
}

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val outingId = inputData.getLong(KEY_OUTING_ID, -1L)
        val isReturn = inputData.getBoolean(KEY_IS_RETURN, false)
        if (outingId <= 0L) return Result.success()

        val app = applicationContext as? CarryCheckApp ?: return Result.success()
        val outing = app.repository.getOutingById(outingId) ?: return Result.success()
        if (outing.stage == OutingStage.ARCHIVED.name) return Result.success()

        val items = app.repository.getOutingItems(outingId)
        val progress = OutingProgressCalculator.calculate(items)
        val title = if (isReturn) {
            "返程清点提醒 · ${outing.title}"
        } else {
            "出发核对提醒 · ${outing.title}"
        }
        val body = if (isReturn) {
            "共带出 ${progress.packedOutCount} 件，还有 ${progress.pendingReturnCount} 件待核对带回，离开前别落东西！"
        } else {
            val unpaid = progress.totalCount - progress.packedOutCount
            "当前已装 ${progress.packedOutCount}/${progress.totalCount} 件" +
                if (unpaid > 0) "，还有 $unpaid 件未勾选，点击完成行前检查。" else "，物品已带齐，别忘检查门窗水电！"
        }
        NotificationHelper.showReminderNotification(applicationContext, outingId, title, body, isHomeWifi = false)
        return Result.success()
    }

    companion object {
        const val KEY_OUTING_ID = "outing_id"
        const val KEY_TITLE = "title"
        const val KEY_IS_RETURN = "is_return"
    }
}

class OutingNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as? CarryCheckApp ?: return
        when (action) {
            ACTION_STAGE_RETURN -> {
                val outingId = intent.getLongExtra("outing_id", -1L)
                if (outingId > 0L) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            app.repository.updateOutingStage(outingId, OutingStage.RETURNING)
                            val updated = app.repository.getOutingById(outingId)
                            val items = app.repository.getOutingItems(outingId)
                            NotificationHelper.syncOngoingNotification(
                                context,
                                app.settingsStore.current().ongoingNotificationEnabled,
                                updated,
                                items
                            )
                            CarryCheckWidgetProvider.requestRefresh(context)
                        } finally {
                            pending.finish()
                        }
                    }
                }
            }
            ACTION_DISMISS_ONGOING -> {
                NotificationHelper.cancelOngoing(context)
            }
            Intent.ACTION_BOOT_COMPLETED -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        app.repository.getPrimaryActiveOuting()?.let { primary ->
                            val items = app.repository.getOutingItems(primary.id)
                            NotificationHelper.syncOngoingNotification(
                                context,
                                app.settingsStore.current().ongoingNotificationEnabled,
                                primary,
                                items
                            )
                        }
                        CarryCheckWidgetProvider.requestRefresh(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_STAGE_RETURN = "com.carrycheck.app.ACTION_STAGE_RETURN"
        const val ACTION_DISMISS_ONGOING = "com.carrycheck.app.ACTION_DISMISS_ONGOING"
    }
}
