package com.mmk.ecotrackplus.core

actual class NetworkMonitor {
    actual fun isOnline(): Boolean = js("navigator.onLine") as Boolean
}
