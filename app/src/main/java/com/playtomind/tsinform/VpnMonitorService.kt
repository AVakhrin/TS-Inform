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
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class VpnMonitorService : Service() {
    private val scope = MainScope()
    private val channelId = "vpn_monitor_channel"

    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var updateJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("TS-Inform")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }

        registerNetworkMonitor()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        updateWidgets()
        return START_STICKY
    }

    private fun registerNetworkMonitor() {
        if (networkCallback != null) return

        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
            .build()

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = updateWidgets()
            override fun onLost(network: Network) = updateWidgets()
            override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) = updateWidgets()
        }

        try {
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        } catch (_: Exception) { }
    }

    private fun unregisterNetworkMonitor() {
        networkCallback?.let { callback ->
            try {
                val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) { }
            networkCallback = null
        }
    }

    @Suppress("DEPRECATION")
    private fun updateWidgets() {
        updateJob?.cancel()
        updateJob = scope.launch {
            delay(500) // Сокращенный безопасный дебаунс 500мс
            val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
            val vpnNet = cm.allNetworks.firstOrNull {
                cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }

            val status = if (vpnNet == null) 0
            else if (cm.getLinkProperties(vpnNet)?.routes?.any { it.isDefaultRoute } == true) 2
            else 1

            val statusColor = ContextCompat.getColor(
                this@VpnMonitorService,
                if (status >= 1) R.color.widget_bg_active else R.color.widget_bg_inactive
            )

            val density = resources.displayMetrics.density
            val iconSizePx = (56 * density).toInt()
            val themedBg = WidgetIconUtils.createStatusBitmap(this@VpnMonitorService, statusColor, iconSizePx)

            val iconRes = when (status) {
                2 -> R.drawable.ic_status_exit
                1 -> R.drawable.ic_status_on
                else -> R.drawable.ic_status_off
            }

            val manager = AppWidgetManager.getInstance(this@VpnMonitorService)
            val provider = ComponentName(this@VpnMonitorService, TailscaleWidgetReceiver::class.java)
            val ids = manager.getAppWidgetIds(provider)

            ids.forEach { id ->
                val views = RemoteViews(packageName, R.layout.widget_layout)
                views.setImageViewBitmap(R.id.widget_mask_bg, themedBg)
                views.setImageViewResource(R.id.widget_icon, iconRes)
                views.setTextViewText(R.id.widget_label, getString(R.string.app_name))

                val dynamicPadding = (themedBg.width * 0.15).toInt()
                views.setViewPadding(R.id.widget_icon, dynamicPadding, dynamicPadding, dynamicPadding, dynamicPadding)

                val launchIntent = packageManager.getLaunchIntentForPackage("com.tailscale.ipn")?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }

                if (launchIntent != null) {
                    val pi = PendingIntent.getActivity(
                        this@VpnMonitorService,
                        555,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_icon_container, pi)
                }

                manager.updateAppWidget(id, views)
            }
        }
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(channelId, "VPN Monitor", NotificationManager.IMPORTANCE_MIN)
        nm.createNotificationChannel(channel)
    }

    override fun onBind(intent: Intent?) = null

    override fun onDestroy() {
        super.onDestroy()
        unregisterNetworkMonitor()
        updateJob?.cancel()
        scope.cancel()
    }
}
