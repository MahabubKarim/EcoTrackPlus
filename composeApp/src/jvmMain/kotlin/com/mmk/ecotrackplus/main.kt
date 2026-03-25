package com.mmk.ecotrackplus

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "EcoTrackPlus",
    ) {
        App()
    }
}