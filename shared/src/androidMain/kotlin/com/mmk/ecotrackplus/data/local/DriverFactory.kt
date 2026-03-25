package com.mmk.ecotrackplus.data.local

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.mmk.ecotrackplus.data.local.db.EcoTrackDb

actual class DriverFactory(private val context: Context) {
    actual fun createDriver(): SqlDriver =
        AndroidSqliteDriver(EcoTrackDb.Schema, context, "ecotrack.db")
}
