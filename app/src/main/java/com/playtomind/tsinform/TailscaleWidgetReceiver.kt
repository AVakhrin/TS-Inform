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

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Точка входа виджета.
 *
 * 1. Состояние рисуется синхронно здесь же — виджет обязан выглядеть правильно
 *    сразу после добавления, перезагрузки и обновления пакета.
 * 2. Дополнительно пытаемся поднять сервис-вотчдог: он умеет обновлять виджет
 *    в реальном времени, пока живёт.
 */
class TailscaleWidgetReceiver : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_USER_UNLOCKED -> {
                Log.i(WidgetRenderer.TAG, "system event: ${intent.action}")
                WidgetRenderer.renderAll(context, force = true)
                startMonitorService(context)
            }

            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        Log.i(WidgetRenderer.TAG, "onUpdate: ids=${appWidgetIds.toList()}")
        WidgetRenderer.renderAll(context, force = true)
        startMonitorService(context)
    }

    override fun onEnabled(context: Context) {
        Log.i(WidgetRenderer.TAG, "onEnabled")
        WidgetRenderer.renderAll(context, force = true)
        startMonitorService(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        // изменение размера / смена темы лаунчера
        WidgetRenderer.renderAll(context, force = true)
    }

    private fun startMonitorService(context: Context) {
        try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, VpnMonitorService::class.java)
            )
            Log.i(WidgetRenderer.TAG, "foreground service requested")
        } catch (e: Exception) {
            // На Android 12+ запуск FGS из broadcast может быть запрещён.
            // Не критично: состояние уже отрисовано синхронно, а раз в 30 минут
            // виджет всё равно перерисует система по updatePeriodMillis.
            Log.w(WidgetRenderer.TAG, "cannot start foreground service: ${e.javaClass.simpleName}", e)
        }
    }
}
