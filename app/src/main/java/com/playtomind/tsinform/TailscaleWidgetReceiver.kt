package com.playtomind.tsinform

import android.app.ActivityManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.widget.RemoteViews

class TailscaleWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        // ВОТ ОН, ВАШ ЦИКЛ
        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_layout)

            try {
                val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val iconSize = activityManager.launcherLargeIconSize

                // Современный способ создания бит мап через KTX
                val bitmap = Bitmap.createBitmap(iconSize, iconSize, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)

                val iconDrawable = context.packageManager.getApplicationIcon(context.packageName)

                if (iconDrawable is AdaptiveIconDrawable) {
                    iconDrawable.setBounds(0, 0, iconSize, iconSize)
                    iconDrawable.draw(canvas)

                    val maskPath = iconDrawable.iconMask
                    val matrix = Matrix()
                    val bounds = RectF()
                    maskPath.computeBounds(bounds, true)
                    matrix.setScale(iconSize / bounds.width(), iconSize / bounds.height())
                    maskPath.transform(matrix)

                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 3f
                        color = Color.WHITE
                        alpha = 120
                    }
                    canvas.drawPath(maskPath, paint)

                    val fg = iconDrawable.foreground
                    val inset = (iconSize * 0.15).toInt()
                    fg.setBounds(inset, inset, iconSize - inset, iconSize - inset)
                    fg.draw(canvas)
                }
                views.setImageViewBitmap(R.id.widget_mask_bg, bitmap)
            } catch (_: Exception) { // Символ "_" означает, что ошибка игнорируется
                views.setImageViewResource(R.id.widget_mask_bg, R.mipmap.ic_launcher)
            }

            // Текст и клик
            views.setTextViewText(R.id.widget_label, context.getString(R.string.app_name))

            val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            val pendingIntent = PendingIntent.getActivity(context, 0, launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
