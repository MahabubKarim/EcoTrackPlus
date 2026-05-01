package com.mmk.ecotrackplus.utils

actual object NumberFormatter {
    actual fun format(value: Double, decimals: Int): String {
        return String.format("%.${decimals}f", value)
    }
}
