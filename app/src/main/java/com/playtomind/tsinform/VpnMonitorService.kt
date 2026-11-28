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

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Держит виджет в актуальном состоянии, пока приложение работает в фоне.
 *
 * Сигналы об изменениях сети складываются в conflated-канал: серия быстрых
 * событий сворачивается в одно обновление, но финальное состояние не теряется
 * (прежняя реализация отменяла Job и могла «застрять» на устаревшем статусе).
 */
class VpnMonitorService : Service() {

    private val scope = MainScope()
    private val channelId = "vpn_monitor_channel"

    private val updateSignal = Channel<Unit>(Channel.CONFLATED)
    private val callbacks = mutableListOf<ConnectivityManager.NetworkCallback>()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startInForeground()
        registerNetworkMonitor()

        // 1. Событийная обновляйка: коллбэки дают мгновенную реакцию.
        scope.launch {
            while (true) {
                updateSignal.receive()
                delay(RENDER_DELAY_MS) // даём системе «досчитать» состояние сети
                WidgetRenderer.renderAll(this@VpnMonitorService) // без force: неизменное состояние не перерисовываем
            }
        }

        // 2. Страховочный опрос: на части прошивок (проверено на One UI) событие
        //    о появлении VPN-сети коллбэку не приходит вообще. Раз в 3 секунды
        //    сверяем состояние — перерисовка происходит только при изменении.
        scope.launch {
            while (true) {
                delay(POLL_INTERVAL_MS)
                WidgetRenderer.renderAll(this@VpnMonitorService)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(WidgetRenderer.TAG, "onStartCommand: startId=$startId")
        updateSignal.trySend(Unit)
        return START_STICKY
    }

    private fun startInForeground() {
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle(getString(R.string.app_name))
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun registerNetworkMonitor() {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager

        // 1. Любая сеть: так мы гарантированно видим появление и исчезновение VPN.
        //    Фильтр по TRANSPORT_VPN в одиночку ненадёжен: у Tailscale такой
        //    коллбэк может не прислать onAvailable для уже подключённой сети.
        val anyRequest = NetworkRequest.Builder().build()

        val anyCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                Log.i(WidgetRenderer.TAG, "[any] onAvailable $network vpn=${isVpn(cm, network)}")
                updateSignal.trySend(Unit)
            }

            override fun onLost(network: Network) {
                Log.i(WidgetRenderer.TAG, "[any] onLost $network")
                updateSignal.trySend(Unit)
            }

            override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) {
                if (!isVpn(cm, network)) return
                Log.i(WidgetRenderer.TAG, "[any] vpn routes changed: ${lp.routes.size}")
                updateSignal.trySend(Unit)
            }
        }
        register(cm, anyRequest, "any", anyCallback)

        // 2. Смена сети по умолчанию — ловит переход «local → exit node» и обратно,
        //    когда сама VPN-сеть никуда не исчезает.
        registerDefault(cm)
    }

    private fun isVpn(cm: ConnectivityManager, network: Network): Boolean =
        cm.getNetworkCapabilities(network)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true

    private fun register(
        cm: ConnectivityManager,
        request: NetworkRequest,
        name: String,
        callback: ConnectivityManager.NetworkCallback
    ) {
        try {
            cm.registerNetworkCallback(request, callback)
            callbacks += callback
            Log.i(WidgetRenderer.TAG, "registered callback: $name")
        } catch (e: Exception) {
            Log.e(WidgetRenderer.TAG, "cannot register callback: $name", e)
        }
    }

    private fun registerDefault(cm: ConnectivityManager) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                Log.i(WidgetRenderer.TAG, "[default] onAvailable $network")
                updateSignal.trySend(Unit)
            }

            override fun onLost(network: Network) {
                Log.i(WidgetRenderer.TAG, "[default] onLost $network")
                updateSignal.trySend(Unit)
            }
        }

        try {
            cm.registerDefaultNetworkCallback(callback)
            callbacks += callback
            Log.i(WidgetRenderer.TAG, "registered callback: default")
        } catch (e: Exception) {
            Log.e(WidgetRenderer.TAG, "cannot register callback: default", e)
        }
    }

    private fun unregisterNetworkMonitor() {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        callbacks.forEach { callback ->
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (e: Exception) {
                Log.w(WidgetRenderer.TAG, "unregister failed", e)
            }
        }
        callbacks.clear()
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(channelId, "VPN Monitor", NotificationManager.IMPORTANCE_MIN)
        nm.createNotificationChannel(channel)
    }

    override fun onBind(intent: Intent?) = null

    override fun onDestroy() {
        super.onDestroy()
        Log.i(WidgetRenderer.TAG, "service destroyed")
        unregisterNetworkMonitor()
        updateSignal.close()
        scope.cancel()
    }

    private companion object {
        const val NOTIFICATION_ID = 1
        const val RENDER_DELAY_MS = 120L
        const val POLL_INTERVAL_MS = 3_000L
    }
}
