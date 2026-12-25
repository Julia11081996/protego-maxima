package com.protegimaxma.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class QuickCaptureWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateOne(context, appWidgetManager, id)
    }

    private fun updateOne(context: Context, mgr: AppWidgetManager, id: Int) {
        val views = RemoteViews(context.packageName, R.layout.quick_capture_widget)
        val toPensieve = Intent(context, MainActivity::class.java).putExtra("tab", 2)
        views.setOnClickPendingIntent(
            R.id.btn_pensieve,
            PendingIntent.getActivity(context, 0, toPensieve,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        )
        val toToday = Intent(context, MainActivity::class.java).putExtra("tab", 0)
        views.setOnClickPendingIntent(
            R.id.btn_today,
            PendingIntent.getActivity(context, 1, toToday,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        )
        mgr.updateAppWidget(id, views)
    }

    companion object {
        fun push(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, QuickCaptureWidget::class.java))
            QuickCaptureWidget().onUpdate(context, mgr, ids)
        }
    }
}
