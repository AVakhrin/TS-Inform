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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap

object WidgetIconUtils {

    fun createStatusBitmap(context: Context, backgroundColor: Int, sizePx: Int): Bitmap {
        val bitmap = createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        bitmap.applyCanvas {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = backgroundColor }
            val appIcon = context.packageManager.getApplicationIcon(context.packageName)

            if (appIcon is AdaptiveIconDrawable) {
                val path = appIcon.iconMask
                val matrix = Matrix()
                val bounds = RectF()
                path.computeBounds(bounds, true)
                matrix.setScale(sizePx / bounds.width(), sizePx / bounds.height())
                path.transform(matrix)
                drawPath(path, paint)
            } else {
                drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
            }
        }
        return bitmap
    }

    fun createWidgetBackgroundBitmap(context: Context, iconSizePx: Int): Bitmap {
        val bitmap = createBitmap(iconSizePx, iconSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val iconDrawable = context.packageManager.getApplicationIcon(context.packageName)

        if (iconDrawable is AdaptiveIconDrawable) {
            iconDrawable.setBounds(0, 0, iconSizePx, iconSizePx)
            iconDrawable.draw(canvas)

            val maskPath = iconDrawable.iconMask
            val matrix = Matrix()
            val bounds = RectF()
            maskPath.computeBounds(bounds, true)
            matrix.setScale(iconSizePx / bounds.width(), iconSizePx / bounds.height())
            maskPath.transform(matrix)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = Color.WHITE
                alpha = 120
            }
            canvas.drawPath(maskPath, paint)

            val fg = iconDrawable.foreground
            val inset = (iconSizePx * 0.15).toInt()
            fg.setBounds(inset, inset, iconSizePx - inset, iconSizePx - inset)
            fg.draw(canvas)
        }
        return bitmap
    }
}
