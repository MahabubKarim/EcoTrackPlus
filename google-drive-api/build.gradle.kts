import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework { 
            baseName = "GoogleDriveModule"
            isStatic = true 
        }
    }

    jvm("desktop")

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs { browser() }

    sourceSets {
        commonMain.dependencies {
            // Compose
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.components.resources)
            
            // Ktor for REST API calls
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.content.negotiation)
            implementation(libs.ktor.serialization.json)
            implementation(libs.ktor.client.logging)
            
            // Koin for DI
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            
            // Coroutines
            implementation(libs.kotlinx.coroutines.core)
            
            // Serialization
            implementation(libs.kotlinx.serialization.json)
            
            // DateTime
            implementation(libs.kotlinx.datetime)
            
            // DataStore for token persistence
            implementation(libs.datastore.preferences.core)
        }
        
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
            implementation(libs.kotest.assertions)
        }
        
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.kotlinx.coroutines.android)
            
            // Credential Manager for modern Google Sign-In (replaces deprecated GoogleSignInAccount)
            implementation(libs.credentials)
            implementation(libs.credentials.play.services.auth)
            implementation(libs.googleid)
            
            // Google Identity Services AuthorizationClient for Drive authorization
            implementation(libs.play.services.auth)
            
            // Google API Client for Drive operations
            implementation(libs.google.api.client.android)
            implementation(libs.google.api.services.drive)
            implementation(libs.google.http.client.gson)

            implementation(libs.datastore.preferences)
        }
        
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        
        val desktopMain by getting {
            dependencies {
                implementation(libs.ktor.client.okhttp)
                // Google API Client for Desktop (JVM)
                implementation(libs.google.api.client)
                implementation(libs.google.api.services.drive)
                implementation(libs.google.http.client.gson)
                implementation(libs.google.oauth.client.jetty)
            }
        }
        
        wasmJsMain.dependencies {
            implementation(libs.ktor.client.js)
        }
    }
}

android {
    namespace = "com.mmk.googledrive"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig { minSdk = libs.versions.android.minSdk.get().toInt() }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/LICENSE"
            excludes += "META-INF/LICENSE.txt"
            excludes += "META-INF/license.txt"
            excludes += "META-INF/NOTICE"
            excludes += "META-INF/NOTICE.txt"
            excludes += "META-INF/notice.txt"
            excludes += "META-INF/ASL2.0"
        }
    }
    configurations.all {
        resolutionStrategy {
            force("io.grpc:grpc-api:1.62.2")
            force("io.grpc:grpc-core:1.62.2")
            force("io.grpc:grpc-okhttp:1.62.2")
            force("io.grpc:grpc-android:1.62.2")
            force("io.grpc:grpc-stub:1.62.2")
            force("io.grpc:grpc-protobuf-lite:1.62.2")
            force("io.grpc:grpc-context:1.62.2")
            force("io.grpc:grpc-util:1.62.2")
        }
    }
}
