package com.mmk.ecotrackplus.core

import platform.Foundation.NSURL

actual class NetworkMonitor {
    actual fun isOnline(): Boolean =
        NSURL.URLWithString("https://google.com")?.host != null
}
