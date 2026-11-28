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
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Единственное место, где решается «какой сейчас статус VPN».
 * Раньше эта логика была продублирована в MainActivity и VpnMonitorService.
 */
object VpnStatus {

    const val OFF = 0     // VPN не подключён
    const val LOCAL = 1   // подключён, но без default route (split tunnel)
    const val EXIT = 2    // default route через VPN — exit node

    @Suppress("DEPRECATION")
    fun detect(context: Context): Int {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        val vpnNetwork = cm.allNetworks.firstOrNull { network ->
            cm.getNetworkCapabilities(network)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        } ?: return OFF

        val hasDefaultRoute = cm.getLinkProperties(vpnNetwork)
            ?.routes?.any { it.isDefaultRoute } == true

        return if (hasDefaultRoute) EXIT else LOCAL
    }

    fun iconRes(status: Int): Int = when (status) {
        EXIT -> R.drawable.ic_status_exit
        LOCAL -> R.drawable.ic_status_on
        else -> R.drawable.ic_status_off
    }

    fun colorRes(status: Int): Int = when (status) {
        EXIT, LOCAL -> R.color.widget_bg_active
        else -> R.color.widget_bg_inactive
    }

    fun label(status: Int): String = when (status) {
        EXIT -> "ACTIVE (EXIT_NODE)"
        LOCAL -> "ACTIVE (LOCAL)"
        else -> "DISCONNECTED"
    }
}
