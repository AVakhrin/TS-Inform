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

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkPermissions()
        try {
            ContextCompat.startForegroundService(this, Intent(this, VpnMonitorService::class.java))
        } catch (_: Exception) { }

        setContent {
            val ivoryBg = Color(0xFFFDFDF5)
            val accentGreen = Color(0xFF8DBB94)
            var logText by remember { mutableStateOf("SCANNING...") }

            DisposableEffect(Unit) {
                val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
                val refresh = { logText = getInfo(cm) }
                val callback = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) = refresh()
                    override fun onLost(network: Network) = refresh()
                    override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) = refresh()
                }

                val request = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                    .build()

                try {
                    cm.registerNetworkCallback(request, callback)
                } catch (_: Exception) { }

                refresh()

                onDispose {
                    try {
                        cm.unregisterNetworkCallback(callback)
                    } catch (_: Exception) { }
                }
            }

            Surface(modifier = Modifier.fillMaxSize(), color = ivoryBg) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    val isSmallHeight = this.maxHeight < 500.dp
                    val verticalPadding = if (isSmallHeight) 8.dp else 24.dp
                    val titleSize = if (isSmallHeight) 24.sp else 32.sp

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = verticalPadding),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Header section
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(modifier = Modifier.height(if (isSmallHeight) 8.dp else 24.dp))
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(Color.Black, fontWeight = FontWeight.Bold)) { append("PlayTo") }
                                    withStyle(SpanStyle(accentGreen, fontWeight = FontWeight.Bold)) { append("Mind") }
                                },
                                fontSize = titleSize
                            )
                            Text(
                                text = "TS-INFORM V 1.0",
                                color = Color.Black,
                                fontSize = 12.sp,
                                letterSpacing = 2.sp
                            )
                        }

                        // Diagnostic Card section
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F0))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "DIAGNOSTIC_LOG",
                                    color = Color.Black,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = logText,
                                    color = Color.Black,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        // Footer section
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "© 2026 PlayToMind. All rights reserved.",
                                color = Color.Gray,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Licensed under the Apache License, Version 2.0",
                                color = Color.Black,
                                fontSize = 10.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getInfo(cm: ConnectivityManager): String {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        val isIgnored = powerManager.isIgnoringBatteryOptimizations(packageName)
        val vpn = cm.allNetworks.firstOrNull {
            cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }

        val statusText = if (vpn != null) {
            val lp = cm.getLinkProperties(vpn)
            if (lp?.routes?.any { it.isDefaultRoute } == true) "ACTIVE (EXIT_NODE)" else "ACTIVE (LOCAL)"
        } else {
            "DISCONNECTED"
        }

        val batteryText = if (isIgnored) "OK" else "RESTRICTED"

        return "STATUS: $statusText\nBATTERY: $batteryText\nLAST UPDATE: $time"
    }

    private fun checkPermissions() {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissions.add(Manifest.permission.ACCESS_NETWORK_STATE)
        ActivityCompat.requestPermissions(this, permissions.toTypedArray(), 101)
    }
}
