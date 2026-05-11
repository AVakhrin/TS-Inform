package com.playtomind.tsswitcher

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkPermissions()
        ContextCompat.startForegroundService(this, Intent(this, VpnMonitorService::class.java))

        setContent {
            val ivoryBg = Color(0xFFFDFDF5)
            val accentGreen = Color(0xFF8DBB94)
            var logText by remember { mutableStateOf("SCANNING...") }

            LaunchedEffect(Unit) {
                val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
                val refresh = { logText = getInfo(cm) }
                val callback = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(n: Network) = refresh()
                    override fun onLost(n: Network) = refresh()
                    override fun onLinkPropertiesChanged(n: Network, lp: android.net.LinkProperties) = refresh()
                }
                cm.registerNetworkCallback(NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_VPN).build(), callback)
                val filter = IntentFilter("android.net.conn.CONNECTIVITY_CHANGE")
                val receiver = object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) = refresh() }
                if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, RECEIVER_EXPORTED) else registerReceiver(receiver, filter)
                refresh()
            }

            Surface(modifier = Modifier.fillMaxSize(), color = ivoryBg) {
                Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(modifier = Modifier.height(48.dp))
                    Text(text = buildAnnotatedString {
                        withStyle(SpanStyle(Color.Black, fontWeight = FontWeight.Bold)) { append("PlayTo") }
                        withStyle(SpanStyle(accentGreen, fontWeight = FontWeight.Bold)) { append("Mind") }
                    }, fontSize = 32.sp)
                    Text("TS-INFORM V 1.0", color = Color.Black, fontSize = 12.sp, letterSpacing = 2.sp)
                    Spacer(modifier = Modifier.weight(1f))
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F0))) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("DIAGNOSTIC_LOG", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            Text(logText, color = Color.Black, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1.2f))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("© 2026 PlayToMind. Все права защищены.", color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                        Text("Использование кода регулируется лицензией Apache 2.0", color = Color.Black, fontSize = 10.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getInfo(cm: ConnectivityManager): String {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val isIgnored = (getSystemService(POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)
        val vpn = cm.allNetworks.firstOrNull { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
        return if (vpn != null) {
            val lp = cm.getLinkProperties(vpn)
            "STATUS: ${if (lp?.routes?.any { it.isDefaultRoute } == true) "ACTIVE (EXIT_NODE)" else "ACTIVE (LOCAL)"}\nBATTERY: ${if (isIgnored) "OK" else "RESTRICTED"}\nLAST UPDATE: $time"
        } else "STATUS: DISCONNECTED\nBATTERY: ${if (isIgnored) "OK" else "RESTRICTED"}\nLAST UPDATE: $time"
    }

    private fun checkPermissions() {
        val p = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
        p.add(Manifest.permission.ACCESS_NETWORK_STATE)
        ActivityCompat.requestPermissions(this, p.toTypedArray(), 101)
    }
}
