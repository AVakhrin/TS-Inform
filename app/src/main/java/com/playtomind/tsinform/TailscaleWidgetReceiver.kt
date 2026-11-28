/*
 * Copyright 2026 PlayToMind Studio
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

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
