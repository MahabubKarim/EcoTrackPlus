package com.mmk.ecotrackplus.utils

import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter

actual object NumberFormatter {
    actual fun format(value: Double, decimals: Int): String {
        val formatter = NSNumberFormatter()
        formatter.minimumFractionDigits = decimals.toULong()
        formatter.maximumFractionDigits = decimals.toULong()
        return formatter.stringFromNumber(NSNumber(value)) ?: value.toString()
    }
}
