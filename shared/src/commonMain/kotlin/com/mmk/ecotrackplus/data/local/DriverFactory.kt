package com.mmk.ecotrackplus.data.local

import app.cash.sqldelight.db.SqlDriver
import com.mmk.ecotrackplus.data.local.db.EcoTrackDb

// Factory Pattern: platform-specific SQL driver, implemented per source set
expect class DriverFactory {
    fun createDriver(): SqlDriver
}

fun createDatabase(driverFactory: DriverFactory): EcoTrackDb {
    val driver = driverFactory.createDriver()
    EcoTrackDb.Schema.create(driver)
    return EcoTrackDb(driver)
}
