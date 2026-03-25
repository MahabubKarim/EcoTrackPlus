package com.mmk.ecotrackplus.data.local

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.mmk.ecotrackplus.data.local.db.EcoTrackDb

actual class DriverFactory {
    actual fun createDriver(): SqlDriver =
        NativeSqliteDriver(EcoTrackDb.Schema, "ecotrack.db")
}
