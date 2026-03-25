package com.mmk.ecotrackplus.data.local

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.mmk.ecotrackplus.data.local.db.EcoTrackDb
import java.io.File

actual class DriverFactory {
    actual fun createDriver(): SqlDriver {
        val dbDir  = File(System.getProperty("user.home"), ".ecotrack")
        dbDir.mkdirs()
        val dbFile = File(dbDir, "ecotrack.db")
        return JdbcSqliteDriver("jdbc:sqlite:${dbFile.absolutePath}").also {
            EcoTrackDb.Schema.create(it)
        }
    }
}
