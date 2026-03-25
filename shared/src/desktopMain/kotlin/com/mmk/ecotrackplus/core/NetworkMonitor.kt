package com.mmk.ecotrackplus.core

import java.net.InetSocketAddress
import java.net.Socket

actual class NetworkMonitor {
    actual fun isOnline(): Boolean = runCatching {
        Socket().use { socket ->
            socket.connect(InetSocketAddress("8.8.8.8", 53), 1_500)
            true
        }
    }.getOrDefault(false)
}
