package com.mmk.ecotrackplus.utils

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun("(value, decimals) => value.toFixed(decimals)")
private external fun toFixed(value: Double, decimals: Int): String

actual object NumberFormatter {
    actual fun format(value: Double, decimals: Int): String {
        return toFixed(value, decimals)
    }
}
