import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.sqlDelight)
    alias(libs.plugins.buildKonfig)
}

kotlin {
    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework { baseName = "EcoTrackShared"; isStatic = true }
    }

    jvm("desktop")

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs { browser() }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":google-drive-api"))

            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.components.resources)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.content.negotiation)
            implementation(libs.ktor.serialization.json)
            implementation(libs.ktor.client.logging)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.voyager.navigator)
            implementation(libs.voyager.tab.navigator)
            implementation(libs.voyager.screenmodel)
            implementation(libs.voyager.koin)
            implementation(libs.voyager.transitions)
            implementation(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.datastore.preferences.core)
            implementation(libs.uuid)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.turbine)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.kotest.assertions)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.sqldelight.android)
            implementation(libs.kotlinx.coroutines.android)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.sqldelight.native)
        }
        val desktopMain by getting {
            dependencies {
                implementation(libs.ktor.client.okhttp)
                implementation(libs.sqldelight.jvm)
            }
        }
        wasmJsMain.dependencies {
            implementation(libs.ktor.client.js)
        }
    }
}

android {
    namespace = "com.mmk.ecotrackplus.shared"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig { minSdk = libs.versions.android.minSdk.get().toInt() }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

sqldelight {
    databases {
        create("EcoTrackDb") {
            packageName.set("com.mmk.ecotrackplus.data.local.db")
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/migrations"))
            verifyMigrations.set(true)
        }
    }
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

buildkonfig {
    packageName = "com.mmk.ecotrackplus.shared.config"
    defaultConfigs {
        buildConfigField(
            STRING,
            "APP_VERSION",
            "1.0.0"
        )
        buildConfigField(
            STRING,
            "CARBON_API_KEY",
            localProps.getProperty("CARBON_API_KEY", "KkfdKQ85DpdtfM1ykwcb7g")
        )
        buildConfigField(
            STRING,
            "WEATHER_API_KEY",
            localProps.getProperty("WEATHER_API_KEY", "226751fec7f41628068f67d64c63b7d6")
        )
        buildConfigField(
            STRING,
            "GEMINI_API_KEY",
            localProps.getProperty("GEMINI_API_KEY", "AIzaSyBel3sscEQgtNd9URTGPCp8EuKdaxQgcSY")
        )
        buildConfigField(
            STRING,
            "OSM_TILE_URL",
            "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        )
        buildConfigField(
            STRING,
            "NOMINATIM_BASE_URL",
            "https://nominatim.openstreetmap.org"
        )
        buildConfigField(
            STRING,
            "OVERPASS_BASE_URL",
            "https://overpass-api.de/api/interpreter"
        )
        buildConfigField(
            STRING,
            "CARBON_BASE_URL",
            "https://www.carboninterface.com/api/v1"
        )
        buildConfigField(
            STRING,
            "WEATHER_BASE_URL",
            "https://api.openweathermap.org/data/2.5"
        )
        buildConfigField(
            STRING,
            "GEMINI_BASE_URL",
            "https://generativelanguage.googleapis.com/v1beta"
        )
        buildConfigField(
            STRING,
            "GOOGLE_DRIVE_CLIENT_ID",
            localProps.getProperty("GOOGLE_DRIVE_CLIENT_ID", "")
        )
    }
}
