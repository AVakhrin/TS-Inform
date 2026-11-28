package com.playtomind.tsinform

import android.app.ActivityManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.ContextCompat

class TailscaleWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_layout)

            try {
                val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val iconSize = activityManager.launcherLargeIconSize
                val bitmap = WidgetIconUtils.createWidgetBackgroundBitmap(context, iconSize)
                views.setImageViewBitmap(R.id.widget_mask_bg, bitmap)
            } catch (_: Exception) {
                views.setImageViewResource(R.id.widget_mask_bg, R.mipmap.ic_launcher)
            }

            views.setTextViewText(R.id.widget_label, context.getString(R.string.app_name))

            val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_icon_container, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        // Запуск сервиса для немедленного обновления статуса VPN в виджете
        try {
            ContextCompat.startForegroundService(context, Intent(context, VpnMonitorService::class.java))
        } catch (_: Exception) { }
    }
}
