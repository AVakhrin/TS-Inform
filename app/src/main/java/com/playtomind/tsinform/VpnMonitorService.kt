package com.playtomind.tsinform

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class VpnMonitorService : Service() {
    private val scope = MainScope()
    private val channelId = "vpn_monitor_channel"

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
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }

        updateWidgets()
        return START_STICKY
    }

    // Использование KTX createBitmap и убраны лишние проверки SDK >= 26
    private fun createThemedBitmap(color: Int): Bitmap {
        val density = resources.displayMetrics.density
        val size = (56 * density).toInt()

        // Современный KTX способ создания и отрисовки
        val bitmap = createBitmap(size, size, Bitmap.Config.ARGB_8888).applyCanvas {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            val appIcon = packageManager.getApplicationIcon(packageName)

            if (appIcon is AdaptiveIconDrawable) {
                val path = appIcon.iconMask
                val matrix = Matrix()
                val bounds = RectF()
                path.computeBounds(bounds, true)
                matrix.setScale(size / bounds.width(), size / bounds.height())
                path.transform(matrix)
                drawPath(path, paint)
            } else {
                drawCircle(size / 2f, size / 2f, size / 2f, paint)
            }
        }
        return bitmap
    }

    @Suppress("DEPRECATION")
    private fun updateWidgets() {
        scope.launch {
            delay(1200)
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val vpnNet = cm.allNetworks.firstOrNull {
                cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }

            val status = if (vpnNet == null) 0
            else if (cm.getLinkProperties(vpnNet)?.routes?.any { it.isDefaultRoute } == true) 2
            else 1

            val statusColor = ContextCompat.getColor(this@VpnMonitorService,
                if (status >= 1) R.color.widget_bg_active else R.color.widget_bg_inactive)

            val themedBg = createThemedBitmap(statusColor)
            val iconRes = when(status) {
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
                views.setTextViewText(R.id.widget_label, "TS-Inform")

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

                    views.setOnClickPendingIntent(R.id.widget_click_area, pi)
                }


                manager.updateAppWidget(id, views)
            }
        }
    }

    private fun createNotificationChannel() {
        // Убрана проверка SDK, так как minSdk 26 это уже Android 8.0 (где каналы обязательны)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(channelId, "Monitor", NotificationManager.IMPORTANCE_MIN)
        nm.createNotificationChannel(channel)
    }

    override fun onBind(intent: Intent?) = null
    override fun onDestroy() { super.onDestroy(); scope.cancel() }
}
