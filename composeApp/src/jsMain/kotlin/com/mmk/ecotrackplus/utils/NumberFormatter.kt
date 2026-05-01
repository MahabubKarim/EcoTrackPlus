package com.mmk.ecotrackplus.utils

actual object NumberFormatter {
    actual fun format(value: Double, decimals: Int): String {
        return value.asDynamic().toFixed(decimals).toString()
    }
}
