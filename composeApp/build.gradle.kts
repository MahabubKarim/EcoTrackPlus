@file:Suppress("DEPRECATION")

import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties
import kotlin.apply

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.googleServices)
    alias(libs.plugins.buildKonfig)
}

kotlin {
    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    jvm()

    js { browser(); binaries.executable() }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs { browser(); binaries.executable() }

    sourceSets {
        androidMain.dependencies {
            // implementation(project(":google-drive-api"))
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.koin.android)
            implementation(libs.osmdroid)

            // Firebase (Android only - BOM managed)
            implementation(project.dependencies.platform(libs.firebase.bom))
            implementation(libs.firebase.auth)
            implementation(libs.firebase.firestore)
            implementation(libs.firebase.analytics)

            // Google Sign-In
            implementation(libs.play.services.auth)

            // Google API Client for Drive
            implementation(libs.google.api.client.android)
            implementation(libs.google.api.services.drive)
            implementation("com.google.api-client:google-api-client-gson:2.2.0") {
                exclude(group = "org.apache.httpcomponents")
            }

            implementation(libs.ktor.client.okhttp)

            implementation(libs.grpc.android)
            implementation(libs.grpc.okhttp)
            implementation(libs.grpc.stub)
            implementation(libs.grpc.protobuf.lite)
        }

        commonMain.dependencies {
            implementation(project(":google-drive-api"))
            implementation(project(":shared"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.voyager.navigator)
            implementation(libs.voyager.tab.navigator)
            implementation(libs.voyager.screenmodel)
            implementation(libs.voyager.koin)
            implementation(libs.voyager.transitions)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)

            // Ktor core and serialization
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.content.negotiation)
            implementation(libs.ktor.serialization.json)

            // DataStore
            implementation(libs.datastore.preferences)
            implementation(libs.datastore.preferences.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.turbine)
            implementation(libs.kotlinx.coroutines.test)
        }
        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutines.swing)
        }
    }
}

android {
    namespace = "com.mmk.ecotrackplus"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.mmk.ecotrackplus"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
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
    buildTypes { getByName("release") { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    configurations.all {
        resolutionStrategy {
            val grpcVersion = libs.versions.grpc.get()
            force("io.grpc:grpc-api:$grpcVersion")
            force("io.grpc:grpc-core:$grpcVersion")
            force("io.grpc:grpc-okhttp:$grpcVersion")
            force("io.grpc:grpc-android:$grpcVersion")
            force("io.grpc:grpc-stub:$grpcVersion")
            force("io.grpc:grpc-protobuf-lite:$grpcVersion")
            force("io.grpc:grpc-context:$grpcVersion")
            force("io.grpc:grpc-util:$grpcVersion")
        }
    }
}

dependencies { debugImplementation(libs.compose.uiTooling) }

compose.desktop {
    application {
        mainClass = "com.mmk.ecotrackplus.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "com.mmk.ecotrackplus"
            packageVersion = "1.0.0"
        }
    }
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

buildkonfig {
    packageName = "com.mmk.ecotrackplus.config"
    defaultConfigs {
        buildConfigField(
            STRING,
            "GOOGLE_DRIVE_CLIENT_ID",
            localProps.getProperty("GOOGLE_DRIVE_CLIENT_ID", "759596968885-ofl0j2g9mtto41n8b3ghtrbdhjhgujji.apps.googleusercontent.com")
        )
    }
}
