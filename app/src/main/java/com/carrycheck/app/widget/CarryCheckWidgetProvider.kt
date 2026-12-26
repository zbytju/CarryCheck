package com.carrycheck.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.carrycheck.app.CarryCheckApp
import com.carrycheck.app.MainActivity
import com.carrycheck.app.R
import com.carrycheck.app.data.model.OutingStage
import com.carrycheck.app.data.model.ReturnStatus
import com.carrycheck.app.domain.OutingProgressCalculator
import com.carrycheck.app.service.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CarryCheckWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action !in setOf(ACTION_TOGGLE_ITEM, ACTION_SWITCH_STAGE, ACTION_REFRESH)) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? CarryCheckApp ?: return@launch
                when (action) {
                    ACTION_TOGGLE_ITEM -> {
                        val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1L)
                        val isReturnMode = intent.getBooleanExtra(EXTRA_RETURN_MODE, false)
                        val primary = app.repository.getPrimaryActiveOuting()
                        val item = primary?.let { app.repository.getOutingItems(it.id).firstOrNull { x -> x.id == itemId } }
                        if (item != null) {
                            if (isReturnMode) app.repository.toggleReturned(item) else app.repository.togglePackedOut(item)
                            val updatedItems = app.repository.getOutingItems(primary.id)
                            NotificationHelper.syncOngoingNotification(
                                context,
                                app.settingsStore.current().ongoingNotificationEnabled,
                                primary,
                                updatedItems
                            )
                        }
                    }
                    ACTION_SWITCH_STAGE -> {
                        val primary = app.repository.getPrimaryActiveOuting()
                        if (primary != null) {
                            val current = runCatching { OutingStage.valueOf(primary.stage) }.getOrDefault(OutingStage.PACKING)
                            val next = when (current) {
                                OutingStage.PACKING -> OutingStage.OUTING
                                OutingStage.OUTING -> OutingStage.RETURNING
                                OutingStage.RETURNING -> OutingStage.PACKING
                                OutingStage.ARCHIVED -> OutingStage.PACKING
                            }
                            app.repository.updateOutingStage(primary.id, next)
                            val refreshed = app.repository.getOutingById(primary.id)
                            val items = app.repository.getOutingItems(primary.id)
                            NotificationHelper.syncOngoingNotification(
                                context,
                                app.settingsStore.current().ongoingNotificationEnabled,
                                refreshed,
                                items
                            )
                        }
                    }
                }
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, CarryCheckWidgetProvider::class.java))
                updateAllWidgets(context, mgr, ids)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_ITEM = "com.carrycheck.app.WIDGET_TOGGLE_ITEM"
        const val ACTION_SWITCH_STAGE = "com.carrycheck.app.WIDGET_SWITCH_STAGE"
        const val ACTION_REFRESH = "com.carrycheck.app.WIDGET_REFRESH"
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_RETURN_MODE = "extra_return_mode"

        private val ROW_IDS = intArrayOf(
            R.id.widget_row_0,
            R.id.widget_row_1,
            R.id.widget_row_2,
            R.id.widget_row_3,
            R.id.widget_row_4
        )

        fun requestRefresh(context: Context) {
            val intent = Intent(context, CarryCheckWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            context.sendBroadcast(intent)
        }

        private suspend fun updateAllWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            if (appWidgetIds.isEmpty()) return
            val app = context.applicationContext as? CarryCheckApp ?: return
            val primary = app.repository.getPrimaryActiveOuting()
            val items = primary?.let { app.repository.getOutingItems(it.id) }.orEmpty()

            appWidgetIds.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_carrycheck)
                val openAppIntent = PendingIntent.getActivity(
                    context,
                    widgetId,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        if (primary != null) putExtra("outing_id", primary.id)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_title, openAppIntent)
                views.setOnClickPendingIntent(R.id.widget_summary, openAppIntent)

                if (primary == null) {
                    views.setTextViewText(R.id.widget_title, "点物 · 暂无主行程")
                    views.setTextViewText(R.id.widget_stage_badge, "新建")
                    views.setTextViewText(R.id.widget_summary, "点击打开点物，记录本次出门带物")
                    views.setOnClickPendingIntent(R.id.widget_stage_badge, openAppIntent)
                    ROW_IDS.forEach { views.setViewVisibility(it, View.GONE) }
                } else {
                    val stage = runCatching { OutingStage.valueOf(primary.stage) }.getOrDefault(OutingStage.PACKING)
                    val isReturnMode = stage == OutingStage.OUTING || stage == OutingStage.RETURNING
                    val progress = OutingProgressCalculator.calculate(items)

                    views.setTextViewText(R.id.widget_title, primary.title)
                    views.setTextViewText(R.id.widget_stage_badge, "${stage.shortLabel} ↻")
                    views.setTextViewText(
                        R.id.widget_summary,
                        if (isReturnMode) {
                            "已带出 ${progress.packedOutCount} 件 · 已带回 ${progress.returnedCount}/${progress.returnableCount} · 点下列项快捷打勾"
                        } else {
                            "带出进度 ${progress.packedOutCount}/${progress.totalCount} · 点下列项快捷打勾"
                        }
                    )

                    val stagePending = PendingIntent.getBroadcast(
                        context,
                        widgetId * 10 + 9,
                        Intent(context, CarryCheckWidgetProvider::class.java).apply {
                            action = ACTION_SWITCH_STAGE
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_stage_badge, stagePending)

                    val displayItems = if (isReturnMode) {
                        items.filter { it.packedOut && !it.isConsumable }
                            .sortedBy { it.returnStatus == ReturnStatus.RETURNED.name }
                    } else {
                        items.sortedBy { it.packedOut }
                    }.take(ROW_IDS.size)

                    ROW_IDS.forEachIndexed { idx, rowViewId ->
                        val item = displayItems.getOrNull(idx)
                        if (item == null) {
                            views.setViewVisibility(rowViewId, View.GONE)
                        } else {
                            views.setViewVisibility(rowViewId, View.VISIBLE)
                            val checked = if (isReturnMode) {
                                item.returnStatus == ReturnStatus.RETURNED.name
                            } else {
                                item.packedOut
                            }
                            val qtyStr = if (item.quantity > 1) " ×${item.quantity}" else ""
                            val mark = if (checked) "☑" else "☐"
                            views.setTextViewText(rowViewId, "$mark  ${item.name}$qtyStr")

                            val togglePending = PendingIntent.getBroadcast(
                                context,
                                widgetId * 100 + idx + 1,
                                Intent(context, CarryCheckWidgetProvider::class.java).apply {
                                    action = ACTION_TOGGLE_ITEM
                                    putExtra(EXTRA_ITEM_ID, item.id)
                                    putExtra(EXTRA_RETURN_MODE, isReturnMode)
                                },
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            views.setOnClickPendingIntent(rowViewId, togglePending)
                        }
                    }
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
