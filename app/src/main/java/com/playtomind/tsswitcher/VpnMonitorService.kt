package com.playtomind.tsswitcher

import android.app.*
import android.appwidget.AppWidgetManager
import android.content.*
import android.content.pm.ServiceInfo
import android.net.*
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*

class VpnMonitorService : Service() {
    private val scope = MainScope()
    private val channelId = "vpn_monitor_channel"

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("TS-Inform")
            .setContentText("Мониторинг Tailscale активен")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_VPN).build()

        try {
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = updateWidgets()
                override fun onLost(network: Network) = updateWidgets()
                override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) = updateWidgets()
            })
        } catch (_: Exception) { }

        val filter = IntentFilter("android.net.conn.CONNECTIVITY_CHANGE")
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = updateWidgets()
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, RECEIVER_EXPORTED)
        else registerReceiver(receiver, filter)

        updateWidgets()
        return START_STICKY
    }

    @Suppress("DEPRECATION")
    private fun updateWidgets() {
        scope.launch {
            delay(1200) // Задержка для S25
            val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
            val vpnNet = cm.allNetworks.firstOrNull {
                cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }

            val status = if (vpnNet == null) 0
            else if (cm.getLinkProperties(vpnNet)?.routes?.any { it.isDefaultRoute } == true) 2
            else 1

            val manager = AppWidgetManager.getInstance(this@VpnMonitorService)
            val provider = ComponentName(this@VpnMonitorService, TailscaleWidgetReceiver::class.java)
            val ids = manager.getAppWidgetIds(provider)

            val colorRes = if (status >= 1) R.color.widget_bg_active else R.color.widget_bg_inactive
            val bgColor = ContextCompat.getColor(this@VpnMonitorService, colorRes)
            val iconRes = when(status) {
                2 -> R.drawable.ic_status_exit
                1 -> R.drawable.ic_status_on
                else -> R.drawable.ic_status_off
            }

            ids.forEach { id ->
                val views = RemoteViews(packageName, R.layout.widget_layout)

                // Красим "тело" иконки
                views.setInt(R.id.widget_root, "setBackgroundColor", bgColor)
                views.setImageViewResource(R.id.widget_icon, iconRes)

                // УМНЫЙ КЛИК: Мы в сервисе -> Сервис запущен -> Открываем Tailscale
                val tsIntent = packageManager.getLaunchIntentForPackage("com.tailscale.ipn")?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }

                if (tsIntent != null) {
                    val pi = PendingIntent.getActivity(
                        this@VpnMonitorService,
                        555,
                        tsIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_root, pi)
                }

                manager.updateAppWidget(id, views)
            }
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(NotificationChannel(channelId, "Monitor", NotificationManager.IMPORTANCE_MIN))
    }

    override fun onBind(intent: Intent?) = null
    override fun onDestroy() { super.onDestroy(); scope.cancel() }
}
