package com.mmk.ecotrackplus.core

// Platform-specific network reachability — actuals in each source set
expect class NetworkMonitor {
    fun isOnline(): Boolean
}
