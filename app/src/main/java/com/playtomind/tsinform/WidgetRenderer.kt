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

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.util.Log
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap

/**
 * Отрисовка виджета — единственный путь, которым виджет попадает на экран.
 *
 * Раньше фон рисовал ресивер, а статусную иконку — только сервис, поэтому
 * при неработающем сервисе виджет навсегда застревал в состоянии
 * «на момент добавления».
 */
object WidgetRenderer {

    const val TAG = "TSInform"
    const val TAILSCALE_PACKAGE = "com.tailscale.ipn"

    private const val REQUEST_OPEN_TAILSCALE = 555
    private const val BASE_ICON_DP = 56

    /** Последнее отрисованное состояние — чтобы не гонять IPC в лаунчер зря. */
    @Volatile
    private var lastRenderedStatus: Int? = null

    /**
     * Перерисовать все экземпляры виджета по текущему состоянию сети.
     *
     * @param force true — рисовать даже если статус не изменился
     *        (добавление виджета, перезагрузка лаунчера, смена темы).
     */
    fun renderAll(context: Context, force: Boolean = false) {
        val status = VpnStatus.detect(context)

        if (!force && status == lastRenderedStatus) {
            Log.d(TAG, "renderAll(): status=${VpnStatus.label(status)} unchanged, skip")
            return
        }

        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, TailscaleWidgetReceiver::class.java)
        )

        Log.i(TAG, "renderAll(): status=${VpnStatus.label(status)} widgets=${ids.size}")

        if (ids.isEmpty()) return

        val views = buildViews(context, status)
        ids.forEach { id ->
            try {
                manager.updateAppWidget(id, views)
            } catch (e: Exception) {
                Log.e(TAG, "updateAppWidget($id) failed", e)
            }
        }

        lastRenderedStatus = status
    }

    private fun buildViews(context: Context, status: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_layout)

        val color = ContextCompat.getColor(context, VpnStatus.colorRes(status))
        val sizePx = (BASE_ICON_DP * context.resources.displayMetrics.density).toInt()
        val maskBitmap = createMaskBitmap(context, color, sizePx)

        views.setImageViewBitmap(R.id.widget_mask_bg, maskBitmap)
        views.setImageViewResource(R.id.widget_icon, VpnStatus.iconRes(status))
        views.setTextViewText(R.id.widget_label, context.getString(R.string.app_name))

        // иконка статуса занимает ~70% маски
        val padding = (maskBitmap.width * 0.15).toInt()
        views.setViewPadding(R.id.widget_icon, padding, padding, padding, padding)

        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(TAILSCALE_PACKAGE)
            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP) }

        if (launchIntent != null) {
            val pi = PendingIntent.getActivity(
                context,
                REQUEST_OPEN_TAILSCALE,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_icon_container, pi)
        }

        return views
    }

    /** Залитая цветом статуса маска иконки приложения (круг, сквиркл и т.п.). */
    private fun createMaskBitmap(context: Context, color: Int, sizePx: Int): Bitmap =
        createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).applyCanvas {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            val appIcon = context.packageManager.getApplicationIcon(context.packageName)

            if (appIcon is AdaptiveIconDrawable) {
                drawPath(scaledMask(appIcon.iconMask, sizePx), paint)
            } else {
                drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
            }
        }

    private fun scaledMask(mask: Path, sizePx: Int): Path {
        val bounds = RectF()
        mask.computeBounds(bounds, true)
        if (bounds.width() == 0f || bounds.height() == 0f) return mask

        val matrix = Matrix()
        matrix.setScale(sizePx / bounds.width(), sizePx / bounds.height())
        mask.transform(matrix)
        return mask
    }
}
